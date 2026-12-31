"""Build isolated personal-use cores from verified source, never from prebuilt artifacts."""
from pathlib import Path
from concurrent.futures import ThreadPoolExecutor
import argparse,hashlib,json,os,re,shutil,subprocess,tempfile

ROOT=Path(__file__).resolve().parent
LOCK=ROOT/'sources.json'
ABIS={'arm64-v8a':'aarch64-linux-android','armeabi-v7a':'armv7a-linux-androideabi','x86_64':'x86_64-linux-android'}
def run(*cmd):
    subprocess.run(cmd,check=True)
def output(*cmd):
    return subprocess.check_output(cmd,text=True).strip()
def digest(src):
    h=hashlib.sha256()
    for name in sorted(output('git','-C',src,'ls-files','-z').rstrip('\0').split('\0')):
        if name in ('mupen64plus-rsp-paraLLEl/lightning/gnulib','frontend/libpicofe'):
            # Upstream gitlink, unused (parallel RSP disabled). Do not fetch submodules.
            if (src/name).exists() and any((src/name).iterdir()):raise ValueError(name)
            h.update(name.encode()+b'\0'+output('git','-C',src,'rev-parse','HEAD:'+name).encode())
            continue
        h.update(name.encode()+b'\0'+hashlib.sha256((src/name).read_bytes()).digest())
    return h.hexdigest()

def checkout(parent,row):
    src=parent/row['repo']
    if not src.exists():
        run('git','init','-q',src)
        run('git','-C',src,'fetch','-q','--depth=1','https://github.com/libretro/'+row['repo']+'.git',row['revision'])
        run('git','-C',src,'checkout','-q','--detach','FETCH_HEAD')
    if output('git','-C',src,'rev-parse','HEAD')!=row['revision'] or digest(src)!=row['sha256']:
        raise SystemExit('Source lock mismatch: '+row['repo'])
    if output('git','-C',src,'ls-files','--others','--exclude-standard'):
        raise SystemExit('Unexpected source files')
    return src

def compile_lib(name,src,out,tools,target):
    if name=='ps1':
        if not target:
            run('make','-C',src,'-j4','-f','Makefile.libretro')
            shutil.copy(src/'pcsx_rearmed_libretro.so',out)
        else:
            ndk=Path(os.environ['ANDROID_HOME'])/'ndk/27.2.12479018'
            with tempfile.TemporaryDirectory() as tmp:
                run(ndk/'ndk-build','-C',src/'jni','-j4','APP_ABI='+out.parent.name,'APP_PLATFORM=android-29',
                    'NDK_OUT='+tmp+'/obj','NDK_LIBS_OUT='+tmp+'/libs')
                shutil.copy(Path(tmp)/'libs'/out.parent.name/'libretro.so',out)
            verify(name,out,tools)
        return
    host=not target
    cc,cxx=('gcc','g++') if host else (str(tools/(target+'29-clang')),str(tools/(target+'29-clang++')))
    flags=['-O2','-DNDEBUG','-fPIC','-fno-strict-aliasing','-ffunction-sections','-fdata-sections']
    link=['-shared','-Wl,--no-undefined,--gc-sections,-z,max-page-size=16384','-Wl,-soname,'+out.name]
    if not host:link+=['-static-libstdc++','-Wl,--exclude-libs,ALL']
    if name=='n64':
        with tempfile.TemporaryDirectory() as tmp:
            work=Path(tmp)/'source'
            shutil.copytree(src,work,ignore=shutil.ignore_patterns('.git','*.o','*.so'))
            source=work/'libretro/libretro.c'
            text=source.read_text()
            start=text.index('bool retro_unserialize(')
            end=text.index('\n}',start)
            segment=text[start:end]
            if segment.count('return true;')!=1:raise RuntimeError('N64 load contract changed')
            source.write_text(text[:start]+segment.replace('return true;','return !!retro_savestate_result;')+text[end:])
            args=['make','-C',work,'-s','-j'+str(min(os.cpu_count() or 2,4)), 'platform=unix','FORCE_GLES3=1',
                  'GIT_VERSION=8623e49','TARGET=libforja_n64.so']
            if host:
                args+=['WITH_DYNAREC=none','EGL_LIB=-l:libEGL.so.1','GL_LIB=-l:libGL.so.1',
                       'CPPFLAGS=-DNO_ASM -DEGL_EGLEXT_PROTOTYPES',
                       'CPUOPTS=-O2 -fPIC -fcommon -DNDEBUG -fsigned-char -fno-strict-aliasing -fvisibility=hidden']
            else:
                arch={'aarch64-linux-android':'aarch64','armv7a-linux-androideabi':'arm','x86_64-linux-android':'x86_64'}[target]
                args+=['ANDROID=1','ARCH='+arch,'WITH_DYNAREC='+('none' if arch=='x86_64' else arch),
                    'CC='+cc,'CXX='+cxx,'GL_LIB=-lGLESv3',
                    'CPPFLAGS='+('-DNO_ASM ' if arch=='x86_64' else '')+'-DEGL_EGLEXT_PROTOTYPES -I./GLideN64/src/GLideNHQ/inc',
                    'LDFLAGS=-shared -Wl,--version-script=libretro/link.T -Wl,--no-undefined,-z,max-page-size=16384,-soname,libforja_n64.so -lEGL -llog -ldl -landroid -static-libstdc++']
            run(*args,'all')
            shutil.copy(work/'libforja_n64.so',out)
        return verify(name,out,tools)
    if name=='retro':
        link+=['-l:libEGL.so.1','-l:libGL.so.1'] if host else ['-lEGL','-lGLESv3','-landroid']
        files=[str(ROOT/'frontend.cpp')]
        flags+=['-I'+str(src/'src/drivers/libretro/libretro-common/include'),'-fvisibility=hidden','-std=c++17']
        if host:
            java=Path(os.environ['JAVA_HOME'])/'include'
            flags+=['-I'+str(java),'-I'+str(java/'linux')]
    else:
        opts,paths=output('make','--no-print-directory','-s','-f',ROOT/'sources.mk','CORE='+name,'SRC='+str(src),'list').splitlines()
        flags+=opts.split()
        if host and name=="gb":flags+=["-include","stdint.h"]
        files=paths.split()
        link_scripts={'nes':'src/drivers/libretro/link.T','gb':'libgambatte/libretro/link.T','gba':'link.T'}
        script=src/link_scripts.get(name,'libretro/link.T')
        link+=['-Wl,--version-script='+str(script)]
    with tempfile.TemporaryDirectory() as obj:
        def compile_unit(pair):
            i,f=pair
            c=f.endswith('.c')
            dest=Path(obj)/(str(i)+'.o')
            run(cc if c else cxx,*flags,*([] if c else ['-std=c++17']),'-c',f,'-o',dest)
            return dest
        with ThreadPoolExecutor(max_workers=min(os.cpu_count() or 2,6)) as workers:
            files=list(workers.map(compile_unit,enumerate(files)))
        run(cc if name=='nes' else cxx,*files,*link,'-o',out,'-lm','-ldl')
    verify(name,out,tools)

def verify(name,out,tools):
    if tools:
        run(tools/'llvm-strip','--strip-unneeded',out)
        info=output(tools/'llvm-readelf','-d','-l','--dyn-syms','-W',out)
        deps=set(re.findall(r'NEEDED.*?\[(.*?)\]',info))
        if deps-({'libz.so'} if name in ('ps1','pico','neo','atari','prosystem','lynx','genesis','pce','x68') else set())-{'libc.so','libdl.so','libm.so','liblog.so','libGLESv3.so','libGLESv2.so','libEGL.so','libandroid.so'}:raise RuntimeError(deps)
        for line in info.splitlines():
            if line.strip().startswith('LOAD ') and int(line.split()[-1],16)<16384:raise RuntimeError(line)
        required=(['Java_com_mxlfall_forja_RetroNative_'+m for m in ['open','openClassic','x68Input','run','axis','stateBuffer','applyState','releaseState','av','get','put','close','reset','videoRead','presentN64','snapshotN64','detachN64']]
            if name=='retro' else re.findall(r'FN\((retro_\w+)\)',(ROOT/'frontend.cpp').read_text()))
        for symbol in required:
            if not re.search(r'\b'+symbol+r'\b',info):raise RuntimeError(symbol)
        print(out, out.stat().st_size, sorted(deps),flush=True)

def api_notices(sources,notices):
    # The MIT header and the per-file notices in libretro-common are separate
    # from the emulator licenses. Use only tracked files from the source locks.
    for key,src in sources.items():
        sections=[]
        for name in sorted(output('git','-C',src,'ls-files','-z').rstrip('\0').split('\0')):
            if ('libretro-common/' not in name and not name.endswith('/libretro.h')) or not name.endswith(('.h','.c','.cpp')):
                continue
            block=(src/name).read_text(errors='replace').partition('*/')[0]
            if 'Permission is hereby granted' in block and block.strip().startswith('/*'):
                sections.append(name+'\n'+block+'*/\n')
        if not any('libretro.h\n' in block for block in sections):
            raise RuntimeError('Missing Libretro API notice')
        (notices/(key+'-libretro.txt')).write_text('\n'.join(sections))

def main():
    p=argparse.ArgumentParser()
    p.add_argument('output',type=Path)
    p.add_argument('--sources',type=Path)
    p.add_argument('--host',action='store_true')
    p.add_argument('--arm-only',action='store_true')
    args=p.parse_args()
    out=args.output.resolve()
    rows=json.loads(LOCK.read_text())
    parent=args.sources.resolve() if args.sources else out.parent/'retro-src'
    src={name:checkout(parent,row) for name,row in rows.items()}
    notices=out/'assets/licenses/retro'
    notices.mkdir(exist_ok=True,parents=True)
    shutil.copy(LOCK,notices)
    api_notices(src,notices)
    if not args.host:
        llvm=Path(os.environ['ANDROID_HOME'])/'ndk/27.2.12479018/toolchains/llvm/prebuilt/linux-x86_64'
        shutil.copy(llvm/'NOTICE',notices/'llvm.txt')
    for key,row in rows.items():
        for f in row['notices']:
            shutil.copy(src[key]/f,notices/(key+'-'+(f.replace('/','-') if key=='n64' else Path(f).name)+'.txt'))
    for abi in (['host'] if args.host else list(ABIS)[:2 if args.arm_only else 3]):
        tools=None if args.host else Path(os.environ['ANDROID_HOME'])/'ndk/27.2.12479018/toolchains/llvm/prebuilt/linux-x86_64/bin'
        dest=out/'jni'/abi
        dest.mkdir(parents=True,exist_ok=True)
        for name in ['retro','nes','snes','n64','gb','gba','ps1']:
            compile_lib(name,src.get(name,src['nes']),dest/('libforja_'+name+'.so'),tools,ABIS.get(abi))
    if not args.host:
        import classics158
        classics158.build(out,parent,llvm.parents[3],list(ABIS)[:2 if args.arm_only else 3],verify)
if __name__=='__main__':main()

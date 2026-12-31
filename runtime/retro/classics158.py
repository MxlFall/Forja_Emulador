"""Build the optional Libretro cores from the pinned trees. No prebuilt cores."""
import argparse,json,shutil,subprocess,tempfile
from pathlib import Path

ROOT=Path(__file__).resolve().parent
LOCK=ROOT/'classics158.json'
ROWS=json.loads(LOCK.read_text())

def git(src,*args):
    return subprocess.check_output(['git','-C',src,*args],text=True).strip()

def checkout(parent,row):
    src=parent/row['repo']
    if not src.exists():
        src.mkdir(parents=True)
        git(src,'init','-q')
        git(src,'fetch','-q','--depth=1',f"https://github.com/{row['owner']}/{row['repo']}.git",row['revision'])
        git(src,'checkout','-q','--detach','FETCH_HEAD')
    if git(src,'rev-parse','HEAD')!=row['revision'] or git(src,'rev-parse','HEAD^{tree}')!=row['tree']:
        raise RuntimeError('Unexpected core revision: '+str(src))
    if row.get('modules'):
        git(src,'submodule','update','--init','--depth','1')
        for path,sha in row['modules'].items():
            if git(src/path,'rev-parse','HEAD')!=sha or git(src/path,'status','--porcelain','--ignored'):
                raise RuntimeError('Unexpected submodule: '+path)
    if git(src,'status','--porcelain','--ignored'):
        raise RuntimeError('Dirty source: '+str(src))
    return src

def isolate_px68k(src):
    # PX68K normally writes SRAM and config in keropi next to the BIOS.
    # Keep ROM reads there, then switch its relative file API to this game.
    file=src/'libretro.c'
    data=file.read_text()
    for old,new in [
        ('sprintf(winx68k_ini, "%s%cconfig", retro_system_conf, SLASH);',
         'if (!retro_save_directory || strlen(retro_save_directory) + 32 >= MAX_PATH) return 1;\n'
         '   snprintf(winx68k_ini, sizeof(winx68k_ini), "%s%cpx68k.ini", retro_save_directory, SLASH);'),
        ('/* before moving to WinDraw_Init() */','file_setcd(retro_save_directory);'),
        ('sprintf(retro_system_conf, "%s%ckeropi", RETRO_DIR, SLASH);',
         'snprintf(retro_system_conf, sizeof(retro_system_conf), "%s%ckeropi", RETRO_DIR, SLASH);')
    ]:
        if data.count(old)!=1:
            raise RuntimeError("Unexpected PX68K storage layout")
        data=data.replace(old,new)
    file.write_text(data)

def combined_geolith(src):
    # A merged set can contain both the home and arcade BIOS. Prefer an
    # explicit AES set. The core still checks every required member on load.
    file=src/'libretro/libretro.c'
    data=file.read_text()
    anchor='systype ? "neogeo.zip" : "aes.zip");'
    if data.count(anchor)!=1:
        raise RuntimeError('Unexpected Geolith BIOS path')
    file.write_text(data.replace(anchor,anchor+"""
        if (systype == SYSTEM_AES) {
            FILE *aes = fopen(biospath, "rb");
            if (aes) fclose(aes);
            else snprintf(biospath, sizeof(biospath), "%s%cneogeo.zip", sysdir, pss);
        }"""))

def build(out,parent,ndk,abis,verify,keys=None):
    notices=out/'assets/licenses/retro'
    notices.mkdir(parents=True,exist_ok=True)
    shutil.copy(LOCK,notices)
    for key in keys or ROWS:
        row=ROWS[key]
        src=checkout(parent,row)
        for f in row['notices']:
            shutil.copy(src/f,notices/(key+'-'+f.replace('/','-')+'.txt'))
        for abi in abis:
            dest=out/'jni'/abi/('libforja_'+key+'.so')
            dest.parent.mkdir(parents=True,exist_ok=True)
            with tempfile.TemporaryDirectory() as tmp:
                tree=src
                if key in ('x68','neo'):
                    tree=shutil.copytree(src,Path(tmp)/key,ignore=shutil.ignore_patterns('.git'))
                    (isolate_px68k if key=='x68' else combined_geolith)(tree)
                subprocess.run([ndk/'ndk-build','-C',tree/row['jni'],'-j3','APP_ABI='+abi,
                    'APP_PLATFORM=android-29','APP_SUPPORT_FLEXIBLE_PAGE_SIZES=true','APP_LDFLAGS=-Wl,-z,max-page-size=16384',
                    'NDK_OUT='+tmp+'/obj','NDK_LIBS_OUT='+tmp+'/libs','APP_STL=c++_static'],check=True)
                shutil.copy(Path(tmp)/'libs'/abi/'libretro.so',dest)
            verify(key,dest,ndk/'toolchains/llvm/prebuilt/linux-x86_64/bin')

if __name__=='__main__':
    from build import verify
    parser=argparse.ArgumentParser()
    for name in ['output','sources','ndk']:parser.add_argument(name,type=Path)
    parser.add_argument('--abi',required=True)
    parser.add_argument('cores',nargs='*')
    args=parser.parse_args()
    build(args.output.resolve(),args.sources.resolve(),args.ndk.resolve(),[args.abi],verify,args.cores)

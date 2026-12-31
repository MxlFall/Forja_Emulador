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
                subprocess.run([ndk/'ndk-build','-C',src/row['jni'],'-j3','APP_ABI='+abi,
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

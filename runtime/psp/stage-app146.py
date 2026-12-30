#!/usr/bin/env python3
"""Build a private Android validation payload from pinned official sources.
Do not use reference XAPKs, historic PSP binaries, external firmware or games."""
import argparse, pathlib, shutil, hashlib, json, subprocess, sys
from build_proof_import import load_build
proof=load_build()
ROOT=pathlib.Path(__file__).resolve().parent

def main():
    p=argparse.ArgumentParser()
    p.add_argument('--ndk',type=pathlib.Path,required=True)
    p.add_argument('--work',type=pathlib.Path,required=True)
    p.add_argument('--output',type=pathlib.Path,required=True)
    p.add_argument('--jobs',type=int,default=4)
    p.add_argument('--vn',type=pathlib.Path,required=True)
    args=p.parse_args()
    ndk=args.ndk.resolve()
    work=args.work.resolve();out=args.output.resolve()
    work.mkdir(parents=True,exist_ok=False);out.mkdir(parents=True,exist_ok=False)
    tools=ndk/'toolchains/llvm/prebuilt/linux-x86_64/bin'
    # Fail in seconds before spending time compiling the three Android ABIs.
    native_test=work/'thread-lifecycle148'
    subprocess.run(['g++','-std=c++17','-pthread','-Wall','-Wextra','-Werror',str(ROOT/'tests/thread-lifecycle148.cpp'),'-o',str(native_test)],check=True)
    subprocess.run([str(native_test)],timeout=25,check=True)
    records={}
    for abi,(triple,_,_) in proof.TARGETS.items():
        folder=work/abi
        subprocess.run([sys.executable,str(ROOT/'build-proof140.py'),'--abi',abi,'--work',str(folder),'--ndk',str(ndk),'--jobs',str(args.jobs)],check=True)
        source=folder/'upstream'
        matches=list((folder/'core-build').rglob('ppsspp_libretro_android.so'))
        if len(matches)!=1:raise RuntimeError('PSP core unavailable')
        dest=out/'jni'/abi;dest.mkdir(parents=True)
        core=dest/'libforja_psp.so';shutil.copy2(matches[0],core)
        bridge=dest/'libforja_psp_bridge.so'
        subprocess.run([str(tools/(triple+'29-clang++')),'-std=c++17','-Wall','-Wextra','-Werror','-O2','-shared','-fPIC','-static-libstdc++','-Wl,-z,max-page-size=16384','-Wl,--no-undefined','-I'+str(source/'libretro/libretro-common/include'),str(ROOT/'jni145.cpp'),'-o',str(bridge),'-lEGL','-lGLESv3','-landroid','-ldl'],check=True)
        records[abi]={f.name:hashlib.file_digest(f.open('rb'),'sha256').hexdigest() for f in (core,bridge)}
        if len(records)==1:
            assets=out/'assets/psp/system/PPSSPP';assets.mkdir(parents=True)
            # Exact minimum proven by the original fixture; don't copy
            # arbitrary themes, music, firmware or reference APK assets.
            for name in ('compat.ini','compatvr.ini','knownfuncs.ini'):
                if (source/'assets'/name).is_file():shutil.copy2(source/'assets'/name,assets/name)
            if not (assets/'compat.ini').is_file():raise RuntimeError('Missing PSP assets')
            notices=out/'assets/licenses/psp';notices.mkdir(parents=True)
            shutil.copy2(source/'LICENSE.TXT',notices/'LICENSE.TXT')
            shutil.copy2(ROOT/'sources140.json',notices/'sources.json')
            for name in ('patch-libretro148.py','emu-thread148.inc'):
                shutil.copy2(ROOT/name,notices/name)
            for name in ('COPYING.LGPLv2.1','COPYING.GPLv2','LICENSE.md'):
                if (source/'ffmpeg'/name).is_file():shutil.copy2(source/'ffmpeg'/name,notices/('ffmpeg-'+name))
    # The Activity is present only in builds consuming the PSP native payload.
    # Keep the normal/legacy app manifest and its lint checks unchanged.
    import xml.etree.ElementTree as ET
    android='http://schemas.android.com/apk/res/android'
    ET.register_namespace('android',android)
    for name in ('AndroidManifest.xml','AndroidManifest-debug.xml'):
        file=args.vn/name
        manifest=ET.parse(file);app=manifest.getroot().find('application')
        if app is None:raise RuntimeError('Missing integrated application manifest')
        ET.SubElement(app,'activity',{f'{{{android}}}name':'com.mxlfall.forjaemulador.PspActivity146',f'{{{android}}}exported':'false',f'{{{android}}}screenOrientation':'sensorLandscape',f'{{{android}}}configChanges':'orientation|screenSize|keyboardHidden|uiMode'})
        manifest.write(file,encoding='utf-8',xml_declaration=True)
    (out/'assets/psp-payload146.json').write_text(json.dumps({'source':proof.LOCK,'abi':records,'status':'private-validation-only'},indent=2)+'\n')
if __name__=='__main__':main()

#!/usr/bin/env python3
"""Build the original pinned RGSS payload with the previous Forja pipeline.

Only debug validation: no permanent signing, release, old launcher, game
assets or test activity is distributed. The legacy source archive is immutable.
"""
import argparse
import hashlib
import importlib.util
import json
import os
from pathlib import Path
import re
import shutil
import subprocess
import sys
import tempfile
import zipfile

HERE=Path(__file__).resolve().parent
ROOT=HERE.parents[1]
LEGACY=HERE/"legacy-source"
LOCK=json.loads((LEGACY/"tools/rpgm-source-lock.json").read_text())
ABIS=("arm64-v8a","armeabi-v7a","x86_64")
LIBS=("libmkxp-z.so","libSDL2.so","libruby.so","libSDL2_image.so","libSDL2_ttf.so","libSDL2_sound.so","libopenal.so")
def sha(path):
    h=hashlib.sha256()
    with path.open("rb") as f:
        for block in iter(lambda:f.read(1024*1024),b""):h.update(block)
    return h.hexdigest()
def command_env(cwd,env):
    # Python cwd alone does not update PWD. The pinned vendor Makefile uses
    # ${PWD}/build-$(ABI) rather than CURDIR for all dependency prefixes.
    result=dict(os.environ if env is None else env)
    result["PWD"]=str(Path(cwd).resolve() if cwd is not None else Path.cwd().resolve())
    return result
def run(*args,cwd=None,env=None):
    subprocess.run([str(x) for x in args],cwd=cwd,env=command_env(cwd,env),check=True)
def capture(*args,cwd=None,env=None):
    return subprocess.check_output([str(x) for x in args],cwd=cwd,env=command_env(cwd,env),text=True)
def load(name,path):
    spec=importlib.util.spec_from_file_location(name,path)
    module=importlib.util.module_from_spec(spec);spec.loader.exec_module(module);return module
def inventory(root):
    result={}
    for p in sorted(root.rglob("*")):
        if p.is_symlink():raise RuntimeError("Unexpected symlink in RGSS payload: "+str(p))
        if p.is_file() and p.relative_to(root).as_posix()!="payload-manifest.json":
            result[p.relative_to(root).as_posix()]=sha(p)
    return result
def verify(root):
    record=json.loads((root/"payload-manifest.json").read_text())
    if record["upstream"]!=LOCK["upstream"] or record["abis"]!=list(ABIS) or record["source_lock_sha256"]!=sha(LEGACY/"tools/rpgm-source-lock.json"):raise RuntimeError("Unexpected RGSS payload origin")
    if record["files"]!=inventory(root):raise RuntimeError("RGSS payload hash mismatch")
    for abi in ABIS:
        data=json.loads((root/"metadata"/(abi+".json")).read_text())
        if data["upstream"]!=LOCK["upstream"] or data["dependencies"]!=LOCK["git_dependencies"]:raise RuntimeError("RGSS source revision mismatch "+abi)
        for name in LIBS:
            path=root/"lib"/abi/name
            with path.open("rb") as f:
                if f.read(4)!=b"\x7fELF":raise RuntimeError("Missing ELF "+str(path))
        s=capture("readelf","-Ws",root/"lib"/abi/"libSDL2.so")
        if "Java_com_forja_rgss_sdl_SDLActivity" not in s or "Java_org_libsdl_app_" in s:raise RuntimeError("SDL JNI isolation failed "+abi)
        if "Java_com_hatkid_mkxpz_MainActivity_forjaSetGain" not in capture("readelf","-Ws",root/"lib"/abi/"libmkxp-z.so"):
            raise RuntimeError("Missing RGSS audio bridge "+abi)
        m=capture("readelf","-h",root/"lib"/abi/"libmkxp-z.so")
        expected={"arm64-v8a":"AArch64","armeabi-v7a":"ARM","x86_64":"Advanced Micro Devices X86-64"}[abi]
        machine=re.search(r"Machine:\s*(.+)",m)
        if not machine or machine.group(1).strip()!=expected:raise RuntimeError("Wrong RGSS ABI: "+abi)
    if not (root/"java/com/forja/rgss/sdl/SDLActivity.java").is_file() or not (root/"LICENSE.mkxp-z").is_file() or not any(p.is_file() for p in (root/"notices").rglob("*")):raise RuntimeError("Incomplete RGSS Java or notices")
    print("Original RGSS payload verified: all three ABIs, hashes, JNI isolation, exact locked sources.",flush=True)
# mkxp-z uses one global OpenAL context in the isolated RGSS process.
# Change only listener gain, retaining the current value even when it is 0.
AUDIO_BRIDGE = r"""
#include <jni.h>
#include <al.h>
extern "C" JNIEXPORT jfloat JNICALL
Java_com_hatkid_mkxpz_MainActivity_forjaSetGain(JNIEnv *, jclass, jfloat target) {
    if (!alcGetCurrentContext() || target < 0.0f) return -1.0f;
    ALfloat previous = -1.0f, actual = -1.0f;
    alGetListenerf(AL_GAIN, &previous);
    if (previous < 0.0f) return -1.0f;
    alListenerf(AL_GAIN, target);
    alGetListenerf(AL_GAIN, &actual);
    return actual == target ? previous : -1.0f;
}
"""

def build(output):
    if output.exists():raise RuntimeError("RGSS output already exists")
    sys.dont_write_bytecode=True
    sdk=Path(os.environ["ANDROID_HOME"])
    ndk=sdk/"ndk/25.2.9519653"
    manager=sdk/"cmdline-tools/latest/bin/sdkmanager"
    if not manager.is_file():manager=sorted(sdk.glob("cmdline-tools/*/bin/sdkmanager"))[-1]
    env=dict(os.environ,ANDROID_NDK_HOME=str(ndk),ARCH="linux-x86_64")
    env["PATH"]=str(ndk/"toolchains/llvm/prebuilt/linux-x86_64/bin")+os.pathsep+env["PATH"]
    run(manager,"--install","ndk;25.2.9519653",env=env)
    # A disposable copy permits the old scripts to use their original relative paths.
    # Never modify the pinned legacy files or the original GitHub repository.
    with tempfile.TemporaryDirectory(prefix="forja-rgss-native-",dir=os.environ.get("RUNNER_TEMP")) as temp:
        work=Path(temp);shadow=work/"legacy";up=work/"upstream-mkxp";matrix=work/"matrix"
        shutil.copytree(LEGACY,shadow,ignore=shutil.ignore_patterns("__pycache__"))
        vn=load("vn_art",ROOT/"runtime/vn/port_controls.py")
        pack_hash=vn.stage_art(shadow/"app/src/main")
        pack=shadow/"app/src/main/assets/forja-art/Forja_Botoes.zip"
        with zipfile.ZipFile(pack) as z:
            (shadow/"forja-oval.png").write_bytes(z.read("14_forja/forja.png"))
        # Keep original art adapter and substitute only the new approved catalog format/hash.
        helper=(ROOT/"runtime/vn/legacy-source/tools/forja_runtime_art.py").read_text(encoding="utf-8")
        helper,n=re.subn(r'SHA256 = "[0-9a-f]{64}"','SHA256 = "'+pack_hash+'"',helper)
        if n!=1:raise RuntimeError("Old art adapter hash anchor changed")
        old='catalog = json.loads(archive.read("catalogo.json"))["arquivos"]'
        if helper.count(old)!=1:raise RuntimeError("Old art catalog anchor changed")
        (shadow/"tools/forja_runtime_art.py").write_text(helper.replace(old,"catalog = set(archive.namelist())"),encoding="utf-8")
        run("git","init",up)
        run("git","-C",up,"remote","add","origin","https://github.com/BookerRues9/mkxp-z-android-reworked.git")
        run("git","-C",up,"fetch","--depth","1","origin",LOCK["upstream"])
        run("git","-C",up,"checkout","--detach","FETCH_HEAD")
        if capture("git","-C",up,"rev-parse","HEAD").strip()!=LOCK["upstream"]:raise RuntimeError("Wrong mkxp-z source")
        for line in capture("python3","tools/deps.py","ci-env",cwd=up).splitlines():
            key,sep,value=line.partition("=")
            if sep and re.fullmatch(r"[A-Z][A-Z0-9_]*",key):
                env[key]=value
        # The old probe APK is not needed: compile the exact same NDK
        # Android.mk directly, independent of the upstream AGP/SDK versions.
        # Final Android Java and resource checks remain in the new Forja build.
        fixtures=work/"fixtures";matrix.mkdir()
        run("ruby",shadow/"tests/rpgm_fixture.rb",fixtures,cwd=shadow,env=env)
        notices=work/"notices"
        for abi in ABIS:
            print("::group::Original RGSS build "+abi,flush=True)
            run("git","-C",up,"reset","--hard",LOCK["upstream"])
            run("git","-C",up,"clean","-ffdx")
            run("bash",shadow/"tools/rpgm_fetch_iconv.sh",up,cwd=shadow,env=env)
            run("bash",up/"app/jni/get_deps.sh",cwd=shadow,env=env)
            run("python3",shadow/"tools/rpgm_source_audit.py","verify",up,cwd=shadow,env=env)
            if abi==ABIS[0]:
                # Preserve actual notices with the debug payload; release remains blocked.
                sys.path.insert(0,str(shadow/"tools"))
                collector=load("rgss_notices",shadow/"tools/rpgm_private_sources.py")
                collector.notices(up,notices/"mkxp-z-android")
                for name in sorted(LOCK["git_dependencies"]):
                    collector.notices(up/"app/jni"/name,notices/name)
                for name,links in LOCK["required_submodules"].items():
                    for rel in links:collector.notices(up/"app/jni"/name/rel,notices/name/rel)
                collector.notices(up/"app/jni/libiconv",notices/"libiconv",False)
            jni=up/"app/jni"
            run("make","ABI="+abi,"PWD="+str(jni),cwd=jni,env=env)
            prefix=jni/("build-"+abi)/"lib"
            required=("libopenal.so","libruby.so","libpixman-1.a","libiconv.a","libcrypto.a","libssl.a")
            missing=[name for name in required if not (prefix/name).is_file()]
            if missing:raise RuntimeError("Native dependencies missing under "+str(prefix)+": "+str(missing))
            run("sh","make_xxd.sh",cwd=up/"app/jni/mkxp-z",env=env)
            run("python3",shadow/"tools/rpgm_prepare.py",up,abi,cwd=shadow,env=env)
            run("python3",shadow/"tools/rpgm_smoke_prepare.py",up,fixtures,cwd=shadow,env=env)
            with (jni/"mkxp-z/src/main.cpp").open("a",encoding="utf-8") as source:
                source.write(AUDIO_BRIDGE)
            native_out=work/("ndk-libs-"+abi)
            native_obj=work/("ndk-obj-"+abi)
            # Use the original NDK files, including ABI-specific minimum API,
            # release optimizations, static STL and 16 KiB page alignment.
            run(ndk/"ndk-build","-j"+str(os.cpu_count() or 2),
                "NDK_PROJECT_PATH="+str(up/"app"),
                "APP_BUILD_SCRIPT="+str(jni/"Android.mk"),
                "NDK_APPLICATION_MK="+str(jni/"Application.mk"),
                "APP_ABI="+abi,"NDK_OUT="+str(native_obj),
                "NDK_LIBS_OUT="+str(native_out),"NDK_DEBUG=0",
                cwd=up/"app",env=env)
            libs=sorted((native_out/abi).glob("*.so"))
            if not set(LIBS).issubset({f.name for f in libs}):
                raise RuntimeError("Incomplete original native payload for "+abi)
            # The existing stage helper consumes ZIP lib/<ABI> entries only.
            # Provide a native-only ZIP, not an APK or an old application.
            archive=work/("native-"+abi+".zip")
            with zipfile.ZipFile(archive,"w",compression=zipfile.ZIP_STORED) as z:
                for lib in libs:
                    z.write(lib,"lib/"+abi+"/"+lib.name)
            run("python3",shadow/"tools/rpgm_integrated_lab.py","stage",up,archive,matrix/("rgss-payload-"+abi),abi,cwd=shadow,env=env)
            archive.unlink()
            shutil.rmtree(native_obj)
            shutil.rmtree(native_out)
            print("::endgroup::",flush=True)
        merged=work/"merged"
        run("python3",shadow/"tools/rpgm_integrated_lab.py","merge",matrix,merged,cwd=shadow,env=env)
        shutil.rmtree(merged/"assets/forja-smoke")
        shutil.rmtree(merged/"java/com/hatkid")
        (merged/"assets/forja-rpg-save-router.rb").unlink()
        shutil.copytree(notices,merged/"notices")
        (merged/"payload-manifest.json").write_text(json.dumps({"upstream":LOCK["upstream"],"abis":list(ABIS),"source_lock_sha256":sha(LEGACY/"tools/rpgm-source-lock.json"),"control_art_sha256":pack_hash,"files":inventory(merged),"distribution_approved":False},indent=2,sort_keys=True))
        verify(merged)
        shutil.copytree(merged,output)
    verify(output)
if __name__=="__main__":
    p=argparse.ArgumentParser();p.add_argument("mode",choices=("build","verify"));p.add_argument("output",type=Path);a=p.parse_args()
    if a.mode=="build":build(a.output.resolve())
    else:verify(a.output.resolve())

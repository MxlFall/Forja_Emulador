#!/usr/bin/env python3
"""Stage and inject a multi-ABI RGSS test payload into the Ren'Py APK.
Never used by the permanent-signing workflow. No arbitrary game launch.
"""
import hashlib
import json
import os
import pathlib
import re
import shutil
import sys
import xml.etree.ElementTree as ET
import zipfile

ROOT=pathlib.Path(__file__).resolve().parents[1]
SUPPORTED_ABIS=("arm64-v8a","armeabi-v7a","x86_64")
ABIS=tuple(os.environ.get("FORJA_RGSS_LAB_ABIS",",".join(SUPPORTED_ABIS)).split(","))
if not ABIS or not set(ABIS).issubset(SUPPORTED_ABIS) or "x86_64" not in ABIS:raise RuntimeError("Invalid laboratory ABI set")

def stage(upstream, apk, output, abi):
    if abi not in ABIS:raise RuntimeError("Unexpected ABI: "+abi)
    upstream=pathlib.Path(upstream)
    output=pathlib.Path(output)
    output.mkdir(parents=True,exist_ok=False)
    java=upstream/"app/src/main/java"
    shutil.copytree(java/"com/forja/rgss/sdl",output/"java/com/forja/rgss/sdl")
    dest=output/"java/com/hatkid/mkxpz"
    dest.mkdir(parents=True)
    shutil.copy2(ROOT/"runtime/rpgm/ForjaIntegratedLabActivity.java",dest/"MainActivity.java")
    for name in ("ForjaSmokeActivity.java","ForjaRpgControls.java"):
        shutil.copy2(java/"com/hatkid/mkxpz"/name,dest/name)
    shutil.copytree(upstream/"app/src/main/assets/forja-smoke",output/"assets/forja-smoke")
    shutil.copytree(upstream/"app/src/main/assets/forja-rpg-buttons",output/"assets/forja-rpg-buttons")
    shutil.copy2(upstream/"LICENSE",output/"LICENSE.mkxp-z")
    router=output/"assets/forja-rpg-save-router.rb"
    router.write_bytes((ROOT/"runtime/forja_rpg_saves.rb").read_bytes()+b"\n"+(ROOT/"runtime/forja_rpg_translations.rb").read_bytes()+b"\n"+(ROOT/"runtime/rpgm/forja_dialogue_mask_experiment.rb").read_bytes())
    # Record the exact dependency revisions resolved by the upstream build.
    import subprocess
    source_info={"upstream":subprocess.check_output(["git","-C",str(upstream),"rev-parse","HEAD"],text=True).strip(),"dependencies":{}}
    jni=upstream/"app/jni"
    for child in sorted(jni.iterdir()):
        if (child/".git").exists():
            source_info["dependencies"][child.name]=subprocess.check_output(["git","-C",str(child),"rev-parse","HEAD"],text=True).strip()
    source_info["declared"]=json.loads((upstream/"deps.json").read_text())
    metadata=output/"metadata";metadata.mkdir()
    (metadata/(abi+".json")).write_text(json.dumps(source_info,indent=2))
    with zipfile.ZipFile(apk) as z:
        names=[n for n in z.namelist() if re.fullmatch(r"lib/"+re.escape(abi)+r"/lib[\w.-]+\.so",n)]
        if not {"lib/"+abi+"/"+name for name in ("libmkxp-z.so","libSDL2.so","libruby.so","libSDL2_image.so","libSDL2_ttf.so","libSDL2_sound.so","libopenal.so")}.issubset(names):
            raise RuntimeError("Missing native RGSS payload")
        for name in names:
            target=output/name
            target.parent.mkdir(parents=True,exist_ok=True)
            target.write_bytes(z.read(name))
    print("Staged isolated RGSS test payload for "+abi,flush=True)

def merge(inputs,output):
    """Merge only byte-identical shared files, never overwrite a conflicting binary."""
    inputs=pathlib.Path(inputs)
    output=pathlib.Path(output)
    output.mkdir(parents=True,exist_ok=False)
    for abi in ABIS:
        source=inputs/("rgss-payload-"+abi)
        if not (source/"lib"/abi/"libmkxp-z.so").is_file():
            raise RuntimeError("Missing matrix payload for "+abi)
        for item in sorted(source.rglob("*")):
            if not item.is_file():continue
            target=output/item.relative_to(source)
            target.parent.mkdir(parents=True,exist_ok=True)
            if target.exists():
                if item.read_bytes()!=target.read_bytes():raise RuntimeError("Matrix shared file mismatch: "+str(target))
            else:shutil.copy2(item,target)
    print("Merged selected ABIs: "+", ".join(ABIS),flush=True)

def private_candidate():
    return os.environ.get("FORJA_RGSS_PRIVATE_CANDIDATE") == "1"

def patch_rgss_keyboard(source):
    """Patch only the pinned SDL Java bridge; existing native JNI symbols remain unchanged."""
    def replace(old,new):
        nonlocal source
        if source.count(old)!=1:
            raise RuntimeError("Unexpected SDL keyboard anchor: "+old[:80])
        source=source.replace(old,new,1)
    anchor="    public static boolean isScreenKeyboardShown()"
    replace(anchor, """    protected boolean forjaUseInternalKeyboard(){return false;}
    protected boolean forjaInternalKeyboardVisible(){return false;}
    protected void forjaTextInputChanged(boolean active){}
    public static boolean forjaSendText(String value){
        if(value==null||value.isEmpty())return false;
        if("\\b".equals(value)||"\\n".equals(value)){
            int code="\\b".equals(value)?KeyEvent.KEYCODE_DEL:KeyEvent.KEYCODE_ENTER;
            onNativeKeyDown(code);onNativeKeyUp(code);return true;
        }
        if(!mScreenKeyboardShown||mTextEdit==null){
            // Standard RGSS name-entry menus use game buttons, not SDL text fields.
            // A manually opened keyboard may still provide supported ASCII keys.
            if(value.length()!=1||value.charAt(0)>=128)return false;
            SDLInputConnection.nativeGenerateScancodeForUnichar(value.charAt(0));return true;
        }
        for(int i=0;i<value.length();i++)if(value.charAt(i)<128)
            SDLInputConnection.nativeGenerateScancodeForUnichar(value.charAt(i));
        SDLInputConnection.nativeCommitText(value,1);return true;
    }

"""+anchor)
    replace("        InputMethodManager imm = (InputMethodManager) SDL.getContext().getSystemService(Context.INPUT_METHOD_SERVICE);\n        return imm.isAcceptingText();",
            "        if(mSingleton!=null&&mSingleton.forjaUseInternalKeyboard())return mSingleton.forjaInternalKeyboardVisible();\n        InputMethodManager imm = (InputMethodManager) SDL.getContext().getSystemService(Context.INPUT_METHOD_SERVICE);\n        return imm.isAcceptingText();")
    replace("            imm.showSoftInput(mTextEdit, 0);\n\n            mScreenKeyboardShown = true;",
            "            mScreenKeyboardShown = true;\n            if(mSingleton!=null&&mSingleton.forjaUseInternalKeyboard())imm.hideSoftInputFromWindow(mTextEdit.getWindowToken(),0);\n            else imm.showSoftInput(mTextEdit, 0);\n            if(mSingleton!=null)mSingleton.forjaTextInputChanged(true);")
    replace("                    mScreenKeyboardShown = false;\n\n                    mSurface.requestFocus();",
            "                    mScreenKeyboardShown = false;\n                    if(mSingleton!=null)mSingleton.forjaTextInputChanged(false);\n\n                    mSurface.requestFocus();")
    return source

def install(project, app):
    candidate=private_candidate()
    if candidate and set(ABIS)!=set(SUPPORTED_ABIS):
        raise RuntimeError("Private candidate requires all three ABIs")
    payload=pathlib.Path(os.environ["FORJA_RGSS_LAB_DIR"])
    # Fail rather than overwrite any engine library, Java class or asset.
    for src in (payload/"java").rglob("*.java"):
        if candidate and src.name=="ForjaSmokeActivity.java":
            continue
        dest=app/"java"/src.relative_to(payload/"java")
        if dest.exists():raise RuntimeError("Java collision: "+str(dest))
        dest.parent.mkdir(parents=True,exist_ok=True)
        if candidate and src.relative_to(payload/"java").as_posix()=="com/hatkid/mkxpz/MainActivity.java":
            shutil.copy2(ROOT/"runtime/rpgm/ForjaPrivateActivity.java",dest)
        else:
            shutil.copy2(src,dest)
    if candidate:
        sdl=app/"java/com/forja/rgss/sdl/SDLActivity.java"
        if not sdl.is_file():raise RuntimeError("Missing pinned SDL text bridge")
        sdl.write_text(patch_rgss_keyboard(sdl.read_text()),encoding="utf-8")
        shared=app/"java/com/hatkid/mkxpz/ForjaRpgSharedControls.java"
        if shared.exists():raise RuntimeError("Shared RGSS controls collision")
        shutil.copy2(ROOT/"runtime/rpgm/ForjaRpgSharedControls.java",shared)
    for src in (payload/"lib").glob("*/*.so"):
        rel=src.relative_to(payload/"lib")
        for root in project.rglob("jniLibs"):
            if (root/rel).exists():raise RuntimeError("Native library collision: "+str(rel))
        dest=app/"jniLibs"/rel
        dest.parent.mkdir(parents=True,exist_ok=True)
        shutil.copy2(src,dest)
    if not candidate:
        shutil.copy2(ROOT/"runtime/rpgm/ForjaDirectSmokeActivity.java",app/"java/com/hatkid/mkxpz/ForjaDirectSmokeActivity.java")
    assets=app/"assets"
    if (assets/"forja-smoke").exists():raise RuntimeError("Asset collision")
    if not candidate:
        shutil.copytree(payload/"assets/forja-smoke",assets/"forja-smoke")
    shutil.copytree(payload/"assets/forja-rpg-buttons",assets/"forja-rpg-buttons")
    shutil.copy2(payload/"assets/forja-rpg-save-router.rb",assets/"forja-rpg-save-router.rb")
    shutil.copy2(payload/"LICENSE.mkxp-z",assets/"LICENSE.mkxp-z")
    manifest=app/"AndroidManifest.xml"
    tree=ET.parse(manifest)
    ns="{http://schemas.android.com/apk/res/android}"
    application=tree.getroot().find("application")
    ET.SubElement(application,"activity",{ns+"name":"com.hatkid.mkxpz.MainActivity",ns+"exported":"false",
        ns+"process":":rgss",ns+"screenOrientation":"sensorLandscape",ns+"launchMode":"singleTask",
        ns+"configChanges":"orientation|screenSize|keyboardHidden|keyboard|uiMode|screenLayout|smallestScreenSize",
        ns+"theme":"@android:style/Theme.DeviceDefault.NoActionBar.Fullscreen"})
    if not candidate:
        ET.SubElement(application,"activity",{ns+"name":"com.hatkid.mkxpz.ForjaSmokeActivity",ns+"exported":"true"})
        ET.SubElement(application,"activity",{ns+"name":"com.hatkid.mkxpz.ForjaDirectSmokeActivity",ns+"exported":"true"})
    else:
        # Gradle owns the release debug flag. Hardcoding it in the XML
        # triggers Android lint HardcodedDebugMode even when false.
        application.attrib.pop(ns+"debuggable",None)
        # Include exact native notice files, not only the top-level GPL text.
        source=pathlib.Path(os.environ["FORJA_RGSS_SOURCE_DIR"])
        shutil.copytree(source/"notices",assets/"forja-rgss-notices")
        shutil.copy2(ROOT/"tools/rpgm-source-lock.json",assets/"forja-rgss-source-lock.json")
    tree.write(manifest,encoding="utf-8",xml_declaration=True)
    gradle=project/"app/build.gradle"
    with gradle.open("a",encoding="utf-8") as out:
        out.write("\nandroid { buildTypes { release { debuggable "+("false" if candidate else "true")+" } } }\n")

def verify(apk,payload):
    payload=pathlib.Path(payload)
    with zipfile.ZipFile(apk) as z:
        names=set(z.namelist())
        required={"lib/"+abi+"/"+name for abi in ABIS for name in ("librenpython.so","librenpython7.so","libmkxp-z.so")}
        required.update({"assets/forja-common.zip","assets/forja7/private.mp3","assets/forja-rpg-buttons/forja-oval.png","assets/forja-oval.png","assets/LICENSE.mkxp-z"})
        if private_candidate():
            required.add("assets/forja-rgss-source-lock.json")
            if any(n.startswith("assets/forja-smoke/") for n in names):
                raise RuntimeError("Fixture assets in private candidate")
            if not any(n.startswith("assets/forja-rgss-notices/") for n in names):
                raise RuntimeError("Missing native license notices")
        else:
            required.add("assets/forja-smoke/rgss1/Data/Scripts.rxdata")
        required.update({"assets/forja-modern-save.js","assets/forja-rpg-save-router.rb"})
        if not required.issubset(names):raise RuntimeError("Missing VN or RGSS test assets: "+str(required-names))
        if z.read("assets/forja-modern-save.js")!=(ROOT/"app/src/main/assets/forja-modern-save.js").read_bytes():
            raise RuntimeError("MV/MZ bridge changed")
        if z.read("assets/forja-rpg-save-router.rb")!=(payload/"assets/forja-rpg-save-router.rb").read_bytes():
            raise RuntimeError("RGSS translation/save router changed")
        libs={}
        for src in (payload/"lib").glob("*/*.so"):
            name="lib/"+src.relative_to(payload/"lib").as_posix()
            if name not in names:raise RuntimeError("Missing RGSS library: "+name)
            # Android Gradle may strip symbols; require a nonempty ELF.
            content=z.read(name)
            if not content.startswith(b"\x7fELF"):raise RuntimeError("Not ELF: "+name)
            libs[name]=hashlib.sha256(content).hexdigest()
        if z.read("assets/forja-rpg-buttons/forja-oval.png")!=z.read("assets/forja-oval.png") or z.read("assets/forja-oval.png")!=(ROOT/"forja-oval.png").read_bytes():
            raise RuntimeError("Forja original oval PNG differs between engines")
        report={"status":"combined APK packaged, not device-tested","rgss_abis":list(ABIS),"libraries":libs,"release":False,"private_candidate":private_candidate(),
                "dependency_revisions":{abi:json.loads((payload/"metadata"/(abi+".json")).read_text()) for abi in ABIS}}
        pathlib.Path("rpgm-combined-report.json").write_text(json.dumps(report,indent=2))
        print(json.dumps(report,indent=2))

if __name__=="__main__":
    if sys.argv[1]=="stage":stage(*sys.argv[2:])
    elif sys.argv[1]=="verify":verify(*sys.argv[2:])
    elif sys.argv[1]=="merge":merge(*sys.argv[2:])
    else:raise RuntimeError("Unknown command")

#!/usr/bin/env python3
"""Stage a generated RAPT library and isolated runtime assets for Forja debug integration."""
import argparse
import hashlib
import io
import json
from pathlib import Path
import shutil
import subprocess
import xml.etree.ElementTree as ET
import zipfile
import port_controls

NS = "{http://schemas.android.com/apk/res/android}"
ABIS = ("arm64-v8a", "armeabi-v7a", "x86_64")

def replace(source, old, new):
    if source.count(old) != 1:
        raise RuntimeError("Unexpected Java upstream anchor: " + old)
    return source.replace(old, new, 1)

ENV = r'''
        try {
            android.util.Log.i("ForjaVN","Preparing launch environment");
            File game = new File(getIntent().getStringExtra("forja_game_dir")).getCanonicalFile();
            File save = new File(getIntent().getStringExtra("forja_save_dir")).getCanonicalFile();
            File data = new File(getFilesDir(),"vn-data").getCanonicalFile();
            String engine=this instanceof ForjaLegacyActivity ? "RenPy7" : "RenPy8";
            boolean privateSave=save.getPath().startsWith(data.getPath()+File.separator) &&
                "Saves".equals(save.getName()) && engine.equals(save.getParentFile().getName()) &&
                save.getParentFile().getParentFile().getName().matches("[0-9a-f]{64}");
            boolean directSave=com.mxlfall.forjaemulador.ForjaDiagnostics116.directVn110(save,engine,"Saves");
            if (!game.isDirectory() || !game.canRead() || !(directSave||privateSave&&!"shared".equals(getIntent().getStringExtra("forja_storage_mode139"))))
                throw new java.io.IOException("Invalid Forja VN launch");
            boolean single=directSave && engine.equals(save.getName());
            File slots = (single ? new File(save.getParentFile().getParentFile(),"Slots/"+engine)
                                 : new File(save.getParentFile(),"Slots")).getCanonicalFile();
            File logs = new File(save.getParentFile(),"logs").getCanonicalFile();
            if ((single ? !com.mxlfall.forjaemulador.ForjaDiagnostics116.directVn110(slots,engine,"Slots")
                        : !slots.getParentFile().equals(save.getParentFile())) || !logs.getParentFile().equals(save.getParentFile()))
                throw new java.io.IOException("Invalid VN data path");
            for (File f : new File[]{save,slots,logs}) {
                if ((!f.isDirectory() && !f.mkdirs()) || !f.canRead() || !f.canWrite())
                    throw new java.io.IOException("VN data unavailable");
            }
            String sessionId=getIntent().getStringExtra("forja_workspace_id109");
            if(sessionId!=null){
                if(!sessionId.matches("vn-session-[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}")||
                   !"game".equals(game.getName())||!sessionId.equals(game.getParentFile().getName())||
                   !"vn-work".equals(game.getParentFile().getParentFile().getName()))
                    throw new java.io.IOException("Invalid VN workspace lease");
                File leases=new File(getFilesDir(),"vn-leases");
                if(!leases.isDirectory()&&!leases.mkdirs())throw new java.io.IOException("VN lease unavailable");
                File lease=new File(leases.getCanonicalFile(),sessionId+".lock");
                if(!lease.equals(lease.getCanonicalFile()))throw new java.io.IOException("Invalid VN lease");
                forjaWorkspaceHandle109=new java.io.RandomAccessFile(lease,"rw");
                forjaWorkspaceLock109=forjaWorkspaceHandle109.getChannel().tryLock();
                if(forjaWorkspaceLock109==null)throw new java.io.IOException("VN workspace already running");
                if(!game.isDirectory()||!game.canRead())throw new java.io.IOException("VN workspace no longer available");
            }
            com.mxlfall.forjaemulador.ForjaDiagnostics116.attachVnLogs(this,logs);
            forjaSessionLogs=logs;
            nativeSetEnv("FORJA_LAUNCH_EPOCH",Double.toString(System.currentTimeMillis()/1000.0));
            com.mxlfall.forjaemulador.ForjaDiagnostics116.install(this,"vn");
            com.mxlfall.forjaemulador.ForjaDiagnostics116.record(this,"vn","Diretórios e sessão Ren’Py preparados");
            boolean extractOnly=getIntent().getBooleanExtra("forja_extract_only",false);
            if(extractOnly){
                File temporary=new File(getCacheDir(),"vn-extract-"+java.util.UUID.randomUUID());
                save=new File(temporary,"Saves");slots=new File(temporary,"Slots");
                if(!save.mkdirs()||!slots.mkdirs())throw new java.io.IOException("VN extraction data unavailable");
            }
            nativeSetEnv("FORJA_EXTRACT_ONLY",extractOnly?"1":"");
            nativeSetEnv("FORJA_GAME_DIR",game.getPath());
            nativeSetEnv("FORJA_SAVE_DIR",save.getPath());
            nativeSetEnv("FORJA_SLOT_DIR",slots.getPath());
            nativeSetEnv("FORJA_CONTENT",getIntent().getStringExtra("forja_content")==null?"":getIntent().getStringExtra("forja_content"));
            nativeSetEnv("FORJA_LOG_DIR",logs.getPath());
            nativeSetEnv("ANDROID_PUBLIC",logs.getPath());
            nativeSetEnv("ANDROID_OLD_PUBLIC",logs.getPath());
            nativeSetEnv("FORJA_COMMON_DIR",installForjaCommon().getPath());
        } catch (java.io.IOException | RuntimeException error) {
            android.util.Log.e("ForjaVN","Launch environment failed",error);
            com.mxlfall.forjaemulador.ForjaDiagnostics116.failure(this,"vn",error);
            throw new IllegalStateException("Forja VN launch preparation failed",error);
        }
'''
PRIVATE = r'''
        File forjaPrivate = new File(getFilesDir(), this instanceof ForjaLegacyActivity ? "vn-runtime/7.8.7/private" : "vn-runtime/8.5.0/private").getCanonicalFile();
'''
# getCanonicalFile throws checked IOException; use trusted internal constant paths here.
PRIVATE = PRIVATE.replace(".getCanonicalFile()", "")
PRIVATE += r'''
        if (!forjaPrivate.isDirectory() && !forjaPrivate.mkdirs()) throw new IllegalStateException("VN private directory unavailable");
        unpackData(this instanceof ForjaLegacyActivity ? "forja7_private" : "private",forjaPrivate);
'''
COMMON = r'''
    // Retain the lease until the SDL process actually exits, not merely until
    // the Activity returns a result while native threads may still access files.
    private volatile File forjaSessionLogs;
    private String forjaAssetVersion(String asset) throws java.io.IOException {
        try (java.io.BufferedReader in=new java.io.BufferedReader(new java.io.InputStreamReader(getAssets().open(asset),"UTF-8"))) {
            String version=in.readLine();
            if(version==null||!version.matches("[0-9a-f]{64}"))throw new java.io.IOException("Invalid runtime asset version");
            return version;
        }
    }
    private java.io.RandomAccessFile forjaWorkspaceHandle109;
    private java.nio.channels.FileLock forjaWorkspaceLock109;
    private File installForjaCommon() throws java.io.IOException {
        boolean legacy = this instanceof ForjaLegacyActivity;
        File root = new File(getFilesDir(), legacy ? "vn-runtime/7.8.7/common" : "vn-runtime/8.5.0/common").getCanonicalFile();
        File ready = new File(root,".forja-controls-"+forjaAssetVersion(legacy?"forja7/controls.sha256":"forja8/controls.sha256"));
        if (ready.isFile() && new File(root,"zz_forja_controls.rpy").isFile() &&
            (new File(root,"_errorhandling.rpym").isFile() || new File(root,"_errorhandling.rpymc").isFile())) return root;
        // Remove old version markers before replacing files, so a failed install
        // never certifies a partial update and a downgrade can refresh the script.
        File[] markers=root.listFiles((dir,name)->name.startsWith(".forja-controls-"));
        if(markers!=null)for(File marker:markers)if(!marker.delete())throw new java.io.IOException("Cannot refresh VN common marker");
        if (!root.isDirectory() && !root.mkdirs()) throw new java.io.IOException("VN common unavailable");
        byte[] buffer = new byte[65536]; int count=0; long total=0;
        try (java.util.zip.ZipInputStream zip = new java.util.zip.ZipInputStream(getAssets().open(legacy ? "forja7/common.zip" : "forja8/common.zip"))) {
            java.util.zip.ZipEntry entry;
            while ((entry=zip.getNextEntry())!=null) {
                if (++count>20000) throw new java.io.IOException("VN common entry limit");
                File target = new File(root,entry.getName()).getCanonicalFile();
                if (!target.getPath().startsWith(root.getPath()+File.separator)) throw new java.io.IOException("VN common unsafe path");
                File folder = entry.isDirectory()?target:target.getParentFile();
                if (!folder.isDirectory() && !folder.mkdirs()) throw new java.io.IOException("VN common directory failed");
                if (!entry.isDirectory()) try (java.io.OutputStream out = new java.io.FileOutputStream(target)) {
                    int n;
                    while ((n=zip.read(buffer))!=-1) {
                        total+=n;
                        if(total>512L*1024*1024)throw new java.io.IOException("VN common size limit");
                        out.write(buffer,0,n);
                    }
                }
                zip.closeEntry();
            }
        }
        if (!new File(root,"_errorhandling.rpym").isFile() && !new File(root,"_errorhandling.rpymc").isFile()) throw new java.io.IOException("VN common missing error handler");
        new File(root,"zz_forja_controls.rpyc").delete();
        if (!ready.createNewFile() && !ready.isFile()) throw new java.io.IOException("VN common marker failed");
        return root;
    }
'''

def local_assets_only(source, constants):
    # The shared RAPT 8.5.0 activity is consumed as a standalone AAR. Android
    # resolves its listener interface even when the APK has no Play packs.
    if constants.count("public static String assetPacks[ ] = { };") != 1:
        raise RuntimeError("Forja requires a local RAPT build without Play asset packs")

    def omit(text, start, end, replacement=""):
        if text.count(start) != 1 or text.count(end) != 1:
            raise RuntimeError("Unexpected RAPT asset delivery block: " + start)
        first = text.index(start)
        return text[:first] + replacement + text[text.index(end, first):]

    source = replace(source, " implements AssetPackStateUpdateListener", "")
    source = omit(source, "import com.google.android.play.core.assetpacks.*;",
                  "public class PythonSDLActivity")
    # Keep local extraction, the normal presplash and the SDL lifecycle.
    source = omit(source, '        if (!mAllPacksReady) {\n            Log.i("python",',
                  '        Log.v("python", "Finished preparePython.");')
    source = omit(source, "    boolean mAllPacksReady = false;",
                  "    @Override\n    protected void onCreate(")
    source = omit(source, "        boolean allPacksReady = true;\n\n        if (Constants.assetPacks",
                  "        // Show the presplash.", '        String bitmapFilename = "android-presplash";\n\n')
    source = omit(source, "        if (!mAllPacksReady) {", "    }\n\n    /**\n     * Called by Ren'Py to hide")
    source = omit(source, "                if (mActivity.mProgressBar != null) {",
                  "            }\n        });\n    }\n\n    @Override\n    protected void onDestroy")
    return omit(source, "    HashMap<String, AssetPackState> assetPackStates", "    // Support public APIs.")

def verify_runtime_classes(data):
    with zipfile.ZipFile(io.BytesIO(data)) as classes:
        for name in ("PythonSDLActivity", "ForjaLegacyActivity"):
            classes.getinfo("org/renpy/android/" + name + ".class")
        for name in classes.namelist():
            if name.endswith(".class") and b"com/google/android/play/core/assetpacks/" in classes.read(name):
                raise RuntimeError("Unexpected Play asset delivery dependency in " + name)

def stage_private_version(module, payload, expected, generation):
    # RAPT writes private_version to the probe app, outside the library.
    # Use the exact packaged bootstrap's digest as the extraction cache key.
    with payload.open("rb") as stream:
        version = hashlib.file_digest(stream, "sha256").hexdigest()
    if version != expected:
        raise RuntimeError(f"RenPy {generation} private payload changed after preparation")
    values = module / "src/main/res/values"
    values.mkdir(parents=True, exist_ok=True)
    key = "forja7_private" if generation=="7" else "private"
    (values / f"forja_{key}.xml").write_text(
        f'<resources><string name="{key}_version" translatable="false">'
        + version + '</string></resources>\n', encoding="utf-8")

def stage_presplash(assets):
    """RAPT shares a single presplash between the two activities. Leave the bottom for live progress."""
    import cairosvg
    root = Path(__file__).resolve().parents[2]
    ref = json.loads((root / "scripts/hatchable-v50-reference.json").read_text())
    canvas = ET.fromstring('<svg xmlns="http://www.w3.org/2000/svg" width="960" height="540">'
                           '<rect width="960" height="540" fill="#141414"/></svg>')
    for name, expected, y, width, height in (
        ("forja-logo.svg", ref["approvedBrandAssets"]["assets/logos/forja-logo.svg"], 86, 166, 174),
        ("forja-wordmark.svg", ref["originalDesignWordmarkHash"], 278, 216, 86),
    ):
        data = (root / "app/src/main/assets/assets/logos" / name).read_bytes()
        if hashlib.sha256(data).hexdigest() != expected:
            raise RuntimeError("Unexpected Forja artwork: " + name)
        vector = ET.fromstring(data)
        vector.attrib.update(x=str((960-width)//2), y=str(y), width=str(width), height=str(height), fill="#d6b25a")
        canvas.append(vector)
    png = cairosvg.svg2png(bytestring=ET.tostring(canvas))
    (assets / "android-presplash.png").write_bytes(png)
    return hashlib.sha256(png).hexdigest()

def patch_activity(path):
    source = path.read_text(encoding="utf-8")
    source = local_assets_only(source, path.with_name("Constants.java").read_text(encoding="utf-8"))
    # Only an explicit portrait preference overrides the VN manifest default.
    source = replace(source, 'super.onCreate(savedInstanceState);', '''
        if (getIntent().getBooleanExtra("forja_portrait", false) && !isInMultiWindowMode() &&
                (getResources().getConfiguration().uiMode & android.content.res.Configuration.UI_MODE_TYPE_MASK)
                    != android.content.res.Configuration.UI_MODE_TYPE_TELEVISION) {
            setRequestedOrientation(android.content.pm.ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT);
        }
        super.onCreate(savedInstanceState);''')
    source = replace(source, 'super.onDestroy();', 'hideForjaLoading();\n        super.onDestroy();')
    source = replace(source, 'unpackData("private", getFilesDir());', PRIVATE)
    # Both engines need to refresh on APK upgrades, including existing 7.x
    # installs whose unversioned .forja-ready marker predates audio control.
    source = replace(source, 'ae.extractTar(resource + ".mp3", target.getAbsolutePath())',
                     'ae.extractTar("forja7_private".equals(resource) ? "forja7/private.mp3" : resource + ".mp3", target.getAbsolutePath())')
    # Never record a successful version after a failed extraction.
    source = replace(source, 'toastError("Could not extract " + resource + " data.");',
                     'throw new IllegalStateException("Could not extract " + resource + " data.");')
    source = replace(source, 'if (! data_version.equals(disk_version)) {',
                     'if (!data_version.equals(disk_version) || !new File(target, "main.py").isFile()) {')
    source = replace(source, '// If no version, no unpacking is necessary.\n        if (data_version != null) {',
                     'if (data_version == null) {\n'
                     '            throw new IllegalStateException("Missing private runtime version");\n'
                     '        } else {')
    source = replace(source, 'nativeSetEnv("ANDROID_PRIVATE", getFilesDir().getAbsolutePath());', 'nativeSetEnv("ANDROID_PRIVATE", forjaPrivate.getAbsolutePath());')
    # The RAPT bootstrap and Python entry point must agree with the versioned
    # private extraction directory. Do not leave a second legacy root reference.
    import re
    source = re.sub(r'(?m)(nativeSetEnv\("ANDROID_ARGUMENT",\s*)getFilesDir\(\)\.getAbsolutePath\(\)(\);)',r'\1forjaPrivate.getAbsolutePath()\2',source)
    source = replace(source, 'nativeSetEnv("ANDROID_PRIVATE", forjaPrivate.getAbsolutePath());',
        'nativeSetEnv("ANDROID_PRIVATE", forjaPrivate.getAbsolutePath());\n        nativeSetEnv("ANDROID_ARGUMENT", forjaPrivate.getAbsolutePath());\n        android.util.Log.i("ForjaVN", "Private runtime prepared: "+(this instanceof ForjaLegacyActivity?"7":"8"));')
    needle = 'nativeSetEnv("ANDROID_APK", apkFilePath);'
    source = replace(source, needle, needle + ENV)
    i = source.rfind("}")
    if i < 0:
        raise RuntimeError("Missing activity terminator")
    path.write_text(port_controls.patch_activity(source[:i] + COMMON + source[i:]), encoding="utf-8")
    port_controls.stage_java(path)
    # Keep SDL text events and focus. Only suppress the Android IME when
    # the Forja keyboard owns input, before the first frame of the IME.
    sdl=path.parents[3]/"org/libsdl/app/SDLActivity.java"
    sdl.write_text(replace(sdl.read_text(encoding="utf-8"),'            imm.showSoftInput(mTextEdit, 0);',
        '''            if(mSingleton instanceof org.renpy.android.PythonSDLActivity &&
                    ((org.renpy.android.PythonSDLActivity)mSingleton).forjaOwnsKeyboard())
                imm.hideSoftInputFromWindow(mTextEdit.getWindowToken(),0);
            else imm.showSoftInput(mTextEdit, 0);'''),encoding="utf-8")
    path.with_name("ForjaLegacyActivity.java").write_text(
        'package org.renpy.android;\npublic class ForjaLegacyActivity extends PythonSDLActivity {\n'
        '    @Override protected String[] getLibraries() { return new String[]{"renpython7"}; }\n}\n', encoding="utf-8")

def main():
    p=argparse.ArgumentParser()
    p.add_argument("--work",type=Path,required=True)
    p.add_argument("--report",type=Path,required=True)
    p.add_argument("--output",type=Path,required=True)
    args=p.parse_args()
    report=json.loads(args.report.read_text())
    if not report["shared_jni"]["compatible"] or not all(v["pinned"] for e in report["engines"].values() for v in e["archives"].values()):
        raise RuntimeError("Runtime payloads not validated and pinned")
    project=args.work/"work8/renpy-8.5.0-sdk/rapt/project"
    module=project/"renpyandroid"
    java=list(module.rglob("PythonSDLActivity.java"))
    if len(java)!=1:
        raise RuntimeError("Unexpected RAPT module")
    sdl=list(module.rglob("SDLActivity.java"))
    if len(sdl)!=1 or "getLibraries()" not in sdl[0].read_text():
        raise RuntimeError("SDL library selection must be verified")
    patch_activity(java[0])
    for generation in ("7","8"):
        stage_private_version(module, args.work/f"payload{generation}/private.mp3",
                              report["engines"][generation]["assets"]["private.mp3"], generation)
    # Build the library with the official RAPT toolchain, not the old Forja application.
    subprocess.run(["bash",str(project/"gradlew"),":renpyandroid:assembleRelease","--no-daemon"],cwd=project,check=True)
    aars=list((module/"build/outputs/aar").glob("*-release.aar"))
    if len(aars)!=1: raise RuntimeError("Expected one RAPT runtime library")
    args.output.mkdir(parents=True,exist_ok=False)
    with zipfile.ZipFile(aars[0]) as aar:
        verify_runtime_classes(aar.read("classes.jar"))
        manifest=ET.fromstring(aar.read("AndroidManifest.xml"))
        app=manifest.find("application")
        # Reject unexpected exported entry points/launcher instead of silently merging them.
        if app is not None:
            for element in app:
                if element.tag in ("activity","activity-alias","service","receiver","provider"):
                    if element.get(NS+"exported") != "false" or element.find("intent-filter") is not None:
                        raise RuntimeError("Unexpected runtime manifest component: "+str(element.attrib))
        for abi in ABIS:
            if aar.getinfo("jni/"+abi+"/librenpython.so").file_size<=0: raise RuntimeError("Missing native runtime")
    shutil.copy2(aars[0],args.output/"renpyandroid.aar")
    for abi in ABIS:
        dst=args.output/"jni"/abi/"librenpython7.so"
        dst.parent.mkdir(parents=True)
        shutil.copy2(args.work/"payload7/lib"/abi/"librenpython.so",dst)
    for generation in ("7","8"):
        dest=args.output/"assets"/("forja"+generation);dest.mkdir(parents=True)
        shutil.copy2(args.work/("payload"+generation)/"common.zip",dest/"common.zip")
        shutil.copy2(args.work/("payload"+generation)/"private.mp3",dest/"private.mp3" if generation=="7" else dest.parent/"private.mp3")
    # Add exact official license documents already preserved in the legacy repository.
    notices=Path(__file__).resolve().parent/"licenses"
    lic=args.output/"assets/licenses/renpy";lic.mkdir(parents=True)
    for name in ("RenPy-7.8.7-license.rst","RenPy-8.5.0-license.rst"):
        shutil.copy2(notices/name,lic/name)
    report["controls"]=port_controls.add_common(args.work,args.output)
    for generation in ("7","8"):
        (args.output/"assets"/("forja"+generation)/"controls.sha256").write_text(report["controls"][generation]["source_sha256"]+"\n",encoding="ascii")
    report["control_art_sha256"]=port_controls.stage_art(args.output)
    report["presplash_sha256"]=stage_presplash(args.output/"assets")
    (args.output/"assets/forja-vn-runtime.json").write_text(json.dumps(report,sort_keys=True))
    # Debug-only overlay, no launcher filter and no exported game activity.
    (args.output/"AndroidManifest.xml").write_text('''<manifest xmlns:android="http://schemas.android.com/apk/res/android">
    <application>
      <activity android:name="org.renpy.android.PythonSDLActivity" android:exported="false" android:process=":renpy8" android:screenOrientation="sensorLandscape" android:excludeFromRecents="true" android:configChanges="keyboard|keyboardHidden|orientation|screenSize|screenLayout|uiMode" android:theme="@android:style/Theme.DeviceDefault.NoActionBar.Fullscreen"/>
      <activity android:name="org.renpy.android.ForjaLegacyActivity" android:exported="false" android:process=":renpy7" android:screenOrientation="sensorLandscape" android:excludeFromRecents="true" android:configChanges="keyboard|keyboardHidden|orientation|screenSize|screenLayout|uiMode" android:theme="@android:style/Theme.DeviceDefault.NoActionBar.Fullscreen"/>
    </application>
</manifest>''',encoding="utf-8")
    print("Generated debug-only dual runtime library and assets")

if __name__=="__main__": main()

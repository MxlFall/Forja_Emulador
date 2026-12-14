#!/usr/bin/env python3
"""Prepare official Ren'Py RAPT 8.5.0, inject Forja, and build a universal APK.
Invoked only on CI. No third-party plugin APK is redistributed.
"""
import ast, json, os, pathlib, re, shutil, subprocess, sys, tempfile, zipfile, tarfile
ROOT = pathlib.Path(__file__).resolve().parents[1]
VERSION = "8.5.0"
PRIVATE_CANDIDATE = os.environ.get("FORJA_RGSS_PRIVATE_CANDIDATE") == "1"
VALIDATE_V051 = os.environ.get("FORJA_V051_VALIDATION") == "1"
VALIDATE_V060 = os.environ.get("FORJA_V060_VALIDATION") == "1"
VALIDATE_V061 = os.environ.get("FORJA_V061_VALIDATION") == "1"
if (VALIDATE_V051 or VALIDATE_V060 or VALIDATE_V061) and not PRIVATE_CANDIDATE:
    raise RuntimeError("Version validation requires the integrated private candidate")
if sum((VALIDATE_V051, VALIDATE_V060, VALIDATE_V061)) > 1:
    raise RuntimeError("Conflicting version validation flags")
APP_VERSION = "0.6.1" if VALIDATE_V061 else "0.6.0" if VALIDATE_V060 else ("0.5.1" if VALIDATE_V051 else ("0.5.0" if PRIVATE_CANDIDATE else "0.5.0-lab"))
APP_VERSION_CODE = 41 if VALIDATE_V061 else 40 if VALIDATE_V060 else (39 if VALIDATE_V051 else 38)
if PRIVATE_CANDIDATE and not os.environ.get("FORJA_RGSS_LAB_DIR"):
    raise RuntimeError("Private candidate requires integrated RGSS payload")
def run(*args, **kwargs):
    subprocess.run(list(map(str,args)), check=True, **kwargs)
def replace_once(path, old, new):
    s=path.read_text(encoding="utf-8")
    if s.count(old)!=1: raise RuntimeError("Unexpected upstream layout: "+str(path)+" / "+old)
    path.write_text(s.replace(old,new,1),encoding="utf-8")
def prepend_function(path, name, body):
    source = path.read_text(encoding="utf-8")
    tree = ast.parse(source)
    matches = [node for node in tree.body if isinstance(node, ast.FunctionDef) and node.name == name]
    if len(matches) != 1:
        raise RuntimeError("Expected function " + name + " in " + str(path))
    node = matches[0]
    statements = node.body
    if ast.get_docstring(node, clean=False) is not None:
        statements = statements[1:]
    if not statements:
        raise RuntimeError("No executable body in " + name)
    line = statements[0].lineno - 1
    lines = source.splitlines(keepends=True)
    lines[line:line] = ["    " + part + "\n" for part in body.splitlines()]
    result = "".join(lines)
    compile(result, str(path), "exec")
    path.write_text(result, encoding="utf-8")
    print("Patched " + name, flush=True)

def inject(project):
    import xml.etree.ElementTree as ET
    source=ROOT/"app/src/main"
    app=project/"app/src/main"
    shutil.copytree(source/"java",app/"java",dirs_exist_ok=True)
    # The rebuilt launcher reads PackageInfo at runtime. Do not rewrite it
    # with the obsolete hard-coded v0.3.0 version label.
    label=app/"java/com/mxlfall/forja/MainActivity.java"
    if "getPackageManager().getPackageInfo(getPackageName(),0).versionName" not in label.read_text(encoding="utf-8"):
        raise RuntimeError("Launcher must read the actual installed version")
    shutil.copytree(source/"res",app/"res",dirs_exist_ok=True)
    licenses=app/"assets"/"forja-licenses"
    licenses.mkdir(parents=True,exist_ok=True)
    shutil.copy2(source/"assets/forja-licenses/junrar-LICENSE.txt",licenses/"junrar-LICENSE.txt")
    # Package the verified current control artwork. Old paths are supplied by its migration aliases.
    buttons=source/"assets/forja-art/Forja_Botoes.zip"
    if buttons.is_file():
        import hashlib
        if hashlib.sha256(buttons.read_bytes()).hexdigest()!="cf2ecfb423e3b22bb47fe25f5f6919ef591d1d3730bbaf779770ff5e99709180":
            raise RuntimeError("Forja_Botoes.zip does not match the verified control pack")
        art=app/"assets"/"forja-art"
        art.mkdir(parents=True,exist_ok=True)
        shutil.copy2(buttons,art/buttons.name)
        extras=source/"assets/forja-art/Forja_Botoes_Extras.json"
        if not extras.is_file() or hashlib.sha256(extras.read_bytes()).hexdigest()!="8585a288e14559df6a0aa797a81f2c73a45d3fb669d61c335efa420d40dc33ff":
            raise RuntimeError("Forja button supplements missing or altered")
        shutil.copy2(extras,art/extras.name)
    # Rebuild: use only the current controls; manufacturers and console art return after engine acceptance.
    if not buttons.is_file():
        raise RuntimeError("Forja_Botoes.zip missing")
    for obsolete in ("console-art.zip", "virtual-buttons.zip"):
        (app/"assets"/"forja-art"/obsolete).unlink(missing_ok=True)
    # RAPT reads android-presplash.png first, then jpg. Replace both stock
    # variants after project generation, including the downloading screen.
    from forja_splash import make_splash
    for name in ("android-presplash", "android-downloading"):
        for extension in (".png", ".jpg"):
            (app/"assets"/(name+extension)).unlink(missing_ok=True)
        make_splash(app/"assets"/(name+".png"))
    manifest=app/"AndroidManifest.xml"
    ns="http://schemas.android.com/apk/res/android"
    ET.register_namespace("android",ns)
    a=lambda name:"{"+ns+"}"+name
    tree=ET.parse(manifest); application=tree.getroot().find("application")
    if application is None: raise RuntimeError("Missing application manifest")
    application.set(a("requestLegacyExternalStorage"),"true")
    # Direct local paths are required by native Python; SAF alone exposes URIs.
    permissions={"android.permission.INTERNET":None,"android.permission.MANAGE_EXTERNAL_STORAGE":None,"android.permission.READ_EXTERNAL_STORAGE":"29","android.permission.WRITE_EXTERNAL_STORAGE":"29"}
    for name,max_sdk in permissions.items():
        for old in list(tree.getroot().findall("uses-permission")):
            if old.get(a("name"))==name: tree.getroot().remove(old)
        attrs={a("name"):name}
        if max_sdk: attrs[a("maxSdkVersion")]=max_sdk
        tree.getroot().insert(0,ET.Element("uses-permission",attrs))
    application.set(a("label"),"Forja")
    application.set(a("icon"),"@drawable/ic_forja")
    application.set(a("allowBackup"),"false")
    application.set(a("roundIcon"),"@drawable/ic_forja")
    application.set(a("theme"),"@style/ForjaTheme")
    engine=None
    for activity in application.findall("activity"):
        if (activity.get(a("name")) or "").endswith("PythonSDLActivity"):
            engine=activity
        for intent in list(activity.findall("intent-filter")):
            if any(x.get(a("name"))=="android.intent.action.MAIN" for x in intent.findall("action")):
                activity.remove(intent)
                activity.set(a("exported"),"false")
    if engine is None: raise RuntimeError("RAPT PythonSDLActivity missing")
    engine.set(a("exported"),"false")
    engine.set(a("process"),":renpy")
    engine.set(a("taskAffinity"),"com.mxlfall.forja.runtime")
    engine.set(a("excludeFromRecents"),"true")
    engine.set(a("screenOrientation"),"sensorLandscape")
    engine.set(a("theme"),"@android:style/Theme.DeviceDefault.NoActionBar.Fullscreen")
    ET.SubElement(application,"activity",{a("name"):"com.mxlfall.forja.RpgModernActivity",a("exported"):"false",
        a("process"):":modern",a("screenOrientation"):"sensorLandscape",a("configChanges"):"orientation|screenSize|keyboardHidden|uiMode",
        a("theme"):"@android:style/Theme.DeviceDefault.NoActionBar.Fullscreen"})
    shutil.copy2(source/"assets/forja-modern-save.js",app/"assets/forja-modern-save.js")
    shutil.copy2(source/"assets/forja-modern-media.js",app/"assets/forja-modern-media.js")
    shutil.copy2(source/"assets/forja-modern-performance.js",app/"assets/forja-modern-performance.js")
    shutil.copy2(source/"assets/forja-desktop.js",app/"assets/forja-desktop.js")
    launcher=ET.SubElement(application,"activity",{a("name"):"com.mxlfall.forja.MainActivity",a("exported"):"true"})
    intent=ET.SubElement(launcher,"intent-filter")
    ET.SubElement(intent,"action",{a("name"):"android.intent.action.MAIN"})
    ET.SubElement(intent,"category",{a("name"):"android.intent.category.LAUNCHER"})
    tree.write(manifest,encoding="utf-8",xml_declaration=True)
    # No dummy game assets may be loaded together with the user's scripts.
    for name in ("x-game","game"):
        p=app/"assets"/name
        if p.is_dir(): shutil.rmtree(p)
    # Retain the stock APK common resources, and provide a real filesystem
    # alternative for the generic player. Only engine files are extracted.
    common_zip=pathlib.Path(os.environ["FORJA_COMMON_ZIP"])
    shutil.copy2(common_zip,app/"assets"/"forja-common.zip")
    shutil.copy2(ROOT/"runtime/forja_controls.rpy",app/"assets"/"forja-controls.rpy")
    oval=ROOT/"forja-oval.png"
    if oval.is_file():
        from PIL import Image
        with Image.open(oval) as icon:
            if icon.size != (512,224) or icon.mode != "RGBA": raise RuntimeError("Invalid Forja oval asset")
        shutil.copy2(oval,app/"assets"/"forja-oval.png")
    else:
        print("Forja oval original not uploaded; retaining fallback",flush=True)
    java=list(project.rglob("PythonSDLActivity.java"))
    if len(java)!=1: raise RuntimeError("Expected one runtime activity source")
    from forja_control_module import stage_controls
    module=next(x for x in java[0].parents if x.name=="renpyandroid")
    stage_controls(app/"java",module/"src/main/java")
    needle='nativeSetEnv("ANDROID_APK", apkFilePath);'
    code='''
        String selected = getIntent().getStringExtra("forja_game_dir");
        String saves = getIntent().getStringExtra("forja_save_dir");
        if (selected == null || saves == null) throw new IllegalStateException("No Forja game selected");
        try {
            File root = new File(getFilesDir(), "forja-games").getCanonicalFile();
            File game = new File(selected).getCanonicalFile();
            File save = new File(saves).getCanonicalFile();
            String sourceUri = getIntent().getStringExtra("forja_source_uri");
            boolean allowedGame;
            if (sourceUri == null) {
                allowedGame = game.getPath().startsWith(root.getPath()+File.separator);
            } else {
                // The runtime is a separate Gradle library; resolve the app helper at runtime.
                try {
                    Class<?> helper = Class.forName("com.mxlfall.forja.RenPyGames");
                    java.lang.reflect.Method resolve = helper.getMethod("resolveExternalGame", android.content.Context.class, String.class);
                    allowedGame = game.equals(resolve.invoke(null, this, sourceUri));
                } catch (ReflectiveOperationException e) {
                    throw new IllegalStateException("Cannot resolve original game folder", e);
                }
            }
            boolean allowedSave = save.getPath().startsWith(root.getPath()+File.separator);
            if (!allowedSave && sourceUri != null) {
                try {
                    Class<?> helper = Class.forName("com.mxlfall.forja.RenPyGames");
                    allowedSave = Boolean.TRUE.equals(helper.getMethod("validateSaveDir",android.content.Context.class,String.class).invoke(null,this,save.getPath()));
                } catch (ReflectiveOperationException e) { throw new IllegalStateException("Invalid save folder",e); }
            }
            if (!allowedGame || !allowedSave || !game.isDirectory() || !save.isDirectory())
                throw new IllegalStateException("Invalid Forja game path");
            nativeSetEnv("FORJA_EXTRACT_ONLY", getIntent().getBooleanExtra("forja_extract_only",false)?"1":"");
            nativeSetEnv("FORJA_GAME_DIR", game.getPath());
            nativeSetEnv("FORJA_SAVE_DIR", save.getPath());
            File slots = new File(save.getParentFile(),"Slots");
            if (!slots.isDirectory() && !slots.mkdirs()) throw new IllegalStateException("Cannot create slots directory");
            nativeSetEnv("FORJA_SLOT_DIR", slots.getAbsolutePath());
            File logs = new File(save.getParentFile(), "logs");
            if (!logs.isDirectory() && !logs.mkdirs()) throw new IllegalStateException("Cannot create logs");
            nativeSetEnv("ANDROID_PUBLIC", logs.getPath());
            nativeSetEnv("ANDROID_OLD_PUBLIC", logs.getPath());
            nativeSetEnv("FORJA_LOG_DIR", logs.getPath());
            forjaUiDir = new File(getCacheDir(),"forja-ui-"+java.util.UUID.randomUUID().toString());
            if (forjaUiDir.mkdirs()) nativeSetEnv("FORJA_UI_DIR",forjaUiDir.getAbsolutePath());
            else { forjaUiDir=null; nativeSetEnv("FORJA_UI_DIR",""); }
            String launchEpoch = getIntent().getStringExtra("forja_launch_epoch");
            nativeSetEnv("FORJA_LAUNCH_EPOCH", launchEpoch == null ? "" : launchEpoch);
            long commonStart = android.os.SystemClock.elapsedRealtime();
            File common = installForjaCommon();
            installForjaControls(common);
            String configJson = getIntent().getStringExtra("forja_config");
            if (configJson == null) configJson = "{}";
            nativeSetEnv("FORJA_CONFIG", configJson);
            String[][] forjaExtras = {{"forja_general_config","FORJA_GENERAL_CONFIG"},{"forja_general_path","FORJA_GENERAL_PATH"},{"forja_game_config_path","FORJA_GAME_CONFIG_PATH"},{"forja_buttons","FORJA_BUTTON_DIR"},{"forja_capture_dir","FORJA_CAPTURE_DIR"},{"forja_translation_dir","FORJA_TRANSLATION_DIR"}};
            for (String[] pair : forjaExtras) {
                String value = getIntent().getStringExtra(pair[0]);
                nativeSetEnv(pair[1],value == null ? "" : value);
            }
            try {
                org.json.JSONObject config = new org.json.JSONObject(configJson);
                if (config.optBoolean("lowMemory")) nativeSetEnv("RENPY_LESS_MEMORY", "1");
                if (config.optBoolean("reduceTransitions")) nativeSetEnv("RENPY_LESS_UPDATES", "1");
            } catch (org.json.JSONException e) { throw new IllegalStateException("Invalid Forja settings", e); }
            nativeSetEnv("FORJA_COMMON_DIR", common.getAbsolutePath());
            try (java.io.FileWriter fw = new java.io.FileWriter(new File(logs,"startup.txt"),true)) {
                fw.write("Java: runtime environment prepared; common="+(android.os.SystemClock.elapsedRealtime()-commonStart)+" ms; config="+configJson+"\\n");
            }
        } catch (java.io.IOException e) { throw new IllegalStateException(e); }
'''
    replace_once(java[0],needle,needle+code)
    shutil.copy2(ROOT/"runtime/android/ForjaEdgeControls.java",java[0].with_name("ForjaEdgeControls.java"))
    keyboard=(source/"java/com/mxlfall/forja/ForjaCompactKeyboard.java").read_text(encoding="utf-8")
    java[0].with_name("ForjaCompactKeyboard.java").write_text(keyboard.replace("package com.mxlfall.forja;","package org.renpy.android;",1),encoding="utf-8")
    # Measure native private-data preparation separately from common extraction.
    unpack='unpackData("private", getFilesDir());'
    if java[0].read_text().count(unpack)==1:
        replace_once(java[0],unpack,'''long forjaPrivateStart = android.os.SystemClock.elapsedRealtime();
        '''+unpack+'''
        long forjaPrivateMs = android.os.SystemClock.elapsedRealtime()-forjaPrivateStart;
        String forjaSavePath = getIntent().getStringExtra("forja_save_dir");
        if (forjaSavePath != null) try {
            File forjaLogs = new File(new File(forjaSavePath).getParentFile(),"logs");
            forjaLogs.mkdirs();
            try (java.io.FileWriter fw = new java.io.FileWriter(new File(forjaLogs,"startup.txt"),true)) {
                fw.write("Java: private data preparation="+forjaPrivateMs+" ms\\n");
            }
        } catch (java.io.IOException ignored) {}''')
    else:
        print("Private-data timing anchor unavailable",flush=True)
    # Install the versioned engine common tree once, after unpackData.
    # Never use the original game's directory as an extraction destination.
    helper=r'''
    private void installForjaControls(File common) throws java.io.IOException {
        File marker = new File(common, ".forja-controls-407");
        File target = new File(common, "zz_forja_controls.rpy");
        if (marker.isFile() && target.isFile()) return;
        File temp = new File(common, "zz_forja_controls.tmp");
        try (java.io.InputStream in = getAssets().open("forja-controls.rpy");
             java.io.FileOutputStream out = new java.io.FileOutputStream(temp)) {
            byte[] buffer = new byte[8192];
            int n;
            while ((n = in.read(buffer)) != -1) out.write(buffer,0,n);
        }
        if (target.exists() && !target.delete())
            throw new java.io.IOException("Cannot update Forja controls");
        if (!temp.renameTo(target)) throw new java.io.IOException("Cannot install Forja controls");
        new File(common, "zz_forja_controls.rpyc").delete();
        if (!marker.createNewFile() && !marker.isFile()) throw new java.io.IOException("Cannot mark controls ready");
    }

    private File installForjaCommon() throws java.io.IOException {
        File common = new File(getFilesDir(), "forja-common-8.5.0-r1").getCanonicalFile();
        File ready = new File(common, ".ready");
        File module = new File(common, "_errorhandling.rpym");
        File compiled = new File(common, "_errorhandling.rpymc");
        if (ready.isFile() && (module.isFile() || compiled.isFile())) return common;
        if (!common.isDirectory() && !common.mkdirs())
            throw new java.io.IOException("Cannot create Ren'Py common directory");
        byte[] buffer = new byte[65536];
        try (java.util.zip.ZipInputStream zip = new java.util.zip.ZipInputStream(getAssets().open("forja-common.zip"))) {
            java.util.zip.ZipEntry entry;
            while ((entry = zip.getNextEntry()) != null) {
                File target = new File(common, entry.getName()).getCanonicalFile();
                if (!target.getPath().startsWith(common.getPath()+File.separator))
                    throw new java.io.IOException("Invalid common asset path");
                if (entry.isDirectory()) {
                    if (!target.isDirectory() && !target.mkdirs())
                        throw new java.io.IOException("Cannot create common subdirectory");
                } else {
                    File parent = target.getParentFile();
                    if (!parent.isDirectory() && !parent.mkdirs())
                        throw new java.io.IOException("Cannot create common subdirectory");
                    try (java.io.FileOutputStream out = new java.io.FileOutputStream(target)) {
                        int n;
                        while ((n = zip.read(buffer)) != -1) out.write(buffer,0,n);
                    }
                }
                zip.closeEntry();
            }
        }
        if (!module.isFile() && !compiled.isFile())
            throw new java.io.IOException("Ren'Py common module _errorhandling missing");
        if (!ready.createNewFile() && !ready.isFile())
            throw new java.io.IOException("Cannot mark common ready");
        return common;
    }
'''
    helper=helper.replace(".forja-controls-407",".forja-controls-"+__import__("hashlib").sha256((ROOT/"runtime/forja_controls.rpy").read_bytes()).hexdigest())
    source_text=java[0].read_text()
    insert=source_text.rfind("}")
    if insert<0: raise RuntimeError("Missing Java class terminator")
    java[0].write_text(source_text[:insert]+helper+source_text[insert:])
    # Show native progress over the existing branded splash. Polling is
    # bounded to twice per second; percentages refer to the current stage.
    ui=r'''
    private File forjaUiDir;
    private ForjaEdgeControls forjaEdge;
    @Override public boolean dispatchKeyEvent(android.view.KeyEvent event) {
        if (forjaEdge != null && hasWindowFocus() && forjaEdge.gamepadKey(event)) return true;
        return super.dispatchKeyEvent(event);
    }
    @Override public boolean dispatchGenericMotionEvent(android.view.MotionEvent event) {
        if (forjaEdge != null && hasWindowFocus() && forjaEdge.gamepadMotion(event)) return true;
        return super.dispatchGenericMotionEvent(event);
    }
    private void showForjaEdge() {
        if (forjaEdge != null || forjaUiDir == null || mLayout == null) return;
        boolean show=false;
        try { show=new org.json.JSONObject(getIntent().getStringExtra("forja_config")).optBoolean("gamepad"); } catch(Exception ignored) {}
        forjaEdge=new ForjaEdgeControls(this,forjaUiDir,getIntent().getStringExtra("forja_buttons"),show);
        mLayout.addView(forjaEdge,new android.widget.RelativeLayout.LayoutParams(-1,-1));
    }
    private android.widget.LinearLayout forjaLoading;
    private android.widget.TextView forjaLoadingText;
    private android.widget.ProgressBar forjaLoadingBar;
    private long forjaLoadingStart;
    private final android.os.Handler forjaLoadingHandler = new android.os.Handler(android.os.Looper.getMainLooper());
    private final Runnable forjaLoadingTick = new Runnable() {
        @Override public void run() {
            if (forjaLoading == null || isFinishing() || isDestroyed()) return;
            String phase = "Preparando motor...";
            int percent = -1;
            String save = getIntent().getStringExtra("forja_save_dir");
            if (save != null) {
                File report = new File(new File(new File(save).getParentFile(),"logs"),"progress.txt");
                try (java.io.BufferedReader reader = new java.io.BufferedReader(new java.io.FileReader(report))) {
                    String value = reader.readLine();
                    String detail = reader.readLine();
                    if (value != null) percent = Integer.parseInt(value);
                    if (detail != null && !detail.isEmpty()) phase = detail;
                } catch (Exception ignored) {}
            }
            long seconds = (android.os.SystemClock.elapsedRealtime()-forjaLoadingStart)/1000;
            String duration = String.format(java.util.Locale.ROOT,"%02d:%02d",seconds/60,seconds%60);
            boolean measured = percent >= 0 && percent <= 100;
            if (forjaLoadingBar.isIndeterminate() == measured) forjaLoadingBar.setIndeterminate(!measured);
            if (measured) forjaLoadingBar.setProgress(percent);
            forjaLoadingText.setText(phase+(measured?"  "+percent+"% da etapa":"")+"  •  "+duration);
            forjaLoadingHandler.postDelayed(this,500);
        }
    };
    private void showForjaLoading() {
        if (forjaLoading != null || mLayout == null) return;
        forjaLoadingStart = android.os.SystemClock.elapsedRealtime();
        forjaLoading = new android.widget.LinearLayout(this);
        forjaLoading.setOrientation(android.widget.LinearLayout.VERTICAL);
        int margin = (int)(24*getResources().getDisplayMetrics().density);
        forjaLoading.setPadding(margin,8,margin,margin);
        forjaLoadingText = new android.widget.TextView(this);
        forjaLoadingText.setTextColor(0xffD7B66D);
        forjaLoadingText.setTextSize(13);
        forjaLoadingText.setGravity(android.view.Gravity.CENTER);
        forjaLoadingBar = new android.widget.ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal);
        forjaLoadingBar.setMax(100);
        forjaLoadingBar.setIndeterminate(true);
        forjaLoadingBar.setProgressTintList(android.content.res.ColorStateList.valueOf(0xffD7B66D));
        forjaLoadingBar.setIndeterminateTintList(android.content.res.ColorStateList.valueOf(0xffD7B66D));
        forjaLoading.addView(forjaLoadingText,new android.widget.LinearLayout.LayoutParams(-1,-2));
        forjaLoading.addView(forjaLoadingBar,new android.widget.LinearLayout.LayoutParams(-1,-2));
        android.widget.RelativeLayout.LayoutParams lp = new android.widget.RelativeLayout.LayoutParams(-1,-2);
        lp.addRule(android.widget.RelativeLayout.ALIGN_PARENT_BOTTOM);
        mLayout.addView(forjaLoading,lp);
        forjaLoadingHandler.post(forjaLoadingTick);
    }
    private void hideForjaLoading() {
        forjaLoadingHandler.removeCallbacks(forjaLoadingTick);
        if (forjaLoading != null) { mLayout.removeView(forjaLoading); forjaLoading=null; }
    }
'''
    src=java[0].read_text()
    # Do not silently overwrite a future upstream activity dispatcher.
    for method in ("dispatchKeyEvent", "dispatchGenericMotionEvent"):
        if re.search(r"\bboolean\s+"+method+r"\s*\(",src):
            raise RuntimeError("Review upstream RenPy dispatcher before patching: "+method)
    insert=src.rfind("}")
    java[0].write_text(src[:insert]+ui+src[insert:])
    replace_once(java[0],"mLayout.addView(mPresplash, new ViewGroup.LayoutParams(ViewGroup.LayoutParams.FILL_PARENT, ViewGroup.LayoutParams.FILL_PARENT));","mLayout.addView(mPresplash, new ViewGroup.LayoutParams(ViewGroup.LayoutParams.FILL_PARENT, ViewGroup.LayoutParams.FILL_PARENT));\n            showForjaLoading();")
    replace_once(java[0],"if (mActivity.mPresplash != null) {","mActivity.hideForjaLoading();\n                mActivity.showForjaEdge();\n                if (mActivity.mPresplash != null) {")
    # Record uncaught Java exceptions from the separate SDL process.
    activity_source=java[0].read_text()
    anchor=re.search(r'(?m)^([ \t]*)(?:protected|public) void onCreate\(Bundle [^)]+\)\s*\{',activity_source)
    if not anchor: raise RuntimeError("Runtime onCreate missing")
    catcher="""
        final String forjaSave = getIntent().getStringExtra("forja_save_dir");
        final Thread.UncaughtExceptionHandler previous = Thread.getDefaultUncaughtExceptionHandler();
        Thread.setDefaultUncaughtExceptionHandler((thread,error)->{
            if (forjaSave != null) try {
                File logs = new File(new File(forjaSave).getParentFile(),"logs");
                logs.mkdirs();
                try (java.io.PrintWriter pw = new java.io.PrintWriter(new File(logs,"java-crash.txt"))) {
                    error.printStackTrace(pw);
                }
            } catch (Exception ignored) {}
            if (previous != null) previous.uncaughtException(thread,error);
        });
"""
    java[0].write_text(activity_source[:anchor.end()]+catcher+activity_source[anchor.end():])
    # Keep a stable Android identity and avoid automatic API-36 edge-to-edge changes.
    gradle=app.parent.parent/"build.gradle"
    s=gradle.read_text()
    s=re.sub(r"(?m)^([ \t]*targetSdk(?:Version)?[ \t]*=?[ \t]*)(?:\x22android-\d+\x22|\d+)",r"\g<1>34",s)
    s=re.sub(r"(?m)^([ \t]*versionCode[ \t]*=?[ \t]*)\d+",lambda m:m.group(1)+str(APP_VERSION_CODE),s)
    s=re.sub(r"(?m)^([ \t]*versionName[ \t]*=?[ \t]*)[\x22\x27][^\x22\x27]+[\x22\x27]",lambda m:m.group(1)+'"'+APP_VERSION+'"',s)
    # Same pinned provider as the standalone Android test app.
    s += "\n dependencies { implementation 'com.google.mlkit:translate:17.0.3'; implementation 'org.apache.commons:commons-compress:1.27.1'; implementation 'org.tukaani:xz:1.10'; implementation 'com.github.junrar:junrar:7.5.5' }\n"
    gradle.write_text(s)
    properties=project/"gradle.properties"
    properties.write_text((properties.read_text() if properties.exists() else "")+"\nandroid.useAndroidX=true\n")
    if os.environ.get("FORJA_LEGACY_DIR"):
        from renpy_dual import install
        install(project,java[0],app)
    if os.environ.get("FORJA_RGSS_LAB_DIR"):
        from rpgm_integrated_lab import install as install_rgss_lab
        install_rgss_lab(project,app)
    rar5_payload=os.environ.get("FORJA_RAR5_PAYLOAD")
    if (VALIDATE_V060 or VALIDATE_V061) and not rar5_payload:
        raise RuntimeError("v0.6.0 requires the validated RAR5 native payload")
    if rar5_payload:
        from forja_rar5_payload import install as install_rar5
        install_rar5(project,app,rar5_payload)
    notice=app/"assets"/"forja-renpy-notice.txt"
    notice.write_text(("Ren'Py 7.8.7 official runtime: https://www.renpy.org/dl/7.8.7/ ; corresponding source tag 7.8.7.25031702.\n" if os.environ.get("FORJA_LEGACY_DIR") else "") + "Ren'Py 8.5.0 official Android runtime. See upstream licenses and corresponding source: https://www.renpy.org/dl/8.5.0/ ; https://github.com/renpy/renpy ; https://github.com/renpy/renpy-build . Forja modifications are provided in this repository.\n")
def build():
    work=pathlib.Path(os.environ.get("RUNNER_TEMP",tempfile.gettempdir()))/"forja-renpy-850"
    work.mkdir(exist_ok=True)
    base="https://www.renpy.org/dl/"+VERSION+"/"
    sdk_archive=work/"sdk.tar.bz2"
    rapt_archive=work/"rapt.zip"
    for name,out in [("renpy-"+VERSION+"-sdk.tar.bz2",sdk_archive),("renpy-"+VERSION+"-rapt.zip",rapt_archive)]:
        run("curl","--fail","--location","--retry","3","--output",out,base+name)
    run("tar","-xjf",sdk_archive,"-C",work)
    sdk=work/("renpy-"+VERSION+"-sdk")
    if not (sdk/"renpy.sh").is_file(): raise RuntimeError("Unexpected SDK archive layout")
    extracted=work/"rapt-extracted";extracted.mkdir(exist_ok=True)
    with zipfile.ZipFile(rapt_archive) as z: z.extractall(extracted)
    candidates=list(extracted.rglob("buildlib/rapt/build.py"))
    if len(candidates)!=1: raise RuntimeError("Unexpected RAPT archive layout")
    rapt=sdk/"rapt"
    if rapt.exists(): shutil.rmtree(rapt)
    shutil.move(str(candidates[0].parents[2]),str(rapt))
    (rapt/"sdk.txt").write_text(os.environ["ANDROID_HOME"]+"\n")
    # Build a complete, same-version common filesystem from the official SDK.
    common=sdk/"renpy/common"
    if not any((common/name).is_file() for name in ("_errorhandling.rpym","_errorhandling.rpymc")):
        raise RuntimeError("Official SDK common _errorhandling is missing")
    common_zip=work/"forja-common.zip"
    with zipfile.ZipFile(common_zip,"w",compression=zipfile.ZIP_DEFLATED,compresslevel=6) as archive:
        for item in sorted(common.rglob("*")):
            if item.is_file() and "__pycache__" not in item.parts and item.suffix!=".pyc":
                archive.write(item,item.relative_to(common).as_posix())
    # Use filesystem scanning for the standalone Forja player rather than
    # the stock mobile game's APK resource index, which failed to load common.
    loader=sdk/"renpy/loader.py"
    prepend_function(loader,"find_apks",'if os.environ.get("FORJA_COMMON_DIR"):\n    return')
    # Never artificially extend the splash for a Forja launch; actual
    # initialization and error handling remain untouched.
    presplash=sdk/"renpy/display/presplash.py"
    prepend_function(presplash,"sleep",'if __import__("os").environ.get("FORJA_GAME_DIR"):\n    return')
    # Keep Forja slot files physically separate while using the native
    # save format and the same save-location metadata/index.
    savelocation=sdk/"renpy/savelocation.py"
    replace_once(savelocation,'return os.path.join(self.directory, renpy.exports.fsencode(slotname + renpy.savegame_suffix))','''directory = self.directory
        slotdir = os.environ.get("FORJA_SLOT_DIR")
        if slotdir and self.directory == os.environ.get("FORJA_SAVE_DIR") and slotname.startswith("forja-"):
            directory = slotdir
        return os.path.join(directory, renpy.exports.fsencode(slotname + renpy.savegame_suffix))''')
    replace_once(savelocation,'for fn in os.listdir(self.directory):','''filenames = os.listdir(self.directory)
            slotdir = os.environ.get("FORJA_SLOT_DIR")
            if slotdir and self.directory == os.environ.get("FORJA_SAVE_DIR"):
                filenames = [fn for fn in filenames if not fn.startswith("forja-")]
                filenames += [fn for fn in os.listdir(slotdir) if fn.startswith("forja-")]
            for fn in filenames:''')
    replace_once(savelocation,'os.path.getmtime(os.path.join(self.directory, fn))','os.path.getmtime(self.filename(slotname))')
    # Forja launches may not scan shared extra_savedirs or game-local paths.
    replace_once(savelocation, "    # 1. User savedir.\n    location_add(renpy.config.savedir)\n\n    # 2. Game-local savedir.\n    if (not renpy.mobile) and (not renpy.macapp):\n        path = os.path.join(renpy.config.gamedir, \"saves\")\n        location_add(path)\n\n    # 3. Extra savedirs.\n    for i in renpy.config.extra_savedirs:\n        location_add(i)", '''    selected = os.environ.get("FORJA_SAVE_DIR")
    if selected:
        renpy.config.savedir = selected
        location_add(selected)
    else:
        location_add(renpy.config.savedir)
        if (not renpy.mobile) and (not renpy.macapp):
            location_add(os.path.join(renpy.config.gamedir, "saves"))
        for i in renpy.config.extra_savedirs:
            location_add(i)''')
    replace_once(sdk/"renpy/loadsave.py", '    roots, log = loads(log_data)\n\n    log.unfreeze(roots, label="_after_load")', '''    try:
        roots, log = loads(log_data)
    except (AttributeError, ImportError, EOFError, ValueError):
        if not __import__("os").environ.get("FORJA_SAVE_DIR"):
            raise
        renpy.exports.notify("Save incompativel com este jogo ou versao. Arquivo preservado.")
        return

    log.unfreeze(roots, label="_after_load")''')
    # Send actual phase progress via a small atomically replaced file.
    # Do not run filesystem IO for every script: throttle to 0.5 seconds.
    from forja_progress import PROGRESS
    with presplash.open("a",encoding="utf-8") as out: out.write(PROGRESS)
    prepend_function(presplash,"progress",'forja_progress(kind, done, total)')
    main_module=sdk/"renpy/main.py"
    prepend_function(main_module,"log_clock",'import renpy.display.presplash\nrenpy.display.presplash.forja_progress(s)')
    # Official SDK Python entrypoint, patched before its normal distribution step.
    entry=sdk/"renpy.py"
    prepend_function(entry, "path_to_gamedir", 'selected = os.environ.get("FORJA_GAME_DIR")\nif selected and os.path.isdir(selected):\n    return selected')
    prepend_function(entry, "path_to_common", 'selected = os.environ.get("FORJA_COMMON_DIR")\nif selected:\n    if not os.path.isdir(selected):\n        raise RuntimeError("Forja common directory missing")\n    return selected')
    prepend_function(entry, "path_to_saves", 'selected = os.environ.get("FORJA_SAVE_DIR")\nif selected and os.path.isdir(selected):\n    return selected')
    prepend_function(entry, "main", 'logdir = os.environ.get("FORJA_LOG_DIR")\nif logdir:\n    with open(os.path.join(logdir, "startup.txt"), "a", encoding="utf-8") as out:\n        out.write("Python: main started\\n")')
    # Ensure exceptions prior to the normal Ren'Py exception screen are recorded.
    entry_source=entry.read_text()
    pattern=r'(?m)^if __name__ == "__main__":\s*\n[ \t]+main\(\)'
    if not re.search(pattern,entry_source): raise RuntimeError("Unexpected Python entrypoint")
    entry_source=re.sub(pattern,lambda m:'''if __name__ == "__main__":
    try:
        main()
    except Exception:
        logdir = os.environ.get("FORJA_LOG_DIR")
        if logdir:
            import traceback
            with open(os.path.join(logdir, "traceback.txt"), "a", encoding="utf-8") as out:
                traceback.print_exc(file=out)
        raise''',entry_source,count=1)
    compile(entry_source,str(entry),"exec")
    entry.write_text(entry_source)
    # zipfile extraction does not retain Unix execute bits.
    for wrapper in rapt.rglob("gradlew"):
        wrapper.chmod(wrapper.stat().st_mode | 0o111)
    # Hook the Gradle wrapper itself, not a version-specific Python statement.
    wrapper=rapt/"prototype/gradlew"
    if not wrapper.is_file(): raise RuntimeError("RAPT prototype Gradle wrapper missing")
    original=wrapper.with_name("gradlew-original")
    wrapper.rename(original)
    original.chmod(original.stat().st_mode | 0o111)
    wrapper.write_text("""#!/usr/bin/env bash
set -euo pipefail
HERE="$(cd "$(dirname "$0")" && pwd)"
for arg in "$@"; do
    case "$arg" in
        assembleRelease|:app:assembleRelease)
            python3 "$FORJA_BUILD_SCRIPT" --inject "$HERE"
            break
            ;;
    esac
done
exec "$HERE/gradlew-original" "$@"
""")
    wrapper.chmod(0o755)
    project=work/"ForjaRuntime"
    (project/"game").mkdir(parents=True,exist_ok=True)
    (project/"game/script.rpy").write_text('define config.name = "Forja"\ndefine config.version = "'+APP_VERSION+'"\nlabel start:\n    "Forja runtime"\n    return\n')
    (project/"android.json").write_text(json.dumps(dict(package=("com.mxlfall.forja.lab" if os.environ.get("FORJA_RGSS_LAB_DIR") and not PRIVATE_CANDIDATE else "com.mxlfall.forja"),name="Forja",icon_name="Forja",version=APP_VERSION,numeric_version=APP_VERSION_CODE,orientation="sensorLandscape",permissions=["VIBRATE"],store="none",update_always=True,update_icons=True,update_keystores=True)))
    run("keytool","-genkeypair","-storetype","PKCS12","-keystore",project/"android.keystore","-alias","android","-storepass","android","-keypass","android","-keyalg","RSA","-keysize","2048","-validity","7","-dname","CN=Temporary CI only")
    shutil.copy2(project/"android.keystore",project/"bundle.keystore")
    env=dict(os.environ,SDL_AUDIODRIVER="dummy",SDL_VIDEODRIVER="dummy",FORJA_BUILD_SCRIPT=str(pathlib.Path(__file__).resolve()),FORJA_COMMON_ZIP=str(common_zip))
    # Check the actual shared screen source with the modern SDK as well.
    # Independent synthetic project: it is never included in the released APK.
    lint_project=work/"ForjaControlsLint"
    (lint_project/"game").mkdir(parents=True,exist_ok=True)
    shutil.copy2(ROOT/"runtime/forja_controls.rpy",lint_project/"game/zz_forja_controls.rpy")
    (lint_project/"game/script.rpy").write_text(
        'define config.name = "Forja controls lint"\ninit -999 python:\n    import os\n    os.environ["FORJA_GAME_DIR"] = config.gamedir\nlabel start:\n    "Teste de controles"\n    return\n',encoding="utf-8")
    with (ROOT/"renpy8-lint.txt").open("w",encoding="utf-8") as report:
        run("bash",sdk/"renpy.sh",lint_project,"lint",env=env,stdout=report,stderr=subprocess.STDOUT)
    lint=(ROOT/"renpy8-lint.txt").read_text(encoding="utf-8",errors="replace")
    print(lint,flush=True)
    if re.search(r"(?im)^.*(?:has no property|is not a known|is not a keyword argument|is not defined|not a valid|could not parse|is not a screen|traceback \(most recent call last\)|exception:).*$",lint):
        raise RuntimeError("Ren'Py 8 controls lint reported compatibility issues")
    output=work/"output";output.mkdir(exist_ok=True)
    # RAPT uses the temporary key only for the intermediate APK. The workflow
    # replaces that signature with the permanent Forja key, then verifies it.
    run("bash",sdk/"renpy.sh",sdk/"launcher","android_build",project,"--destination",output,env=env)
    apks=list(output.glob("*.apk"))
    if len(apks)!=1: raise RuntimeError("Expected exactly one universal Ren'Py APK")
    dest=ROOT/"app/build/outputs/apk/release/app-release-unsigned.apk"
    dest.parent.mkdir(parents=True,exist_ok=True)
    shutil.copy2(apks[0],dest)
    rar5_payload=os.environ.get("FORJA_RAR5_PAYLOAD")
    if (VALIDATE_V060 or VALIDATE_V061) and not rar5_payload:
        raise RuntimeError("v0.6.0 requires RAR5 in the final APK")
    if rar5_payload:
        from forja_rar5_payload import verify as verify_rar5
        verify_rar5(dest,rar5_payload)
    with zipfile.ZipFile(dest) as z:
        names=set(z.namelist())
        if "lib/arm64-v8a/librenpython.so" not in names: raise RuntimeError("Native Ren'Py runtime missing")
        if "assets/private.mp3" not in names: raise RuntimeError("Ren'Py Python runtime missing")
        for splash in ("android-presplash","android-downloading"):
            if "assets/"+splash+".png" not in names or "assets/"+splash+".jpg" in names:
                raise RuntimeError("Custom Forja splash missing or duplicated")
        buttons=ROOT/"app/src/main/assets/forja-art/Forja_Botoes.zip"
        if buttons.is_file():
            name="assets/forja-art/Forja_Botoes.zip"
            if name not in names or z.read(name)!=buttons.read_bytes():
                raise RuntimeError("New Forja control pack missing or altered in APK")
            extra=ROOT/"app/src/main/assets/forja-art/Forja_Botoes_Extras.json"
            name="assets/forja-art/Forja_Botoes_Extras.json"
            if name not in names or z.read(name)!=extra.read_bytes():
                raise RuntimeError("Forja supplements missing or altered in APK")
        for obsolete in ("console-art.zip", "virtual-buttons.zip"):
            if "assets/forja-art/"+obsolete in names:
                raise RuntimeError("Obsolete artwork bundled in rebuild APK: "+obsolete)
        if os.environ.get("FORJA_LEGACY_DIR"):
            required={"assets/forja7/private.mp3","assets/forja7/common.zip","assets/forja7/controls.rpy","lib/arm64-v8a/librenpython7.so","lib/armeabi-v7a/librenpython7.so"}
            if not required.issubset(names):raise RuntimeError("Dual runtime payload missing: "+str(required-names))
        if "assets/forja-controls.rpy" not in names: raise RuntimeError("Forja controls missing")
        if z.read("assets/forja-controls.rpy")!=(ROOT/"runtime/forja_controls.rpy").read_bytes(): raise RuntimeError("Bundled controls differ from source")
        if z.read("assets/forja-modern-save.js")!=(ROOT/"app/src/main/assets/forja-modern-save.js").read_bytes(): raise RuntimeError("Bundled MV/MZ bridge differs from source")
        if z.read("assets/forja-modern-media.js")!=(ROOT/"app/src/main/assets/forja-modern-media.js").read_bytes(): raise RuntimeError("Bundled MV media adapter differs from source")
        if z.read("assets/forja-modern-performance.js")!=(ROOT/"app/src/main/assets/forja-modern-performance.js").read_bytes(): raise RuntimeError("Bundled MV/MZ performance adapter differs from source")
        if z.read("assets/forja-desktop.js")!=(ROOT/"app/src/main/assets/forja-desktop.js").read_bytes(): raise RuntimeError("Bundled desktop bridge differs from source")
        if (ROOT/"forja-oval.png").is_file() and z.read("assets/forja-oval.png")!=(ROOT/"forja-oval.png").read_bytes(): raise RuntimeError("Bundled oval icon differs from original")
        if "assets/forja-common.zip" not in names: raise RuntimeError("Forja common archive missing")
        import io
        with zipfile.ZipFile(io.BytesIO(z.read("assets/forja-common.zip"))) as common_archive:
            common_names=set(common_archive.namelist())
            if not {"_errorhandling.rpym","_errorhandling.rpymc"}.intersection(common_names):
                raise RuntimeError("Forja common _errorhandling missing from APK")
            if common_archive.testzip() is not None: raise RuntimeError("Corrupt Forja common archive")
        # Verify the actual bundled bootstrap, rather than only the SDK source.
        import io
        with tarfile.open(fileobj=io.BytesIO(z.read("assets/private.mp3")),mode="r:*") as tar:
            mains=[x for x in tar.getmembers() if x.isfile() and x.name.lstrip("./")=="main.py"]
            if len(mains)!=1: raise RuntimeError("Bundled main.py missing")
            data=tar.extractfile(mains[0]).read()
            if b"FORJA_GAME_DIR" not in data or b"FORJA_LOG_DIR" not in data or b"FORJA_COMMON_DIR" not in data:
                raise RuntimeError("Forja bootstrap did not reach the APK")
    print("Ren'Py APK generated; permanent signing still required.")
if __name__=="__main__":
    if len(sys.argv)==3 and sys.argv[1]=="--inject": inject(pathlib.Path(sys.argv[2]))
    else: build()

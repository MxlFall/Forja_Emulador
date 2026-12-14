#!/usr/bin/env python3
"""Isolate the SDL Java/JNI namespace and install an internal synthetic test entry."""
import json
import pathlib
import shutil
import io
import zipfile
import sys
import xml.etree.ElementTree as ET

root = pathlib.Path(sys.argv[1]).resolve()
fixtures = pathlib.Path(sys.argv[2]).resolve()
app = root / "app"
java = app / "src/main/java"
jni = app / "jni"
replacements = (
    ("org.libsdl.app", "com.forja.rgss.sdl"),
    ("org/libsdl/app", "com/forja/rgss/sdl"),
    ("org_libsdl_app", "com_forja_rgss_sdl"),
)
changes = []
# Source only; no binary edits, no modifications to the released Forja.
for base in (java, jni/"SDL2"/"src", jni/"SDL2"/"include", jni/"mkxp-z"/"src", jni/"mkxp-z"/"binding"):
    for path in sorted(base.rglob("*")):
        if not path.is_file() or path.suffix not in (".java",".c",".cpp",".h",".hpp"):
            continue
        text = path.read_text(encoding="utf-8",errors="surrogateescape")
        fixed = text
        for old,new in replacements:
            fixed = fixed.replace(old,new)
        if fixed != text:
            path.write_text(fixed,encoding="utf-8",errors="surrogateescape")
            changes.append(str(path.relative_to(root)))
if not any("SDL_android.c" in name for name in changes):
    raise RuntimeError("SDL native JNI names not found")
src=java/"org/libsdl/app"
dst=java/"com/forja/rgss/sdl"
dst.parent.mkdir(parents=True,exist_ok=True)
shutil.move(str(src),str(dst))
if not (dst/"SDLActivity.java").is_file():
    raise RuntimeError("Renamed SDL Java activity missing")
shutil.copytree(fixtures,app/"src/main/assets/forja-smoke",dirs_exist_ok=True)
save_router = pathlib.Path(__file__).resolve().parents[1]/"runtime/forja_rpg_saves.rb"
for version in (1,2,3):
    path=app/"src/main/assets/forja-smoke"/("rgss"+str(version))
    code=save_router.read_text(encoding="utf-8")
    (path/"forja-save-router.rb").write_text(code+"\nForjaRpgSaves.install(Dir.pwd, File.expand_path('../saves-rgss"+str(version)+"'), "+str(version)+")\n",encoding="utf-8")
    cfg=path/"mkxp.json"
    data=json.loads(cfg.read_text())
    data["preloadScript"]=["forja-save-router.rb"]
    cfg.write_text(json.dumps(data))

# Use the exact user-supplied PNGs, not a redrawn or circular approximation.
repo=pathlib.Path(__file__).resolve().parents[1]
buttons=app/"src/main/assets/forja-rpg-buttons"
buttons.mkdir(parents=True,exist_ok=True)
shutil.copy2(repo/"forja-oval.png",buttons/"forja-oval.png")
from forja_runtime_art import RGSS_BUTTONS, read_buttons
images = read_buttons(RGSS_BUTTONS.values())
for name, entry in RGSS_BUTTONS.items():
    (buttons/name).write_bytes(images[entry])

# An explicit test-only activity, accepting only a fixture number, never an
# arbitrary path or external script. The upstream game Activity stays private.
lab=java/"com/hatkid/mkxpz/ForjaSmokeActivity.java"
lab.write_text(r'''package com.hatkid.mkxpz;
import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.util.Log;
import java.io.*;

public final class ForjaSmokeActivity extends Activity {
    private void extract(String asset,File dest)throws IOException{
        String[] entries=getAssets().list(asset);
        if(entries!=null&&entries.length>0){
            if(!dest.isDirectory()&&!dest.mkdirs())throw new IOException("Cannot make "+dest);
            for(String entry:entries)extract(asset+"/"+entry,new File(dest,entry));
            return;
        }
        try(InputStream in=getAssets().open(asset);OutputStream out=new FileOutputStream(dest)){
            byte[] buffer=new byte[16384];int n;
            while((n=in.read(buffer))!=-1)out.write(buffer,0,n);
        }
    }
    @Override public void onCreate(Bundle state){
        super.onCreate(state);
        int rgss=getIntent().getIntExtra("rgss",1);
        if(rgss<1||rgss>3){finish();return;}
        try{
            File game=new File(getFilesDir(),"forja-smoke/rgss"+rgss);
            extract("forja-smoke/rgss"+rgss,game);
            File saves=new File(game.getParentFile(),"saves-rgss"+rgss);
            if(!saves.isDirectory()&&!saves.mkdirs())throw new IOException("Cannot create saves");
            String ext=rgss==1?"rxdata":rgss==2?"rvdata":"rvdata2";
            new File(saves,"Save01."+ext).delete();
            new File(game,"forja-smoke-saves.txt").delete();
            new File(game,"forja-smoke-started.txt").delete();
            new File(game,"forja-smoke-input.txt").delete();
            new File(new File(getFilesDir(),"forja-smoke-captures"),"rgss"+rgss+".png").delete();
            Intent run=new Intent(this,MainActivity.class);
            run.putExtra(MainActivity.EXTRA_GAME_PATH,game.getAbsolutePath());
            run.putExtra(MainActivity.EXTRA_GAME_TITLE,"Forja smoke RGSS"+rgss);
            run.putExtra(MainActivity.EXTRA_GAME_ID,"forja-smoke-"+rgss);
            run.putExtra(MainActivity.EXTRA_RGSS,rgss);
            run.putExtra(MainActivity.EXTRA_SCRIPTS,"Data/Scripts."+(rgss==1?"rxdata":rgss==2?"rvdata":"rvdata2"));
            startActivity(run);
            finish();
        }catch(Exception e){Log.e("ForjaSmoke","Fixture launch failed",e);finish();}
    }
}
''',encoding="utf-8")
# Replace only the synthetic test's overlay; retain the upstream real-game UI.
control_source=pathlib.Path(__file__).resolve().parents[1]/"runtime/rpgm/ForjaRpgControls.java"
shutil.copy2(control_source,java/"com/hatkid/mkxpz/ForjaRpgControls.java")
activity=java/"com/hatkid/mkxpz/MainActivity.java"
source=activity.read_text(encoding="utf-8")
anchor="        handleIntentAction(getIntent());"
if source.count(anchor)!=1:
    raise RuntimeError("Game activity hook changed")
source=source.replace(anchor,'''        if (mGameId.startsWith("forja-smoke-")) {
            mTouch.setVisibility(android.view.View.GONE);
            if(mMenuButton != null)mMenuButton.setVisibility(android.view.View.GONE);
            new ForjaRpgControls(this,(RelativeLayout)mLayout);
        }
'''+anchor,1)
activity.write_text(source,encoding="utf-8")
manifest=app/"src/main/AndroidManifest.xml"
tree=ET.parse(manifest)
ns="{http://schemas.android.com/apk/res/android}"
application=tree.getroot().find("application")
ET.SubElement(application,"activity",{ns+"name":".ForjaSmokeActivity",ns+"exported":"true"})
tree.write(manifest,encoding="utf-8",xml_declaration=True)
report={"namespace":"com.forja.rgss.sdl","changed_sources":changes,"fixture_only":True}
pathlib.Path("rpgm-isolation.json").write_text(json.dumps(report,indent=2))
print(json.dumps(report,indent=2))

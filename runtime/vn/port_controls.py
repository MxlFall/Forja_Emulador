#!/usr/bin/env python3
"""Port the previous Forja's real VN controls, using the new launcher's art."""
import base64
import hashlib
import json
from pathlib import Path
import shutil
import subprocess
import os
import zipfile

HERE=Path(__file__).resolve().parent
ROOT=HERE.parents[1]
LEGACY=HERE/"legacy-source"
SHARED=("ForjaEngineOverlay","ForjaInputState","ForjaControlLayout","ForjaVisual",
        "ForjaProfileMenu","ForjaProfileStore","ForjaProfileRules","ForjaButtonArt",
        "ForjaVirtualStick","ForjaGamepad","ForjaButtonFiles","ForjaEditorDrag","ForjaControlPreviews")

def replace(s,old,new):
    if s.count(old)!=1: raise RuntimeError("VN control port anchor missing: "+old[:100])
    return s.replace(old,new,1)

def controls(generation):
    src=(LEGACY/"runtime/forja_controls.rpy").read_text(encoding="utf-8")
    if generation=="7":
        src=replace(src,"import os as _forja_os","import os as _forja_os\n    import io as _forja_io")
        src=replace(src,'with open(path, "r", encoding="utf-8")','with _forja_io.open(path, "r", encoding="utf-8")')
        src=replace(src,'with open(temp, "w", encoding="utf-8")','with _forja_io.open(temp, "w", encoding="utf-8")')
        src=replace(src,'_forja_json.dump(dict(draft), stream, ensure_ascii=False)','stream.write(_forja_json.dumps(dict(draft), ensure_ascii=False).decode("utf-8") if isinstance(_forja_json.dumps(dict(draft), ensure_ascii=False), bytes) else _forja_json.dumps(dict(draft), ensure_ascii=False))')
        src=replace(src,"_forja_os.replace(temp, path)","_forja_os.rename(temp, path)")
    # Translation is intentionally deferred; no translation path or extraction command.
    src=replace(src,'return _forja_extract_texts()','return renpy.notify("Tradução será integrada com RPG Maker.")')
    return src

def stage_java(java):
    legacy=LEGACY/"app/src/main/java/com/mxlfall/forja"
    target=java.parent.parent.parent.parent/"com/mxlfall/forja"
    # java = .../src/main/java/org/renpy/android/PythonSDLActivity.java
    target.mkdir(parents=True,exist_ok=True)
    for name in SHARED:
        dest=target/(name+".java")
        if dest.exists(): raise RuntimeError("Duplicate control class "+name)
        src=(legacy/(name+".java")).read_text(encoding="utf-8")
        if name=="ForjaEngineOverlay":
            src=replace(src,'return ForjaProfileRules.keyboardMode(setting);','return ForjaProfileRules.keyboardMode(setting==null?activity.getIntent().getStringExtra("forja_keyboard_mode"):setting);')
            # Native per-game edits and explicit native profiles override launcher defaults.
            src=replace(src,'inherited=state.inherited(system,id);','''java.util.Map<String,String> merged=new java.util.LinkedHashMap<>();
                if(!state.universalActive)try{
                    org.json.JSONObject defaults=new org.json.JSONObject(activity.getIntent().getStringExtra("forja_control_defaults"));
                    java.util.Iterator<String> keys=defaults.keys();
                    while(keys.hasNext()){String key=keys.next();merged.put(key,defaults.getString(key));}
                }catch(Exception ignored){}
                merged.putAll(state.inherited(system,id));
                inherited=merged;''')
            src=replace(src,'if(commandEngine!=ForjaProfileRules.CommandEngine.RGSS||input==null||codes.length!=ForjaProfileRules.commandIds(commandEngine).length)return;','if(input==null||codes.length!=ForjaProfileRules.commandIds(commandEngine).length)return;')
        if name=="ForjaProfileRules":
            # Ren'Py's bridge consumes discrete actions; permit only separated single-action steps.
            src=replace(src,'if(engine==CommandEngine.RENPY||codes==null||codes.length!=commandIds(engine).length)return null;','if(codes==null||codes.length!=commandIds(engine).length)return null;')
            src=replace(src,'ComboStep step=steps.get(i);','ComboStep step=steps.get(i);\n            if(engine==CommandEngine.RENPY&&(step.commands.contains(",")||step.holdMs+step.gapMs<250))return null;')
            src=replace(src,'if(timedComboValue(value))return engine!=CommandEngine.RENPY&&parseTimedCombo(engine,value)!=null?value:null;','''if(timedComboValue(value)){
            java.util.List<ComboStep> steps=parseTimedCombo(engine,value);
            if(steps==null)return null;
            if(engine==CommandEngine.RENPY)for(ComboStep step:steps)if(step.commands.contains(",")||step.holdMs+step.gapMs<250)return null;
            return value;
        }''')
        if name=="ForjaGamepad":
            src=replace(src,'String value=digital(inherited.get(PAD_PREFIX+id));','''String semantic=inherited.get(PAD_PREFIX+id);
        if(semantic==null&&engine==ForjaProfileRules.CommandEngine.RENPY){
            int split=id.lastIndexOf(":key:");
            if(split>=0)semantic=inherited.get(PAD_PREFIX+"standard"+id.substring(split));
        }
        String value=digital(semantic);''')
        if name=="ForjaVisual":
            src=replace(src,'"Teclado","Tradução","Sair"','"Teclado","Sair"')
            src=replace(src,'"key","globe","close"','"key","close"')
        dest.write_text(src,encoding="utf-8")
    keyboard=(legacy/"ForjaCompactKeyboard.java").read_text(encoding="utf-8")
    java.with_name("ForjaCompactKeyboard.java").write_text(replace(keyboard,"package com.mxlfall.forja;","package org.renpy.android;"),encoding="utf-8")
    edge=(LEGACY/"runtime/android/ForjaEdgeControls.java").read_text(encoding="utf-8")
    edge=replace(edge,'()->gameKeyboard(),()->closeAndSend("extract_texts"),()->closeAndSend("quit")','()->gameKeyboard(),()->closeAndSend("quit")')
    edge=replace(edge,'            boolean exact=false;','            if(bitmap==null)bitmap=controlEditor.buttonImage(path);\n            boolean exact=isForge&&bitmap!=null;')
    edge=replace(edge,'''        controlEditor.enableDiscreteBindings(command->{
            if(!quickAvailable()||!visible)return;
            if("confirm".equals(command))send("ok");
            else if("cancel".equals(command))send("back");
            else send(command);
        });''','''        controlEditor.enableHeldCombos(navigation,new int[]{KeyEvent.KEYCODE_ENTER,KeyEvent.KEYCODE_ESCAPE,KeyEvent.KEYCODE_Z,KeyEvent.KEYCODE_X,
            KeyEvent.KEYCODE_DPAD_LEFT,KeyEvent.KEYCODE_DPAD_UP,KeyEvent.KEYCODE_DPAD_RIGHT,KeyEvent.KEYCODE_DPAD_DOWN});''')
    # Keep the capture control connected to the authorized destination.
    edge=replace(edge,'camera=new IconButton("Captura de tela","02_funcoes/captura_de_tela.png",true,"capture");','camera=new IconButton("Captura de tela","02_funcoes/captura_de_tela.png",true,"capture");')
    java.with_name("ForjaEdgeControls.java").write_text(edge,encoding="utf-8")

def stage_art(output):
    pack=json.loads((ROOT/"app/src/main/assets/assets/forja-buttons.json").read_text())
    if pack.get("format")!="forja-buttons-original" or len(pack["paths"])!=494:
        raise RuntimeError("Unexpected approved button catalog")
    aliases={"03_acao/ok.png":"03_comandos/ok.png","02_funcoes/avancar.png":"03_comandos/avancar.png",
             "02_funcoes/voltar.png":"03_comandos/voltar.png","02_funcoes/menu.png":"03_comandos/menu.png",
             "02_funcoes/ocultar.png":"14_forja/ocultar.png","02_funcoes/mostrar.png":"14_forja/mostrar.png",
             "02_funcoes/captura_de_tela.png":"14_forja/captura_de_tela.png","11_forja/forja.png":"14_forja/forja.png"}
    for name in ("cima","baixo","esquerda","direita"):
        aliases["cursores_1/"+name+".png"]="02_cursores/modelo_1/"+name+".png"
    if not all(name in pack["paths"] for name in aliases.values()): raise RuntimeError("Approved button alias missing")
    dest=output/"assets/forja-art/Forja_Botoes.zip"
    dest.parent.mkdir(parents=True,exist_ok=True)
    with zipfile.ZipFile(dest,"w",compression=zipfile.ZIP_DEFLATED) as z:
        for name,key in sorted(pack["paths"].items()):
            data=base64.b64decode(pack["assets"][key].split(",",1)[1],validate=True)
            if data[:4]!=b"RIFF" or data[8:12]!=b"WEBP": raise RuntimeError("Unexpected button encoding")
            # Convert losslessly to PNG: old Java uses BitmapFactory and expects these paths.
            from PIL import Image
            from io import BytesIO
            image=Image.open(BytesIO(data)).convert("RGBA")
            png=BytesIO();image.save(png,format="PNG")
            z.writestr(name,png.getvalue())
        z.writestr("migracao_v4.json",json.dumps(aliases,sort_keys=True))
    return hashlib.sha256(dest.read_bytes()).hexdigest()

def add_common(work,output):
    report={}
    for generation,version in (("7","7.8.7"),("8","8.5.0")):
        src=controls(generation)
        sdk=work/("work"+generation)/("renpy-"+version+"-sdk")
        lint=work/("controls-lint"+generation)
        game=lint/"game";game.mkdir(parents=True)
        (game/"zz_forja_controls.rpy").write_text(src,encoding="utf-8")
        (game/"script.rpy").write_text('define config.name = "Forja controls lint"\nlabel start:\n    "Forja test"\n    return\n')
        result=subprocess.run(["bash",str(sdk/"renpy.sh"),str(lint),"lint"],env=dict(os.environ,SDL_AUDIODRIVER="dummy",SDL_VIDEODRIVER="dummy"),text=True,stdout=subprocess.PIPE,stderr=subprocess.STDOUT)
        print(result.stdout,flush=True)
        import re
        if result.returncode or re.search(r"(?im)^.*(?:has no property|is not a known|is not a keyword argument|is not defined|not a valid|could not parse|is not a screen|traceback \(most recent call last\)|exception:).*$",result.stdout):
            raise RuntimeError("VN controls lint failed: "+version)
        common=output/"assets"/("forja"+generation)/"common.zip"
        with zipfile.ZipFile(common,"a",compression=zipfile.ZIP_DEFLATED) as z:
            if "zz_forja_controls.rpy" in z.namelist(): raise RuntimeError("Duplicate controls")
            z.writestr("zz_forja_controls.rpy",src)
        report[generation]={"source_sha256":hashlib.sha256(src.encode()).hexdigest(),"common_sha256":hashlib.sha256(common.read_bytes()).hexdigest(),"lint":True}
    return report

UI=r'''
    private File forjaUiDir;
    private ForjaEdgeControls forjaEdge;
    @Override public boolean dispatchKeyEvent(android.view.KeyEvent event) {
        if (forjaEdge!=null && hasWindowFocus() && forjaEdge.gamepadKey(event)) return true;
        return super.dispatchKeyEvent(event);
    }
    @Override public boolean dispatchGenericMotionEvent(android.view.MotionEvent event) {
        if (forjaEdge!=null && hasWindowFocus() && forjaEdge.gamepadMotion(event)) return true;
        return super.dispatchGenericMotionEvent(event);
    }
    private void showForjaEdge() {
        if(forjaEdge!=null || forjaUiDir==null || mLayout==null)return;
        forjaEdge=new ForjaEdgeControls(this,forjaUiDir,null,getIntent().getBooleanExtra("forja_show_controls",false));
        mLayout.addView(forjaEdge,new android.widget.RelativeLayout.LayoutParams(-1,-1));
    }
'''

ENV=r'''
            File session=new File(getCacheDir(),"vn-ui-"+java.util.UUID.randomUUID().toString());
            if(!session.mkdir())throw new java.io.IOException("VN controls bridge unavailable");
            forjaUiDir=session;
            nativeSetEnv("FORJA_UI_DIR",session.getAbsolutePath());
            nativeSetEnv("FORJA_CONFIG","{}");
            nativeSetEnv("FORJA_GENERAL_CONFIG","{}");
            nativeSetEnv("FORJA_TRANSLATION_DIR","");
            String capture=getIntent().getStringExtra("forja_capture_dir");
            nativeSetEnv("FORJA_CAPTURE_DIR",capture==null?"":capture);
'''

def patch_activity(source):
    source=replace(source,'nativeSetEnv("FORJA_COMMON_DIR",installForjaCommon().getPath());','nativeSetEnv("FORJA_COMMON_DIR",installForjaCommon().getPath());'+ENV)
    source=replace(source,"if (mActivity.mPresplash != null) {","mActivity.showForjaEdge();\n                if (mActivity.mPresplash != null) {")
    i=source.rfind("}")
    return source[:i]+UI+source[i:]

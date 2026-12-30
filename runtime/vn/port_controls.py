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
import runpy

HERE=Path(__file__).resolve().parent
ROOT=HERE.parents[1]
LEGACY=HERE/"legacy-source"
toggle109=runpy.run_path(str(HERE/"control_toggle109.py"))["apply"]
SHARED=("ForjaEngineOverlay","ForjaInputState","ForjaControlLayout","ForjaVisual",
        "ForjaProfileMenu","ForjaProfileStore","ForjaProfileRules","ForjaButtonArt",
        "ForjaVirtualStick","ForjaGamepad","ForjaButtonFiles","ForjaEditorDrag","ForjaControlPreviews")

def replace(s,old,new):
    if s.count(old)!=1: raise RuntimeError("VN control port anchor missing: "+old[:100])
    return s.replace(old,new,1)

def controls(generation):
    src=toggle109("forja_controls.rpy",(LEGACY/"runtime/forja_controls.rpy").read_text(encoding="utf-8"))
    capture_start=src.index('        def _forja_capture():')
    capture_end=src.index('        # Same supported values as RenPyConfig.',capture_start)
    src=src[:capture_start]+(HERE/'capture112.rpy.inc').read_text(encoding='utf-8')+'\n'+src[capture_end:]
    if generation=="7":
        src=replace(src,"import os as _forja_os","import os as _forja_os\n    import io as _forja_io")
        src=replace(src,'with open(path, "r", encoding="utf-8")','with _forja_io.open(path, "r", encoding="utf-8")')
        src=replace(src,'with open(temp, "w", encoding="utf-8")','with _forja_io.open(temp, "w", encoding="utf-8")')
        src=replace(src,'_forja_json.dump(dict(draft), stream, ensure_ascii=False)','stream.write(_forja_json.dumps(dict(draft), ensure_ascii=False).decode("utf-8") if isinstance(_forja_json.dumps(dict(draft), ensure_ascii=False), bytes) else _forja_json.dumps(dict(draft), ensure_ascii=False))')
        src=replace(src,"_forja_os.replace(temp, path)","_forja_os.rename(temp, path)")
    src=replace(src,'        def _forja_poll_bridge(_initialized=[False]):',(HERE/"held-input.rpy.inc").read_text(encoding="utf-8")+'        def _forja_poll_bridge(_initialized=[False]):')
    # Acknowledge the latest explicit request even when the native skip state
    # did not change (e.g. two quick taps or a stop at a choice).
    src=replace(src,'                if skipping == _previous[0]:','                if (skipping, receipt) == _previous[0]:')
    src=replace(src,'                skipping = bool(Skip().get_selected())','                receipt = _forja_poll_advance()\n                skipping = bool(config.skipping)')
    src=replace(src,'_forja_json.dump({"skipping": skipping}, stream)','_forja_json.dump({"skipping": skipping, "receipt": receipt}, stream)')
    src=replace(src,'                _previous[0] = skipping','                _previous[0] = (skipping, receipt)')
    # Cap only the automatic profile. Keep lower game-defined budgets and
    # custom cache policies (image_cache_size counts screens, not MiB).
    src=replace(src,'        if _forja_fps in (15, 20, 30, 60):','''        if _forja_cfg.get("limitedRam", False):
            if config.image_cache_size is None and config.image_cache_size_mb is not None:
                config.image_cache_size_mb = min(config.image_cache_size_mb, 160)
            if isinstance(config.predict_statements, int):
                config.predict_statements = min(config.predict_statements, 8)
        if _forja_fps in (15, 20, 30, 60):''')
    # Use the existing runtime settings screen and its atomic JSON writer.
    src=replace(src,'fallback = _forja_json.loads(_forja_os.environ.get("FORJA_GENERAL_CONFIG", "{}"))','fallback = _forja_json.loads(_forja_os.environ.get("FORJA_GENERAL_CONFIG" if scope == "general" else "FORJA_CONFIG", "{}"))')
    src=replace(src,'                if command == "advance":','                if command == "restart_game":\n                    return Confirm("Reiniciar o jogo? O progresso não salvo será perdido.", yes=Function(_forja_restart))()\n                if command == "advance":')
    src=replace(src,'                if command == "advance":\n                    return Skip()()', '                if command == "stop_advance":\n                    _forja_stop_skip()\n                    return\n                if command == "advance":\n                    if config.skipping:\n                        _forja_stop_skip()\n                        return\n                    return Skip()()')
    # Only expose settings actually applied by this integrated runtime.
    src=replace(src,'for title, key in [("Economizar memória", "lowMemory"), ("Reduzir transições", "reduceTransitions"), ("Mostrar controles ao iniciar", "gamepad")]:',
                'for title, key in [("Reduzir transições e mostrar texto imediato", "reduceTransitions")]:')
    # Preserve digest identity and record bounded game-relative origin labels.
    begin=src.index("        def _forja_build_catalog():")
    end=src.index("        def _forja_extract_texts():",begin)
    cat=src[begin:end]
    cat=replace(cat,"            entries = {}","            entries = {}\n            origins = {}")
    cat=replace(cat,"            def add(text):","            def add(text, filename):")
    cat=replace(cat,'''                if ident in entries:
                    return
                size[0] += len(raw) + 100
                if len(entries) >= 100000 or size[0] > 24 * 1024 * 1024:
                    raise ValueError("Catálogo grande demais; original preservado.")
                entries[ident] = text''','''                filename = (filename or "").replace("\\\\", "/")
                if "/game/" in filename:
                    filename = "game/" + filename.split("/game/", 1)[1]
                elif not filename.startswith("game/"):
                    filename = "game/" + filename.rsplit("/", 1)[-1]
                if len(filename) > 512 or any(part in ("", ".", "..") for part in filename.split("/")):
                    filename = "game/arquivo-desconhecido"
                if ident not in entries:
                    size[0] += len(raw) + 100
                    if len(entries) >= 100000:
                        raise ValueError("Catálogo grande demais; original preservado.")
                    entries[ident] = text
                    origins[ident] = set()
                if filename not in origins[ident]:
                    origins[ident].add(filename)
                    size[0] += len(filename.encode("utf-8")) + 8
                if size[0] > 24 * 1024 * 1024:
                    raise ValueError("Catálogo grande demais; original preservado.")''')
    cat=replace(cat,"add(node.what)","add(node.what, node.filename)")
    cat=replace(cat,"add(item[0])","add(item[0], node.filename)")
    cat=replace(cat,"add(text)","add(text, filename)")
    cat=replace(cat,'"source":entries[k]', '"source":entries[k],"files":sorted(origins[k])')
    src=src[:begin]+cat+src[end:]
    # FileLoad resumes the saved scene by raising RestartContext. Forward
    # engine control flow while still reporting ordinary bridge errors.
    error='            except Exception:\n                try:\n                    renpy.notify("Comando Forja indisponível.")'
    src=replace(src,error,'            except renpy.game.CONTROL_EXCEPTIONS:\n                raise\n'+error)
    # A Ren'Py settings screen lives under the Android overlay. Suspend the
    # launchers until the screen is dismissed by either Save or Cancel.
    src=replace(src,'        _forja_interface_hidden = [False]', '''        _forja_interface_hidden = [False]
        _forja_quick_receipt = [0]
        def _forja_settings_visible(visible):
            _forja_interface_hidden[0] = visible
            _forja_write_state()''')
    src=replace(src,'screen forja_runtime_settings(scope):', '''screen forja_runtime_settings(scope):
    on "show" action Function(_forja_settings_visible, True, _update_screens=False)
    on "hide" action Function(_forja_settings_visible, False, _update_screens=False)''')
    src=replace(src,'"slots":slots, "interfaceHidden"', '"slots":slots, "muted":getattr(renpy.game.interface, "forja_muted", False), "quickReceipt":_forja_quick_receipt[0], "interfaceHidden"')
    src=replace(src,'                    save_action()\n                    _forja_write_state(True)', '''                    save_action()
                    if _forja_os.path.isfile(_forja_slot_path(_forja_slot_name(7))):
                        _forja_quick_receipt[0] += 1
                    _forja_write_state(True)''')
    # FileSave completes synchronously. Avoid inflating all seven screenshots
    # four more times after every save on the game's thread.
    src=src.replace('_forja_refresh_slots[0] = 4','_forja_refresh_slots[0] = 0')
    src=replace(src,'                if command == "capture":','''                if command in ("mute", "unmute"):
                    renpy.game.interface.forja_muted = command == "mute"
                    _forja_write_state()
                    return
                if command == "fps_toggle":
                    if renpy.get_screen("forja_fps"):
                        return Hide("forja_fps")()
                    return Show("forja_fps")()
                if command == "capture":''')
    src=replace(src,'screen forja_edge_bridge():','''init python:
    def _forja_frame_stats(st, at):
        frames = renpy.game.interface.frame_times
        label = "FPS --"
        if len(frames) > 1 and frames[-1] > frames[0]:
            interval = (frames[-1] - frames[0]) / (len(frames) - 1)
            label = "%.1f FPS   %.1f ms" % (1.0 / interval, interval * 1000)
        return Text(label, size=18, color="#F8D485", outlines=[(2, "#111", 0, 0)]), 1.0

screen forja_fps():
    zorder 96
    add DynamicDisplayable(_forja_frame_stats) xalign 0.98 yalign 0.02

screen forja_edge_bridge():''')
    # Read actual initialized metadata even for RPYC/RPA-only distributions.
    # This callback only runs during an ordinary user-initiated game session.
    src=replace(src,'            _done[0] = True\n            try:\n                import time','''            _done[0] = True
            try:
                folder = _forja_os.environ.get("FORJA_TRANSLATION_DIR", "")
                identity = _forja_os.environ.get("FORJA_CONTENT", "")
                if folder and len(identity) == 64:
                    metadata = {"sha": identity}
                    for field in ("name", "version"):
                        value = getattr(config, field, None)
                        if isinstance(value, type(u"")) or isinstance(value, str):
                            if 0 < len(value.strip()) <= 256:
                                metadata[field] = value.strip()
                    path = _forja_os.path.join(folder, "metadata109.json")
                    pending = path + ".tmp"
                    with open(pending, "w") as output:
                        _forja_json.dump(metadata, output, ensure_ascii=True)
                    _forja_os.rename(pending, path)
            except Exception:
                pass
            try:
                import time''')
    # Android UI lives outside Ren'Py. Refresh the game-only screenshot before
    # FileSave, just as the engine's own save menu does when it opens.
    for indent in (20,24):
        mark="\n"+" "*indent+"save_action()"
        prefix="\n"+" "*indent
        src=replace(src,mark,prefix+"try:"+prefix+"    renpy.take_screenshot()"+
                    prefix+"except Exception:"+prefix+"    pass"+mark)
    # Python 2 (Ren'Py 7) has no ZipExtFile context manager on some builds.
    src=replace(src,'                    with archive.open(info) as image:', '                    from contextlib import closing\n                    with closing(archive.open(info)) as image:')
    src=replace(src,'        def _forja_poll_bridge(_initialized=[False]):',(HERE/"continue.rpy.inc").read_text(encoding="utf-8")+'        def _forja_poll_bridge(_initialized=[False]):')
    src=replace(src,'            _forja_poll_input()','            _forja_poll_input()\n            _forja_checkpoint()')
    src=replace(src,'                if command == "restart_game":','                if command == "checkpoint":\n                    return _forja_checkpoint(True)\n                if command == "restart_game":')
    src=replace(src,'                    return Quit(confirm=True)()', '                    _forja_checkpoint(True)\n                    return Quit(confirm=True)()')
    return src

def panel_section(src,begin,end,value):
    i=src.index(begin)
    return src[:i]+value+src[src.index(end,i):]

def stage_java(java):
    legacy=LEGACY/"app/src/main/java/com/mxlfall/forja"
    target=java.parent.parent.parent.parent/"com/mxlfall/forja"
    # java = .../src/main/java/org/renpy/android/PythonSDLActivity.java
    target.mkdir(parents=True,exist_ok=True)
    # RAPT compiles before the launcher, so common helpers must live inside
    # the AAR, not depend on the consuming application's Java sources.
    diagnostics=target.parent/"forjaemulador/ForjaDiagnostics116.java"
    diagnostics.parent.mkdir(parents=True,exist_ok=True)
    if diagnostics.exists(): raise RuntimeError("Duplicate shared diagnostics")
    shutil.copy2(HERE/"shared-java/com/mxlfall/forjaemulador/ForjaDiagnostics116.java",diagnostics)
    shutil.copy2(HERE/"shared-java/com/mxlfall/forjaemulador/ExternalControlPrefs147.java",diagnostics.with_name("ExternalControlPrefs147.java"))
    shutil.copy2(HERE/"ForjaPositions154.java",target/"ForjaPositions154.java")
    shutil.copy2(HERE/"ForjaPanels.java",target/"ForjaPanels.java")
    shutil.copy2(HERE/"ForjaAdvance129.java",target/"ForjaAdvance129.java")
    for name in SHARED:
        dest=target/(name+".java")
        if dest.exists(): raise RuntimeError("Duplicate control class "+name)
        src=toggle109(name+".java",(legacy/(name+".java")).read_text(encoding="utf-8"))
        if name=="ForjaEngineOverlay":
            src=replace(src,'activity.getSharedPreferences("forja-touch-v1-"+id,Context.MODE_PRIVATE)','com.mxlfall.forjaemulador.ExternalControlPrefs147.open(activity,"forja-touch-v1-"+id)')
        if name=="ForjaGamepad":
            src=replace(src,'context.getSharedPreferences("forja-pad-v1-"+gameId,Context.MODE_PRIVATE)','com.mxlfall.forjaemulador.ExternalControlPrefs147.open(context,"forja-pad-v1-"+gameId)')
        if name=="ForjaProfileStore":
            src=replace(src,'''        directory=new File(context.getFilesDir(),"control-profiles");''','''        String path=context instanceof android.app.Activity?((android.app.Activity)context).getIntent().getStringExtra("forja_profiles_dir"):null;
        directory=path==null||path.isEmpty()?null:new File(path);''')
            src=replace(src,'''            if(!directory.isDirectory()&&!directory.mkdirs()&&!directory.isDirectory())
                throw new IOException("Não foi possível criar a biblioteca de perfis.");''','''            if(directory==null||!directory.isDirectory()||!directory.getAbsoluteFile().equals(directory.getCanonicalFile())||
                !"Controles".equals(directory.getName())||!"- Dados".equals(directory.getParentFile().getName())||
                !new File(directory,".forja-profiles-147").isFile())
                throw new IOException("Biblioteca externa de perfis indisponível.");''')
            src=replace(src,'''            add(s,p);return p;
        });''','''            for(ForjaProfileRules.Profile old:s.profiles.values())
                if(java.util.Objects.equals(old.system,p.system)&&old.settings.equals(p.settings))return old;
            add(s,p);return p;
        });''')
        if name=="ForjaButtonArt":
            # Old paths such as 02_funcoes/menu.png already match selectable().
            # Resolve the packaged aliases before validating and caching the real path.
            src=replace(src,'''        if(!selectable(path)){
            if(!path.matches("[a-z0-9_]+(/[a-z0-9_]+)*[.]png"))return null;
            String next=aliases(context).get(path);if(next!=null)return load(next);
            return null;
        }''','''        String mapped=aliases(context).get(path);
        if(mapped!=null)path=mapped;
        if(!selectable(path))return null;''')
        if name=="ForjaControlLayout":
            src=panel_section(src,"    @Override protected void onLayout(","    boolean isEditing()", (HERE/"positions154.java.inc").read_text(encoding="utf-8"))
            # Keep the original preference keys and per-engine profile rules.
            src=panel_section(src,"    private void select(Item i){","    void finish(boolean save){","")
            src=src[:src.index("    @Override public boolean onInterceptTouchEvent")]+(HERE/"layout-editor.java.inc").read_text(encoding="utf-8")+"}\n"
            src=replace(src,"    private float deltaX,deltaY;","")
            src=replace(src,"boolean launcher,enabled=true;","boolean launcher,enabled=true,locked,hidden;int padding,group;")
            src=replace(src,"boolean show=item.enabled&&","boolean show=item.enabled&&!item.hidden&&")
            src=replace(src,'        i.x=normalized(number(p+"x",-1));','''        i.locked=number(p+"locked",0)>0;
        i.group=Math.max(0,(int)number(p+"group",0));
        i.hidden=!"forja".equals(i.id)&&number(p+"hidden",0)>0;
        i.padding=(int)clamp(number(p+"padding",0),0,12);
        i.x=normalized(number(p+"x",-1));''')
            src=replace(src,'            values.put(p+"x",Float.toString(i.x));','''            values.put(p+"hidden",i.hidden?"1":"0");
            values.put(p+"locked",i.locked?"1":"0");
            values.put(p+"padding",Integer.toString(i.padding));
            values.put(p+"group",Integer.toString(i.group));
            values.put(p+"x",Float.toString(i.x));''')
            src=replace(src,'        requestLayout();invalidate();\n    }\n    Map<String,String> snapshot()', '        refreshVisibility();invalidate();\n    }\n    Map<String,String> snapshot()')
            src=replace(src,"        editing=false;pointer=-1;","        selection.clear();undo.clear();redo.clear();origins.clear();dragging=false;grid=false;java.util.Arrays.fill(values,null);\n        editing=false;pointer=-1;")
            src=replace(src,"void showGameplay(boolean show){gameplayVisible=show;", "void showGameplay(boolean show){if(show==gameplayVisible)return;gameplayVisible=show;")
            src=replace(src,"void showLaunchers(boolean show){launchersVisible=show;", "void showLaunchers(boolean show){if(show==launchersVisible)return;launchersVisible=show;")
        if name=="ForjaGamepad":
            # A canceled Android key-up releases ownership, but must never
            # dispatch its mapped launcher or finish a deliberate sequence.
            src=replace(src,'        String id=prefix(event.getDeviceId())+"key:"+key;','''        String id=prefix(event.getDeviceId())+"key:"+key;
        if(event.getAction()==KeyEvent.ACTION_UP&&event.isCanceled()){
            timed.cancel(id);state.release(id);pendingLaunchers.remove(id);return true;
        }''')
        if name=="ForjaProfileMenu":
            src=replace(src,'            .setItems(labels.toArray(new String[0]),(d,i)->actions.get(i).run())',"""
            .setAdapter(profileRows156(labels,selected!=null),(d,i)->actions.get(i).run())""")
            src=replace(src,'    private void defaultsMenu(', """    private android.widget.ListAdapter profileRows156(List<String> labels,boolean linked){
        String[] icons=new String[labels.size()],sections=new String[labels.size()];
        for(int i=0;i<labels.size();i++){
            sections[i]=i==0?"Universal":i<3?"Padrões":i<5?"Criar":linked&&i==5?"Jogo atual":
                labels.get(i).startsWith("Universal •")?"Perfis universais":"Perfis deste console";
            icons[i]=i==0?"globe":i<3?"settings":i<5?"add":"game";
        }
        return ForjaPanels.options(activity,labels.toArray(new String[0]),icons,sections);
    }
    private void defaultsMenu(""")
            src=replace(src,'    void show(){',"""    void saveLayout(Runnable finish){
        if(busy||!alive())return;
        nameDialog("Salvar como perfil • "+system,"",name->{
            Map<String,String> values=new LinkedHashMap<>(host.capture());
            finish.run();
            perform(()->store.create(name,system,values),true);
        },()->{});
    }
    void show(){""")
        if name=="ForjaEngineOverlay":
            # Only the dedicated, non-remapped advance button toggles repeated
            # Z. Normal Z/combos and other engines retain their ownership.
            src=replace(src,'    private ForjaInputState comboInput;', '''    private ForjaInputState comboInput;
    private ForjaAdvance129 advance129;
    private Runnable vnAdvance;
    public void enableVnAdvance(Runnable action){if(commandEngine==ForjaProfileRules.CommandEngine.RENPY)vnAdvance=action;}
    public boolean advanceActive129(){return advance129!=null&&advance129.active();}
    private void stopAdvance129(){if(advance129!=null)advance129.stop();}''')
            src=replace(src,'        touchTimed=new ForjaInputState.TimedCombos(input,new ForjaInputState.TimedCombos.Scheduler(){','''        ForjaInputState.TimedCombos.Scheduler scheduler=new ForjaInputState.TimedCombos.Scheduler(){
            public void post(Runnable task,int ms){if(!clock.postDelayed(task,ms))throw new IllegalStateException("Advance scheduler unavailable");}
            public void remove(Runnable task){clock.removeCallbacks(task);}
        };
        if(commandEngine==ForjaProfileRules.CommandEngine.RGSS)
            advance129=new ForjaAdvance129(input,android.view.KeyEvent.KEYCODE_Z,scheduler,
                ()->visible&&!editing()&&activity.hasWindowFocus()&&!activity.isFinishing(),()->refreshSkin("advance"));
        touchTimed=new ForjaInputState.TimedCombos(input,new ForjaInputState.TimedCombos.Scheduler(){''')
            src=replace(src,'}else comboInput.replace(source,ForjaProfileRules.gameCommandCodes(commandEngine,binding,comboKeys));','''}else if("advance".equals(id)&&"advance".equals(binding)&&vnAdvance!=null){
                    vnAdvance.run();
                }else if("advance".equals(id)&&"advance".equals(binding)&&advance129!=null){
                    advance129.toggle();
                }else comboInput.replace(source,ForjaProfileRules.gameCommandCodes(commandEngine,binding,comboKeys));''')
            src=replace(src,'    private void refreshExtras(){','    private void refreshExtras(){stopAdvance129();')
            src=replace(src,'public void clearGamepad(){','public void clearGamepad(){stopAdvance129();')
            src=replace(src,'        visible=show;','        visible=show;if(!show)stopAdvance129();')
            src=replace(src,'if(action==android.view.MotionEvent.ACTION_CANCEL&&touchTimed!=null)touchTimed.cancel(source);','if(action==android.view.MotionEvent.ACTION_CANCEL){if(touchTimed!=null)touchTimed.cancel(source);if("advance".equals(id))stopAdvance129();}')
            src=replace(src,'public void onViewDetachedFromWindow(View v){if(touchTimed!=null)touchTimed.cancel(source);','public void onViewDetachedFromWindow(View v){if("advance".equals(id))stopAdvance129();if(touchTimed!=null)touchTimed.cancel(source);')
            # The held binding already dispatched DOWN and UP. A click here
            # also ran the original VN action (e.g. a second OK or Menu).
            src=replace(src,'                if(action!=android.view.MotionEvent.ACTION_CANCEL)v.performClick();',
                '                if(action!=android.view.MotionEvent.ACTION_CANCEL)v.sendAccessibilityEvent(android.view.accessibility.AccessibilityEvent.TYPE_VIEW_CLICKED);')

            src=src.replace("public void onStartTrackingTouch(SeekBar s){}","public void onStartTrackingTouch(SeekBar s){layout.sliderStart();}")
            src=replace(src,"        ForjaVisual.editorCollapse(heading,sliders,actions,this,toolbar);",'''        layout.tools(sliders,()->profiles.saveLayout(()->finish(true)),
            ()->{finish(true);showButtonVisibility();},
            ()->{
                if(ForjaProfileRules.extraTouchCommands(commandEngine,extraDefinitions()).size()>=ForjaProfileRules.MAX_EXTRA_BUTTONS){
                    Toast.makeText(activity,"Limite de 12 botões extras.",Toast.LENGTH_SHORT).show();return;
                }
                ForjaControlPreviews.singleCommand(activity,art,commandEngine,id->{finish(true);saveCombo(null,id);});
            },
            ()->{finish(true);chooseTouchCombo(null);},id->{
            String binding=snapshotDefinition(id);
            if(!comboButtons.contains(id)||ForjaProfileRules.normalizeTouchBinding(commandEngine,binding)==null){
                Toast.makeText(activity,"Selecione um botão de comando.",Toast.LENGTH_SHORT).show();return;
            }
            finish(true);saveCombo(null,binding);
        });
        Button anchor=ForjaVisual.editorAction(activity,"↔",()->{
            if(toolbar==null)return;
            float room=Math.max(0,getWidth()-toolbar.getWidth());
            toolbar.setX(toolbar.getX()<room/2?room:0);
            toolbar.setY(Math.max(0,(getHeight()-toolbar.getHeight())/2f));
        });
        anchor.setContentDescription("Ancorar à esquerda ou à direita");
        heading.addView(anchor,new LinearLayout.LayoutParams(dp(34),dp(30)));
        Button profile=ForjaVisual.editorAction(activity,"Perfil",()->profiles.saveLayout(()->finish(true)));
        profile.setContentDescription("Salvar como perfil");
        heading.addView(profile,new LinearLayout.LayoutParams(dp(48),dp(30)));
        ForjaVisual.editorCollapse(heading,sliders,actions,this,toolbar);
        // Scroll only the adjustment tools on short displays. Keep actions reachable.
        int at=toolbar.indexOfChild(sliders);
        toolbar.removeView(sliders);
        android.widget.ScrollView tools156=ForjaPanels.scroll(activity);
        tools156.addView(sliders);
        toolbar.addView(tools156,at,new LinearLayout.LayoutParams(-1,-2,1));
        toolbar.addOnLayoutChangeListener((view,left,top,right,bottom,ol,ot,or,ob)->{
            view.setX(Math.max(0,Math.min(view.getX(),getWidth()-view.getWidth())));
            view.setY(Math.max(0,Math.min(view.getY(),getHeight()-view.getHeight())));
        });''')
            src=replace(src,'FrameLayout.LayoutParams lp=new FrameLayout.LayoutParams(ForjaVisual.editorWidth(activity),-2,Gravity.CENTER);',
                'FrameLayout.LayoutParams lp=new FrameLayout.LayoutParams(ForjaVisual.editorWidth(activity),-2,getWidth()>getHeight()?Gravity.CENTER_VERTICAL|Gravity.START:Gravity.TOP|Gravity.CENTER_HORIZONTAL);')
            src=replace(src,'return ForjaProfileRules.keyboardMode(setting);','return ForjaProfileRules.keyboardMode(setting==null?activity.getIntent().getStringExtra("forja_keyboard_mode"):setting);')
            # Native per-game edits and explicit native profiles override launcher defaults.
            src=replace(src,'inherited=state.inherited(system,id);','''java.util.Map<String,String> merged=new java.util.LinkedHashMap<>();
                boolean launcherUniversal=activity.getIntent().getBooleanExtra("forja_universal112",false);
                universal=state.universalActive||launcherUniversal;
                if(!state.universalActive||launcherUniversal)try{
                    org.json.JSONObject defaults=new org.json.JSONObject(activity.getIntent().getStringExtra("forja_control_defaults"));
                    java.util.Iterator<String> keys=defaults.keys();
                    while(keys.hasNext()){String key=keys.next();merged.put(key,defaults.getString(key));}
                }catch(Exception ignored){}
                if(!launcherUniversal)merged.putAll(state.inherited(system,id));
                inherited=merged;''')
            src=replace(src,'if(commandEngine!=ForjaProfileRules.CommandEngine.RGSS||input==null||codes.length!=ForjaProfileRules.commandIds(commandEngine).length)return;','if(input==null||codes.length!=ForjaProfileRules.commandIds(commandEngine).length)return;')
            # Return only deliberately edited controls, not inherited defaults or transient previews.
            src=replace(src,'    public void finish(boolean save){','''    private final org.json.JSONObject launcherEdits107=new org.json.JSONObject();
    private java.util.Map<String,String> launcherBefore107;
    public void returnLauncherEdit107(String key,String value){
        if(universal&&!key.startsWith("performance."))return;
        try{
            launcherEdits107.put(key,value);
            returnPendingEdits107(Activity.RESULT_OK);
        }catch(org.json.JSONException ignored){}
    }
    public void returnPendingEdits107(int resultCode){
        if(launcherEdits107.length()==0){activity.setResult(resultCode);return;}
        android.content.Intent result=new android.content.Intent();
        result.putExtra("forja_control_edits107",launcherEdits107.toString());
        activity.setResult(resultCode,result);
    }
    private void returnLayoutEdits107(java.util.Map<String,String> before){
        if(before==null||universal)return;
        for(java.util.Map.Entry<String,String> entry:layout.snapshot().entrySet()){
            if(!java.util.Objects.equals(before.get(entry.getKey()),entry.getValue()))
                returnLauncherEdit107(entry.getKey(),entry.getValue());
        }
    }
    public void finish(boolean save){''')
            src=replace(src,'        layout.begin((label,scale,opacity)->','        launcherBefore107=layout.snapshot();\n        layout.begin((label,scale,opacity)->')
            src=replace(src,'        layout.finish(save);','        layout.finish(save);\n        if(save)returnLayoutEdits107(launcherBefore107);\n        launcherBefore107=null;')
            src=replace(src,'prefs.edit().putString("keyboard.size",n==1?"medium":"small").apply();notifyChanged();','prefs.edit().putString("keyboard.size",n==1?"medium":"small").apply();returnLauncherEdit107("keyboard.size",n==1?"medium":"small");notifyChanged();')
            src=replace(src,'prefs.edit().putString(ForjaProfileRules.KEYBOARD_MODE,ForjaProfileRules.keyboardModes()[i]).apply();','prefs.edit().putString(ForjaProfileRules.KEYBOARD_MODE,ForjaProfileRules.keyboardModes()[i]).apply();\n                returnLauncherEdit107("keyboard.mode",ForjaProfileRules.keyboardModes()[i]);')
            src=replace(src,'prefs.edit().putInt("joystick.model",i+1).apply();applyJoystick();','prefs.edit().putInt("joystick.model",i+1).apply();returnLauncherEdit107("joystick.model",Integer.toString(i+1));applyJoystick();')
            src=replace(src,'prefs.edit().putString(ForjaControlPreviews.COLOR_KEY,i==1?"gold":"white").apply();','prefs.edit().putString(ForjaControlPreviews.COLOR_KEY,i==1?"gold":"white").apply();\n            returnLauncherEdit107("controls.color",i==1?"gold":"white");')
        if name=="ForjaProfileRules":
            src=replace(src,'"keyboard","quit"};', '"keyboard","quit","sound","translate","speed"};')
            src=replace(src,'"Teclado Forja","Sair do jogo"};', '"Teclado Forja","Sair do jogo","Silenciar / ativar som","Tradução","Velocidade"};')
            src=replace(src,'"14_forja/sair.png"};', '"14_forja/sair.png","03_comandos/reativar_audio.png","13_vn_rpgm/traducao.png","03_comandos/velocidade_normal.png"};')

            # The new held-event bridge supports real groups, using the shared timed executor.
            src=replace(src,'if(engine==CommandEngine.RENPY||codes==null||codes.length!=commandIds(engine).length)return null;','if(codes==null||codes.length!=commandIds(engine).length)return null;')
            src=replace(src,'if(timedComboValue(value))return engine!=CommandEngine.RENPY&&parseTimedCombo(engine,value)!=null?value:null;','if(timedComboValue(value))return parseTimedCombo(engine,value)!=null?value:null;')
            src=replace(src,'return engine==CommandEngine.RENPY&&normalized!=null&&normalized.indexOf(\',\')>=0?null:normalized;','return normalized;')
        if name=="ForjaControlPreviews":
            src=replace(src,'    static Bitmap view(View v){',"""    static void singleCommand(Context c,ForjaButtonArt art,ForjaProfileRules.CommandEngine engine,
            java.util.function.Consumer<String> choose){
        String[] ids=ForjaProfileRules.commandIds(engine);
        ForjaVisual.dialog(c).setTitle("Comando do jogo")
            .setAdapter(rows(c,ForjaProfileRules.commandLabels(engine),i->command(c,art,i,engine)),
                (d,n)->choose.accept(ids[n])).setNegativeButton("Cancelar",null).show();
    }
    static Bitmap view(View v){""")
            src=replace(src,'engine==ForjaProfileRules.CommandEngine.RENPY?null:ForjaProfileRules.parseTimedCombo(engine,value)','ForjaProfileRules.parseTimedCombo(engine,value)')
            src=replace(src,'        if(engine==ForjaProfileRules.CommandEngine.RENPY)return;','')
        if name=="ForjaGamepad":
            src=replace(src,'String value=digital(inherited.get(PAD_PREFIX+id));','''String semantic=inherited.get(PAD_PREFIX+id);
        if(semantic==null&&engine==ForjaProfileRules.CommandEngine.RENPY){
            int split=id.lastIndexOf(":key:");
            if(split>=0)semantic=inherited.get(PAD_PREFIX+"standard"+id.substring(split));
        }
        String value=digital(semantic);''')
            src=replace(src,'        if(engine==ForjaProfileRules.CommandEngine.RENPY&&result.length>1)result=new int[0];','')
            src=replace(src,'        if(engine==ForjaProfileRules.CommandEngine.RENPY){chooseDiscrete(activity,id);return;}','')
            src=replace(src,'        if(engine==ForjaProfileRules.CommandEngine.RENPY){chooseDiscrete(activity,null);return;}','')
            src=replace(src,'if(engine!=ForjaProfileRules.CommandEngine.RENPY){labels.add("Editar sequência / combo misto");','{labels.add("Editar sequência / combo misto");')
            src=replace(src,'engine==ForjaProfileRules.CommandEngine.RENPY?"Editar comando individual":"Editar comandos simultâneos"','"Editar comandos simultâneos"')
        if name=="ForjaVisual":
            src=panel_section(src,"    public static int menuColumns","    public static View modalShade", """
    public static int menuWidth(Context c,int available,boolean home){
        return Math.max(1,Math.min(dp(c,home?540:510),(int)(available*.94f)));
    }
    public static int menuHeight(Context c,int available,boolean home){
        return Math.max(1,Math.min(dp(c,home?340:510),(int)(available*.94f)));
    }
""")
            src=panel_section(src,"    public interface SlotCellFactory","    public static void slotThumb(","")
            src=src[:src.index("    public static void gameMenu(")]+"}\n"
        import runpy
        src=runpy.run_path(str(ROOT/"runtime/retro/controls.py"))["patch"](name,src,replace)
        dest.write_text(src,encoding="utf-8")
    keyboard=(legacy/"ForjaCompactKeyboard.java").read_text(encoding="utf-8")
    java.with_name("ForjaCompactKeyboard.java").write_text(replace(keyboard,"package com.mxlfall.forja;","package org.renpy.android;"),encoding="utf-8")
    edge=toggle109("ForjaEdgeControls.java",(LEGACY/"runtime/android/ForjaEdgeControls.java").read_text(encoding="utf-8"))
    edge=replace(edge,'String identity=host.getIntent().getStringExtra("forja_source_uri");', 'String identity=host.getIntent().getStringExtra("forja_identity_uri");\n        if(identity==null||identity.isEmpty())identity=host.getIntent().getStringExtra("forja_source_uri");')
    edge=replace(edge,'import com.mxlfall.forja.ForjaVisual;', 'import com.mxlfall.forja.ForjaVisual;\nimport com.mxlfall.forja.ForjaPanels;')
    edge=replace(edge,'            image=bitmap;', '            image=bitmap;if(bitmap!=null)setTag(bitmap);')
    edge=replace(edge,'            case "quit":closeAndSend("quit");break;',"""            case "sound":closeAndSend(state.optBoolean("muted")?"unmute":"mute");break;
            case "translate":ForjaPanels.translation(host);break;
            case "speed":closeAndSend("config_game");break;
            case "quit":closeAndSend("quit");break;""")
    edge=replace(edge,'drawer=new ScrollView(host)','drawer=ForjaPanels.scroll(host)')
    edge=replace(edge,'    private void pollAutomaticKeyboard(){','''    boolean ownsKeyboard(){
        return keyboard!=null||"auto".equals(controlEditor.keyboardMode());
    }
    private void pollAutomaticKeyboard(){''')
    edge=replace(edge,'    private void send(String command){','''    private long quickUntil;
    private int quickReceipt;
    private void send(String command){''')
    edge=replace(edge,'        if(!ready)return;\n        try{\n            File[] waiting=', '''        if(!ready)return;
        boolean quick="quick_save".equals(command);
        if(quick&&android.os.SystemClock.uptimeMillis()<quickUntil)return;
        try{
            File[] waiting=''')
    edge=replace(edge,'            String name=String.format(Locale.ROOT,"%020d-%08d",','''            if(quick){
                for(File pending:waiting)if(pending.getName().endsWith("-quick.cmd"))return;
                quickReceipt=state.optInt("quickReceipt",0);
                quickUntil=android.os.SystemClock.uptimeMillis()+5000;
            }
            String name=String.format(Locale.ROOT,"%020d-%08d",''')
    edge=replace(edge,'if(waiting==null||waiting.length>=24){if(command.startsWith("save:")','if(waiting==null||waiting.length>=24){if(command.endsWith("mute")||command.startsWith("save:")')
    edge=replace(edge,'new File(bridge,name+".cmd")','new File(bridge,name+(quick?"-quick.cmd":".cmd"))')
    edge=replace(edge,'                        state=new JSONObject(line);lastState=modified;', '''                        boolean wasMuted=state.optBoolean("muted");
                        state=new JSONObject(line);lastState=modified;
                        if(opened&&mode.isEmpty()&&menuPage.isEmpty()&&wasMuted!=state.optBoolean("muted"))renderMenu();
                        if(quickUntil>0&&state.optInt("quickReceipt",0)!=quickReceipt){
                            quickUntil=0;
                            Toast.makeText(host,"Slot rápido salvo.",Toast.LENGTH_SHORT).show();
                        }''')
    edge=panel_section(edge,'        ForjaVisual.gameMenu(', '    private final class IconButton', """
        Runnable close=()->{opened=false;updateVisibility();};
        boolean muted=state.optBoolean("muted");
        ForjaPanels.menu(menu,visible,muted,false,close,
            ()->closeAndSend("quick_save"),
            ()->{mode="save";slotPanelBusy=false;send("slots");renderMenu();},
            ()->{visible=!visible;close.run();},()->closeAndSend("capture"),
            ()->closeAndSend("config_game"),
            ()->{close.run();quickLoad();},()->{close.run();controlEditor.edit();},
            ()->{menuPage="game_settings";renderMenu();},
            ()->{menuPage="system_settings";renderMenu();},
            ()->closeAndSend("config_general"),()->closeAndSend(muted?"unmute":"mute"),
            ()->{close.run();ForjaPanels.translation(host);},()->gameKeyboard(),
            ()->closeAndSend("restart_game"),()->closeAndSend("quit"));
    }
""")
    edge=replace(edge,'        LinearLayout row=column();row.setGravity(Gravity.CENTER_HORIZONTAL);row.setPadding(dp(2),dp(4),dp(2),dp(4));','')
    edge=panel_section(edge,'        row.addView(thumb,','        row.setEnabled(enabled);',"""
        LinearLayout row=ForjaPanels.card(thumb,n,filled?s.optString("name"):"",
            filled?s.optString("time","Salvo"):"",filled);
        row.setFocusable(enabled);
""")
    edge=panel_section(edge,'            menu.addView(title("Salvar / carregar slots"));','        if("controls".equals(menuPage))',"""
            JSONArray slots=state.optJSONArray("slots");
            menu.addView(ForjaPanels.slots(host,"save".equals(mode),
                ()->{mode="save";renderMenu();},()->{mode="load";renderMenu();},
                ()->{mode="";renderMenu();},(n,saving)->{
                    JSONObject s=slots==null?null:slots.optJSONObject(n-1);
                    boolean filled=s!=null&&s.optBoolean("occupied");
                    Runnable action=()->{
                        if(s==null||slotPanelBusy)return;
                        if(saving&&n==7)sendSlot("quick_save");
                        else if(filled)confirmSlot(saving?"save":"load",n,s);
                        else if(saving)sendSlot("save:"+n+":"+s.optString("revision","-"));
                    };
                    LinearLayout info=slotCard(n,s,s!=null&&(saving||filled),action);
                    return ForjaPanels.cell(info,n,filled,()->slotExtras(n,s));
                }),new LinearLayout.LayoutParams(-1,-2));
            return;
        }
""")
    edge=replace(edge,'        renderedSlots=slotSignature();','        drawer.scrollTo(0,0);renderedSlots=slotSignature();')
    edge=replace(edge,'item("Excluir",true,','item("Apagar",true,')
    edge=replace(edge,'            menu.addView(title("Configurações do jogo"));','''            menu.addView(title("Configurações do jogo"));
            item("Ativar teclado",true,()->{closeKeyboard();opened=false;updateVisibility();controlEditor.showKeyboardSettings();});''')
    edge=replace(edge,'            item("Ativar teclado",true,','''            item("Mostrar/ocultar FPS e tempo de quadro",true,()->closeAndSend("fps_toggle"));
            item("Ativar teclado",true,''')
    edge=replace(edge,'                        ready=true;interfaceHidden=state.optBoolean("interfaceHidden");updateSize(getWidth(),getHeight());updateVisibility();',
        '                        ready=true;interfaceHidden=state.optBoolean("interfaceHidden");updateSize(getWidth(),getHeight());updateVisibility();\n                        initialEntry130();')
    edge=replace(edge,'    private void pollAutomaticKeyboard(){','''    private void initialEntry130(){
        if(!ready||interfaceHidden||host.isFinishing()||host.isDestroyed())return;
        String entry=host.getIntent().getStringExtra("forja_entry130");
        if(entry==null)return;
        host.getIntent().removeExtra("forja_entry130");
        if("slots".equals(entry)){
            releaseInput();opened=true;mode="load";menuPage="";slotPanelBusy=false;
            send("slots");renderMenu();updateVisibility();
        }else if("restart".equals(entry)){
            releaseInput();closeAndSend("restart_game");
        }
    }
    private void pollAutomaticKeyboard(){''')
    edge=replace(edge,'            postDelayed(this,400);','            postDelayed(this,opened&&!mode.isEmpty()?100:400);')
    edge=replace(edge,'slotPanelBusy=false;send(cmd);send("slots");renderMenu();','slotPanelBusy=false;send(cmd);renderMenu();removeCallbacks(tick);postDelayed(tick,80);')
    edge=replace(edge,'            boolean exact=false;','            if(bitmap==null)bitmap=controlEditor.buttonImage(path);\n            boolean exact=isForge&&bitmap!=null;')
    edge=replace(edge,'    private final File bridge, artwork;','    private final File bridge, artwork;\n    private final ForjaHeldInput106 heldInput;')
    edge=replace(edge,'super(activity);host=activity;bridge=commands;','super(activity);host=activity;bridge=commands;heldInput=new ForjaHeldInput106(bridge);vnAdvance=new ForjaVnAdvance(bridge);')
    edge=replace(edge,'''        ForjaInputState navigation=new ForjaInputState((code,down)->{
            if(!down)return;
            switch(code){
                case KeyEvent.KEYCODE_ENTER: send("ok");break;
                case KeyEvent.KEYCODE_ESCAPE: send("back");break;
                case KeyEvent.KEYCODE_Z: send("advance");break;
                case KeyEvent.KEYCODE_X: send("menu");break;
                case KeyEvent.KEYCODE_DPAD_LEFT: send("left");break;
                case KeyEvent.KEYCODE_DPAD_UP: send("up");break;
                case KeyEvent.KEYCODE_DPAD_RIGHT: send("right");break;
                case KeyEvent.KEYCODE_DPAD_DOWN: send("down");break;
            }
        });''','''        ForjaInputState navigation=new ForjaInputState(heldInput::key);''')
    edge=replace(edge,'public void releaseInput(){if(controlEditor!=null){controlEditor.resetJoystick();controlEditor.clearGamepad();}}','public void releaseInput(){if(controlEditor!=null){controlEditor.resetJoystick();controlEditor.clearGamepad();}heldInput.releaseAll();requestAdvance(false);}')
    edge=replace(edge,'super.onWindowFocusChanged(focused);if(!focused)releaseInput();','super.onWindowFocusChanged(focused);if(!focused){collectPerformance112();releaseInput();send("checkpoint");}')
    shutil.copy2(HERE/"ForjaHeldInput106.java",java.with_name("ForjaHeldInput106.java"))
    shutil.copy2(HERE/"ForjaVnAdvance.java",java.with_name("ForjaVnAdvance.java"))
    edge=replace(edge,'    private boolean skipping;','    private final ForjaVnAdvance vnAdvance;')
    edge=replace(edge,'lastState=-1,lastToggleState=-1','lastState=-1')
    edge=replace(edge,'&&skipping;','&&vnAdvance.active();')
    edge=replace(edge,'            pollToggleState();\n','')
    edge=panel_section(edge,'    private void pollToggleState(){','    private long quickUntil;',"""    private final Runnable advanceTick=new Runnable(){
        @Override public void run(){
            if(!isAttachedToWindow())return;
            pollToggleState();
            postDelayed(this,vnAdvance.active()||vnAdvance.awaitingReceipt()?50:200);
        }
    };
    private void requestAdvance(boolean desired){
        if(!ready)return;
        try{
            vnAdvance.request(desired);
            controlEditor.refreshSkin("advance");
            removeCallbacks(advanceTick);
            if(isAttachedToWindow())post(advanceTick);
        }catch(IOException e){Toast.makeText(host,"Controle indisponível",Toast.LENGTH_SHORT).show();}
    }
    private void pollToggleState(){
        File file=new File(bridge,"toggle-state.json");
        try(BufferedReader reader=new BufferedReader(new FileReader(file))){
            String line=reader.readLine();
            if(line==null||line.length()>1024)return;
            JSONObject receipt=new JSONObject(line);
            if(vnAdvance.observe(receipt.optString("receipt",""),receipt.getBoolean("skipping")))
                controlEditor.refreshSkin("advance");
        }catch(Exception ignored){}
    }
""")
    edge=replace(edge,'controlEditor.refreshProfiles();post(tick);','controlEditor.refreshProfiles();post(tick);post(advanceTick);')
    edge=replace(edge,'removeCallbacks(tick);releaseInput();super.onDetachedFromWindow();','removeCallbacks(tick);removeCallbacks(advanceTick);releaseInput();removeCallbacks(advanceTick);super.onDetachedFromWindow();')
    edge=replace(edge,'''        controlEditor.enableDiscreteBindings(command->{
            if(!quickAvailable()||!visible)return;
            if("confirm".equals(command))send("ok");
            else if("cancel".equals(command))send("back");
            else send(command);
        });''','''        controlEditor.enableHeldCombos(navigation,new int[]{KeyEvent.KEYCODE_ENTER,KeyEvent.KEYCODE_ESCAPE,KeyEvent.KEYCODE_Z,KeyEvent.KEYCODE_X,
            KeyEvent.KEYCODE_DPAD_LEFT,KeyEvent.KEYCODE_DPAD_UP,KeyEvent.KEYCODE_DPAD_RIGHT,KeyEvent.KEYCODE_DPAD_DOWN});''')
    edge=replace(edge,'        controlEditor.enableHeldCombos(navigation,','        controlEditor.enableVnAdvance(()->{if(quickAvailable()&&visible)requestAdvance(!vnAdvance.active());});\n        controlEditor.enableHeldCombos(navigation,')
    # Recover edits from the old settings tool in the same Activity result as
    # control edits. Only session-private bounded files are accepted.
    edge=replace(edge,'        if("game_settings".equals(menuPage)){','        if("game_settings".equals(menuPage)){\n            item("Copiar diagnóstico",android.R.drawable.ic_menu_info_details,true,()->{opened=false;updateVisibility();com.mxlfall.forjaemulador.ForjaDiagnostics116.show(host,"vn");});')
    edge=replace(edge,'            pollAutomaticKeyboard();','            pollAutomaticKeyboard();\n            collectPerformance112(false);')
    edge=replace(edge,'    private void send(String command){','''    public void collectPerformance112(){
        collectPerformance112(true);
    }
    private void collectPerformance112(boolean force){
        for(String scope:new String[]{"game","general"}){
            File file=new File(bridge,"performance-"+scope+".json");
            long stamp=file.lastModified();
            if(stamp==0||(!force&&stamp==performanceStamp112.getOrDefault(scope,0L)))continue;
            long size=file.length();
            if(size<2||size>512)continue;
            try(java.io.BufferedReader reader=new java.io.BufferedReader(new java.io.FileReader(file))){
                String raw=reader.readLine();
                if(raw==null||raw.length()>512)continue;
                JSONObject value=new JSONObject(raw);
                JSONObject clean=new JSONObject();
                int fps=value.getInt("fps"),cache=value.getInt("cache"),predict=value.getInt("predict");
                if(!java.util.Arrays.asList(0,15,20,30,60).contains(fps)||
                   !java.util.Arrays.asList(0,64,128,160,256).contains(cache)||
                   !java.util.Arrays.asList(-1,0,2,8,16,32).contains(predict))continue;
                clean.put("fps",fps);clean.put("cache",cache);clean.put("predict",predict);
                clean.put("reduceTransitions",Boolean.TRUE.equals(value.opt("reduceTransitions")));
                String serialized=clean.toString();
                if(!serialized.equals(performanceSent112.get(scope))){
                    controlEditor.returnLauncherEdit107("performance."+scope,serialized);
                    performanceSent112.put(scope,serialized);
                }
                performanceStamp112.put(scope,stamp);
            }catch(Exception ignored){}
        }
    }
    private final java.util.Map<String,String> performanceSent112=new java.util.HashMap<>();
    private final java.util.Map<String,Long> performanceStamp112=new java.util.HashMap<>();
    private void send(String command){''')
    edge=replace(edge,'@Override protected void onDetachedFromWindow(){removeCallbacks(tick);removeCallbacks(advanceTick);releaseInput();removeCallbacks(advanceTick);super.onDetachedFromWindow();}','@Override protected void onDetachedFromWindow(){collectPerformance112();removeCallbacks(tick);removeCallbacks(advanceTick);releaseInput();removeCallbacks(advanceTick);super.onDetachedFromWindow();}')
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
        # The Android loader streams this ZIP. Read the index before any image.
        z.writestr("migracao_v4.json",json.dumps(aliases,sort_keys=True))
        for name,key in sorted(pack["paths"].items()):
            data=base64.b64decode(pack["assets"][key].split(",",1)[1],validate=True)
            if data[:4]!=b"RIFF" or data[8:12]!=b"WEBP": raise RuntimeError("Unexpected button encoding")
            # Convert losslessly to PNG: old Java uses BitmapFactory and expects these paths.
            from PIL import Image
            from io import BytesIO
            image=Image.open(BytesIO(data)).convert("RGBA")
            png=BytesIO();image.save(png,format="PNG")
            z.writestr(name,png.getvalue())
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
    public boolean forjaOwnsKeyboard(){
        return forjaEdge!=null?forjaEdge.ownsKeyboard():"auto".equals(getIntent().getStringExtra("forja_keyboard_mode"));
    }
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
            File logs=forjaSessionLogs;
            if (logs != null) {
                File report = new File(logs,"progress.txt");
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

ENV=r'''
            File session=new File(getCacheDir(),"vn-ui-"+java.util.UUID.randomUUID().toString());
            if(!session.mkdir())throw new java.io.IOException("VN controls bridge unavailable");
            forjaUiDir=session;
            nativeSetEnv("FORJA_UI_DIR",session.getAbsolutePath());
            String performance=getIntent().getStringExtra("forja_performance108");
            if(performance==null||performance.length()>256)performance="{}";
            nativeSetEnv("FORJA_CONFIG",performance);
            // Ren'Py checks the presence of this variable, even for "0".
            // Each VN starts in a fresh process. Never set it when disabled.
            try {
                if (Boolean.TRUE.equals(new org.json.JSONObject(performance).opt("reduceTransitions")))
                    nativeSetEnv("RENPY_LESS_UPDATES","1");
            } catch (org.json.JSONException invalid) { throw new java.io.IOException("Invalid VN settings",invalid); }
            String general=getIntent().getStringExtra("forja_performance_general112");
            if(general==null||general.length()>256)general="{}";
            nativeSetEnv("FORJA_GENERAL_CONFIG",general);
            nativeSetEnv("FORJA_GAME_CONFIG_PATH",new File(session,"performance-game.json").getPath());
            nativeSetEnv("FORJA_GENERAL_PATH",new File(session,"performance-general.json").getPath());
            String translation=getIntent().getStringExtra("forja_translation_dir");
            File translationDir=translation==null?null:new File(translation);
            boolean hasTranslation=com.mxlfall.forjaemulador.ForjaDiagnostics116.translationDirectory(translationDir)&&translationDir.isDirectory();
            if(getIntent().getBooleanExtra("forja_extract_only",false)&&!hasTranslation)
                throw new java.io.IOException("Translation directory unavailable");
            nativeSetEnv("FORJA_TRANSLATION_DIR",hasTranslation?translationDir.getPath():"");
            String capture=getIntent().getStringExtra("forja_capture_dir");
            nativeSetEnv("FORJA_CAPTURE_DIR",capture==null?"":capture);
            String stem=getIntent().getStringExtra("forja_capture_stem");
            nativeSetEnv("FORJA_CAPTURE_STEM",stem==null?"":stem);
'''

def patch_activity(source):
    source=replace(source,'nativeSetEnv("FORJA_COMMON_DIR",installForjaCommon().getPath());','nativeSetEnv("FORJA_COMMON_DIR",installForjaCommon().getPath());'+ENV)
    source=replace(source,"mLayout.addView(mPresplash, new ViewGroup.LayoutParams(ViewGroup.LayoutParams.FILL_PARENT, ViewGroup.LayoutParams.FILL_PARENT));","mLayout.addView(mPresplash, new ViewGroup.LayoutParams(ViewGroup.LayoutParams.FILL_PARENT, ViewGroup.LayoutParams.FILL_PARENT));\n            showForjaLoading();")
    source=replace(source,"if (mActivity.mPresplash != null) {","mActivity.hideForjaLoading();\n                mActivity.showForjaEdge();\n                if (mActivity.mPresplash != null) {")
    i=source.rfind("}")
    return source[:i]+UI+source[i:]

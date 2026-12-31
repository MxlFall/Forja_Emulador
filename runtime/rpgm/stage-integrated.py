#!/usr/bin/env python3
"""Stage original RPG Maker Java/JS with narrow launcher and storage adapters."""
import argparse
import importlib.util
from pathlib import Path
import shutil
import zipfile
import runpy
import xml.etree.ElementTree as ET

HERE=Path(__file__).resolve().parent
LEGACY=HERE/"legacy-source"
toggle109=runpy.run_path(str(HERE.parent/"vn/control_toggle109.py"))["apply"]
JAVA=LEGACY/"app/src/main/java/com/mxlfall/forja"
NS="{http://schemas.android.com/apk/res/android}"
def replace(source,old,new):
    if source.count(old)!=1:raise RuntimeError("RPGM port anchor missing: "+old[:120])
    return source.replace(old,new,1)
def cut(source,start,end):
    i=source.index(start);j=source.index(end,i)
    return source[:i]+source[j:]
def panel_section(src,begin,end,value):
    i=src.index(begin)
    return src[:i]+value+src[src.index(end,i):]

def classic_slots(src):
    src=replace(src,'initialAction=action;model=new RpgClassicSlots','initialAction="load_slots".equals(action)?"":action;if("load_slots".equals(action))mode="load";model=new RpgClassicSlots')
    src=replace(src,'&&!"quick_load".equals(action))','&&!"quick_load".equals(action)&&!"load_slots".equals(action))')
    src=panel_section(src,'        drawer.removeAllViews();note("Cópias de saves RGSS");','                ImageView preview=',"""
        drawer.removeAllViews();
        if(drawer.getParent() instanceof ScrollView)((ScrollView)drawer.getParent()).scrollTo(0,0);
        if(slots!=null){
            drawer.addView(ForjaPanels.slots(host,"save".equals(mode),
                ()->{mode="save";render();},()->{mode="load";render();},back,(number,saving)->{
                RpgClassicSlots.Slot s=slots[number-1];
""")
    src=panel_section(src,'                cell.addView(preview,','    private void confirm(', """
                String stamp=s.occupied()?new java.text.SimpleDateFormat("dd/MM/yy HH:mm",Locale.ROOT).format(new Date(s.time)):"";
                LinearLayout info=ForjaPanels.card(preview,number,s.name,stamp,s.occupied());
                boolean enabled=saving||s.occupied();
                info.setAlpha(enabled?1f:.55f);
                if(enabled){
                    info.setFocusable(true);
                    info.setOnClickListener(v->{
                        if(busy||closed)return;
                        if(!saving)confirm("load",s);
                        else if(number==RpgClassicSlots.QUICK||!s.occupied())saveWithPreview(s);
                        else confirm("save",s);
                    });
                }
                return ForjaPanels.cell(info,number,s.occupied(),()->{if(!busy&&!closed)extras(s);});
            }),new LinearLayout.LayoutParams(-1,-2));
        }
        note("Cópias dos saves gravados no jogo. Carregar cria uma recuperação separada.");
    }
""")
    src=replace(src,'item("Excluir",','item("Apagar",')
    src=replace(src,'    private void task(Work work){','''    private void task(Work work){task(false,work);}
    private void task(boolean recovery,Work work){''')
    src=replace(src,'            task(()->{\n            if(action.equals("delete"))',
                '            task(action.equals("load"),()->{\n            if(action.equals("delete"))')
    src=replace(src,'                busy=false;if(list!=null)slots=list;', '''                busy=false;if(list!=null)slots=list;
                if(list!=null&&result!=null&&!recovery){
                    initialAction="";render();Toast.makeText(host,result,Toast.LENGTH_SHORT).show();return;
                }''')
    return src

def classic_menu(src):
    src=toggle109("ForjaRpgSharedControls.java",src)
    src=replace(src,'            if("controls_show".equals(id)){', '''            if("advance".equals(id)){
                boolean mapped=editor.isAction("advance","advance"),active=mapped&&editor.advanceActive129();
                view.setSelected(active);view.setContentDescription(mapped?(active?"Parar avanço rápido":"Avanço rápido"):"Avançar • comando personalizado");
                if(bitmap==null&&active)bitmap=editor.buttonImage("13_vn_rpgm/parar_de_pular_dialogos.png");
            }else if("controls_show".equals(id)){''')
    src=replace(src,'addControl("advance","Tecla Z",key("Tecla Z","advance.png",KeyEvent.KEYCODE_Z)','addControl("advance","Avançar",key("Avançar","advance.png",KeyEvent.KEYCODE_Z)')
    src=replace(src,'String identity=a.getIntent().getStringExtra("forja_rgss_uri");', 'String identity=a.getIntent().getStringExtra("forja_identity_uri");\n        if(identity==null||identity.isEmpty())identity=a.getIntent().getStringExtra("forja_rgss_uri");')
    src=replace(src,'            case "quit":drawerScroll',"""            case "sound":toggleSound();break;
            case "translate":ForjaPanels.translation(activity);break;
            case "speed":com.mxlfall.forja.RpgClassicPerformance.editGame(activity,
                activity.getIntent().getStringExtra("forja_rgss_title"),activity.getIntent().getStringExtra("forja_rgss_uri"));break;
            case "quit":drawerScroll""")
    src=replace(src,'import com.mxlfall.forja.ForjaEngineOverlay;', 'import com.mxlfall.forja.ForjaEngineOverlay;\nimport com.mxlfall.forja.ForjaPanels;')
    src=replace(src,'private boolean soundMuted(){return false;}','private boolean soundMuted(){return savedGain>=0;}')
    src=replace(src,'    private boolean controlVisible=true;','''    private boolean controlVisible=true;
    private float savedGain=-1f;
    private void toggleSound(){
        float previous=MainActivity.forjaSetGain(savedGain<0?0f:savedGain);
        if(previous<0){
            Toast.makeText(activity,"Áudio do jogo ainda indisponível.",Toast.LENGTH_SHORT).show();
            return;
        }
        savedGain=savedGain<0?previous:-1f;
        editor.refreshSkin("sound");closeDrawer();
    }''')
    src=replace(src,'drawerScroll=new ScrollView(a);','drawerScroll=ForjaPanels.scroll(a);')
    src=replace(src,'drawerScroll.setFillViewport(true);','drawerScroll.setFillViewport(false);')
    src=replace(src,'        item("Controles  ›",','''        item("Ativar teclado",android.R.drawable.ic_menu_edit,()->{releaseAll();closeDrawer();editor.showKeyboardSettings();});
        item("Controles  ›",''')
    src=panel_section(src,'        com.mxlfall.forja.ForjaVisual.gameMenu(', '        drawerScroll.scrollTo(0,0);', """
        ForjaPanels.menu(drawer,controlVisible,savedGain>=0,false,this::closeDrawer,
            ()->openSlotPanel("quick_save"),()->openSlotPanel(""),
            ()->{controlVisible=!controlVisible;closeDrawer();},()->{closeDrawer();capture();},
            ()->{closeDrawer();com.mxlfall.forja.RpgClassicPerformance.editGame(activity,
                activity.getIntent().getStringExtra("forja_rgss_title"),activity.getIntent().getStringExtra("forja_rgss_uri"));},
            ()->openSlotPanel("quick_load"),()->{releaseAll();closeDrawer();editor.edit();},
            this::renderGameSettings,this::renderSettings,
            ()->{closeDrawer();com.mxlfall.forja.RpgClassicPerformance.editGeneral(activity);},this::toggleSound,
            ()->{closeDrawer();ForjaPanels.translation(activity);},()->{closeDrawer();showKeyboard(false);},
            this::confirmRestart130,this::confirmQuit);
""")
    src=replace(src,'        refreshVisibility();editor.refreshProfiles();\n    }','''        refreshVisibility();editor.refreshProfiles();
        String entry=activity.getIntent().getStringExtra("forja_entry130");
        activity.getIntent().removeExtra("forja_entry130");
        if("slots".equals(entry)||"restart".equals(entry))overlay.post(()->{
            if(suspended||activity.isFinishing()||activity.isDestroyed())return;
            if("slots".equals(entry)){releaseAll();openSlotPanel("load_slots");}
            else confirmRestart130();
        });
    }
    private void confirmRestart130(){
        releaseAll();closeDrawer();ForjaPanels.restart(activity,()->{
            if(activity.isFinishing()||activity.isDestroyed())return;
            if(!activity.checkpoint106(true)){
                Toast.makeText(activity,"Não foi possível preparar o reinício.",Toast.LENGTH_LONG).show();return;
            }
            editor.returnPendingEdits107(com.mxlfall.forjaemulador.MainActivity.RESULT_RESTART_RPG);
            MainActivity.nativeRequestQuit();
        });
    }''')
    src=replace(src,'item("Confirmar",()->MainActivity.nativeRequestQuit());' ,'item("Confirmar",()->{activity.checkpoint106(false);activity.getWindow().getDecorView().postDelayed(MainActivity::nativeRequestQuit,400);});')
    return src

def modern_menu(src):
    src=replace(src,'            case "quit":quit();',"""            case "sound":toggleSound();break;
            case "translate":ForjaPanels.translation(this);break;
            case "speed":RpgModernPerformance.editGame(this,currentGame);break;
            case "quit":quit();""")
    src=replace(src,'private boolean soundMuted(){return false;}','private boolean soundMuted(){return gameMuted;}')
    src=replace(src,'    private void stopNativeVideo(){','''    private boolean gameMuted,soundPending;
    private android.media.MediaPlayer videoAudio;
    private float videoVolume;
    private void applyVideoVolume(){
        if(videoAudio==null)return;
        float volume=gameMuted?0f:videoVolume;
        try{videoAudio.setVolume(volume,volume);}
        catch(IllegalStateException released){videoAudio=null;}
    }
    private void toggleSound(){
        if(web==null||closing||soundPending)return;
        soundPending=true;
        boolean target=!gameMuted;
        web.evaluateJavascript("window.ForjaGameAudio&&window.ForjaGameAudio("+target+")",result->{
            soundPending=false;
            if(web==null||closing)return;
            if(!"true".equals(result)){
                Toast.makeText(this,"Áudio do jogo ainda indisponível.",Toast.LENGTH_SHORT).show();
                return;
            }
            gameMuted=target;
            applySkin("sound",skinPreference("sound"));applyVideoVolume();
            if(drawerContainer.getVisibility()==View.VISIBLE&&"home".equals(drawerPage))closeDrawer();
        });
    }
    private void stopNativeVideo(){
        videoAudio=null;''')
    src=replace(src,'mp.setVolume(volume,volume);','videoAudio=mp;videoVolume=volume;applyVideoVolume();')
    src=replace(src,'            int renderLimit=','''            try(InputStream in=getAssets().open("forja-game-audio.js")){
                ByteArrayOutputStream combined=new ByteArrayOutputStream();
                combined.write(mediaPatch);combined.write(10);combined.write(readBounded(in,65536));
                mediaPatch=combined.toByteArray();
            }
            try(InputStream in=getAssets().open("forja-continue.js")){
                ByteArrayOutputStream combined=new ByteArrayOutputStream();
                combined.write(mediaPatch);combined.write(10);combined.write(readBounded(in,65536));
                mediaPatch=combined.toByteArray();
            }
            int renderLimit=''')
    src=replace(src,'                @Override public void onReceivedError(','''                @Override public void onPageFinished(WebView view,String url){
                    if(gameMuted&&!closing&&web==view)view.evaluateJavascript("window.ForjaGameAudio&&window.ForjaGameAudio(true)",null);
                }
                @Override public void onReceivedError(''')
    src=src.replace("public void onStartTrackingTouch(SeekBar v){}","public void onStartTrackingTouch(SeekBar v){controls.sliderStart();}")
    src=replace(src,"        ForjaVisual.editorCollapse(heading,sliders,actions,overlay,editorToolbar);",'''        controls.tools(sliders,()->profileMenu.saveLayout(()->finishControlLayout(true)),
            ()->{finishControlLayout(true);chooseToolButtons();},
            ()->{if(canAddExtra())ForjaControlPreviews.singleCommand(this,buttonArt,ForjaProfileRules.CommandEngine.RPG_MODERN,
                command->{finishControlLayout(true);saveTouchDefinition(newExtraId(),command);});},
            ()->{finishControlLayout(true);chooseTouchCommands(null);},id->{
            if(!keyViews.containsKey(id)){Toast.makeText(this,"Selecione um botão de comando.",Toast.LENGTH_SHORT).show();return;}
            finishControlLayout(true);duplicateTouchButton(id);
        });
        ForjaVisual.editorCollapse(heading,sliders,actions,overlay,editorToolbar);''')
    src=replace(src,'    private void refreshKeyboardMode(){','''    private void refreshKeyboardMode(){
        int imeFlag=android.view.WindowManager.LayoutParams.FLAG_ALT_FOCUSABLE_IM;
        if("auto".equals(keyboardMode())){
            getWindow().addFlags(imeFlag);
            hideAndroidKeyboard();
        }else getWindow().clearFlags(imeFlag);''')
    # Leave the render loop, storage callbacks and any existing pause intact.
    # Only suspend the stock MV/MZ scene update while a drawer is visible.
    src=replace(src,'    private void refreshControlVisibility(){','''    private boolean pausedForDrawer;
    private void drawerPause(boolean open){
        if(web==null||closing||pausedForDrawer==open)return;
        pausedForDrawer=open;
        web.evaluateJavascript("(function(open){var s=window.SceneManager;if(!s||typeof s.updateScene!=='function')return;"
            +"var k='__forjaDrawerPause',p=s[k];if(open){if(p)return;"
            +"p={original:s.updateScene,active:true};p.hold=function(){if(!p.active)return p.original.apply(this,arguments)};"
            +"s[k]=p;s.updateScene=p.hold;}else if(p){p.active=false;if(s.updateScene===p.hold)s.updateScene=p.original;delete s[k]}})("
            +open+")",null);
    }
    private void refreshControlVisibility(){''')
    src=replace(src,'boolean show=gameControlsShown&&!menuOpen;', 'drawerPause(menuOpen);boolean show=gameControlsShown&&!menuOpen;')
    src=replace(src,'        drawerContainer.setVisibility(View.VISIBLE);refreshControlVisibility();renderHomeMenu();',
                '''        if(keyboard!=null)keyboard.dismiss();
        hideAndroidKeyboard();
        drawerContainer.setVisibility(View.VISIBLE);refreshControlVisibility();renderHomeMenu();''')
    src=replace(src,'ScrollView scroll=new ScrollView(this);scroll.setFillViewport(true);',
                'ScrollView scroll=ForjaPanels.scroll(this);scroll.setFillViewport(false);')
    src=replace(src,'        drawerItem("Controles  ›",','''        drawerItem("Ativar teclado",android.R.drawable.ic_menu_edit,()->{closeDrawer();showKeyboardSettings();});
        drawerItem("Controles  ›",''')
    src=panel_section(src,'        ForjaVisual.gameMenu(', '    private void requestSlots(', """
        ForjaPanels.menu(drawer,gameControlsVisible(),gameMuted,false,this::closeDrawer,
            ()->{closeDrawer();requestSlots("quick_save",7,"-","");},
            ()->{slotsOpen=true;slotsMode="save";requestSlots("list",0,"-","");},
            ()->{setGameControls(!gameControlsVisible());closeDrawer();},()->{closeDrawer();captureScene();},
            ()->{closeDrawer();RpgModernPerformance.editGame(this,currentGame);},
            ()->{quickLoadPending=true;slotsOpen=true;slotsMode="load";requestSlots("list",0,"-","");},
            this::editControlLayout,this::renderGameSettingsMenu,this::renderSettingsMenu,
            ()->{closeDrawer();RpgModernPerformance.editGeneral(this);},this::toggleSound,
            ()->{closeDrawer();ForjaPanels.translation(this);},()->{closeDrawer();showKeyboard();},
            this::confirmRestart130,this::quit);
    }
""")
    src=replace(src,'        web.loadUrl(files.entry());','        web.loadUrl(files.entry());\n            initialEntry130(0);')
    src=replace(src,'    private void requestSlots(String action,int id,String revision,String name){','''    private void confirmRestart130(){
        releaseKeys();closeDrawer();ForjaPanels.restart(this,()->{
            if(web==null||closing||isFinishing())return;
            web.evaluateJavascript("window.ForjaContinue106?window.ForjaContinue106(true):false",ok->{
                if(closing||isFinishing())return;
                if("true".equals(ok)){returnPendingEdits107(com.mxlfall.forjaemulador.MainActivity.RESULT_RESTART_RPG);finish();}
                else Toast.makeText(this,"Não foi possível preparar o reinício; a sessão continua aberta.",Toast.LENGTH_LONG).show();
            });
        });
    }
    private void initialEntry130(int attempts){
        if(web==null||closing||isFinishing()||isDestroyed())return;
        String entry=getIntent().getStringExtra("forja_entry130");
        if(!"slots".equals(entry)&&!"restart".equals(entry))return;
        if(drawerContainer.getVisibility()==View.VISIBLE){getIntent().removeExtra("forja_entry130");return;}
        if(attempts>=240){
            getIntent().removeExtra("forja_entry130");
            Toast.makeText(this,"Motor ainda indisponível. Use o menu Forja quando o jogo estiver pronto.",Toast.LENGTH_LONG).show();return;
        }
        web.evaluateJavascript("!!(window.ForjaNativeSlots&&window.ForjaContinueReady130&&window.ForjaContinueReady130()&&window.SceneManager&&window.$dataSystem&&!SceneManager.isSceneChanging()&&((window.Scene_Title&&SceneManager._scene instanceof Scene_Title)||(window.Scene_Map&&SceneManager._scene instanceof Scene_Map)))",ready->{
            if(web==null||closing||isFinishing()||!entry.equals(getIntent().getStringExtra("forja_entry130")))return;
            if(!"true".equals(ready)||activityPaused||!hasWindowFocus()){
                overlay.postDelayed(()->initialEntry130(attempts+1),250);return;
            }
            getIntent().removeExtra("forja_entry130");
            if(drawerContainer.getVisibility()==View.VISIBLE)return;
            if("restart".equals(entry)){confirmRestart130();return;}
            slotsOpen=true;slotsMode="load";drawerContainer.setVisibility(View.VISIBLE);refreshControlVisibility();
            requestSlots("list",0,"-","");
        });
    }
    private void requestSlots(String action,int id,String revision,String name){''')
    # The WebView can complete a slot request after Activity teardown or after
    # another launcher closes the slot drawer. Never apply that result to a new page.
    src=replace(src,'    private void requestSlots(String action,int id,String revision,String name){','''    private long slotRequest131;
    private boolean activeSlotRequest131(long request,WebView origin){
        return slotsBusy&&request==slotRequest131&&origin==web&&web!=null&&!closing&&!isFinishing()&&!isDestroyed();
    }
    private void requestSlots(String action,int id,String revision,String name){''')
    src=replace(src,'        if(web==null||slotsBusy)return;\n        releaseKeys();slotsBusy=true;','''        if(web==null||slotsBusy||closing||isFinishing()||isDestroyed())return;
        final long request=++slotRequest131;final WebView origin=web;
        releaseKeys();slotsBusy=true;''')
    src=replace(src,'        web.evaluateJavascript(expression,value->{\n            if(!"true".equals(value))','        origin.evaluateJavascript(expression,value->{\n            if(!activeSlotRequest131(request,origin))return;\n            if(!"true".equals(value))')
    src=replace(src,'            pollSlots(action,0);','            pollSlots(action,0,request,origin);')
    src=replace(src,'    private void pollSlots(String action,int attempts){\n        if(web==null||closing){slotsBusy=false;return;}','''    private void pollSlots(String action,int attempts,long request,WebView origin){
        if(!activeSlotRequest131(request,origin))return;
        if(activityPaused){overlay.postDelayed(()->pollSlots(action,attempts,request,origin),200);return;}''')
    src=replace(src,'        web.evaluateJavascript("window.ForjaNativeSlots?window.ForjaNativeSlots.poll():null",value->{\n            if(value==null||"null".equals(value)){overlay.postDelayed(()->pollSlots(action,attempts+1),200);return;}','''        origin.evaluateJavascript("window.ForjaNativeSlots?window.ForjaNativeSlots.poll():null",value->{
            if(!activeSlotRequest131(request,origin))return;
            if(value==null||"null".equals(value)){overlay.postDelayed(()->pollSlots(action,attempts+1,request,origin),200);return;}''')
    src=replace(src,'                if(action.equals("load")){closeDrawer();return;}\n                if(slotsOpen)renderNativeSlots();','''                if(action.equals("load")){if(slotsOpen&&"slots".equals(drawerPage))closeDrawer();return;}
                if(slotsOpen&&"slots".equals(drawerPage)&&drawerContainer.getVisibility()==View.VISIBLE)renderNativeSlots();''')
    src=replace(src,'        if(closing)return;\n        quickLoadPending=false;\n        if(drawerContainer.getVisibility()!=View.VISIBLE)', '        if(closing||isFinishing()||isDestroyed())return;\n        quickLoadPending=false;\n        if(!"slots".equals(drawerPage)||drawerContainer.getVisibility()!=View.VISIBLE)')
    src=replace(src,'        closeDrawer();if(web==null||web.getWidth()<1||web.getHeight()<1)return;','''        closeDrawer();if(web==null||web.getWidth()<1||web.getHeight()<1){
            Toast.makeText(this,"Tela do jogo ainda indisponível para captura.",Toast.LENGTH_SHORT).show();return;
        }''')
    src=replace(src,'    @Override public void onBackPressed(){','    @Override public void onBackPressed(){\n        getIntent().removeExtra("forja_entry130");')
    src=replace(src,'        LinearLayout card=column();card.setGravity(Gravity.CENTER_HORIZONTAL);card.setPadding(dp(2),dp(4),dp(2),dp(4));card.setBackgroundColor(0xff292929);','')
    src=panel_section(src,'        card.addView(image,new LinearLayout.LayoutParams(-1,ForjaVisual.slotThumbHeight', '    private void confirmNativeSlot(', """
        long time=slot.optLong("time",0);
        String date=time>0?new java.text.SimpleDateFormat("dd/MM/yy HH:mm",Locale.ROOT).format(new Date(time)):"Data indisponível";
        return ForjaPanels.card(image,slot.optInt("id"),slot.optString("name",""),date,slot.optBoolean("occupied"));
    }
    private void renderNativeSlots(){
        beginDrawerPage("slots","");drawer.removeAllViews();
        drawer.addView(ForjaPanels.slots(this,"save".equals(slotsMode),
            ()->{slotsMode="save";renderNativeSlots();},()->{slotsMode="load";renderNativeSlots();},
            ()->{slotsOpen=false;renderHomeMenu();},(number,saving)->{
                for(int i=0;i<nativeSlots.length();i++){
                    org.json.JSONObject slot=nativeSlots.optJSONObject(i);
                    if(slot==null||slot.optInt("id")!=number)continue;
                    boolean filled=slot.optBoolean("occupied"),enabled=saving||filled;
                    LinearLayout info=slotCard(slot);
                    info.setAlpha(enabled?1f:.55f);
                    if(enabled){
                        info.setFocusable(true);
                        info.setOnClickListener(v->{
                            if(saving&&number==7)requestSlots("quick_save",number,"-","");
                            else if(filled)confirmNativeSlot(saving?"save":"load",slot);
                            else if(saving)requestSlots("save",number,"-","");
                        });
                    }
                    return ForjaPanels.cell(info,number,filled,()->nativeSlotExtras(slot));
                }
                return ForjaVisual.text(this,"Slot "+number+" indisponível",12,ForjaVisual.MUTED);
            }),new LinearLayout.LayoutParams(-1,-2));
    }
""")
    src=replace(src,'drawerItem("Excluir",()->confirmNativeSlot','drawerItem("Apagar",()->confirmNativeSlot')
    return src

def classic_capture131(src):
    src=panel_section(src,'                    File dest=new File(dir,isTest?', '                    Toast.makeText(activity,isTest?', '''                    if(isTest){
                        File dest=new File(dir,"rgss"+generation+".png");
                        try(FileOutputStream out=new FileOutputStream(dest)){
                            if(!bitmap.compress(Bitmap.CompressFormat.PNG,100,out))throw new IOException("PNG encode");
                        }
                    }else com.mxlfall.forjaemulador.GameCapture112.write(dir,activity.getIntent().getStringExtra("forja_name"),bitmap);
''')
    src=replace(src,'if(!dir.isDirectory()&&!dir.mkdirs())throw new IOException("Capture directory");','if(dir==null||!dir.isDirectory()||!dir.canWrite())throw new IOException("Capture directory");')
    src=replace(src,'        if(s==null||s.getWidth()<1||s.getHeight()<1)return;','''        if(s==null||s.getWidth()<1||s.getHeight()<1){
            Toast.makeText(activity,"Tela do jogo ainda indisponível para captura.",Toast.LENGTH_SHORT).show();return;
        }''')
    src=replace(src,'                }catch(IOException e){android.util.Log.e("ForjaRGSS","Capture failed",e);}','''                }catch(IOException|RuntimeException e){
                    android.util.Log.e("ForjaRGSS","Capture failed",e);
                    if(!activity.isFinishing()&&!activity.isDestroyed())Toast.makeText(activity,"Falha ao salvar a captura. Confira a autorização e o espaço.",Toast.LENGTH_LONG).show();
                }''')
    src=replace(src,'        }catch(Exception e){bitmap.recycle();android.util.Log.e("ForjaRGSS","PixelCopy failed",e);}','''        }catch(Exception e){bitmap.recycle();android.util.Log.e("ForjaRGSS","PixelCopy failed",e);
            if(!activity.isFinishing()&&!activity.isDestroyed())Toast.makeText(activity,"Não foi possível capturar a tela.",Toast.LENGTH_LONG).show();
        }''')
    return src

def lazy_config161(java,*names):
    # Reading defaults must not create Confs. Retain the pinned legacy sources.
    for name in names:
        path=java/(name+".java")
        src=replace(path.read_text(encoding="utf-8"),
            'GameData.safeChild(ForjaFolders.dir(home,"Confs"),',
            'GameData.safeChild(GameData.safeChild(home,"Confs"),')
        src=replace(src,'GameData.write(', 'GameData.writeSetting161(')
        path.write_text(src,encoding="utf-8")

def lazy_plugins161(java):
    # MV/MZ desktop compatibility defaults to on. /userdata exists virtually
    # until a plug-in actually writes. Normal save folders stay mandatory.
    path=java/"RpgWebSaves.java"
    src=replace(path.read_text(encoding="utf-8"),'    RpgWebSaves(File folder)throws IOException{',"""
    private final boolean plugin;
    RpgWebSaves(File folder)throws IOException{this(folder,false);}
    RpgWebSaves(File folder,boolean plugin)throws IOException{
        this.plugin=plugin;""")
    src=replace(src,'||!root.isDirectory()', '||(!root.isDirectory()&&(!plugin||root.exists()))')
    src=replace(src,'        File[] list=root.listFiles', '        if(plugin&&!root.exists())return new File[0];\n        File[] list=root.listFiles')
    src=replace(src,'        File temp=File.createTempFile(".forja-save-",','''        if(plugin){
            if(!root.equals(root.getCanonicalFile())||(!root.isDirectory()&&!root.mkdirs())||
                    !root.equals(root.getCanonicalFile()))throw new IOException("Pasta de plugin inválida.");
        }
        File temp=File.createTempFile(".forja-save-",''')
    path.write_text(src,encoding="utf-8")
    path=java/"RpgPluginData.java"
    path.write_text(replace(path.read_text(encoding="utf-8"),'new RpgWebSaves(folder);','new RpgWebSaves(folder,true);'),encoding="utf-8")

def stage_classic_java(out):
    java=out/"rpgm-java/com/mxlfall/forja"
    java.mkdir(parents=True,exist_ok=True)
    for name in ("RpgClassicPerformance","RpgClassicSlots","RpgClassicSlotsPanel","RpgSaveCopies","RpgControlSettings","RpgControlSettingsStore","RpgLaunchPlan"):
        shutil.copy2(JAVA/(name+".java"),java/(name+".java"))
    lazy_config161(java,"RpgClassicPerformance","RpgControlSettingsStore")
    path=java/"RpgClassicSlotsPanel.java"
    path.write_text(classic_slots(path.read_text(encoding="utf-8")),encoding="utf-8")
    path=java/"RpgClassicPerformance.java"
    src=path.read_text(encoding="utf-8")
    src=replace(src,'        int mode=index(settings);','        settings=com.mxlfall.forjaemulador.RpgSettings116.classic(settings,c);\n        int mode=index(settings);')
    path.write_text(src,encoding="utf-8")
    src=(JAVA/"RpgLabLaunch.java").read_text(encoding="utf-8")
    src=cut(src,'            // The translation implementation','        }\n        JSONObject config=')
    src=replace(src,'        }\n        JSONObject config=', '''            if(!fixture){
                String translationIdentity=i.getStringExtra("forja_identity_uri");if(translationIdentity==null||translationIdentity.isEmpty())translationIdentity=g.uri;File dir=com.mxlfall.forjaemulador.ForjaTranslations.directory(c,"rpgm",translationIdentity);
                File raw=com.mxlfall.forjaemulador.ForjaTranslations.file(dir,"rgss-catalog.hex");
                File patch=new File(session,"translation.hex");
                File request=com.mxlfall.forjaemulador.ForjaTranslations.file(dir,"extract-request");
                boolean extracting=extractOnly||request.isFile();
                if(!extractOnly&&com.mxlfall.forjaemulador.ForjaTranslations.enabled(dir))com.mxlfall.forjaemulador.ForjaTranslations.writeClassicPatch(dir,patch);
                String installTranslation="\\nForjaRpgTranslations.install("+rgss+", "+rubyPath(patch)+", "+rubyPath(raw)+", "+extracting+", "+extractOnly+")\\n";
                out.write(installTranslation.getBytes(StandardCharsets.UTF_8));
                if(!extracting&&recovery==null){
                    String identity=i.getStringExtra("forja_content");
                    if(identity!=null&&identity.matches("[a-f0-9]{64}"))
                        out.write(("\\nForjaContinue.install(Graphics, "+rubyPath(saves)+", "+rgss+", '"+identity+"')\\n").getBytes(StandardCharsets.UTF_8));
                }
                if(!extractOnly&&extracting&&!request.delete())throw new IOException("Não foi possível consumir o pedido de extração.");
            }
        }
        JSONObject config=''')
    src=replace(src,'File captures=fixture?ForjaFolders.dir(c.getFilesDir(),"forja-smoke-captures"):ForjaFolders.captureRoot(ForjaFolders.root());',
        'File captures=null;try{captures=fixture?ForjaFolders.dir(c.getFilesDir(),"forja-smoke-captures"):ForjaFolders.capture((android.app.Activity)c);}catch(IOException ignored){}')
    src=replace(src,'.put("captures",captures.getAbsolutePath())','.put("captures",captures==null?"":captures.getAbsolutePath())')
    src=replace(src,'.put("controlVisible",controls.visibleInitially)','.put("controlVisible",i.getBooleanExtra("forja_show_controls",false))')
    if "ForjaRpgTranslations.install" not in src:raise RuntimeError("Missing RGSS translation adapter")
    src=replace(src," por este laboratório."," pelo motor RGSS.")
    (java/"RpgLabLaunch.java").write_text(src,encoding="utf-8")
    native=out/"rpgm-java/com/hatkid/mkxpz";native.mkdir(parents=True)
    src=(LEGACY/"runtime/rpgm/ForjaPrivateActivity.java").read_text(encoding="utf-8")
    src=replace(src,'    public static native void nativeRequestQuit();','    static native float forjaSetGain(float target);\n    public static native void nativeRequestQuit();')
    src=replace(src,'captureFolder=new File(prepared.getString("captures"));','String capturePath=prepared.getString("captures");captureFolder=capturePath.isEmpty()?null:new File(capturePath);')
    # Android may load uncompressed libraries directly from the APK, rather
    # than extracting a file to nativeLibraryDir. SDL's existing loader and the
    # package verifier check the actual library, not its extraction policy.
    src=replace(src,'            if(!new File(getApplicationInfo().nativeLibraryDir,"libmkxp-z.so").isFile())\n                throw new IllegalStateException("Motor RGSS indisponível nesta arquitetura.");\n','')
    src=replace(src,'    @Override protected void onCreate(Bundle state){','''    boolean checkpoint106(boolean restart){
        if(activeSaves==null)return false;
        File flag=new File(activeSaves,restart?"restart.flag":"checkpoint.flag");
        try{return flag.isFile()||flag.createNewFile();}catch(java.io.IOException e){return false;}
    }
    @Override protected void onCreate(Bundle state){''')
    src=replace(src,'    @Override protected void onCreate(Bundle state){' ,'    @Override protected void onCreate(Bundle state){\n        com.mxlfall.forjaemulador.RpgSettings116.applyOrientation(this);\n        com.mxlfall.forjaemulador.ForjaDiagnostics116.install(this,"rpgm");')
    src=replace(src,'            Log.e("ForjaRGSS","Falha ao preparar jogo",e);','            com.mxlfall.forjaemulador.ForjaDiagnostics116.failure(this,"rpgm",e);\n            Log.e("ForjaRGSS","Falha ao preparar jogo",e);')
    src=replace(src,'            generation=prepared.getInt("rgss");','            generation=prepared.getInt("rgss");\n            com.mxlfall.forjaemulador.ForjaDiagnostics116.record(this,"rpgm","RGSS "+generation+" preparado");')
    src=replace(src,'    @Override protected void onPause(){','    @Override protected void onPause(){\n        if(!isFinishing())checkpoint106(false);')
    (native/"MainActivity.java").write_text(src,encoding="utf-8")
    src=(LEGACY/"runtime/rpgm/ForjaRpgSharedControls.java").read_text(encoding="utf-8")
    src=classic_menu(src)
    src=classic_capture131(src)
    src=replace(src,'        drawerPage="game";closePanel();drawer.removeAllViews();','        drawerPage="game";closePanel();drawer.removeAllViews();\n        item("Copiar diagnóstico",android.R.drawable.ic_menu_info_details,()->{closeDrawer();com.mxlfall.forjaemulador.ForjaDiagnostics116.show(activity,"rpgm");});')
    (native/"ForjaRpgSharedControls.java").write_text(src,encoding="utf-8")


def guard_method(source,signature,fallback,indent="    ",context="mManager==null?null:mManager.getContext()",cleanup=""):
    # Known pinned SDL Java methods: keep their original implementation and
    # handle permission denial/revocation at the actual Android API boundary.
    # Include the line boundary: deeper anonymous Runnable.run() methods
    # must not match the exact GattOperation.run() declaration.
    anchor="\n"+indent+signature+" {"
    if source.count(anchor)!=1:raise RuntimeError("SDL permission anchor: "+signature)
    start=source.index(anchor)+len(anchor)
    end=source.index("\n"+indent+"}\n",start)
    body=source[start:end]
    if cleanup:
        failure=cleanup+" "+fallback
    else:
        failure=fallback
    return source[:start]+"\n"+indent+"    if (!forjaBluetoothAllowed("+context+")) { "+failure+" }\n"+indent+"    try {"+body+"\n"+indent+"    } catch (SecurityException denied) { "+failure+" }"+source[end:]

def patch_sdl_permissions(sdl):
    helper="""
    static boolean forjaBluetoothAllowed(Context context) {
        if (context == null) return false;
        String permission = Build.VERSION.SDK_INT >= 31
                ? android.Manifest.permission.BLUETOOTH_CONNECT : android.Manifest.permission.BLUETOOTH;
        return context.getPackageManager().checkPermission(permission, context.getPackageName())
                == android.content.pm.PackageManager.PERMISSION_GRANTED;
    }
"""
    path=sdl/"HIDDeviceBLESteamController.java"
    src=path.read_text(encoding="utf-8")
    src=replace(src,'    private static final String TAG = "hidapi";','    private static final String TAG = "hidapi";'+helper)
    src=replace(src,'        boolean mResult = true;','        boolean mResult = true;\n        boolean mPermissionDenied = false;')
    src=guard_method(src,"public void run()","return;",indent="        ",context="SDL.getContext()",cleanup="mResult=false; mPermissionDenied=true;")
    src=replace(src,'                    mCurrentOperation.run();','                    mCurrentOperation.run();\n                    if (mCurrentOperation.mPermissionDenied) { mOperations.clear(); mCurrentOperation=null; mIsConnected=false; mIsRegistered=false; }')
    for sig,fallback in (
        ("private BluetoothGatt connectGatt(boolean managed)","return null;"),
        ("protected int getConnectionState()","return BluetoothProfile.STATE_DISCONNECTED;"),
        ("public void reconnect()","return;"),
        ("protected void checkConnectionForChromebookIssue()","return;"),
        ("private boolean probeService(HIDDeviceBLESteamController controller)","return false;"),
        ("public void onServicesDiscovered(BluetoothGatt gatt, int status)","return;"),
        ("public void onDescriptorWrite(BluetoothGatt gatt, BluetoothGattDescriptor descriptor, int status)","return;")):
        src=guard_method(src,sig,fallback)
    src=replace(src,'                        mGatt.discoverServices();','                        if (mGatt != null && forjaBluetoothAllowed(mManager==null?null:mManager.getContext())) {\n                            try { mGatt.discoverServices(); } catch (SecurityException denied) { mIsConnected=false; }\n                        }')
    src=replace(src,'            g.disconnect();\n            g.close();','            try { g.disconnect(); } catch (SecurityException denied) { }\n            try { g.close(); } catch (SecurityException denied) { }')
    src=replace(src,'        if (getConnectionState() != BluetoothProfile.STATE_CONNECTED) {\n            mGatt.disconnect();','        if (getConnectionState() != BluetoothProfile.STATE_CONNECTED) {\n            if (mGatt != null) mGatt.disconnect();')
    path.write_text(src,encoding="utf-8")
    path=sdl/"HIDDeviceManager.java"
    src=path.read_text(encoding="utf-8")
    src=replace(src,'    private void initializeBluetooth() {','    private static boolean forjaBluetoothAllowed(Context context) { return HIDDeviceBLESteamController.forjaBluetoothAllowed(context); }\n\n    private void initializeBluetooth() {')
    for sig,fallback in (
        ("private void initializeBluetooth()","return;"),
        ("public void chromebookConnectionHandler()","return;"),
        ("public boolean connectBluetoothDevice(BluetoothDevice bluetoothDevice)","return false;"),
        ("public boolean isSteamController(BluetoothDevice bluetoothDevice)","return false;")):
        src=guard_method(src,sig,fallback,context="mContext")
    src=replace(src,'        mContext.registerReceiver(mUsbBroadcast, filter);','        forjaRegisterUsbReceiver(filter);')
    src=replace(src,'    UsbManager getUSBManager() {',"""    // Android 29–32 have no RECEIVER_NOT_EXPORTED flag. The legacy
    // receiver additionally verifies the actual UsbManager grant, and the
    // permission PendingIntent is restricted to this app's package.
    @android.annotation.SuppressLint("UnspecifiedRegisterReceiverFlag")
    private void forjaRegisterUsbReceiver(IntentFilter filter) {
        if (Build.VERSION.SDK_INT >= 33) {
            mContext.registerReceiver(mUsbBroadcast, filter, Context.RECEIVER_NOT_EXPORTED);
        } else {
            mContext.registerReceiver(mUsbBroadcast, filter);
        }
    }

    UsbManager getUSBManager() {""")
    src=replace(src,'        mContext.registerReceiver(mBluetoothBroadcast, filter);','        if (Build.VERSION.SDK_INT >= 33) mContext.registerReceiver(mBluetoothBroadcast, filter, Context.RECEIVER_EXPORTED);\n        else mContext.registerReceiver(mBluetoothBroadcast, filter);')
    src=replace(src,'handleUsbDevicePermission(usbDevice, intent.getBooleanExtra(UsbManager.EXTRA_PERMISSION_GRANTED, false));','if (usbDevice != null && mUsbManager != null)\n                    handleUsbDevicePermission(usbDevice, intent.getBooleanExtra(UsbManager.EXTRA_PERMISSION_GRANTED, false) && mUsbManager.hasPermission(usbDevice));')
    src=replace(src,'new Intent(HIDDeviceManager.ACTION_USB_PERMISSION), flags','new Intent(HIDDeviceManager.ACTION_USB_PERMISSION).setPackage(mContext.getPackageName()), flags')
    path.write_text(src,encoding="utf-8")
    # RPG Maker playback requires no microphone. Preserve JNI methods, but
    # reject capture requests without declaring RECORD_AUDIO or recording.
    path=sdl/"SDLAudioManager.java"
    src=path.read_text(encoding="utf-8")
    start='        if (isCapture) {\n            if (mAudioRecord == null) {'
    end='        } else {\n            if (mAudioTrack == null) {'
    if src.count(start)!=1 or src.count(end)!=1:
        raise RuntimeError("SDL audio capture boundary changed")
    src=cut(src,start,end)
    src=replace(src,end,'        if (isCapture) {\n            return null; // No microphone access in the RGSS runtime.\n'+end)
    if "new AudioRecord(" in src or "mAudioTrack.play();" not in src:
        raise RuntimeError("SDL audio capture/playback invariant")
    path.write_text(src,encoding="utf-8")

def modern_appearance(src):
    src=replace(src,'    private int inheritedStickModel=1;','''    private int inheritedStickModel=1;
    private int inheritedCursorModel;''')
    src=replace(src,'''    private void applySkin(String id,String path){
        ImageButton b=skinButtons.get(id);
        if(b==null)return;
        android.graphics.Bitmap bitmap=buttonArt.load(path);''','''    private void applySkin(String id,String path){
        ImageButton b=skinButtons.get(id);
        if(b==null)return;
        int cursor=preferredCursorModel();
        if(cursor>=1&&cursor<=5){
            int index=java.util.Arrays.asList("left","up","right","down").indexOf(id);
            if(index>=0)path="02_cursores/modelo_"+cursor+"/"+new String[]{"esquerda","cima","direita","baixo"}[index]+".png";
        }
        android.graphics.Bitmap bitmap=buttonArt.load(path);''')
    src=replace(src,'        values.put("joystick.model",Integer.toString(virtualStick==null?1:virtualStick.model()));','''        values.put("joystick.model",Integer.toString(virtualStick==null?1:virtualStick.model()));
        values.put("cursor.model",Integer.toString(preferredCursorModel()));''')
    src=replace(src,'''        inheritedStickModel=1;
        try{inheritedStickModel=Integer.parseInt(values.get("joystick.model"));}catch(NumberFormatException ignored){}''','''        inheritedStickModel=1;
        try{inheritedStickModel=Integer.parseInt(values.get("joystick.model"));}catch(NumberFormatException ignored){}
        inheritedCursorModel=0;
        try{inheritedCursorModel=Integer.parseInt(values.get("cursor.model"));}catch(NumberFormatException ignored){}''')
    src=replace(src,'    private int preferredStickModel(){','''    private int preferredCursorModel(){
        int model=inheritedCursorModel;
        if(!universalControls&&controlPrefs!=null)model=controlPrefs.getInt("cursor.model",model);
        return Math.max(0,Math.min(5,model));
    }
    private int preferredStickModel(){''')
    return src


def modern_return_edits(src):
    src=replace(src,'    private boolean universalControls;','''    private boolean universalControls;
    private final org.json.JSONObject launcherEdits107=new org.json.JSONObject();
    private java.util.Map<String,String> launcherBefore107;''')
    src=replace(src,'    private Map<String,String> captureControlProfile(){','''    private void returnLauncherEdit107(String key,String value){
        if(universalControls)return;
        try{
            launcherEdits107.put(key,value);
            returnPendingEdits107(Activity.RESULT_OK);
        }catch(org.json.JSONException ignored){}
    }
    private void returnPendingEdits107(int resultCode){
        if(launcherEdits107.length()==0){setResult(resultCode);return;}
        android.content.Intent result=new android.content.Intent();
        result.putExtra("forja_control_edits107",launcherEdits107.toString());
        setResult(resultCode,result);
    }
    private void returnLayoutEdits107(java.util.Map<String,String> before){
        if(before==null||universalControls||controls==null)return;
        for(java.util.Map.Entry<String,String> entry:controls.snapshot().entrySet()){
            if(!java.util.Objects.equals(before.get(entry.getKey()),entry.getValue()))
                returnLauncherEdit107(entry.getKey(),entry.getValue());
        }
    }
    private Map<String,String> captureControlProfile(){''')
    src=replace(src,'        controls.begin((label,scale,opacity)->{','        launcherBefore107=controls.snapshot();controls.begin((label,scale,opacity)->{')
    src=replace(src,'        controls.finish(save);','        controls.finish(save);if(save)returnLayoutEdits107(launcherBefore107);launcherBefore107=null;')
    src=replace(src,'            controlPrefs.edit().putString(ForjaControlPreviews.COLOR_KEY,i==1?"gold":"white").apply();','''            controlPrefs.edit().putString(ForjaControlPreviews.COLOR_KEY,i==1?"gold":"white").apply();
            returnLauncherEdit107("controls.color",i==1?"gold":"white");''')
    src=replace(src,'controlPrefs.edit().putString("keyboard.size",n==1?"medium":"small").apply();','''controlPrefs.edit().putString("keyboard.size",n==1?"medium":"small").apply();
                returnLauncherEdit107("keyboard.size",n==1?"medium":"small");''')
    src=replace(src,'                controlPrefs.edit().putString(ForjaProfileRules.KEYBOARD_MODE,ForjaProfileRules.keyboardModes()[i]).apply();','''                controlPrefs.edit().putString(ForjaProfileRules.KEYBOARD_MODE,ForjaProfileRules.keyboardModes()[i]).apply();
                returnLauncherEdit107("keyboard.mode",ForjaProfileRules.keyboardModes()[i]);''')
    src=replace(src,'                if(controlPrefs!=null)controlPrefs.edit().putInt("joystick.model",index+1).apply();','''                if(controlPrefs!=null){
                    controlPrefs.edit().putInt("joystick.model",index+1).apply();
                    returnLauncherEdit107("joystick.model",Integer.toString(index+1));
                }''')
    src=replace(src,'    private boolean preferredStick(){','''    private void chooseCursorModel(){
        if(!canEditGameControls())return;
        String[] labels={"Modelo 1","Modelo 2","Modelo 3","Modelo 4","Modelo 5"};
        int current=preferredCursorModel();
        if(current>=1&&current<=5)labels[current-1]+=" • atual";
        ForjaVisual.dialog(this).setTitle("Modelo do direcional")
            .setAdapter(ForjaControlPreviews.rows(this,labels,i->ForjaControlPreviews.tinted(
                buttonArt.load("02_cursores/modelo_"+(i+1)+"/cima.png"),goldColor())),(dialog,index)->{
                dialog.dismiss();releaseKeys();
                if(controlPrefs!=null){
                    controlPrefs.edit().putInt("cursor.model",index+1).apply();
                    returnLauncherEdit107("cursor.model",Integer.toString(index+1));
                }
                refreshSkins(inheritedSkins);
            }).setNegativeButton("Cancelar",null).show();
    }
    private boolean preferredStick(){''')
    src=replace(src,'        drawerItem("Modelo do joystick",android.R.drawable.ic_menu_directions,()->{closeDrawer();chooseStickModel();});','''        drawerItem("Modelo do joystick",android.R.drawable.ic_menu_directions,()->{closeDrawer();chooseStickModel();});
        drawerItem("Modelo do direcional",android.R.drawable.ic_menu_directions,()->{closeDrawer();chooseCursorModel();});''')
    return src


def stage(out,rgss):
    java=out/"rpgm-java/com/mxlfall/forja"
    java.mkdir(parents=True,exist_ok=False)
    classes=("Game","ForjaCompactKeyboard","RpgModernConfig","RpgModernPerformance","RpgWebFiles","RpgWebSaves",
             "RpgDesktopFiles","RpgPluginData","RpgCoreOverrides","RpgMvCompat")
    for name in classes:shutil.copy2(JAVA/(name+".java"),java/(name+".java"))
    lazy_config161(java,"RpgModernPerformance")
    lazy_plugins161(java)
    shutil.copy2(HERE/"RpgRuntimePaths113.java",java/"RpgRuntimePaths113.java")
    src=toggle109("RpgModernActivity.java",(JAVA/"RpgModernActivity.java").read_text(encoding="utf-8"))
    # Keep the approved config implementation byte-identical. Its path getter
    # eagerly creates Confs, so read it only when there can be saved settings.
    src=replace(src,'modernConfig=RpgModernConfig.read(home);',
        'modernConfig=GameData.safeChild(home,"Confs").exists()?RpgModernConfig.read(home):new RpgModernConfig();')
    src=replace(src,'ForjaFolders.dir(ForjaFolders.dir(home,"Confs"),"PluginData")',
        'GameData.safeChild(GameData.safeChild(home,"Confs"),"PluginData")')
    src=modern_appearance(src)
    src=modern_return_edits(src)
    src=replace(src,'String controlId=RenPyGames.digest(source);', 'String identity=getIntent().getStringExtra("forja_identity_uri");if(identity==null||identity.isEmpty())identity=source;\n            String controlId=RenPyGames.digest(identity);')
    src=replace(src,'    public final class SaveBridge {','''    public final class SaveBridge {
        @JavascriptInterface public String identity106(){return getIntent().getStringExtra("forja_content");}''')
    src=replace(src,'drawerItem("Confirmar",()->finish());drawerItem("Cancelar",()->renderHomeMenu());',
        'drawerItem("Confirmar",()->web.evaluateJavascript("window.ForjaContinue106&&window.ForjaContinue106(false)",ignored->finish()));drawerItem("Cancelar",()->renderHomeMenu());')
    src=replace(src,'        super.onCreate(state);' ,'        com.mxlfall.forjaemulador.RpgSettings116.applyOrientation(this);\n        super.onCreate(state);\n        com.mxlfall.forjaemulador.ForjaDiagnostics116.install(this,"rpgm");')
    src=replace(src,'        universalControls=state.universalActive;\n        Map<String,String> values=state.inherited(system,gameId);','        boolean launcherUniversal=getIntent().getBooleanExtra("forja_universal112",false);\n        universalControls=state.universalActive||launcherUniversal;\n        Map<String,String> values=com.mxlfall.forjaemulador.RpgSettings116.controls(this,state.inherited(system,gameId),state.universalActive);')
    src=replace(src,'int renderLimit=RpgModernPerformance.limit(this,home);','int renderLimit=com.mxlfall.forjaemulador.RpgSettings116.modern(this,RpgModernPerformance.limit(this,home));')
    src=replace(src,'        if(diagnosticFile==null)return;','        com.mxlfall.forjaemulador.ForjaDiagnostics116.record(this,"rpgm",message);\n        if(diagnosticFile==null)return;')
    src=replace(src,'            android.util.Log.e("ForjaModern","Falha ao iniciar MV/MZ",e);','            com.mxlfall.forjaemulador.ForjaDiagnostics116.failure(this,"rpgm",e);\n            android.util.Log.e("ForjaModern","Falha ao iniciar MV/MZ",e);')
    src=replace(src,'                    Toast.makeText(RpgModernActivity.this,"O motor WebView encerrou a execução.",Toast.LENGTH_LONG).show();','                    recordDiagnostic("WebView encerrado; crash="+detail.didCrash());\n                    Toast.makeText(RpgModernActivity.this,"O motor WebView encerrou a execução.",Toast.LENGTH_LONG).show();')
    src=replace(src,'drawerItem("Diagnóstico RPG Maker",android.R.drawable.ic_menu_info_details,()->{closeDrawer();showDiagnostic();});','drawerItem("Copiar diagnóstico",android.R.drawable.ic_menu_info_details,()->{closeDrawer();com.mxlfall.forjaemulador.ForjaDiagnostics116.show(this,"rpgm");});')
    src=replace(src,'File translationDir=ForjaFolders.dir(ForjaFolders.dir(home,"Confs"),"Traducao");','String translationIdentity=getIntent().getStringExtra("forja_identity_uri");if(translationIdentity==null||translationIdentity.isEmpty())translationIdentity=source;File translationDir=com.mxlfall.forjaemulador.ForjaTranslations.directory(this,"rpgm",translationIdentity);')
    src=replace(src,'import java.io.*;','import java.io.*;\nimport com.mxlfall.forjaemulador.ForjaTranslations;')
    # Preserve original data-only MV/MZ translation response.
    src=replace(src,'ForjaFolders.captureRoot(ForjaFolders.root())','ForjaFolders.capture(this)')
    src=panel_section(src,'            File target=GameData.safeChild(folder,new java.text.SimpleDateFormat(', '            Toast.makeText(this,"Captura salva.",', '''            com.mxlfall.forjaemulador.GameCapture112.write(folder,getIntent().getStringExtra("forja_name"),bitmap);
''')
    # ForjaButtonArt already resolves approved legacy aliases and private installed art.
    # Do not revive the old VirtualButtons installer or unbounded fallback decoding.
    src=replace(src,"            if(bitmap==null){\n                File current=VirtualButtons.current(this);\n                if(current!=null){File f=new File(current,entry);if(f.isFile()&&f.getAbsoluteFile().equals(f.getCanonicalFile()))bitmap=android.graphics.BitmapFactory.decodeFile(f.getPath());}\n            }\n",'')
    if 'VirtualButtons.' in src:raise RuntimeError('Unexpected legacy button loader reference')
    src=replace(src,'        setGameControls(false);\n','        setGameControls(getIntent().getBooleanExtra("forja_show_controls",false));\n') if src.count('        setGameControls(false);\n')==1 else replace(src,'        setGameControls(false);','        setGameControls(getIntent().getBooleanExtra("forja_show_controls",false));')
    src=replace(src,'        registerSkin(controlId,b);\n        keyViews.put(controlId,b);baseCommands.put(controlId,key);','        keyViews.put(controlId,b);baseCommands.put(controlId,key);\n        registerSkin(controlId,b);')
    src=replace(src,'    private final java.util.Map<View,java.util.Set<Integer>> touchPointers=', '''    private final ForjaAdvance129 advance129=new ForjaAdvance129(inputState,90,new ForjaInputState.TimedCombos.Scheduler(){
        public void post(Runnable task,int ms){if(!touchComboClock.postDelayed(task,ms))throw new IllegalStateException("Advance scheduler unavailable");}
        public void remove(Runnable task){touchComboClock.removeCallbacks(task);}
    },()->gamepadInGame()&&gameControlsShown&&hasWindowFocus()&&!slotsBusy,()->applySkin("advance",skinPreference("advance")));
    private final java.util.Map<View,java.util.Set<Integer>> touchPointers=''')
    src=replace(src,'}else inputState.replace(prefix+id,commandsFor(controlId));','''}else if("advance".equals(controlId)&&"advance".equals(value)){
                        if(pointers.size()==1)advance129.toggle();
                    }else inputState.replace(prefix+id,commandsFor(controlId));''')
    src=replace(src,'                touchTimed.cancel(prefix);pointers.clear();inputState.releasePrefix(prefix);pulse(v,false);','                if("advance".equals(controlId))advance129.stop();touchTimed.cancel(prefix);pointers.clear();inputState.releasePrefix(prefix);pulse(v,false);')
    src=replace(src,'public void onViewDetachedFromWindow(View v){touchTimed.cancel(prefix);','public void onViewDetachedFromWindow(View v){if("advance".equals(controlId))advance129.stop();touchTimed.cancel(prefix);')
    src=replace(src,'    private void releaseKeys(){','    private void releaseKeys(){\n        advance129.stop();')
    src=replace(src,'            if("controls_show".equals(id))stateArt=', '            if("advance".equals(id)&&"advance".equals(buttonDefinition(id))&&advance129.active())stateArt=buttonArt.load("13_vn_rpgm/parar_de_pular_dialogos.png");\n            else if("controls_show".equals(id))stateArt=')
    src=replace(src,'        if("controls_show".equals(id)){b.setSelected(gameControlsShown);', '''        if("advance".equals(id)){
            boolean mapped="advance".equals(buttonDefinition(id)),active=mapped&&advance129.active();
            b.setSelected(active);b.setContentDescription(mapped?(active?"Parar avanço rápido":"Avanço rápido"):"Avançar • comando personalizado");
        }else if("controls_show".equals(id)){b.setSelected(gameControlsShown);''')
    src=modern_menu(src)
    src=replace(src,'        super.onDestroy();','        RenPyGames.closeLease();\n        super.onDestroy();')
    shutil.copy2(HERE.parent/"translation/RpgModernTranslations.java",java/"RpgModernTranslations.java")
    (java/"RpgModernActivity.java").write_text(src,encoding="utf-8")
    assets=out/"assets"
    for name in ("forja-modern-save.js","forja-modern-media.js","forja-modern-performance.js","forja-desktop.js"):
        shutil.copy2(LEGACY/"app/src/main/assets"/name,assets/name)
    shutil.copy2(HERE/"continue.js",assets/"forja-continue.js")
    shutil.copy2(HERE/"forja-game-audio.js",assets/"forja-game-audio.js")
    with zipfile.ZipFile(assets/"forja-art/Forja_Botoes.zip") as art:
        (assets/"forja-oval.png").write_bytes(art.read("14_forja/forja.png"))
    manifest=ET.parse(out/"AndroidManifest.xml");app=manifest.getroot().find("application")
    ET.SubElement(app,"activity",{NS+"name":"com.mxlfall.forja.RpgModernActivity",NS+"exported":"false",NS+"process":":modern",
        NS+"screenOrientation":"sensorLandscape",NS+"excludeFromRecents":"true",NS+"configChanges":"orientation|screenSize|keyboardHidden|keyboard|uiMode|screenLayout|smallestScreenSize",
        NS+"theme":"@android:style/Theme.DeviceDefault.NoActionBar.Fullscreen"})
    if rgss:
        stage_classic_java(out)
        sdl=out/"rpgm-java/com/forja/rgss/sdl"
        shutil.copytree(rgss/"java/com/forja/rgss/sdl",sdl)
        patch_sdl_permissions(sdl)
        # Optional direct BLE gamepad transport; Android input events continue
        # working without Nearby Devices permission. Never grant it silently.
        for name,extra in (("android.permission.BLUETOOTH",{NS+"maxSdkVersion":"30"}),("android.permission.BLUETOOTH_CONNECT",{})):
            if not any(e.get(NS+"name")==name for e in manifest.getroot().findall("uses-permission")):
                manifest.getroot().insert(0,ET.Element("uses-permission",{NS+"name":name,**extra}))
        spec=importlib.util.spec_from_file_location("original_rgss",LEGACY/"tools/rpgm_integrated_lab.py")
        module=importlib.util.module_from_spec(spec);spec.loader.exec_module(module)
        activity=sdl/"SDLActivity.java";activity.write_text(module.patch_rgss_keyboard(activity.read_text()),encoding="utf-8")
        with zipfile.ZipFile(out/"renpyandroid.aar") as aar:
            occupied=set(aar.namelist())
        for abi in ("arm64-v8a","armeabi-v7a","x86_64"):
            for name in ("libmkxp-z.so","libSDL2.so","libruby.so","libSDL2_image.so","libSDL2_ttf.so","libSDL2_sound.so","libopenal.so"):
                if not (rgss/"lib"/abi/name).is_file():raise RuntimeError("Missing RGSS "+abi+"/"+name)
        for item in (rgss/"lib").glob("*/*.so"):
            rel=item.relative_to(rgss/"lib")
            target=out/"jni"/rel
            if target.exists() or "jni/"+rel.as_posix() in occupied:raise RuntimeError("Engine collision: "+str(rel))
            target.parent.mkdir(parents=True,exist_ok=True);shutil.copy2(item,target)
        shutil.copytree(rgss/"assets/forja-rpg-buttons",assets/"forja-rpg-buttons")
        (assets/"forja-rpg-save-router.rb").write_bytes((LEGACY/"runtime/forja_rpg_saves.rb").read_bytes()+b"\n"+(LEGACY/"runtime/rpgm/forja_dialogue_mask_experiment.rb").read_bytes()+b"\n"+(HERE.parent/"translation/rgss-translations.rb").read_bytes()+b"\n"+(HERE/"continue.rb").read_bytes())
        license_dir=assets/"licenses/rgss";license_dir.mkdir(parents=True)
        shutil.copy2(rgss/"LICENSE.mkxp-z",license_dir/"LICENSE.mkxp-z")
        shutil.copy2(LEGACY/"tools/rpgm-source-lock.json",license_dir/"source-lock.json")
        shutil.copytree(rgss/"notices",license_dir/"notices")
        shutil.copy2(rgss/"payload-manifest.json",license_dir/"payload-manifest.json")
        shutil.copytree(rgss/"metadata",license_dir/"metadata")
        if (assets/"forja-rpg-buttons/forja-oval.png").read_bytes()!=(assets/"forja-oval.png").read_bytes():raise RuntimeError("RGSS approved button differs")
        ET.SubElement(app,"activity",{NS+"name":"com.hatkid.mkxpz.MainActivity",NS+"exported":"false",NS+"process":":rgss",
            NS+"screenOrientation":"sensorLandscape",NS+"excludeFromRecents":"true",NS+"configChanges":"orientation|screenSize|keyboardHidden|keyboard|uiMode|screenLayout|smallestScreenSize",
            NS+"theme":"@android:style/Theme.DeviceDefault.NoActionBar.Fullscreen"})
    ET.SubElement(app,"activity",{NS+"name":"com.mxlfall.forja.RetroActivity",NS+"exported":"false",
        NS+"screenOrientation":"sensorLandscape",NS+"configChanges":"orientation|screenSize|keyboardHidden|keyboard|uiMode|screenLayout|smallestScreenSize",
        NS+"theme":"@android:style/Theme.DeviceDefault.NoActionBar.Fullscreen"})
    manifest.write(out/"AndroidManifest.xml",encoding="utf-8",xml_declaration=True)
    # Generate the debug manifest only after all VN/RPG activities and permissions
    # have been merged. The personal manifest above stays unchanged.
    # The debug subclass must handle rotations just like the real launcher.
    launcher=ET.parse(HERE.parents[1]/"app/src/main/AndroidManifest.xml").find("application")
    config=next(a.attrib[NS+"configChanges"] for a in launcher.findall("activity") if a.get(NS+"name")==".MainActivity")
    ET.SubElement(app,"activity",{NS+"name":"com.mxlfall.forjaemulador.RuntimeSmokeActivity",NS+"exported":"true",
                                 NS+"excludeFromRecents":"true",NS+"configChanges":config})
    manifest.write(out/"AndroidManifest-debug.xml",encoding="utf-8",xml_declaration=True)
    debug=ET.parse(out/"AndroidManifest-debug.xml").getroot()
    personal=ET.parse(out/"AndroidManifest.xml").getroot()
    debug_app=debug.find("application")
    smoke=[a for a in debug_app.findall("activity") if a.get(NS+"name")=="com.mxlfall.forjaemulador.RuntimeSmokeActivity"]
    if len(smoke)!=1:raise RuntimeError("Missing or duplicate debug smoke activity")
    debug_app.remove(smoke[0])
    if ET.tostring(debug)!=ET.tostring(personal):raise RuntimeError("Debug and personal manifests differ beyond smoke activity")
    print("Staged original MV/MZ and "+("RGSS1/2/3" if rgss else "no native RGSS payload"),flush=True)
if __name__=="__main__":
    p=argparse.ArgumentParser();p.add_argument("output",type=Path,nargs="?");p.add_argument("--rgss",type=Path);p.add_argument("--check-sdl",type=Path);a=p.parse_args()
    if a.check_sdl:
        import tempfile
        with tempfile.TemporaryDirectory(prefix="forja-sdl-preflight-") as directory:
            copy=Path(directory)/"sdl"
            shutil.copytree(a.check_sdl/"java/com/forja/rgss/sdl",copy)
            patch_sdl_permissions(copy)
            print("All pinned SDL permission anchors verified",flush=True)
    elif a.output:
        stage(a.output,a.rgss)
    else:p.error("output or --check-sdl required")

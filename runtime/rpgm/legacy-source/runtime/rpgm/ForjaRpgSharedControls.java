package com.hatkid.mkxpz;

import android.app.AlertDialog;
import android.graphics.*;
import android.os.*;
import android.view.*;
import android.widget.*;
import com.forja.rgss.sdl.SDLActivity;
import com.mxlfall.forja.ForjaEngineOverlay;
import com.mxlfall.forja.ForjaInputState;
import com.mxlfall.forja.ForjaCompactKeyboard;
import java.io.*;
import java.util.*;

/** Private RGSS overlay using the shared Forja editor and original SDL commands. */
final class ForjaRpgSharedControls {
    private final MainActivity activity;
    private final RelativeLayout overlay;
    private final LinearLayout drawer;
    private final ForjaEngineOverlay editor;
    private final ScrollView drawerScroll;
    private final View menuShade;
    private Runnable panelClose;
    private String drawerPage="home";
    private ForjaCompactKeyboard keyboard;
    private boolean textActive,automaticKeyboard,autoAttempted,suspended;
    private final ForjaInputState input=new ForjaInputState((code,down)->{if(down)SDLActivity.onNativeKeyDown(code);else SDLActivity.onNativeKeyUp(code);});
    private int controlSize=100,controlOpacity=100;
    private boolean controlVisible=true;
    private View hiddenControlsCover;
    private boolean controlsBeforeHide;
    // The isolated upstream fixture has no Forja library settings. Keep its
    // defaults and avoid adding an application-class dependency to that APK.
    private void loadControlSettings(){
        try{
            java.lang.reflect.Method size=activity.getClass().getDeclaredMethod("controlSize");
            java.lang.reflect.Method opacity=activity.getClass().getDeclaredMethod("controlOpacity");
            java.lang.reflect.Method visible=activity.getClass().getDeclaredMethod("controlVisible");
            size.setAccessible(true);opacity.setAccessible(true);visible.setAccessible(true);
            int s=(Integer)size.invoke(activity),o=(Integer)opacity.invoke(activity);
            boolean v=(Boolean)visible.invoke(activity);
            if((s==80||s==100||s==120)&&(o==50||o==75||o==100)){controlSize=s;controlOpacity=o;controlVisible=v;}
        }catch(NoSuchMethodException ignored){}catch(ReflectiveOperationException e){android.util.Log.w("ForjaRGSS","Overlay defaults",e);}
    }
    private ImageButton addControl(String id,String label,ImageButton view,int w,int h,boolean right,int edge,int bottom){
        editor.addControl(id,label,view,w,h,right,Math.round(edge*controlSize/100f),Math.round(bottom*controlSize/100f),controlSize,controlOpacity);
        registerSkin(id,label,view);return view;
    }
    private void registerSkin(String id,String label,ImageButton view){
        final android.graphics.drawable.Drawable original=view.getDrawable();
        editor.registerSkin(id,label,view,(bitmap,gold)->{
            if("controls_show".equals(id)){
                view.setSelected(controlVisible);view.setContentDescription(com.mxlfall.forja.ForjaProfileRules.controlToggleLabel(controlVisible));
                if(bitmap==null)bitmap=editor.buttonImage(com.mxlfall.forja.ForjaProfileRules.controlToggleArt(controlVisible));
            }else if("sound".equals(id)){
                boolean muted=soundMuted();view.setSelected(muted);view.setContentDescription(muted?"Ativar som":"Silenciar");
                if(bitmap==null)bitmap=editor.buttonImage(muted?"03_comandos/reativar_audio.png":"03_comandos/silenciar.png");
            }else if("forja".equals(id)){
                boolean open=drawerScroll!=null&&drawerScroll.getVisibility()==View.VISIBLE;
                view.setSelected(open);view.setContentDescription(com.mxlfall.forja.ForjaProfileRules.menuToggleLabel(open));
                if(bitmap==null&&open)bitmap=editor.buttonImage("03_comandos/fechar_menu.png");
            }
            if(bitmap==null)view.setImageDrawable(original);else view.setImageBitmap(bitmap);
            view.setColorFilter(gold?new LightingColorFilter(0xffd7b66d,0):null);
        });
    }
    private boolean soundMuted(){return false;}
    private ImageButton controlsToggle,menuToggle;
    private void refreshVisibility(){
        boolean open=drawerScroll.getVisibility()==View.VISIBLE;
        editor.setMenuOpen(open);
        if(menuToggle!=null&&menuToggle.isSelected()!=open)editor.refreshSkin("forja");
        if(controlsToggle!=null&&controlsToggle.isSelected()!=controlVisible)editor.refreshSkin("controls_show");
        editor.setControlsVisible(hiddenControlsCover==null&&controlVisible&&drawerScroll.getVisibility()!=View.VISIBLE);
        editor.setLaunchersVisible(hiddenControlsCover==null);com.mxlfall.forja.ForjaVisual.showModal(menuShade,drawerScroll,drawerScroll.getVisibility()==View.VISIBLE);
        if(open)editor.bringToFront();
        if(automaticKeyboard&&!useAutomaticKeyboard())dismissKeyboard();
        maybeOpenKeyboard();
    }
    private void hideControlsTemporarily(){
        if(hiddenControlsCover!=null||suspended||editor.editing())return;
        controlsBeforeHide=controlVisible;
        View cover=new View(activity);
        cover.setBackgroundColor(Color.TRANSPARENT);
        cover.setContentDescription("Toque para mostrar os controles");
        cover.setClickable(true);
        cover.setOnClickListener(v->restoreHiddenControls());
        hiddenControlsCover=cover;
        activity.setDialogueHidden(true);
        dismissKeyboard();releaseAll();closeDrawer();
        overlay.addView(cover,new RelativeLayout.LayoutParams(-1,-1));
        cover.bringToFront();
    }
    boolean restoreHiddenControls(){
        if(hiddenControlsCover==null)return false;
        activity.setDialogueHidden(false);
        overlay.removeView(hiddenControlsCover);hiddenControlsCover=null;
        controlVisible=controlsBeforeHide;
        refreshVisibility();
        return true;
    }
    boolean useAutomaticKeyboard(){return "auto".equals(editor.keyboardMode());}
    boolean keyboardVisible(){return keyboard!=null;}
    void textInputChanged(boolean active){
        if(active!=textActive)autoAttempted=false;
        textActive=active;
        if(!active&&automaticKeyboard)dismissKeyboard();
        maybeOpenKeyboard();
    }
    private void maybeOpenKeyboard(){
        if(textActive&&useAutomaticKeyboard()&&!autoAttempted&&!suspended&&keyboard==null&&
            activity.hasWindowFocus()&&hiddenControlsCover==null&&!editor.editing()&&drawerScroll.getVisibility()!=View.VISIBLE){
            autoAttempted=true;showKeyboard(true);
        }
    }
    private void showKeyboard(boolean automatic){
        if(keyboard!=null||suspended||hiddenControlsCover!=null)return;
        releaseAll();automaticKeyboard=automatic;
        android.view.inputmethod.InputMethodManager imm=(android.view.inputmethod.InputMethodManager)activity.getSystemService(android.content.Context.INPUT_METHOD_SERVICE);
        if(imm!=null&&activity.getCurrentFocus()!=null)imm.hideSoftInputFromWindow(activity.getCurrentFocus().getWindowToken(),0);
        keyboard=new ForjaCompactKeyboard(activity,overlay,value->{
            if(!SDLActivity.forjaSendText(value)){
                Toast.makeText(activity,"Este campo não aceita texto livre. Use os controles do jogo.",Toast.LENGTH_SHORT).show();
            }
            if("\n".equals(value))dismissKeyboard();
        },()->{keyboard=null;automaticKeyboard=false;},editor.keyboardMedium(),editor.keyboardScope());
    }
    boolean dismissKeyboard(){if(keyboard==null)return false;keyboard.dismiss();return true;}
    void resumeKeyboard(){suspended=false;autoAttempted=false;overlay.post(this::maybeOpenKeyboard);}
    void onFocusRegained(){if(!suspended)overlay.post(this::maybeOpenKeyboard);}
    void suspend(){suspended=true;dismissKeyboard();releaseAll();restoreHiddenControls();editor.finish(false);closeDrawer();}
    void releaseInput(){releaseAll();}
    void dispose(){suspended=true;dismissKeyboard();releaseAll();restoreHiddenControls();editor.stopGamepad();}
    boolean gamepadKey(KeyEvent event){return keyboard==null&&editor.gamepadKey(event,hiddenControlsCover==null&&drawerScroll.getVisibility()!=View.VISIBLE);}
    boolean gamepadMotion(MotionEvent event){return keyboard==null&&editor.gamepadMotion(event,hiddenControlsCover==null&&drawerScroll.getVisibility()!=View.VISIBLE);}
    private int dp(int n){return Math.round(n*activity.getResources().getDisplayMetrics().density);}
    private LinearLayout row(){LinearLayout r=new LinearLayout(activity);r.setGravity(Gravity.CENTER);return r;}
    private LinearLayout col(){LinearLayout l=new LinearLayout(activity);l.setOrientation(LinearLayout.VERTICAL);l.setGravity(Gravity.CENTER_HORIZONTAL);return l;}
    private RelativeLayout.LayoutParams position(int w,int h,int... rules){
        RelativeLayout.LayoutParams p=new RelativeLayout.LayoutParams(w,h);
        for(int rule:rules)p.addRule(rule);return p;
    }
    private ImageButton icon(String label,String name){
        ImageButton b=new ImageButton(activity);b.setContentDescription("Forja "+label);
        b.setBackgroundColor(Color.TRANSPARENT);b.setPadding(0,0,0,0);
        b.setScaleType(ImageView.ScaleType.FIT_CENTER);
        try(InputStream in=activity.getAssets().open("forja-rpg-buttons/"+name)){
            Bitmap bitmap=BitmapFactory.decodeStream(in);
            if(bitmap==null)throw new IOException("Invalid button "+name);
            b.setImageBitmap(bitmap);
        }catch(IOException e){throw new IllegalStateException("Missing original Forja image: "+name,e);}
        return b;
    }
    private void releaseAll(){editor.resetJoystick();editor.clearGamepad();input.releaseAll();}
    private ImageButton key(String label,String image,int code){
        ImageButton b=icon(label,image);
        bindKey(b,image,code);return b;
    }
    private void bindKey(ImageButton b,String image,int code){
        final String source="rgss-touch:"+image;
        final int[] pointer={-1};
        b.setOnTouchListener((v,e)->{
            int action=e.getActionMasked(),index=e.getActionIndex();
            if(action==MotionEvent.ACTION_DOWN){
                pointer[0]=e.getPointerId(index);input.replace(source,code);
            }else if(action==MotionEvent.ACTION_CANCEL||
                ((action==MotionEvent.ACTION_UP||action==MotionEvent.ACTION_POINTER_UP)&&e.getPointerId(index)==pointer[0])){
                input.release(source);pointer[0]=-1;
                if(action!=MotionEvent.ACTION_CANCEL)v.performClick();
            }
            return true;
        });
        b.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener(){
            public void onViewAttachedToWindow(View v){}
            public void onViewDetachedFromWindow(View v){input.release(source);pointer[0]=-1;}
        });
    }
    private void addExtraCommand(String id,String label,String path,int code,int edge){
        Bitmap art=editor.buttonImage(path);if(art==null)return;
        ImageButton b=new ImageButton(activity);b.setContentDescription(label);b.setBackgroundColor(Color.TRANSPARENT);b.setPadding(0,0,0,0);b.setScaleType(ImageView.ScaleType.FIT_CENTER);b.setImageBitmap(art);
        bindKey(b,id,code);addControl(id,label,b,36,30,true,edge,9);
    }
    private void add(LinearLayout l,View v,int w,int h){l.addView(v,new LinearLayout.LayoutParams(dp(w),dp(h)));}
    private void item(String label,Runnable click){item(label,0,click);}
    private void item(String label,int icon,Runnable click){
        drawer.addView(com.mxlfall.forja.ForjaVisual.menuButton(activity,label,true,click),new LinearLayout.LayoutParams(-1,-2));
    }
    private SurfaceView findSurface(View v){
        if(v instanceof SurfaceView)return (SurfaceView)v;
        if(v instanceof ViewGroup){
            ViewGroup group=(ViewGroup)v;
            for(int i=0;i<group.getChildCount();i++){
                SurfaceView found=findSurface(group.getChildAt(i));if(found!=null)return found;
            }
        }
        return null;
    }
    private void capture(){
        if(Build.VERSION.SDK_INT<24){Toast.makeText(activity,"Captura requer Android 7+",Toast.LENGTH_SHORT).show();return;}
        SurfaceView s=findSurface(activity.findViewById(android.R.id.content));
        if(s==null||s.getWidth()<1||s.getHeight()<1)return;
        Bitmap bitmap=Bitmap.createBitmap(s.getWidth(),s.getHeight(),Bitmap.Config.ARGB_8888);
        try{
            PixelCopy.request(s,bitmap,result->{
                try{
                    if(result!=PixelCopy.SUCCESS)throw new IOException("PixelCopy: "+result);
                    File dir=new File(activity.getFilesDir(),"forja-smoke-captures");
                    boolean isTest=true;
                    int generation=activity.getIntent().getIntExtra(MainActivity.EXTRA_RGSS,0);
                    try{
                        java.lang.reflect.Method folder=activity.getClass().getDeclaredMethod("captureFolder");
                        folder.setAccessible(true);dir=(File)folder.invoke(activity);
                        java.lang.reflect.Method fixture=activity.getClass().getDeclaredMethod("isFixture");fixture.setAccessible(true);isTest=(Boolean)fixture.invoke(activity);
                        java.lang.reflect.Method gen=activity.getClass().getDeclaredMethod("generation");gen.setAccessible(true);generation=(Integer)gen.invoke(activity);
                    }catch(NoSuchMethodException ignored){}catch(ReflectiveOperationException e){throw new IOException(e);}
                    if(!dir.isDirectory()&&!dir.mkdirs())throw new IOException("Capture directory");
                    File dest=new File(dir,isTest?"rgss"+generation+".png":new java.text.SimpleDateFormat("yyyyMMdd-HHmmss",Locale.ROOT).format(new Date())+"-"+UUID.randomUUID().toString().substring(0,8)+".png");
                    try(FileOutputStream out=new FileOutputStream(dest)){
                        if(!bitmap.compress(Bitmap.CompressFormat.PNG,100,out))throw new IOException("PNG encode");
                    }
                    Toast.makeText(activity,isTest?"Captura de teste salva":"Captura salva em .Forja/- Capturas de Tela",Toast.LENGTH_SHORT).show();
                }catch(IOException e){android.util.Log.e("ForjaRGSS","Capture failed",e);}
                finally{bitmap.recycle();}
            },new Handler(Looper.getMainLooper()));
        }catch(Exception e){bitmap.recycle();android.util.Log.e("ForjaRGSS","PixelCopy failed",e);}
    }
    ForjaRpgSharedControls(MainActivity a,RelativeLayout parent){
        activity=a;loadControlSettings();overlay=new RelativeLayout(a);
        overlay.setMotionEventSplittingEnabled(true);
        parent.addView(overlay,new RelativeLayout.LayoutParams(-1,-1));
        String system=a.generation()==1?"RPG Maker XP":a.generation()==2?"RPG Maker VX":"RPG Maker VX Ace";
        String identity=a.getIntent().getStringExtra("forja_rgss_uri");
        editor=new ForjaEngineOverlay(a,system,identity==null?"rgss":identity,this::refreshVisibility);
        overlay.addView(editor,new RelativeLayout.LayoutParams(-1,-1));
        View[] arrows={
            addControl("up","Cima",key("Cima","up.png",KeyEvent.KEYCODE_DPAD_UP),29,29,false,38,67),
            addControl("left","Esquerda",key("Esquerda","left.png",KeyEvent.KEYCODE_DPAD_LEFT),29,29,false,9,38),
            addControl("right","Direita",key("Direita","right.png",KeyEvent.KEYCODE_DPAD_RIGHT),29,29,false,67,38),
            addControl("down","Baixo",key("Baixo","down.png",KeyEvent.KEYCODE_DPAD_DOWN),29,29,false,38,9)
        };
        editor.addJoystick(input,KeyEvent.KEYCODE_DPAD_LEFT,KeyEvent.KEYCODE_DPAD_UP,KeyEvent.KEYCODE_DPAD_RIGHT,KeyEvent.KEYCODE_DPAD_DOWN,arrows,controlSize,controlOpacity);
        editor.addGamepad(input,com.mxlfall.forja.ForjaProfileRules.classicRpgKeys());
        addControl("ok","OK",key("OK","ok.png",KeyEvent.KEYCODE_ENTER),29,29,false,101,38);
        addControl("advance","Tecla Z",key("Tecla Z","advance.png",KeyEvent.KEYCODE_Z),54,24,true,9,81);
        addExtraCommand("dash","Ação Shift","12_pc/shift.png",KeyEvent.KEYCODE_SHIFT_LEFT,75);
        addExtraCommand("pageup","Anterior • Q","12_pc/letra_q.png",KeyEvent.KEYCODE_Q,120);
        addExtraCommand("pagedown","Próximo • W","12_pc/letra_w.png",KeyEvent.KEYCODE_W,165);
        addControl("back","Voltar",key("Voltar","back.png",KeyEvent.KEYCODE_ESCAPE),54,24,true,9,57);
        addControl("menu","Menu",key("Menu","menu.png",KeyEvent.KEYCODE_X),54,24,true,9,33);
        ImageButton hide=icon("Ocultar","hide.png");
        addControl("hide","Ocultar",hide,54,24,true,9,9);
        hide.setOnClickListener(v->hideControlsTemporarily());
        ImageButton camera=icon("Captura","capture.png"),menu=icon("Abrir painel","forja-oval.png");
        menuToggle=menu;registerSkin("capture","Captura",camera);registerSkin("forja","Forja",menu);
        editor.addLauncher("capture","Captura",camera,66,29,-33,4);
        editor.addLauncher("forja","Forja",menu,66,29,33,4);
        drawer=col();drawer.setPadding(dp(6),dp(6),dp(6),dp(6));
        menuShade=com.mxlfall.forja.ForjaVisual.modalShade(a);overlay.addView(menuShade,new RelativeLayout.LayoutParams(-1,-1));
        drawerScroll=new ScrollView(a);drawerScroll.setBackgroundColor(0xf5222222);drawerScroll.setFillViewport(true);drawerScroll.addView(drawer,new ScrollView.LayoutParams(-1,-2));
        overlay.addView(drawerScroll,position(dp(220),-1,RelativeLayout.ALIGN_PARENT_RIGHT,RelativeLayout.ALIGN_PARENT_TOP));
        drawerScroll.setVisibility(View.GONE);
        renderHome();
        menu.setOnClickListener(v->{restoreHiddenControls();dismissKeyboard();releaseAll();if(drawerScroll.getVisibility()==View.VISIBLE)closeDrawer();else{renderHome();drawerScroll.setVisibility(View.VISIBLE);refreshVisibility();}});
        camera.setOnClickListener(v->{closeDrawer();capture();});
        editor.setLauncherActions(menu,camera);
        addToolShortcuts();
        editor.enableHeldCombos(input,com.mxlfall.forja.ForjaProfileRules.classicRpgKeys());
        editor.bringToFront();
        overlay.setOnApplyWindowInsetsListener((v,insets)->{
            editor.insets(insets.getSystemWindowInsetLeft(),insets.getSystemWindowInsetTop(),insets.getSystemWindowInsetRight(),insets.getSystemWindowInsetBottom());
            return insets;
        });
        refreshVisibility();editor.refreshProfiles();
    }
    private ImageButton toolButton(String id,String label,String path,int index){
        // Only use verified artwork. Missing art must never prevent the game from opening.
        Bitmap original=editor.buttonImage(path);
        if(original==null)return null;
        ImageButton button=new ImageButton(activity);
        button.setContentDescription(label);button.setBackgroundColor(Color.TRANSPARENT);
        button.setPadding(0,0,0,0);button.setScaleType(ImageView.ScaleType.FIT_CENTER);button.setImageBitmap(original);
        if("controls_show".equals(id)){controlsToggle=button;editor.addLauncher(id,label,button,46,24,-108,5);}
        else editor.addControl(id,label,button,46,24,true,75+(index%3)*48,12+(index/3)*28);
        registerSkin(id,label,button);button.setOnClickListener(v->runTool(id));return button;
    }
    private void addToolShortcuts(){
        ImageButton save=toolButton("quick_save","Copiar saves para slot rápido","03_comandos/salvamento_rapido.png",0);
        ImageButton load=toolButton("quick_load","Recuperar cópia rápida","03_comandos/carregamento_rapido.png",1);
        editor.setQuickActions(save,load);
        String[] ids=com.mxlfall.forja.ForjaProfileRules.OPTIONAL_TOOLS;
        String[] labels=com.mxlfall.forja.ForjaProfileRules.OPTIONAL_TOOL_LABELS;
        String[] art=com.mxlfall.forja.ForjaProfileRules.OPTIONAL_TOOL_ART;
        for(int i=0;i<ids.length;i++){
            if(com.mxlfall.forja.ForjaProfileRules.legacyTool(ids[i]))continue;
            ImageButton button=toolButton(ids[i],labels[i],art[i],i+2);
            if(button!=null)editor.setToolAction(ids[i],button);
        }
    }
    private void runTool(String id){
        if(suspended||keyboard!=null||editor.editing()||!activity.hasWindowFocus()||drawerScroll.getVisibility()==View.VISIBLE)return;
        if(hiddenControlsCover!=null){
            if("controls_show".equals(id))restoreHiddenControls();
            return;
        }
        releaseAll();
        switch(id){
            case "quick_save":case "quick_load":openSlotPanel(id);break;
            case "slots":openSlotPanel("");break;
            case "settings":drawerScroll.setVisibility(View.VISIBLE);renderSettings();refreshVisibility();break;
            case "controls_show":controlVisible=!controlVisible;refreshVisibility();break;
            case "keyboard":showKeyboard(false);break;
            case "quit":drawerScroll.setVisibility(View.VISIBLE);confirmQuit();refreshVisibility();break;
        }
    }
    private void openSlotPanel(String action){
        closePanel();drawerPage="slots";setSlotDrawerWidth(true);drawerScroll.setVisibility(View.VISIBLE);refreshVisibility();
        try{
            if(action.isEmpty())panelClose=activity.showForjaSlots(drawer,overlay,this::renderHome);
            else panelClose=activity.showForjaQuickSlot(drawer,overlay,this::closeDrawer,action);
        }catch(Exception e){closeDrawer();Toast.makeText(activity,"Slots indisponíveis nesta sessão.",Toast.LENGTH_SHORT).show();}
    }
    private void confirmQuit(){
        drawerPage="quit";closePanel();drawer.removeAllViews();item("Encerrar o jogo? Salve primeiro.",()->{});
        item("Confirmar",()->MainActivity.nativeRequestQuit());item("Cancelar",()->renderHome());
    }
    private void setSlotDrawerWidth(boolean wide){
        if(drawerScroll==null)return;
        android.view.ViewGroup.LayoutParams lp=drawerScroll.getLayoutParams();
        int width=overlay.getWidth()>0?overlay.getWidth():activity.getResources().getDisplayMetrics().widthPixels;
        int height=overlay.getHeight()>0?overlay.getHeight():activity.getResources().getDisplayMetrics().heightPixels;
        boolean home="home".equals(drawerPage)&&!wide;RelativeLayout.LayoutParams centered=new RelativeLayout.LayoutParams(com.mxlfall.forja.ForjaVisual.menuWidth(activity,width,home),com.mxlfall.forja.ForjaVisual.menuHeight(activity,height,home));centered.addRule(RelativeLayout.CENTER_IN_PARENT);drawerScroll.setLayoutParams(centered);drawerScroll.setBackground(com.mxlfall.forja.ForjaVisual.surface(activity,0xff2c2c2c,3,0xff554b35));
    }
    private void closePanel(){if(panelClose!=null){panelClose.run();panelClose=null;}drawer.setPadding(dp(6),dp(4),dp(6),dp(4));setSlotDrawerWidth(false);}
    private void closeDrawer(){closePanel();drawerPage="home";drawerScroll.setVisibility(View.GONE);refreshVisibility();}
    boolean backDrawer(){
        if(drawerScroll.getVisibility()!=View.VISIBLE)return false;
        if("controls".equals(drawerPage)){renderGameSettings();return true;}
        if("game".equals(drawerPage)||"console".equals(drawerPage)||"quit".equals(drawerPage)){renderHome();return true;}
        if(panelClose!=null){renderHome();return true;}
        closeDrawer();return true;
    }
    private void renderSettings(){
        drawerPage="console";closePanel();drawer.removeAllViews();
        item("Desempenho • XP/VX/Ace",android.R.drawable.ic_menu_preferences,()->{closeDrawer();com.mxlfall.forja.RpgClassicPerformance.editGeneral(activity);});
        item("Padrão dos controles • sistema",android.R.drawable.ic_menu_manage,()->{closeDrawer();editor.showControlDefaults(false);});
        item("Padrão geral dos controles",android.R.drawable.ic_menu_manage,()->{closeDrawer();editor.showControlDefaults(true);});
        item("Perfis de controle",android.R.drawable.ic_menu_agenda,()->{closeDrawer();editor.showProfiles();});
        item("Voltar",android.R.drawable.ic_media_previous,()->renderHome());drawerScroll.scrollTo(0,0);
    }
    private void renderGameSettings(){
        drawerPage="game";closePanel();drawer.removeAllViews();
        item("Controles  ›",android.R.drawable.ic_menu_manage,()->renderControls());
        item("Desempenho",android.R.drawable.ic_menu_preferences,()->{closeDrawer();com.mxlfall.forja.RpgClassicPerformance.editGame(activity,activity.getIntent().getStringExtra("forja_rgss_title"),activity.getIntent().getStringExtra("forja_rgss_uri"));});
        item("Voltar",android.R.drawable.ic_media_previous,()->renderHome());
        drawerScroll.scrollTo(0,0);
    }
    private void renderControls(){
        drawerPage="controls";closePanel();drawer.removeAllViews();
        item("Ocultar / mostrar controles",android.R.drawable.ic_menu_view,()->{
            releaseAll();controlVisible=!controlVisible;closeDrawer();
        });
        item("Editar layout dos controles",android.R.drawable.ic_menu_crop,()->{releaseAll();closeDrawer();editor.edit();});
        item("Mostrar / remover botões",android.R.drawable.ic_menu_view,()->{releaseAll();closeDrawer();editor.showButtonVisibility();});
        item("Mapear botões virtuais",android.R.drawable.ic_menu_manage,()->{releaseAll();closeDrawer();editor.showTouchCombos();});
        item("Direcionais / joystick",android.R.drawable.ic_menu_directions,()->{releaseAll();closeDrawer();editor.showJoystickOptions();});
        item("Aparência dos botões",android.R.drawable.ic_menu_gallery,()->{releaseAll();closeDrawer();editor.showSkins();});
        item("Mapear controle físico",android.R.drawable.ic_menu_manage,()->{releaseAll();closeDrawer();editor.showGamepadMapping();});
        item("Teclado do jogo",android.R.drawable.ic_menu_edit,()->{releaseAll();closeDrawer();editor.showKeyboardSettings();});
        item("Perfis de controle",android.R.drawable.ic_menu_agenda,()->{releaseAll();closeDrawer();editor.showProfiles();});
        item("Voltar",android.R.drawable.ic_media_previous,()->renderGameSettings());
        drawerScroll.scrollTo(0,0);
    }
    private void renderHome(){
        drawerPage="home";closePanel();drawer.removeAllViews();
        com.mxlfall.forja.ForjaVisual.gameMenu(drawer,com.mxlfall.forja.ForjaVisual.MENU_LABELS,com.mxlfall.forja.ForjaVisual.MENU_ICONS,new Runnable[]{this::closeDrawer,()->openSlotPanel(""),null,this::hideControlsTemporarily,()->{closeDrawer();capture();},null,this::renderGameSettings,this::renderSettings,()->{closeDrawer();com.mxlfall.forja.RpgClassicPerformance.editGeneral(activity);},()->{closeDrawer();showKeyboard(false);},null,this::confirmQuit},this::closeDrawer);
        drawerScroll.scrollTo(0,0);
    }
}

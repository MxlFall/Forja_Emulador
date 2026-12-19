package org.renpy.android;

import android.app.Activity;
import android.graphics.*;
import android.view.*;
import android.widget.*;
import java.io.*;
import java.util.*;
import org.json.*;
import com.mxlfall.forja.ForjaEngineOverlay;
import com.mxlfall.forja.ForjaInputState;
import com.mxlfall.forja.ForjaVisual;
import com.mxlfall.forja.ForjaProfileRules;

/** Android window coordinates, independent of the Ren'Py virtual scene. */
public final class ForjaEdgeControls extends RelativeLayout {
    private final Activity host;
    private final File bridge, artwork;
    private final ForjaEngineOverlay controlEditor;
    private final ScrollView drawer;
    private final View menuShade;
    private final LinearLayout menu;
    private final ArrayList<IconButton> arrows=new ArrayList<>();
    private final ArrayList<IconButton> functions=new ArrayList<>();
    private final IconButton ok, camera, forge;
    private boolean visible, opened=false, ready=false, interfaceHidden=false;
    private String mode="";
    private String menuPage="";
    private int virtualW=0,virtualH=0,side=0;
    private long sequence=0;
    private long lastState=-1,lastToggleState=-1;
    private boolean skipping;
    private JSONObject state=new JSONObject();
    private String renderedSlots="";
    private ForjaCompactKeyboard keyboard;
    private boolean automaticKeyboard,autoAttempted,engineInputActive;
    private long lastInputState=-1;
    private String lastKeyboardMode="android";
    private boolean slotPanelBusy=false;
    private boolean gamepadBlocked=true;
    private final Runnable tick=new Runnable(){
        @Override public void run(){
            if(!isAttachedToWindow())return;
            File file=new File(bridge,"state.json");
            long modified=file.lastModified();
            if(modified!=0&&modified!=lastState){
                try(BufferedReader reader=new BufferedReader(new FileReader(file))){
                    String line=reader.readLine();
                    if(line!=null&&line.length()<8192){
                        state=new JSONObject(line);lastState=modified;
                        virtualW=state.optInt("width",0);virtualH=state.optInt("height",0);
                        ready=true;interfaceHidden=state.optBoolean("interfaceHidden");updateSize(getWidth(),getHeight());updateVisibility();
                        if(opened&&!mode.isEmpty()&&!slotPanelBusy&&!slotSignature().equals(renderedSlots))renderMenu();
                    }
                }catch(Exception ignored){}
            }
            pollToggleState();
            pollAutomaticKeyboard();
            postDelayed(this,400);
        }
    };
    private int dp(float x){return Math.round(x*getResources().getDisplayMetrics().density);}
    private LinearLayout column(){LinearLayout l=new LinearLayout(host);l.setOrientation(LinearLayout.VERTICAL);l.setGravity(Gravity.CENTER_HORIZONTAL);return l;}
    private LinearLayout row(){LinearLayout l=new LinearLayout(host);l.setGravity(Gravity.CENTER);return l;}
    private LayoutParams at(int w,int h,int... rules){LayoutParams p=new LayoutParams(w,h);for(int rule:rules)p.addRule(rule);return p;}
    public ForjaEdgeControls(Activity activity,File commands,String images,boolean show){
        super(activity);host=activity;bridge=commands;artwork=images==null||images.isEmpty()?null:new File(images);
        visible=show;setClipChildren(false);setClipToPadding(false);
        String identity=host.getIntent().getStringExtra("forja_source_uri");
        if(identity==null||identity.isEmpty()){
            String save=host.getIntent().getStringExtra("forja_save_dir");
            File folder=save==null?commands:new File(save);
            if("RenPy7".equals(folder.getName())&&folder.getParentFile()!=null)folder=folder.getParentFile();
            identity=folder.getAbsolutePath();
        }
        controlEditor=new ForjaEngineOverlay(host,"Visual Novel",identity,()->updateVisibility());
        addView(controlEditor,at(-1,-1));
        arrows.add(new IconButton("↑","cursores_1/cima.png",false,"up"));
        arrows.add(new IconButton("←","cursores_1/esquerda.png",false,"left"));
        arrows.add(new IconButton("→","cursores_1/direita.png",false,"right"));
        arrows.add(new IconButton("↓","cursores_1/baixo.png",false,"down"));
        controlEditor.addControl("up","Cima",arrows.get(0),29,29,false,38,67);
        controlEditor.addControl("left","Esquerda",arrows.get(1),29,29,false,9,38);
        controlEditor.addControl("right","Direita",arrows.get(2),29,29,false,67,38);
        controlEditor.addControl("down","Baixo",arrows.get(3),29,29,false,38,9);
        // Ren'Py's existing bridge queues discrete navigation events, not held keys.
        ForjaInputState navigation=new ForjaInputState((code,down)->{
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
        });
        controlEditor.addJoystick(navigation,KeyEvent.KEYCODE_DPAD_LEFT,KeyEvent.KEYCODE_DPAD_UP,
            KeyEvent.KEYCODE_DPAD_RIGHT,KeyEvent.KEYCODE_DPAD_DOWN,arrows.toArray(new View[0]),100,100);
        controlEditor.addGamepad(navigation,new int[]{KeyEvent.KEYCODE_ENTER,KeyEvent.KEYCODE_ESCAPE,KeyEvent.KEYCODE_Z,KeyEvent.KEYCODE_X,
            KeyEvent.KEYCODE_DPAD_LEFT,KeyEvent.KEYCODE_DPAD_UP,KeyEvent.KEYCODE_DPAD_RIGHT,KeyEvent.KEYCODE_DPAD_DOWN});
        ok=new IconButton("OK","03_acao/ok.png",false,"ok");
        controlEditor.addControl("ok","OK",ok,29,29,false,101,38);
        functions.add(new IconButton("Avançar","02_funcoes/avancar.png",true,"advance"));
        functions.add(new IconButton("Voltar","02_funcoes/voltar.png",true,"back"));
        functions.add(new IconButton("Menu","02_funcoes/menu.png",true,"menu"));
        functions.add(new IconButton("Ocultar","02_funcoes/ocultar.png",true,null));
        functions.get(3).setOnClickListener(v->{closeKeyboard();opened=false;mode="";send("hide_interface");});
        String[] ids={"advance","back","menu","hide"};
        String[] labels={"Avançar","Voltar","Menu","Ocultar"};
        for(int i=0;i<functions.size();i++)controlEditor.addControl(ids[i],labels[i],functions.get(i),54,24,true,9,81-24*i);
        camera=new IconButton("Captura de tela","02_funcoes/captura_de_tela.png",true,"capture");
        forge=new IconButton("Forja","11_forja/forja.png",true,null);
        forge.setOnClickListener(v->{closeKeyboard();slotPanelBusy=false;opened=!opened;mode="";menuPage="";renderMenu();updateVisibility();});
        for(int i=0;i<arrows.size();i++){
            IconButton button=arrows.get(i);
            String[] directionIds={"up","left","right","down"},directionLabels={"Cima","Esquerda","Direita","Baixo"};
            controlEditor.registerSkin(directionIds[i],directionLabels[i],button,button::setSkin);
        }
        controlEditor.registerSkin("ok","OK",ok,ok::setSkin);
        for(int i=0;i<functions.size();i++){
            final IconButton button=functions.get(i);
            if("advance".equals(ids[i]))controlEditor.registerSkin("advance",labels[i],button,(image,gold)->{
                boolean active=controlEditor.isAction("advance","advance")&&skipping;
                if(controlEditor.isAction("advance","advance"))button.setContentDescription(active?"Parar avanço rápido":"Avanço rápido");
                else button.setContentDescription("Avançar • comando personalizado");
                button.setSelected(active);
                button.setSkin(image!=null?image:active?controlEditor.buttonImage("13_vn_rpgm/parar_de_pular_dialogos.png"):null,gold);
            });
            else controlEditor.registerSkin(ids[i],labels[i],button,button::setSkin);
        }
        controlEditor.registerSkin("capture","Captura",camera,camera::setSkin);
        controlEditor.registerSkin("forja","Forja",forge,(image,gold)->{
            forge.setContentDescription(ForjaProfileRules.menuToggleLabel(opened));
            forge.setSelected(opened);
            forge.setSkin(image!=null?image:opened?controlEditor.buttonImage("03_comandos/fechar_menu.png"):null,gold);
        });
        controlEditor.addLauncher("capture","Captura",camera,54,24,-27,9);
        controlEditor.addLauncher("forja","Forja",forge,54,24,27,9);
        controlEditor.setLauncherActions(forge,camera);
        IconButton quickSave=new IconButton("Salvar rápido","03_comandos/salvamento_rapido.png",true,null);
        IconButton quickLoad=new IconButton("Carregar rápido","03_comandos/carregamento_rapido.png",true,null);
        controlEditor.addControl("quick_save","Salvar rápido",quickSave,54,24,true,75,9);
        controlEditor.addControl("quick_load","Carregar rápido",quickLoad,54,24,true,75,33);
        controlEditor.registerSkin("quick_save","Salvar rápido",quickSave,(image,gold)->quickSave.setSkin(image!=null?image:controlEditor.buttonImage("03_comandos/salvamento_rapido.png"),gold));
        controlEditor.registerSkin("quick_load","Carregar rápido",quickLoad,(image,gold)->quickLoad.setSkin(image!=null?image:controlEditor.buttonImage("03_comandos/carregamento_rapido.png"),gold));
        quickSave.setOnClickListener(x->{if(quickAvailable()){releaseInput();send("quick_save");}});
        quickLoad.setOnClickListener(x->quickLoad());
        controlEditor.setQuickActions(quickSave,quickLoad);
        addToolShortcuts();
        controlEditor.enableDiscreteBindings(command->{
            if(!quickAvailable()||!visible)return;
            if("confirm".equals(command))send("ok");
            else if("cancel".equals(command))send("back");
            else send(command);
        });
        menu=column();menu.setGravity(Gravity.TOP);menu.setPadding(dp(8),dp(6),dp(8),dp(8));
        menuShade=ForjaVisual.modalShade(host);addView(menuShade,at(-1,-1));
        drawer=new ScrollView(host);drawer.setFillViewport(false);drawer.setBackgroundColor(0xf5222222);
        drawer.addView(menu,new ScrollView.LayoutParams(-1,-2));drawer.setClickable(true);
        addView(drawer,at(dp(245),-1,ALIGN_PARENT_RIGHT,ALIGN_PARENT_TOP));
        controlEditor.bringToFront();
        setOnApplyWindowInsetsListener((v,insets)->{updateSize(getWidth(),getHeight());return insets;});
        updateVisibility();
    }
    @Override protected void onAttachedToWindow(){super.onAttachedToWindow();controlEditor.refreshProfiles();post(tick);}
    @Override protected void onDetachedFromWindow(){removeCallbacks(tick);releaseInput();super.onDetachedFromWindow();}
    @Override public void onWindowFocusChanged(boolean focused){
        super.onWindowFocusChanged(focused);if(!focused)releaseInput();
    }
    public void releaseInput(){if(controlEditor!=null){controlEditor.resetJoystick();controlEditor.clearGamepad();}}
    public boolean gamepadKey(KeyEvent event){return ready&&!interfaceHidden&&keyboard==null&&!controlEditor.editing()&&hasWindowFocus()&&controlEditor.gamepadKey(event,!gamepadBlocked);}
    public boolean gamepadMotion(MotionEvent event){return !gamepadBlocked&&hasWindowFocus()&&controlEditor.gamepadMotion(event);}
    @Override protected void onSizeChanged(int w,int h,int ow,int oh){super.onSizeChanged(w,h,ow,oh);updateSize(w,h);}
    private void dimensions(View view,int w,int h){
        view.setLayoutParams(new LinearLayout.LayoutParams(w,h));
    }
    private void updateSize(int w,int h){
        if(w<=0||h<=0)return;
        int margin=dp(9);
        WindowInsets insets=getRootWindowInsets();
        int safeLeft=insets==null?0:insets.getSystemWindowInsetLeft(), safeRight=insets==null?0:insets.getSystemWindowInsetRight();
        int safeTop=insets==null?0:insets.getSystemWindowInsetTop(), safeBottom=insets==null?0:insets.getSystemWindowInsetBottom();
        side=virtualW>0&&virtualH>0?Math.max(0,(w-(int)Math.round((double)h*virtualW/virtualH))/2):0;
        controlEditor.insets(safeLeft,safeTop,safeRight,safeBottom);
        LayoutParams lp;
        int availableW=Math.max(1,w-safeLeft-safeRight),availableH=Math.max(1,h-safeTop-safeBottom);boolean home=mode.isEmpty()&&menuPage.isEmpty();
        int drawerWidth=ForjaVisual.menuWidth(host,availableW,home);int drawerHeight=ForjaVisual.menuHeight(host,availableH,home);
        lp=at(drawerWidth,drawerHeight,CENTER_IN_PARENT);lp.setMargins(safeLeft,safeTop,safeRight,safeBottom);drawer.setLayoutParams(lp);drawer.setBackground(ForjaVisual.surface(host,0xff2c2c2c,3,0xff554b35));
    }
    private void updateVisibility(){
        if(interfaceHidden&&controlEditor.editing())controlEditor.finish(false);
        boolean editing=controlEditor.editing();
        boolean blocked=!ready||interfaceHidden||opened||keyboard!=null||editing;
        if(blocked&&!gamepadBlocked)releaseInput();
        gamepadBlocked=blocked;
        controlEditor.setLaunchersVisible(ready&&!interfaceHidden);
        controlEditor.setControlsVisible(ready&&!interfaceHidden&&visible&&!opened&&keyboard==null);
        controlEditor.setMenuOpen(opened);
        if(forge.isSelected()!=opened)controlEditor.refreshSkin("forja");
        if(toggleButton!=null&&toggleButton.isSelected()!=visible)controlEditor.refreshSkin("controls_show");
        if(soundToggle!=null&&soundToggle.isSelected()!=state.optBoolean("muted"))controlEditor.refreshSkin("sound");
        drawer.setVisibility(ready&&!interfaceHidden&&opened&&!editing?VISIBLE:GONE);ForjaVisual.showModal(menuShade,drawer,drawer.getVisibility()==VISIBLE);
        if(opened&&!editing)controlEditor.bringToFront();
    }
    private IconButton toggleButton,soundToggle;
    private void pollToggleState(){
        File file=new File(bridge,"toggle-state.json");
        long modified=file.lastModified();
        if(modified==0||modified==lastToggleState)return;
        try(BufferedReader reader=new BufferedReader(new FileReader(file))){
            String line=reader.readLine();
            if(line==null||line.length()>1024)return;
            boolean next=new JSONObject(line).optBoolean("skipping");
            lastToggleState=modified;
            if(next!=skipping){skipping=next;controlEditor.refreshSkin("advance");}
        }catch(Exception ignored){}
    }
    private void send(String command){
        if(!ready)return;
        try{
            File[] waiting=bridge.listFiles((d,n)->n.endsWith(".cmd"));
            if(waiting==null||waiting.length>=24){if(command.startsWith("save:")||command.startsWith("load:")||command.equals("quick_save")||command.equals("slots"))Toast.makeText(host,"Motor ocupado. Tente novamente.",Toast.LENGTH_LONG).show();return;}
            String name=String.format(Locale.ROOT,"%020d-%08d",System.currentTimeMillis(),sequence++);
            File tmp=new File(bridge,name+".tmp"),dest=new File(bridge,name+".cmd");
            try(FileOutputStream out=new FileOutputStream(tmp)){out.write(command.getBytes("US-ASCII"));}
            if(!tmp.renameTo(dest)){tmp.delete();throw new IOException("Falha ao enviar comando");}
        }catch(IOException e){Toast.makeText(host,"Controle indisponível",Toast.LENGTH_SHORT).show();}
    }
    private void addToolShortcuts(){
        String[] ids=com.mxlfall.forja.ForjaProfileRules.OPTIONAL_TOOLS;
        String[] labels=com.mxlfall.forja.ForjaProfileRules.OPTIONAL_TOOL_LABELS;
        String[] art=com.mxlfall.forja.ForjaProfileRules.OPTIONAL_TOOL_ART;
        for(int i=0;i<ids.length;i++){
            final String id=ids[i],path=art[i];
            if(ForjaProfileRules.legacyTool(id))continue;
            IconButton button=new IconButton(labels[i],path,true,null);
            // The display toggles must remain accessible even when gameplay
            // controls are hidden. Every additional tool is off by default.
            if("controls_show".equals(id)){toggleButton=button;controlEditor.addLauncher(id,labels[i],button,46,24,-100,9);}
            else controlEditor.addControl(id,labels[i],button,46,24,true,75+(i%2)*50,60+(i/2)*25);
            if("sound".equals(id))soundToggle=button;
            controlEditor.registerSkin(id,labels[i],button,(image,gold)->{
                String activePath=path;
                if("controls_show".equals(id)){
                    button.setContentDescription(ForjaProfileRules.controlToggleLabel(visible));
                    button.setSelected(visible);activePath=ForjaProfileRules.controlToggleArt(visible);
                }else if("sound".equals(id)){
                    boolean muted=state.optBoolean("muted");button.setSelected(muted);button.setContentDescription(muted?"Ativar som":"Silenciar");
                    activePath=muted?"03_comandos/reativar_audio.png":"03_comandos/silenciar.png";
                }
                button.setSkin(image!=null?image:controlEditor.buttonImage(activePath),gold);
            });
            button.setOnClickListener(x->runTool(id));
            controlEditor.setToolAction(id,button);
        }
    }
    private void runTool(String id){
        if(!quickAvailable())return;
        releaseInput();
        switch(id){
            case "settings":opened=true;menuPage="settings";mode="";renderMenu();updateVisibility();break;
            case "controls_show":visible=!visible;updateVisibility();break;
            case "slots":opened=true;mode="save";menuPage="";send("slots");renderMenu();updateVisibility();break;
            case "keyboard":gameKeyboard();break;
            case "quit":closeAndSend("quit");break;
        }
    }
    private boolean quickAvailable(){return ready&&!interfaceHidden&&!opened&&keyboard==null&&!controlEditor.editing()&&hasWindowFocus();}
    private void quickLoad(){
        if(!quickAvailable())return;
        JSONArray slots=state.optJSONArray("slots");JSONObject slot=slots==null?null:slots.optJSONObject(6);
        if(slot==null||!slot.optBoolean("occupied")){send("slots");Toast.makeText(host,"Slot rápido vazio ou ainda não verificado.",Toast.LENGTH_SHORT).show();return;}
        final String revision=slot.optString("revision","-");
        if("-".equals(revision))return;
        releaseInput();
        new android.app.AlertDialog.Builder(host).setTitle("Carregar slot rápido?")
            .setMessage("O progresso não salvo poderá ser perdido.")
            .setNegativeButton("Cancelar",null).setPositiveButton("Carregar",(d,i)->{if(ready&&!interfaceHidden&&!opened&&!controlEditor.editing())send("load:7:"+revision);}).show();
    }
    private void closeAndSend(String cmd){closeKeyboard();slotPanelBusy=false;opened=false;mode="";updateVisibility();send(cmd);}
    private void closeKeyboard(){if(keyboard!=null){ForjaCompactKeyboard old=keyboard;keyboard=null;old.dismiss();}}
    private String encoded(String s){return android.util.Base64.encodeToString(s.getBytes(java.nio.charset.StandardCharsets.UTF_8),android.util.Base64.NO_WRAP);}
    private void hideAndroidKeyboard(){android.view.inputmethod.InputMethodManager imm=(android.view.inputmethod.InputMethodManager)host.getSystemService(android.content.Context.INPUT_METHOD_SERVICE);if(imm!=null)imm.hideSoftInputFromWindow(host.getWindow().getDecorView().getWindowToken(),0);}
    private void pollAutomaticKeyboard(){
        String preference=controlEditor.keyboardMode();
        if(!preference.equals(lastKeyboardMode)){
            lastKeyboardMode=preference;autoAttempted=false;lastInputState=-1;
            if(automaticKeyboard)closeKeyboard();
        }
        if(!"auto".equals(preference)||!ready)return;
        File file=new File(bridge,"input-state.json");
        long stamp=file.lastModified();
        if(stamp!=lastInputState&&stamp!=0){
            try(BufferedReader reader=new BufferedReader(new FileReader(file))){
                String line=reader.readLine();
                if(line!=null&&line.length()<256){engineInputActive=new JSONObject(line).optBoolean("active");lastInputState=stamp;}
            }catch(Exception ignored){}
        }
        if(!engineInputActive){
            autoAttempted=false;if(automaticKeyboard)closeKeyboard();return;
        }
        if(!hasWindowFocus()||interfaceHidden||opened||controlEditor.editing())return;
        if(automaticKeyboard){hideAndroidKeyboard();return;}
        if(!autoAttempted&&keyboard==null){autoAttempted=true;gameKeyboard(true);}
    }
    private void gameKeyboard(){gameKeyboard(false);}
    private void gameKeyboard(boolean automatic){
        closeKeyboard();opened=false;mode="";slotPanelBusy=false;hideAndroidKeyboard();automaticKeyboard=automatic;
        keyboard=new ForjaCompactKeyboard(host,this,s->{
            hideAndroidKeyboard();send("text:"+encoded(s));
            if(automatic&&"\n".equals(s))closeKeyboard();
        },()->{keyboard=null;automaticKeyboard=false;updateVisibility();},controlEditor.keyboardMedium(),controlEditor.keyboardScope());
        updateVisibility();keyboard.bringToFront();bringToFront();requestLayout();invalidate();
    }
    // Modal Forja panels and the game keyboard consume blank-area touches so
    // they cannot accidentally activate an underlying save or quit action.
    @Override public boolean onTouchEvent(MotionEvent event){return opened||keyboard!=null||controlEditor.editing()||super.onTouchEvent(event);}
    private TextView title(String s){TextView t=new TextView(host);t.setText(s);t.setTextColor(0xffD7B66D);t.setTextSize(14);t.setPadding(dp(4),dp(3),dp(4),dp(3));return t;}
    private void item(String text,boolean enabled,Runnable click){item(text,0,enabled,click);}
    private void item(String text,int icon,boolean enabled,Runnable click){
        menu.addView(ForjaVisual.menuButton(host,text,enabled,click),new LinearLayout.LayoutParams(-1,-2));
    }
    private String slotSignature(){
        JSONArray slots=state.optJSONArray("slots");
        return slots==null?"":slots.toString();
    }
    private LinearLayout slotCard(int n,JSONObject s,boolean enabled,Runnable click){
        LinearLayout row=column();row.setGravity(Gravity.CENTER_HORIZONTAL);row.setPadding(dp(2),dp(4),dp(2),dp(4));
        boolean filled=s!=null&&s.optBoolean("occupied");
        ImageView thumb=new ImageView(host);thumb.setScaleType(ImageView.ScaleType.FIT_CENTER);
        ForjaVisual.slotThumb(thumb);
        if(filled&&s.optBoolean("thumb")){
            File file=new File(bridge,"slot-"+n+".png");
            if(file.isFile()&&file.length()<=1024*1024){
                BitmapFactory.Options bounds=new BitmapFactory.Options();bounds.inJustDecodeBounds=true;
                BitmapFactory.decodeFile(file.getPath(),bounds);
                if(bounds.outWidth>0&&bounds.outHeight>0&&bounds.outWidth<=4096&&bounds.outHeight<=4096){
                    BitmapFactory.Options opts=new BitmapFactory.Options();opts.inSampleSize=1;
                    while(bounds.outWidth/opts.inSampleSize>dp(120)||bounds.outHeight/opts.inSampleSize>dp(80))opts.inSampleSize*=2;
                    thumb.setImageBitmap(BitmapFactory.decodeFile(file.getPath(),opts));
                }
            }
        }
        row.addView(thumb,new LinearLayout.LayoutParams(-1,ForjaVisual.slotThumbHeight(host)));
        LinearLayout labels=column();labels.setGravity(Gravity.LEFT);labels.setPadding(dp(5),0,0,0);
        TextView name=title((n==7?"Slot rápido":"Slot "+String.format(Locale.ROOT,"%02d",n))+(n!=7&&filled&&!s.optString("name","").isEmpty()?" • "+s.optString("name"):""));
        name.setTextSize(12);name.setPadding(0,0,0,0);name.setMaxLines(2);labels.addView(name);
        TextView date=new TextView(host);date.setTextSize(11);date.setTextColor(0xffb9b4a9);date.setText(filled?s.optString("time","Salvo"):"Vazio");labels.addView(date);
        row.addView(labels,new LinearLayout.LayoutParams(-1,-2));row.setBackgroundColor(0xff232323);
        row.setEnabled(enabled);row.setAlpha(enabled?1f:.5f);row.setOnClickListener(v->{if(enabled)click.run();});
        return row;
    }
    private void confirmSlot(String action,int n,JSONObject s){
        slotPanelBusy=true;menu.removeAllViews();menu.addView(title("FORJA • Confirmar"));
        menu.addView(slotCard(n,s,false,()->{}));
        menu.addView(title(action.equals("load")?"Carregar? O progresso não salvo poderá ser perdido.":action.equals("delete")?"Excluir permanentemente este slot?":"Substituir o salvamento deste slot?"));
        item("Confirmar",true,()->{String cmd=action+":"+n+":"+s.optString("revision","-");if(action.equals("load"))closeAndSend(cmd);else sendSlot(cmd);});
        item("Cancelar",true,()->{slotPanelBusy=false;renderMenu();});
    }
    private void sendSlot(String cmd){closeKeyboard();slotPanelBusy=false;send(cmd);send("slots");renderMenu();}
    private void editSlot(int n,JSONObject s){
        slotPanelBusy=true;menu.removeAllViews();menu.addView(title("Renomear slot "+n));
        StringBuilder name=new StringBuilder(s.optString("name",""));
        TextView preview=title(name.length()==0?"Nome opcional":name.toString());menu.addView(preview);
        Runnable commit=()->{String command="rename:"+n+":"+s.optString("revision","-")+":"+encoded(name.toString().trim());sendSlot(command);};
        item("Salvar nome",true,commit);
        item("Cancelar",true,()->{closeKeyboard();slotPanelBusy=false;renderMenu();});
        closeKeyboard();
        keyboard=new ForjaCompactKeyboard(host,this,key->{
            if(key.equals("\n")){commit.run();return;}
            if(key.equals("\b")){if(name.length()>0)name.deleteCharAt(name.length()-1);}
            else if(name.length()<48)name.append(key);
            preview.setText(name.length()==0?"Nome opcional":name.toString());
        },()->keyboard=null,controlEditor.keyboardMedium(),controlEditor.keyboardScope());
    }
    private void slotExtras(int n,JSONObject s){
        slotPanelBusy=true;menu.removeAllViews();menu.addView(title("Opções do slot"));
        menu.addView(slotCard(n,s,true,()->{}));
        if(n!=7)item("Renomear",true,()->editSlot(n,s));
        item("Excluir",true,()->confirmSlot("delete",n,s));
        item("Voltar",true,()->{slotPanelBusy=false;renderMenu();});
    }
    private void renderMenu(){
        renderedSlots=slotSignature();
        updateSize(getWidth(),getHeight());
        menu.removeAllViews();menu.setPadding(dp(6),dp(4),dp(6),dp(4));
        if(!mode.isEmpty()){
            menu.addView(title("Salvar / carregar slots"));
            JSONArray slots=state.optJSONArray("slots");
            menu.addView(ForjaVisual.slotPanels(host,"Carregar",(n,saving)->{
                JSONObject s=slots==null?null:slots.optJSONObject(n-1);
                boolean filled=s!=null&&s.optBoolean("occupied");LinearLayout cell=column();ForjaVisual.styleSlotCell(cell);
                Runnable action=()->{if(s==null)return;if(saving&&n==7)sendSlot("quick_save");else if(filled)confirmSlot(saving?"save":"load",n,s);else if(saving)sendSlot("save:"+n+":"+s.optString("revision","-"));};
                LinearLayout info=slotCard(n,s,s!=null&&(saving||filled),action);info.setContentDescription((saving?"Salvar ":"Carregar ")+(n==7?"slot rápido":"slot "+n));cell.addView(info,new LinearLayout.LayoutParams(-1,-2));
                if(filled&&!saving)cell.addView(ForjaVisual.slotMore(host,n,()->slotExtras(n,s)),new LinearLayout.LayoutParams(-1,dp(24)));
                else cell.addView(new View(host),new LinearLayout.LayoutParams(-1,dp(24)));
                return cell;
            }),new LinearLayout.LayoutParams(-1,-2));
            item("Voltar",true,()->{mode="";renderMenu();});return;
        }
        if("controls".equals(menuPage)){
            menu.addView(title("Controles"));
        item(visible?"Ocultar controles":"Mostrar controles",android.R.drawable.ic_menu_view,true,()->{visible=!visible;opened=false;updateVisibility();});
        item("Editar layout dos controles",android.R.drawable.ic_menu_crop,true,()->{
            closeKeyboard();opened=false;updateVisibility();controlEditor.edit();
        });
        item("Mostrar / remover botões",android.R.drawable.ic_menu_view,true,()->{
            closeKeyboard();opened=false;updateVisibility();controlEditor.showButtonVisibility();
        });
        item("Direcionais / joystick",android.R.drawable.ic_menu_directions,true,()->{
            closeKeyboard();opened=false;updateVisibility();controlEditor.showJoystickOptions();
        });
        item("Aparência dos botões",android.R.drawable.ic_menu_gallery,true,()->{
            closeKeyboard();opened=false;updateVisibility();controlEditor.showSkins();
        });
        item("Mapear botões virtuais",android.R.drawable.ic_menu_manage,true,()->{closeKeyboard();opened=false;updateVisibility();releaseInput();controlEditor.showTouchCombos();});
        item("Mapear controle físico",android.R.drawable.ic_menu_manage,true,()->{
            closeKeyboard();opened=false;updateVisibility();releaseInput();controlEditor.showGamepadMapping();
        });
        item("Teclado do jogo",android.R.drawable.ic_menu_edit,true,()->{closeKeyboard();opened=false;updateVisibility();controlEditor.showKeyboardSettings();});
        item("Perfis de controle",android.R.drawable.ic_menu_agenda,true,()->{
            closeKeyboard();opened=false;updateVisibility();controlEditor.showProfiles();
        });
            item("Voltar",android.R.drawable.ic_media_previous,true,()->{menuPage="game_settings";renderMenu();drawer.scrollTo(0,0);});
            return;
        }
        if("settings".equals(menuPage)||"system_settings".equals(menuPage)){
            menu.addView(title("Configurações • Visual Novel"));
            item("Desempenho do sistema",android.R.drawable.ic_menu_preferences,true,()->closeAndSend("config_general"));
            item("Padrão dos controles • Visual Novel",android.R.drawable.ic_menu_manage,true,()->{opened=false;updateVisibility();controlEditor.showControlDefaults(false);});
            item("Padrão geral dos controles",android.R.drawable.ic_menu_manage,true,()->{opened=false;updateVisibility();controlEditor.showControlDefaults(true);});
            item("Perfis de controle",android.R.drawable.ic_menu_agenda,true,()->{opened=false;updateVisibility();controlEditor.showProfiles();});
            item("Voltar",android.R.drawable.ic_media_previous,true,()->{menuPage="";renderMenu();drawer.scrollTo(0,0);});
            return;
        }
        if("game_settings".equals(menuPage)){
            menu.addView(title("Configurações do jogo"));
            item("Controles  ›",android.R.drawable.ic_menu_manage,true,()->{menuPage="controls";renderMenu();drawer.scrollTo(0,0);});
            item(state.optBoolean("hasConfig")?"Desempenho do jogo":"Criar configuração • desempenho",android.R.drawable.ic_menu_preferences,state.optBoolean("gameConfig"),()->closeAndSend("config_game"));
            item("Voltar",android.R.drawable.ic_media_previous,true,()->{menuPage="";renderMenu();drawer.scrollTo(0,0);});return;
        }
        ForjaVisual.gameMenu(menu,ForjaVisual.MENU_LABELS,ForjaVisual.MENU_ICONS,new Runnable[]{
            ()->{opened=false;updateVisibility();},
            ()->{mode="save";slotPanelBusy=false;send("slots");renderMenu();drawer.scrollTo(0,0);},
            null,()->closeAndSend("hide_interface"),()->closeAndSend("capture"),null,
            ()->{menuPage="game_settings";renderMenu();drawer.scrollTo(0,0);},
            ()->{menuPage="system_settings";renderMenu();drawer.scrollTo(0,0);},
            ()->closeAndSend("config_general"),()->gameKeyboard(),()->closeAndSend("extract_texts"),()->closeAndSend("quit")
        },()->{opened=false;updateVisibility();});

    }
    private final class IconButton extends View {
        private final Bitmap image;
        private Bitmap customImage;
        void setSkin(Bitmap bitmap,boolean gold){customImage=bitmap;setTag(bitmap!=null?bitmap:image);paint.setColorFilter(gold?new android.graphics.LightingColorFilter(0xffd7b66d,0):null);invalidate();}
        private final String label;
        private final boolean oval,isForge,originalOval;
        private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);
        IconButton(String text,String path,boolean capsule,String command){
            super(host);label=text;oval=capsule;isForge=text.equals("Forja");
            setContentDescription(text);setClickable(true);setFocusable(false);
            Bitmap bitmap=null;
            if(artwork!=null){
                BitmapFactory.Options opts=new BitmapFactory.Options();opts.inSampleSize=2;
                bitmap=BitmapFactory.decodeFile(new File(artwork,path).getPath(),opts);
            }
            boolean exact=false;
            if(isForge){
                try(java.io.InputStream in=host.getAssets().open("forja-oval.png")){
                    Bitmap original=BitmapFactory.decodeStream(in);
                    if(original!=null){bitmap=original;exact=true;}
                }catch(IOException ignored){}
            }
            originalOval=exact;
            image=bitmap;
            if(command!=null)setOnClickListener(v->{if(command.equals("capture")){opened=false;updateVisibility();}send(command);});
        }
        @Override protected void onDraw(Canvas canvas){
            super.onDraw(canvas);
            float w=getWidth(),h=getHeight();
            paint.setAlpha(225);
            if(customImage!=null){canvas.drawBitmap(customImage,null,new RectF(0,0,w,h),paint);return;}
            if(image!=null&&(!isForge||originalOval)){canvas.drawBitmap(image,null,new RectF(0,0,w,h),paint);return;}
            paint.setStyle(Paint.Style.STROKE);paint.setStrokeWidth(Math.max(1,dp(1.4f)));paint.setColor(0xddeeeeee);
            float r=oval?h/2:dp(3);
            canvas.drawRoundRect(new RectF(dp(2),dp(2),w-dp(2),h-dp(2)),r,r,paint);
            paint.setStyle(Paint.Style.FILL);
            if(image!=null&&isForge){
                // Crop only the original central anvil/hammer, never stretch its circular outline.
                int iw=image.getWidth(),ih=image.getHeight();
                Rect crop=new Rect(iw*18/100,ih*16/100,iw*82/100,ih*82/100);
                float size=h*.79f;
                canvas.drawBitmap(image,crop,new RectF((w-size)/2,(h-size)/2,(w+size)/2,(h+size)/2),paint);
            }else{
                paint.setTextAlign(Paint.Align.CENTER);paint.setTextSize(Math.min(h*.46f,dp(13)));paint.setColor(0xffeeeeee);
                canvas.drawText(label,w/2,h/2-(paint.ascent()+paint.descent())/2,paint);
            }
        }
    }
}

package com.mxlfall.forja;

import android.app.*;
import android.content.*;
import android.graphics.*;
import android.media.*;
import android.os.*;
import android.view.*;
import android.widget.*;
import com.mxlfall.forjaemulador.ForjaDiagnostics116;
import java.util.*;
import java.text.DateFormat;
import java.io.*;
import static com.mxlfall.forja.ForjaVisual.*;

/** Personal builds only. The existing native editor owns all profiles and input bindings. */
public final class RetroActivity extends Activity implements SurfaceHolder.Callback {
    String system;
    private FrameLayout root;
    private ScrollView panel;
    private View shade;
    private TextView loading;
    private ForjaEngineOverlay overlay;
    private ForjaInputState input;
    private AudioManager manager;
    private AudioFocusRequest focusRequest;
    private boolean resumed,focused,surface,ready,focusGranted,controls=true,inMenu,editing,busy,ending,slotPage;
    private int slotGeneration;
    private RetroSession session;
    private SharedPreferences prefs;
    private String game;
    private ResultReceiver completion;
    private boolean disk,n64;
    private static final int BIOS_REQUEST=105;
    // IDs mirror the Libretro joypad constants, encoded as positive bit masks.
    private static final int[] KEYS={256,1,8,4,64,16,128,32,512,2,1024,2048};
    @Override protected void onCreate(Bundle b){
        super.onCreate(b);
        system=getIntent().getStringExtra("system");
        n64="n64".equals(system);
        completion=getIntent().getParcelableExtra("ready");
        prefs=getSharedPreferences("forja-console-v1",0);
        game=system+"."+getIntent().getStringExtra("sha");
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        root=new FrameLayout(this);root.setBackgroundColor(Color.BLACK);
        SurfaceView screen=new SurfaceView(this);
        screen.getHolder().addCallback(this);
        root.addView(screen);
        session=new RetroSession(this,screen.getHolder());
        manager=getSystemService(AudioManager.class);
        focusRequest=new AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
            .setAudioAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME).build())
            .setOnAudioFocusChangeListener(change->{
                focusGranted=change>0;
                if(change==AudioManager.AUDIOFOCUS_LOSS&&ready&&!inMenu&&!editing&&!ending)menu();
                sync();
            }).build();
        disk=getIntent().getStringExtra("rom").endsWith(".fds");
        buildControls();
        shade=modalShade(this);root.addView(shade);
        panel=ForjaPanels.scroll(this);panel.setBackground(surface(this,BAR,6,0xff766340));
        panel.setVisibility(View.GONE);root.addView(panel);
        loading=text(this,"Carregando jogo…",16,GOLD);loading.setGravity(Gravity.CENTER);
        root.addView(loading);
        root.addOnLayoutChangeListener((v,x,y,r,bottom,ox,oy,or,ob)->{
            if(inMenu&&(r!=or||bottom!=ob))fitPanel();
        });
        setContentView(root);
        apply();
        if(disk&&!session.hasBios())chooseBios();
        else beginSession();
    }
    private void beginSession(){
        int preset=setting("preset",getIntent().getIntExtra("preset",1));
        if(n64)session.start(0,setting("resolution",preset==2?2:1),setting("ram4",0));
        else session.start(setting("region",0),setting("crop",0),setting("palette",0));
    }
    private void chooseBios(){
        dialog(this).setTitle("Famicom Disk System").setMessage("O FDS requer sua própria BIOS disksys.rom (8 KiB), obtida legalmente. Uma cópia privada ficará no Forja.")
            .setNegativeButton("Voltar",(d,n)->leave()).setOnCancelListener(d->leave())
            .setPositiveButton("Selecionar BIOS",(d,n)->{
                try{startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*"),BIOS_REQUEST);}
                catch(ActivityNotFoundException e){notice("Seletor de arquivos indisponível.");leave();}
            }).show();
    }
    @Override protected void onActivityResult(int code,int result,Intent data){
        super.onActivityResult(code,result,data);
        if(code!=BIOS_REQUEST)return;
        if(result!=RESULT_OK||data==null||data.getData()==null){leave();return;}
        session.worker.post(()->{
            try(InputStream in=getContentResolver().openInputStream(data.getData())){
                session.importBios(in);
                beginSession();
            }catch(Exception invalid){
                runOnUiThread(()->{if(!ending){notice("BIOS inválida ou ilegível.");chooseBios();}});
            }
        });
    }
    private void buildControls(){
        input=new ForjaInputState((mask,down)->{
            if(down&&session.playing)session.buttons|=mask;else session.buttons&=~mask;
        });
        overlay=new ForjaEngineOverlay(this,system,getIntent().getStringExtra("id"),()->{
            if(editing&&!overlay.editing()){editing=false;resumeGame();}
        });
        root.addView(overlay);
        boolean snes=system.equals("snes");
        ForjaProfileRules.CommandEngine engine=n64?ForjaProfileRules.CommandEngine.N64:snes?ForjaProfileRules.CommandEngine.SNES:ForjaProfileRules.CommandEngine.NES;
        String[] ids=ForjaProfileRules.commandIds(engine),labels=ForjaProfileRules.commandLabels(engine);
        int[] codes=n64?new int[]{1,2,8,4096,64,16,128,32,4,8192,512,256,1024,2048}:Arrays.copyOf(KEYS,ids.length);
        int[][] xy={{12,54},{54,12},{124,10},{124,10},{10,54},{52,96},{94,54},{52,12},{54,96},{96,54},{16,154},{16,154}};
        if(n64)xy=new int[][]{{12,16},{60,16},{125,10},{82,158},{10,54},{52,96},{94,54},{52,12},
            {16,158},{150,158},{58,158},{58,70},{100,114},{16,114}};
        View[] arrows=new View[4];
        for(int i=0;i<ids.length;i++){
            int x=xy[i][0],y=xy[i][1];
            if(!snes&&!n64&&i==0)y=30;
            if(!snes&&!n64&&i==1){x=66;y=30;}
            ImageView key=button(ids[i],labels[i],"06_nintendo/"+(n64?ForjaProfileRules.N64_ART:ForjaProfileRules.CART_ART)[i]+".png");
            boolean bar=i==2||i==3||(n64?i==8||i==9:i>=10);
            if(!n64&&(i==2||i==3))x=150;
            overlay.addControl(ids[i],labels[i],key,bar?54:42,bar?26:42,n64?i<3||i>=9:i<3||i==8||i==9||i==11,x,y,100,75);
            if(i>=4&&i<=7)arrows[i-4]=key;
        }
        if(disk){
            for(int i=0;i<2;i++){
                String id=i==0?"fds_side":"fds_eject",label=i==0?"Trocar lado":"Inserir ou ejetar";
                ImageView key=button(id,label,"06_nintendo/"+(i==0?"l":"r")+".png");
                int mask=1024<<i;
                key.setOnTouchListener((v,e)->{
                    if(e.getActionMasked()==MotionEvent.ACTION_DOWN)input.replace(id,mask);
                    if(e.getActionMasked()==MotionEvent.ACTION_UP||e.getActionMasked()==MotionEvent.ACTION_CANCEL)input.release(id);
                    return true;
                });
                overlay.addControl(id,label,key,54,26,i==1,16,154);
            }
        }
        overlay.addJoystick(input,64,16,128,32,arrows,100,65);
        overlay.addGamepad(input,codes);
        overlay.enableHeldCombos(input,codes);
        if(n64)overlay.connectAxes((x,y)->session.axes(true,x,y),(x,y)->session.axes(false,x,y));
        View forja=launcher("forja","Forja","14_forja/forja.png",30,this::menu);
        View capture=launcher("capture","Captura","14_forja/captura_de_tela.png",-30,this::capture);
        overlay.setLauncherActions(forja,capture);
        View save=tool("quick_save","Salvar rápido","13_vn_rpgm/salvar_slot.png",0,()->save(7,false));
        View load=tool("quick_load","Carregar rápido","13_vn_rpgm/carregar_slot.png",1,()->load(7,false));
        overlay.setQuickActions(save,load);
        String[] tools={"settings","controls_hide","controls_show","slots","quit","sound","speed"};
        Runnable[] actions={()->settings(game),()->showControls(false),()->showControls(true),()->slots(true),this::exit,this::toggleSound,this::speed};
        for(int i=0;i<tools.length;i++){
            int k=ForjaProfileRules.toolIndex(tools[i]);
            View v=tool(tools[i],ForjaProfileRules.OPTIONAL_TOOL_LABELS[k],ForjaProfileRules.OPTIONAL_TOOL_ART[k],i+2,actions[i]);
            overlay.setToolAction(tools[i],v);
        }
        overlay.refreshProfiles();overlay.setControlsVisible(true);overlay.setLaunchersVisible(true);
    }
    private ImageView button(String id,String label,String path){
        ImageView v=new ImageView(this);v.setContentDescription(label);v.setScaleType(ImageView.ScaleType.FIT_CENTER);
        v.setPadding(dp(this,2),dp(this,2),dp(this,2),dp(this,2));
        Bitmap original=overlay.buttonImage(path);
        overlay.registerSkin(id,label,v,(bitmap,gold)->{
            Bitmap actual=bitmap==null?original:bitmap;
            v.setTag(actual);v.setImageBitmap(actual);v.setColorFilter(gold?GOLD:Color.WHITE);
        });
        return v;
    }
    private View launcher(String id,String label,String path,int x,Runnable run){
        View v=button(id,label,path);
        v.setOnClickListener(k->{if(ready&&!inMenu&&!editing&&!ending)run.run();});
        overlay.addLauncher(id,label,v,54,26,x,8);return v;
    }
    private View tool(String id,String label,String path,int n,Runnable run){
        View v=button(id,label,path);
        v.setOnClickListener(k->{if(ready&&!inMenu&&!editing&&!ending)run.run();});
        overlay.addControl(id,label,v,46,26,n%2==0,150+50*(n/4),55+32*((n/2)%2));return v;
    }
    void resumeFailed(){
        if(ending)return;
        dialog(this).setTitle("Continuidade incompatível ou danificada")
            .setMessage("O último estado não pôde ser recuperado. Iniciar normalmente e manter os saves e slots?")
            .setPositiveButton("Iniciar",(d,i)->{session.allowResume=true;onReady();})
            .setNegativeButton("Voltar",(d,i)->leave()).setOnCancelListener(d->leave()).show();
    }
    void onReady(){
        if(ending)return;
        ready=true;loading.setVisibility(View.GONE);
        if(disk)notice("FDS • R insere ou ejeta. L troca o lado com o disco ejetado.");
        if(completion!=null){completion.send(1,null);completion=null;}
        if(getIntent().getBooleanExtra("slots",false))slots(false);else sync();
    }
    void failed(String message){
        if(ending)return;
        ready=false;
        if(completion!=null){completion.send(0,null);completion=null;}
        dialog(this).setTitle("Falha no console").setMessage(message)
            .setPositiveButton("Voltar", (d,n)->leave())
            .setNeutralButton("Diagnóstico",(d,n)->{ForjaDiagnostics116.show(this,system);loading.setText("Use Voltar para sair.");})
            .setOnCancelListener(d->leave()).show();
    }
    void notice(String msg){runOnUiThread(()->{if(!ending)Toast.makeText(this,msg,Toast.LENGTH_SHORT).show();});}
    private void release(){
        overlay.clearGamepad();overlay.resetJoystick();input.releaseAll();session.buttons=0;session.clearAxes108();
    }
    private void sync(){
        if(session==null||ending)return;
        boolean active=ready&&resumed&&focused&&surface&&!inMenu&&!editing&&focusGranted;
        if(!active)release();
        session.setPlaying(active);
    }
    @Override public void surfaceCreated(SurfaceHolder h){surface=true;sync();}
    @Override public void surfaceChanged(SurfaceHolder h,int format,int w,int height){if(ready&&!ending)session.worker.post(session::draw);}
    @Override public void surfaceDestroyed(SurfaceHolder h){surface=false;sync();}
    @Override public void onWindowFocusChanged(boolean value){
        super.onWindowFocusChanged(value);focused=value;
        if(value)getWindow().getDecorView().setSystemUiVisibility(5894);
        sync();
    }
    @Override protected void onResume(){
        super.onResume();resumed=true;
        focusGranted=manager.requestAudioFocus(focusRequest)==AudioManager.AUDIOFOCUS_REQUEST_GRANTED;
        sync();
    }
    @Override protected void onPause(){
        resumed=false;sync();session.worker.post(session::checkpoint);manager.abandonAudioFocusRequest(focusRequest);super.onPause();
    }
    @Override public boolean dispatchKeyEvent(KeyEvent event){
        if(disk&&session.playing&&(event.getKeyCode()==KeyEvent.KEYCODE_BUTTON_L1||event.getKeyCode()==KeyEvent.KEYCODE_BUTTON_R1)){
            String id="fds-pad:"+event.getKeyCode();
            if(event.getAction()==KeyEvent.ACTION_DOWN)input.replace(id,event.getKeyCode()==KeyEvent.KEYCODE_BUTTON_L1?1024:2048);
            else input.release(id);
            return true;
        }
        if(ready&&!inMenu&&!editing&&session.playing&&overlay.gamepadKey(event))return true;
        return super.dispatchKeyEvent(event);
    }
    @Override public boolean dispatchGenericMotionEvent(MotionEvent event){
        if(ready&&!inMenu&&!editing&&session.playing&&overlay.gamepadMotion(event))return true;
        return super.dispatchGenericMotionEvent(event);
    }
    @Override public void onBackPressed(){
        if(busy||ending)return;
        if(!ready)leave();
        else if(editing)overlay.finish(false);
        else if(slotPage)menu();
        else if(inMenu)resumeGame();
        else menu();
    }
    @Override protected void onDestroy(){
        ending=true;session.close();super.onDestroy();
    }
    private void leave(){
        if(ending)return;
        ending=true;release();session.close();
        if(completion!=null){completion.send(0,null);completion=null;}
    }
    void closed(){if(!isDestroyed())finish();}
    private void pauseMenu(){
        inMenu=true;slotPage=false;slotGeneration++;sync();
        panel.setVisibility(View.GONE);shade.setVisibility(View.GONE);
        overlay.setVisibility(View.INVISIBLE);
    }
    private void resumeGame(){
        // Do not hide the overlay a second time while returning from a modal.
        // Restore its logical visibility as well as the Android view.
        slotPage=false;slotGeneration++;
        panel.setVisibility(View.GONE);shade.setVisibility(View.GONE);
        inMenu=false;
        overlay.setControlsVisible(controls);
        overlay.setLaunchersVisible(true);
        overlay.setVisibility(View.VISIBLE);
        overlay.requestLayout();overlay.invalidate();
        root.invalidate();
        if(!focusGranted)focusGranted=manager.requestAudioFocus(focusRequest)==AudioManager.AUDIOFOCUS_REQUEST_GRANTED;
        sync();
    }
    private void fitPanel(){
        int w=root.getWidth(),h=root.getHeight();
        if(w>0&&h>0)panel.setLayoutParams(new FrameLayout.LayoutParams(menuWidth(this,w,!slotPage),menuHeight(this,h,!slotPage),Gravity.CENTER));
    }
    private void display(View content){
        panel.removeAllViews();panel.addView(content);
        fitPanel();showModal(shade,panel,true);panel.setVisibility(View.VISIBLE);panel.scrollTo(0,0);panel.requestFocus();
    }
    private void showControls(boolean show){controls=show;overlay.setControlsVisible(show);resumeGame();}
    private void edit(){
        pauseMenu();overlay.setVisibility(View.VISIBLE);overlay.edit();
        editing=overlay.editing();inMenu=false;if(!editing)menu();
    }
    private void menu(){
        if(!ready||ending||busy)return;
        pauseMenu();
        LinearLayout content=new LinearLayout(this);
        ForjaPanels.menu(content,controls,session.muted,this::resumeGame,()->save(7,false),()->slots(true),
            ()->showControls(!controls),this::capture,this::speed,()->load(7,false),this::edit,
            ()->settings(game),()->settings(system),()->settings("global"),this::toggleSound,
            null,null,this::restart,this::exit);
        display(content);
    }
    private void confirm(String question,Runnable yes,Runnable no){
        pauseMenu();
        dialog(this).setTitle(question).setNegativeButton("Cancelar",(d,n)->no.run())
            .setOnCancelListener(d->no.run()).setPositiveButton("Confirmar",(d,n)->yes.run()).show();
    }
    private void exit(){confirm("Sair do jogo?",this::leave,this::menu);}
    private void restart(){
        confirm("Reiniciar o jogo?",()->operation(()->{session.restart();},"Jogo reiniciado",this::resumeGame),this::menu);
    }
    interface Job{void run()throws Exception;}
    private void operation(Job job,String success,Runnable after){
        if(busy||ending)return;
        pauseMenu();busy=true;
        session.worker.post(()->{
            boolean ok;
            try{job.run();ok=true;}
            catch(Exception e){ok=false;ForjaDiagnostics116.record(this,system,"Operação recusada: "+e.getClass().getSimpleName());}
            boolean done=ok;
            runOnUiThread(()->{
                busy=false;if(ending)return;
                notice(done?success:"Falha ao executar a ação. Confira o espaço, a ROM e a versão do estado.");
                after.run();
            });
        });
    }
    private void capture(){operation(session::capture,"Imagem salva em - Capturas de Tela",this::resumeGame);}
    private void save(int id,boolean refresh){
        operation(()->session.saves.save(id,session.frame),"Estado salvo",refresh?()->slots(true):this::resumeGame);
    }
    private void load(int id,boolean refresh){
        confirm("Carregar estado e substituir o progresso atual?",
            ()->operation(()->{session.saves.load(id);session.refreshFrame();},"Estado carregado",this::resumeGame),
            refresh?()->slots(false):this::menu);
    }
    private String label(int id){return game+".name."+id;}
    void rename(int slot,String name){
        if(slot<1||slot>6)throw new IllegalArgumentException("Slot não editável");
        prefs.edit().putString(label(slot),name.trim()).apply();
    }
    private void slots(boolean saving){
        pauseMenu();slotPage=true;int generation=slotGeneration;
        session.worker.post(()->{
            Bitmap[] images=new Bitmap[8];long[] dates=new long[8];
            for(int n=1;n<=7;n++){
                try{
                    RetroSaves.Pair pair=session.saves.current(n);
                    if(pair==null)continue;
                    dates[n]=pair.state.lastModified();
                    images[n]=BitmapFactory.decodeFile(pair.image.getPath());
                }catch(IOException e){notice("Índice de slot ilegível.");}
            }
            runOnUiThread(()->{
                if(ending||slotGeneration!=generation){
                    for(Bitmap image:images)if(image!=null)image.recycle();
                    return;
                }
                display(ForjaPanels.slots(this,saving,()->slots(true),()->slots(false),this::menu,(id,write)->{
                    boolean used=dates[id]>0;
                    ImageView image=new ImageView(this);
                    if(images[id]!=null)image.setImageBitmap(images[id]);else slotThumb(image);
                    LinearLayout card=ForjaPanels.card(image,id,prefs.getString(label(id),""),
                        DateFormat.getDateTimeInstance(DateFormat.SHORT,DateFormat.SHORT).format(new Date(dates[id])),used);
                    boolean enabled=write||used;
                    card.setEnabled(enabled);card.setAlpha(enabled?1f:.55f);
                    if(enabled)card.setOnClickListener(v->{
                        if(!write)load(id,true);
                        else if(used&&id!=7)confirm("Substituir o estado salvo?",()->save(id,true),()->slots(true));
                        else save(id,true);
                    });
                    card.setFocusable(enabled);
                    return ForjaPanels.cell(card,id,used,()->extras(id,write));
                }));
            });
        });
    }
    private void extras(int id,boolean saving){
        pauseMenu();Runnable back=()->slots(saving);
        dialog(this).setTitle(id==7?"Slot rápido":"Slot "+id).setOnCancelListener(d->back.run())
            .setAdapter(ForjaPanels.options(this,id==7?new String[]{"Apagar"}:new String[]{"Renomear","Apagar"},
                id==7?new String[]{"close"}:new String[]{"key","close"}),(d,i)->{
                if(i==0&&id!=7){
                    EditText field=new EditText(this);field.setSingleLine(true);field.setText(prefs.getString(label(id),""));
                    field.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(48)});
                    dialog(this).setTitle("Renomear").setView(field).setOnCancelListener(x->back.run())
                        .setNegativeButton("Cancelar",(x,n)->back.run())
                        .setPositiveButton("Salvar",(x,n)->{rename(id,field.getText().toString());back.run();}).show();
                }else confirm("Apagar estado?",()->operation(()->{session.saves.delete(id);prefs.edit().remove(label(id)).apply();},"Estado apagado",back),back);
            }).show();
    }
    private int setting(String key,int fallback){
        for(String scope:new String[]{game,system,"global"})if(prefs.contains(scope+"."+key))return prefs.getInt(scope+"."+key,fallback);
        return fallback;
    }
    private void apply(){
        int preset=setting("preset",getIntent().getIntExtra("preset",1));
        session.muted=setting("mute",0)==1;session.volume=setting("volume",100);session.speed=setting("speed",100);
        session.light=preset==0;session.aspect=setting("aspect",0);session.smooth=setting("filter",preset==2?1:0)==1;session.position=setting("pos",0);
        session.sensitivity108=setting("analogSensitivity108",100);session.deadZone108=setting("analogDeadZone108",0);
    }
    private void toggleSound(){prefs.edit().putInt(game+".mute",session.muted?0:1).apply();apply();resumeGame();}
    private void speed(){choice(game,"speed","Velocidade",new String[]{"50%","75%","100%","125%","150%","200%"},new int[]{50,75,100,125,150,200},this::resumeGame);}
    private void choice(String scope,String key,String name,String[] choices,int[] values,Runnable back){
        pauseMenu();
        String[] rows=Arrays.copyOf(choices,choices.length+1);
        rows[choices.length]="Usar padrão herdado";
        int at=choices.length;
        for(int i=0;i<choices.length;i++)if(prefs.getInt(scope+"."+key,-1)==(values==null?i:values[i]))at=i;
        dialog(this).setTitle(name).setSingleChoiceItems(rows,at,(d,i)->{
            d.dismiss();
            SharedPreferences.Editor edit=prefs.edit();
            if(i==choices.length)edit.remove(scope+"."+key);
            else edit.putInt(scope+"."+key,values==null?i:values[i]);
            if(key.equals("preset"))edit.remove(scope+".filter");
            edit.apply();apply();
            if(key.equals("region")||key.equals("crop")||key.equals("palette")||key.equals("ram4")||key.equals("resolution"))notice("Ajuste aplicado na próxima abertura.");
            back.run();
        }).setOnCancelListener(d->back.run()).show();
    }
    private void settings(String scope){
        pauseMenu();Runnable back=()->settings(scope);
        String[] names={"Predefinição","Proporção","Filtro","Posição","Região ao abrir","Volume","Silenciar",
            "Velocidade","Perfis de controle","Controle físico","Botões e combinações","Botões disponíveis","Artes dos botões","Joystick digital","Diagnóstico","Bordas ao abrir","Paleta NES ao abrir","Padrão de controles","Sensibilidade do analógico","Zona morta do analógico","Editar layout dos controles"};
        if(n64){names[15]="Resolução interna ao abrir";names[16]="Memória ao abrir";}
        ArrayList<String> rows=new ArrayList<>(Arrays.asList(names));
        if(n64)rows.remove(names[4]);else{rows.remove(names[18]);rows.remove(names[19]);}
        if(!system.equals("nes")&&!n64)rows.remove(names[16]);
        if(scope.equals(game))rows.remove(names[17]);else rows.remove(names[20]);
        String[] symbols={"flash","screen","screen","screen","globe","sound","mute","flash","folderopen","key",
            "key","eye","eye","key","settings","screen","chip","settings","key","key","settings"};
        String[] rowIcons=new String[rows.size()];
        for(int i=0;i<rows.size();i++)rowIcons[i]=symbols[Arrays.asList(names).indexOf(rows.get(i))];
        dialog(this).setTitle(scope.equals(game)?"Configurações do jogo":scope.equals(system)?system.toUpperCase(Locale.ROOT):"Configurações gerais")
            .setAdapter(ForjaPanels.options(this,rows.toArray(new String[0]),rowIcons),(d,index)->{
                int i=Arrays.asList(names).indexOf(rows.get(index));
                switch(i){
                    case 20:edit();break;
                    case 0:choice(scope,"preset",names[i],new String[]{"Leve • exibição reduzida","Padrão • pixels originais","Alta • suavização"},null,back);break;
                    case 1:choice(scope,"aspect",names[i],new String[]{"Original","4:3","Preenchimento"},null,back);break;
                    case 2:choice(scope,"filter",names[i],new String[]{"Original","Suavizado"},null,back);break;
                    case 3:choice(scope,"pos",names[i],new String[]{"Centro","Topo","Base"},null,back);break;
                    case 4:choice(scope,"region",names[i],new String[]{"Automática","NTSC","PAL"},null,back);break;
                    case 5:choice(scope,"volume",names[i],new String[]{"25%","50%","75%","100%"},new int[]{25,50,75,100},back);break;
                    case 6:choice(scope,"mute",names[i],new String[]{"Não","Sim"},null,back);break;
                    case 7:choice(scope,"speed",names[i],new String[]{"50%","75%","100%","125%","150%","200%"},new int[]{50,75,100,125,150,200},back);break;
                    case 18:choice(scope,"analogSensitivity108",names[i],new String[]{"50%","75%","100% (original)","125%","150%"},new int[]{50,75,100,125,150},back);break;
                    case 19:choice(scope,"analogDeadZone108",names[i],new String[]{"0% (original)","5%","10%","15%","20%","30%"},new int[]{0,5,10,15,20,30},back);break;
                    case 15:if(n64){choice(scope,"resolution",names[i],new String[]{"320 × 240","640 × 480"},new int[]{1,2},back);break;}choice(scope,"crop",names[i],new String[]{"Padrão do núcleo","Sem corte","Cortar 12 linhas por lado"},null,back);break;
                    case 16:if(n64){choice(scope,"ram4",names[i],new String[]{"8 MB • Expansion Pak","4 MB • sem expansão"},null,back);break;}choice(scope,"palette",names[i],new String[]{"Original","RGB","PAL"},null,back);break;
                    default:
                        // Native dialogs own window focus. Resume only once the last one closes.
                        resumeGame();
                        switch(i){
                            case 8:overlay.showProfiles();break;
                            case 9:overlay.showGamepadMapping();break;
                            case 10:overlay.showTouchCombos();break;
                            case 11:overlay.showButtonVisibility();break;
                            case 12:overlay.showSkins();break;
                            case 13:overlay.showJoystickOptions();break;
                            case 14:ForjaDiagnostics116.show(this,system);break;
                            case 17:overlay.showControlDefaults(scope.equals("global"));break;
                        }
                }
            }).setNegativeButton("Voltar",(d,i)->menu()).setOnCancelListener(d->menu()).show();
    }
}

package com.mxlfall.forja;

import com.mxlfall.forjaemulador.Classic158;

import android.app.*;
import android.content.*;
import android.graphics.*;
import android.hardware.input.InputManager;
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
    String gameName;
    private ResultReceiver completion;
    private boolean disk,n64,ps1;
    private static final int BIOS_REQUEST=105;
    @Override protected void onCreate(Bundle b){
        super.onCreate(b);
        system=getIntent().getStringExtra("system");
        if("ws".equals(system))setRequestedOrientation(android.content.pm.ActivityInfo.SCREEN_ORIENTATION_FULL_SENSOR);
        n64="n64".equals(system);ps1="ps1".equals(system);
        completion=getIntent().getParcelableExtra("ready");
        prefs=getSharedPreferences("forja-console-v1",0);
        game=system+"."+getIntent().getStringExtra("sha");
        gameName=getIntent().getStringExtra("name");
        if(gameName==null||gameName.trim().isEmpty())gameName=system.toUpperCase(java.util.Locale.ROOT);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        root=new FrameLayout(this);root.setBackgroundColor(Color.BLACK);
        SurfaceView screen=new SurfaceView(this);
        screen.getHolder().addCallback(this);
        root.addView(screen);
        session=new RetroSession(this,screen.getHolder());
        if(session.x68!=null)screen.setOnTouchListener((view,e)->session.playing&&!inMenu&&!editing&&session.x68.mouse(e));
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
        if(ps1||disk)watchPads132();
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
        if(ps1)session.start(setting("psBios115",0),setting("psVideo",preset),setting("psAnalog",0));
        else if(n64){
            int profile=setting("n64Video151",1),effect=setting("n64Effect153",0);
            if(profile==1&&(effect==1||effect==2))profile=effect+2;
            session.start(profile,setting("resolution",preset==2?2:1),setting("ram4",0));
        }
        else if(Classic158.supports(system))session.start(setting("classicMode158",0),0,0);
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
    private static final int IMPORT109=9109,EXPORT109=9110;
    private int exportSlot109;
    private void pick109(int slot){
        exportSlot109=slot;
        Intent intent=new Intent(slot==0?Intent.ACTION_OPEN_DOCUMENT:Intent.ACTION_CREATE_DOCUMENT)
            .addCategory(Intent.CATEGORY_OPENABLE).setType(slot==0?"*/*":"application/octet-stream");
        if(slot!=0)intent.putExtra(Intent.EXTRA_TITLE,system+"-slot-"+slot+".state");
        try{startActivityForResult(intent,slot==0?IMPORT109:EXPORT109);}
        catch(ActivityNotFoundException|SecurityException e){notice("Seletor de arquivos indisponível.");slots(false);}
    }
    private File staged109;
    private File vault109(){
        String home=getIntent().getStringExtra("vault109");
        return home==null?null:new File(home);
    }
    private void imported109(){
        if(busy||ending)return;
        pauseMenu();busy=true;
        File home=vault109();
        session.worker.post(()->{
            PortableState109.Listing listing=session.saves.portable109().discover(home);
            runOnUiThread(()->{
                busy=false;if(ending)return;
                ArrayList<String> names=new ArrayList<>();
                for(File file:listing.files)names.add(file.getParentFile().getName()+" / "+file.getName());
                String info=home==null?"Pasta do jogo indisponível. Escolha um arquivo manualmente.":
                    names.size()+" encontrado(s) em Saves e Slots";
                if(listing.incompatible>0)info+=" • "+listing.incompatible+" incompatível(is)";
                if(listing.partial||listing.unreadable>0)info+=" • leitura parcial";
                AlertDialog.Builder sheet=dialog(this).setTitle("Importados").setNegativeButton("Voltar",(d,n)->slots(false))
                    .setOnCancelListener(d->slots(false)).setPositiveButton("Escolher arquivo",(d,n)->pick109(0));
                if(names.isEmpty())sheet.setMessage(info+"\n\nEscolha um estado exportado pelo Forja, mesmo que tenha sido renomeado.");
                else sheet.setTitle("Importados • "+info).setItems(names.toArray(new String[0]),(d,n)->import109(null,listing.files.get(n)));
                sheet.show();
            });
        });
    }
    private void releaseImport109(){
        if(staged109!=null){staged109.delete();staged109=null;}
    }
    private void cancelImport109(){releaseImport109();slots(false);}
    private static byte[] placeholder109()throws IOException{
        Bitmap image=Bitmap.createBitmap(160,96,Bitmap.Config.ARGB_8888);
        try{
            Canvas canvas=new Canvas(image);canvas.drawColor(0xff181714);
            Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);paint.setColor(0xffffcc66);
            paint.setTextSize(18);paint.setTextAlign(Paint.Align.CENTER);
            canvas.drawText("Importado",80,54,paint);
            ByteArrayOutputStream bytes=new ByteArrayOutputStream();
            if(!image.compress(Bitmap.CompressFormat.PNG,100,bytes))throw new IOException();
            return bytes.toByteArray();
        }finally{image.recycle();}
    }
    private void presentImport109(File state,ArrayList<Integer> available){
        staged109=state;
        dialog(this).setTitle("Estado verificado")
            .setMessage("Jogo, versão e integridade conferidos. Use somente estados de confiança. Carregar substitui o progresso em memória. Copiar mantém o jogo como está.")
            .setOnCancelListener(d->cancelImport109()).setNegativeButton("Cancelar",(d,n)->cancelImport109())
            .setPositiveButton("Carregar",(d,n)->{
                staged109=null;
                operation(()->{
                    try{session.saves.loadImported109(state);session.refreshFrame();}
                    finally{state.delete();}
                },"Estado importado",this::resumeGame);
            }).setNeutralButton("Copiar para slot",(d,n)->{
                if(available.isEmpty()){notice("Nenhum slot vazio. Os saves foram mantidos.");cancelImport109();return;}
                String[] rows=new String[available.size()];
                for(int i=0;i<rows.length;i++)rows[i]="Slot "+available.get(i)+" • vazio";
                dialog(this).setTitle("Copiar sem carregar").setItems(rows,(x,index)->{
                    int slot=available.get(index);
                    confirm("Copiar para o slot "+slot+" e manter o original?",()->{
                        staged109=null;
                        operation(()->{
                            try{session.saves.copyImported109(state,slot,placeholder109());}
                            finally{state.delete();}
                        },"Cópia salva no slot "+slot,()->slots(false));
                    },this::cancelImport109);
                }).setNegativeButton("Cancelar",(x,w)->cancelImport109()).setOnCancelListener(x->cancelImport109()).show();
            }).show();
    }
    private void import109(android.net.Uri uri,File source){
        busy=true;
        File home=vault109();
        session.worker.post(()->{
            File temp=null;
            try{
                temp=File.createTempFile("import-",".state",getCacheDir());
                try(InputStream in=source==null?getContentResolver().openInputStream(uri):PortableState109.open(home,source);
                    OutputStream out=new FileOutputStream(temp)){
                    if(in==null)throw new IOException();
                    byte[] buf=new byte[65536];int n,total=0;
                    while((n=in.read(buf))!=-1){
                        if((total+=n)>PortableState109.MAX_BYTES+131112)throw new IOException();
                        out.write(buf,0,n);
                    }
                }
                session.saves.inspect109(temp);
                ArrayList<Integer> available=new ArrayList<>();
                for(int slot=1;slot<=6;slot++){
                    try{if(session.saves.current(slot)==null)available.add(slot);}
                    catch(IOException invalid){ /* Preserve incomplete slots. */ }
                }
                File state=temp;
                runOnUiThread(()->{
                    busy=false;
                    if(ending){state.delete();return;}
                    presentImport109(state,available);
                });
            }catch(Exception invalid){
                if(temp!=null)temp.delete();
                String message=invalid instanceof PortableState109.Mismatch?
                    "Este estado pertence a outro jogo ou versão do núcleo.":"Estado ilegível, danificado ou de formato desconhecido.";
                runOnUiThread(()->{busy=false;if(!ending){notice(message);slots(false);}});
            }
        });
    }
    @Override protected void onActivityResult(int code,int result,Intent data){
        super.onActivityResult(code,result,data);
        if(code==IMPORT109||code==EXPORT109){
            if(ending)return;
            android.net.Uri uri=data==null?null:data.getData();
            if(result!=RESULT_OK||uri==null||!"content".equals(uri.getScheme())){slots(false);return;}
            if(code==IMPORT109)import109(uri,null);
            else operation(()->{
                RetroSaves.Pair selected=session.saves.current(exportSlot109);
                if(selected==null)throw new IOException("Slot vazio");
                File file=selected.state;session.saves.inspect109(file);
                try(OutputStream out=getContentResolver().openOutputStream(uri,"wt")){
                    if(out==null)throw new IOException("Destino indisponível");
                    java.nio.file.Files.copy(file.toPath(),out);
                }
            },"Estado exportado",()->slots(false));
            return;
        }
        if(code==115&&ps1){
            if(result!=RESULT_OK||data==null||data.getData()==null){menu();return;}
            operation(()->{
                try(DataInputStream in=new DataInputStream(getContentResolver().openInputStream(data.getData()))){
                    byte[] bios=new byte[524288];in.readFully(bios);
                    if(in.read()!=-1||(!(bios[1]==0&&bios[2]==8&&bios[3]==60&&bios[4]==63)&&
                       !"PS compatible".equals(new String(bios,300,13,java.nio.charset.StandardCharsets.US_ASCII))))
                        throw new IOException("BIOS inválida");
                    RetroSaves.atomic(session.psBios(),out->out.write(bios));
                    prefs.edit().putInt((biosImportScope==null?game:biosImportScope)+".psBios115",3).apply();
                }
            },"BIOS importada para a próxima abertura",this::menu);return;
        }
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
        boolean classic=Classic158.supports(system);
        boolean snes=classic||system.equals("snes");
        ForjaProfileRules.CommandEngine engine=ForjaProfileRules.consoleEngine(system);
        String[] ids=ForjaProfileRules.commandIds(engine),labels=ForjaProfileRules.commandLabels(engine);
        if(classic)labels=RetroInputMap133.labels(system);
        int[] codes=RetroInputMap133.codes(system);
        int[][] xy={{12,54},{54,12},{124,10},{124,10},{10,54},{52,96},{94,54},{52,12},{54,96},{96,54},{16,154},{16,154}};
        if(n64)xy=new int[][]{{12,16},{60,16},{125,10},{82,158},{10,54},{52,96},{94,54},{52,12},
            {16,158},{150,158},{58,158},{58,70},{100,114},{16,114}};
        if(ps1){
            xy=new int[][]{{54,12},{12,54},{148,10},{148,10},{10,54},{52,96},{94,54},{52,12},
                {96,54},{54,96},{12,156},{12,156},{72,156},{72,156},{142,110},{142,110}};
        }
        View[] arrows=new View[4];
        for(int i=0;i<ids.length;i++){
            if(classic&&labels[i].equals("-"))continue;
            int index=ForjaProfileRules.cartIndex(engine,i);
            int x=xy[index][0],y=xy[index][1];
            if(!ps1&&!snes&&!n64&&i==0)y=30;
            if(!ps1&&!snes&&!n64&&i==1){x=66;y=30;}
            ImageView key=button(ids[i],labels[i],classic&&(i<4||i>7)?null:ps1?"07_playstation/"+ForjaProfileRules.PS_ART[i]+".png":"06_nintendo/"+(n64?ForjaProfileRules.N64_ART:ForjaProfileRules.CART_ART)[index]+".png");
            boolean bar=i==2||i==3||(n64?i==8||i==9:index>=10);
            if(!n64&&(i==2||i==3))x=150;
            overlay.addControl(ids[i],labels[i],key,bar?54:42,bar?26:42,ps1?i<3||i==8||i==9||i>=11&&i%2==1:n64?i<3||i>=9:i<3||index==8||index==9||index==11,x,y,100,75);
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
        if("coleco".equals(system)){
            // Gearcoleco maps digits 5–8 to triggers and stick buttons,
            // 9/0 to the left stick axes. Preserve all 12 keypad choices.
            String digits="567890";
            for(int i=0;i<digits.length();i++){
                String digit=digits.substring(i,i+1),id="keypad_"+digit;
                ImageView key=button(id,digit,null);
                int mask=1<<(12+i);
                key.setOnTouchListener((v,event)->{
                    int type=event.getActionMasked();
                    if(type==MotionEvent.ACTION_DOWN)input.replace(id,mask);
                    if(type==MotionEvent.ACTION_UP||type==MotionEvent.ACTION_CANCEL)input.release(id);
                    return true;
                });
                overlay.addControl(id,digit,key,34,34,true,148+38*(i%3),14+38*(i/3));
            }
        }
        overlay.addJoystick(input,64,16,128,32,arrows,100,65);
        overlay.addGamepad(input,codes);
        overlay.enableHeldCombos(input,codes);
        analogPs=ps1&&setting("psAnalog",0)==1;
        if(n64||analogPs)overlay.connectAxes((x,y)->session.axes(true,x,y),(x,y)->session.axes(false,x,y));
        View forja=launcher("forja","Forja","14_forja/forja.png",30,()->{if(inMenu)resumeGame();else menu();});
        View capture=launcher("capture","Captura","14_forja/captura_de_tela.png",-30,this::capture);
        overlay.setLauncherActions(forja,capture);
        View save=tool("quick_save","Salvar rápido","13_vn_rpgm/salvar_slot.png",0,()->save(7,false));
        View load=tool("quick_load","Carregar rápido","13_vn_rpgm/carregar_slot.png",1,()->load(7,false));
        overlay.setQuickActions(save,load);
        String[] tools={"settings","controls_show","slots","quit","sound","speed"};
        Runnable[] actions={()->settings(game),()->showControls(!controls),()->slots(true),this::exit,this::toggleSound,this::speed};
        for(int i=0;i<tools.length;i++){
            int k=ForjaProfileRules.toolIndex(tools[i]);
            View v=tool(tools[i],ForjaProfileRules.OPTIONAL_TOOL_LABELS[k],ForjaProfileRules.OPTIONAL_TOOL_ART[k],i+2,actions[i]);
            overlay.setToolAction(tools[i],v);
        }
        overlay.refreshProfiles();overlay.setControlsVisible(true);overlay.setLaunchersVisible(true);
    }
    private Bitmap classicArt158(String name){
        int height=dp(this,48),width=name.length()>1?height*2:height;
        Bitmap art=Bitmap.createBitmap(width,height,Bitmap.Config.ARGB_8888);
        Canvas c=new Canvas(art);Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setColor(Color.WHITE);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(dp(this,2));
        c.drawRoundRect(dp(this,2),dp(this,2),width-dp(this,2),height-dp(this,2),height/2f,height/2f,p);
        p.setStyle(Paint.Style.FILL);p.setTextAlign(Paint.Align.CENTER);p.setTypeface(Typeface.DEFAULT_BOLD);
        p.setTextSize(dp(this,name.length()>5?16:name.length()>1?21:24));
        c.drawText(name,width/2f,(height-p.ascent()-p.descent())/2,p);
        return art;
    }
    private ImageView button(String id,String label,String path){
        ImageView v=new ImageView(this);v.setContentDescription(label);v.setScaleType(ImageView.ScaleType.FIT_CENTER);
        v.setPadding(dp(this,2),dp(this,2),dp(this,2),dp(this,2));
        Bitmap original=path==null?classicArt158(label):overlay.buttonImage(path);
        overlay.registerSkin(id,label,v,(bitmap,gold)->{
            Bitmap actual=bitmap==null?original:bitmap;
            if("controls_show".equals(id)){
                v.setSelected(controls);v.setContentDescription(ForjaProfileRules.controlToggleLabel(controls));
                if(bitmap==null)actual=overlay.buttonImage(ForjaProfileRules.controlToggleArt(controls));
            }else if("forja".equals(id)){
                v.setSelected(inMenu);v.setContentDescription(ForjaProfileRules.menuToggleLabel(inMenu));
                if(bitmap==null&&inMenu)actual=overlay.buttonImage("03_comandos/fechar_menu.png");
            }else if("sound".equals(id)){
                v.setSelected(session.muted);v.setContentDescription(session.muted?"Ativar som":"Silenciar");
                if(bitmap==null)actual=overlay.buttonImage(session.muted?"03_comandos/reativar_audio.png":"03_comandos/silenciar.png");
            }
            if(actual==null)actual=original;
            v.setTag(actual);v.setImageBitmap(actual);v.setColorFilter(gold?GOLD:Color.WHITE);
        });
        return v;
    }
    private View launcher(String id,String label,String path,int x,Runnable run){
        View v=button(id,label,path);
        v.setOnClickListener(k->{if(ready&&(!inMenu||"forja".equals(id))&&!busy&&!editing&&!ending)run.run();});
        overlay.addLauncher(id,label,v,54,26,x,8);return v;
    }
    private View tool(String id,String label,String path,int n,Runnable run){
        View v=button(id,label,path);
        v.setOnClickListener(k->{if(ready&&!inMenu&&!editing&&!ending)run.run();});
        if("controls_show".equals(id))overlay.addLauncher(id,label,v,46,26,-90,8);
        else overlay.addControl(id,label,v,46,26,n%2==0,150+50*(n/4),55+32*((n/2)%2));return v;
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
        if(session.x68!=null)session.x68.clear();
        overlay.clearGamepad();overlay.resetJoystick();input.releaseAll();session.buttons=0;session.clearAxes108();
    }
    private void sync(){
        if(session==null||ending)return;
        boolean active=ready&&resumed&&focused&&surface&&!inMenu&&!editing&&focusGranted;
        if(!active)release();
        session.setPlaying(active);
    }
    @Override public void surfaceCreated(SurfaceHolder h){surface=true;session.surface151(true);sync();}
    @Override public void surfaceChanged(SurfaceHolder h,int format,int w,int height){
        if(n64)session.bounds151=new android.graphics.Rect(0,0,w,height);
        if(ready&&!ending)session.worker.post(session::draw);
    }
    @Override public void surfaceDestroyed(SurfaceHolder h){surface=false;session.surface151(false);sync();}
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
    private final RetroPadRouter132 pads132=new RetroPadRouter132();
    private boolean analogPs;
    private InputManager padManager132;
    private final InputManager.InputDeviceListener padWatcher132=new InputManager.InputDeviceListener(){
        @Override public void onInputDeviceAdded(int id){}
        @Override public void onInputDeviceRemoved(int id){releaseDirectPad132(id);releasePort132(pads132.forget(id));}
        @Override public void onInputDeviceChanged(int id){
            releaseDirectPad132(id);
            InputDevice device=InputDevice.getDevice(id);
            if(device==null||!ForjaGamepad.controller(device,device.getSources()))releasePort132(pads132.forget(id));
            else releasePort132(pads132.owner(id));
        }
    };
    private void watchPads132(){
        padManager132=(InputManager)getSystemService(INPUT_SERVICE);
        if(padManager132!=null)padManager132.registerInputDeviceListener(padWatcher132,new Handler(Looper.getMainLooper()));
    }
    private void releaseDirectPad132(int id){if(disk&&input!=null)input.releasePrefix("fds-pad:"+id+":");}
    private void releasePort132(int port){
        if(ending||session==null)return;
        if(port==RetroPadRouter132.ONE)session.clearPhysical132();
        else if(port==RetroPadRouter132.TWO)session.clearSecond132();
    }
    private int padPort132(InputEvent event,boolean claim){
        int first=pads132.first(),second=pads132.second();
        if(first>=0&&InputDevice.getDevice(first)==null)releasePort132(pads132.forget(first));
        if(second>=0&&InputDevice.getDevice(second)==null)releasePort132(pads132.forget(second));
        int port=pads132.route(event.getDeviceId(),ForjaGamepad.controller(event.getDevice(),event.getSource()),setting("psPlayers",0)==1,claim);
        if(port==RetroPadRouter132.TWO&&second!=pads132.second())notice("Controle conectado ao jogador 2");
        return port;
    }
    private static float psAxis132(MotionEvent event,int axis,boolean trigger){
        InputDevice device=event.getDevice();
        InputDevice.MotionRange range=device==null?null:device.getMotionRange(axis,event.getSource());
        return range==null?0f:RetroPadRouter132.axis(event.getAxisValue(axis),range.getMin(),range.getMax(),range.getFlat(),trigger);
    }
    private static int psKey(int code){
        switch(code){
            case KeyEvent.KEYCODE_BUTTON_A:return 1;
            case KeyEvent.KEYCODE_BUTTON_B:return 256;
            case KeyEvent.KEYCODE_BUTTON_X:return 2;
            case KeyEvent.KEYCODE_BUTTON_Y:return 512;
            case KeyEvent.KEYCODE_DPAD_UP:return 16;
            case KeyEvent.KEYCODE_DPAD_DOWN:return 32;
            case KeyEvent.KEYCODE_DPAD_LEFT:return 64;
            case KeyEvent.KEYCODE_DPAD_RIGHT:return 128;
            case KeyEvent.KEYCODE_BUTTON_START:return 8;
            case KeyEvent.KEYCODE_BUTTON_SELECT:return 4;
            case KeyEvent.KEYCODE_BUTTON_L1:return 1024;
            case KeyEvent.KEYCODE_BUTTON_R1:return 2048;
            case KeyEvent.KEYCODE_BUTTON_L2:return 4096;
            case KeyEvent.KEYCODE_BUTTON_R2:return 8192;
            case KeyEvent.KEYCODE_BUTTON_THUMBL:return 16384;
            case KeyEvent.KEYCODE_BUTTON_THUMBR:return 32768;
            default:return 0;
        }
    }
    private int psAxes(float x,float y){
        int raw=(Math.round(x*32767)<<16)|(Math.round(y*32767)&65535);
        return RetroNative.shapeAxis108(raw,session.sensitivity108,session.deadZone108);
    }
    void rumble(int motors){
        for(int i=0;i<2;i++){
            int level=(motors>>(8*i))&255;
            if(level==0)continue;
            InputDevice pad=InputDevice.getDevice(i==0?pads132.first():pads132.second());
            Vibrator v=pad==null?null:pad.getVibrator();
            if(i==0&&(v==null||!v.hasVibrator()))v=(Vibrator)getSystemService(VIBRATOR_SERVICE);
            try{if(v!=null&&v.hasVibrator())v.vibrate(VibrationEffect.createOneShot(85,level));}
            catch(SecurityException ignored){}
        }
    }
    private String biosImportScope;
    private void psBios(String scope,Runnable back){
        String[] rows={"Automática","HLE integrada","OpenBIOS integrada",
            session.psBios().isFile()?"BIOS externa":"Importar BIOS externa…",
            "Substituir BIOS externa…","Usar padrão herdado"};
        if(!session.psBios().isFile())rows=new String[]{"Automática","HLE integrada","OpenBIOS integrada","Importar BIOS externa…","Usar padrão herdado"};
        final int inherit=rows.length-1;
        dialog(this).setTitle("BIOS em uso • "+session.activeBios)
            .setSingleChoiceItems(rows,prefs.getInt(scope+".psBios115",inherit),(d,n)->{
                d.dismiss();
                if(n!=inherit&&(n==4||n==3&&!session.psBios().isFile())){
                    biosImportScope=scope;
                    try{startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*"),115);}
                    catch(ActivityNotFoundException ex){notice("Seletor de arquivos indisponível.");back.run();}
                    return;
                }
                SharedPreferences.Editor editor=prefs.edit();
                if(n==inherit)editor.remove(scope+".psBios115");else editor.putInt(scope+".psBios115",n);
                editor.apply();
                notice("BIOS na próxima abertura. Salve no Memory Card antes de sair.");
                back.run();
            }).setNegativeButton("Voltar",(d,n)->back.run()).setOnCancelListener(d->back.run()).show();
    }
    @Override public boolean dispatchKeyEvent(KeyEvent event){
        if(ready&&session.x68!=null&&session.playing&&!editing&&!inMenu&&
            event.isFromSource(InputDevice.SOURCE_KEYBOARD)&&!ForjaGamepad.controller(event.getDevice(),event.getSource())&&session.x68.key(event))return true;
        if(ps1&&ready&&session.playing&&!inMenu&&!editing&&ForjaGamepad.controller(event.getDevice(),event.getSource())&&
            (psKey(event.getKeyCode())!=0||KeyEvent.isGamepadButton(event.getKeyCode()))){
            int port=padPort132(event,event.getAction()==KeyEvent.ACTION_DOWN&&event.getRepeatCount()==0&&!event.isCanceled());
            if(port==RetroPadRouter132.NONE)return true;
            if(port==RetroPadRouter132.TWO){
                int mask=psKey(event.getKeyCode());
                if(event.getAction()==KeyEvent.ACTION_DOWN&&!event.isCanceled())session.buttons2|=mask;
                else if(event.getAction()==KeyEvent.ACTION_UP||event.isCanceled())session.buttons2&=~mask;
                return true;
            }
        }
        if(disk&&session.playing&&ForjaGamepad.controller(event.getDevice(),event.getSource())&&(event.getKeyCode()==KeyEvent.KEYCODE_BUTTON_L1||event.getKeyCode()==KeyEvent.KEYCODE_BUTTON_R1)){
            String id="fds-pad:"+event.getDeviceId()+":"+event.getKeyCode();
            if(event.getAction()==KeyEvent.ACTION_DOWN&&!event.isCanceled())input.replace(id,event.getKeyCode()==KeyEvent.KEYCODE_BUTTON_L1?1024:2048);
            else input.release(id);
            return true;
        }
        if(ready&&!inMenu&&!editing&&session.playing&&overlay.gamepadKey(event))return true;
        return super.dispatchKeyEvent(event);
    }
    @Override public boolean dispatchGenericMotionEvent(MotionEvent event){
        if(ready&&session.x68!=null&&session.playing&&!editing&&!inMenu&&
                event.isFromSource(InputDevice.SOURCE_MOUSE))return session.x68.mouse(event);
        if(ps1&&ready&&session.playing&&!inMenu&&!editing&&event.getActionMasked()==MotionEvent.ACTION_MOVE&&
            event.isFromSource(InputDevice.SOURCE_JOYSTICK)&&ForjaGamepad.controller(event.getDevice(),event.getSource())){
            int port=padPort132(event,true);
            if(port==RetroPadRouter132.NONE)return true;
            float lx=psAxis132(event,MotionEvent.AXIS_X,false),ly=psAxis132(event,MotionEvent.AXIS_Y,false);
            int right=psAxes(psAxis132(event,MotionEvent.AXIS_Z,false),psAxis132(event,MotionEvent.AXIS_RZ,false));
            if(port==RetroPadRouter132.TWO){
                float x=psAxis132(event,MotionEvent.AXIS_HAT_X,false),y=psAxis132(event,MotionEvent.AXIS_HAT_Y,false);
                if(!analogPs){if(x==0)x=lx;if(y==0)y=ly;}
                session.axes2=(x<-.5?64:x>.5?128:0)|(y<-.5?16:y>.5?32:0)|
                    (psAxis132(event,MotionEvent.AXIS_LTRIGGER,true)>.5?4096:0)|(psAxis132(event,MotionEvent.AXIS_RTRIGGER,true)>.5?8192:0);
                session.left2=psAxes(lx,ly);session.right2=right;
                return true;
            }
            session.rightStick=right;
        }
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
        ending=true;if(padManager132!=null){padManager132.unregisterInputDeviceListener(padWatcher132);padManager132=null;}releaseImport109();session.close();super.onDestroy();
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
        overlay.setControlsVisible(false);overlay.setMenuOpen(true);overlay.refreshSkin("forja");
        overlay.setVisibility(View.VISIBLE);overlay.bringToFront();
    }
    private void resumeGame(){
        // Do not hide the overlay a second time while returning from a modal.
        // Restore its logical visibility as well as the Android view.
        slotPage=false;slotGeneration++;
        panel.setVisibility(View.GONE);shade.setVisibility(View.GONE);
        inMenu=false;
        overlay.setMenuOpen(false);overlay.refreshSkin("forja");overlay.refreshSkin("controls_show");overlay.refreshSkin("sound");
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
        fitPanel();showModal(shade,panel,true);overlay.bringToFront();panel.setVisibility(View.VISIBLE);panel.scrollTo(0,0);panel.requestFocus();
    }
    private void showControls(boolean show){controls=show;overlay.setControlsVisible(show);resumeGame();}
    private void edit(){
        pauseMenu();overlay.setMenuOpen(false);overlay.setVisibility(View.VISIBLE);overlay.edit();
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
        operation(()->session.saves.save(id,session.snapshot151()),"Estado salvo",refresh?()->slots(true):this::resumeGame);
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
            boolean[] occupied=new boolean[8],damaged=new boolean[8];
            for(int n=1;n<=7;n++){
                try{
                    RetroSaves.Pair pair=session.saves.current(n);
                    if(pair==null)continue;
                    occupied[n]=true;dates[n]=pair.state.lastModified();
                    images[n]=session.saves.preview127(pair);
                }catch(IOException|SecurityException e){damaged[n]=true;}
            }
            runOnUiThread(()->{
                if(ending||slotGeneration!=generation){
                    for(Bitmap image:images)if(image!=null)image.recycle();
                    return;
                }
                display(ForjaPanels.slots(this,saving,()->slots(true),()->slots(false),this::menu,this::imported109,(id,write)->{
                    boolean used=occupied[id],invalid=damaged[id];
                    ImageView image=new ImageView(this);
                    if(images[id]!=null)image.setImageBitmap(images[id]);else slotThumb(image);
                    LinearLayout card=ForjaPanels.card(image,id,prefs.getString(label(id),""),
                        invalid?"Índice inválido · preservado":dates[id]>0?
                            DateFormat.getDateTimeInstance(DateFormat.SHORT,DateFormat.SHORT).format(new Date(dates[id])):"Sem data",used||invalid);
                    boolean enabled=!invalid&&(write||used);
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
            .setAdapter(ForjaPanels.options(this,id==7?new String[]{"Exportar","Apagar"}:new String[]{"Exportar","Renomear","Apagar"},
                id==7?new String[]{"folder","close"}:new String[]{"folder","key","close"}),(d,i)->{
                if(i==0){pick109(id);return;}
                if(i==1&&id!=7){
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
    private static final String[] SCREEN109={"width109","height109","x109","y109","lock109"};
    private int[] screenValues109(String scope){
        int[] values={100,100,0,0,1};
        for(String level:new String[]{"global",system,game}){
            for(int i=0;i<values.length;i++)values[i]=prefs.getInt(level+"."+SCREEN109[i],values[i]);
            if(level.equals(scope))break;
        }
        return values;
    }
    private void screenEditor109(String scope){
        pauseMenu();
        int[] v=screenValues109(scope);
        Dialog window=new Dialog(this,android.R.style.Theme_Material_NoActionBar_Fullscreen);
        FrameLayout area=new FrameLayout(this);
        LinearLayout bar=new LinearLayout(this);
        bar.setBackgroundColor(0xcc111111);
        HorizontalScrollView scroll=new HorizontalScrollView(this);
        scroll.addView(bar);
        area.addView(scroll,new FrameLayout.LayoutParams(-1,-2,Gravity.BOTTOM));
        TextView status=new TextView(this);status.setTextColor(Color.WHITE);
        status.setPadding(12,8,12,8);status.setBackgroundColor(0xaa000000);
        area.addView(status);
        String[] actions={"Largura","−","+","Vincular","Restaurar","Herdar","Cancelar","Salvar"};
        Button[] buttons=new Button[actions.length];
        int[] axis={0};
        Runnable preview=()->{
            session.screen109=v.clone();
            session.worker.post(session::draw);
            status.setText("Arraste para mover   "+v[0]+"% × "+v[1]+"%   X "+v[2]+"%   Y "+v[3]+"%");
            buttons[0].setText(axis[0]==0?"Largura":"Altura");
            buttons[3].setText(v[4]==1?"Desvincular":"Vincular");
        };
        for(int i=0;i<actions.length;i++){
            int id=i;
            Button b=buttons[i]=new Button(this);
            b.setText(actions[i]);b.setTextColor(0xffffcc66);b.setAllCaps(false);
            bar.addView(b);
            b.setOnClickListener(view->{
                int a=axis[0];
                switch(id){
                    case 0:axis[0]=1-a;break;
                    case 1:case 2:{
                        int change=id==1?-5:5;
                        int other=1-a;
                        int next=v[a]+change;
                        int linked=Math.round((float)v[other]*next/v[a]);
                        if(next<25||next>200||v[4]==1&&(linked<25||linked>200))return;
                        v[a]=next;if(v[4]==1)v[other]=linked;break;
                    }
                    case 3:v[4]=1-v[4];break;
                    case 4:System.arraycopy(new int[]{100,100,0,0,1},0,v,0,5);break;
                    case 5:case 7:{
                        SharedPreferences.Editor e=prefs.edit();
                        for(int k=0;k<v.length;k++){
                            String key=scope+"."+SCREEN109[k];
                            if(id==5)e.remove(key);else e.putInt(key,v[k]);
                        }
                        e.apply();window.dismiss();return;
                    }
                    case 6:window.dismiss();return;
                }
                preview.run();
            });
        }
        float[] start=new float[4];
        area.setOnTouchListener((view,event)->{
            if(event.getActionMasked()==MotionEvent.ACTION_DOWN){
                start[0]=event.getX();start[1]=event.getY();start[2]=v[2];start[3]=v[3];
            }else if(event.getActionMasked()==MotionEvent.ACTION_MOVE){
                int x=Math.round(start[2]+100*(event.getX()-start[0])/view.getWidth());
                int y=Math.round(start[3]+100*(event.getY()-start[1])/view.getHeight());
                x=Math.max(-75,Math.min(75,x));y=Math.max(-75,Math.min(75,y));
                if(x!=v[2]||y!=v[3]){v[2]=x;v[3]=y;preview.run();}
            }
            return true;
        });
        window.setContentView(area);
        window.getWindow().setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(Color.TRANSPARENT));
        window.getWindow().clearFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
        window.setOnDismissListener(d->{if(!ending){apply();session.worker.post(session::draw);settings(scope);}});
        window.show();preview.run();
    }
    private void apply(){
        session.vibration=setting("psVibration",1)==1;
        session.screen109=screenValues109(game);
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
            if(key.equals("preset")){edit.remove(scope+".filter");if(ps1)edit.remove(scope+".psVideo");}
            edit.apply();apply();
            if(key.equals("psPlayers")){pads132.reset();session.clearAxes108();}
            if(key.equals("classicMode158")||key.equals("n64Video151")||key.equals("n64Effect153")||key.equals("psAnalog")||key.equals("psVideo")||key.equals("region")||key.equals("crop")||key.equals("palette")||key.equals("ram4")||key.equals("resolution"))notice("Ajuste aplicado na próxima abertura.");
            back.run();
        }).setOnCancelListener(d->back.run()).show();
    }
    private void settings(String scope){
        pauseMenu();Runnable back=()->settings(scope);
        boolean gb=system.equals("gb")||system.equals("gbc"),gba=system.equals("gba");
        String[] names={"Predefinição","Proporção","Filtro","Posição","Região ao abrir","Volume","Silenciar",
            "Velocidade","Perfis de controle","Controle físico","Botões e combinações","Botões disponíveis","Artes dos botões","Joystick digital","Diagnóstico","Bordas ao abrir","Paleta NES ao abrir","Padrão de controles","Sensibilidade do analógico","Zona morta do analógico","Editar layout dos controles","Editor de tela","BIOS do PlayStation","Jogadores locais","Vibração do DualShock","Perfil do N64 ao abrir","Efeitos no perfil Desempenho"};
        if(ps1){names[4]="Trocar disco";names[15]="Gráficos do PS1 ao abrir";names[16]="Controle do PS1 ao abrir";names[0]="Desempenho";}
        if(Classic158.supports(system)){
            names[4]="Trocar disco";
            names[15]="neo".equals(system)?"Modo do Neo Geo ao abrir":"Mouse pelo controle ao abrir";
        }
        if(n64){names[15]="Resolução interna ao abrir";names[16]="Memória ao abrir";}
        ArrayList<String> rows=new ArrayList<>(Arrays.asList(names));
        if(!n64){rows.remove(names[25]);rows.remove(names[26]);}
        if(!ps1){rows.remove(names[22]);rows.remove(names[23]);rows.remove(names[24]);}
        if(ps1){if(session.discCount<2)rows.remove(names[4]);}else if(n64)rows.remove(names[4]);else{rows.remove(names[18]);rows.remove(names[19]);}
        if(Classic158.supports(system)){
            if(session.discCount<2)rows.remove(names[4]);
            if(!"neo".equals(system)&&!"x68".equals(system))rows.remove(names[15]);
        }
        if(gb||gba){rows.remove(names[4]);rows.remove(names[15]);rows.remove(names[16]);}
        if(!system.equals("nes")&&!n64&&!ps1)rows.remove(names[16]);
        if(scope.equals(game))rows.remove(names[17]);else rows.remove(names[20]);
        String[] symbols={"flash","screen","screen","screen","globe","sound","mute","flash","folderopen","key",
            "key","eye","eye","key","settings","screen","chip","settings","key","key","settings","screen","chip","key","settings","screen","screen"};
        // Presentation order is independent of the stable dispatch indices below.
        int[][] sections={{0,7,25,26},{1,2,3,21,15},{5,6},{20,8,17,9,10,11,12,13,18,19,23,24},{4,16,22},{14}};
        String[] titles={"Desempenho","Vídeo e tela","Áudio","Controles e perfis","Sistema","Suporte"};
        ArrayList<String> visible=new ArrayList<>(rows);
        rows.clear();
        String[] rowIcons=new String[visible.size()],headers=new String[visible.size()];
        for(int k=0;k<sections.length;k++)for(int index:sections[k]){
            if(!visible.contains(names[index]))continue;
            headers[rows.size()]=titles[k];rowIcons[rows.size()]=symbols[index];rows.add(names[index]);
        }
        dialog(this).setTitle(scope.equals(game)?"Configurações do jogo":scope.equals(system)?system.toUpperCase(Locale.ROOT):"Configurações gerais")
            .setAdapter(ForjaPanels.options(this,rows.toArray(new String[0]),rowIcons,headers),(d,index)->{
                int i=Arrays.asList(names).indexOf(rows.get(index));
                switch(i){
                    case 26:choice(scope,"n64Effect153",names[i],new String[]{
                        "Reduzidos • padrão","Restaurar efeitos de cor","Restaurar efeitos de profundidade"},null,back);break;
                    case 25:choice(scope,"n64Video151",names[i],new String[]{
                        "Desempenho • padrão, efeitos reduzidos","Qualidade • efeitos completos","Compatibilidade • cópia de vídeo"},new int[]{1,0,2},back);break;
                    case 22:psBios(scope,back);break;
                    case 23:choice(scope,"psPlayers",names[i],new String[]{"Primeiro controle no jogador 1","Toque no jogador 1 e controle no jogador 2"},null,back);break;
                    case 24:choice(scope,"psVibration",names[i],new String[]{"Desligada","Ativada"},null,back);break;
                    case 21:screenEditor109(scope);break;
                    case 20:edit();break;
                    case 0:choice(scope,"preset",names[i],new String[]{"Leve • exibição reduzida","Padrão • pixels originais","Alta • suavização"},null,back);break;
                    case 1:choice(scope,"aspect",names[i],new String[]{"Original","4:3","Preenchimento","1:1","5:4","16:9","16:10"},null,back);break;
                    case 2:choice(scope,"filter",names[i],new String[]{"Original","Suavizado"},null,back);break;
                    case 3:choice(scope,"pos",names[i],new String[]{"Centro","Topo","Base"},null,back);break;
                    case 4:if(ps1||Classic158.supports(system)){
                        String[] discs=new String[session.discCount];
                        for(int n=0;n<discs.length;n++)discs[n]="Disco "+(n+1);
                        dialog(this).setTitle("Trocar disco").setItems(discs,(v,n)->operation(()->{
                            session.saves.battery(false);RetroNative.disc(n);
                        },discs[n]+" inserido",this::resumeGame)).setOnCancelListener(v->back.run()).show();
                        break;
                    }choice(scope,"region",names[i],new String[]{"Automática","NTSC","PAL"},null,back);break;
                    case 5:choice(scope,"volume",names[i],new String[]{"25%","50%","75%","100%"},new int[]{25,50,75,100},back);break;
                    case 6:choice(scope,"mute",names[i],new String[]{"Não","Sim"},null,back);break;
                    case 7:choice(scope,"speed",names[i],new String[]{"50%","75%","100%","125%","150%","200%"},new int[]{50,75,100,125,150,200},back);break;
                    case 18:choice(scope,"analogSensitivity108",names[i],new String[]{"50%","75%","100% (original)","125%","150%"},new int[]{50,75,100,125,150},back);break;
                    case 19:choice(scope,"analogDeadZone108",names[i],new String[]{"0% (original)","5%","10%","15%","20%","30%"},new int[]{0,5,10,15,20,30},back);break;
                    case 15:if(Classic158.supports(system)){choice(scope,"classicMode158",names[i],"neo".equals(system)?new String[]{"MVS · Arcade","AES · Doméstico"}:new String[]{"Desligado","Ligado"},null,back);break;}if(ps1){choice(scope,"psVideo",names[i],new String[]{"Leve • nativo sem dithering","Equilibrado • nativo","Qualidade • resolução dupla"},null,back);break;}if(n64){choice(scope,"resolution",names[i],new String[]{"320 × 240","640 × 480"},new int[]{1,2},back);break;}choice(scope,"crop",names[i],new String[]{"Padrão do núcleo","Sem corte","Cortar 12 linhas por lado"},null,back);break;
                    case 16:if(ps1){choice(scope,"psAnalog",names[i],new String[]{"Digital","DualShock"},null,back);break;}if(n64){choice(scope,"ram4",names[i],new String[]{"8 MB • Expansion Pak","4 MB • sem expansão"},null,back);break;}choice(scope,"palette",names[i],new String[]{"Original","RGB","PAL"},null,back);break;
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

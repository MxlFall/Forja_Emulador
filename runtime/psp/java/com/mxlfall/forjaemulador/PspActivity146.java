package com.mxlfall.forjaemulador;

import android.app.*;
import android.content.*;
import android.graphics.*;
import android.media.*;
import android.os.*;
import android.view.*;
import android.widget.*;
import com.mxlfall.forja.ForjaEngineOverlay;
import com.mxlfall.forja.ForjaPanels;
import static com.mxlfall.forja.ForjaPanels.gameDialog;
import static com.mxlfall.forja.ForjaVisual.*;
import com.mxlfall.forja.ForjaInputState;
import java.io.*;
import java.nio.*;
import java.nio.file.*;
import java.security.MessageDigest;
import java.util.Locale;

/** PSP is a separate runtime, reusing the Forja control editor rather than
 * the cartridge memory/BIOS path. Compiled only with the verified PSP payload. */
public final class PspActivity146 extends Activity implements SurfaceHolder.Callback {
    private PspTicket146 ticket;
    private HandlerThread thread;
    private Handler worker;
    private SurfaceHolder holder;
    private ForjaEngineOverlay overlay;
    private ForjaInputState input;
    private TextView loading;
    private FrameLayout root;
    private ScrollView panel;
    private View shade;
    private boolean slotPage,warned151;
    private volatile boolean software151;
    private SharedPreferences performancePrefs;
    private volatile int activeProfile157,reserveMs157;
    private volatile boolean limited157;
    private long lastDisplay157,interval157,samples157,previousUnderruns157,releasedUnderruns157;
    private void openCore157()throws IOException{
        int profile=software151?0:PspPerformance157.value(performancePrefs.getAll(),gameHash,PspPerformance157.PROFILE);
        PspNative145.open(core151,ticket.launch.source,system.getCanonicalFile(),ticket.storage.memoryStick,software151,profile);
        opened=true;
        activeProfile157=profile;
        PspNative145.av(av);
    }
    private void playbackSettings157(){
        java.util.Map<String,?> prefs=performancePrefs.getAll();
        reserveMs157=PspPerformance157.reserveMs(PspPerformance157.value(prefs,gameHash,PspPerformance157.AUDIO),activeProfile157);
        limited157=PspPerformance157.value(prefs,gameHash,PspPerformance157.DISPLAY)==1;
    }
    private long underruns157(){
        return releasedUnderruns157+(audio==null?0:audio.getUnderrunCount());
    }
    private volatile String phase151="launch";
    private volatile long video151,lit151,audio151,posted151,drawErrors151;
    private long lastReport151,started151;
    private long sampleStart154,coreNs154,drawNs154;
    private int runs154,draws154,skips154,primed154;
    private boolean skip154,cpuCanvas154;
    private final Object displayLock155=new Object();
    private int surfaceId155,attachedId155=-1,reads155;
    private boolean canvas155;
    private volatile String output155="aguardando tela";
    private volatile long direct155,saveMs155;
    private volatile long snapshotMs155;
    private Thread pendingSave155;
    private volatile String timings154="";
    private void sample154(long now){
        if(runs154>0&&now>sampleStart154){
            long total=underruns157();
            timings154=String.format(java.util.Locale.ROOT,
                " · %.1f exec/s · núcleo+leitura %.2f ms · desenho %.2f ms · leituras CPU %d · apresentações puladas %d · apresentação %.1f/s · áudio gerado %.1f%% · underruns no intervalo %d · na sessão %d",
                runs154*1e9/(now-sampleStart154),coreNs154/1e6/runs154,drawNs154/1e6/Math.max(1,draws154),
                reads155,skips154,draws154*1e9/(now-sampleStart154),samples157*50e9/(av[1]*(now-sampleStart154)),
                Math.max(0,total-previousUnderruns157),total);
        }
        samples157=0;previousUnderruns157=underruns157();
        sampleStart154=now;coreNs154=drawNs154=0;runs154=draws154=skips154=reads155=0;
    }
    private File core151;
    private void stage151(String stage){
        phase151=stage;
        ForjaDiagnostics116.record(this,"psp",stage);
    }
    private String report151(){
        return "Etapa="+phase151+" · "+(software151?"software / IR JIT":"GLES3 / JIT")+
            " · perfil="+PspPerformance157.PROFILES[activeProfile157]+" · apresentação="+(limited157?"até 30/s":"automática")+
            " · reserva de áudio="+reserveMs157+" ms"+
            " · execução="+frames+" · vídeo="+video151+" · amostras de vídeo com cor="+lit151+
            " · saída="+output155+" · GPU direta="+direct155+
            " · continuidade (captura/gravação ms)="+snapshotMs155+"/"+saveMs155+
            " · apresentados="+posted151+" · falhas de desenho="+drawErrors151+" · amostras="+audio151+
            timings154+" · continuidade="+restoredContinuation148+" · ms desde abertura="+(SystemClock.elapsedRealtime()-started151);
    }
    private void diagnostic151(){
        ForjaDiagnostics116.record(this,"psp",report151()+" · "+inputDiagnostic146());
        ForjaDiagnostics116.show(this,"psp");
    }
    private ResultReceiver result;
    private AudioManager manager;
    private AudioFocusRequest focus;
    private volatile int buttons,axesTouch,axesPad;
    private volatile boolean playing,ending;
    private boolean ready,resumed,windowFocus,surface,focusGranted,menu,editing,controls=true,busy;
    private final ByteBuffer pixels=PspNative145.pixels();
    private final IntBuffer pixelInts154=pixels.asIntBuffer();
    private final Rect target154=new Rect();
    private final int[] rgba=new int[480*272],geometry=new int[4];
    private final short[] pcm=new short[PspNative145.PCM];
    private final double[] av=new double[2];
    private Bitmap bitmap;
    private AudioTrack audio;
    private PspStates146 states;
    private File recovery147;
    private String gameHash,recoveryScope147;
    private File system;
    private long next,lastCheckpointAttempt=-1,lastAutoCheckpoint;
    private volatile long checkpoint;
    private volatile boolean restoredContinuation148;
    private volatile long frames;
    private boolean opened,allowContinue=true,muted;
    private final int[] codes={1,256,8,4,64,16,128,32,2,512,1024,2048};
    private final String[] ids={"a","b","start","select","left","up","right","down","x","y","l","r"};
    private final String[] names={"×","○","Start","Select","Esquerda","Cima","Direita","Baixo","□","△","L","R"};
    private final String[] art={"x_cruz","circulo","start","select","direcionais/esquerda","direcionais/cima","direcionais/direita","direcionais/baixo","quadrado","triangulo","l","r"};
    @Override public void onCreate(Bundle b){
        super.onCreate(b);result=getIntent().getParcelableExtra("ready");
        performancePrefs=getSharedPreferences("forja-console-v1",MODE_PRIVATE);
        started151=SystemClock.elapsedRealtime();
        ForjaDiagnostics116.begin(this,"psp","PSP / PPSSPP 1.20.4 "+(android.os.Process.is64Bit()?"64 bits":"32 bits"));
        try{ticket=PspTicket146.claim(getIntent().getStringExtra("pspTicket146"));}
        catch(Exception e){failure("Sessão PSP indisponível.");return;}
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        root=new FrameLayout(this);root.setBackgroundColor(Color.BLACK);
        SurfaceView view=new SurfaceView(this);holder=view.getHolder();holder.addCallback(this);
        root.addView(view,new FrameLayout.LayoutParams(-1,-1));
        input=new ForjaInputState((mask,down)->{if(down&&playing)buttons|=mask;else buttons&=~mask;});
        overlay=new ForjaEngineOverlay(this,"psp",getIntent().getStringExtra("id"),()->{if(editing&&!overlay.editing()){editing=false;sync();}});
        root.addView(overlay);View[] arrows=new View[4];
        int[][] xy={{54,12},{12,54},{148,10},{148,10},{10,54},{52,96},{94,54},{52,12},{96,54},{54,96},{12,156},{12,156}};
        for(int i=0;i<ids.length;i++){
            ImageView key=key(ids[i],names[i],(i<10?"07_playstation/":"06_nintendo/")+art[i]+".png");
            overlay.addControl(ids[i],names[i],key,i==2||i==3||i>=10?54:42,i==2||i==3||i>=10?26:42,i<3||i==8||i==9||i==11,xy[i][0],xy[i][1],100,75);
            if(i>=4&&i<=7)arrows[i-4]=key;
        }
        overlay.addJoystick(input,64,16,128,32,arrows,100,65);
        overlay.addGamepad(input,codes);overlay.enableHeldCombos(input,codes);
        overlay.connectAxes((x,y)->axesTouch=axis(x,y),(x,y)->axesPad=axis(x,y));
        ImageView menuKey=key("forja","Forja","14_forja/forja.png"),capture=key("capture","Captura","14_forja/captura_de_tela.png");
        menuKey.setOnClickListener(v->menu());capture.setOnClickListener(v->perform(this::capture,"Captura salva"));
        overlay.addLauncher("forja","Forja",menuKey,54,26,30,8);overlay.addLauncher("capture","Captura",capture,54,26,-30,8);
        overlay.setLauncherActions(menuKey,capture);
        ImageView quickSave=key("quick_save","Salvar rápido","13_vn_rpgm/salvar_slot.png"),quickLoad=key("quick_load","Carregar rápido","13_vn_rpgm/carregar_slot.png");
        quickSave.setOnClickListener(v->saveSlot(7));quickLoad.setOnClickListener(v->loadSlot(7));
        overlay.addControl("quick_save","Salvar rápido",quickSave,46,26,true,150,55);
        overlay.addControl("quick_load","Carregar rápido",quickLoad,46,26,false,150,55);
        overlay.setQuickActions(quickSave,quickLoad);overlay.refreshProfiles();overlay.setControlsVisible(true);overlay.setLaunchersVisible(true);
        shade=modalShade(this);root.addView(shade);
        panel=ForjaPanels.scroll(this);panel.setBackground(surface(this,BAR,6,0xff766340));
        panel.setVisibility(View.GONE);root.addView(panel);
        root.addOnLayoutChangeListener((v,x,y,r,bottom,ox,oy,or,ob)->{if(menu&&(r!=or||bottom!=ob))fit151();});
        loading=text(this,"Carregando PSP…\nToque para ver o diagnóstico",16,GOLD);
        loading.setGravity(Gravity.CENTER);loading.setOnClickListener(v->diagnostic151());
        root.addView(loading,new FrameLayout.LayoutParams(-1,-1));setContentView(root);
        manager=getSystemService(AudioManager.class);
        focus=new AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN).setAudioAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME).build()).setOnAudioFocusChangeListener(n->{focusGranted=n>0;sync();}).build();
        thread=new HandlerThread("Forja PSP",android.os.Process.THREAD_PRIORITY_DISPLAY);thread.start();worker=new Handler(thread.getLooper());worker.post(this::boot);
    }
    private ImageView key(String id,String name,String path){
        ImageView v=new ImageView(this);v.setContentDescription(name);v.setScaleType(ImageView.ScaleType.FIT_CENTER);
        Bitmap original=overlay.buttonImage(path);overlay.registerSkin(id,name,v,(b,gold)->{v.setImageBitmap(b==null?original:b);v.setColorFilter(gold?0xffffd27a:Color.WHITE);});return v;
    }
    private static int axis(float x,float y){return (Math.round(Math.max(-1,Math.min(1,x))*32767)<<16)|(Math.round(Math.max(-1,Math.min(1,y))*32767)&65535);}
    private static String hash(File f)throws Exception{
        MessageDigest md=MessageDigest.getInstance("SHA-256");
        try(InputStream in=new FileInputStream(f)){byte[] b=new byte[65536];int n;while((n=in.read(b))!=-1)md.update(b,0,n);}
        StringBuilder s=new StringBuilder();for(byte b:md.digest())s.append(String.format(Locale.ROOT,"%02x",b&255));return s.toString();
    }
    private void assetTree(String path,File target)throws IOException{
        if(ending)throw new InterruptedIOException("Abertura cancelada");
        if(!target.getAbsoluteFile().equals(target.getCanonicalFile()))throw new IOException("Asset redirecionado");
        String[] items=getAssets().list(path);
        if(items==null)throw new IOException("Assets PSP indisponíveis");
        if(items.length>0){if(!target.isDirectory()&&!target.mkdirs())throw new IOException("Pasta PSP indisponível");
            for(String n:items){if(n.contains("/")||n.equals(".")||n.equals(".."))throw new IOException();assetTree(path+"/"+n,new File(target,n));}}
        else try(InputStream in=getAssets().open(path);FileOutputStream out=new FileOutputStream(target)){byte[] b=new byte[65536];int n;while((n=in.read(b))!=-1)out.write(b,0,n);out.getFD().sync();}
    }
    private void awaitGuest()throws IOException{
        long until=SystemClock.elapsedRealtime()+60000;
        while(!ending&&SystemClock.elapsedRealtime()<until){
            advance(false);
            if(bitmap!=null&&PspNative145.ready())return;
            SystemClock.sleep(4);
        }
        if(!ending)throw new IOException("PSP guest did not complete boot");
    }
    private void boot(){
        stage151("Verificando "+ticket.launch.info.format);
        try{
            ticket.launch.recheck();gameHash=ticket.launch.hash;
            stage151("native-library");
            File lib=new File(getApplicationInfo().nativeLibraryDir,"libforja_psp.so").getCanonicalFile();
            core151=lib;String coreHash=hash(lib);
            stage151("assets");
            // Android can expose /data/user/0 as an alias of /data/data. Anchor
            // the asset-tree containment check to the canonical app-private root.
            system=new File(getFilesDir().getCanonicalFile(),"psp-system-"+coreHash);
            if(!system.equals(system.getCanonicalFile()))throw new IOException("PSP system directory redirected");
            if(!system.isDirectory()&&!system.mkdirs())throw new IOException("Assets PSP indisponíveis");
            File readyAsset=new File(system,"ready");
            if(!readyAsset.isFile()){assetTree("psp/system/PPSSPP",new File(system,"PPSSPP"));try(FileOutputStream f=new FileOutputStream(readyAsset)){f.write(1);f.getFD().sync();}}
            stage151("slots");
            states=new PspStates146(ticket.storage.slots,coreHash,gameHash);
            recoveryScope147=RecoveryScope147.key(ticket.storage.root,gameHash);
            recovery147=new File(getFilesDir().getCanonicalFile(),"recovery/psp/"+recoveryScope147);
            if(!recovery147.equals(recovery147.getCanonicalFile()))throw new IOException("Continuidade PSP redirecionada");
            if(!recovery147.isDirectory()&&!recovery147.mkdirs())throw new IOException("Continuidade PSP indisponível");
            stage151("native-open");
            openCore157();
            stage151("first-frame");
            awaitGuest();if(ending)return;
            stage151("continuation");
            File continued=new File(recovery147,"continue.state");
            if(!continued.isFile())continued=new File(ticket.storage.slots,"continue.state");
            // Automatic continuation is restricted to a state this installation created.
            if(continued.isFile()&&!getIntent().getBooleanExtra("restart128",false)){
                // Legacy trust is valid only for the old external checkpoint
                // found in this vault, never for an unscoped internal file.
                String trustKey=continued.getParentFile().equals(recovery147)?"vault147."+recoveryScope147:gameHash;
                String trusted=getSharedPreferences("psp-state-trust",0).getString(trustKey,"");
                if(!trusted.isEmpty()&&trusted.equals(hash(continued))){
                    try(PspBuffer164 memory=new PspBuffer164()){
                        ByteBuffer data=null;
                        try{data=states.codec.read(continued.getParentFile(),"continue.state",memory);}
                        catch(Exception invalid){
                            allowContinue=false;
                            android.util.Log.w("ForjaPsp146","Previous continuation incompatible; preserved");
                            runOnUiThread(()->notice("Continuidade incompatível preservada; jogo aberto normalmente."));
                        }
                        if(data!=null){
                            try{PspNative145.restore(data,data.remaining());advance(false);restoredContinuation148=true;}
                            catch(IOException invalid){
                                // Native restore may have partially mutated the guest. Never continue it.
                                allowContinue=false;
                                android.util.Log.w("ForjaPsp146","Previous continuation rejected; reopening cleanly");
                                PspNative145.close();opened=false;
                                if(bitmap!=null){bitmap.recycle();bitmap=null;}
                                if(ending)return;
                                openCore157();awaitGuest();if(ending)return;
                                runOnUiThread(()->notice("Continuidade incompatível preservada; jogo aberto normalmente."));
                            }
                        }
                    }
                }else{allowContinue=false;runOnUiThread(()->notice("Continuidade externa preservada; não será substituída automaticamente."));}
            }else if(continued.exists()){allowContinue=false;} // confirmed restart never silently replaces prior continuity
            stage151("Em execução");
            lastReport151=lastAutoCheckpoint=SystemClock.elapsedRealtime();
            runOnUiThread(()->{if(ending)return;ready=true;loading.setVisibility(View.GONE);if(result!=null){result.send(1,null);result=null;}if(getIntent().getBooleanExtra("slots",false)){menu=true;slots(false);}else sync();});
        }catch(Throwable e){
            String failedPhase=phase151;
            android.util.Log.e("ForjaPsp146","PSP boot failed at "+failedPhase,e);
            // Keep paths and native diagnostic details out of the UI/result receiver.
            runOnUiThread(()->failure("Não foi possível abrir PSP: "+e.getClass().getSimpleName(),failedPhase+" "+e.getClass().getSimpleName()));closeWorker();
        }
    }
    private void advance(boolean sound)throws IOException{
        int packed=axesTouch!=0?axesTouch:axesPad;
        long begin=System.nanoTime();
        // Always execute the guest and mix its audio. In direct mode the
        // expensive FBO readback is needed only for boot, probes and screenshots.
        boolean skip=sound&&lit151>0&&lastDisplay157!=0&&PspPerformance157.skip(
            skip154,limited157,begin-lastDisplay157,begin-next,Math.round(1_000_000_000d/av[0]));
        boolean read=!skip&&(software151||canvas155||!sound||lit151==0||frames%300==0);
        int n=PspNative145.run(sound?buttons:0,sound?packed>>16:0,sound?(short)packed:0,read,pixels,pcm,geometry);
        long rendered=System.nanoTime();
        if(sound){
            runs154++;coreNs154+=rendered-begin;
            samples157+=n;
            interval157=PspPerformance157.intervalNs(activeProfile157,n,av[1],av[0]);
            // If PPSSPP already combined refreshes, keep its GPU frame. No
            // readback is needed even when we predicted a skip before run().
            if(geometry[3]!=0&&!canvas155&&interval157>=30_000_000L)skip=false;
            skip154=skip;
            if(skip)skips154++;
        }
        if(!skip&&(geometry[2]!=0||geometry[3]!=0)){
            video151++;
            if(geometry[2]!=0){
                readBitmap155();
                if(sound)reads155++;
                for(int i=0;i<geometry[0]*geometry[1];i+=97)
                    if((rgba[i]&0x00f8f8f8)!=0){lit151++;break;}
            }
            long before=posted151;
            display155(geometry[2]!=0);
            if(sound&&posted151>before){
                draws154++;lastDisplay157=begin;drawNs154+=System.nanoTime()-rendered;
            }
        }
        audio151+=n;
        if(sound&&n>0&&!muted){
            if(audio==null){int hz=(int)av[1];int min=AudioTrack.getMinBufferSize(hz,AudioFormat.CHANNEL_OUT_STEREO,AudioFormat.ENCODING_PCM_16BIT);if(min<=0)throw new IOException("Áudio indisponível");
                audio=new AudioTrack.Builder().setAudioAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME).build()).setAudioFormat(new AudioFormat.Builder().setSampleRate(hz).setChannelMask(AudioFormat.CHANNEL_OUT_STEREO).setEncoding(AudioFormat.ENCODING_PCM_16BIT).build()).setBufferSizeInBytes(Math.max(min,hz/5*4)).setTransferMode(AudioTrack.MODE_STREAM).build();
                primed154=0;
            }
            // Prime in stereo samples. Never block on a full stopped track.
            int offset=0;
            while(offset<n){
                boolean running=audio.getPlayState()==AudioTrack.PLAYSTATE_PLAYING;
                int count=audio.write(pcm,offset,n-offset,running?AudioTrack.WRITE_BLOCKING:AudioTrack.WRITE_NON_BLOCKING);
                if(count<0||(running&&count==0))throw new IOException("Falha na saída de áudio PSP ("+count+")");
                offset+=count;
                if(!running){
                    primed154+=count;
                    if(count==0||primed154>=av[1]*2*reserveMs157/1000)audio.play();
                }
            }
        }
    }
    private void readBitmap155()throws IOException{
        int w=geometry[0],h=geometry[1];
        if(w<1||h<1||w>480||h>272)throw new IOException("Vídeo inválido");
        if(bitmap==null||bitmap.getWidth()!=w||bitmap.getHeight()!=h){
            if(bitmap!=null)bitmap.recycle();
            bitmap=Bitmap.createBitmap(w,h,Bitmap.Config.ARGB_8888);
        }
        pixelInts154.rewind();pixelInts154.get(rgba,0,w*h);
        bitmap.setPixels(rgba,0,w,0,0,w,h);
    }
    private void display155(boolean copied)throws IOException{
        synchronized(displayLock155){
            if(!surface||ending||!opened||!holder.getSurface().isValid())return;
            if(attachedId155!=surfaceId155){
                PspNative145.detach();
                attachedId155=surfaceId155;
                canvas155=cpuCanvas154=false;
            }
            if(!software151&&!canvas155){
                if(PspNative145.present(holder.getSurface())){
                    direct155++;posted151++;output155="GPU direta";return;
                }
                android.util.Log.w("ForjaPsp146","EGL presentation unavailable, using Canvas");
            }
            // Never bind EGL to a Surface already owned by Canvas. Retry
            // direct presentation only after Android creates a fresh Surface.
            canvas155=true;
            output155=software151?"software / Canvas":"GPU com cópia / Canvas";
            if(!copied&&!software151){PspNative145.screenshot(pixels);readBitmap155();reads155++;}
            draw();
        }
    }
    private void draw(){
        if(bitmap==null||holder==null||!holder.getSurface().isValid())return;
        Canvas c=null;try{
            if(!cpuCanvas154)try{c=holder.lockHardwareCanvas();}
            catch(IllegalStateException|UnsupportedOperationException unsupported){cpuCanvas154=true;}
            if(c==null)c=holder.lockCanvas();
            if(c==null)return;
            int w=c.getWidth(),h=c.getHeight();float scale=Math.min((float)w/bitmap.getWidth(),(float)h/bitmap.getHeight());int bw=(int)(bitmap.getWidth()*scale),bh=(int)(bitmap.getHeight()*scale);
            target154.set((w-bw)/2,(h-bh)/2,(w+bw)/2,(h+bh)/2);
            c.drawColor(Color.BLACK);c.drawBitmap(bitmap,null,target154,null);
        }catch(RuntimeException lost){drawErrors151++;}finally{if(c!=null)try{holder.unlockCanvasAndPost(c);posted151++;}catch(RuntimeException lost){drawErrors151++;}}
    }
    private final Runnable loop=new Runnable(){public void run(){
        if(!playing||ending||!opened)return;
        try{advance(true);frames++;long tick=SystemClock.elapsedRealtime();if(tick-lastReport151>=10000){
                sample154(System.nanoTime());lastReport151=tick;ForjaDiagnostics116.record(PspActivity146.this,"psp",report151());
                if(lit151==0&&!warned151){warned151=true;runOnUiThread(()->notice("Ainda sem imagem. No menu Forja, consulte Diagnóstico ou teste Vídeo por software."));}
            }
            if(tick-lastAutoCheckpoint>=120000){lastAutoCheckpoint=tick;checkpoint155(true);next=System.nanoTime();}
            long now=System.nanoTime();
            next=Math.max(now-interval157,next+interval157);
            worker.postDelayed(this,Math.max(0,(next-now)/1_000_000));
        }
        catch(Throwable e){android.util.Log.e("ForjaPsp146","PSP runtime loop failed",e);runOnUiThread(()->failure("Falha durante a execução PSP."));closeWorker();}
    }};
    private void sync(){
        if(worker==null||ending)return;
        boolean want=ready&&resumed&&windowFocus&&surface&&focusGranted&&!menu&&!editing&&!busy;
        if(want==playing)return;playing=want;
        if(!want){overlay.clearGamepad();overlay.resetJoystick();input.releaseAll();buttons=axesTouch=axesPad=0;}
        worker.post(()->{
            worker.removeCallbacks(loop);
            if(!want){
                if(runs154>0)sample154(System.nanoTime());
                if(audio!=null){
                    releasedUnderruns157=underruns157();
                    audio.pause();audio.flush();audio.release();audio=null;
                }
            }else if(playing&&!ending){
                playbackSettings157();
                next=System.nanoTime();runs154=0;sample154(next);skip154=false;lastDisplay157=0;
                lastReport151=SystemClock.elapsedRealtime();worker.post(loop);
            }
        });
    }
    @Override public void onResume(){super.onResume();resumed=true;if(manager!=null)focusGranted=manager.requestAudioFocus(focus)==AudioManager.AUDIOFOCUS_REQUEST_GRANTED;sync();}
    @Override public void onPause(){resumed=false;sync();if(manager!=null)manager.abandonAudioFocusRequest(focus);if(worker!=null)worker.post(this::checkpoint);super.onPause();}
    @Override public void onWindowFocusChanged(boolean focus){super.onWindowFocusChanged(focus);windowFocus=focus;if(focus)getWindow().getDecorView().setSystemUiVisibility(5894);sync();}
    @Override public void surfaceCreated(SurfaceHolder h){
        synchronized(displayLock155){surfaceId155++;surface=true;}
        sync();
    }
    @Override public void surfaceChanged(SurfaceHolder h,int format,int w,int height){
        if(worker!=null)worker.post(()->{
            if(opened&&bitmap!=null)try{display155(false);}
            catch(IOException e){drawErrors151++;android.util.Log.w("ForjaPsp146","PSP surface refresh",e);}
        });
    }
    @Override public void surfaceDestroyed(SurfaceHolder h){
        synchronized(displayLock155){surface=false;}
        sync();
        if(worker!=null)worker.post(()->{
            synchronized(displayLock155){
                if(opened&&!surface)try{PspNative145.detach();}
                catch(IOException e){android.util.Log.w("ForjaPsp146","PSP surface release",e);}
            }
        });
    }
    // Package-private, read-only evidence. No test hook can change input or
    // bypass controller authentication. Counters are safe on the test thread.
    boolean restoredContinuation148(){return restoredContinuation148;}
    long[] inputCounters146(){return new long[]{playing?1:0,buttons,frames};}
    // Read the UI lifecycle fields on the UI thread.
    String inputDiagnostic146(){
        return "ready="+ready+" resumed="+resumed+" windowFocus="+windowFocus+
            " surface="+surface+" audioFocus="+focusGranted+" playing="+playing+
            " menu="+menu+" editing="+editing+" busy="+busy+
            " buttons="+buttons+" frames="+frames;
    }
    @Override public boolean dispatchKeyEvent(KeyEvent e){return overlay!=null&&overlay.gamepadKey(e,playing)||super.dispatchKeyEvent(e);}
    @Override public boolean dispatchGenericMotionEvent(MotionEvent e){return overlay!=null&&overlay.gamepadMotion(e,playing)||super.dispatchGenericMotionEvent(e);}
    @Override public void onBackPressed(){
        if(ending)return;
        if(!ready||busy){
            gameDialog(this).setTitle("PlayStation Portable").setMessage("Etapa atual · "+phase151)
                .setPositiveButton("Aguardar",null).setNeutralButton("Diagnóstico",(d,i)->diagnostic151())
                .setNegativeButton("Sair",(d,i)->leave()).show();
        }else if(menu&&slotPage)menu();
        else if(menu)resumeGame();
        else menu();
    }
    private void fit151(){
        int w=root.getWidth(),h=root.getHeight();
        if(w>0&&h>0)panel.setLayoutParams(new FrameLayout.LayoutParams(menuWidth(this,w,!slotPage),menuHeight(this,h,!slotPage),Gravity.CENTER));
    }
    private void display151(View content,boolean slots){
        slotPage=slots;menu=true;sync();overlay.setControlsVisible(false);overlay.setMenuOpen(true);
        panel.removeAllViews();panel.addView(content);fit151();
        showModal(shade,panel,true);panel.setVisibility(View.VISIBLE);panel.scrollTo(0,0);panel.requestFocus();
    }
    private void menu(){
        if(!ready){if(!ending)diagnostic151();return;}
        if(busy||ending||editing)return;
        LinearLayout content=new LinearLayout(this);
        PspSettings157 settings=new PspSettings157(this,performancePrefs,gameHash,activeProfile157,software151,()->restart151(false));
        ForjaPanels.session(content,controls,muted,this::resumeGame,()->saveSlot(7),()->loadSlot(7),()->slots(true),
            ()->perform(this::capture,"Captura salva"),()->{controls=!controls;resumeGame();},
            ()->{muted=!muted;resumeGame();},this::edit156,
            new String[]{"Controles","Perfis de controle","Diagnóstico",software151?"Vídeo por GPU":"Vídeo por software","Configurações","Desempenho"},
            new String[]{"game","settings","info","chip","settings","flash"},
            new Runnable[]{this::controlTools156,overlay::showProfiles,this::diagnostic151,()->restart151(!software151),
                settings::settings,settings::performance},
            null,null,()->restart151(software151),()->gameDialog(this).setTitle("Sair do jogo?")
                .setPositiveButton("Sair",(d,i)->leave()).setNegativeButton("Cancelar",null).show());
        display151(content,false);
    }
    private void edit156(){
        editing=true;resumeGame();overlay.edit();editing=overlay.editing();sync();
    }
    private void controlTools156(){
        String[] names={"Editar layout dos controles","Botões disponíveis","Artes dos botões","Direcional e joystick",
            "Controle físico","Botões e combinações","Perfis de controle","Padrão do console","Padrão geral"};
        String[] icons={"game","eye","screen","game","key","flash","settings","chip","settings"};
        Runnable[] commands={this::edit156,overlay::showButtonVisibility,overlay::showSkins,overlay::showJoystickOptions,
            overlay::showGamepadMapping,overlay::showTouchCombos,overlay::showProfiles,
            ()->overlay.showControlDefaults(false),()->overlay.showControlDefaults(true)};
        gameDialog(this).setTitle("Controles • PlayStation Portable")
            .setAdapter(ForjaPanels.options(this,names,icons,new String[]{"Layout e aparência","Layout e aparência",
                "Layout e aparência","Layout e aparência","Mapeamento","Mapeamento","Perfis e padrões","Perfis e padrões","Perfis e padrões"}),
                (d,i)->commands[i].run()).setNegativeButton("Voltar",null).show();
    }
    private void restart151(boolean software){
        gameDialog(this).setTitle(software?"Reiniciar por software?":"Reiniciar com a GPU?")
            .setMessage("O jogo começará sem carregar a continuação. O progresso não salvo será perdido. Saves e slots serão preservados."+
                (software?" O modo por software é mais lento e vale só para esta sessão.":""))
            .setNegativeButton("Cancelar",null).setPositiveButton("Reiniciar",(d,i)->{
                busy=true;sync();panel.setVisibility(View.GONE);shade.setVisibility(View.GONE);loading.setVisibility(View.VISIBLE);
                worker.post(()->{
                    try{
                        finishSave155();
                        stage151("Reiniciando");allowContinue=false;
                        direct155=snapshotMs155=saveMs155=0;timings154="";
                        PspNative145.close();opened=false;
                        if(bitmap!=null){bitmap.recycle();bitmap=null;}
                        if(ending)return;
                        ticket.launch.recheck();software151=software;
                        frames=video151=audio151=lit151=posted151=drawErrors151=0;
                        restoredContinuation148=warned151=false;started151=SystemClock.elapsedRealtime();
                        releasedUnderruns157=previousUnderruns157=0;
                        openCore157();stage151("first-frame");awaitGuest();if(ending)return;
                        stage151("Em execução");lastReport151=lastAutoCheckpoint=SystemClock.elapsedRealtime();
                        runOnUiThread(()->{busy=false;loading.setVisibility(View.GONE);resumeGame();});
                    }catch(Throwable e){
                        runOnUiThread(()->failure("Não foi possível reiniciar o PSP.",phase151+" "+e.getClass().getSimpleName()));closeWorker();
                    }
                });
            }).show();
    }
    private void resumeGame(){
        panel.setVisibility(View.GONE);shade.setVisibility(View.GONE);
        overlay.setMenuOpen(false);overlay.setControlsVisible(controls);overlay.setLaunchersVisible(true);
        if(!focusGranted&&resumed)focusGranted=manager.requestAudioFocus(focus)==AudioManager.AUDIOFOCUS_REQUEST_GRANTED;
        slotPage=menu=false;sync();
    }
    private void slots(boolean save){
        menu=true;sync();
        LinearLayout content=ForjaPanels.slots(this,save,()->slots(true),()->slots(false),this::menu,(slot,write)->{
            // Slot contents are checked on the worker when loaded. Never read
            // a multi-megabyte state from the UI thread just to show a date.
            File pointer=new File(states.root,"slot-"+slot+".current");
            boolean used=pointer.isFile();
            if(used)try(DataInputStream in=new DataInputStream(Files.newInputStream(pointer.toPath(),LinkOption.NOFOLLOW_LINKS))){
                String base=pointer.length()<=128?in.readUTF():"";
                if(base.matches("slot-"+slot+"-[0-9a-f-]{36}"))pointer=new File(states.root,base+".state");
            }catch(IOException unavailable){ /* the load action reports invalid state */ }
            String when=used?java.text.DateFormat.getDateTimeInstance(java.text.DateFormat.SHORT,java.text.DateFormat.SHORT).format(new java.util.Date(pointer.lastModified())):"";
            LinearLayout card=ForjaPanels.card(new ImageView(this),slot,"",when,used);
            card.setBackground(press(this,PANEL,4,0xff655a44));card.setFocusable(true);
            card.setOnClickListener(v->{if(write)saveSlot(slot);else if(used)loadSlot(slot);else notice("Slot vazio.");});
            return card;
        });
        display151(content,true);
    }
    private void saveSlot(int slot){
        if(!ready||busy||ending)return;menu=true;sync();
        gameDialog(this).setTitle("Salvar slot "+slot+"?").setMessage("Se estiver ocupado, o estado anterior será substituído. O save normal do jogo será mantido.").setPositiveButton("Salvar",(d,n)->perform(()->{
            try(PspBuffer164 memory=new PspBuffer164()){states.write(slot,snapshot(memory),true);}
        },"Slot salvo")).setNegativeButton("Cancelar",(d,n)->resumeGame()).setOnCancelListener(d->resumeGame()).show();
    }
    private void loadSlot(int slot){
        if(!ready||busy||ending)return;menu=true;sync();
        gameDialog(this).setTitle("Carregar slot "+slot+"?").setMessage("Carregue somente estados de origem confiável. O progresso em memória será substituído.").setPositiveButton("Carregar",(d,n)->perform(()->{
            finishSave155();
            try(PspBuffer164 memory=new PspBuffer164()){
                ByteBuffer data=states.read(slot,memory);
                PspNative145.restore(data,data.remaining());
            }
            advance(false);
        },"Slot carregado")).setNegativeButton("Cancelar",(d,n)->resumeGame()).setOnCancelListener(d->resumeGame()).show();
    }
    private ByteBuffer snapshot(PspBuffer164 memory)throws IOException{
        finishSave155();
        android.util.Log.i("ForjaPsp146","State size begin");
        int n=PspNative145.stateSize();
        android.util.Log.i("ForjaPsp146","State size complete ("+n+" bytes); capture begin");
        ByteBuffer b=memory.allocate(n);
        try{PspNative145.capture(b,n);}
        catch(IOException failure){android.util.Log.w("ForjaPsp146","State capture rejected: "+failure.getMessage());throw failure;}
        android.util.Log.i("ForjaPsp146","State capture complete");return b;
    }
    // One immutable native snapshot at a time. Never queue state buffers on
    // memory-constrained devices, and drain the writer before leaving the game.
    private void finishSave155(){
        Thread writer=pendingSave155;
        if(writer==null)return;
        boolean interrupted=false;
        while(writer.isAlive())try{writer.join();}catch(InterruptedException e){interrupted=true;}
        pendingSave155=null;
        if(interrupted)Thread.currentThread().interrupt();
    }
    private void checkpoint(){checkpoint155(false);}
    private void checkpoint155(boolean periodic){
        if(periodic&&pendingSave155!=null&&pendingSave155.isAlive())return;
        finishSave155();
        if(!opened||!allowContinue||lit151==0||frames==checkpoint||frames==lastCheckpointAttempt||states==null||frames==0)return;
        final long at=frames;
        lastCheckpointAttempt=at;
        PspBuffer164 memory=new PspBuffer164();
        boolean handedOff=false;
        try{
            long start=SystemClock.elapsedRealtime();
            ByteBuffer state=snapshot(memory).asReadOnlyBuffer();
            snapshotMs155=SystemClock.elapsedRealtime()-start;saveMs155=-1;
            if(!periodic){writeSave155(state,at);return;}
            pendingSave155=new Thread(()->{
                try{writeSave155(state,at);}
                finally{memory.close();}
            },"Forja PSP checkpoint");
            pendingSave155.start();
            handedOff=true;
        }catch(Throwable e){saveFailed155(e);}
        finally{if(!handedOff)memory.close();}
    }
    private void writeSave155(ByteBuffer state,long at){
        long start=SystemClock.elapsedRealtime();
        try{
            states.codec.write(recovery147,"continue.state",state);
            String signed=hash(new File(recovery147,"continue.state"));
            if(!getSharedPreferences("psp-state-trust",0).edit().putString("vault147."+recoveryScope147,signed).commit())
                throw new IOException("PSP checkpoint trust not committed");
            checkpoint=at;
            saveMs155=SystemClock.elapsedRealtime()-start;
        }catch(Throwable e){saveFailed155(e);}
    }
    private void saveFailed155(Throwable e){
        android.util.Log.w("ForjaPsp146","Checkpoint failed: "+e.getClass().getSimpleName());
        runOnUiThread(()->notice("Continuidade PSP não gravada; saves normais e slots preservados."));
    }
    private void capture()throws IOException{
        if(bitmap==null||ticket.capture==null||!ticket.capture.equals(ticket.capture.getCanonicalFile())||!ticket.capture.isDirectory())throw new IOException("Pasta de capturas indisponível");
        if(!software151){PspNative145.screenshot(pixels);readBitmap155();}
        File target=File.createTempFile("PSP-",".png",ticket.capture);
        try(FileOutputStream out=new FileOutputStream(target)){if(!bitmap.compress(Bitmap.CompressFormat.PNG,100,out))throw new IOException("Captura não gravada");out.getFD().sync();}
        catch(IOException e){target.delete();throw e;}
    }
    interface Operation{void run()throws Exception;}
    private void perform(Operation op,String message){
        if(!ready||busy||ending)return;busy=true;sync();worker.post(()->{try{op.run();runOnUiThread(()->{busy=false;notice(message);resumeGame();});}
            catch(Throwable e){runOnUiThread(()->{busy=false;notice("Operação não concluída: "+e.getClass().getSimpleName());resumeGame();});}});
    }
    private void notice(String msg){if(!ending)Toast.makeText(this,msg,Toast.LENGTH_LONG).show();}
    private void failure(String msg){failure(msg,"activity");}
    private void failure(String msg,String diagnostic){if(ending)return;ready=false;sync();ForjaDiagnostics116.record(this,"psp","Falha "+diagnostic+" · "+report151());if(result!=null){Bundle details=new Bundle();details.putString("pspBoot",diagnostic);result.send(0,details);result=null;}gameDialog(this).setTitle("PSP").setMessage(msg).setNeutralButton("Diagnóstico",(d,n)->{loadingAfterFailure151();diagnostic151();}).setPositiveButton("Voltar",(d,n)->leave()).setOnCancelListener(d->leave()).show();}
    private void loadingAfterFailure151(){
        if(loading==null){loading=text(this,"Voltar",16,GOLD);setContentView(loading);}
        loading.setVisibility(View.VISIBLE);loading.setText("Não foi possível abrir o PSP. Toque para sair.");
        loading.setOnClickListener(v->leave());loading.bringToFront();
    }
    private void leave(){if(ending)return;ending=true;playing=false;if(result!=null){result.send(0,null);result=null;}if(worker==null||!worker.post(()->{checkpoint();closeWorker();runOnUiThread(this::finish);}))finish();}
    private void closeWorker(){
        finishSave155();
        if(thread!=null){worker.removeCallbacks(loop);if(audio!=null){try{audio.release();}catch(RuntimeException e){android.util.Log.w("ForjaPsp146","Audio release failed");}finally{audio=null;}}if(opened){android.util.Log.i("ForjaPsp146","Native close begin");try{PspNative145.close();}catch(Exception failure){android.util.Log.w("ForjaPsp146","Native close failed: "+failure.getClass().getSimpleName());}opened=false;android.util.Log.i("ForjaPsp146","Native close complete");}if(bitmap!=null){bitmap.recycle();bitmap=null;}try{if(ticket!=null)ticket.close();}catch(Exception ignored){}thread.quitSafely();}
    }
    @Override protected void onDestroy(){if(overlay!=null)overlay.stopGamepad();if(!ending){ending=true;playing=false;if(worker!=null)worker.post(()->{checkpoint();closeWorker();});else if(ticket!=null)try{ticket.close();}catch(Exception ignored){}}super.onDestroy();}
}

package com.mxlfall.forjaemulador;

import android.app.*;
import android.content.*;
import android.graphics.*;
import android.media.*;
import android.os.*;
import android.view.*;
import android.widget.*;
import com.mxlfall.forja.ForjaEngineOverlay;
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
    private ResultReceiver result;
    private AudioManager manager;
    private AudioFocusRequest focus;
    private volatile int buttons,axesTouch,axesPad;
    private volatile boolean playing,ending;
    private boolean ready,resumed,windowFocus,surface,focusGranted,menu,editing,controls=true,busy;
    private final ByteBuffer pixels=PspNative145.pixels();
    private final int[] rgba=new int[480*272],geometry=new int[3];
    private final short[] pcm=new short[8192];
    private final double[] av=new double[2];
    private Bitmap bitmap;
    private AudioTrack audio;
    private PspStates146 states;
    private File recovery147;
    private String gameHash,recoveryScope147;
    private File system;
    private long next,checkpoint,lastCheckpointAttempt=-1,lastAutoCheckpoint;
    private volatile boolean restoredContinuation148;
    private volatile long frames;
    private boolean opened,allowContinue=true,muted;
    private final int[] codes={1,256,8,4,64,16,128,32,2,512,1024,2048};
    private final String[] ids={"a","b","start","select","left","up","right","down","x","y","l","r"};
    private final String[] names={"×","○","Start","Select","Esquerda","Cima","Direita","Baixo","□","△","L","R"};
    private final String[] art={"x_cruz","circulo","start","select","direcionais/esquerda","direcionais/cima","direcionais/direita","direcionais/baixo","quadrado","triangulo","l","r"};
    @Override public void onCreate(Bundle b){
        super.onCreate(b);result=getIntent().getParcelableExtra("ready");
        try{ticket=PspTicket146.claim(getIntent().getStringExtra("pspTicket146"));}
        catch(Exception e){failure("Sessão PSP indisponível.");return;}
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        FrameLayout root=new FrameLayout(this);root.setBackgroundColor(Color.BLACK);
        SurfaceView view=new SurfaceView(this);holder=view.getHolder();holder.addCallback(this);
        root.addView(view,new FrameLayout.LayoutParams(-1,-1));
        input=new ForjaInputState((mask,down)->{if(down&&playing)buttons|=mask;else buttons&=~mask;});
        overlay=new ForjaEngineOverlay(this,"psp",getIntent().getStringExtra("id"),()->{if(editing&&!overlay.editing()){editing=false;sync();}});
        root.addView(overlay);View[] arrows=new View[4];
        int[][] xy={{54,12},{12,54},{148,10},{148,10},{10,54},{52,96},{94,54},{52,12},{96,54},{54,96},{12,156},{12,156}};
        for(int i=0;i<ids.length;i++){
            ImageView key=key(ids[i],names[i],(i<10?"07_playstation/":"06_nintendo/")+art[i]+".png");
            overlay.addControl(ids[i],names[i],key,i==2||i==3?54:42,i==2||i==3?26:42,i<2||i==8||i==9||i==11,xy[i][0],xy[i][1],100,75);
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
        loading=new TextView(this);loading.setTextColor(0xffffd27a);loading.setText("Carregando PSP…");loading.setGravity(Gravity.CENTER);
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
        String phase="launch";
        try{
            ticket.launch.recheck();gameHash=ticket.launch.hash;
            phase="native-library";
            File lib=new File(getApplicationInfo().nativeLibraryDir,"libforja_psp.so").getCanonicalFile();
            String coreHash=hash(lib);
            phase="assets";
            // Android can expose /data/user/0 as an alias of /data/data. Anchor
            // the asset-tree containment check to the canonical app-private root.
            system=new File(getFilesDir().getCanonicalFile(),"psp-system-"+coreHash);
            if(!system.equals(system.getCanonicalFile()))throw new IOException("PSP system directory redirected");
            if(!system.isDirectory()&&!system.mkdirs())throw new IOException("Assets PSP indisponíveis");
            File readyAsset=new File(system,"ready");
            if(!readyAsset.isFile()){assetTree("psp/system/PPSSPP",new File(system,"PPSSPP"));try(FileOutputStream f=new FileOutputStream(readyAsset)){f.write(1);f.getFD().sync();}}
            phase="slots";
            states=new PspStates146(ticket.storage.slots,coreHash,gameHash);
            recoveryScope147=RecoveryScope147.key(ticket.storage.root,gameHash);
            recovery147=new File(getFilesDir().getCanonicalFile(),"recovery/psp/"+recoveryScope147);
            if(!recovery147.equals(recovery147.getCanonicalFile()))throw new IOException("Continuidade PSP redirecionada");
            if(!recovery147.isDirectory()&&!recovery147.mkdirs())throw new IOException("Continuidade PSP indisponível");
            phase="native-open";
            PspNative145.open(lib,ticket.launch.source,system.getCanonicalFile(),ticket.storage.memoryStick,false);opened=true;PspNative145.av(av);
            phase="first-frame";
            awaitGuest();if(ending)return;
            phase="continuation";
            File continued=new File(recovery147,"continue.state");
            if(!continued.isFile())continued=new File(ticket.storage.slots,"continue.state");
            // Automatic continuation is restricted to a state this installation created.
            if(continued.isFile()&&!getIntent().getBooleanExtra("restart128",false)){
                // Legacy trust is valid only for the old external checkpoint
                // found in this vault, never for an unscoped internal file.
                String trustKey=continued.getParentFile().equals(recovery147)?"vault147."+recoveryScope147:gameHash;
                String trusted=getSharedPreferences("psp-state-trust",0).getString(trustKey,"");
                if(!trusted.isEmpty()&&trusted.equals(hash(continued))){
                    ByteBuffer data=null;
                    try{data=states.codec.read(continued.getParentFile(),"continue.state");}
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
                            PspNative145.open(lib,ticket.launch.source,system.getCanonicalFile(),ticket.storage.memoryStick,false);
                            opened=true;PspNative145.av(av);awaitGuest();if(ending)return;
                            runOnUiThread(()->notice("Continuidade incompatível preservada; jogo aberto normalmente."));
                        }
                    }
                }else{allowContinue=false;runOnUiThread(()->notice("Continuidade externa preservada; não será substituída automaticamente."));}
            }else if(continued.exists()){allowContinue=false;} // confirmed restart never silently replaces prior continuity
            lastAutoCheckpoint=SystemClock.elapsedRealtime();
            runOnUiThread(()->{if(ending)return;ready=true;loading.setVisibility(View.GONE);if(result!=null){result.send(1,null);result=null;}if(getIntent().getBooleanExtra("slots",false)){menu=true;slots(false);}else sync();});
        }catch(Throwable e){
            String failedPhase=phase;
            android.util.Log.e("ForjaPsp146","PSP boot failed at "+failedPhase,e);
            // Keep paths and native diagnostic details out of the UI/result receiver.
            runOnUiThread(()->failure("Não foi possível abrir PSP: "+e.getClass().getSimpleName(),failedPhase+" "+e.getClass().getSimpleName()));closeWorker();
        }
    }
    private void advance(boolean sound)throws IOException{
        int packed=axesTouch!=0?axesTouch:axesPad;
        int n=PspNative145.run(sound?buttons:0,sound?packed>>16:0,sound?(short)packed:0,true,pixels,pcm,geometry);
        if(geometry[2]!=0){int w=geometry[0],h=geometry[1];if(w<1||h<1||w>480||h>272)throw new IOException("Vídeo inválido");
            if(bitmap==null||bitmap.getWidth()!=w||bitmap.getHeight()!=h){if(bitmap!=null)bitmap.recycle();bitmap=Bitmap.createBitmap(w,h,Bitmap.Config.ARGB_8888);}
            pixels.asIntBuffer().get(rgba,0,w*h);bitmap.setPixels(rgba,0,w,0,0,w,h);draw();}
        if(sound&&n>0&&!muted){
            if(audio==null){int hz=(int)av[1];int min=AudioTrack.getMinBufferSize(hz,AudioFormat.CHANNEL_OUT_STEREO,AudioFormat.ENCODING_PCM_16BIT);if(min<=0)throw new IOException("Áudio indisponível");
                audio=new AudioTrack.Builder().setAudioAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME).build()).setAudioFormat(new AudioFormat.Builder().setSampleRate(hz).setChannelMask(AudioFormat.CHANNEL_OUT_STEREO).setEncoding(AudioFormat.ENCODING_PCM_16BIT).build()).setBufferSizeInBytes(Math.max(min,hz/5)*4).setTransferMode(AudioTrack.MODE_STREAM).build();audio.play();}
            audio.write(pcm,0,n,AudioTrack.WRITE_NON_BLOCKING);}
    }
    private void draw(){
        if(bitmap==null||holder==null||!holder.getSurface().isValid())return;
        Canvas c=null;try{c=holder.lockCanvas();if(c==null)return;int w=c.getWidth(),h=c.getHeight();float scale=Math.min((float)w/bitmap.getWidth(),(float)h/bitmap.getHeight());int bw=(int)(bitmap.getWidth()*scale),bh=(int)(bitmap.getHeight()*scale);
            c.drawColor(Color.BLACK);c.drawBitmap(bitmap,null,new Rect((w-bw)/2,(h-bh)/2,(w+bw)/2,(h+bh)/2),null);
        }catch(RuntimeException ignored){}finally{if(c!=null)try{holder.unlockCanvasAndPost(c);}catch(RuntimeException ignored){}}
    }
    private final Runnable loop=new Runnable(){public void run(){
        if(!playing||ending||!opened)return;
        try{advance(true);frames++;long tick=SystemClock.elapsedRealtime();if(tick-lastAutoCheckpoint>=120000){lastAutoCheckpoint=tick;checkpoint();next=System.nanoTime();}long interval=(long)(1_000_000_000d/av[0]);long now=System.nanoTime();next=Math.max(now-interval,next+interval);worker.postDelayed(this,Math.max(0,(next-now)/1_000_000));}
        catch(Throwable e){android.util.Log.e("ForjaPsp146","PSP runtime loop failed",e);runOnUiThread(()->failure("Falha durante a execução PSP."));closeWorker();}
    }};
    private void sync(){
        if(worker==null||ending)return;
        boolean want=ready&&resumed&&windowFocus&&surface&&focusGranted&&!menu&&!editing&&!busy;
        if(want==playing)return;playing=want;
        if(!want){overlay.clearGamepad();overlay.resetJoystick();input.releaseAll();buttons=axesTouch=axesPad=0;}
        worker.post(()->{worker.removeCallbacks(loop);if(playing){next=System.nanoTime();worker.post(loop);}else if(audio!=null){audio.pause();audio.flush();audio.release();audio=null;}});
    }
    @Override public void onResume(){super.onResume();resumed=true;if(manager!=null)focusGranted=manager.requestAudioFocus(focus)==AudioManager.AUDIOFOCUS_REQUEST_GRANTED;sync();}
    @Override public void onPause(){resumed=false;sync();if(manager!=null)manager.abandonAudioFocusRequest(focus);if(worker!=null)worker.post(this::checkpoint);super.onPause();}
    @Override public void onWindowFocusChanged(boolean focus){super.onWindowFocusChanged(focus);windowFocus=focus;if(focus)getWindow().getDecorView().setSystemUiVisibility(5894);sync();}
    @Override public void surfaceCreated(SurfaceHolder h){surface=true;sync();}
    @Override public void surfaceChanged(SurfaceHolder h,int format,int w,int height){if(worker!=null)worker.post(this::draw);}
    @Override public void surfaceDestroyed(SurfaceHolder h){surface=false;sync();}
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
    @Override public void onBackPressed(){if(ready)menu();else leave();}
    private void menu(){
        if(!ready||busy||ending||menu||editing)return;menu=true;sync();
        new AlertDialog.Builder(this).setTitle("Forja • PSP").setItems(new String[]{"Continuar","Salvar slot","Carregar slot","Captura de tela","Mostrar / ocultar controles","Editar controles","Perfis de controle","Controle físico","Volume","Sair"},(d,i)->{
            switch(i){case 0:resumeGame();break;case 1:slots(true);break;case 2:slots(false);break;case 3:perform(this::capture,"Captura salva");break;case 4:controls=!controls;overlay.setControlsVisible(controls);resumeGame();break;case 5:menu=false;editing=true;overlay.edit();sync();break;case 6:overlay.showProfiles();resumeGame();break;case 7:overlay.showGamepadMapping();resumeGame();break;case 8:muted=!muted;resumeGame();break;case 9:leave();break;}
        }).setOnCancelListener(d->resumeGame()).show();
    }
    private void resumeGame(){menu=false;sync();}
    private void slots(boolean save){
        menu=true;sync();String[] labels=new String[]{"Slot 1","Slot 2","Slot 3","Slot 4","Slot 5","Slot 6","Slot rápido"};
        new AlertDialog.Builder(this).setTitle(save?"Salvar progresso":"Carregar progresso").setItems(labels,(d,i)->{if(save)saveSlot(i+1);else loadSlot(i+1);}).setOnCancelListener(d->resumeGame()).show();
    }
    private void saveSlot(int slot){
        if(!ready||busy||ending)return;menu=true;sync();
        new AlertDialog.Builder(this).setTitle("Salvar slot "+slot+"?").setMessage("Se estiver ocupado, o estado anterior será substituído. O save normal do jogo será mantido.").setPositiveButton("Salvar",(d,n)->perform(()->states.write(slot,snapshot(),true),"Slot salvo")).setNegativeButton("Cancelar",(d,n)->resumeGame()).setOnCancelListener(d->resumeGame()).show();
    }
    private void loadSlot(int slot){
        if(!ready||busy||ending)return;menu=true;sync();
        new AlertDialog.Builder(this).setTitle("Carregar slot "+slot+"?").setMessage("Carregue somente estados de origem confiável. O progresso em memória será substituído.").setPositiveButton("Carregar",(d,n)->perform(()->{ByteBuffer data=states.read(slot);PspNative145.restore(data,data.remaining());advance(false);},"Slot carregado")).setNegativeButton("Cancelar",(d,n)->resumeGame()).setOnCancelListener(d->resumeGame()).show();
    }
    private ByteBuffer snapshot()throws IOException{
        android.util.Log.i("ForjaPsp146","State size begin");
        int n=PspNative145.stateSize();
        android.util.Log.i("ForjaPsp146","State size complete ("+n+" bytes); capture begin");
        ByteBuffer b=ByteBuffer.allocateDirect(n);
        try{PspNative145.capture(b,n);}
        catch(IOException failure){android.util.Log.w("ForjaPsp146","State capture rejected: "+failure.getMessage());throw failure;}
        android.util.Log.i("ForjaPsp146","State capture complete");return b;
    }
    private void checkpoint(){
        if(!opened||!allowContinue||frames==checkpoint||frames==lastCheckpointAttempt||states==null||frames==0)return;
        lastCheckpointAttempt=frames;
        try{android.util.Log.i("ForjaPsp146","Checkpoint begin");states.codec.write(recovery147,"continue.state",snapshot());String signed=hash(new File(recovery147,"continue.state"));if(!getSharedPreferences("psp-state-trust",0).edit().putString("vault147."+recoveryScope147,signed).commit())throw new IOException("PSP checkpoint trust not committed");checkpoint=frames;android.util.Log.i("ForjaPsp146","Checkpoint complete");}
        catch(Throwable e){android.util.Log.w("ForjaPsp146","Checkpoint failed: "+e.getClass().getSimpleName());runOnUiThread(()->notice("Continuidade PSP não gravada; saves normais e slots preservados."));}
    }
    private void capture()throws IOException{
        if(bitmap==null||ticket.capture==null||!ticket.capture.equals(ticket.capture.getCanonicalFile())||!ticket.capture.isDirectory())throw new IOException("Pasta de capturas indisponível");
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
    private void failure(String msg,String diagnostic){if(ending)return;ready=false;sync();if(result!=null){Bundle details=new Bundle();details.putString("pspBoot",diagnostic);result.send(0,details);result=null;}new AlertDialog.Builder(this).setTitle("PSP").setMessage(msg).setPositiveButton("Voltar",(d,n)->leave()).setOnCancelListener(d->leave()).show();}
    private void leave(){if(ending)return;ending=true;playing=false;if(result!=null){result.send(0,null);result=null;}if(worker==null||!worker.post(()->{checkpoint();closeWorker();runOnUiThread(this::finish);}))finish();}
    private void closeWorker(){
        if(thread!=null){worker.removeCallbacks(loop);if(audio!=null){try{audio.release();}catch(RuntimeException e){android.util.Log.w("ForjaPsp146","Audio release failed");}finally{audio=null;}}if(opened){android.util.Log.i("ForjaPsp146","Native close begin");try{PspNative145.close();}catch(Exception failure){android.util.Log.w("ForjaPsp146","Native close failed: "+failure.getClass().getSimpleName());}opened=false;android.util.Log.i("ForjaPsp146","Native close complete");}if(bitmap!=null){bitmap.recycle();bitmap=null;}try{if(ticket!=null)ticket.close();}catch(Exception ignored){}thread.quitSafely();}
    }
    @Override protected void onDestroy(){if(overlay!=null)overlay.stopGamepad();if(!ending){ending=true;playing=false;if(worker!=null)worker.post(()->{checkpoint();closeWorker();});else if(ticket!=null)try{ticket.close();}catch(Exception ignored){}}super.onDestroy();}
}

package com.mxlfall.forjaemulador;

import android.app.*;
import android.content.*;
import android.content.res.Configuration;
import android.graphics.drawable.GradientDrawable;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Rect;
import java.nio.ByteBuffer;
import android.os.*;
import android.view.*;
import android.widget.*;
import java.io.*;
import java.nio.file.Files;
import java.util.*;
import java.util.concurrent.*;
import javax.microedition.rms.RecordStore;
import static com.mxlfall.forjaemulador.Midp161.*;

/** Host owns the screen, keypad and one bounded RMS file. Never loads JAR classes. */
public final class MidletActivity161 extends Activity implements SurfaceHolder.Callback,ServiceConnection {
    private static final int[][] MODES={{240,320},{320,240},{176,220},{128,160},{360,640},{640,360}};
    private final Handler ui=new Handler(Looper.getMainLooper());
    private final ExecutorService io=Executors.newSingleThreadExecutor();
    private final Set<Integer> pressed=new HashSet<>();
    private IBinder remote;
    private SurfaceView screen;
    private volatile boolean surfaceReady,rendered;
    private ByteBuffer pixels;
    private Bitmap video;
    private final Rect bounds=new Rect();
    private FrameLayout root;
    private LinearLayout directions,numbers,tools;
    private final Bitmap[] icons=new Bitmap[2];
    private boolean capturing;
    private volatile boolean failed;
    private int launchStage;
    private final int[] scan=new int[640];
    private FrameLayout viewport;
    private TextView status;
    private ResultReceiver ready;
    private File home,store;
    private ParcelFileDescriptor jar;
    private byte[] rms;
    private volatile boolean closed;
    private boolean bound,started,visible,menu,leaving;
    private int mode,opacity=85,size=100,axisX,axisY;
    private long lastBuzz;
    private final Binder callback=new Binder(){
        @Override protected boolean onTransact(int code,Parcel p,Parcel reply,int flags)throws RemoteException{
            if(closed||p.dataSize()>RecordStore.LIMIT+8)return false;
            if(code==FRAME&&reply!=null&&p.dataSize()==4){
                reply.writeInt(present()?1:0);
                return true;
            }
            if(code==STORE&&reply!=null){
                boolean saved=false;
                try{
                    byte[] data=p.createByteArray();
                    if(data==null||data.length<6||data.length>RecordStore.LIMIT)throw new IOException();
                    synchronized(this){
                        RecordStore.init161(data,null);
                        RecordStore.init161(new byte[0],null);
                        if(closed||!store.equals(store.getCanonicalFile()))throw new IOException();
                        GameTree106.atomic(store,data);saved=true;
                    }
                }catch(Exception e){ui.post(()->fail("Não foi possível gravar o save RMS."));}
                reply.writeInt(saved?1:0);return true;
            }
            if(code==STAGE&&p.dataSize()==4){int step=p.readInt();ui.post(()->launchStage=step);return true;}
            if(code<=FRAME||code>VIBRATE||p.dataSize()!=4)return false;
            int value=p.readInt();
            ui.post(()->{
                if(closed||isFinishing()||failed)return;
                if(code==EXIT){finish();}
                else if(code==ERROR){
                    android.util.Log.w("ForjaMIDP","Etapa "+(value/10000)+" linha "+(value/10%1000)+" tipo "+(value%10));
                    fail((value%10==1?"Este jogo requer uma API Java ME indisponível.":"Falha ao executar o jogo Java ME.")+"\nCódigo "+value);
                }else if(visible&&!menu&&value>0&&SystemClock.elapsedRealtime()-lastBuzz>300){
                    lastBuzz=SystemClock.elapsedRealtime();
                    getSystemService(Vibrator.class).vibrate(VibrationEffect.createOneShot(Math.min(400,value),VibrationEffect.DEFAULT_AMPLITUDE));
                }
            });
            return true;
        }
    };
    // Only the host owns the Surface. The isolated UID has access to one
    // fixed-size pixel buffer, never to the window's graphics producer.
    private synchronized boolean present(){
        if(closed||failed||!surfaceReady||pixels==null)return true;
        SurfaceHolder holder=screen.getHolder();
        try{
            pixels.rewind();
            video.copyPixelsFromBuffer(pixels);
            Canvas canvas=holder.lockCanvas();
            if(canvas==null)return !surfaceReady||!holder.getSurface().isValid();
            try{
                bounds.set(0,0,canvas.getWidth(),canvas.getHeight());
                canvas.drawBitmap(video,null,bounds,null);
            }finally{holder.unlockCanvasAndPost(canvas);}
            // A cleared buffer is not proof of a working game. Sample only during boot.
            if(!rendered){
                if(!visiblePixels())return true;
                rendered=true;
                ui.post(()->{if(!closed){status.setVisibility(View.GONE);report(1);}});
            }
            return true;
        }catch(RuntimeException e){return !surfaceReady||closed;}
    }
    private boolean visiblePixels(){
        int w=video.getWidth();
        for(int y=0;y<video.getHeight();y++){
            video.getPixels(scan,0,w,0,y,w,1);
            for(int x=0;x<w;x++)if((scan[x]&0xffffff)!=0)return true;
        }
        return false;
    }
    private void report(int code){if(ready!=null){ready.send(code,null);ready=null;}}
    private void fail(String reason){
        if(closed||isFinishing()||failed||leaving)return;
        failed=true;menu=true;releaseKeys();event(PAUSE,0,0,0);
        android.util.Log.w("ForjaMIDP",reason);
        report(0);
        String details=reason+"\nEtapa "+launchStage+" · "+MODES[mode][0]+" × "+MODES[mode][1]
            +" · Android "+Build.VERSION.SDK_INT+" · "+(rendered?"após imagem":"sem imagem");
        new AlertDialog.Builder(this,android.R.style.Theme_Material_Dialog_Alert)
            .setTitle("Forja · Java ME").setMessage(details)
            .setPositiveButton("Voltar",(d,i)->finish())
            .setNeutralButton("Copiar diagnóstico",(d,i)->{
                getSystemService(ClipboardManager.class).setPrimaryClip(ClipData.newPlainText("Forja Java ME",details));
                finish();
            }).setOnCancelListener(d->finish()).show();
    }
    @Override public void onCreate(Bundle saved){
        super.onCreate(saved);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        ready=getIntent().getParcelableExtra("ready");
        home=new File(getIntent().getStringExtra("home"));
        root=new FrameLayout(this);root.setBackgroundColor(0xff101012);
        setContentView(root);
        status=new TextView(this);status.setTextColor(0xffe6c780);status.setText("Abrindo Java ME…");status.setGravity(Gravity.CENTER);
        root.addView(status,-1,-1);
        io.execute(()->{
            try{
                store=GameTree106.child(GameTree106.directory(GameTree106.directory(home,"Saves"),"RMS"),"records.dat");
                byte[] data=read(store,RecordStore.LIMIT);
                byte[] options=read(GameTree106.child(GameTree106.child(home,"Controles"),"midp.dat"),3);
                loadIcons();
                ParcelFileDescriptor fd=ParcelFileDescriptor.open(new File(getIntent().getStringExtra("jar")),ParcelFileDescriptor.MODE_READ_ONLY);
                ui.post(()->{
                    if(closed||isFinishing()){closeFile(fd);return;}
                    rms=data;jar=fd;
                    if(options.length==3){mode=options[0];opacity=options[1];size=options[2];}
                    if(mode<0||mode>=MODES.length)mode=0;
                    if(opacity<15||opacity>100)opacity=85;
                    if(size<60||size>120)size=100;
                    setup();
                });
            }catch(Exception e){ui.post(()->fail("Não foi possível ler o JAR ou os dados RMS."));}
        });
        ui.postDelayed(()->{if(!rendered)fail("O jogo Java ME não apresentou imagem em 45 segundos.");},45000);
    }
    private static byte[] read(File file,int max)throws IOException{
        if(!file.exists())return new byte[0];
        if(file.length()>max||!file.equals(file.getCanonicalFile()))throw new IOException();
        return Files.readAllBytes(file.toPath());
    }
    private void saveOptions(boolean restart){
        byte[] data={(byte)mode,(byte)opacity,(byte)size};
        io.execute(()->{
            try{
                GameTree106.atomic(GameTree106.child(GameTree106.directory(home,"Controles"),"midp.dat"),data);
                if(restart)ui.post(()->{if(!closed&&!isFinishing())recreate();});
            }catch(IOException error){ui.post(()->fail("Não foi possível salvar os controles."));}
        });
    }
    private void setup(){
        root.removeAllViews();
        viewport=new FrameLayout(this);
        root.addView(viewport,new FrameLayout.LayoutParams(1,1));
        screen=new SurfaceView(this);viewport.addView(screen,new FrameLayout.LayoutParams(-1,-1));
        viewport.addView(status,-1,-1);
        root.addOnLayoutChangeListener((v,x,y,r,b,ox,oy,or,ob)->layoutPad());
        screen.getHolder().setFixedSize(MODES[mode][0],MODES[mode][1]);
        screen.getHolder().addCallback(this);
        screen.setOnTouchListener((v,e)->{
            if(!menu&&v.getWidth()>0&&v.getHeight()>0)
                event(TOUCH,e.getActionMasked(),(int)(e.getX()*MODES[mode][0]/v.getWidth()),(int)(e.getY()*MODES[mode][1]/v.getHeight()));
            return true;
        });
        tools=new LinearLayout(this);tools.setGravity(Gravity.CENTER);
        root.addView(tools);
        launcher(0,"Captura de tela",this::capture);
        launcher(1,"Forja",this::showMenu);
        directions=cluster();numbers=cluster();
        row(directions,new String[]{"Esq.","Dir."},new int[]{-6,-7});
        row(directions,new String[]{"","▲",""},new int[]{0,-1,0});
        row(directions,new String[]{"◀","OK","▶"},new int[]{-3,-5,-4});
        row(directions,new String[]{"","▼",""},new int[]{0,-2,0});
        for(String line:new String[]{"123","456","789","*0#"})
            row(numbers,new String[]{line.substring(0,1),line.substring(1,2),line.substring(2)},new int[]{line.charAt(0),line.charAt(1),line.charAt(2)});
        layoutPad();
        try{
            bound=bindIsolatedService(new Intent(this,Midp161.class),BIND_AUTO_CREATE,
                "midp"+UUID.randomUUID().toString().replace("-",""),getMainExecutor(),this);
            if(!bound)fail("Processo isolado indisponível.");
        }catch(RuntimeException e){android.util.Log.w("ForjaMIDP","bind "+e.getClass().getSimpleName());fail("Falha ao isolar o jogo Java ME.");}
    }
    private int dp(int value){return Math.round(value*getResources().getDisplayMetrics().density);}
    private void loadIcons(){
        try(java.util.zip.ZipInputStream input=new java.util.zip.ZipInputStream(getAssets().open("forja-art/Forja_Botoes.zip"))){
            for(java.util.zip.ZipEntry e;(e=input.getNextEntry())!=null;){
                int i="14_forja/captura_de_tela.png".equals(e.getName())?0:"14_forja/forja.png".equals(e.getName())?1:-1;
                if(i>=0)icons[i]=android.graphics.BitmapFactory.decodeStream(input);
                if(icons[0]!=null&&icons[1]!=null)break;
            }
        }catch(IOException missing){ /* Standalone test builds use text buttons. */ }
    }
    private void launcher(int i,String label,Runnable action){
        View button;
        if(icons[i]!=null){
            ImageButton icon=new ImageButton(this);
            icon.setImageBitmap(icons[i]);icon.setScaleType(ImageView.ScaleType.FIT_CENTER);
            icon.setColorFilter(0xfff3da9c);icon.setBackgroundColor(0);
            icon.setPadding(dp(4),dp(7),dp(4),dp(7));button=icon;
        }else button=button(i==0?"Captura":label,true);
        button.setContentDescription(label);
        button.setOnClickListener(v->action.run());
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(dp(72),-1);
        lp.setMargins(dp(2),dp(1),dp(2),dp(1));tools.addView(button,lp);
    }
    private void capture(){
        if(capturing||closed||failed)return;
        if(!rendered){notice("Aguarde a primeira imagem.");return;}
        capturing=true;
        io.execute(()->{
            Bitmap snapshot=null;
            try{
                synchronized(this){
                    if(closed||video==null)return;
                    snapshot=video.copy(Bitmap.Config.ARGB_8888,false);
                }
                String dir=getIntent().getStringExtra("capture");
                if(dir==null||dir.isEmpty())throw new IOException();
                GameCapture112.write(new File(dir),getIntent().getStringExtra("title"),snapshot);
                ui.post(()->notice("Captura salva"));
            }catch(IOException|RuntimeException error){ui.post(()->notice("Confira a pasta de capturas do Forja."));}
            finally{if(snapshot!=null)snapshot.recycle();ui.post(()->capturing=false);}
        });
    }
    private void notice(String text){if(!closed)Toast.makeText(this,text,Toast.LENGTH_SHORT).show();}
    private LinearLayout cluster(){
        LinearLayout group=new LinearLayout(this);
        group.setOrientation(LinearLayout.VERTICAL);root.addView(group);
        return group;
    }
    private void place(View view,int x,int y,int w,int h){
        FrameLayout.LayoutParams lp=(FrameLayout.LayoutParams)view.getLayoutParams();
        if(lp.leftMargin==x&&lp.topMargin==y&&lp.width==w&&lp.height==h)return;
        lp.gravity=Gravity.TOP|Gravity.LEFT;
        lp.leftMargin=x;lp.topMargin=y;lp.width=w;lp.height=h;
        view.setLayoutParams(lp);
    }
    private void layoutPad(){
        if(root.getWidth()<32||root.getHeight()<32||numbers==null)return;
        MidpLayout166 l=new MidpLayout166(root.getWidth(),root.getHeight(),getResources().getDisplayMetrics().density,
            size,MODES[mode][0],MODES[mode][1]);
        place(tools,0,0,root.getWidth(),l.top);
        place(viewport,l.screenX,l.screenY,l.screenWidth,l.screenHeight);
        place(directions,l.left,l.padY,l.padWidth,l.padHeight);
        place(numbers,l.right,l.padY,l.padWidth,l.padHeight);
        numbers.setAlpha(opacity/100f);directions.setAlpha(opacity/100f);
    }
    @Override public void onConfigurationChanged(Configuration c){
        super.onConfigurationChanged(c);releaseKeys();root.post(this::layoutPad);
    }
    private Button button(String label,boolean accent){
        Button btn=new Button(this);btn.setText(label);btn.setContentDescription(label);
        btn.setTextColor(0xfff3da9c);btn.setTextSize(14);btn.setAllCaps(false);btn.setPadding(0,0,0,0);
        btn.setSingleLine();btn.setMinWidth(0);btn.setMinHeight(0);
        btn.setAutoSizeTextTypeUniformWithConfiguration(9,15,1,android.util.TypedValue.COMPLEX_UNIT_SP);
        GradientDrawable bg=new GradientDrawable();bg.setColor(accent?0xff46351f:0xff252527);
        bg.setCornerRadius(dp(8));bg.setStroke(dp(1),accent?0xffc69e58:0xff78603d);btn.setBackground(bg);
        return btn;
    }
    private void row(LinearLayout group,String[] labels,int[] codes){
        LinearLayout line=new LinearLayout(this);
        group.addView(line,new LinearLayout.LayoutParams(-1,0,1));
        for(int i=0;i<codes.length;i++){
            int code=codes[i];
            LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,-1,1);
            lp.setMargins(dp(2),dp(2),dp(2),dp(2));
            if(code==0){line.addView(new Space(this),lp);continue;}
            Button btn=button(labels[i],code==-5);line.addView(btn,lp);
            btn.setOnClickListener(v->{key(code,true);key(code,false);});
            btn.setOnTouchListener((v,e)->{
                int a=e.getActionMasked();
                if(a==0||a==1||a==3){key(code,a==0);v.setAlpha(a==0?.55f:1f);}
                return true;
            });
        }
    }
    private void showMenu(){
        if(menu||closed||!started)return;
        menu=true;releaseKeys();event(PAUSE,0,0,0);
        String[] items={"Continuar","Resolução · "+MODES[mode][0]+" × "+MODES[mode][1],
            "Tamanho +","Tamanho −","Opacidade +","Opacidade −","Reiniciar","Sair"};
        new AlertDialog.Builder(this,android.R.style.Theme_Material_Dialog_Alert)
            .setTitle("Forja  ·  Java ME").setItems(items,(dialog,i)->{
                if(i==7){leave();return;}
                if(i==1){
                    String[] labels=new String[MODES.length];
                    for(int n=0;n<labels.length;n++)labels[n]=MODES[n][0]+" × "+MODES[n][1];
                    new AlertDialog.Builder(this,android.R.style.Theme_Material_Dialog_Alert)
                        .setTitle("Resolução · reinicia o jogo").setItems(labels,(d,n)->{mode=n;saveOptions(true);})
                        .setOnCancelListener(d->play()).show();return;
                }
                if(i==6){recreate();return;}
                if(i>=2){
                    size=Math.min(120,Math.max(60,size+(i==2?5:i==3?-5:0)));
                    opacity=Math.min(100,Math.max(15,opacity+(i==4?5:i==5?-5:0)));
                    layoutPad();saveOptions(false);
                }
                play();
            }).setOnCancelListener(d->play()).show();
    }
    private void play(){menu=false;if(visible)event(PLAY,0,0,0);}
    private void leave(){leaving=true;event(STOP,0,0,0);ui.postDelayed(this::finish,1200);}
    @Override public void onBackPressed(){if(!rendered)finish();else showMenu();}
    @Override protected void onResume(){super.onResume();visible=true;if(!menu)play();}
    @Override protected void onPause(){visible=false;releaseKeys();if(!menu)event(PAUSE,0,0,0);super.onPause();}
    @Override protected void onDestroy(){
        closed=true;ui.removeCallbacksAndMessages(null);report(0);
        closeFile(jar);io.shutdown();
        synchronized(this){
            if(pixels!=null){SharedMemory.unmap(pixels);pixels=null;}
            if(video!=null){video.recycle();video=null;}
        }
        if(bound)unbindService(this);
        super.onDestroy();
    }
    private void closeFile(ParcelFileDescriptor fd){try{if(fd!=null)fd.close();}catch(IOException ignored){}}
    @Override public void onServiceConnected(ComponentName name,IBinder service){remote=service;open();}
    @Override public void onServiceDisconnected(ComponentName name){if(!leaving)fail("O processo Java ME foi encerrado.");}
    @Override public void surfaceCreated(SurfaceHolder holder){surfaceReady=true;if(started)event(SCREEN,0,0,0);else open();}
    @Override public void surfaceChanged(SurfaceHolder holder,int format,int w,int h){}
    @Override public void surfaceDestroyed(SurfaceHolder holder){surfaceReady=false;}
    private void open(){
        if(remote==null||closed||started||!surfaceReady)return;
        Parcel p=Parcel.obtain();
        p.writeStrongBinder(callback);jar.writeToParcel(p,0);p.writeString(getIntent().getStringExtra("sha"));
        p.writeByteArray(rms);p.writeInt(MODES[mode][0]);p.writeInt(MODES[mode][1]);
        video=Bitmap.createBitmap(MODES[mode][0],MODES[mode][1],Bitmap.Config.ARGB_8888);
        try(SharedMemory memory=SharedMemory.create("ForjaMIDP",video.getByteCount())){
            pixels=memory.mapReadOnly();
            memory.writeToParcel(p,0);
        }catch(android.system.ErrnoException|RuntimeException failure){
            p.recycle();fail("Não foi possível preparar a imagem Java ME.");return;
        }
        started=true;send(OPEN,p);closeFile(jar);jar=null;rms=null;
        if(!visible)event(PAUSE,0,0,0);
    }
    private void event(int code,int a,int b,int c){
        if(!started||closed)return;
        Parcel p=Parcel.obtain();p.writeInt(a);p.writeInt(b);p.writeInt(c);send(code,p);
    }
    private void send(int code,Parcel p){
        try{if(!remote.transact(code,p,null,IBinder.FLAG_ONEWAY))fail("Motor Java ME indisponível.");}
        catch(RemoteException e){android.util.Log.w("ForjaMIDP","IPC "+code+" "+e.getClass().getSimpleName());fail("Conexão Java ME encerrada.");}
        finally{p.recycle();}
    }
    private void key(int code,boolean down){
        if(started&&!menu&&(down?pressed.add(code):pressed.remove(code)))event(KEY,code,down?1:0,0);
    }
    private void releaseKeys(){
        for(int key:pressed)event(KEY,key,0,0);
        pressed.clear();axisX=axisY=0;
    }
    @Override public boolean dispatchKeyEvent(KeyEvent e){
        if(menu||!started)return super.dispatchKeyEvent(e);
        int k=e.getKeyCode(),code;
        switch(k){
            case KeyEvent.KEYCODE_DPAD_UP:code=-1;break;
            case KeyEvent.KEYCODE_DPAD_DOWN:code=-2;break;
            case KeyEvent.KEYCODE_DPAD_LEFT:code=-3;break;
            case KeyEvent.KEYCODE_DPAD_RIGHT:code=-4;break;
            case KeyEvent.KEYCODE_ENTER:case KeyEvent.KEYCODE_DPAD_CENTER:case KeyEvent.KEYCODE_BUTTON_A:code=-5;break;
            case KeyEvent.KEYCODE_BUTTON_X:case KeyEvent.KEYCODE_BUTTON_L1:code=-6;break;
            case KeyEvent.KEYCODE_BUTTON_B:case KeyEvent.KEYCODE_BUTTON_R1:code=-7;break;
            case KeyEvent.KEYCODE_BUTTON_START:if(e.getAction()==0)showMenu();return true;
            case KeyEvent.KEYCODE_STAR:code=42;break;
            case KeyEvent.KEYCODE_POUND:code=35;break;
            default:if(k<KeyEvent.KEYCODE_0||k>KeyEvent.KEYCODE_9)return super.dispatchKeyEvent(e);
                code=48+k-KeyEvent.KEYCODE_0;
        }
        key(code,e.getAction()==KeyEvent.ACTION_DOWN);return true;
    }
    private int axis(MotionEvent e,int stick,int hat,int neg,int pos,int previous){
        float v=e.getAxisValue(hat);if(v==0)v=e.getAxisValue(stick);
        int next=v<-.5f?neg:v>.5f?pos:0;
        if(next!=previous){if(previous!=0)key(previous,false);if(next!=0)key(next,true);}
        return next;
    }
    @Override public boolean onGenericMotionEvent(MotionEvent e){
        if(!menu&&e.isFromSource(InputDevice.SOURCE_JOYSTICK)){
            axisX=axis(e,MotionEvent.AXIS_X,MotionEvent.AXIS_HAT_X,-3,-4,axisX);
            axisY=axis(e,MotionEvent.AXIS_Y,MotionEvent.AXIS_HAT_Y,-1,-2,axisY);
            return true;
        }
        return super.onGenericMotionEvent(e);
    }
}

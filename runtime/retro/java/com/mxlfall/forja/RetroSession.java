package com.mxlfall.forja;

import android.graphics.*;
import android.media.*;
import android.os.*;
import android.view.*;
import com.mxlfall.forjaemulador.ForjaDiagnostics116;
import java.io.*;
import java.nio.ByteBuffer;
import java.util.Locale;
import org.json.JSONObject;

/** Surface presentation, JNI, file IO and stereo playback all run off the UI thread. */
final class RetroSession {
    final RetroActivity host;
    final SurfaceHolder holder;
    final HandlerThread thread=new HandlerThread("Forja cartridge",android.os.Process.THREAD_PRIORITY_DISPLAY);
    final Handler worker;
    final ByteBuffer pixels;
    final short[] audio=new short[8192];
    final double[] av=new double[4];
    final int[] size=new int[3];
    final Paint paint=new Paint();
    final Rect dest=new Rect();
    Bitmap frame;
    AudioTrack track;
    RetroSaves saves;
    volatile int discCount,rightStick,left2,right2,buttons2,axes2;
    volatile boolean vibration=true;
    private long nextPulse;
    private void pollPads(long now){
        int motors=RetroNative.pads(rightStick,buttons2|axes2,left2,right2);
        if(motors==0||!vibration||!playing||now<nextPulse)return;
        nextPulse=now+80000000L;
        host.runOnUiThread(()->{if(playing&&vibration)host.rumble(motors);});
    }
    File psBios(){return new File(host.getFilesDir(),"ps1-bios.bin");}
    volatile int buttons,stick;
    private int fingers,physical;
    volatile int sensitivity108=100,deadZone108=0;
    void clearAxes108(){fingers=physical=stick=rightStick=left2=right2=buttons2=axes2=0;}
    void axes(boolean touch,float x,float y){
        int packed=(Math.round(x*32767)<<16)|(Math.round(y*32767)&65535);
        if(touch)fingers=packed;else physical=packed;
        stick=fingers!=0?fingers:physical;
    }
    volatile boolean allowResume;
    private long lastCheckpoint,checkpointFrame;
    private boolean skipUntilPlaying;
    void restart()throws Exception{
        saves.abandon();RetroNative.reset();refreshFrame();
        skipUntilPlaying=true;checkpointFrame=frames;
    }
    void checkpoint(){
        if(!allowResume||!ready||skipUntilPlaying||frames==checkpointFrame)return;
        try{saves.checkpoint();checkpointFrame=frames;}
        catch(Exception e){host.notice("Continuidade indisponível. Verifique o espaço livre.");}
    }
    volatile boolean playing,finished;
    volatile long frames;
    volatile int[] screen109={100,100,0,0,1};
    volatile int volume=100,speed=100,aspect,position;
    volatile boolean muted,smooth,light;
    volatile String report="",speedReport117="";
    private long sampleAt117,sampleFrames117;
    private long skipDrawUntil;
    private int rate,playback,preRoll117;
    volatile int audioMs117=50;
    private long due,persisted,lastDraw;
    private long metricStart108,coreNanos108,drawNanos108,audioNanos108;
    private int metricFrames108,metricDraws108,metricCopies108;
    private int audioUnderrunsStart108;
    private boolean opened,ready,running,pspBooted117;
    private final File cart;
    private final String system;
    private final boolean n64,gb,gba,psp;
    private final String gameName;
    RetroSession(RetroActivity a,SurfaceHolder surface){
        host=a;holder=surface;system=a.system;n64="n64".equals(system);
        psp="psp".equals(system);pixels=ByteBuffer.allocateDirect(1024*(psp?544:512)*4);
        gb="gb".equals(system)||"gbc".equals(system);gba="gba".equals(system);
        gameName=a.gameName;
        cart=new File(a.getIntent().getStringExtra("rom"));
        thread.start();worker=new Handler(thread.getLooper());
    }
    private File bios(){return new File(host.getFilesDir(),"cartridges/nes/disksys.rom");}
    boolean hasBios(){return bios().length()==8192;}
    void importBios(InputStream in)throws Exception{
        byte[] data=new byte[8192];new DataInputStream(in).readFully(data);
        if(in.read()!=-1||(data[8192-3]&255)<0xe0)throw new IOException("BIOS FDS inválida");
        File dest=bios();
        if(!dest.getParentFile().isDirectory()&&!dest.getParentFile().mkdirs())throw new IOException();
        RetroSaves.atomic(dest,out->out.write(data));
    }
    private void stagePspAssets117(String source,File dest)throws IOException{
        String[] children=host.getAssets().list(source);
        if(children!=null&&children.length>0){
            if(!dest.isDirectory()&&!dest.mkdirs())throw new IOException("Recursos PSP indisponíveis");
            for(String child:children)stagePspAssets117(source+"/"+child,new File(dest,child));
        }else try(InputStream in=host.getAssets().open(source);OutputStream out=new FileOutputStream(dest)){
            byte[] buf=new byte[65536];int n;while((n=in.read(buf))!=-1)out.write(buf,0,n);
        }
    }
    private File pspAssets117()throws IOException{
        File root=new File(host.getFilesDir(),"ppsspp-fa50bb19"),marker=new File(root,"ready");
        if(!marker.isFile()){
            stagePspAssets117("ppsspp/PPSSPP",new File(root,"PPSSPP"));
            if(!new File(root,"PPSSPP/compat.ini").isFile()||!marker.createNewFile())throw new IOException("Recursos PSP incompletos");
        }
        return root;
    }
    void start(int region,int crop,int palette){
        worker.post(()->{
            try{
                String sha=host.getIntent().getStringExtra("sha");
                String abi=android.os.Process.is64Bit()?Build.SUPPORTED_64_BIT_ABIS[0]:Build.SUPPORTED_32_BIT_ABIS[0];
                String version;
                try(InputStream in=host.getAssets().open("licenses/retro/sources.json")){
                    java.io.ByteArrayOutputStream bytes=new java.io.ByteArrayOutputStream();
                    byte[] buf=new byte[4096];int n;
                    while((n=in.read(buf))!=-1)bytes.write(buf,0,n);
                    String sourceKey="gbc".equals(system)?"gb":system;
                    JSONObject row=new JSONObject(bytes.toString("UTF-8")).getJSONObject(sourceKey);
                    version=row.getString("repo")+"@"+row.getString("revision");
                }
                report=system+" "+version+" "+abi;
                ForjaDiagnostics116.begin(host,system,report);
                // The authorized library migrates old saves before starting.
                // Never silently switch to a different save set if the SD fails.
                String vaultPath=host.getIntent().getStringExtra("vault109");
                File root;
                if(vaultPath!=null&&!vaultPath.isEmpty()){
                    root=new File(vaultPath,"Saves/Retro");
                    if(!ForjaDiagnostics116.directData110(root,"Retro")||
                        (!root.isDirectory()&&!root.mkdirs())||!root.canWrite())
                        throw new IOException("Pasta externa de saves indisponível");
                }else root=new File(host.getFilesDir(),"cartridges/"+system+"/"+sha);
                if(system.equals("ps1")){
                    bootPlayStation(root,sha,version+"/"+abi,region,crop,palette);
                    report+=" • BIOS "+activeBios;
                }else{
                    saves=new RetroSaves(root,sha,version+"/"+abi+(n64?"/ram"+palette:""));
                    RetroNative.open(psp?6:n64?2:gba?4:gb?3:system.equals("snes")?1:0,cart.getPath(),psp?root.getPath()+"\n"+pspAssets117().getPath():cart.getName().endsWith(".fds")?bios().getParent():root.getPath(),region,crop,palette,pixels);
                    opened=true;
                    updateAv();saves.battery(true);
                }
                if(gba){
                    byte[] old=GbaBattery111.recover(root,cart,
                        new File(host.getFilesDir().getCanonicalFile(),"cartridges/gba/"+sha));
                    if(old!=null){
                        if(!RetroNative.put(0,old))throw new IOException("Memória GBA incompatível.");
                        saves.battery(false);
                    }
                }
                report+=String.format(Locale.ROOT," %s %.3f FPS %.0f Hz",av[3]==1?"PAL":"NTSC",av[0],av[1]);
                ForjaDiagnostics116.record(host,system,report+" • "+RetroNative.renderer117()+" • latência "+audioMs117+"ms • apresentação leve "+light+" • filtro "+smooth);
                for(int i=0;i<(psp?600:n64?360:system.equals("ps1")?180:12)&&(frame==null||psp&&!pspBooted117);i++){
                    advance(false);if(psp&&!pspBooted117)Thread.sleep(5);
                }
                if(frame==null||psp&&!pspBooted117)throw new IOException("Sem vídeo");
                ready=true;
                try{
                    if(!host.getIntent().getBooleanExtra("slots",false)&&saves.resume())advance(false);
                }catch(IOException incompatible){
                    host.runOnUiThread(host::resumeFailed);return;
                }
                allowResume=true;lastCheckpoint=System.nanoTime();checkpointFrame=frames;
                host.runOnUiThread(host::onReady);
            }catch(Exception|LinkageError failure){fail(failure);}
        });
    }
    volatile String activeBios="";
    private static final String OPEN_HASH="2898807d94c40386625943ac5d125b33c1420f9248cb232479cd3418c6dd8833";
    private String stageBios(int mode)throws Exception{
        if(mode==1)return "";
        boolean integrated=mode==2;
        File dest=new File(cart.getParentFile(),integrated?"openbios.bin":"forja-bios.bin");
        byte[] image=new byte[524288];
        try(DataInputStream input=new DataInputStream(integrated?
                host.getAssets().open("ps1/openbios.bin"):new FileInputStream(psBios()))){
            input.readFully(image);
            if(input.read()!=-1)throw new IOException("Tamanho da BIOS inválido.");
        }
        StringBuilder hash=new StringBuilder();
        for(byte b:java.security.MessageDigest.getInstance("SHA-256").digest(image))
            hash.append(String.format(Locale.ROOT,"%02x",b&255));
        if(integrated&&!OPEN_HASH.contentEquals(hash))throw new IOException("OpenBIOS inválida.");
        if(!(image[1]==0&&image[2]==8&&image[3]==60&&image[4]==63)&&
           !"PS compatible".equals(new String(image,300,13,java.nio.charset.StandardCharsets.US_ASCII)))
            throw new IOException("BIOS incompatível.");
        RetroSaves.atomic(dest,out->out.write(image));
        return "/bios-"+hash;
    }
    private void bootPlayStation(File root,String sha,String version,int requested,int video,int analog)throws Exception{
        int[] choices=requested==0?(psBios().isFile()?new int[]{3,1,2}:new int[]{1,2}):new int[]{requested};
        IOException last=null;
        for(int mode:choices){
            if(finished)throw new InterruptedIOException();
            String label=mode==1?"HLE":mode==2?"OpenBIOS":"externa";
            try{
                String tag=stageBios(mode);
                saves=new RetroSaves(root,sha,version+tag);
                RetroNative.open(5,cart.getPath(),root.getPath(),mode,video,analog,pixels);
                opened=true;
                discCount=RetroNative.disc(-1);
                updateAv();
            }catch(IOException failure){
                last=failure;
                RetroNative.close();opened=false;
                ForjaDiagnostics116.record(host,system,"Falha ao abrir com BIOS "+label);
                continue;
            }
            // Never treat a card read failure as a reason to start a new session.
            saves.battery(true);
            try{
                for(int i=0;i<180&&frame==null&&!finished;i++)advance(false);
                if(frame==null)throw new IOException("Sem vídeo com BIOS "+label);
                activeBios=label;
                if(last!=null)host.notice("BIOS alternativa em uso: "+label);
                return;
            }catch(IOException failure){
                last=failure;
                RetroNative.close();opened=false;frame=null;frames=0;
            }
        }
        throw last!=null?last:new IOException("Falha ao abrir o PlayStation.");
    }
    private void updateAv()throws IOException{
        RetroNative.av(av);
        if(!(av[0]>=20&&av[0]<=120&&av[1]>=8000&&av[1]<=96000))throw new IOException("AV inválido");
    }
    private void audio(int count){
        if(count==0)return;
        int hz=(int)Math.round(av[1]);
        if(track==null||hz!=rate){
            releaseAudio();rate=hz;playback=0;preRoll117=0;
            int bytes=Math.max(AudioTrack.getMinBufferSize(hz,AudioFormat.CHANNEL_OUT_STEREO,AudioFormat.ENCODING_PCM_16BIT),hz*4*audioMs117/1000);
            track=new AudioTrack.Builder()
                .setAudioAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build())
                .setAudioFormat(new AudioFormat.Builder().setSampleRate(hz).setChannelMask(AudioFormat.CHANNEL_OUT_STEREO).setEncoding(AudioFormat.ENCODING_PCM_16BIT).build())
                .setBufferSizeInBytes((bytes+3)&~3).setTransferMode(AudioTrack.MODE_STREAM).build();
            audioUnderrunsStart108=0;
        }
        int target=hz*speed/100;
        // Some devices limit AudioTrack to twice the output sample rate.
        // Avoid stopping the core if a particular rate is unsupported.
        if(playback==-target)return;
        if(playback!=target&&track.setPlaybackRate(target)!=AudioTrack.SUCCESS){
            host.notice("O aparelho não aceita esta taxa de áudio. Áudio pausado nesta velocidade.");
            playback=-target;
            if(track.getPlayState()==AudioTrack.PLAYSTATE_PLAYING){track.pause();track.flush();}
            return;
        }
        playback=target;
        track.setVolume(muted?0:volume/100f);
        if(track.getPlayState()!=AudioTrack.PLAYSTATE_PLAYING&&audioMs117>50){
            int n=track.write(audio,0,count,AudioTrack.WRITE_NON_BLOCKING);
            if(n<0){releaseAudio();return;}
            preRoll117+=n;
            if(preRoll117>=Math.min(hz*audioMs117/1000,track.getBufferSizeInFrames())||n<count){
                track.play();preRoll117=0;
                if(n<count)track.write(audio,n,count-n,AudioTrack.WRITE_BLOCKING);
            }
            return;
        }
        if(track.getPlayState()!=AudioTrack.PLAYSTATE_PLAYING)track.play();
        int offset=0;
        while(offset<count&&playing){
            int n=track.write(audio,offset,count-offset,AudioTrack.WRITE_BLOCKING);
            if(n<=0)break;
            offset+=n;
        }
    }
    private void advance(boolean stream)throws IOException{
        long now=System.nanoTime();
        boolean present=!stream||frame==null||(!light&&speed<=100)||now-lastDraw>=(light?30000000L:14500000L);
        if(psp||n64||system.equals("ps1")){int v=RetroNative.shapeAxis108(stick,sensitivity108,deadZone108);RetroNative.axis(v>>16,(short)v);RetroNative.videoRead(present);}
        long coreStart=System.nanoTime();
        if(system.equals("ps1"))pollPads(now);
        int samples=RetroNative.run(buttons,audio,size);
        if(psp&&!pspBooted117)pspBooted117=RetroNative.pspBooted117();
        updateAv();
        if(stream)coreNanos108+=System.nanoTime()-coreStart;
        if(size[2]==1&&size[0]>0&&size[1]>0){
            if(frame==null||frame.getWidth()!=size[0]||frame.getHeight()!=size[1])
                frame=Bitmap.createBitmap(size[0],size[1],Bitmap.Config.ARGB_8888);
            pixels.rewind();frame.copyPixelsFromBuffer(pixels);
            if(stream)metricCopies108++;
        }
        // Duplicated frames keep the previous bitmap. Presentation timing,
        // audio, controller polling and core emulation remain unchanged.
        // Frame skipping: skip only draw() when behind schedule, never advance().
        boolean skipDraw=stream&&now<skipDrawUntil;
        if(frame!=null&&stream&&present&&size[2]==1&&!skipDraw){long drawStart=System.nanoTime();draw();lastDraw=System.nanoTime();{drawNanos108+=lastDraw-drawStart;metricDraws108++;}}
        if(stream){long audioStart=System.nanoTime();audio(samples);{audioNanos108+=System.nanoTime()-audioStart;metricFrames108++;}}
        frames++;
    }
    void draw(){
        if(frame==null||!holder.getSurface().isValid())return;
        Canvas canvas;
        try{canvas=holder.lockHardwareCanvas();}catch(IllegalStateException|IllegalArgumentException lost){return;}
        if(canvas==null)return;
        try{
            int w=canvas.getWidth(),h=canvas.getHeight();
            double ratio=aspect==1?4d/3:aspect==3?1d:aspect==4?5d/4:aspect==5?16d/9:aspect==6?16d/10:av[2]>0?av[2]:(double)size[0]/size[1];
            int dw=aspect==2?w:Math.min(w,(int)Math.round(h*ratio));
            int dh=aspect==2?h:Math.min(h,(int)Math.round(w/ratio));
            int[] screen=screen109;
            dw=Math.max(1,Math.round(dw*screen[0]/100f));dh=Math.max(1,Math.round(dh*screen[1]/100f));
            int x=(w-dw)/2,y=position==1?0:position==2?h-dh:(h-dh)/2;
            x=Math.max(-dw/2,Math.min(w-dw/2,x+Math.round(w*screen[2]/100f)));
            y=Math.max(-dh/2,Math.min(h-dh/2,y+Math.round(h*screen[3]/100f)));
            dest.set(x,y,x+dw,y+dh);
            paint.setFilterBitmap(smooth);
            canvas.drawColor(Color.BLACK);canvas.drawBitmap(frame,null,dest,paint);
        }finally{holder.unlockCanvasAndPost(canvas);}
    }
    private void metrics108(boolean stopping){
        if(metricStart108==0)return;
        long now=System.nanoTime(),elapsed=now-metricStart108;
        if(!stopping&&elapsed<30000000000L)return;
        if(elapsed>=2000000000L&&metricFrames108>0){
            double seconds=elapsed/1e9;
            int underruns=track==null?0:Math.max(0,track.getUnderrunCount()-audioUnderrunsStart108);
            // Adaptive audio latency: increase buffer on underruns, decrease when stable.
            // Helps low-end devices (e.g. Moto E7) avoid audio crackle.
            if(underruns>0&&audioMs117<200){audioMs117=Math.min(200,audioMs117+25);releaseAudio();}
            else if(underruns==0&&audioMs117>50&&metricFrames108>300){audioMs117=Math.max(50,audioMs117-10);releaseAudio();}
            ForjaDiagnostics116.record(host,system,String.format(Locale.ROOT,
                "Desempenho %.1fs: núcleo %.1f/%.1f quadros/s, apresentação %.1f/s, núcleo+leitura %.2f ms/quadro, desenho %.2f ms/apresentação, áudio %.2f ms/quadro, %dx%d, leve=%s, velocidade=%d%%, cópias vídeo=%d, underruns áudio=%d",
                seconds,metricFrames108/seconds,av[0]*speed/100.0,metricDraws108/seconds,
                coreNanos108/1e6/metricFrames108,drawNanos108/1e6/Math.max(1,metricDraws108),
                audioNanos108/1e6/metricFrames108,size[0],size[1],light,speed,metricCopies108,underruns));
        }
        metricStart108=stopping?0:now;metricFrames108=metricDraws108=metricCopies108=0;
        audioUnderrunsStart108=track==null?0:track.getUnderrunCount();
        coreNanos108=drawNanos108=audioNanos108=0;
    }
    private final Runnable tick=new Runnable(){
        public void run(){
            if(finished||!playing||!ready){running=false;return;}
            try{
                if(metricStart108==0){metricStart108=System.nanoTime();audioUnderrunsStart108=track==null?0:track.getUnderrunCount();}
                long now=System.nanoTime();
                long period=Math.round(1e11/(av[0]*speed));
                // Frame skipping: when the core cannot keep up (accumulated
                // delay exceeds 3 periods), skip draw() for the next 2 frames
                // while advance(), audio and input continue normally.
                if(due!=0&&now-due>period*3)skipDrawUntil=now+period*2;
                advance(true);skipUntilPlaying=false;metrics108(false);
                if(sampleAt117==0){sampleAt117=now;sampleFrames117=frames;}
                else if(now-sampleAt117>=1000000000L){
                    double fps=(frames-sampleFrames117)*1e9/(now-sampleAt117);
                    speedReport117=String.format(Locale.ROOT,"%.1f FPS • %.0f%%",fps,100*fps/av[0]);
                    sampleAt117=now;sampleFrames117=frames;
                }
                if(now-persisted>30000000000L){flush();persisted=now;}
                if(now-lastCheckpoint>120000000000L){checkpoint();lastCheckpoint=now;}
                due=due==0||now-due>period*3?now+period:due+period;
                worker.postDelayed(this,Math.max(0,(due-System.nanoTime())/1000000));
            }catch(Exception failure){fail(failure);}
        }
    };
    void setPlaying(boolean value){
        if(finished||playing==value)return;
        playing=value;
        worker.post(()->{
            if(!value){
                worker.removeCallbacks(tick);running=false;due=0;sampleAt117=0;metrics108(true);
                if(track!=null){track.pause();track.flush();preRoll117=0;}
                flush();
            }else if(ready&&!running&&!finished){running=true;worker.post(tick);}
        });
    }
    void refreshFrame()throws IOException{buttons=0;advance(false);draw();}
    void capture()throws Exception{
        String path=host.getIntent().getStringExtra("capture");
        com.mxlfall.forjaemulador.GameCapture112.write(path==null||path.isEmpty()?null:new File(path),gameName,frame);
    }
    private void flush(){
        if(ready)try{saves.battery(false);}catch(Exception e){host.notice("Não foi possível gravar a memória do cartucho.");}
    }
    private void releaseAudio(){
        if(track!=null){track.release();track=null;}
    }
    private void fail(Throwable failure){
        allowResume=false;
        ForjaDiagnostics116.record(host,system,"Falha "+failure.getClass().getSimpleName()+" em "+(ready?"execução":opened?"memória/AV":"inicialização"));
        host.runOnUiThread(()->host.failed(failure instanceof IOException?failure.getMessage():"Não foi possível executar este cartucho."));
    }
    // Diagnostic only (ForjaCloseTrace). Does not change close() behaviour.
    private volatile boolean traceStop;
    private static void trace(String message){android.util.Log.i("ForjaCloseTrace",message);}
    private static String caller(){StackTraceElement[] s=new Throwable().getStackTrace();return s.length>2?s[2].getMethodName():"?";}
    private String audioState(){
        AudioTrack t=track;
        if(t==null)return "track=null";
        try{return "track=present state="+t.getPlayState()+" head="+t.getPlaybackHeadPosition()+" underruns="+t.getUnderrunCount()+" rate="+rate+" playback="+playback;}
        catch(Exception e){return "track=error "+e.getClass().getSimpleName();}
    }
    private void startCloseMonitor(){
        Thread monitor=new Thread(()->{
            long start=SystemClock.elapsedRealtime();
            while(!traceStop&&SystemClock.elapsedRealtime()-start<180000){
                String destroyed,focus;
                try{destroyed=String.valueOf(host.isDestroyed());}catch(Exception e){destroyed="error";}
                try{focus=String.valueOf(host.getWindow().getDecorView().hasWindowFocus());}catch(Exception e){focus="error";}
                trace("monitor isDestroyed="+destroyed+" hasWindowFocus="+focus+" threadAlive="+thread.isAlive()+" "+audioState()+" frames="+frames+" playing="+playing+" ready="+ready);
                try{Thread.sleep(1000);}catch(InterruptedException e){return;}
            }
            trace("monitor end");
        },"Forja close trace");
        monitor.setDaemon(true);monitor.start();
    }
    void close(){
        if(finished){trace("close ignored, already finished, caller="+caller());return;}
        trace("close enter caller="+caller()+" "+audioState());
        finished=true;playing=false;
        startCloseMonitor();
        worker.post(()->{
            trace("worker close begin");
            try{
                trace("step removeCallbacks begin");
                worker.removeCallbacksAndMessages(null);
                trace("step removeCallbacks end");
                trace("step metrics begin");
                metrics108(true);
                trace("step metrics end");
                trace("step releaseAudio begin "+audioState());
                releaseAudio();
                trace("step releaseAudio end "+audioState());
                trace("step checkpoint begin ready="+ready+" allowResume="+allowResume);
                checkpoint();
                trace("step checkpoint end");
                trace("step flush begin");
                flush();
                trace("step flush end");
                ready=false;
                trace("step RetroNative.close begin");
                try{RetroNative.close();}catch(LinkageError ignored){trace("RetroNative.close LinkageError "+ignored);}
                trace("step RetroNative.close end");
                if(system.equals("ps1")&&cart.getParentFile().getName().startsWith("ps1-")&&cart.getParentFile().getParentFile().equals(host.getCacheDir())){
                    File[] tracks=cart.getParentFile().listFiles();
                    if(tracks!=null)for(File track:tracks)track.delete();
                    cart.getParentFile().delete();
                }else if(host.getIntent().getBooleanExtra("ownedCart117",true))cart.delete();
            }catch(Exception ignored){
                trace("worker close exception "+ignored);
            }finally{
                trace("step quitSafely begin");
                thread.quitSafely();
                trace("step quitSafely end threadAlive="+thread.isAlive());
                host.runOnUiThread(()->{
                    trace("host.closed begin isDestroyed="+host.isDestroyed());
                    try{host.closed();}
                    finally{
                        trace("host.closed end isFinishing="+host.isFinishing()+" isDestroyed="+host.isDestroyed());
                        traceStop=true;
                    }
                });
                trace("host.closed posted");
            }
        });
    }
}

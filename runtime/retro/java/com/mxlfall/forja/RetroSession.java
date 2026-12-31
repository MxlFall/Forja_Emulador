package com.mxlfall.forja;

import com.mxlfall.forjaemulador.Classic158;

import android.graphics.*;
import android.media.*;
import android.os.*;
import android.view.*;
import com.mxlfall.forjaemulador.ForjaDiagnostics116;
import com.mxlfall.forjaemulador.RecoveryScope147;
import java.io.*;
import java.nio.ByteBuffer;
import java.util.Locale;
import org.json.JSONObject;

/** Surface presentation, JNI, file IO and stereo playback all run off the UI thread. */
final class RetroSession {
    final RetroActivity host;
    final X68Input158 x68;
    final SurfaceHolder holder;
    final HandlerThread thread=new HandlerThread("Forja cartridge",android.os.Process.THREAD_PRIORITY_DISPLAY);
    final Handler worker;
    final ByteBuffer pixels;
    final short[] audio=new short[8192];
    final double[] av=new double[4];
    final int[] size=new int[4];
    private boolean gpu151,staleBitmap151;
    private volatile boolean hasSurface151;
    volatile Rect bounds151=new Rect();
    private long readNanos151;
    long directFrames151,readbacks151;
    void surface151(boolean valid){
        hasSurface151=valid;
        if(n64&&!valid&&!finished)worker.post(()->{if(opened&&!finished)RetroNative.detachN64();});
    }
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
    void clearPhysical132(){physical=rightStick=0;stick=fingers;}
    void clearSecond132(){left2=right2=buttons2=axes2=0;}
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
    volatile String report="";
    private int rate,playback;
    private float appliedVolume=-1;
    private long due,persisted,lastDraw;
    private int queuedShorts150;
    private long metricStart108,coreNanos108,drawNanos108,audioNanos108;
    private int metricFrames108,metricDraws108,metricCopies108;
    private int audioUnderrunsStart108;
    private boolean opened,ready,running;
    private final File cart;
    private final String system;
    private final boolean n64,ps1,gb,gba,measure;
    private final String gameName;
    RetroSession(RetroActivity a,SurfaceHolder surface){
        host=a;holder=surface;system=a.system;n64="n64".equals(system);ps1="ps1".equals(system);
        gb="gb".equals(system)||"gbc".equals(system);gba="gba".equals(system);
        x68="x68".equals(system)?new X68Input158():null;
        measure=ps1||n64||Classic158.supports(system);
        gameName=a.gameName;
        pixels=ByteBuffer.allocateDirect(1024*("x68".equals(system)?1024:512)*4);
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
    void start(int region,int crop,int palette){
        worker.post(()->{
            try{
                String sha=host.getIntent().getStringExtra("sha");
                String abi=android.os.Process.is64Bit()?Build.SUPPORTED_64_BIT_ABIS[0]:Build.SUPPORTED_32_BIT_ABIS[0];
                String version;
                try(InputStream in=host.getAssets().open("licenses/retro/"+(Classic158.supports(system)?"classics158.json":"sources.json"))){
                    java.io.ByteArrayOutputStream bytes=new java.io.ByteArrayOutputStream();
                    byte[] buf=new byte[4096];int n;
                    while((n=in.read(buf))!=-1)bytes.write(buf,0,n);
                    String sourceKey=Classic158.supports(system)?Classic158.core(system):"gbc".equals(system)?"gb":system;
                    JSONObject row=new JSONObject(bytes.toString("UTF-8")).getJSONObject(sourceKey);
                    version=row.getString("repo")+"@"+row.getString("revision");
                }
                report=system+" "+version+" "+abi;
                if(n64){
                    gpu151=region!=2;
                    report+=region==3?" • Desempenho (GPU direta, cor restaurada)":
                        region==4?" • Desempenho (GPU direta, profundidade restaurada)":region==1?" • Desempenho (GPU direta, efeitos reduzidos)":gpu151?" • Qualidade (GPU direta)":" • Compatibilidade";
                }
                ForjaDiagnostics116.begin(host,system,report);
                // The authorized library migrates old saves before starting.
                // Never silently switch to a different save set if the SD fails.
                String vaultPath=host.getIntent().getStringExtra("vault109");
                if(vaultPath==null||vaultPath.isEmpty())
                    throw new IOException("Pasta .Forja não recebida; os saves existentes foram preservados.");
                File root=new File(vaultPath,new File(vaultPath,"identidade.json").isFile()?".forja-meta/Retro":"Saves/Retro");
                if(!ForjaDiagnostics116.directData110(root,"Retro")||!root.isDirectory())
                    throw new IOException("Pasta externa de saves indisponível");
                File probe=File.createTempFile(".forja-write-", ".tmp", root);
                try(FileOutputStream out=new FileOutputStream(probe)){out.write(1);out.getFD().sync();}
                finally{if(!probe.delete())throw new IOException("Não foi possível confirmar a gravação externa");}
                if(system.equals("ps1")){
                    bootPlayStation(root,sha,version+"/"+abi,region,crop,palette);
                    report+=" • BIOS "+activeBios;
                }else{
                    saves=new RetroSaves(root,recovery147(root,sha),sha,version+"/"+abi+(n64?"/ram"+palette:""));
                    if(Classic158.supports(system)){
                        File console=new File(vaultPath).getCanonicalFile().getParentFile().getParentFile();
                        File firmware=new File(console,"BIOS");
                        int mode=region;
                        if("neo".equals(system)&&mode==0&&!new File(firmware,"neogeo.zip").exists()&&new File(firmware,"aes.zip").isFile())
                            mode=1;
                        String required=Classic158.firmware(system,mode);
                        if(!firmware.equals(firmware.getCanonicalFile())||firmware.exists()&&!firmware.isDirectory()||
                            !required.isEmpty()&&!firmware.isDirectory()&&!firmware.mkdir())
                            throw new IOException("Pasta BIOS indisponível");
                        try{
                            RetroNative.openClassic(Classic158.number(system),cart.getPath(),root.getPath(),firmware.getPath(),mode,pixels);
                        }catch(IOException failure){
                            if(required.isEmpty())throw failure;
                            throw new IOException(failure.getMessage()+". Confira o firmware em "+firmware+": "+required+".",failure);
                        }
                        discCount=RetroNative.disc(-1);
                    }else RetroNative.open(n64?2:gba?4:gb?3:system.equals("snes")?1:0,cart.getPath(),cart.getName().endsWith(".fds")?bios().getParent():root.getPath(),region,crop,palette,pixels);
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
                ForjaDiagnostics116.record(host,system,report);
                for(int i=0;i<(n64?360:ps1||Classic158.supports(system)?180:12)&&frame==null;i++)advance(false);
                if(frame==null)throw new IOException("Sem vídeo");
                // Only the confirmed library restart bypasses restoration.
                // Do not archive the previous checkpoint until the new core
                // has initialized and rendered successfully. The in-game
                // restart uses the same existing abandon/previous mechanism.
                boolean restart128=host.getIntent().getBooleanExtra("restart128",false)&&
                    !host.getIntent().getBooleanExtra("slots",false);
                if(restart128){saves.abandon();skipUntilPlaying=true;}
                ready=true;checkpointFrame=frames;
                if(!restart128)try{
                    // The library slot picker is a paused view of the continued session,
                    // not a restart: cancelling must not discard the last progress.
                    if(saves.resume())advance(false);
                }catch(IOException incompatible){
                    host.runOnUiThread(host::resumeFailed);return;
                }
                allowResume=true;lastCheckpoint=System.nanoTime();checkpointFrame=frames;
                if(n64)persisted=lastCheckpoint;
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
    private File recovery147(File root,String sha)throws IOException{
        File recovery=new File(host.getFilesDir().getCanonicalFile(),"recovery/retro/"+system+"/"+RecoveryScope147.key(root,sha));
        if(!recovery.equals(recovery.getCanonicalFile()))throw new IOException("Continuidade Retro redirecionada");
        return recovery;
    }
    private void bootPlayStation(File root,String sha,String version,int requested,int video,int analog)throws Exception{
        int[] choices=requested==0?(psBios().isFile()?new int[]{3,1,2}:new int[]{1,2}):new int[]{requested};
        IOException last=null;
        for(int mode:choices){
            if(finished)throw new InterruptedIOException();
            String label=mode==1?"HLE":mode==2?"OpenBIOS":"externa";
            try{
                String tag=stageBios(mode);
                saves=new RetroSaves(root,recovery147(root,sha),sha,version+tag);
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
            releaseAudio();rate=hz;playback=0;appliedVolume=-1;
            int bytes=Math.max(AudioTrack.getMinBufferSize(hz,AudioFormat.CHANNEL_OUT_STEREO,AudioFormat.ENCODING_PCM_16BIT),hz*4/(n64?12:20));
            track=new AudioTrack.Builder()
                .setAudioAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build())
                .setAudioFormat(new AudioFormat.Builder().setSampleRate(hz).setChannelMask(AudioFormat.CHANNEL_OUT_STEREO).setEncoding(AudioFormat.ENCODING_PCM_16BIT).build())
                .setBufferSizeInBytes((bytes+3)&~3).setTransferMode(AudioTrack.MODE_STREAM).build();
            audioUnderrunsStart108=0;queuedShorts150=0;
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
        float requestedVolume=muted?0:volume/100f;
        // Avoid a platform audio-volume call on every emulated frame.
        // Retry if the platform rejects it; reset cache with a new track.
        if(requestedVolume!=appliedVolume&&track.setVolume(requestedVolume)==AudioTrack.SUCCESS)
            appliedVolume=requestedVolume;
        int offset=0;
        if(track.getPlayState()!=AudioTrack.PLAYSTATE_PLAYING){
            if(n64&&playing){
                // Prime about 32 ms of stereo PCM to absorb short GPU stalls.
                // A full buffer must start immediately, before any blocking write.
                int n=track.write(audio,0,count,AudioTrack.WRITE_NON_BLOCKING);
                if(n>0){offset=n;queuedShorts150+=n;}
                if(offset==count&&queuedShorts150<target*2*32/1000)return;
            }
            track.play();
            queuedShorts150=0;
        }
        while(offset<count&&playing){
            int n=track.write(audio,offset,count-offset,AudioTrack.WRITE_BLOCKING);
            if(n<=0)break;
            offset+=n;
        }
    }
    private void advance(boolean stream)throws IOException{
        long now=System.nanoTime();
        boolean present=!stream||frame==null||(!light&&speed<=100)||now-lastDraw>=(light?30000000L:14500000L);
        if(n64&&present&&stream&&frame!=null){
            long period=Math.round(1e11/(av[0]*speed));
            present=gpu151?N64Pacing150.presentDirect(now,due,lastDraw,period):N64Pacing150.readVideo(now,due,lastDraw,period);
        }
        if("coleco".equals(system))RetroNative.axis((buttons&131072)!=0?32767:0,(buttons&65536)!=0?32767:0);
        if(n64||system.equals("ps1")){int v=RetroNative.shapeAxis108(stick,sensitivity108,deadZone108);RetroNative.axis(v>>16,(short)v);RetroNative.videoRead(n64?!stream:present);}
        long coreStart=System.nanoTime();
        if(system.equals("ps1"))pollPads(now);
        if(x68!=null)x68.flush();
        int samples=RetroNative.run(buttons,audio,size);
        updateAv();
        if(stream&&measure)coreNanos108+=System.nanoTime()-coreStart;
        if(n64&&size[3]==1)staleBitmap151=true;
        if(size[2]==1&&size[0]>0&&size[1]>0){
            copyPixels151();
            if(stream&&ps1)metricCopies108++;
        }
        // A new GPU frame need not have a CPU bitmap. Do not post duplicate
        // frames or wait for a readback while the GPU can present directly.
        if(frame!=null&&stream&&present&&(!n64||size[3]==1||lastDraw==0)){
            long drawStart=System.nanoTime();
            draw();
            lastDraw=System.nanoTime();
            if(measure){drawNanos108+=lastDraw-drawStart;metricDraws108++;}
        }
        if(stream){long audioStart=System.nanoTime();audio(samples);if(measure){audioNanos108+=System.nanoTime()-audioStart;metricFrames108++;}}
        frames++;
    }
    private void copyPixels151(){
        if(frame==null||frame.getWidth()!=size[0]||frame.getHeight()!=size[1])
            frame=Bitmap.createBitmap(size[0],size[1],Bitmap.Config.ARGB_8888);
        pixels.rewind();frame.copyPixelsFromBuffer(pixels);
        staleBitmap151=false;
    }
    // Worker only. Capture the current image without advancing the game.
    Bitmap snapshot151()throws IOException{
        if(n64&&staleBitmap151){
            long start=System.nanoTime();
            if(!RetroNative.snapshotN64())throw new IOException("Não foi possível ler a imagem do Nintendo 64.");
            copyPixels151();
            readbacks151++;
            if(metricStart108!=0){readNanos151+=System.nanoTime()-start;metricCopies108++;}
        }
        return frame;
    }
    private void destination151(int w,int h){
        double ratio=aspect==0&&"ws".equals(system)&&size[1]>0?(double)size[0]/size[1]:aspect==1?4d/3:aspect==3?1d:aspect==4?5d/4:aspect==5?16d/9:aspect==6?16d/10:av[2]>0?av[2]:(double)size[0]/size[1];
        int dw=aspect==2?w:Math.min(w,(int)Math.round(h*ratio));
        int dh=aspect==2?h:Math.min(h,(int)Math.round(w/ratio));
        int[] screen=screen109;
        dw=Math.max(1,Math.round(dw*screen[0]/100f));dh=Math.max(1,Math.round(dh*screen[1]/100f));
        int x=(w-dw)/2,y=position==1?0:position==2?h-dh:(h-dh)/2;
        x=Math.max(-dw/2,Math.min(w-dw/2,x+Math.round(w*screen[2]/100f)));
        y=Math.max(-dh/2,Math.min(h-dh/2,y+Math.round(h*screen[3]/100f)));
        dest.set(x,y,x+dw,y+dh);
    }
    void draw(){
        if(frame==null||finished||!holder.getSurface().isValid())return;
        if(n64){
            if(!hasSurface151)return;
            if(gpu151){
                Rect bounds=bounds151;
                if(bounds.width()<=0||bounds.height()<=0)return;
                destination151(bounds.width(),bounds.height());
                if(RetroNative.presentN64(holder.getSurface(),dest.left,dest.top,dest.right,dest.bottom,smooth)){
                    directFrames151++;
                    return;
                }
                if(!hasSurface151||!holder.getSurface().isValid())return;
                gpu151=false;
                ForjaDiagnostics116.record(host,system,"GPU direta indisponível. Usando cópia de vídeo nesta sessão.");
            }
            try{snapshot151();}catch(IOException lost){playing=false;fail(lost);return;}
        }
        Canvas canvas;
        try{canvas=holder.lockHardwareCanvas();}catch(IllegalStateException|IllegalArgumentException lost){return;}
        if(canvas==null)return;
        try{
            destination151(canvas.getWidth(),canvas.getHeight());
            paint.setFilterBitmap(smooth);
            canvas.drawColor(Color.BLACK);canvas.drawBitmap(frame,null,dest,paint);
        }finally{holder.unlockCanvasAndPost(canvas);}
    }
    private void metrics108(boolean stopping){
        if(!measure||metricStart108==0)return;
        long now=System.nanoTime(),elapsed=now-metricStart108;
        if(!stopping&&elapsed<30000000000L)return;
        if(elapsed>=2000000000L&&metricFrames108>0){
            double seconds=elapsed/1e9;
            ForjaDiagnostics116.record(host,system,String.format(Locale.ROOT,
                "Desempenho %.1fs: núcleo %.1f/%.1f quadros/s, apresentação %.1f/s, %s %.2f ms/quadro, desenho %.2f ms/apresentação, áudio %.2f ms/quadro, %dx%d, leve=%s, velocidade=%d%%, cópias vídeo=%d, underruns áudio=%d%s",
                seconds,metricFrames108/seconds,av[0]*speed/100.0,metricDraws108/seconds,
                n64?"núcleo":"núcleo+leitura",coreNanos108/1e6/metricFrames108,
                Math.max(0,drawNanos108-readNanos151)/1e6/Math.max(1,metricDraws108),
                audioNanos108/1e6/metricFrames108,size[0],size[1],light,speed,metricCopies108,
                track==null?0:Math.max(0,track.getUnderrunCount()-audioUnderrunsStart108),
                n64?String.format(Locale.ROOT,", vídeo=%s, leitura GPU %.2f ms/quadro",
                    gpu151?"GPU direta":"compatibilidade",readNanos151/1e6/metricFrames108):""));
        }
        metricStart108=stopping?0:now;metricFrames108=metricDraws108=metricCopies108=0;
        audioUnderrunsStart108=track==null?0:track.getUnderrunCount();
        coreNanos108=drawNanos108=audioNanos108=readNanos151=0;
    }
    private final Runnable tick=new Runnable(){
        public void run(){
            if(finished||!playing||!ready){running=false;return;}
            try{
                if(measure&&metricStart108==0){metricStart108=System.nanoTime();audioUnderrunsStart108=track==null?0:track.getUnderrunCount();}
                long frameStart=System.nanoTime();
                advance(true);skipUntilPlaying=false;metrics108(false);
                long now=System.nanoTime();
                if(now-persisted>30000000000L){flush();persisted=now;}
                if(now-lastCheckpoint>120000000000L){checkpoint();lastCheckpoint=now;}
                long period=Math.round(1e11/(av[0]*speed));
                due=n64?N64Pacing150.next(frameStart,System.nanoTime(),due,period):
                    due==0?frameStart+period:now-due>period*3?now+period:due+period;
                worker.postDelayed(this,Math.max(0,(due-System.nanoTime())/1000000));
            }catch(Exception failure){fail(failure);}
        }
    };
    void setPlaying(boolean value){
        if(finished||playing==value)return;
        playing=value;
        worker.post(()->{
            if(!value){
                worker.removeCallbacks(tick);running=false;due=0;queuedShorts150=0;metrics108(true);
                if(track!=null){track.pause();track.flush();}
                flush();
            }else if(ready&&!running&&!finished){running=true;worker.post(tick);}
        });
    }
    void refreshFrame()throws IOException{buttons=0;advance(false);draw();}
    void capture()throws Exception{
        String path=host.getIntent().getStringExtra("capture");
        com.mxlfall.forjaemulador.GameCapture112.write(path==null||path.isEmpty()?null:new File(path),gameName,snapshot151());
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
    void close(){
        if(finished)return;
        finished=true;playing=false;
        worker.post(()->{
            worker.removeCallbacksAndMessages(null);
            metrics108(true);releaseAudio();checkpoint();flush();ready=false;
            try{RetroNative.close();}catch(LinkageError ignored){}
            if((ps1||Classic158.disc(system,cart))&&cart.getParentFile().getName().startsWith("ps1-")&&cart.getParentFile().getParentFile().equals(host.getCacheDir())){
                File[] tracks=cart.getParentFile().listFiles();
                if(tracks!=null)for(File track:tracks)track.delete();
                cart.getParentFile().delete();
            }else{
                cart.delete();
                if(Classic158.supports(system)&&cart.getParentFile().getName().startsWith("classic-")&&
                        cart.getParentFile().getParentFile().equals(host.getCacheDir()))cart.getParentFile().delete();
            }
            thread.quitSafely();
            host.runOnUiThread(host::closed);
        });
    }
}

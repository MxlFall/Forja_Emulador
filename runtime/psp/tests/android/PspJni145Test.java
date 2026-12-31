package com.mxlfall.forjaemulador;

import android.app.Instrumentation;
import android.content.Context;
import android.os.Bundle;
import java.io.*;
import java.nio.*;
import java.nio.file.*;
import java.security.MessageDigest;
import java.util.Arrays;

/** Android app-process JNI path, original guest, disposable data only. */
public final class PspJni145Test extends Instrumentation {
    @Override public void onCreate(Bundle arguments){super.onCreate(arguments);start();}
    private static void require(boolean valid,String reason)throws IOException{if(!valid)throw new IOException(reason);}
    private static File directory(File parent,String child)throws IOException{
        File f=new File(parent,child);if(!f.isDirectory()&&!f.mkdirs())throw new IOException("Directory unavailable");return f.getCanonicalFile();
    }
    private static String hash(File f)throws Exception{
        MessageDigest sha=MessageDigest.getInstance("SHA-256");
        try(InputStream in=new FileInputStream(f)){byte[] buf=new byte[65536];int n;while((n=in.read(buf))!=-1)sha.update(buf,0,n);}
        StringBuilder s=new StringBuilder();for(byte b:sha.digest())s.append(String.format(java.util.Locale.ROOT,"%02x",b&255));return s.toString();
    }
    private static void copy(Context c,String asset,File f)throws IOException{
        try(InputStream in=c.getAssets().open(asset);OutputStream out=new FileOutputStream(f)){byte[] buf=new byte[65536];int n;while((n=in.read(buf))!=-1)out.write(buf,0,n);}
    }
    private final ByteBuffer frame=PspNative145.pixels();
    private final short[] audio=new short[PspNative145.PCM];
    private final int[] shape=new int[3];
    private int audioSamples;
    private void waitColor(boolean green,int keys)throws IOException{
        for(int i=0;i<600;i++){
            audioSamples+=PspNative145.run(keys,0,0,true,frame,audio,shape);
            if(shape[2]==0||shape[0]!=480||shape[1]!=272)continue;
            int pixel=frame.getInt((136*480+240)*4);
            int r=(pixel>>16)&255,g=(pixel>>8)&255,b=pixel&255;
            if(green?g>180&&r<80&&b<80:r>180&&g<80&&b<80)return;
        }
        throw new IOException(green?"JNI: no green frame":"JNI: no red frame");
    }
    private void exercise(Context c,File lib,File fixture,File system,File root,boolean sw)throws Exception{
        File memory=directory(root,"MemoryStick"),saved=directory(memory,"PSP/SAVEDATA/FORJA0141"),slots=directory(root,"Slots");
        File marker=new File(saved,"probe.bin");
        require(!marker.exists(),"proof must use empty data");
        String sha=hash(fixture);
        PspSlot142 codec=new PspSlot142(hash(lib),sha);
        PspNative145.open(lib,fixture,system,memory,sw);
        try{
            double[] av=new double[2];PspNative145.av(av);
            require(av[0]>=30&&av[0]<=120&&av[1]>=8000,"invalid JNI AV contract");
            waitColor(false,0);
            int n=PspNative145.stateSize();
            require(n>0&&n<=PspSlot142.MAX_BYTES,"invalid PSP native state size");
            // Capture the red guest, then write the exact bytes to the slot.
            ByteBuffer state=ByteBuffer.allocateDirect(n);
            PspNative145.capture(state,n);codec.write(slots,"continue.state",state);
            require(codec.verify(slots,"continue.state")==n,"slot not persisted");
            System.out.println("PASS PSP JNI state bytes="+n);
            waitColor(true,1);
            // Let normal save IO finish. Loading a snapshot cannot rewind the Memory Stick.
            for(int i=0;i<120&&!marker.isFile();i++)PspNative145.run(1,0,0,false,frame,audio,shape);
            require(marker.isFile()&&Arrays.equals(Files.readAllBytes(marker.toPath()),"FORJA-PSP-141\n".getBytes(java.nio.charset.StandardCharsets.UTF_8)),"native save not persisted");
            ByteBuffer restored=codec.read(slots,"continue.state");PspNative145.restore(restored,restored.remaining());
            waitColor(false,0);
            require(audioSamples>0,"no JNI audio");
            // A separate thread cannot touch a live session.
            final boolean[] rejected={false};
            Thread wrong=new Thread(()->{try{PspNative145.av(new double[2]);}catch(IOException expected){rejected[0]=true;}});
            wrong.start();wrong.join();require(rejected[0],"worker gate failed");
        }finally{PspNative145.close();}
        PspNative145.open(lib,fixture,system,memory,sw);
        try{waitColor(false,0);ByteBuffer restored=codec.read(slots,"continue.state");PspNative145.restore(restored,restored.remaining());waitColor(false,0);}
        finally{PspNative145.close();}
        if(!sw)for(int profile:new int[]{1,2}){
            PspNative145.open(lib,fixture,system,memory,false,profile);
            try{
                waitColor(false,0);
                ByteBuffer restored=codec.read(slots,"continue.state");
                PspNative145.restore(restored,restored.remaining());
                audioSamples=0;
                waitColor(true,1);
                require(audioSamples>0,"no JNI audio under profile "+profile);
            }finally{PspNative145.close();}
        }
        require(marker.isFile()&&Arrays.equals(Files.readAllBytes(marker.toPath()),"FORJA-PSP-141\n".getBytes(java.nio.charset.StandardCharsets.UTF_8))&&sha.equals(hash(fixture)),"save or original changed after reopen");
        System.out.println("PASS PSP JNI frame/audio, state roundtrip, worker gate, save and reopen "+(sw?"software":"GLES3"));
    }
    @Override public void onStart(){
        Bundle result=new Bundle();
        try{
            Context c=getTargetContext();
            File lib=new File(c.getApplicationInfo().nativeLibraryDir,"libforja_psp.so").getCanonicalFile();
            File root=directory(c.getFilesDir(),"probe"),system=directory(root,"system"),assets=directory(system,"PPSSPP");
            File fixture=new File(root,"EBOOT.PBP");copy(c,"EBOOT.PBP",fixture);copy(c,"compat.ini",new File(assets,"compat.ini"));
            exercise(c,lib,fixture,system,directory(root,"software"),true);
            exercise(c,lib,fixture,system,directory(root,"hardware"),false);
            result.putString("stream","\nPASS PSP JNI Android app-process: both renderers, state and persistence\n");finish(android.app.Activity.RESULT_OK,result);
        }catch(Throwable failure){
            android.util.Log.e("ForjaPsp145","PSP JNI proof failed",failure);
            result.putString("stream","\nFAIL PSP JNI: "+failure+"\n");finish(android.app.Activity.RESULT_CANCELED,result);
        }
    }
}

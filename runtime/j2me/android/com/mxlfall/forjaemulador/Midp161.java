package com.mxlfall.forjaemulador;

import android.app.Service;
import android.content.Intent;
import android.graphics.Bitmap;
import android.os.*;
import dalvik.system.InMemoryDexClassLoader;
import java.io.*;
import java.net.*;
import java.nio.ByteBuffer;
import java.security.*;
import java.util.*;
import javax.microedition.midlet.MIDlet;
import javax.microedition.lcdui.Display;
import javax.microedition.rms.RecordStore;

/** One isolated UID per launch. No game paths or host Context go to the suite. */
public final class Midp161 extends Service {
    static final int OPEN=1,KEY=2,PAUSE=3,PLAY=4,SCREEN=5,TOUCH=6,STOP=7;
    static final int FRAME=10,ERROR=11,EXIT=12,VIBRATE=13,STORE=14,STAGE=15;
    public static volatile Handler loop;
    public static volatile ClassLoader loader;
    public static volatile Map<String,String> properties;
    public static volatile int width,height;
    public static volatile boolean paused;
    private static volatile ByteBuffer pixels;
    private static volatile IBinder host;
    private static volatile int stage;
    private static MIDlet app;
    private static volatile boolean background;

    private static boolean send(int code,int value,byte[] payload){
        Parcel data=Parcel.obtain(),reply=Parcel.obtain();
        try{
            if(host==null)return false;
            if(payload!=null)data.writeByteArray(payload);else data.writeInt(value);
            boolean sync=code==STORE||code==FRAME;
            return host.transact(code,data,sync?reply:null,sync?0:IBinder.FLAG_ONEWAY)&&(!sync||reply.readInt()==1);
        }catch(Exception failure){return false;}
        finally{data.recycle();reply.recycle();}
    }
    public static boolean vibrate(int ms){return ms>=0&&send(VIBRATE,ms,null);}
    public static void exit(){send(EXIT,0,null);}
    public static void resume(){if(!background)loop.post(()->event(PLAY,0,0,0));}
    public static synchronized void frame(Bitmap bitmap){
        if(paused||pixels==null)return;
        // The synchronous callback acknowledges consumption before the next
        // producer write. Pixels never traverse the Binder transaction buffer.
        pixels.rewind();
        bitmap.copyPixelsToBuffer(pixels);
        if(!send(FRAME,0,null))send(ERROR,110002,null);
    }
    private static final class Resources161 extends ClassLoader {
        final Map<String,byte[]> files;
        Resources161(ClassLoader parent,Map<String,byte[]> resources){super(parent);files=resources;}
        @Override protected URL findResource(String name){
            byte[] bytes=files.get(name);
            if(bytes==null)return null;
            try{
                return new URL(null,"midlet:/"+name,new URLStreamHandler(){
                    protected URLConnection openConnection(URL url){
                        return new URLConnection(url){
                            public void connect(){}
                            public InputStream getInputStream(){return new ByteArrayInputStream(bytes);}
                            public int getContentLength(){return bytes.length;}
                        };
                    }
                });
            }catch(MalformedURLException invalid){return null;}
        }
    }
    private void boot(ParcelFileDescriptor fd,String sha,byte[] rms,SharedMemory video){
        try(InputStream src=new ParcelFileDescriptor.AutoCloseInputStream(fd)){
            stage=1;send(STAGE,stage,null);
            try{pixels=video.mapReadWrite();}finally{video.close();}
            stage=2;send(STAGE,stage,null);
            RecordStore.init161(rms,bytes->send(STORE,0,bytes));
            stage=3;send(STAGE,stage,null);
            MessageDigest digest=MessageDigest.getInstance("SHA-256");
            ByteArrayOutputStream out=new ByteArrayOutputStream();
            byte[] block=new byte[16384];
            for(int n;(n=src.read(block))!=-1;){
                if(n+out.size()>32*1024*1024)throw new IOException();
                digest.update(block,0,n);out.write(block,0,n);
            }
            stage=4;send(STAGE,stage,null);
            StringBuilder check=new StringBuilder();
            for(byte v:digest.digest())check.append(String.format(Locale.ROOT,"%02x",v&255));
            if(!check.toString().equals(sha))throw new IOException();
            stage=5;send(STAGE,stage,null);
            MidletPackage161 suite=new MidletPackage161(new ByteArrayInputStream(out.toByteArray()));
            stage=6;send(STAGE,stage,null);
            properties=Collections.unmodifiableMap(suite.manifest);
            System.setProperty("microedition.platform","Forja");
            System.setProperty("microedition.configuration","CLDC-1.1");
            System.setProperty("microedition.profiles","MIDP-2.0");
            System.setProperty("microedition.encoding","UTF-8");
            System.setProperty("microedition.locale",Locale.getDefault().toString());
            stage=7;send(STAGE,stage,null);
            SuiteResources166.install(suite.resources);
            loader=new InMemoryDexClassLoader(ByteBuffer.wrap(suite.dex),new Resources161(getClassLoader(),suite.resources));
            Thread.currentThread().setContextClassLoader(loader);
            stage=8;send(STAGE,stage,null);
            Class<?> type=loader.loadClass(suite.entry);
            if(type.getClassLoader()!=loader)throw new IOException();
            stage=9;send(STAGE,stage,null);
            app=type.asSubclass(MIDlet.class).getDeclaredConstructor().newInstance();
            stage=10;send(STAGE,stage,null);
            app.start161();
        }catch(Throwable e){fail(e);}
    }
    private static void fail(Throwable e){
        for(int depth=0;depth<5&&e.getCause()!=null;depth++) {
            if(e instanceof LinkageError)break;
            e=e.getCause();
        }
        android.util.Log.w("ForjaMIDP","Falha no MIDlet: "+e.getClass().getName());
        // Isolated UIDs cannot reliably write logcat. Report only bounded
        // numeric diagnostics, never user-supplied text or game paths.
        int kind=e instanceof LinkageError?1:e instanceof IOException?2:e instanceof NullPointerException?3:
            e instanceof SecurityException?4:e instanceof IllegalStateException?5:e instanceof IllegalArgumentException?6:e instanceof OutOfMemoryError?7:e instanceof IndexOutOfBoundsException?8:0;
        int line=0;
        for(StackTraceElement at:e.getStackTrace())if(at.getClassName().equals(Midp161.class.getName())){
            line=Math.max(0,Math.min(999,at.getLineNumber()));break;
        }
        send(ERROR,stage*10000+line*10+kind,null);
    }
    private static void event(int code,int a,int b,int c){
        try{
            Display d=Display.getDisplay(app);
            switch(code){
                case SCREEN:d.redraw161();break;
                case KEY:d.key161(a,b!=0);break;
                case TOUCH:d.pointer161(a,b,c);break;
                case PAUSE:
                    background=paused=true;
                    javax.microedition.media.Manager.pause161();
                    if(app!=null)app.pause161();
                    break;
                case PLAY:
                    background=false;
                    if(paused&&app!=null){paused=false;app.start161();d.redraw161();}
                    break;
                case STOP:
                    paused=true;
                    if(app!=null)app.close161();
                    exit();break;
            }
        }catch(Throwable failure){fail(failure);}
    }
    private final Binder binder=new Binder(){
        protected boolean onTransact(int code,Parcel p,Parcel reply,int flags)throws RemoteException{
            if(code==OPEN&&host==null){
                host=p.readStrongBinder();
                ParcelFileDescriptor fd=ParcelFileDescriptor.CREATOR.createFromParcel(p);
                String sha=p.readString();byte[] rms=p.createByteArray();
                width=p.readInt();height=p.readInt();
                SharedMemory video=SharedMemory.CREATOR.createFromParcel(p);
                loop.post(()->boot(fd,sha,rms,video));return true;
            }
            if(code>=KEY&&code<=STOP){
                int a=p.readInt(),b=p.readInt(),c=p.readInt();
                loop.post(()->event(code,a,b,c));return true;
            }
            return super.onTransact(code,p,reply,flags);
        }
    };
    @Override public void onCreate(){
        super.onCreate();
        if(!android.os.Process.isIsolated())throw new SecurityException("MIDP exige isolamento");
        // This process contains only this suite. A background game loop may
        // fail after startApp returns. Report it before the host unbinds.
        Thread.setDefaultUncaughtExceptionHandler((thread,error)->fail(error));
        HandlerThread worker=new HandlerThread("Forja-MIDP");worker.start();loop=new Handler(worker.getLooper());
    }
    @Override public IBinder onBind(Intent intent){return binder;}
    @Override public void onDestroy(){
        super.onDestroy();
        if(android.os.Process.isIsolated())android.os.Process.killProcess(android.os.Process.myPid());
    }
}

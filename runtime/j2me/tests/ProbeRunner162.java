package com.mxlfall.forjaemulador;

import android.app.*;
import android.content.*;
import android.os.*;
import android.view.KeyEvent;
import java.io.*;
import java.nio.file.Files;
import java.util.concurrent.*;
import javax.microedition.rms.RecordStore;

/** Quick Android check independent of the native cores. The full suite also tests GameVault. */
public final class ProbeRunner162 extends Instrumentation {
    @Override public void onCreate(Bundle args){super.onCreate(args);start();}
    @Override public void onStart(){
        Bundle result=new Bundle();
        try{
            Context ctx=getTargetContext();
            File home=Files.createTempDirectory(ctx.getCacheDir().toPath(),"probe").toFile().getCanonicalFile();
            File jar=new File(home,"Probe.jar");
            try(InputStream in=ctx.getAssets().open("Probe.bin")){Files.copy(in,jar.toPath());}
            for(int cycle=0;cycle<2;cycle++){
                BlockingQueue<Integer> response=new LinkedBlockingQueue<>();
                Intent intent=new Intent(ctx,MidletActivity161.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    .putExtra("home",home.getPath()).putExtra("jar",jar.getPath()).putExtra("sha",GameTree106.sha(jar,()->false))
                    .putExtra("ready",new ResultReceiver(new Handler(Looper.getMainLooper())){
                        protected void onReceiveResult(int code,Bundle data){response.offer(code);}
                    });
                Activity host=startActivitySync(intent);
                if(!Integer.valueOf(1).equals(response.poll(40,TimeUnit.SECONDS)))throw new AssertionError("Frame "+cycle);
                if(cycle==0){
                    runOnMainSync(()->{
                        host.dispatchKeyEvent(new KeyEvent(KeyEvent.ACTION_DOWN,KeyEvent.KEYCODE_5));
                        host.dispatchKeyEvent(new KeyEvent(KeyEvent.ACTION_UP,KeyEvent.KEYCODE_5));
                    });
                }
                File rms=new File(home,"Saves/RMS/records.dat");
                boolean matched=false;
                for(int n=0;n<100&&!matched;n++){
                    Thread.sleep(40);
                    if(!rms.exists())continue;
                    RecordStore.init161(Files.readAllBytes(rms.toPath()),null);
                    RecordStore rs=RecordStore.openRecordStore("probe",false);
                    matched=rs.getRecord(1)[0]==(cycle==0?53:54);rs.closeRecordStore();
                }
                if(!matched)throw new AssertionError("RMS "+cycle);
                runOnMainSync(host::finish);waitForIdleSync();
            }
            result.putString("forja_midp","PASS");finish(Activity.RESULT_OK,result);
        }catch(Throwable error){result.putString("stack",android.util.Log.getStackTraceString(error));finish(0,result);}
    }
}

package com.mxlfall.forjaemulador;

import android.app.*;
import android.content.*;
import android.os.*;
import android.view.KeyEvent;
import java.io.*;
import java.nio.file.Files;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;
import javax.microedition.rms.RecordStore;
import static com.mxlfall.forjaemulador.Block7Instrumentation.check;

final class MidletAndroid161 {
    static void run(Instrumentation test)throws Exception{
        Context ctx=test.getTargetContext();
        File root=Files.createTempDirectory(ctx.getCacheDir().toPath(),"midp161-").toFile().getCanonicalFile();
        try{
            File jar=new File(root,"Probe161.jar");
            try(InputStream in=test.getContext().getAssets().open(jar.getName())){Files.copy(in,jar.toPath());}
            check(Midlet158.inspect(jar).entry.equals("Probe161"),"MIDlet metadata");
            String sha=GameTree106.sha(jar,()->false);
            File console=GameTree106.directory(GameTree106.directory(root,"Celular"),"Java ME");
            for(int run=0;run<2;run++){
                GameVault106 vault=new GameVault106(ctx,console,root,"j2me","saf53:j2me:content://forja/probe",sha,"Probe161","",false,()->false);
                vault.restoreForLaunch113();
                File dir=vault.prepareEngineStorage139();
                check(dir.equals(new File(vault.home,"Saves/RMS")),"Single RMS directory");
                File file=new File(dir,"records.dat");
                CountDownLatch done=new CountDownLatch(1);
                AtomicInteger result=new AtomicInteger(-1);
                Intent intent=new Intent(ctx,MidletActivity161.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    .putExtra("home",vault.home.getPath()).putExtra("jar",jar.getPath()).putExtra("sha",sha)
                    .putExtra("ready",new ResultReceiver(new Handler(Looper.getMainLooper())){
                        protected void onReceiveResult(int code,Bundle data){result.set(code);done.countDown();}
                    });
                Activity activity=test.startActivitySync(intent);
                try{
                    check(done.await(40,TimeUnit.SECONDS)&&result.get()==1,"First frame in isolated MIDlet");
                    if(run==0){
                        test.runOnMainSync(()->{
                            activity.dispatchKeyEvent(new KeyEvent(KeyEvent.ACTION_DOWN,KeyEvent.KEYCODE_5));
                            activity.dispatchKeyEvent(new KeyEvent(KeyEvent.ACTION_UP,KeyEvent.KEYCODE_5));
                        });
                    }
                    int expected=run==0?53:54;
                    long end=SystemClock.elapsedRealtime()+4000;
                    while(value(file)!=expected&&SystemClock.elapsedRealtime()<end)Thread.sleep(40);
                    check(value(file)==expected,"MIDlet keypad and RMS reopen");
                    check(LibraryData109.inspect(vault.home,"j2me",sha,()->false).activeSaves==1,"MIDlet save count");
                }finally{test.runOnMainSync(activity::finish);test.waitForIdleSync();}
            }
        }finally{Block7Instrumentation.remove(root);}
    }
    private static int value(File file)throws Exception{
        if(!file.isFile())return -1;
        synchronized(RecordStore.class){
            RecordStore.init161(Files.readAllBytes(file.toPath()),null);
            RecordStore record=RecordStore.openRecordStore("probe",false);
            try{return record.getRecord(1)[0];}finally{record.closeRecordStore();}
        }
    }
}

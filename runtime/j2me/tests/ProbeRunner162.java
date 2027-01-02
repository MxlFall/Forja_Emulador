package com.mxlfall.forjaemulador;

import android.app.*;
import android.content.*;
import android.os.*;
import android.view.*;
import android.graphics.*;
import android.widget.ImageButton;
import android.content.pm.ActivityInfo;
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
            File cap=new File(home,"- Capturas de Tela");
            if(!cap.mkdir())throw new IOException();
            File jar=new File(home,"Probe.jar");
            try(InputStream in=ctx.getAssets().open("Probe.bin")){Files.copy(in,jar.toPath());}
            for(int cycle=0;cycle<2;cycle++){
                BlockingQueue<Integer> response=new LinkedBlockingQueue<>();
                Intent intent=new Intent(ctx,MidletActivity161.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    .putExtra("capture",cap.getPath()).putExtra("title","Probe")
                    .putExtra("home",home.getPath()).putExtra("jar",jar.getPath()).putExtra("sha",GameTree106.sha(jar,()->false))
                    .putExtra("ready",new ResultReceiver(new Handler(Looper.getMainLooper())){
                        protected void onReceiveResult(int code,Bundle data){response.offer(code);}
                    });
                Activity host=startActivitySync(intent);
                if(!Integer.valueOf(1).equals(response.poll(40,TimeUnit.SECONDS)))throw new AssertionError("Frame "+cycle);
                if(cycle==0){
                    layout(host,false);
                    layout(host,true);
                    runOnMainSync(()->find(host.getWindow().getDecorView(),"Captura de tela").performClick());
                    File shot=new File(cap,"Probe - captura001.png");
                    Bitmap image=null;
                    for(int n=0;n<100&&image==null;n++){
                        Thread.sleep(50);
                        if(shot.isFile())image=BitmapFactory.decodeFile(shot.getPath());
                    }
                    if(image==null||image.getWidth()!=240||image.getHeight()!=320||
                        (image.getPixel(0,0)&0xffffff)!=0xffcc66)throw new AssertionError("PNG");
                    image.recycle();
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
    private View find(View v,String label){
        if(label==null?v instanceof SurfaceView:label.equals(v.getContentDescription()))return v;
        if(v instanceof ViewGroup){
            ViewGroup group=(ViewGroup)v;
            for(int i=0;i<group.getChildCount();i++){
                View match=find(group.getChildAt(i),label);
                if(match!=null)return match;
            }
        }
        return null;
    }
    private void layout(Activity host,boolean landscape)throws Exception{
        runOnMainSync(()->host.setRequestedOrientation(landscape?ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE:
                ActivityInfo.SCREEN_ORIENTATION_PORTRAIT));
        waitForIdleSync();
        boolean[] oriented={false};
        for(int i=0;i<80&&!oriented[0];i++){
            Thread.sleep(100);
            runOnMainSync(()->{
                View root=host.getWindow().getDecorView();
                oriented[0]=root.getWidth()>0&&(root.getWidth()>root.getHeight())==landscape;
            });
        }
        if(!oriented[0])throw new AssertionError("Orientation");
        Thread.sleep(700);
        waitForIdleSync();
        runOnMainSync(()->{
            View root=host.getWindow().getDecorView();
            String[] labels={null,"Captura de tela","Forja","Esq.","Dir.","▲","◀","OK","▶","▼",
                "1","2","3","4","5","6","7","8","9","*","0","#"};
            Rect[] frames=new Rect[labels.length];
            for(int i=0;i<labels.length;i++){
                View v=find(root,labels[i]);
                Rect box=frames[i]=new Rect();
                if(v==null||!v.getGlobalVisibleRect(box)||box.width()!=v.getWidth()||box.height()!=v.getHeight())
                    throw new AssertionError("Missing/clipped "+labels[i]);
                if((i==1||i==2)&&(!(v instanceof ImageButton)||box.bottom>frames[0].top))
                    throw new AssertionError("Toolbar "+labels[i]);
                for(int k=0;k<i;k++)if(Rect.intersects(box,frames[k]))
                    throw new AssertionError("Overlap "+labels[i]+" / "+labels[k]);
            }
        });
        Bitmap image=getUiAutomation().takeScreenshot();
        String name=landscape?"landscape":"portrait";
        try(OutputStream out=getTargetContext().openFileOutput("midp-"+name+".png",Context.MODE_PRIVATE)){
            if(!image.compress(Bitmap.CompressFormat.PNG,100,out))throw new IOException();
        }finally{image.recycle();}
    }
}

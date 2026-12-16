package com.mxlfall.forja;

import android.app.*;
import android.content.*;
import android.graphics.*;
import android.os.*;
import android.view.*;
import android.webkit.WebView;
import android.widget.ImageView;
import java.io.*;
import java.lang.reflect.*;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.*;

/** Invoked only by Block7 on a fresh, disposable API 29 AVD. */
public final class RetroAndroid {
    private final Instrumentation test;
    private WebView web;
    private RetroActivity game;
    private RetroSession session;
    private String firstRoot;
    private static void require(boolean value,String message){if(!value)throw new AssertionError(message);}
    private static Object field(Object o,String name)throws Exception{
        Field f=o.getClass().getDeclaredField(name);f.setAccessible(true);return f.get(o);
    }
    private <T> T ui(Callable<T> task)throws Exception{
        FutureTask<T> result=new FutureTask<>(task);test.runOnMainSync(result);
        return result.get(10,TimeUnit.SECONDS);
    }
    private String js(String code)throws Exception{
        ArrayBlockingQueue<String> queue=new ArrayBlockingQueue<>(1);
        ui(()->{web.evaluateJavascript(code,v->queue.offer(String.valueOf(v)));return true;});
        String result=queue.poll(8,TimeUnit.SECONDS);
        require(result!=null,"JS timeout");return result;
    }
    private void waitUntil(Callable<Boolean> ready,String message)throws Exception{
        long deadline=SystemClock.elapsedRealtime()+20000;
        while(!ready.call()){
            if(SystemClock.elapsedRealtime()>deadline)throw new AssertionError(message+" "+js("navigator.userAgent+' '+document.body.innerText.slice(0,240)"));
            Thread.sleep(100);
        }
    }
    private void action(String value)throws Exception{
        js("(()=>{const b=document.createElement('button');b.dataset.act='"+value+"';document.body.appendChild(b);b.click();b.remove();return true})()");
    }
    private static View find(View v,String label){
        if(label.equals(v.getContentDescription()))return v;
        if(v instanceof ViewGroup){
            ViewGroup group=(ViewGroup)v;
            for(int i=0;i<group.getChildCount();i++){View child=find(group.getChildAt(i),label);if(child!=null)return child;}
        }
        return null;
    }
    private View key(String label){
        View v=find(game.getWindow().getDecorView(),label);
        require(v!=null,"Missing view "+label);return v;
    }
    private void click(String label)throws Exception{
        ui(()->{View v=key(label);require(v.isShown()&&v.performClick(),"Click "+label);return true;});
    }
    private void touch(String name,int action){
        View v=key(name);
        require(v.isShown()&&v.getWidth()>0&&((ImageView)v).getDrawable()!=null,"Artwork "+name);
        long now=SystemClock.uptimeMillis();
        MotionEvent e=MotionEvent.obtain(now,now,action,v.getWidth()/2f,v.getHeight()/2f,0);
        try{require(v.dispatchTouchEvent(e),"Touch "+name);}finally{e.recycle();}
    }
    private <T> T worker(Callable<T> task)throws Exception{
        FutureTask<T> result=new FutureTask<>(task);session.worker.post(result);return result.get(10,TimeUnit.SECONDS);
    }
    private void open(String sys)throws Exception{
        Instrumentation.ActivityMonitor monitor=test.addMonitor(RetroActivity.class.getName(),null,false);
        action("tab:Todos");
        String lookup="Array.from(document.querySelectorAll('.game-open38')).find(x=>x.dataset.act.indexOf('continue38:saf53:"+sys+":')===0)";
        waitUntil(()->"true".equals(js("!!"+lookup)),"Import "+sys);
        js(lookup+".click()");
        game=(RetroActivity)test.waitForMonitorWithTimeout(monitor,15000);
        test.removeMonitor(monitor);
        require(game!=null,"Launch "+sys+" "+js("document.body.innerText.slice(-300)"));
        waitUntil(()->ui(()->field(game,"session")!=null),"Activity");
        session=(RetroSession)field(game,"session");
        waitUntil(()->session.frames>45&&session.playing,"Frame "+sys);
        require(sys.equals(game.system)&&session.track!=null,"Engine/PCM");
    }
    private void closeGame()throws Exception{
        ui(()->{Method m=RetroActivity.class.getDeclaredMethod("leave");m.setAccessible(true);m.invoke(game);return true;});
        waitUntil(()->ui(()->game.isDestroyed()&&web.hasWindowFocus()),"Return");
        require(!session.thread.isAlive()&&session.track==null,"Leaked worker/audio");
    }
    private void exercise(String sys)throws Exception{
        open(sys);
        boolean snes="snes".equals(sys);
        String root=session.saves.root.getPath();
        if(firstRoot==null)firstRoot=root;else require(!firstRoot.equals(root),"Save collision");
        long start=SystemClock.elapsedRealtime(),initial=session.frames;
        Set<Integer> colors=new HashSet<>();
        for(int i=0;i<25;i++){
            Thread.sleep(80);
            colors.add(worker(()->session.frame.getPixel(0,0)));
        }
        long elapsed=SystemClock.elapsedRealtime()-start,frames=session.frames-initial;
        require(colors.size()>2&&frames>5,"Video");
        ui(()->{
            String[] names={"A","B","Start","Select","Esquerda","Cima","Direita","Baixo","X","Y","L","R"};
            int[] masks={256,1,8,4,64,16,128,32,512,2,1024,2048};
            for(int i=0;i<(snes?12:8);i++){
                touch(names[i],0);require(session.buttons==masks[i],names[i]+" mask "+session.buttons);
                touch(names[i],1);require(session.buttons==0,"Release");
            }
            touch("A",0);touch("Direita",0);touch("Cima",0);return true;
        });
        Thread.sleep(240);
        require(session.buttons==0x190,"Multiple owners");
        byte[] held=worker(()->RetroNative.get(0));
        require((held[snes?1:0]&255)==(snes?9:137),"Cartridge input");
        click("Forja");Thread.sleep(200);
        long paused=session.frames;Thread.sleep(180);
        require(paused==session.frames&&!session.playing&&session.buttons==0,"Pause");
        click("Ocultar controle");
        require(ui(()->!key("A").isShown()),"Hide");
        click("Forja");click("Mostrar controle");
        click("Forja");click("Silenciar");
        require(session.muted,"Mute");click("Forja");click("Ativar som");
        require(!session.muted,"Unmute");
        click("Forja");click("Editar layout");
        ui(()->{
            ForjaEngineOverlay overlay=(ForjaEngineOverlay)field(game,"overlay");
            require(overlay.editing(),"Layout");
            overlay.finish(false);return true;
        });
        click("Forja");click("Salvar slot rápido");
        waitUntil(()->session.playing,"Quick save");
        click("Forja");
        worker(()->{
            RetroSaves slots=session.saves;
            slots.save(1,session.frame);
            byte[] saved=RetroNative.get(0);
            require(slots.current(7).image.length()>0&&slots.current(1).image.length()>0,"Thumbnails");
            session.refreshFrame();
            require(!Arrays.equals(saved,RetroNative.get(0)),"Progress");
            slots.load(1);require(Arrays.equals(saved,RetroNative.get(0)),"Load");
            slots.load(7);
            RetroSaves wrong=new RetroSaves(slots.root,slots.rom,"invalid");
            try{wrong.load(1);throw new AssertionError("Wrong version");}catch(IOException expected){}
            slots.delete(1);require(slots.current(1)==null,"Delete");
            RetroNative.reset();session.refreshFrame();session.capture();
            return true;
        });
        click("Salvar/Carregar Slot");
        waitUntil(()->ui(()->find(game.getWindow().getDecorView(),"Opções do slot 7")!=null),"Slot panel");
        ui(()->{game.onBackPressed();return true;});
        session.speed=50;
        click("Continuar");
        Thread.sleep(1500);
        int slow=worker(()->session.track.getPlaybackRate());
        require(slow==(int)Math.round(session.av[1])/2,"Playback rate");
        android.util.Log.i("ForjaRetro",sys+" frames="+frames+" elapsedMs="+elapsed+" PSS KiB="+Debug.getPss()+" audioHz="+slow+" "+session.report);
        click("Forja");
        worker(()->{
            byte[] b=RetroNative.get(0);b[100]=72;
            require(RetroNative.put(0,b),"RAM write");return true;
        });
        closeGame();open(sys);
        require(worker(()->RetroNative.get(0)[100])==72,"SRAM reopen");
        closeGame();
    }
    public RetroAndroid(Instrumentation test){this.test=test;}
    public void run()throws Exception{
        Context c=test.getTargetContext();
        File dir=new File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOCUMENTS),".Forja/Nintendo");
        File nes=new File(dir,"Nintendo NES/forja-test.nes"),snes=new File(dir,"Super Nintendo/forja-test.sfc");
        nes.getParentFile().mkdirs();snes.getParentFile().mkdirs();
        Files.write(nes.toPath(),Cartridges.nes(),StandardOpenOption.CREATE_NEW);
        Files.write(snes.toPath(),Cartridges.snes(),StandardOpenOption.CREATE_NEW);
        try{
            Activity main=test.startActivitySync(new Intent().setClassName(c,c.getPackageName()+".MainActivity").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
            web=(WebView)field(main,"web");
            waitUntil(()->"true".equals(js("typeof window.ForjaRetroResult105==='function'&&!!document.querySelector('[data-act]')")),"Launcher initialization");
            action("scanForja121");
            exercise("nes");exercise("snes");
            ui(()->{main.finish();return true;});
        }finally{nes.delete();snes.delete();}
    }
}

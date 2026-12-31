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
        return result.get(30,TimeUnit.SECONDS);
    }
    private String js(String code)throws Exception{
        ArrayBlockingQueue<String> queue=new ArrayBlockingQueue<>(1);
        ui(()->{web.evaluateJavascript(code,v->queue.offer(String.valueOf(v)));return true;});
        String result=queue.poll(8,TimeUnit.SECONDS);
        require(result!=null,"JS timeout");return result;
    }
    private void waitUntil(Callable<Boolean> ready,String message)throws Exception{
        long deadline=SystemClock.elapsedRealtime()+45000;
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
    // Settings are an actual AlertDialog, not part of the Activity decor.
    // Find the requested option by its visible accessible label, scrolling the list if needed.
    private static android.view.accessibility.AccessibilityNodeInfo exactText(
            android.view.accessibility.AccessibilityNodeInfo root,String label){
        for(android.view.accessibility.AccessibilityNodeInfo node:root.findAccessibilityNodeInfosByText(label)){
            if(label.contentEquals(node.getText()==null?"":node.getText())&&node.isVisibleToUser())return node;
            node.recycle();
        }
        return null;
    }
    private static boolean scrollDialog(android.view.accessibility.AccessibilityNodeInfo root){
        if(root.isScrollable()&&root.performAction(android.view.accessibility.AccessibilityNodeInfo.ACTION_SCROLL_FORWARD))return true;
        for(int i=0;i<root.getChildCount();i++){
            android.view.accessibility.AccessibilityNodeInfo child=root.getChild(i);
            if(child==null)continue;
            boolean moved;
            try{moved=scrollDialog(child);}finally{child.recycle();}
            if(moved)return true;
        }
        return false;
    }
    private static boolean clickDialogRow(android.view.accessibility.AccessibilityNodeInfo label){
        // Android ListView delegates ACTION_CLICK to the actual adapter item.
        // Do not tap screen coordinates while the list is scrolling.
        android.view.accessibility.AccessibilityNodeInfo node=android.view.accessibility.AccessibilityNodeInfo.obtain(label);
        try{
            for(int depth=0;node!=null&&depth<6;depth++){
                CharSequence type=node.getClassName();
                if(node.isScrollable()||(type!=null&&type.toString().endsWith("ListView")))return false;
                if(node.isVisibleToUser()&&(node.getActions()&android.view.accessibility.AccessibilityNodeInfo.ACTION_CLICK)!=0
                    &&node.performAction(android.view.accessibility.AccessibilityNodeInfo.ACTION_CLICK))return true;
                android.view.accessibility.AccessibilityNodeInfo parent=node.getParent();
                node.recycle();node=parent;
            }
            return false;
        }finally{if(node!=null)node.recycle();}
    }
    // A stock Android 10 single-row AlertDialog can advertise ACTION_CLICK on
    // neither the TextView nor its parent. Exercise the actual touch listener
    // only after the same non-scrolling confirmation row is stable twice.
    private void tapMove113()throws Exception{
        UiAutomation automation=test.getUiAutomation();
        long deadline=SystemClock.elapsedRealtime()+15000;
        Rect previous=null;
        int window=-1;
        while(SystemClock.elapsedRealtime()<deadline){
            Thread.sleep(250);
            android.view.accessibility.AccessibilityNodeInfo root=automation.getRootInActiveWindow();
            if(root==null)continue;
            try{
                if(!test.getTargetContext().getPackageName().contentEquals(
                        root.getPackageName()==null?"":root.getPackageName()))continue;
                android.view.accessibility.AccessibilityNodeInfo title=exactText(root,"Excluir as origens somente após verificar cada cópia?");
                if(title==null)continue;
                title.recycle();
                android.view.accessibility.AccessibilityNodeInfo row=exactText(root,"Mover 1 jogo(s)");
                if(row==null)continue;
                Rect bounds=new Rect(),visible=new Rect();
                try{
                    row.getBoundsInScreen(bounds);root.getBoundsInScreen(visible);
                    if(!row.isEnabled()||!bounds.intersect(visible)||bounds.isEmpty())continue;
                }finally{row.recycle();}
                if(!bounds.equals(previous)||root.getWindowId()!=window){
                    previous=bounds;window=root.getWindowId();continue;
                }
                long down=SystemClock.uptimeMillis();
                for(int action:new int[]{MotionEvent.ACTION_DOWN,MotionEvent.ACTION_UP}){
                    MotionEvent event=MotionEvent.obtain(down,SystemClock.uptimeMillis(),action,
                        bounds.exactCenterX(),bounds.exactCenterY(),0);
                    event.setSource(InputDevice.SOURCE_TOUCHSCREEN);
                    try{require(automation.injectInputEvent(event,true),"Android rejected move touch");}
                    finally{event.recycle();}
                    if(action==MotionEvent.ACTION_DOWN)Thread.sleep(70);
                }
                test.waitForIdleSync();
                android.util.Log.i("ForjaRetro","Confirmed move with a touchscreen tap");
                return;
            }finally{root.recycle();}
        }
        throw new AssertionError("Move confirmation did not stabilize");
    }
    private void chooseDialogOption(String title,String label)throws Exception{
        UiAutomation automation=test.getUiAutomation();
        long deadline=SystemClock.elapsedRealtime()+15000;
        boolean sawTitle=false,sawItem=false;
        while(SystemClock.elapsedRealtime()<deadline){
            android.view.accessibility.AccessibilityNodeInfo root=automation.getRootInActiveWindow();
            if(root!=null){
                try{
                    android.view.accessibility.AccessibilityNodeInfo heading=exactText(root,title);
                    if(heading!=null){
                        sawTitle=true;heading.recycle();
                        android.view.accessibility.AccessibilityNodeInfo item=exactText(root,label);
                        if(item!=null){
                            sawItem=true;
                            boolean accepted;
                            try{accepted=clickDialogRow(item);}finally{item.recycle();}
                            if(accepted){
                                android.util.Log.i("ForjaRetro","Activated dialog row: "+label);
                                test.waitForIdleSync();return;
                            }
                        }else scrollDialog(root);
                    }
                }finally{root.recycle();}
            }
            Thread.sleep(250);
        }
        throw new AssertionError(sawItem?"Dialog row not actionable "+label:sawTitle?"Missing dialog option "+label:"Missing dialog "+title);
    }
    private void touch(String name,int action){
        View v=key(name);
        require(v.isShown()&&v.getWidth()>0&&((ImageView)v).getDrawable()!=null,"Artwork "+name);
        long now=SystemClock.uptimeMillis();
        MotionEvent e=MotionEvent.obtain(now,now,action,v.getWidth()/2f,v.getHeight()/2f,0);
        try{require(v.dispatchTouchEvent(e),"Touch "+name);}finally{e.recycle();}
    }
    private void pointer132(View v,long down,int action,int[] ids,float[] xs,float[] ys){
        MotionEvent.PointerProperties[] properties=new MotionEvent.PointerProperties[ids.length];
        MotionEvent.PointerCoords[] coords=new MotionEvent.PointerCoords[ids.length];
        for(int i=0;i<ids.length;i++){
            properties[i]=new MotionEvent.PointerProperties();properties[i].id=ids[i];properties[i].toolType=MotionEvent.TOOL_TYPE_FINGER;
            coords[i]=new MotionEvent.PointerCoords();coords[i].x=xs[i];coords[i].y=ys[i];coords[i].pressure=1;coords[i].size=1;
        }
        MotionEvent event=MotionEvent.obtain(down,SystemClock.uptimeMillis(),action,ids.length,properties,coords,0,0,1,1,0,0,InputDevice.SOURCE_TOUCHSCREEN,0);
        try{require(v.dispatchTouchEvent(event),"Multi-pointer touch");}finally{event.recycle();}
    }
    private void directionOwner132(View up,View right){
        long down=SystemClock.uptimeMillis();float ux=up.getWidth()/2f,uy=up.getHeight()/2f;
        float rx=right.getLeft()-up.getLeft()+right.getWidth()/2f,ry=right.getTop()-up.getTop()+right.getHeight()/2f;
        pointer132(up,down,MotionEvent.ACTION_DOWN,new int[]{4},new float[]{ux},new float[]{uy});
        require(session.buttons==16,"Primary direction");
        pointer132(up,down,MotionEvent.ACTION_POINTER_DOWN|(1<<MotionEvent.ACTION_POINTER_INDEX_SHIFT),new int[]{4,7},new float[]{ux,rx},new float[]{uy,ry});
        pointer132(up,down,MotionEvent.ACTION_MOVE,new int[]{4,7},new float[]{ux,rx},new float[]{uy,ry});
        require(session.buttons==16,"Second finger must not steer primary direction");
        pointer132(up,down,MotionEvent.ACTION_POINTER_UP,new int[]{4,7},new float[]{ux,rx},new float[]{uy,ry});
        require(session.buttons==0,"Primary pointer-up releases direction before remaining finger");
        pointer132(up,down,MotionEvent.ACTION_MOVE,new int[]{7},new float[]{rx},new float[]{ry});
        require(session.buttons==0,"Remaining finger cannot inherit direction");
        pointer132(up,down,MotionEvent.ACTION_UP,new int[]{7},new float[]{rx},new float[]{ry});
    }
    private <T> T worker(Callable<T> task)throws Exception{
        FutureTask<T> result=new FutureTask<>(task);session.worker.post(result);return result.get(30,TimeUnit.SECONDS);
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
    // Use the DOM-bound buttons, not the private act() inside the launcher closure.
    private void libraryMenu128(String sys)throws Exception{
        action("tab:Todos");
        String lookup="Array.from(document.querySelectorAll('.game-open38')).find(x=>x.dataset.act.indexOf('continue38:saf53:"+sys+":')===0)";
        waitUntil(()->"true".equals(js("!!"+lookup)),"Library entry "+sys);
        js("("+lookup+").closest('.game-row38').querySelector('.game-more38').click()");
        waitUntil(()->"true".equals(js("!!document.querySelector('.dialog [data-act=loadSlot]')")),"Game options "+sys);
    }
    private void libraryButton128(String action,boolean prefix)throws Exception{
        String lookup="Array.from(document.querySelectorAll('.dialog [data-act]')).find(x=>"+
            (prefix?"x.dataset.act.startsWith("+org.json.JSONObject.quote(action)+")":"x.dataset.act==="+org.json.JSONObject.quote(action))+")";
        waitUntil(()->"true".equals(js("!!("+lookup+")")),"Library button "+action);
        js("("+lookup+").click()");
    }
    private void openSlots127(String sys)throws Exception{
        Instrumentation.ActivityMonitor monitor=test.addMonitor(RetroActivity.class.getName(),null,false);
        libraryMenu128(sys);libraryButton128("loadSlot",false);
        game=(RetroActivity)test.waitForMonitorWithTimeout(monitor,15000);
        test.removeMonitor(monitor);
        require(game!=null,"Open slot picker from library");
        waitUntil(()->ui(()->field(game,"session")!=null),"Slot Activity");
        session=(RetroSession)field(game,"session");
        waitUntil(()->ui(()->find(game.getWindow().getDecorView(),"Opções do slot 7")!=null),"Paused slot picker");
        require(!session.playing,"Slot picker must not start a new game");
    }
    private void openRestart128(String sys)throws Exception{
        Instrumentation.ActivityMonitor monitor=test.addMonitor(RetroActivity.class.getName(),null,false);
        libraryMenu128(sys);libraryButton128("restartRetro128",false);
        libraryButton128("restartRetroYes128:",true);
        game=(RetroActivity)test.waitForMonitorWithTimeout(monitor,15000);
        test.removeMonitor(monitor);
        require(game!=null&&game.getIntent().getBooleanExtra("restart128",false),"Explicit restart intent");
        waitUntil(()->ui(()->field(game,"session")!=null),"Restart Activity");
        session=(RetroSession)field(game,"session");
        waitUntil(()->session.frames>45&&session.playing,"Restart core running "+sys);
    }
    private void closeGame()throws Exception{
        ui(()->{Method m=RetroActivity.class.getDeclaredMethod("leave");m.setAccessible(true);m.invoke(game);return true;});
        waitUntil(()->ui(()->game.isDestroyed()&&web.hasWindowFocus()),"Return");
        require(!session.thread.isAlive()&&session.track==null,"Leaked worker/audio");
    }
    private void tap(View view)throws Exception{
        int[] center=ui(()->{
            require(view.isShown()&&view.getWidth()>0&&view.getHeight()>0,"Tap target visible");
            int[] point=new int[2];view.getLocationOnScreen(point);
            point[0]+=view.getWidth()/2;point[1]+=view.getHeight()/2;return point;
        });
        long now=SystemClock.uptimeMillis();
        MotionEvent down=MotionEvent.obtain(now,now,MotionEvent.ACTION_DOWN,center[0],center[1],0);
        MotionEvent up=MotionEvent.obtain(now,now+30,MotionEvent.ACTION_UP,center[0],center[1],0);
        try{test.sendPointerSync(down);test.sendPointerSync(up);test.waitForIdleSync();}
        finally{down.recycle();up.recycle();}
    }
    private void toggleShortcuts()throws Exception{
        ForjaEngineOverlay overlay=(ForjaEngineOverlay)field(game,"overlay");
        ForjaProfileMenu menu=(ForjaProfileMenu)field(overlay,"profiles");
        SharedPreferences prefs=(SharedPreferences)field(overlay,"prefs");
        String id="button.v1.controls_show", previous=prefs.getString(id,null);
        try{
            ui(()->{require(prefs.edit().putString(id,"default").commit(),"Enable shortcut");overlay.refreshProfiles();return true;});
            waitUntil(()->ui(()->!menu.busy()&&key("Ocultar controles").isShown()),"Combined shortcut ready");
            View toggle=ui(()->key("Ocultar controles"));
            int[] where=ui(()->{int[] a=new int[2];toggle.getLocationOnScreen(a);return a;});
            tap(toggle);
            waitUntil(()->ui(()->find(game.getWindow().getDecorView(),"Mostrar controles")==toggle&&toggle.isShown()&&!key("A").isShown()),"Single shortcut hides controls but stays visible");
            ui(()->{int[] a=new int[2];toggle.getLocationOnScreen(a);require(Arrays.equals(where,a),"Shortcut moved");return true;});
            tap(toggle);
            waitUntil(()->ui(()->find(game.getWindow().getDecorView(),"Ocultar controles")==toggle&&toggle.isShown()&&key("A").isShown()),"Same shortcut restores controls");
            View forge=ui(()->key("Abrir menu Forja"));
            int[] menuPoint=ui(()->{int[] a=new int[2];forge.getLocationOnScreen(a);return a;});
            tap(forge);
            waitUntil(()->ui(()->find(game.getWindow().getDecorView(),"Fechar menu Forja")==forge&&forge.isShown()&&!toggle.isShown()),"Same launcher remains above modal");
            ui(()->{int[] a=new int[2];forge.getLocationOnScreen(a);require(Arrays.equals(menuPoint,a),"Launcher moved");return true;});
            tap(forge); // real pointer injection verifies that panel/shade do not consume the close tap
            waitUntil(()->session.playing&&ui(()->find(game.getWindow().getDecorView(),"Abrir menu Forja")==forge&&key("A").isShown()),"Same launcher closes modal and restores game");
        }finally{
            ui(()->{SharedPreferences.Editor e=prefs.edit();if(previous==null)e.remove(id);else e.putString(id,previous);e.commit();overlay.refreshProfiles();return true;});
            waitUntil(()->ui(()->!menu.busy()),"Restore test shortcut preference");
        }
    }
    private void profiles(String sys)throws Exception{
        ForjaEngineOverlay overlay=(ForjaEngineOverlay)field(game,"overlay");
        ForjaProfileMenu menu=(ForjaProfileMenu)field(overlay,"profiles");
        String id=(String)field(overlay,"gameId");
        ForjaProfileStore store=new ForjaProfileStore(game);
        String local=store.create("Teste "+sys,sys,Collections.singletonMap("button.v1.a","a,b")).id;
        String global=store.create("Teste universal",null,Collections.singletonMap("button.v1.a","start")).id;
        store.select(sys,id,local);store.selectUniversal(global);
        for(int mask:new int[]{257,8,257,256}){
            store.setUniversalActive(mask==8);
            if(mask==256)store.select(sys,id,null);
            ui(()->{overlay.refreshProfiles();return true;});
            waitUntil(()->ui(()->!menu.busy()&&key("A").isShown()),"Profile");
            ui(()->{touch("A",0);require(session.buttons==mask,"Profile "+mask+" got "+session.buttons);
                touch("A",MotionEvent.ACTION_CANCEL);require(session.buttons==0,"Cancel");return true;});
        }
        store.delete(global,true);store.delete(local,true);
    }
    private void stick(int action,float x,float y){
        View v=key("Forja Joystick");
        require(v.isShown()&&v.getWidth()>0,"Joystick visibility");
        long now=SystemClock.uptimeMillis();
        MotionEvent e=MotionEvent.obtain(now,now,action,v.getWidth()*x,v.getHeight()*y,0);
        try{require(v.dispatchTouchEvent(e),"Stick touch");}finally{e.recycle();}
    }
    private void digital()throws Exception{
        ForjaEngineOverlay overlay=(ForjaEngineOverlay)field(game,"overlay");
        ui(()->{overlay.directionChoice(1,3,2);return true;});
        waitUntil(()->ui(()->key("Forja Joystick").getWidth()>0&&key("Forja Joystick").isShown()&&!key("Cima").isShown()),"Digital replacement");
        ui(()->{
            stick(0,.5f,.5f);require(session.buttons==0,"Dead zone");
            stick(2,.96f,.04f);require(session.buttons==144,"Diagonal "+session.buttons);
            stick(3,.5f,.5f);require(session.buttons==0,"Cancel stick");
            overlay.directionChoice(2,4,3);return true;
        });
        waitUntil(()->ui(()->key("Cima").isShown()&&key("Forja Joystick").isShown()),"Dual");
        ui(()->{
            stick(0,.95f,.5f);touch("Cima",0);require(session.buttons==144,"Two sources");
            stick(1,.95f,.5f);require(session.buttons==16,"Release one owner");
            touch("Cima",1);overlay.directionChoice(0,1,0);return true;
        });
        waitUntil(()->ui(()->!key("Forja Joystick").isShown()),"Restore D-pad");
    }
    private int surfaceColor151()throws Exception{
        Bitmap image=Bitmap.createBitmap(16,16,Bitmap.Config.ARGB_8888);
        CompletableFuture<Integer> copied=new CompletableFuture<>();
        PixelCopy.request(session.holder.getSurface(),image,copied::complete,new Handler(Looper.getMainLooper()));
        require(copied.get(5,TimeUnit.SECONDS)==PixelCopy.SUCCESS,"N64 Surface copy");
        int color=image.getPixel(8,8);
        image.recycle();
        return color;
    }
    private void n64()throws Exception{
        open("n64");
        require(session.report.contains("Desempenho"),"N64 default performance profile");
        toggleShortcuts();
        external("Nintendo 64");
        long start=SystemClock.elapsedRealtime(),initial=session.frames;
        Set<Integer> colors=new HashSet<>();
        require(worker(()->session.directFrames151>0&&session.readbacks151==0),"N64 GPU presentation without continuous CPU readback");
        Set<Integer> displayed=new HashSet<>();
        for(int i=0;i<40&&(colors.size()<2||displayed.size()<2);i++){
            Thread.sleep(80);
            displayed.add(surfaceColor151());
            colors.add(worker(()->{
                long before=session.frames;
                Bitmap frame=session.snapshot151();
                require(before==session.frames,"N64 capture must not advance core");
                return frame.getPixel(frame.getWidth()/2,frame.getHeight()/2);
            }));
        }
        require(colors.size()>1,"N64 VI");
        require(displayed.size()>1,"N64 displayed VI");
        long copies=worker(()->session.readbacks151);
        long gpuFrames=worker(()->session.directFrames151);
        waitUntil(()->worker(()->session.directFrames151>=gpuFrames+5),"N64 GPU streaming");
        require(worker(()->session.readbacks151==copies),"Unexpected CPU frame copies during N64 gameplay");
        android.util.Log.i("ForjaRetro","PASS N64 direct GPU video, changing Surface and on-demand captures");
        android.util.Log.i("ForjaRetro","n64 sampled frames="+(session.frames-initial)+" elapsedMs="+(SystemClock.elapsedRealtime()-start)+" PSS KiB="+Debug.getPss()+" audioHz="+session.track.getSampleRate()+" "+session.report);
        ui(()->{
            String[] names={"A","B","Start","Z","Esquerda","Cima","Direita","Baixo","L","R","C cima","C baixo","C esquerda","C direita"};
            int[] masks={1,2,8,4096,64,16,128,32,4,8192,512,256,1024,2048};
            for(int i=0;i<names.length;i++){
                touch(names[i],0);require(session.buttons==masks[i],"N64 "+names[i]);
                touch(names[i],1);require(session.buttons==0,"Release "+names[i]);
            }
            stick(0,.82f,.5f);touch("A",0);return true;
        });
        waitUntil(()->worker(()->(RetroNative.probe(false)&0x8000ff00)<0&&(RetroNative.probe(false)&0xff00)!=0),"N64 SI");
        click("Abrir menu Forja");
        worker(()->{
            require(!session.playing&&session.stick==0&&session.buttons==0,"Pause and release");
            session.saves.save(1,session.snapshot151());session.capture();
            require(session.saves.current(1).image.length()>0,"N64 thumbnail");
            int before=RetroNative.probe(true);
            for(int i=0;i<9;i++)session.refreshFrame();
            session.saves.load(1);
            require(Math.abs(RetroNative.probe(true)-before)<4,"N64 state");
            require(RetroNative.get(0).length==296960,"Pak and SRAM");
            return true;
        });
        click("Continuar");
        waitUntil(()->session.playing&&worker(()->RetroNative.probe(false)==0),"N64 release");
        int end=worker(()->RetroNative.probe(true));
        File state=session.saves.resumeFile();
        require(!state.getParentFile().equals(session.saves.root),"Recovery checkpoint is private, manual slots stay external");
        closeGame();require(state.length()>0,"N64 continuity");
        open("n64");
        require(worker(()->RetroNative.probe(true))>=end,"N64 restored counter");
        click("Abrir menu Forja");
        worker(()->{session.restart();require(!state.exists()&&session.saves.current(1)!=null,"Restart");return true;});
        SharedPreferences prefs=game.getSharedPreferences("forja-console-v1",Context.MODE_PRIVATE);
        String key="n64."+game.getIntent().getStringExtra("sha")+".n64Video151";
        closeGame();
        String effect=key.replace("n64Video151","n64Effect153");
        require(!prefs.contains(key)&&!prefs.contains(effect),"Fresh N64 video settings");
        try{
            for(int mode:new int[]{0,1,2,3,4}){
                require(prefs.edit().putInt(key,mode>2?1:mode).putInt(effect,mode>2?mode-2:0).commit(),"Set N64 video mode");
                open("n64");
                require(session.report.contains(mode==0?"Qualidade":mode==1?"Desempenho":mode==2?"Compatibilidade":mode==3?"cor restaurada":"profundidade restaurada"),"Profile selection "+mode);
                require(worker(()->mode!=2?session.directFrames151>0&&session.readbacks151==0:
                    session.directFrames151==0&&session.readbacks151>0),"N64 video mode "+mode);
                Set<Integer> rendered=new HashSet<>();
                for(int i=0;i<40&&rendered.size()<2;i++){Thread.sleep(65);rendered.add(surfaceColor151());}
                require(rendered.size()>1,"N64 video output mode "+mode);
                closeGame();
            }
        }finally{require(prefs.edit().remove(key).remove(effect).commit(),"Restore N64 video settings");}
    }
    private void exercise(String sys)throws Exception{
        open(sys);
        toggleShortcuts();
        boolean snes="snes".equals(sys);
        String root=session.saves.root.getPath();
        if(firstRoot==null)firstRoot=root;else require(!firstRoot.equals(root),"Save collision");
        long start=SystemClock.elapsedRealtime(),initial=session.frames;
        Set<Integer> colors=new HashSet<>();
        for(int i=0;i<25;i++){
            Thread.sleep(80);
            colors.add(worker(()->session.frame.getPixel(session.frame.getWidth()/2,session.frame.getHeight()/2)));
        }
        long elapsed=SystemClock.elapsedRealtime()-start,frames=session.frames-initial;
        require(colors.size()>2&&frames>5,"Video");
        require(game.getResources().getConfiguration().orientation==android.content.res.Configuration.ORIENTATION_LANDSCAPE,"Orientation");
        profiles(sys);digital();
        ui(()->{touch("A",0);test.callActivityOnPause(game);return true;});
        worker(()->true);
        long stopped=session.frames;Thread.sleep(120);
        require(!session.playing&&session.buttons==0&&session.frames==stopped,"Background pause");
        ui(()->{test.callActivityOnResume(game);return true;});
        waitUntil(()->session.playing&&session.frames>stopped,"Background resume");
        ui(()->{
            String[] names={"A","B","Start","Select","Esquerda","Cima","Direita","Baixo","X","Y","L","R"};
            int[] masks={256,1,8,4,64,16,128,32,512,2,1024,2048};
            for(int i=0;i<(snes?12:8);i++){
                touch(names[i],0);require(session.buttons==masks[i],names[i]+" mask "+session.buttons);
                touch(names[i],1);require(session.buttons==0,"Release");
            }
            View up=key("Cima"),right=key("Direita");
            touch("Cima",0);
            long now=SystemClock.uptimeMillis();
            MotionEvent move=MotionEvent.obtain(now,now,MotionEvent.ACTION_MOVE,
                right.getLeft()-up.getLeft()+right.getWidth()/2f,right.getTop()-up.getTop()+right.getHeight()/2f,0);
            try{up.dispatchTouchEvent(move);}finally{move.recycle();}
            require(session.buttons==128,"Slide");
            Object layout109=field(field(game,"overlay"),"layout");
            Map<?,?> active109=(Map<?,?>)field(layout109,"directions109");
            require(active109.size()==1&&active109.containsValue(Collections.singletonList(right)),"Pulse follows slide");
            require(up.getScaleX()==1f&&right.getScaleY()==1f,"Child hit bounds unchanged");
            touch("Cima",MotionEvent.ACTION_CANCEL);
            require(active109.isEmpty()&&session.buttons==0,"Cancel releases pulse and direction");
            directionOwner132(up,right);
            require(active109.isEmpty()&&session.buttons==0,"Pointer loss clears input and pulse");
            for(int device:InputDevice.getDeviceIds()){
                InputDevice d=InputDevice.getDevice(device);
                if(d==null||d.isVirtual())continue;
                for(int action:new int[]{KeyEvent.ACTION_DOWN,KeyEvent.ACTION_UP}){
                    KeyEvent event=new KeyEvent(now,now,action,KeyEvent.KEYCODE_BUTTON_A,0,0,device,0,0,InputDevice.SOURCE_GAMEPAD);
                    require(game.dispatchKeyEvent(event)&&session.buttons==(action==0?256:0),"Gamepad A");
                }
                // Isolated profile: canceled key-up must not click its mapped launcher.
                int[] calls={0};View launcher=new View(game);launcher.setOnClickListener(v->calls[0]++);
                ForjaGamepad mapped=new ForjaGamepad(game,new ForjaInputState((mask,down)->{}),"forja-test132",RetroInputMap133.codes(sys),ForjaProfileRules.consoleEngine(sys));
                mapped.setLauncherActions(launcher,null);
                mapped.useProfile(Collections.singletonMap("pad.v1."+ForjaGamepad.setting(d,KeyEvent.KEYCODE_BUTTON_A),"forja.menu"),true);
                KeyEvent press=new KeyEvent(now,now,KeyEvent.ACTION_DOWN,KeyEvent.KEYCODE_BUTTON_A,0,0,device,0,0,InputDevice.SOURCE_GAMEPAD);
                KeyEvent canceled=new KeyEvent(now,now,KeyEvent.ACTION_UP,KeyEvent.KEYCODE_BUTTON_A,0,0,device,0,KeyEvent.FLAG_CANCELED,InputDevice.SOURCE_GAMEPAD);
                KeyEvent release=new KeyEvent(now,now,KeyEvent.ACTION_UP,KeyEvent.KEYCODE_BUTTON_A,0,0,device,0,0,InputDevice.SOURCE_GAMEPAD);
                require(mapped.key(press)&&mapped.key(canceled)&&calls[0]==0,"Canceled physical shortcut");
                require(mapped.key(press)&&mapped.key(release)&&calls[0]==1,"Confirmed physical shortcut only once");mapped.stop();
                break;
            }
            touch("A",0);touch("Direita",0);touch("Cima",0);return true;
        });
        Thread.sleep(240);
        require(session.buttons==0x190,"Multiple owners");
        byte[] held=worker(()->RetroNative.get(0));
        require((held[snes?1:0]&255)==(snes?9:137),"Cartridge input");
        click("Abrir menu Forja");Thread.sleep(200);
        require(ui(()->find(game.getWindow().getDecorView(),"Tradução")==null&&find(game.getWindow().getDecorView(),"Teclado")==null),"Unsupported PC actions absent from console menu");
        long paused=session.frames;Thread.sleep(180);
        require(paused==session.frames&&!session.playing&&session.buttons==0,"Pause");
        click("Ocultar controle");
        require(ui(()->!key("A").isShown()),"Hide");
        click("Abrir menu Forja");click("Mostrar controle");
        click("Abrir menu Forja");click("Silenciar");
        require(session.muted,"Mute");click("Abrir menu Forja");click("Ativar som");
        require(!session.muted,"Unmute");
        ForjaEngineOverlay editorOverlay=(ForjaEngineOverlay)field(game,"overlay");
        ForjaProfileMenu editorProfiles=(ForjaProfileMenu)field(editorOverlay,"profiles");
        waitUntil(()->ui(()->!editorProfiles.busy()),"Profile readiness before editor");
        require(ui(()->!(Boolean)field(editorOverlay,"universal")),"Universal profile must be inactive for editing");
        click("Abrir menu Forja");click("Config. jogo");
        chooseDialogOption("Configurações do jogo","Editar layout dos controles");
        long editorDeadline=SystemClock.elapsedRealtime()+8000;
        while(!ui(editorOverlay::editing)&&SystemClock.elapsedRealtime()<editorDeadline)Thread.sleep(100);
        require(ui(editorOverlay::editing),"Open layout editor; "+ui(()->"profileBusy="+editorProfiles.busy()
            +" universal="+field(editorOverlay,"universal")+" inMenu="+field(game,"inMenu")+" focused="+game.hasWindowFocus()));
        ui(()->{
            ForjaEngineOverlay overlay=(ForjaEngineOverlay)field(game,"overlay");
            require(overlay.editing(),"Layout");
            overlay.directionChoice(1,2,2);overlay.finish(false);
            require(!key("Forja Joystick").isShown(),"Cancel draft");return true;
        });
        click("Abrir menu Forja");click("Salvamento rápido");
        waitUntil(()->session.playing&&ui(()->!(Boolean)field(game,"busy")&&!(Boolean)field(game,"inMenu")&&key("A").isShown()),"Quick save returns to visible controls");
        click("Abrir menu Forja");
        worker(()->{
            RetroSaves slots=session.saves;
            slots.save(1,session.frame);
            byte[] saved=RetroNative.get(0);
            require(slots.current(7).image.length()>0&&slots.current(1).image.length()>0,"Thumbnails");
            session.refreshFrame();
            require(!Arrays.equals(saved,RetroNative.get(0)),"Progress");
            slots.load(1);require(Arrays.equals(saved,RetroNative.get(0)),"Load");
            byte[] changed=RetroNative.get(0);changed[100]=55;require(RetroNative.put(0,changed),"Change");
            slots.load(7);require(RetroNative.get(0)[100]!=55,"Quick load");
            Bitmap thumb=BitmapFactory.decodeFile(slots.current(1).image.getPath());
            require(thumb!=null&&thumb.getWidth()==160&&thumb.getHeight()>0,"Decode preview");
            RetroSaves wrong=new RetroSaves(slots.root,slots.rom,"invalid");
            try{wrong.load(1);throw new AssertionError("Wrong version");}catch(IOException expected){}
            RetroSaves other=new RetroSaves(slots.root,"another ROM",slots.format.substring("state-v1/".length()));
            try{other.load(1);throw new AssertionError("Wrong game");}catch(IOException expected){}
            File arbitrary=new File(game.getCacheDir(),"outro-nome.sem-extensao-conhecida");
            try{
                Files.copy(slots.current(1).state.toPath(),arbitrary.toPath(),StandardCopyOption.REPLACE_EXISTING);
                slots.inspect109(arbitrary);
                try{other.inspect109(arbitrary);throw new AssertionError("Wrong game accepted");}catch(IOException expected){}
                byte[] png109=Files.readAllBytes(slots.current(1).image.toPath());
                try{slots.copyImported109(arbitrary,1,png109);throw new AssertionError("Occupied slot");}catch(IOException expected){}
                try{slots.copyImported109(arbitrary,7,png109);throw new AssertionError("Quick slot");}catch(IOException expected){}
                byte[] before109=RetroNative.get(0);
                slots.copyImported109(arbitrary,6,png109);
                require(Arrays.equals(before109,RetroNative.get(0)),"Copy must not load the game");
                require(Arrays.equals(Files.readAllBytes(arbitrary.toPath()),Files.readAllBytes(slots.current(6).state.toPath())),"Copy must preserve state bytes");
                slots.delete(6);
                require(arbitrary.isFile(),"Source retained");
                slots.loadImported109(arbitrary);
                require(Arrays.equals(saved,RetroNative.get(0)),"Import renamed state");
                try(FileOutputStream out=new FileOutputStream(arbitrary,true)){out.write(0);}
                try{slots.inspect109(arbitrary);throw new AssertionError("Trailing bytes");}catch(IOException expected){}
            }finally{arbitrary.delete();}
            // A thumbnail is optional; a damaged pointer is not an empty slot.
            RetroSaves.Pair keep=slots.current(1);
            require(keep.image.delete(),"Remove only thumbnail");
            require(slots.current(1)!=null&&slots.preview127(keep)==null,"Recognize state without preview");
            slots.load(1);require(Arrays.equals(saved,RetroNative.get(0)),"Load state without thumbnail");
            File broken=new File(slots.slots,"slot-2.current");
            require(!broken.exists(),"Unused fixture slot");
            Files.write(broken.toPath(),new byte[]{0,1,120},StandardOpenOption.CREATE_NEW);
            try{slots.save(2,session.frame);throw new AssertionError("Damaged index overwritten");}catch(IOException expected){}
            require(Arrays.equals(Files.readAllBytes(broken.toPath()),new byte[]{0,1,120}),"Broken index retained");
            RetroNative.reset();session.refreshFrame();session.capture();
            return true;
        });
        ui(()->{game.rename(1,"Teste");
            try{game.rename(7,"Inválido");throw new AssertionError("Named quick slot");}catch(IllegalArgumentException expected){}
            return true;});
        click("Salvar & Carregar");
        waitUntil(()->ui(()->find(game.getWindow().getDecorView(),"Opções do slot 7")!=null),"Slot panel");
        ui(()->{
            ViewGroup cell=(ViewGroup)key("Opções do slot 1").getParent();
            require(cell.getChildAt(0).getContentDescription().toString().startsWith("Slot 1 • Teste,"),"Slot title");
            require(cell.getChildAt(0).isEnabled(),"State without preview is selectable");
            ViewGroup invalid=(ViewGroup)key("Opções do slot 2").getParent();
            require(!invalid.getChildAt(0).isEnabled()&&!invalid.getChildAt(1).isEnabled()&&
                invalid.getChildAt(0).getContentDescription().toString().contains("Índice inválido"),"Invalid index visible and non-destructive");
            game.onBackPressed();return true;
        });
        worker(()->{
            require(new File(session.saves.slots,"slot-2.current").delete(),"Remove only test fixture");
            session.saves.delete(1);require(session.saves.current(1)==null,"Delete state without preview");
            return true;
        });
        android.util.Log.i("ForjaRetro","PASS "+sys+" optional thumbnail and damaged slot index preservation");
        session.speed=50;
        click("Continuar");
        Thread.sleep(1500);
        int slow=worker(()->session.track.getPlaybackRate());
        require(slow==(int)Math.round(session.av[1])/2,"Playback rate");
        android.util.Log.i("ForjaRetro",sys+" frames="+frames+" elapsedMs="+elapsed+" PSS KiB="+Debug.getPss()+" audioHz="+slow+" "+session.report);
        click("Abrir menu Forja");
        worker(()->{
            byte[] b=RetroNative.get(0);b[100]=72;
            require(RetroNative.put(0,b),"RAM write");return true;
        });
        closeGame();open(sys);
        require(worker(()->RetroNative.get(0)[100])==72,"SRAM reopen");
        closeGame();
    }
    private void external(String console)throws Exception{
        String path=game.getIntent().getStringExtra("vault109");
        require(path!=null&&path.contains("/Documents/.Forja/Nintendo/"+console+"/- Dados dos Jogos/"),"External folder "+console+" "+path);
        File identity=new File(path,"identidade.json");
        require(identity.isFile()&&!new File(path,"Confs/identidade.json").exists()&&!new File(path,".forja-meta/identidade.json").exists(),"Unique first-launch identity "+console);
        String json=new String(Files.readAllBytes(identity.toPath()),java.nio.charset.StandardCharsets.UTF_8);
        require(session.saves.root.equals(new File(path,"Saves/Retro"))&&session.saves.slots.equals(new File(path,"Slots"))&&
            session.saves.rom.equals(new org.json.JSONObject(json).getString("sha256")),"Vault identity "+console);
    }
    // Original ISO9660 fixture. The MIPS payload writes its disc number to RAM.
    private static void record(java.nio.ByteBuffer b,int sector,int size,byte[] name,boolean folder){
        int length=(33+name.length+1)&~1,start=b.position();
        b.put((byte)length).put((byte)0);
        for(int number:new int[]{sector,size})b.putInt(number).putInt(Integer.reverseBytes(number));
        b.put(new byte[]{126,1,1,0,0,0,0,(byte)(folder?2:0),0,0,1,0,0,1,(byte)name.length}).put(name);
        b.position(start+length);
    }
    private static byte bcd(int i){return (byte)((i/10)*16+i%10);}
    private static void discFixture(File folder,List<File> created)throws Exception{
        java.nio.charset.Charset ascii=java.nio.charset.StandardCharsets.US_ASCII;
        Files.createDirectories(folder.toPath());
        for(int disc=1;disc<=2;disc++){
            byte[] iso=new byte[512*2048];
            java.nio.ByteBuffer b=java.nio.ByteBuffer.wrap(iso).order(java.nio.ByteOrder.LITTLE_ENDIAN);
            b.position(32768);b.put("\001CD001\001\000PLAYSTATION                     FORJA_TEST                      ".getBytes(ascii));
            b.putInt(512).putInt(Integer.reverseBytes(512));
            // Unlike HLE, OpenBIOS resolves the root through the ISO path table.
            b.position(32768+120);b.putInt(0x01000001).putInt(0x01000001).putInt(0x80800);
            b.putInt(10).putInt(Integer.reverseBytes(10)).putInt(23);
            b.position(23*2048);b.put(new byte[]{1,0,20,0,0,0,1,0,0,0});
            b.position(32768+156);record(b,20,2048,new byte[]{0},true);
            b.position(17*2048);b.put((byte)255).put("CD001\001".getBytes(ascii));
            b.position(20*2048);record(b,20,2048,new byte[]{0},true);record(b,20,2048,new byte[]{1},true);
            record(b,21,4096,"PSX.EXE;1".getBytes(ascii),false);
            b.position(21*2048);b.put("PS-X EXE".getBytes(ascii));
            b.position(21*2048+16);b.putInt(0x80010000).putInt(0).putInt(0x80010000).putInt(2048);
            b.position(22*2048);b.putInt(0x3c088002).putInt(0x34090000+disc).putInt(0xad090000).putInt(0x08004003);
            File bin=new File(folder,"Disc "+disc+".bin"),cue=new File(folder,"Disc "+disc+".cue");
            try(OutputStream out=new BufferedOutputStream(Files.newOutputStream(bin.toPath(),StandardOpenOption.CREATE_NEW))){
                created.add(bin);
                byte[] sector=new byte[2352];Arrays.fill(sector,1,11,(byte)255);sector[15]=2;
                for(int i=0;i<512;i++){
                    int msf=i+150;
                    sector[12]=bcd(msf/4500);sector[13]=bcd(msf/75%60);sector[14]=bcd(msf%75);
                    sector[18]=sector[22]=8;
                    System.arraycopy(iso,i*2048,sector,24,2048);out.write(sector);
                }
            }
            Files.write(cue.toPath(),("FILE \""+bin.getName()+"\" BINARY\n TRACK 01 MODE2/2352\n INDEX 01 00:00:00\n").getBytes(ascii),StandardOpenOption.CREATE_NEW);
            created.add(cue);
        }
        File list=new File(folder,"Forja.m3u");
        Files.write(list.toPath(),"Disc 1.cue\nDisc 2.cue\n".getBytes(ascii),StandardOpenOption.CREATE_NEW);
        created.add(list);
    }
    private void playStation()throws Exception{
        open("ps1");
        require("HLE".equals(session.activeBios),"Automatic PS1 default");
        require(session.discCount==2,"M3U must expose both discs");
        waitUntil(()->worker(()->RetroNative.probe(false)==1),"First PS1 program");
        ui(()->{
            touch("×",0);require(session.buttons==1,"PS1 cross");touch("×",1);
            touch("R2",0);require(session.buttons==8192,"PS1 R2");touch("R2",1);
            require(session.buttons==0,"PS1 releases");
            RetroPadRouter132 ports=(RetroPadRouter132)field(game,"pads132");
            android.hardware.input.InputManager.InputDeviceListener watcher=(android.hardware.input.InputManager.InputDeviceListener)field(game,"padWatcher132");
            require(ports.route(4242,true,true,true)==RetroPadRouter132.TWO,"Synthetic second port");
            touch("×",0);session.buttons2=256;session.axes2=128;session.left2=123;session.right2=456;
            watcher.onInputDeviceRemoved(4242);
            require(session.buttons2==0&&session.axes2==0&&session.left2==0&&session.right2==0&&ports.second()==-1,"Removed PS1 pad clears only port 2");
            require(session.buttons==1,"Port 1 touch remains held after port 2 disconnect");
            touch("×",1);return true;
        });
        worker(()->{
            byte[] card=RetroNative.get(0);
            require(card.length==131072,"PS1 memory card");
            card[12345]=87;require(RetroNative.put(0,card),"PS1 card write");
            session.saves.battery(false);
            session.saves.save(7,session.frame);
            RetroNative.disc(1);
            // The test program loops forever. Reboot solely to execute disc 2's marker.
            RetroNative.reset();return true;
        });
        waitUntil(()->worker(()->RetroNative.probe(false)==2),"Second PS1 program");
        File root=session.saves.root;
        require(new File(root,"pcsx-card2.mcd").length()==131072,"Second PS1 card");
        closeGame();open("ps1");
        require(worker(()->RetroNative.get(0)[12345])==87,"PS1 card reopen");
        require(worker(()->RetroNative.probe(false))==2,"PS1 continue disc 2");
        worker(()->{session.saves.load(7);return true;});
        waitUntil(()->worker(()->RetroNative.probe(false)==1),"Quick slot disc 1");
        closeGame();
        SharedPreferences prefs=test.getTargetContext().getSharedPreferences("forja-console-v1",0);
        String key="ps1."+session.saves.rom+".psBios115";
        require(prefs.edit().putInt(key,2).commit(),"Set per-game OpenBIOS");
        open("ps1");
        require("OpenBIOS".equals(session.activeBios),"OpenBIOS selected");
        waitUntil(()->worker(()->RetroNative.probe(false)==1),"OpenBIOS boot");
        require(worker(()->RetroNative.get(0)[12345])==87,"Shared memory card");
        worker(()->{RetroNative.disc(1);return true;});
        // The core uses wall time for two seconds of simulated tray movement.
        Thread.sleep(2500);
        worker(()->{RetroNative.reset();return true;});
        waitUntil(()->worker(()->RetroNative.probe(false)==2),"OpenBIOS disc 2");
        closeGame();openSlots127("ps1");
        require(worker(()->RetroNative.probe(false))==2,"Library slots retain continuation (disc 2)");
        closeGame();open("ps1");
        require(worker(()->RetroNative.probe(false))==2,"OpenBIOS resume after cancelling slot picker");
        android.util.Log.i("ForjaRetro","PASS cancelling library slot picker preserves PS1 continuation");
        File quick=worker(()->session.saves.current(7).state);
        byte[] quickBytes=Files.readAllBytes(quick.toPath());
        String biosSuffix=session.saves.format.substring(session.saves.format.indexOf("/bios-")+6);
        File continuation=session.saves.resumeFile();
        require(continuation.getName().equals("continue-"+biosSuffix+".state"),"PS1 recovery keyed by BIOS");
        closeGame();
        byte[] continueBytes=Files.readAllBytes(continuation.toPath());
        libraryMenu128("ps1");libraryButton128("restartRetro128",false);libraryButton128("dismiss",false);
        require(Arrays.equals(continueBytes,Files.readAllBytes(continuation.toPath())),"Cancel restart preserves checkpoint");
        openRestart128("ps1");
        waitUntil(()->worker(()->RetroNative.probe(false)==1),"Restart boots first disc, not prior disc 2");
        require(worker(()->RetroNative.get(0)[12345])==87,"Restart preserves memory card");
        require(Arrays.equals(quickBytes,Files.readAllBytes(worker(()->session.saves.current(7).state).toPath())),"Restart preserves quick slot bytes");
        File previous=new File(session.saves.resumeFile().getParentFile(),"previous.state");
        require(Arrays.equals(continueBytes,Files.readAllBytes(previous.toPath())),"Previous continuity archived exactly");
        closeGame();
        android.util.Log.i("ForjaRetro","PASS explicit library restart, cancellation, disc, card and quick slot");
        require(prefs.edit().remove(key).commit(),"Restore automatic BIOS");
        android.util.Log.i("ForjaRetro","PASS OpenBIOS boot, shared card, disc 2 and resume");
        android.util.Log.i("ForjaRetro","PASS PS1 M3U, CUE, BIN, memory cards, slot and resume");
    }
    private void handheld(String sys,String console)throws Exception{
        open(sys);
        external(console);
        ui(()->{
            String[] names={"A","B","Start","Select","Esquerda","Cima","Direita","Baixo","L","R"};
            int[] masks={256,1,8,4,64,16,128,32,1024,2048};
            for(int i=0;i<(sys.equals("gba")?10:8);i++){
                touch(names[i],0);require(session.buttons==masks[i],sys+" "+names[i]+" got "+session.buttons);
                touch(names[i],1);require(session.buttons==0,sys+" release");
            }
            return true;
        });
        click("Abrir menu Forja");click("Salvamento rápido");
        waitUntil(()->session.playing&&ui(()->!(Boolean)field(game,"busy")&&!(Boolean)field(game,"inMenu")),sys+" quick save");
        worker(()->{
            RetroSaves.Pair pair=session.saves.current(7);
            require(pair!=null&&pair.image.length()>0&&pair.state.length()>0,sys+" slot 7");
            if(sys.equals("gba")){
                session.capture();
                File shot=new File(game.getIntent().getStringExtra("capture"),game.gameName+" - captura001.png");
                require(shot.length()>0,"GBA capture name and folder");
            }
            byte[] ram=RetroNative.get(0);ram[72]=77;require(RetroNative.put(0,ram),sys+" SRAM");
            return true;
        });
        File dir=session.saves.root,continued=session.saves.resumeFile();
        closeGame();
        require(new File(dir,"cart.sram").length()>0&&continued.length()>0&&!continued.getParentFile().equals(dir),sys+" external cart and internal recovery");
        open(sys);
        require(worker(()->RetroNative.get(0)[72])==77,sys+" SRAM reopen");
        closeGame();
        android.util.Log.i("ForjaRetro",sys+" input, SRAM, slot and external vault OK");
    }
    // This is the same bridge the file organizer uses, on a synthetic program
    // created by this test. Never select or move any other entry from a scan.
    private void transfer113(File outside,File dest)throws Exception{
        String uri=android.provider.DocumentsContract.buildDocumentUri("com.android.externalstorage.documents",
            "primary:Download/"+outside.getName()).toString();
        String config="[{id:'gb',brand:'Nintendo',folder:'Game Boy',ext:['gb']}]";
        js("(()=>{window.before113=window.ForjaNativeScanResult;window.ForjaNativeScanResult=(req,res)=>{"+
            "if(req==='11301'||req==='11302'){window.scan113=res;return} window.before113(req,res)};"+
            "window.ForjaFolders.scanGeneral121(JSON.stringify("+config+"),'11301');return true})()");
        waitUntil(()->"true".equals(js("!!window.scan113")),"Reading an external GB");
        String found="window.scan113.groups.find(g=>g.uri==="+org.json.JSONObject.quote(uri)+")";
        require("true".equals(js("!!window.scan113.groups&&!!"+found)),"General scan missing GB");
        js("(()=>{const g="+found+"; window.scan113=null; const items=[{system:g.system,uri:g.uri,gameId:'saf53:gb:'+g.uri,"+
            "sha106:g.sha106,name:'Teste GB',brand:'Nintendo',console:'Game Boy'}];"+
            "window.ForjaFolders.organize106(JSON.stringify({items,catalog:"+config+"}),'11302',true);return true})()");
        tapMove113();
        waitUntil(()->"true".equals(js("!!window.scan113")),"Moving an external GB");
        require("true".equals(js("!!window.scan113.groups&&window.scan113.groups.length===1&&!window.scan113.partial")),
            "Move failed "+js("window.scan113.error"));
        js("window.ForjaNativeScanResult=window.before113;true");
        require(!outside.exists()&&Arrays.equals(HandheldTest.image("gb"),Files.readAllBytes(dest.toPath())),"Moved program bytes");
        android.util.Log.i("ForjaRetro","PASS general scan and verified move without SAF");
    }
    public RetroAndroid(Instrumentation test){this.test=test;}
    public void run()throws Exception{
        Context c=test.getTargetContext();
        File dir=new File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOCUMENTS),".Forja/Nintendo");
        File nes=new File(dir,"Nintendo NES/forja-test.nes"),snes=new File(dir,"Super Nintendo/forja-test.sfc");
        File n64=new File(dir,"Nintendo 64/Subfolder/forja-test.v64");n64.getParentFile().mkdirs();
        nes.getParentFile().mkdirs();snes.getParentFile().mkdirs();
        byte[] image=N64Probe.image();
        for(int i=0;i<image.length;i+=2){byte b=image[i];image[i]=image[i+1];image[i+1]=b;}
        Files.write(n64.toPath(),image,StandardOpenOption.CREATE_NEW);
        Files.write(nes.toPath(),Cartridges.nes(),StandardOpenOption.CREATE_NEW);
        Files.write(snes.toPath(),Cartridges.snes(),StandardOpenOption.CREATE_NEW);
        String[] handhelds={"gb","gbc","gba"},consoles={"Game Boy","Game Boy Color","Game Boy Advance"};
        List<File> created=new ArrayList<>();
        try{
            File download=Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS);
            download.mkdirs();
            File outside=new File(download,"Forja-113-mover.gb"),dest=new File(dir,"Game Boy/"+outside.getName());
            Files.write(outside.toPath(),HandheldTest.image("gb"),StandardOpenOption.CREATE_NEW);
            created.add(outside);
            for(int i=1;i<handhelds.length-1;i++){
                String sys=handhelds[i];
                File rom=new File(dir,consoles[i]+"/Coleção/Subpasta/forja-test."+sys);
                rom.getParentFile().mkdirs();
                Files.write(rom.toPath(),HandheldTest.image(sys),StandardOpenOption.CREATE_NEW);
                created.add(rom);
            }
            Activity main=test.startActivitySync(new Intent().setClassName(c,c.getPackageName()+".MainActivity").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
            web=(WebView)field(main,"web");
            waitUntil(()->"true".equals(js("typeof window.ForjaRetroResult105==='function'&&!!document.querySelector('[data-act]')")),"Launcher initialization");
            transfer113(outside,dest);created.add(dest);
            // Use a saved Documents tree with a stale SAF grant, and an unrelated
            // broken metadata record. Neither should block a different game.
            android.net.Uri tree=android.provider.DocumentsContract.buildTreeDocumentUri(
                "com.android.externalstorage.documents","primary:Documents");
            require(main.getPreferences(0).edit().putString("forjaTree",tree.toString())
              .putString("forjaRootId","primary:Documents/.Forja").commit(),"Stored picker state");
            File unrelated=new File(dir,"Nintendo 64/- Dados dos Jogos/Outro/Confs/identidade.json");
            unrelated.getParentFile().mkdirs();
            Files.write(unrelated.toPath(),new byte[]{123},StandardOpenOption.CREATE_NEW);created.add(unrelated);
            action("scanForja121");
            exercise("nes");exercise("snes");n64();
            handheld("gb",consoles[0]);handheld("gbc",consoles[1]);
            File later=new File(dir,"Game Boy Advance/Coleção/Subpasta/forja-test.gba");
            later.getParentFile().mkdirs();
            Files.write(later.toPath(),HandheldTest.image("gba"),StandardOpenOption.CREATE_NEW);
            created.add(later);
            discFixture(new File(dir.getParentFile(),"Sony/PlayStation/Forja PS1"),created);
            action("scanForja121");
            handheld("gba",consoles[2]);
            playStation();
            require(unrelated.length()==1,"Unrelated metadata overwritten");
            android.util.Log.i("ForjaRetro","PASS second scan found newly added GBA with stale SAF");
            ui(()->{main.finish();return true;});
        }finally{nes.delete();snes.delete();n64.delete();for(File rom:created)rom.delete();}
    }
}

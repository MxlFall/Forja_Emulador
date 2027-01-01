package com.mxlfall.forjaemulador;

import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;

/** Debug-only normal-process exercise of the same launch methods as the library. */
public final class RuntimeSmokeActivity extends MainActivity {
    private final Handler handler=new Handler(Looper.getMainLooper());
    private File root,report,marker,logs,externalSave,originalSave,fixtureVault,fixtureRpgData,fixtureVnSave;
    private int phase=0,initialOrientation,passed;
    private String runId;
    private long deadline;
    private boolean done;
    private final Runnable tick=this::poll;
    @Override public void onCreate(Bundle state){
        super.onCreate(state);
        try{
            report=new File(getFilesDir(),"runtime-smoke-result.txt");
            runId=getIntent().getStringExtra("forjaSmokeRun");
            if(runId==null)runId="manual";
            if(!runId.matches("[a-zA-Z0-9_-]{1,96}"))throw new AssertionError("Invalid smoke run ID");
            if(state==null){
                if(report.exists()&&!report.delete())throw new java.io.IOException("Old smoke result");
                initialOrientation=getResources().getConfiguration().orientation;
                root=Files.createTempDirectory(getCacheDir().toPath(),"runtime-smoke-").toFile().getCanonicalFile();
                deadline=SystemClock.elapsedRealtime()+30000;
            }else restore(state);
            if(!done)handler.postDelayed(tick,500);
        }catch(Throwable e){fail(e);}
    }
    private void restore(Bundle state)throws java.io.IOException{
        if(state.getInt("forja.smoke.version",-1)!=2||!runId.equals(state.getString("forja.smoke.run")))
            throw new AssertionError("Launcher recreated without smoke state");
        phase=state.getInt("forja.smoke.phase",-1);
        passed=state.getInt("forja.smoke.passed",-1);
        initialOrientation=state.getInt("forja.smoke.orientation");
        deadline=state.getLong("forja.smoke.deadline");
        SmokeProgress164.require(phase,passed,initialOrientation,deadline,SystemClock.elapsedRealtime());
        if(state.getBoolean("forja.smoke.done",true))throw new AssertionError("Stale smoke result");
        int previous=state.getInt("forja.smoke.pid",-1);
        if(previous<=0)throw new AssertionError("Missing launcher PID");
        android.util.Log.i("ForjaSmoke","Restoring phase "+phase+" pid "+previous+" -> "+android.os.Process.myPid());
        root=file(state,"root");marker=file(state,"marker");logs=file(state,"logs");
        externalSave=file(state,"externalSave");originalSave=file(state,"originalSave");
        fixtureVault=file(state,"fixtureVault");fixtureRpgData=file(state,"fixtureRpgData");fixtureVnSave=file(state,"fixtureVnSave");
        if(root==null||!root.isDirectory()||!root.equals(root.getCanonicalFile())||
            !getCacheDir().getCanonicalFile().equals(root.getParentFile())||!root.getName().startsWith("runtime-smoke-"))
            throw new AssertionError("Smoke workspace missing");
        if(phase>0&&(marker==null||fixtureVault==null||
            !fixtureVault.getName().endsWith(" "+root.getName())||
            (phase<=4?fixtureVnSave==null||logs==null:!fixtureVault.equals(fixtureRpgData))||
            (phase>=9&&(originalSave==null||externalSave==null))))
            throw new AssertionError("Incomplete smoke fixture at phase "+phase);
    }
    private static File file(Bundle state,String key){String path=state.getString(key);return path==null?null:new File(path);}
    private static void putFile(Bundle state,String key,File file){if(file!=null)state.putString(key,file.getPath());}
    @Override protected void onSaveInstanceState(Bundle state){
        state.putInt("forja.smoke.version",2);
        state.putString("forja.smoke.run",runId);
        state.putInt("forja.smoke.pid",android.os.Process.myPid());
        state.putInt("forja.smoke.passed",passed);
        state.putInt("forja.smoke.phase",phase);
        state.putInt("forja.smoke.orientation",initialOrientation);
        state.putLong("forja.smoke.deadline",deadline);
        state.putBoolean("forja.smoke.done",done);
        putFile(state,"root",root);putFile(state,"marker",marker);putFile(state,"logs",logs);
        putFile(state,"externalSave",externalSave);putFile(state,"originalSave",originalSave);
        putFile(state,"fixtureVault",fixtureVault);putFile(state,"fixtureRpgData",fixtureRpgData);putFile(state,"fixtureVnSave",fixtureVnSave);
        super.onSaveInstanceState(state);
    }
    private void verified(long now){
        passed|=1<<(phase/2);
        phase++;deadline=now+30000;
    }
    private void poll(){
        if(done)return;
        try{
            long now=SystemClock.elapsedRealtime();
            if(phase%2==0){
                if(hasWindowFocus()&&!vnSessionActive110()){
                    if(phase==14){
                        if(getResources().getConfiguration().orientation==initialOrientation){
                            SmokeProgress164.require(phase,passed,initialOrientation,deadline,now);
                            complete("PASS RenPy 7 and 8 scenes, choices and cache limits; RPG Maker MV and MZ WebView JavaScript in landscape; RGSS 1, 2 and 3 graphics and isolated save/load; launcher restored run="+runId);return;
                        }
                    }else if(phase>=8){startClassic(phase/2-3);phase++;deadline=now+120000;}
                    else if(phase>=4){startModern(phase==4?"MV":"MZ");phase++;deadline=now+65000;}
                    else{startVn(phase==0?"7":"8");phase++;deadline=now+90000;}
                }
            }else if(phase==1||phase==3){
                String expected=phase==1?"7.":"8.";
                if(read(marker).contains(expected)){
                    verifyFixtureVault();
                    if(fixtureVnSave==null||!fixtureVnSave.isDirectory())throw new AssertionError("VN external data path not created");
                    if(phase==1){
                        int version=getResources().getIdentifier("forja7_private_version","string",getPackageName());
                        if(version==0||!getString(version).equals(read(new File(getFilesDir(),"vn-runtime/7.8.7/private/forja7_private.version"))))
                            throw new AssertionError("RenPy 7 private runtime was not upgraded");
                    }
                    verified(now);
                }
            }else if(phase==5&&read(marker).contains("runtime-fixture-js-executed-MV-landscape")){
                verifyFixtureVault();
                if(fixtureRpgData==null||!new File(fixtureRpgData,"Saves/MV").isDirectory())
                    throw new AssertionError("MV did not use the direct data path");
                finishActivity(RPG_REQUEST113);
                verified(now);
            }else if(phase==7&&read(marker).contains("runtime-fixture-js-executed-MZ-landscape")){
                verifyFixtureVault();
                if(fixtureRpgData==null||!new File(fixtureRpgData,"Saves/MZ").isDirectory())
                    throw new AssertionError("MZ did not use the direct data path");
                finishActivity(RPG_REQUEST113);
                verified(now);
            }else if(phase>=9&&read(marker).equals("PASS RGSS "+(phase/2-3))){
                verifyFixtureVault();
                if(!externalSave.isFile()||externalSave.length()==0||originalSave.exists())
                    throw new AssertionError("RGSS save outside the expected game data folder");
                finishActivity(RPG_REQUEST113);
                verified(now);
                // The previous isolated Ruby process terminates after onDestroy.
                handler.postDelayed(tick,1500);return;
            }
            if(now>=deadline)throw new AssertionError("Timeout phase "+phase+"; "+read(new File(getFilesDir(),phase>=5?"diagnostic-rpgm.txt":"diagnostic-vn.txt"))+"; startup: "+read(logs==null?null:new File(logs,"startup.txt"))+"; traceback: "+read(logs==null?null:new File(logs,"traceback.txt")));
            handler.postDelayed(tick,300);
        }catch(Throwable e){fail(e);}
    }
    private ForjaFolders bridge113()throws Exception{
        java.lang.reflect.Field field=MainActivity.class.getDeclaredField("folders");
        field.setAccessible(true);
        return (ForjaFolders)field.get(this);
    }
    private File library113(){
        if(android.os.Build.VERSION.SDK_INT>=30)return new File(android.os.Environment.getExternalStorageDirectory(),".Forja");
        return new File(android.os.Environment.getExternalStoragePublicDirectory(android.os.Environment.DIRECTORY_DOCUMENTS),".Forja");
    }
    private org.json.JSONObject launch113(File game,String system,String console,String title)throws Exception{
        // All seven engines must exercise a genuinely new external vault.
        // Do not seed it or bypass the production library's launch preparation.
        fixtureVault=new File(library113(),"PC/"+console+"/- Dados dos Jogos/"+title);
        if(fixtureVault.exists())throw new AssertionError("First-launch game vault already exists");
        boolean direct=android.os.Build.VERSION.SDK_INT>=30;
        String authority="com.android.externalstorage.documents",base=direct?"primary:.Forja":"primary:Documents/.Forja";
        android.net.Uri tree=android.provider.DocumentsContract.buildTreeDocumentUri(authority,"primary:Documents");
        // Simulate a persisted URI with no SAF grant, but real Android 10 file permissions.
        if(!direct&&!getPreferences(0).edit().putString("forjaTree",tree.toString()).putString("forjaRootId",base).commit())
            throw new AssertionError("Cannot seed the picker state");
        String doc=base+"/"+library113().toPath().relativize(game.toPath());
        String uri=(direct?android.provider.DocumentsContract.buildDocumentUri(authority,doc):android.provider.DocumentsContract.buildDocumentUriUsingTree(tree,doc)).toString();
        return new org.json.JSONObject().put("gameId","saf53:"+system+":"+uri).put("system",system)
            .put("uri",uri).put("brand","PC").put("console",console).put("name",title)
            .put("sha106",new GameTree106(game,()->false).identity(system));
    }
    private void verifyFixtureVault()throws Exception{
        if(fixtureVault==null||!fixtureVault.isDirectory()||
            !new File(fixtureVault,"identidade.json").isFile())
            throw new AssertionError("First launch did not prepare external game data");
        for(String optional:new String[]{"Confs","Traduções/Ativas","Controles/Ativos"}){
            File dir=new File(fixtureVault,optional);
            if(dir.exists()&&(!dir.isDirectory()||dir.list()==null||dir.list().length==0))
                throw new AssertionError("Unexpected empty "+optional);
        }
    }
    private String fixtureTitle(String engine){return "Smoke "+engine+" "+root.getName();}
    private void startVn(String version)throws Exception{
        if("7".equals(version)){
            // Exercise the 1.0.3 marker on a clean, disposable debug installation.
            File legacy=new File(getFilesDir(),"vn-runtime/7.8.7/private");
            if(legacy.mkdirs()&&!new File(legacy,".forja-ready").createNewFile())throw new java.io.IOException("Legacy runtime fixture");
        }
        String title=fixtureTitle("VN "+version);
        File game=new File(library113(),"PC/Visual Novel/"+title+"/game");
        if(!game.mkdirs())throw new java.io.IOException("Fixture directory");
        marker=new File(root,"vn"+version+".started");
        String path=marker.getPath().replace("\\","\\\\").replace("'","\\'");
        String script="define config.name = \"Forja runtime test\"\n"
            +"define config.version = \"1\"\n"
            +"screen forja_test_choice():\n"
            +"    textbutton 'A' action Return('A')\n"
            +"    textbutton 'B' action Return('B') yalign 0.8\n"
            +"    timer 0.2 action Return('B')\n"
            +"label splashscreen:\n"
            +"    scene expression Solid('#304050')\n"
            +"    call screen forja_test_choice\n"
            +"    $ first_choice = _return\n"
            +"    scene expression Solid('#806040')\n"
            +"    with Dissolve(0.15)\n"
            +"    call screen forja_test_choice\n"
            +"    python:\n"
            +"        assert first_choice == 'B' and _return == 'B'\n"
            +"        assert renpy.game.less_updates == "+("7".equals(version)?"True":"False")+"\n"
            +"        assert config.predict_statements == "+("7".equals(version)?"8":"16")+"\n"
            +"        assert config.image_cache_size_mb == "+("7".equals(version)?"160":"128")+"\n"
            +"        assert _forja_poll_priority in config.periodic_callbacks\n"
            +"        assert _forja_poll_toggle_state in config.interact_callbacks\n"
            +"        assert _forja_poll_held not in config.periodic_callbacks\n"
            +"        _smoke_allow = config.allow_skipping\n"
            +"        try:\n"
            +"            config.allow_skipping = False\n"
            +"            config.skipping = 'slow'\n"
            +"            _smoke_token = '1' * 32\n"
            +"            _smoke_tmp = _forja_advance_path + '.fixture'\n"
            +"            with open(_smoke_tmp, 'w') as out:\n"
            +"                out.write(_smoke_token + ':0')\n"
            +"            _forja_os.rename(_smoke_tmp, _forja_advance_path)\n"
            +"            _forja_poll_toggle_state()\n"
            +"            assert not config.skipping, 'Forja stop was ignored'\n"
            +"            assert _forja_poll_advance() == _smoke_token, 'Forja stop receipt missing'\n"
            +"        finally:\n"
            +"            config.allow_skipping = _smoke_allow\n"
            +"            config.skipping = None\n"
            +"        with open('"+path+"', 'w') as out:\n"
            +"            out.write(str(renpy.version_only))\n"
            +"    $ renpy.quit()\n"
            +"    return\n"
            +"label start:\n"
            +"    \"Forja test.\"\n"
            +"    return\n";
        Files.write(new File(game,"script.rpy").toPath(),script.getBytes(StandardCharsets.UTF_8));
        for(String part:new String[]{"options","screens"})
            Files.write(new File(game,part+".rpy").toPath(),"# fixture".getBytes(StandardCharsets.UTF_8));
        org.json.JSONObject data=launch113(game.getParentFile(),"vn","Visual Novel",title);
        fixtureVnSave=new File(fixtureVault,"Saves/RenPy"+version);
        logs=new File(fixtureVnSave.getParentFile(),"logs");
        org.json.JSONObject performance=new org.json.JSONObject()
            .put("cache","7".equals(version)?160:128).put("predict","7".equals(version)?8:16);
        if("7".equals(version))performance.put("automatic",true).put("reduceTransitions",true);
        data.put("engine",version).put("performance",performance);
        bridge113().launchVn102(data.toString(),"113"+version);
    }
    private void startModern(String engine)throws Exception{
        String title=fixtureTitle(engine);
        File game=new File(library113(),"PC/RPG Maker/"+title);
        File base=engine.equals("MV")?new File(game,"www"):game;
        File js=new File(base,"js"),data=new File(base,"data");
        if(!js.mkdirs()||!data.mkdirs())throw new java.io.IOException("RPG Maker fixture directory");
        String core=engine.equals("MV")?"rpg_core.js":"rmmz_core.js";
        String html="<html><body><script src=\"js/"+core+"\"></script></body></html>";
        String script="requestAnimationFrame(function check(){if(innerWidth>innerHeight&&innerHeight>0)"
            +"console.log('FORJA_DIAG runtime-fixture-js-executed-"+engine+"-landscape');else requestAnimationFrame(check);});";
        Files.write(new File(base,"index.html").toPath(),html.getBytes(StandardCharsets.UTF_8));
        Files.write(new File(js,core).toPath(),script.getBytes(StandardCharsets.UTF_8));
        Files.write(new File(data,"System.json").toPath(),"{}".getBytes(StandardCharsets.UTF_8));
        marker=new File(getFilesDir(),"diagnostic-rpgm.txt");
        org.json.JSONObject launch=launch113(game,"rpgm","RPG Maker",title);
        fixtureRpgData=fixtureVault;
        bridge113().launchRpg113(launch.toString(),engine.equals("MV")?"1140":"1141");
    }
    private void startClassic(int generation)throws Exception{
        String title=fixtureTitle("RGSS "+generation);
        File game=new File(library113(),"PC/RPG Maker/"+title);
        ClassicSmokeGame.create(game,generation);
        org.json.JSONObject launch=launch113(game,"rpgm","RPG Maker",title);
        String save="Save01."+ClassicSmokeGame.EXT[generation-1];
        fixtureRpgData=fixtureVault;
        externalSave=new File(fixtureRpgData,"Saves/"+save);
        originalSave=new File(game,save);
        marker=new File(game,"started.txt");
        bridge113().launchRpg113(launch.toString(),"114"+(generation+1));
    }
    private static String read(File f){
        if(f==null||!f.isFile())return "(missing)";
        try(java.io.RandomAccessFile in=new java.io.RandomAccessFile(f,"r")){
            int n=(int)Math.min(8192,in.length());byte[] bytes=new byte[n];in.seek(in.length()-n);in.readFully(bytes);return new String(bytes,StandardCharsets.UTF_8);
        }catch(Exception e){return e.toString();}
    }
    private void fail(Throwable e){complete("FAIL "+android.util.Log.getStackTraceString(e));}
    private void complete(String result){
        done=true;handler.removeCallbacks(tick);
        android.util.Log.i("ForjaSmoke",result);
        try{Files.write(report.toPath(),result.getBytes(StandardCharsets.UTF_8));}catch(Exception e){android.util.Log.e("ForjaSmoke","Cannot write report",e);}
    }
    @Override protected void onDestroy(){handler.removeCallbacks(tick);super.onDestroy();}
}

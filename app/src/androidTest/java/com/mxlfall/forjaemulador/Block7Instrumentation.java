package com.mxlfall.forjaemulador;

import android.app.Activity;
import android.app.Instrumentation;
import android.content.ComponentName;
import android.content.Context;
import android.content.pm.ActivityInfo;
import android.os.Bundle;
import org.json.JSONArray;
import org.json.JSONObject;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.*;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import java.util.zip.ZipOutputStream;

/** Data-only synthetic fixtures. No commercial games, network models or user data. */
public final class Block7Instrumentation extends Instrumentation {
    interface Checked { void run() throws Exception; }
    static void check(boolean condition,String message){if(!condition)throw new AssertionError(message);}
    static void rejects(Checked operation,String message)throws Exception{
        boolean rejected=false;
        try{operation.run();}catch(IOException expected){rejected=true;}
        check(rejected,message);
    }
    @Override public void onCreate(Bundle arguments){super.onCreate(arguments);start();}
    @Override public void onStart(){
        Bundle result=new Bundle();
        try{
            Context context=getTargetContext();
            runtimes(context);
            File root=Files.createTempDirectory(context.getCacheDir().toPath(),"block7-").toFile();
            try{
                translation(new File(root,"vn"),false);
                translation(new File(root,"rpgm"),true);
            }finally{remove(root);}
            diagnostics(context);
            launchFixtures123(context);
            result.putString("forja_block7","PASS");
            result.putString("coverage","Manifest/runtime isolation; RenPy 7/8 script execution and MV WebView JS; VN and RPGM ZIP import/export, tokens, draft pause/resume, manual editing, activation, history, diagnostics");
            finish(Activity.RESULT_OK,result);
        }catch(Throwable error){
            result.putString("forja_block7","FAIL");
            result.putString("stack",android.util.Log.getStackTraceString(error));
            finish(Activity.RESULT_CANCELED,result);
        }
    }
    static void runtimes(Context c)throws Exception{
        String[][] engines={
            {"org.renpy.android.PythonSDLActivity",":renpy8"},
            {"org.renpy.android.ForjaLegacyActivity",":renpy7"},
            {"com.mxlfall.forja.RpgModernActivity",":modern"},
            {"com.hatkid.mkxpz.MainActivity",":rgss"}
        };
        for(String[] engine:engines){
            ActivityInfo info=c.getPackageManager().getActivityInfo(new ComponentName(c.getPackageName(),engine[0]),0);
            check(!info.exported&&info.enabled&&info.processName.equals(c.getPackageName()+engine[1]),"Runtime missing or exposed: "+engine[0]);
        }
        Class.forName("com.mxlfall.forjaemulador.ForjaTranslationCenter",false,c.getClassLoader());
        Class.forName("com.google.mlkit.nl.translate.Translation",false,c.getClassLoader());
    }
    // Exercise actual separate runtime processes; package declarations alone are not evidence.
    void launchFixtures123(Context c)throws Exception{
        File fixture=Files.createTempDirectory(c.getCacheDir().toPath(),"forja-launch-").toFile().getCanonicalFile();
        MainActivity launcher=(MainActivity)startActivitySync(new android.content.Intent(c,MainActivity.class)
            .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK));
        waitForIdleSync();
        for(String version:new String[]{"7","8"}){
            File game=new File(fixture,"vn"+version+"/game");
            check(game.mkdirs(),"VN fixture");
            File marker=new File(fixture,"vn"+version+".started");
            String path=marker.getPath().replace("\\","\\\\").replace("'","\\'");
            String script="define config.name = \"Forja runtime test\"\n"
                +"define config.version = \"1\"\n"
                +"label splashscreen:\n"
                +"    python:\n"
                +"        with open('"+path+"', 'w') as out:\n"
                +"            out.write(str(renpy.version_only))\n"
                +"    $ renpy.quit()\n"
                +"    return\n"
                +"label start:\n"
                +"    \"Forja test.\"\n"
                +"    return\n";
            Files.write(new File(game,"script.rpy").toPath(),script.getBytes(StandardCharsets.UTF_8));
            String id=ForjaTranslations.digest(fixture.getName()+version);
            File save=new File(c.getFilesDir(),"vn-data/"+id+"/RenPy"+version+"/Saves");
            awaitLauncher123(launcher,30000);
            VnLaunchSource.Plan plan=new VnLaunchSource.Plan(game,save,new File(save.getParentFile(),"Slots"),version,version);
            final Throwable[] launchError={null};
            runOnMainSync(()->{
                try{launcher.openVn102(plan,false,"manual","{}","","saf53:vn:content://com.android.externalstorage.documents/document/primary%3AForjaFixture%2F"+id,"{}","{}",false);}
                catch(Exception e){launchError[0]=e;}
            });
            if(launchError[0]!=null)throw new AssertionError("Launcher rejected VN fixture",launchError[0]);
            try{awaitMarker123(marker,version+".",90000);}
            catch(AssertionError error){
                File logs=new File(save.getParentFile(),"logs");
                throw new AssertionError(error.getMessage()+" | "+readTail123(new File(c.getFilesDir(),"diagnostic-vn.txt"))+
                    " | startup: "+readTail123(new File(logs,"startup.txt"))+" | traceback: "+readTail123(new File(logs,"traceback.txt"))+" | progress: "+readTail123(new File(logs,"progress.txt")),error);
            }

        }
        File mv=new File(fixture,"mv"),js=new File(mv,"js"),data=new File(mv,"data");
        check(js.mkdirs()&&data.mkdirs(),"MV fixture");
        Files.write(new File(mv,"index.html").toPath(),("<html><body><script src=\"js/rpg_core.js\"></script></body></html>").getBytes(StandardCharsets.UTF_8));
        Files.write(new File(js,"rpg_core.js").toPath(),"console.log('FORJA_DIAG runtime-fixture-js-executed');".getBytes(StandardCharsets.UTF_8));
        Files.write(new File(data,"System.json").toPath(),"{}".getBytes(StandardCharsets.UTF_8));
        awaitLauncher123(launcher,30000);
        final Throwable[] rpgError={null};
        runOnMainSync(()->{
            try{launcher.openRpg113(mv,null,"modern","content://com.android.externalstorage.documents/document/primary%3AForjaFixture%2F"+fixture.getName(),"Forja MV fixture","","{}",false,false,"{}");}
            catch(Exception e){rpgError[0]=e;}
        });
        if(rpgError[0]!=null)throw new AssertionError("Launcher rejected MV fixture",rpgError[0]);
        try{awaitMarker123(new File(c.getFilesDir(),"diagnostic-rpgm.txt"),"runtime-fixture-js-executed",50000);}
        catch(AssertionError error){throw new AssertionError(error.getMessage()+" | "+readTail123(new File(c.getFilesDir(),"diagnostic-rpgm.txt")),error);}
    }
    void awaitLauncher123(MainActivity launcher,long timeout)throws Exception{
        long until=android.os.SystemClock.elapsedRealtime()+timeout;
        while(android.os.SystemClock.elapsedRealtime()<until){
            final boolean[] ready={false};
            runOnMainSync(()->ready[0]=launcher.hasWindowFocus()&&!launcher.vnSessionActive110());
            if(ready[0])return;
            Thread.sleep(250);
        }
        throw new AssertionError("Launcher did not regain foreground after runtime");
    }
    static String readTail123(File file){
        if(!file.isFile())return "(missing)";
        try(RandomAccessFile in=new RandomAccessFile(file,"r")){
            int size=(int)Math.min(in.length(),4096);byte[] bytes=new byte[size];
            in.seek(in.length()-size);in.readFully(bytes);return new String(bytes,StandardCharsets.UTF_8);
        }catch(IOException error){return error.toString();}
    }
    static void awaitMarker123(File file,String expected,long timeout)throws Exception{
        long until=android.os.SystemClock.elapsedRealtime()+timeout;
        while(android.os.SystemClock.elapsedRealtime()<until){
            if(file.isFile()&&new String(Files.readAllBytes(file.toPath()),StandardCharsets.UTF_8).contains(expected))return;
            Thread.sleep(250);
        }
        throw new AssertionError("Runtime did not execute fixture: "+expected);
    }
    static JSONObject row(String source,String target)throws Exception{
        return new JSONObject().put("id",ForjaTranslations.digest(source)).put("source",source).put("translation",target);
    }
    static byte[] pack(File dir,JSONArray rows,boolean unexpected)throws Exception{
        Map<String,String> catalog=ForjaTranslations.catalog(dir);
        JSONObject manifest=new JSONObject().put("format",ForjaTranslations.FORMAT)
            .put("catalog",ForjaTranslations.manifestId(catalog)).put("language","pt-BR").put("count",catalog.size());
        ByteArrayOutputStream bytes=new ByteArrayOutputStream();
        try(ZipOutputStream zip=new ZipOutputStream(bytes)){
            ForjaTranslations.entry(zip,"manifesto.json",manifest.toString());
            ForjaTranslations.entry(zip,"textos_0001.json",new JSONObject().put("entries",rows).toString());
            if(unexpected)ForjaTranslations.entry(zip,"script.js","fixture");
        }
        return bytes.toByteArray();
    }
    static void translation(File dir,boolean rpg)throws Exception{
        check(dir.mkdir(),"Fixture directory");
        String a=rpg?"Hello \\V[1]!":"Hello [name]!";
        String b=rpg?"Score %1":"{i}Good morning{/i}";
        String ta=rpg?"Olá \\V[1]!":"Olá [name]!";
        String tb=rpg?"Pontos %1":"{i}Bom dia{/i}";
        JSONArray rows=new JSONArray().put(row(a,"").put("files",new JSONArray().put("game/a.txt")))
            .put(row(b,"").put("files",new JSONArray().put("game/b.txt")));
        TranslationFiles.write(ForjaTranslations.file(dir,"catalog.json"),new JSONObject().put("entries",rows).toString());
        check(ForjaTranslations.readCatalog(dir,true).files.get(a).contains("game/a.txt"),"Missing original-file index");
        ByteArrayOutputStream exported=new ByteArrayOutputStream();
        ForjaTranslations.exportZip(dir,exported);
        Set<String> names=new HashSet<>();
        try(ZipInputStream zip=new ZipInputStream(new ByteArrayInputStream(exported.toByteArray()))){
            for(ZipEntry entry;(entry=zip.getNextEntry())!=null;){names.add(entry.getName());zip.closeEntry();}
        }
        check(names.containsAll(Arrays.asList("manifesto.json","INSTRUÇÕES.txt","textos_0001.json")),"Incomplete ZIP export");
        check(!ForjaTranslations.safeText(a,"Olá",rpg),"Missing variable accepted");
        JSONArray update=new JSONArray().put(row(a,ta)).put(row(b,"Sem marcadores"));
        ForjaTranslations.ImportResult imported=ForjaTranslations.importZip(dir,new ByteArrayInputStream(pack(dir,update,false)),rpg);
        check(imported.accepted==1&&imported.rejected==1&&ForjaTranslations.enabled(dir),"Partial import");
        check(ta.equals(ForjaTranslations.patch(dir).getString(a))&&!ForjaTranslations.patch(dir).has(b),"Wrong patch");
        rejects(()->ForjaTranslations.importZip(dir,new ByteArrayInputStream(pack(dir,update,true)),rpg),"Executable ZIP entry accepted");
        ForjaTranslations.enable(dir,false);
        check(!ForjaTranslations.enabled(dir)&&ta.equals(ForjaTranslations.patch(dir).getString(a)),"Disable deleted patch");
        ForjaTranslations.enable(dir,true);
        ForjaTranslationStudio.Draft draft=new ForjaTranslationStudio.Draft(dir,rpg,ForjaTranslationStudio.MISSING,"en");
        draft.run(text->"PT "+text,new ForjaTranslationStudio.Progress(){
            public boolean stopped(){return true;}
            public void update(int done,int total,int failed){throw new AssertionError("Paused draft advanced");}
        });
        ForjaTranslationStudio.Draft resumed=new ForjaTranslationStudio.Draft(dir,rpg,null,null);
        check(resumed.cursor()==0&&resumed.rows.size()==1,"Resume state");
        resumed.run(text->"PT "+text,new ForjaTranslationStudio.Progress(){
            public boolean stopped(){return false;}
            public void update(int done,int total,int failed){check(done==1&&total==1&&failed==0,"Progress mismatch");}
        });
        check(resumed.cursor()==1&&!ForjaTranslations.patch(dir).has(b),"Draft leaked into active translation");
        resumed.edit(b,tb);
        Set<String> prior=new HashSet<>();
        for(File f:ForjaTranslationStudio.backups(dir))prior.add(f.getName());
        check(resumed.apply()==1&&tb.equals(ForjaTranslations.patch(dir).getString(b)),"Apply failed");
        File previous=null;
        for(File f:ForjaTranslationStudio.backups(dir))if(!prior.contains(f.getName())){check(previous==null,"Duplicate backup");previous=f;}
        check(previous!=null,"Missing history");
        ForjaTranslationStudio.restore(dir,previous.getName(),rpg);
        check(!ForjaTranslations.patch(dir).has(b)&&ta.equals(ForjaTranslations.patch(dir).getString(a)),"Restore failed");
        ForjaTranslationStudio.Draft manual=new ForjaTranslationStudio.Draft(dir,rpg,ForjaTranslationStudio.MANUAL,"");
        manual.edit(b,tb);
        check(manual.apply()==1&&tb.equals(ForjaTranslations.patch(dir).getString(b)),"Manual edit");
    }
    static void diagnostics(Context c)throws Exception{
        for(String system:new String[]{"vn","rpgm"}){
            ForjaDiagnostics116.begin(c,system,"fixture");
            ForjaDiagnostics116.record(c,system,"senha=fixture_secret /storage/emulated/0/private_file");
            String report=new String(Files.readAllBytes(new File(c.getFilesDir(),"diagnostic-"+system+".txt").toPath()),StandardCharsets.UTF_8);
            check(report.contains("fixture")&&report.contains("[oculto]")&&report.contains("[caminho]")&&!report.contains("fixture_secret")&&!report.contains("private_file"),"Diagnostic privacy: "+system);
        }
    }
    static void remove(File f){
        if(f.isDirectory()){File[] list=f.listFiles();if(list!=null)for(File child:list)remove(child);}
        if(f.exists())f.delete();
    }
}

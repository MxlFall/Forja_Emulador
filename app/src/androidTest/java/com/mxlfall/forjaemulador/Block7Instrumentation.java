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
    private static void vault106(android.content.Context context)throws Exception{
        File root=java.nio.file.Files.createTempDirectory(context.getCacheDir().toPath(),"vault-test").toFile().getCanonicalFile();
        String sandboxPrefix="forja-vault-test-"+UUID.randomUUID()+"-";
        Set<String> sandboxPreferences=new HashSet<>();
        try{
            android.content.Context sandbox=new android.content.ContextWrapper(context){
                @Override public File getFilesDir(){return root;}
                @Override public android.content.SharedPreferences getSharedPreferences(String name,int mode){
                    String isolated=sandboxPrefix+name;
                    sandboxPreferences.add(isolated);
                    return super.getSharedPreferences(isolated,mode);
                }
            };
            File console=GameTree106.directory(root,"Console");
            String before="saf53:n64:content://test/before",after="saf53:n64:content://test/after";
            String identity=GameTree106.key("106");
            GameVault106 v=new GameVault106(sandbox,console,"n64",before,identity,()->false);
            File saves=v.roots.get("cart");
            check(saves.mkdirs(),"Synthetic private saves");
            byte[] data={42,22,89,14};
            GameTree106.atomic(new File(saves,"cart.sram"),data);
            GameTree106.atomic(new File(saves,"continue.state"),data);
            // Real Android SharedPreferences, isolated from other tests and user data.
            android.content.SharedPreferences prefs=sandbox.getSharedPreferences("forja-console-v1",Context.MODE_PRIVATE);
            String prefix="n64."+identity+".";
            Set<String> values=new HashSet<>(Arrays.asList("A","B","Ação"));
            long timestamp=Long.MAX_VALUE-17;
            check(prefs.edit().putLong(prefix+"long",timestamp)
                .putStringSet(prefix+"set",values).putStringSet(prefix+"empty",Collections.emptySet())
                .putInt(prefix+"int",12).putBoolean(prefix+"bool",true)
                .putFloat(prefix+"float",.25f).putString(prefix+"string","original")
                .putString("nes.unrelated","not for this game").commit(),"Fixture preferences");
            v.backup();
            check(prefs.edit().clear().putString(prefix+"string","already present").commit(),"Simulate deleted preferences");
            ZipExtraction.remove(saves);
            GameVault106 recovered=new GameVault106(sandbox,console,"n64",after,identity,()->false);
            check(v.home.equals(recovered.home),"Game alias");
            recovered.restore();
            check(prefs.getLong(prefix+"long",-1)==timestamp,"Exact Long preference recovery");
            check(values.equals(prefs.getStringSet(prefix+"set",null)),"StringSet recovery");
            check(prefs.contains(prefix+"empty")&&prefs.getStringSet(prefix+"empty",null).isEmpty(),"Empty set recovery");
            check(prefs.getInt(prefix+"int",-1)==12&&prefs.getBoolean(prefix+"bool",false)&&prefs.getFloat(prefix+"float",0)==.25f,"Existing primitive types");
            check("already present".equals(prefs.getString(prefix+"string",null)),"Never overwrite private preference");
            check(!prefs.contains("nes.unrelated"),"Never restore other game preferences");
            check(java.util.Arrays.equals(data,java.nio.file.Files.readAllBytes(new File(saves,"cart.sram").toPath())),"Recover saves");
            File state=new File(saves,"continue.state");
            check(java.util.Arrays.equals(data,java.nio.file.Files.readAllBytes(state.toPath())),"Recover checkpoint");
            GameTree106.atomic(state,new byte[]{1});recovered.restore();
            check(state.length()==1,"Preserve conflict");
            // Two generations, then corrupt the current index. Recovery and
            // subsequent backup must preserve the last good generation.
            recovered.backup();
            File prior=GameTree106.child(recovered.conf,"anterior.json");
            byte[] previousIndex=Files.readAllBytes(prior.toPath());
            GameTree106.atomic(recovered.index,"{bad".getBytes(StandardCharsets.UTF_8));
            ZipExtraction.remove(saves);
            recovered.restore();
            check(Arrays.equals(data,Files.readAllBytes(new File(saves,"continue.state").toPath())),"Fallback to prior generation");
            recovered.backup();
            check(Arrays.equals(previousIndex,Files.readAllBytes(prior.toPath())),"Valid prior must survive corrupt current");
            check(GameVault106.read(recovered.index).getJSONArray("files").length()==2,"Repaired current index");
            // Corrupt one blob unique to the current generation. A complete
            // older generation still restores; no partial mixture is allowed.
            GameTree106.atomic(new File(saves,"continue.state"),new byte[]{9,8,7});
            recovered.backup();
            String brokenHash=GameTree106.key("unused");
            JSONArray entries=GameVault106.read(recovered.index).getJSONArray("files");
            for(int i=0;i<entries.length();i++){
                JSONObject row=entries.getJSONObject(i);
                if("continue.state".equals(row.getString("path")))brokenHash=row.getString("hash");
            }
            File blob=GameTree106.child(GameTree106.child(recovered.home,"Slots"),brokenHash+".data");
            check(blob.isFile(),"Current generation blob");
            GameTree106.atomic(blob,new byte[]{0});
            ZipExtraction.remove(saves);
            recovered.restore();
            check(Arrays.equals(data,Files.readAllBytes(new File(saves,"continue.state").toPath())),"Fallback from corrupt blob");
            recovered.backup();
            check(GameVault106.read(recovered.index).getJSONArray("files").length()==2,"Republish valid fallback");
            // Never write a new manifest if every available generation is invalid.
            GameTree106.atomic(recovered.index,"{bad".getBytes(StandardCharsets.UTF_8));
            GameTree106.atomic(prior,"{bad".getBytes(StandardCharsets.UTF_8));
            File protection=GameTree106.child(recovered.conf,"recuperacao.json");
            if(protection.exists())GameTree106.atomic(protection,"{bad".getBytes(StandardCharsets.UTF_8));
            rejects(recovered::backup,"All damaged generations must block backup");
            check(new String(Files.readAllBytes(recovered.index.toPath()),StandardCharsets.UTF_8).equals("{bad"),"Do not overwrite invalid index without a good baseline");
            GameVault106 different=new GameVault106(sandbox,console,"n64",before,GameTree106.key("modified"),()->false);
            check(!v.home.equals(different.home),"Separate versions");
            // The same external inventory is used by every currently integrated platform.
            for(String system:new String[]{"vn","rpgm","nes","snes","n64"}){
                File platform=GameTree106.directory(root,"Fixture-"+system);
                String gameId="saf53:"+system+":content://test/"+system;
                GameVault106 each=new GameVault106(sandbox,platform,system,gameId,GameTree106.key("summary-"+system),()->false);
                check(each.indexSummary109().getString("status").equals("empty"),"No copy reported before backup "+system);
                boolean pc=system.equals("vn")||system.equals("rpgm");
                String save=system.equals("vn")?"RenPy8/Saves/1-1.save":system.equals("rpgm")?"Saves/MV/file1.rpgsave":"cart.sram";
                String slot=system.equals("vn")?"RenPy8/Slots/forja-quick-LT1.save":system.equals("rpgm")?"Slots/MV/quick.json":"continue.state";
                File privateRoot=each.roots.get(pc?"pc":"cart");
                for(String rel:new String[]{save,slot}){
                    File file=new File(privateRoot,rel);
                    Files.createDirectories(file.getParentFile().toPath());
                    GameTree106.atomic(file,data);
                }
                if(pc){
                    File translated=new File(each.roots.get("text"),"catalog.json");
                    Files.createDirectories(translated.getParentFile().toPath());
                    GameTree106.atomic(translated,data);
                }
                JSONObject report=null;
                // Checkpoint during the session, before final return. A new
                // LiveVault watches the private save tree, not the game APK.
                try(LiveVault109 live=new LiveVault109(each)){
                    check(live.tick()==null,"First sample is not a confirmed write "+system);
                    for(int attempt=0;attempt<30&&report==null;attempt++){
                        Thread.sleep(100);report=live.tick();
                    }
                    check(report!=null,"External checkpoint while game is open "+system);
                    check(each.index.isFile(),"Manifest published before exit "+system);
                }
                check(report.getString("status").equals("verified")&&report.getInt("saves")==1&&report.getInt("slots")==1&&report.getInt("translations")== (pc?1:0),"Verified data counts "+system);
                JSONObject indexed=each.indexSummary109();
                check(indexed.getString("status").equals("indexed")&&indexed.getInt("slots")==1,"Indexed, not fully verified "+system);
                JSONArray quick=report.getJSONArray("quick");
                check(quick.length()==(system.equals("vn")?1:0),"Quick file only for VN");
                if(system.equals("vn")){
                    JSONObject info=quick.getJSONObject(0);
                    File external=new File(new File(each.home,"Slots"),info.getString("file"));
                    check(info.getString("engine").equals("RenPy8")&&Arrays.equals(data,Files.readAllBytes(external.toPath())),"Quick save external bytes");
                }
                byte[] oldIndex=Files.readAllBytes(each.index.toPath());
                String oldSnapshot=each.snapshot109(null);
                File slotFile=new File(privateRoot,slot);
                byte[] newer={7,8,9,10,11};
                GameTree106.atomic(slotFile,newer);
                rejects(()->each.backup109(oldSnapshot),"Unsettled data must not publish "+system);
                check(Arrays.equals(oldIndex,Files.readAllBytes(each.index.toPath())),"Previous manifest intact "+system);
                // Simulate losing the process after a save but before the
                // checkpoint. The record is reloadable independently of live state.
                VaultPending109 pending=new VaultPending109(root);
                File record=pending.record(new JSONObject().put("brand","Fixture").put("console",platform.getName()),root,each);
                JSONObject recoveredPending=new VaultPending109(root).read(record);
                check(recoveredPending.getString("gameId").equals(gameId)&&recoveredPending.getString("sha106").equals(each.sha),"Recovery identity "+system);
                check(record.exists(),"Pending must survive an unsuccessful checkpoint");
                JSONObject committed=each.backup109(each.snapshot109(null));
                check("verified".equals(committed.getString("status")),"Interrupted session recovered "+system);
                VaultPending109.finish(record);check(!record.exists(),"Only finish after copy");
                ZipExtraction.remove(privateRoot);each.restore();
                check(Arrays.equals(newer,Files.readAllBytes(new File(privateRoot,slot).toPath())),"Restore newest slot "+system);
                // Exercise a real translation edit/import/history while no game
                // session exists; private patch and catalog must reach the same vault.
                if(pc){
                    File textRoot=each.roots.get("text");
                    ZipExtraction.remove(textRoot);
                    Files.createDirectories(textRoot.getParentFile().toPath());
                    File textRecord=pending.record(new JSONObject().put("brand","Fixture").put("console",platform.getName()),root,each);
                    translation(textRoot,system.equals("rpgm"));
                    JSONObject textPatch=ForjaTranslations.patch(textRoot);
                    check(textPatch.length()>0,"Translation committed outside game "+system);
                    JSONObject textCopy=each.backup109(each.snapshot109(null));
                    check("verified".equals(textCopy.getString("status"))&&textCopy.getInt("translations")>0,"Translation copied outside game "+system);
                    VaultPending109.finish(textRecord);
                    ZipExtraction.remove(textRoot);each.restore();
                    JSONObject restoredText=ForjaTranslations.patch(textRoot);
                    check(textPatch.length()==restoredText.length(),"Restore translation count "+system);
                    for(Iterator<String> it=textPatch.keys();it.hasNext();){
                        String k=it.next();check(textPatch.getString(k).equals(restoredText.getString(k)),"Restore latest translation "+system);
                    }
                    check(Arrays.equals(newer,Files.readAllBytes(new File(privateRoot,slot).toPath())),"Translation did not replace an existing slot "+system);
                }
                File external=new File(new File(each.home,"Slots"),GameTree106.sha(new File(privateRoot,slot),()->false)+".data");
                check(external.delete(),"Delete fixture only");
                rejects(each::indexSummary109,"Missing external file must not be confirmed "+system);
            }
            String diskName=sandboxPrefix+"disk";
            sandboxPreferences.add(diskName);
            android.content.SharedPreferences durable=context.getSharedPreferences(diskName,Context.MODE_PRIVATE);
            check(durable.edit().putLong("time",timestamp).putStringSet("set",values).putStringSet("empty",Collections.emptySet())
                .putString("string","Ação < > &").putFloat("float",.25f).putInt("int",12).putBoolean("bool",true).commit(),"Commit disk preferences");
            // Use the same trusted-base normalization as the actual vault;
            // the Android 10 image exposes /data/user/0 as an OS alias.
            File xml=VaultPrefs109.file(context,diskName);
            check(xml.isFile()&&LocalGameDiscovery121.safe(xml),"Canonical Android preference file");
            check(durable.getAll().equals(VaultPrefs109.read(xml)),"Parse committed typed Android preferences");
            File copy=new File(root,"pref-fixture.xml");
            GameTree106.atomic(copy,Files.readAllBytes(xml.toPath()));
            File pendingPreference=VaultPrefs109.pending(copy);
            GameTree106.atomic(pendingPreference,new byte[]{1});
            rejects(()->VaultPrefs109.read(copy),"Do not read a pending preference commit");
            check(pendingPreference.delete(),"Remove fixture only");
            check(durable.getAll().equals(VaultPrefs109.read(copy)),"Read stable preference replacement");

            // Keep the alias normalization confined to the trusted OS base.
            // An arbitrary redirected XML remains forbidden.
            File link=new File(root,"pref-redirect.xml");
            Files.createSymbolicLink(link.toPath(),copy.toPath());
            rejects(()->VaultPrefs109.read(link),"Do not follow preference redirect");
            rejects(()->GameTree106.child(root,link.getName()),"Do not accept a linked data child");
            check(link.delete(),"Remove fixture redirect");

            // Exercise the actual vault path, including the persisted control
            // group and reconstruction of missing keys in Android preferences.
            // Only unique synthetic keys are added to the real preferences;
            // never clear an existing configuration.
            String realIdentity=GameTree106.key(sandboxPrefix+"real-controls");
            String realPrefix="n64."+realIdentity+".";
            android.content.SharedPreferences actual=context.getSharedPreferences("forja-console-v1",Context.MODE_PRIVATE);
            try{
                check(actual.edit().putLong(realPrefix+"time",timestamp).putStringSet(realPrefix+"set",values)
                    .putString(realPrefix+"name","original").commit(),"Commit real control group");
                GameVault106 realVault=new GameVault106(context,GameTree106.directory(root,"RealControls"),"n64",
                    "saf53:n64:content://test/"+sandboxPrefix,realIdentity,()->false);
                JSONObject report=realVault.backup109(realVault.snapshot109(null));
                check("verified".equals(report.getString("status"))&&report.getInt("controlGroups")>0,"Real control group copy");
                JSONObject group=GameVault106.read(realVault.index).getJSONObject("controls").getJSONObject("-1");
                check(group.getJSONArray(realPrefix+"time").getLong(1)==timestamp,"Exact real timestamp in manifest");
                check(actual.edit().remove(realPrefix+"time").remove(realPrefix+"set").putString(realPrefix+"name","preserved").commit(),"Simulate missing control keys");
                realVault.restore();
                check(actual.getLong(realPrefix+"time",-1)==timestamp&&values.equals(actual.getStringSet(realPrefix+"set",null)),"Real persisted controls recovered");
                check("preserved".equals(actual.getString(realPrefix+"name","")),"Real private control preference preserved");
            }finally{
                check(actual.edit().remove(realPrefix+"time").remove(realPrefix+"set").remove(realPrefix+"name").commit(),"Clean only test control keys");
            }
        }finally{
            for(String name:sandboxPreferences)context.deleteSharedPreferences(name);
            ZipExtraction.remove(root);
        }
    }

    private boolean storageOnly;
    private static void libraryData109(Context context,File root)throws Exception{
        for(String sys:new String[]{"vn","rpgm","nes","snes","n64"}){
            File console=GameTree106.directory(root,"inventory-"+sys);
            String identity=GameTree106.key("inventory-"+sys);
            GameVault106 vault=new GameVault106(context,console,sys,"saf53:"+sys+":content://test/inventory",identity,()->false);
            LibraryData109.Result empty=LibraryData109.inspect(vault.home,sys,identity,()->false);
            check(empty.candidates==0&&empty.covers==0,"Fresh library data "+sys);
            File cover=new File(vault.covers,"capa_3x4.png");
            try(InputStream stream=context.getAssets().open("android-presplash.png")){Files.copy(stream,cover.toPath());}
            check(!LocalGameCover.thumbnail(cover).isEmpty(),"Personal cover "+sys);
            boolean retro=sys.matches("nes|snes|n64");
            File state=new File(new File(vault.home,"Saves"),retro?"renamed":sys.equals("vn")?"1-1.save":"file1.rpgsave");
            try(java.io.DataOutputStream out=new java.io.DataOutputStream(new java.io.FileOutputStream(state))){
                if(retro){out.writeUTF("state-v1/test/arm");out.writeUTF(identity);out.writeInt(1);out.write(new byte[32]);}
                out.writeByte(42);
            }
            byte[] bytes=Files.readAllBytes(state.toPath());
            LibraryData109.Result updated=LibraryData109.inspect(vault.home,sys,identity,()->false);
            check(updated.candidates==1&&updated.covers==1&&!updated.partial,"Library data added "+sys);
            check(Arrays.equals(bytes,Files.readAllBytes(state.toPath())),"Library inventory overwrote state "+sys);
            check(cover.delete()&&state.delete(),"Remove test data "+sys);
            LibraryData109.Result removed=LibraryData109.inspect(vault.home,sys,identity,()->false);
            check(removed.candidates==0&&removed.covers==0,"Library data removed "+sys);
        }
    }
    private static void pcImportTargets109(Context context,File root)throws Exception{
        Class<?> webSaves=Class.forName("com.mxlfall.forja.RpgWebSaves",true,context.getClassLoader());
        java.lang.reflect.Method encode=webSaves.getDeclaredMethod("encodeKey",String.class);
        encode.setAccessible(true);
        String six=(String)encode.invoke(null,"forja-6");
        check(six.equals(PcSaveImport109.targetName("MV",6))&&six.equals(PcSaveImport109.targetName("MZ",6)),"MV/MZ import key mismatch");
        File dir=GameTree106.directory(root,"import-targets");
        String json="{\"system\":{},\"party\":{},\"map\":{},\"player\":{}}";
        File mz=new File(dir,"native.rmmzsave");
        try(java.util.zip.DeflaterOutputStream out=new java.util.zip.DeflaterOutputStream(new java.io.FileOutputStream(mz))){
            out.write(json.getBytes(StandardCharsets.UTF_8));
        }
        check(json.equals(PcSaveImport109.modernContents(mz,"MZ",()->false)),"MZ native decoding");
        File occupied=new File(dir,"Save01.rxdata");Files.write(occupied.toPath(),new byte[]{4,8});
        check(PcSaveImport109.occupied(dir,"XP",1)&&!PcSaveImport109.occupied(dir,"XP",2),"RGSS slot aliases");
    }
    private static void rootMigration109(File root)throws Exception{
        String authority=RootMigration109.AUTHORITY;
        RootMigration109.Plan plan=new RootMigration109.Plan("primary:Documents/.Forja",true);
        android.net.Uri oldTree=android.provider.DocumentsContract.buildTreeDocumentUri(authority,plan.previous);
        android.net.Uri parent=android.provider.DocumentsContract.buildTreeDocumentUri(authority,plan.parent);
        android.net.Uri source=android.provider.DocumentsContract.buildDocumentUriUsingTree(oldTree,plan.previous+"/Nintendo/multi.zip");
        android.net.Uri outside=android.provider.DocumentsContract.buildDocumentUri(authority,"primary:Download/game.nes");
        android.net.Uri rewritten=RootMigrationAndroid109.rewrite(source,plan,parent);
        check((plan.next+"/Nintendo/multi.zip").equals(android.provider.DocumentsContract.getDocumentId(rewritten)),"Root URI document");
        check(plan.parent.equals(android.provider.DocumentsContract.getTreeDocumentId(rewritten)),"Root URI grant");
        check(outside.equals(RootMigrationAndroid109.rewrite(outside,plan,parent)),"External ROM URI changed");
        rejects(()->RootMigrationAndroid109.rewrite(source,plan,oldTree),"Old root grant accepted as parent");
        String member="One | Two.z64",oldId=RootMigration109.gameId("n64",source.toString(),member);
        String newId=RootMigration109.gameId("n64",rewritten.toString(),member);
        JSONArray games=new JSONArray().put(new JSONObject().put("id",oldId).put("system","n64")
            .put("sourceUri53",source.toString()).put("entryUri53",source.toString()).put("archiveMember60",member));
        JSONArray rows=RootMigrationAndroid109.rows(games,plan,parent);
        check(rows.length()==1&&newId.equals(rows.getJSONObject(0).getString("to")),"Archive member identity");
        File files=new File(root,"migration-private");check(files.mkdir(),"Migration fixture");
        File config=new File(files,"game-configs"),extracted=new File(files,"extracted-games"),publicRecords=new File(files,"public-copy-records");
        check(config.mkdir()&&extracted.mkdir()&&publicRecords.mkdir(),"Migration manifests");
        String oldName=RootMigration109.digest("n64\n"+oldId)+".json",newName=RootMigration109.digest("n64\n"+newId)+".json";
        JSONObject saved=new JSONObject().put("format","forja-game-config").put("version",1).put("gameId",oldId).put("system","n64")
            .put("configuration",new JSONObject().put("gameId",oldId).put("preferences",new JSONObject().put("game:"+oldId+"|video",3)));
        File old=new File(config,oldName),next=new File(config,newName);
        Files.write(old.toPath(),saved.toString().getBytes(StandardCharsets.UTF_8));
        File manifest=new File(extracted,"game-"+UUID.randomUUID()+".json");
        JSONObject record=new JSONObject().put("gameId",oldId).put("system","n64").put("uri",source.toString()).put("member",member).put("hash","evidence");
        Files.write(manifest.toPath(),record.toString().getBytes(StandardCharsets.UTF_8));
        File publicManifest=new File(publicRecords,"copy.json");
        JSONObject publicRecord=new JSONObject().put("gameId",oldId).put("system","n64").put("tree",oldTree.toString())
            .put("document",plan.previous+"/Nintendo/Extraídos/copy").put("name","copy").put("hash","aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa");
        Files.write(publicManifest.toPath(),publicRecord.toString().getBytes(StandardCharsets.UTF_8));
        RootMigrationMetadata109 metadata=new RootMigrationMetadata109(rows,plan,oldTree,parent);
        List<RootMigrationFile109> edits=metadata.prepare(files);
        check(edits.size()==3,"Incomplete manifest plan");
        check(old.isFile()&&!next.exists(),"Preparation modified files");
        for(RootMigrationFile109 edit:edits){edit.apply(files);edit.apply(files);}
        check(!old.exists()&&next.isFile(),"Migrated configuration");
        JSONObject configResult=GameVault106.read(next);
        check(newId.equals(configResult.getString("gameId"))&&newId.equals(configResult.getJSONObject("configuration").getString("gameId")),"Configuration owner unchanged");
        check(configResult.getJSONObject("configuration").getJSONObject("preferences").getInt("game:"+newId+"|video")==3,"Configuration keys");
        JSONObject moved=GameVault106.read(manifest);
        check(newId.equals(moved.getString("gameId"))&&rewritten.toString().equals(moved.getString("uri"))&&"evidence".equals(moved.getString("hash")),"Extraction ownership");
        JSONObject movedPublic=GameVault106.read(publicManifest);
        check(newId.equals(movedPublic.getString("gameId"))&&parent.toString().equals(movedPublic.getString("tree"))&&
            (plan.next+"/Nintendo/Extraídos/copy").equals(movedPublic.getString("document")),"Public ownership");
    }
    /** Coordinator in the actual Android runtime, with a disposable filesystem
     * backend in place of the interactive SAF picker. No user's data is used. */
    private static void rootTransaction109(Context context,File root)throws Exception{
        File area=new File(root,"migration-transaction"),privateDir=new File(area,"private"),parent=new File(area,"Documents");
        check(privateDir.mkdirs()&&parent.mkdir(),"Migration fixture dirs");
        File original=new File(parent,".Forja");check(original.mkdir(),"Migration fixture root");
        Files.write(new File(original,".nomedia").toPath(),new byte[0]);
        Files.write(new File(original,"save.data").toPath(),new byte[]{9,8,7});
        String prefix="forja-root-test-"+UUID.randomUUID()+"-";
        Set<String> prefs=new HashSet<>();
        android.content.Context sandbox=new android.content.ContextWrapper(context){
            @Override public File getFilesDir(){return privateDir;}
            @Override public android.content.SharedPreferences getSharedPreferences(String name,int mode){
                String isolated=prefix+name;prefs.add(isolated);return context.getSharedPreferences(isolated,mode);
            }
        };
        try{
            RootMigrationTransaction109.Backend backend=new RootMigrationTransaction109.Backend(){
                public boolean writable(android.net.Uri uri){return true;}
                public RootMigration109.Recovery rename(File at,RootMigrationJournal109 journal,File journalFile)throws Exception{
                    File from=new File(at,journal.plan.previous.substring(journal.plan.previous.lastIndexOf('/')+1));
                    File to=new File(at,journal.plan.next.substring(journal.plan.next.lastIndexOf('/')+1));
                    Files.move(from.toPath(),to.toPath());return journal.inspect(at);
                }
                public void confirm(android.net.Uri uri,RootMigration109.Plan plan)throws Exception{
                    RootMigrationAndroid109.checkParent(uri,plan);
                    check(new File(parent,plan.next.substring(plan.next.lastIndexOf('/')+1)).isDirectory(),"Physical root not moved");
                }
            };
            RootMigration109.Plan plan=new RootMigration109.Plan("primary:Documents/.Forja",true);
            android.net.Uri oldTree=android.provider.DocumentsContract.buildTreeDocumentUri(RootMigration109.AUTHORITY,plan.previous);
            android.net.Uri parentTree=android.provider.DocumentsContract.buildTreeDocumentUri(RootMigration109.AUTHORITY,plan.parent);
            android.net.Uri source=android.provider.DocumentsContract.buildDocumentUriUsingTree(oldTree,plan.previous+"/Visual Novel/Game");
            android.net.Uri entry=android.provider.DocumentsContract.buildDocumentUriUsingTree(oldTree,plan.previous+"/Visual Novel/Game/Game.exe");
            String oldId=RootMigration109.gameId("vn",source.toString()),identity=RootMigration109.digest("fixture");
            android.content.SharedPreferences main=sandbox.getSharedPreferences("main",0);
            check(main.edit().putString("forjaTree",oldTree.toString()).putString("forjaRootId",plan.previous)
                .putString("game."+RootMigration109.digest(oldId),identity).commit(),"Fixture prefs");
            JSONArray games=new JSONArray().put(new JSONObject().put("id",oldId).put("system","vn").put("sourceUri53",source.toString()).put("entryUri53",entry.toString()));
            JSONArray rows=RootMigrationAndroid109.rows(games,plan,parentTree);
            JSONObject row=rows.getJSONObject(0);String nextId=row.getString("to"),nextUri=row.getString("uri");
            Map<String,String> roots=RootMigration109.privateRoots("vn",source.toString()),nextRoots=RootMigration109.privateRoots("vn",nextUri);
            File save=new File(privateDir,roots.get("pc")+"/save.dat");check(save.getParentFile().mkdirs(),"Private data");
            Files.write(save.toPath(),new byte[]{5,4,3});
            String oldScope=RootMigration109.controlScopes("vn",source.toString()).get(0),nextScope=RootMigration109.controlScopes("vn",nextUri).get(0);
            android.content.SharedPreferences oldControl=sandbox.getSharedPreferences("forja-touch-v1-"+oldScope,0);
            check(oldControl.edit().putLong("long",1234567890123L).putStringSet("set",new HashSet<>()).putFloat("opacity",0.7f).commit(),"Typed fixture");
            RootMigrationTransaction109 tx=new RootMigrationTransaction109(sandbox,main,backend);
            RootMigrationJournal109 journal=tx.plan(plan,oldTree,parentTree,rows);
            // Simulate a process interruption immediately after physical rename.
            journal.prepare(parent,tx.journalFile());
            RootMigrationData109 move=new RootMigrationData109(roots.get("pc"),nextRoots.get("pc"),journal.token);
            check(move.prepare(privateDir),"Private marker");
            backend.rename(parent,journal,tx.journalFile());
            RootMigrationJournal109 recovered=tx.recover(parent,RootMigrationJournal109.read(tx.journalFile()));
            check(recovered.published,"Native publication");
            recovered=tx.recover(parent,RootMigrationJournal109.read(tx.journalFile()));
            check(recovered.published&&nextId.equals(RootMigrationTransaction109.rows(recovered).getJSONObject(0).getString("to")),"Native replay");
            File moved=new File(privateDir,nextRoots.get("pc")+"/save.dat");
            check(!save.exists()&&Arrays.equals(Files.readAllBytes(moved.toPath()),new byte[]{5,4,3}),"Private save not preserved");
            android.content.SharedPreferences nextControl=sandbox.getSharedPreferences("forja-touch-v1-"+nextScope,0);
            check(oldControl.getAll().isEmpty()&&nextControl.getLong("long",0)==1234567890123L&&nextControl.getStringSet("set",null).isEmpty(),"Controls not migrated");
            check(identity.equals(main.getString("game."+RootMigration109.digest(nextId),"")),"Game binding not migrated");
            check(!main.contains("game."+RootMigration109.digest(oldId)),"Old binding not removed");
            check(new JSONArray(main.getString("rootAlias109."+RootMigration109.digest(nextId),"[]")).getString(0).equals(oldId),"Prior export identity not retained");
            tx.acknowledge(parent,recovered);
            check(!tx.journalFile().exists(),"Journal not acknowledged");
            check(Arrays.equals(Files.readAllBytes(new File(parent,"Forja/save.data").toPath()),new byte[]{9,8,7}),"Public save not preserved");
            // Once migrated, changing back must preserve *newer* local data.
            Files.write(moved.toPath(),new byte[]{1,2,3});
            RootMigration109.Plan reverse=new RootMigration109.Plan(plan.next,false);
            JSONArray reverseInventory=new JSONArray().put(new JSONObject().put("id",nextId).put("system","vn").put("sourceUri53",nextUri).put("entryUri53",row.getString("entryUri")));
            JSONArray reverseRows=RootMigrationAndroid109.rows(reverseInventory,reverse,parentTree);
            RootMigrationJournal109 reverseJournal=tx.plan(reverse,parentTree,parentTree,reverseRows);
            RootMigrationJournal109 reverseDone=tx.execute(parent,reverseJournal);
            check(reverseDone!=null&&reverseDone.published,"Reverse publication");
            JSONObject reverseRow=reverseRows.getJSONObject(0);
            File newest=new File(privateDir,RootMigration109.privateRoots("vn",reverseRow.getString("uri")).get("pc")+"/save.dat");
            check(Arrays.equals(Files.readAllBytes(newest.toPath()),new byte[]{1,2,3}),"Reverse lost current save");
            JSONArray aliases=new JSONArray(main.getString("rootAlias109."+RootMigration109.digest(reverseRow.getString("to")),"[]"));
            Set<String> priorIds=new HashSet<>();for(int i=0;i<aliases.length();i++)priorIds.add(aliases.getString(i));
            check(priorIds.contains(oldId)&&priorIds.contains(nextId),"Reverse did not retain both export identities");
            tx.acknowledge(parent,reverseDone);
            check(new File(parent,".Forja/save.data").isFile()&&!tx.journalFile().exists(),"Reverse root");
        }finally{for(String name:prefs)context.deleteSharedPreferences(name);}
    }
    @Override public void onCreate(Bundle arguments){
        super.onCreate(arguments);
        storageOnly=arguments!=null&&"true".equals(arguments.getString("storageOnly"));
        start();
    }
    @Override public void onStart(){
        Bundle result=new Bundle();
        try{
            Context context=getTargetContext();
            if(storageOnly){
                // Query our own package. Cache is a subset of data, not an extra charge.
                android.app.usage.StorageStatsManager manager=context.getSystemService(android.app.usage.StorageStatsManager.class);
                android.app.usage.StorageStats stats=manager.queryStatsForPackage(
                    context.getApplicationInfo().storageUuid,context.getPackageName(),android.os.Process.myUserHandle());
                result.putString("storage_bytes","app="+stats.getAppBytes()+" data="+stats.getDataBytes()
                    +" cache="+stats.getCacheBytes()+" total="+(stats.getAppBytes()+stats.getDataBytes()));
                finish(Activity.RESULT_OK,result);
                return;
            }
            java.util.concurrent.atomic.AtomicReference<String> launch=new java.util.concurrent.atomic.AtomicReference<>(new String("21"));
            ForjaFolders.cancelLaunch(launch,"20");
            check("21".equals(launch.get()),"An old cancellation stopped a newer launch");
            ForjaFolders.cancelLaunch(launch,new String("21"));
            check(launch.get()==null,"WebView launch cancellation by value");
            runtimes(context);
            buttonArt(context);
            java.util.concurrent.atomic.AtomicReference<Throwable> panelFailure=new java.util.concurrent.atomic.AtomicReference<>();
            runOnMainSync(()->{
                try{PanelTest.run(context);}catch(Throwable failure){panelFailure.set(failure);}
            });
            if(panelFailure.get()!=null)throw new AssertionError(panelFailure.get());
            File root=Files.createTempDirectory(context.getCacheDir().toPath(),"block7-").toFile().getCanonicalFile();
            try{
                File rpg=new File(root,"rpg"),data=new File(rpg,"www/data");
                check(data.mkdirs(),"RPG metadata fixture");
                File system=new File(data,"System.json");
                Files.write(system.toPath(),"{\"nested\":{\"gameTitle\":\"Ignore\"},\"gameTitle\":\"Ação\"}".getBytes(StandardCharsets.UTF_8));
                Files.write(new File(rpg,"package.json").toPath(),"{\"version\":\"1.2\"}".getBytes(StandardCharsets.UTF_8));
                String[] info=RpgMetadata.read(rpg);
                check(Arrays.equals(info,new String[]{"Ação","1.2"}),"MV/MZ metadata "+Arrays.toString(info));
                Files.write(system.toPath(),"{\"gameTitle\":\"Example\"} invalid".getBytes(StandardCharsets.UTF_8));
                check(RpgMetadata.read(rpg)[0].isEmpty(),"Malformed title accepted");
                Files.write(system.toPath(),"{bad".getBytes(StandardCharsets.UTF_8));
                Files.write(new File(rpg,"Game.ini").toPath(),"[Game]\r\nTitle = Noite\r\n".getBytes(StandardCharsets.UTF_8));
                check("Noite".equals(RpgMetadata.read(rpg)[0]),"RPG INI fallback");
                File cover=new File(root,"cover-vn"),game=new File(cover,"game"),gui=new File(game,"gui");
                check(gui.mkdirs(),"VN cover directory");
                for(String name:new String[]{"script","options","gui"})
                    Files.write(new File(game,name+".rpy").toPath(),"# fixture".getBytes(StandardCharsets.UTF_8));
                File scene=new File(gui,"scene.png");
                try(InputStream stream=context.getAssets().open("android-presplash.png")){Files.copy(stream,scene.toPath());}
                check(LocalGameCover.find(cover,"vn").isEmpty(),"Scene mistaken for cover");
                check(scene.renameTo(new File(gui,"window_icon.png")),"Cover name");
                String preview=LocalGameCover.find(cover,"vn");
                check(preview.startsWith("data:image/webp;base64,")&&preview.length()<132000,"Local cover preview");
                libraryData109(context,root);
                rootMigration109(root);
                rootTransaction109(context,root);
                pcImportTargets109(context,root);
                translation(new File(root,"vn"),false);
                translation(new File(root,"rpgm"),true);
            }finally{remove(root);}
            diagnostics(context);
            vault106(context);
            new com.mxlfall.forja.RetroAndroid(this).run();
            result.putString("forja_block7","PASS");
            result.putString("coverage","Launch cancellation, orientation, presplash, runtime isolation, button bitmaps, RPG metadata, local cover preview, library inventory in five platforms; VN and RPGM ZIP import/export, tokens, draft pause/resume, manual editing, activation, history, diagnostics");
            finish(Activity.RESULT_OK,result);
        }catch(Throwable error){
            result.putString("forja_block7","FAIL");
            result.putString("stack",android.util.Log.getStackTraceString(error));
            finish(Activity.RESULT_CANCELED,result);
        }
    }
    static void buttonArt(Context context)throws Exception{
        Class<?> visual=Class.forName("com.mxlfall.forja.ForjaPanels",true,context.getClassLoader());
        java.lang.reflect.Method icons=visual.getDeclaredMethod("menuIcons",boolean.class);
        icons.setAccessible(true);
        for(boolean muted:new boolean[]{false,true}){
            String[] menu=(String[])icons.invoke(null,muted);
            check(menu.length==16,"Incomplete game menu");
            check(menu[11].equals(muted?"sound":"mute"),"Wrong audio icon next to settings");
            for(String key:menu){
                if(key.isEmpty())continue; // reserved, non-interactive grid positions
                int resource=context.getResources().getIdentifier("forja_ui_"+key,"drawable",context.getPackageName());
                check(resource!=0&&context.getDrawable(resource)!=null,"Missing game menu icon: "+key);
            }
        }
        // This package-private class only exists in the integrated RAPT library.
        Class<?> type=Class.forName("com.mxlfall.forja.ForjaButtonArt",true,context.getClassLoader());
        java.lang.reflect.Constructor<?> constructor=type.getDeclaredConstructor(Context.class);
        constructor.setAccessible(true);
        Object art=constructor.newInstance(context);
        java.lang.reflect.Method load=type.getDeclaredMethod("load",String.class);
        load.setAccessible(true);
        JSONObject aliases;
        try(ZipInputStream zip=new ZipInputStream(context.getAssets().open("forja-art/Forja_Botoes.zip"))){
            ZipEntry index=zip.getNextEntry();
            check(index!=null&&"migracao_v4.json".equals(index.getName()),"Missing button index");
            ByteArrayOutputStream bytes=new ByteArrayOutputStream();
            byte[] buffer=new byte[4096];int n;
            while((n=zip.read(buffer))!=-1)bytes.write(buffer,0,n);
            aliases=new JSONObject(bytes.toString("UTF-8"));
        }
        check(aliases.length()>=12,"Incomplete runtime button index");
        for(Iterator<String> keys=aliases.keys();keys.hasNext();){
            String old=keys.next(),path=aliases.getString(old);
            android.graphics.Bitmap image=(android.graphics.Bitmap)load.invoke(art,old);
            check(image!=null&&image.sameAs((android.graphics.Bitmap)load.invoke(art,path)),"Button mismatch: "+old);
        }
        check(load.invoke(art,"../03_comandos/ok.png")==null,"Unsafe icon path");
    }
    static void runtimes(Context c)throws Exception{
        try(java.io.InputStream input=c.getAssets().open("android-presplash.png")){
            android.graphics.Bitmap splash=android.graphics.BitmapFactory.decodeStream(input);
            check(splash!=null&&splash.getWidth()==960&&splash.getHeight()==540,"VN presplash");
            splash.recycle();
        }
        String[][] engines={
            {"org.renpy.android.PythonSDLActivity",":renpy8"},
            {"org.renpy.android.ForjaLegacyActivity",":renpy7"},
            {"com.mxlfall.forja.RpgModernActivity",":modern"},
            {"com.hatkid.mkxpz.MainActivity",":rgss"}
        };
        for(String[] engine:engines){
            ActivityInfo info=c.getPackageManager().getActivityInfo(new ComponentName(c.getPackageName(),engine[0]),0);
            check(info.screenOrientation==ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE,"Runtime orientation: "+engine[0]);
            check(!info.exported&&info.enabled&&info.processName.equals(c.getPackageName()+engine[1]),"Runtime missing or exposed: "+engine[0]);
        }
        Class.forName("com.mxlfall.forjaemulador.ForjaTranslationCenter",false,c.getClassLoader());
        Class.forName("com.google.mlkit.nl.translate.Translation",false,c.getClassLoader());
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
        for(String system:new String[]{"vn","rpgm","nes","snes","n64"}){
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

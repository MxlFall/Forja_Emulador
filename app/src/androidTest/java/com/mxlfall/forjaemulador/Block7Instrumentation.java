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
    static JSONObject readVaultBinding(GameVault106 vault)throws Exception{
        return GameVault106.read(new File(vault.conf,"identidade.json"));
    }
    static void rejects(Checked operation,String message)throws Exception{
        boolean rejected=false;
        try{operation.run();}catch(IOException expected){rejected=true;}
        check(rejected,message);
    }
    private static void vault106(android.content.Context context)throws Exception{
        File root=java.nio.file.Files.createTempDirectory(context.getCacheDir().toPath(),"vault-test").toFile().getCanonicalFile();
        try{
            File console=GameTree106.directory(root,"Console");
            String gameId="saf53:n64:content://test/game";
            String identity=GameTree106.key("106");
            GameVault106 vault=new GameVault106(context,console,"n64",gameId,identity,"Jogo Teste",()->false);
            check("Jogo Teste".equals(vault.home.getName()),"Readable identity folder");
            File old=new File(vault.home,"Saves/cart.sram");
            byte[] data={42,22,89,14};
            GameTree106.atomic(old,data);
            vault.restore();
            File saveFile=new File(vault.roots.get("cart"),"cart.sram");
            check(saveFile.isFile()&&Arrays.equals(data,Files.readAllBytes(saveFile.toPath())),"Legacy direct save migrated");
            check(old.isFile(),"Original remains unchanged");
            JSONObject summary=vault.backup();
            check("verified".equals(summary.getString("status"))&&summary.getInt("saves")>=1,"Real verified external backup");
            check(vault.index.isFile(),"Manifest persisted");
            byte[] newer={11,23,41};
            GameTree106.atomic(saveFile,newer);
            vault.backup();
            check(saveFile.delete()&&saveFile.getParentFile().delete(),"Remove disposable live fixture only");
            vault.restore();
            check(Arrays.equals(newer,Files.readAllBytes(saveFile.toPath())),"Restore from latest verified blob, never resurrect old originals");
            check(Arrays.equals(data,Files.readAllBytes(old.toPath())),"Legacy original preserved");
            GameVault106 renamed=new GameVault106(context,console,"n64",gameId,identity,"Novo título",()->false);
            check(vault.home.equals(renamed.home),"Display title cannot relocate existing game data");
            check(Arrays.equals(newer,Files.readAllBytes(new File(renamed.roots.get("cart"),"cart.sram").toPath())),"Save data preserved after rename");
            GameVault106 other=new GameVault106(context,console,"n64",gameId,GameTree106.key("modified"),"Jogo Teste",()->false);
            check(!vault.home.equals(other.home),"Same name different versions have independent folders");
            String persistentId="forja-"+UUID.randomUUID(),vnId="saf53:vn:content://test/persistent";
            String first=GameTree106.key("first"),second=GameTree106.key("second");
            GameVault106 original=new GameVault106(context,console,"vn",vnId,first,"Persistente",persistentId,true,()->false);
            // Populate data in original vault for preservation verification
            File origSaveDir=new File(original.roots.get("pc"),"RenPy8/Saves");
            origSaveDir.mkdirs();
            byte[] origSaveData={100,101,102};
            GameTree106.atomic(new File(origSaveDir,"original.save"),origSaveData);
            GameVault106 updated=new GameVault106(context,console,"vn",vnId,second,"Persistente",persistentId,true,()->false);
            check(original.home.equals(updated.home)&&updated.sha.equals(first)&&updated.currentSha.equals(second),"Persistent VN identity survives content update");
            check(Arrays.equals(origSaveData,Files.readAllBytes(new File(updated.roots.get("pc"),"RenPy8/Saves/original.save").toPath())),"Save data preserved after content update");
            String movedId="saf53:vn:content://test/moved";
            GameVault106 moved=new GameVault106(context,console,"vn",movedId,second,"Persistente",persistentId,true,()->false);
            check(moved.home.equals(original.home)&&moved.owner.equals(original.owner)&&moved.alias(vnId),"Persistent VN identity survives URI change");
            check(Arrays.equals(origSaveData,Files.readAllBytes(new File(moved.roots.get("pc"),"RenPy8/Saves/original.save").toPath())),"Save data preserved after URI change");
            rejects(()->new GameVault106(context,console,"vn",vnId,second,"Persistente","forja-outro",true,()->false),"Different persistent identity must not claim the same vault");
            // F-02: Legacy vault (created WITHOUT persistentId, pre-1.1.7) must be
            // matched and migrated when a new vault is created WITH persistentId,
            // even when the content hash changed.
            String legacyId="saf53:vn:content://test/legacy";
            String legacyHash=GameTree106.key("legacy-first"),updatedHash=GameTree106.key("legacy-second");
            String legacyPersistent="forja-"+UUID.randomUUID();
            GameVault106 legacyVault=new GameVault106(context,console,"vn",legacyId,legacyHash,"Legado",()->false);
            check(!readVaultBinding(legacyVault).has("persistentId"),"Legacy vault must start without persistentId");
            // Populate data in legacy vault before migration
            File legacySaveDir=new File(legacyVault.roots.get("pc"),"RenPy8/Saves");
            legacySaveDir.mkdirs();
            byte[] legacySaveData={10,20,30};
            GameTree106.atomic(new File(legacySaveDir,"legacy.save"),legacySaveData);
            GameVault106 migrated=new GameVault106(context,console,"vn",legacyId,updatedHash,"Legado",legacyPersistent,true,()->false);
            check(migrated.home.equals(legacyVault.home),"Legacy vault must be reused after content hash change, not duplicated");
            check(readVaultBinding(migrated).optString("persistentId","").equals(legacyPersistent),"Legacy vault must be migrated with persistentId");
            check(Arrays.equals(legacySaveData,Files.readAllBytes(new File(migrated.roots.get("pc"),"RenPy8/Saves/legacy.save").toPath())),"Legacy save data preserved after migration");
            // F-02: Data preservation across identity changes. Create a vault with
            // persistentId, populate saves/slots/controls/translations/covers,
            // backup, then recreate with a DIFFERENT gameId but SAME persistentId.
            // All data must remain accessible in the same vault home.
            String dataId="saf53:vn:content://test/data-original";
            String dataPersistent="forja-"+UUID.randomUUID();
            String dataHash=GameTree106.key("data-first");
            GameVault106 dataVault=new GameVault106(context,console,"vn",dataId,dataHash,"Dados",dataPersistent,true,()->false);
            // Populate saves
            File saveDir=new File(dataVault.roots.get("pc"),"RenPy8/Saves");
            saveDir.mkdirs();
            byte[] saveData={1,2,3,4,5};
            GameTree106.atomic(new File(saveDir,"slot1.save"),saveData);
            // Populate slots
            File slotDir=new File(dataVault.roots.get("pc"),"RenPy8/Slots");
            slotDir.mkdirs();
            GameTree106.atomic(new File(slotDir,"slot-1.state"),new byte[]{9,8,7});
            // Populate controls
            File ctrlDir=new File(dataVault.home,"Controles");
            ctrlDir.mkdirs();
            GameTree106.atomic(new File(ctrlDir,"forja-controles.json"),"{\"test\":true}".getBytes());
            // Populate translations
            File transDir=new File(dataVault.home,"Traduções");
            transDir.mkdirs();
            GameTree106.atomic(new File(transDir,"translation.json"),"{\"pt\":\"olá\"}".getBytes());
            // Populate covers
            File coverDir=new File(dataVault.home,"Capas");
            coverDir.mkdirs();
            GameTree106.atomic(new File(coverDir,"capa_1x1.png"),new byte[]{(byte)137,80,78,71});
            dataVault.backup();
            // Re-create with DIFFERENT gameId but SAME persistentId (simulates
            // game removed from library and re-registered with new URI)
            String reregisteredId="saf53:vn:content://test/data-reregistered";
            GameVault106 reregistered=new GameVault106(context,console,"vn",reregisteredId,dataHash,"Dados",dataPersistent,true,()->false);
            check(reregistered.home.equals(dataVault.home),"Re-registered game must reuse same vault (no duplicate)");
            // Verify all data is preserved and accessible
            check(new File(reregistered.roots.get("pc"),"RenPy8/Saves/slot1.save").isFile(),"Save preserved after re-registration");
            check(new File(reregistered.roots.get("pc"),"RenPy8/Slots/slot-1.state").isFile(),"Slot preserved after re-registration");
            check(new File(reregistered.home,"Controles/forja-controles.json").isFile(),"Controls preserved after re-registration");
            check(new File(reregistered.home,"Traduções/translation.json").isFile(),"Translations preserved after re-registration");
            check(new File(reregistered.home,"Capas/capa_1x1.png").isFile(),"Cover preserved after re-registration");
            // Verify data content is intact
            check(Arrays.equals(saveData,Files.readAllBytes(new File(reregistered.roots.get("pc"),"RenPy8/Saves/slot1.save").toPath())),"Save content intact");
            // F-02: Duplicate prevention — two DIFFERENT persistentIds must NOT
            // claim the same vault even with same content hash.
            String otherPersistent="forja-"+UUID.randomUUID();
            rejects(()->new GameVault106(context,console,"vn",dataId,dataHash,"Dados",otherPersistent,true,()->false),"Different persistentId must not claim existing vault");
            // F-02: Configurações (Confs) e capturas de tela preservation.
            // Add settings and screenshots to the vault, then verify they survive
            // identity changes with content integrity checks.
            File confDir=new File(dataVault.home,"Confs");
            confDir.mkdirs();
            byte[] confData="{\"setting\":\"value\"}".getBytes();
            GameTree106.atomic(new File(confDir,"config.json"),confData);
            File captureDir=new File(dataVault.home,"- Capturas de Tela");
            captureDir.mkdirs();
            byte[] captureData={(byte)137,80,78,71,13,10,26,10};
            GameTree106.atomic(new File(captureDir,"jogo - captura001.png"),captureData);
            // Re-create WITHOUT providing persistentId — the constructor must
            // automatically recover it from the existing vault's identidade.json
            // by matching content hash. This simulates the REAL library flow
            // where the native side recovers identity without JS providing it.
            String autoId="saf53:vn:content://test/data-auto";
            GameVault106 autoRecovered=new GameVault106(context,console,"vn",autoId,dataHash,"Dados",()->false);
            check(autoRecovered.home.equals(dataVault.home),"Auto-recovery must reuse same vault by content hash");
            check(readVaultBinding(autoRecovered).optString("persistentId","").equals(dataPersistent),"PersistentId must be auto-recovered from identidade.json");
            // Verify content integrity of ALL preserved files (not just existence)
            check(Arrays.equals(saveData,Files.readAllBytes(new File(autoRecovered.roots.get("pc"),"RenPy8/Saves/slot1.save").toPath())),"Save content intact after auto-recovery");
            check(Arrays.equals(new byte[]{9,8,7},Files.readAllBytes(new File(autoRecovered.roots.get("pc"),"RenPy8/Slots/slot-1.state").toPath())),"Slot content intact");
            check(Arrays.equals("{\"test\":true}".getBytes(),Files.readAllBytes(new File(autoRecovered.home,"Controles/forja-controles.json").toPath())),"Controls content intact");
            check(Arrays.equals("{\"pt\":\"olá\"}".getBytes(),Files.readAllBytes(new File(autoRecovered.home,"Traduções/translation.json").toPath())),"Translations content intact");
            check(Arrays.equals(new byte[]{(byte)137,80,78,71},Files.readAllBytes(new File(autoRecovered.home,"Capas/capa_1x1.png").toPath())),"Cover content intact");
            check(Arrays.equals(confData,Files.readAllBytes(new File(autoRecovered.home,"Confs/config.json").toPath())),"Settings content intact");
            check(Arrays.equals(captureData,Files.readAllBytes(new File(autoRecovered.home,"- Capturas de Tela/jogo - captura001.png").toPath())),"Screenshot content intact");
            // F-02: Data preservation after RENAME (display name change only).
            GameVault106 renamedVault=new GameVault106(context,console,"vn",dataId,dataHash,"Nome Renomeado",dataPersistent,true,()->false);
            check(renamedVault.home.equals(dataVault.home),"Rename must not relocate vault");
            check(Arrays.equals(saveData,Files.readAllBytes(new File(renamedVault.roots.get("pc"),"RenPy8/Saves/slot1.save").toPath())),"Save intact after rename");
            // F-02: Data preservation after UPDATE (content hash changed, same persistentId).
            String updatedDataHash=GameTree106.key("data-updated");
            GameVault106 updatedVault=new GameVault106(context,console,"vn",dataId,updatedDataHash,"Dados",dataPersistent,true,()->false);
            check(updatedVault.home.equals(dataVault.home),"Update must not relocate vault");
            check(updatedVault.currentSha.equals(updatedDataHash),"Current SHA must reflect updated content");
            check(Arrays.equals(saveData,Files.readAllBytes(new File(updatedVault.roots.get("pc"),"RenPy8/Saves/slot1.save").toPath())),"Save intact after update");
            check(!ScanRules.isHidden(".Forja")&&!ScanRules.isHidden(".FORJA")&&ScanRules.isHidden(".cache"),"General scan includes hidden Forja root only");
            for(String sys:new String[]{"vn","rpgm","nes","snes","n64","gb","gbc","gba"}){
                String id="saf53:"+sys+":content://test/"+UUID.randomUUID();
                String hash=GameTree106.key(id);
                GameVault106 v=new GameVault106(context,console,sys,id,hash,"Fixture "+sys,()->false);
                String scope=ScanRules.isCartridgeSystem(sys)?"cart":"pc";
                File direct=v.roots.get(scope);
                String kind=sys.equals("vn")?"RenPy":sys.equals("rpgm")?"RPG Maker":"Retro";
                check(ForjaDiagnostics116.directData110(direct,kind),"Runtime path validated "+sys);
                if(sys.equals("vn")){
                    File path=VnLaunchSource.within(direct,"RenPy8/Saves");
                    check(ForjaDiagnostics116.directVn110(path,"RenPy8","Saves"),"VN external path accepted");
                    check(!ForjaDiagnostics116.directVn110(path,"RenPy7","Saves"),"VN engine mismatch rejected");
                }
                ForjaDiagnostics116.begin(context,sys,"Fixture");
                ForjaDiagnostics116.record(context,sys,"Startup");
            }

        }finally{
            ZipExtraction.remove(root);
        }
    }

    private boolean storageOnly;
    private String reinstall112;
    private static void libraryData109(Context context,File root)throws Exception{
        for(String sys:new String[]{"vn","rpgm","nes","snes","n64","gb","gbc","gba"}){
            File console=GameTree106.directory(root,"inventory-"+sys);
            String identity=GameTree106.key("inventory-"+sys);
            GameVault106 vault=new GameVault106(context,console,sys,"saf53:"+sys+":content://test/inventory",identity,()->false);
            LibraryData109.Result empty=LibraryData109.inspect(vault.home,sys,identity,()->false);
            check(empty.candidates==0&&empty.covers==0,"Fresh library data "+sys);
            File cover=new File(vault.covers,"capa_3x4.png");
            try(InputStream stream=context.getAssets().open("android-presplash.png")){Files.copy(stream,cover.toPath());}
            check(!LocalGameCover.thumbnail(cover).isEmpty(),"Personal cover "+sys);
            boolean retro=ScanRules.isCartridgeSystem(sys);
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
        reinstall112=arguments==null?null:arguments.getString("reinstall112");
        storageOnly=arguments!=null&&"true".equals(arguments.getString("storageOnly"));
        start();
    }
    @Override public void onStart(){
        Bundle result=new Bundle();
        try{
            Context context=getTargetContext();
            if("seed".equals(reinstall112)||"verify".equals(reinstall112)||"upgrade".equals(reinstall112)){
                Reinstall112.run(context,"seed".equals(reinstall112),"upgrade".equals(reinstall112));
                result.putString("forja_reinstall","PASS");
                finish(Activity.RESULT_OK,result);
                return;
            }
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
                File originals=new File(root,"Capas");
                check(originals.mkdir(),"Original cover folder");
                LocalGameCover.storeOriginal(originals,preview.substring(preview.indexOf(',')+1));
                File original=new File(originals,"forja-original.webp");
                check(!LocalGameCover.thumbnail(original).isEmpty(),"Saved preview");
                byte[] previous=Files.readAllBytes(original.toPath());
                LocalGameCover.storeOriginal(originals,"");
                check(Arrays.equals(previous,Files.readAllBytes(original.toPath())),"Never replace existing artwork");
                check(new File(gui,"window_icon.png").renameTo(new File(gui,"Main_Menu.PNG")),"Menu name");
                check(!LocalGameCover.find(cover,"vn").isEmpty(),"VN menu background");
                File mv=new File(rpg,"www"),images=new File(mv,"img/Titles1");
                check(images.mkdirs()&&new File(mv,"js").mkdir(),"RPG MV directories");
                Files.write(new File(mv,"index.html").toPath(),new byte[]{1});
                Files.write(new File(mv,"js/rpg_core.js").toPath(),new byte[]{1});
                File lower=new File(data,"system.json");
                check(system.renameTo(lower),"Mixed case system file");
                Files.write(lower.toPath(),"\ufeff{\"gameTitle\":\"Coração\",\"title1Name\":\"Floresta\"}".getBytes(StandardCharsets.UTF_8));
                Files.copy(new File(gui,"Main_Menu.PNG").toPath(),new File(images,"floresta.png").toPath());
                check("Coração".equals(RpgMetadata.read(rpg)[0])&&!LocalGameCover.find(rpg,"rpgm").isEmpty(),"MV title and selected image");
                Files.write(lower.toPath(),"{\"title1Name\":\"../../../other\"}".getBytes(StandardCharsets.UTF_8));
                check(LocalGameCover.find(rpg,"rpgm").isEmpty(),"Unsafe title path");
                File cart=new File(root,"Teste.gba");
                Files.write(cart.toPath(),new byte[]{1});
                Files.copy(original.toPath(),new File(originals,"teste.WEBP").toPath());
                check(!ConsoleArt109.adjacent(cart,"gba").isEmpty(),"GBA local mixed-case artwork");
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
        for(String system:new String[]{"vn","rpgm","nes","snes","n64","gb","gbc","gba"}){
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

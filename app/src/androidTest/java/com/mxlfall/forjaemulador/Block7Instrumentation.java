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
        try{
            File console=GameTree106.directory(root,"Console");
            String gameId="saf53:n64:content://test/game";
            String identity=GameTree106.key("106");
            GameVault106 vault=new GameVault106(context,console,"n64",gameId,identity,"Jogo Teste",()->false);
            check("Jogo Teste".equals(vault.home.getName()),"Readable identity folder");
            JSONObject catalog=new GameMetadata156().lookup(context.getAssets(),"n64","00e594fa64da61c2ad3138a31a22b9854bb3fafa");
            check(catalog!=null&&catalog.getInt("players")==4,"Exact N64 catalogue entry");
            check(GameMetadata156.read(vault)==null,"Reading metadata creates no document");
            JSONObject tags=new JSONObject().put("year",1999).put("players",2)
                .put("genres",new org.json.JSONArray().put("Ação").put("RPG"))
                .put("developers",new org.json.JSONArray().put("A").put("B"));
            GameMetadata156.save(vault,tags);
            boolean rejected156=false;
            try{GameMetadata156.save(vault,new JSONObject(tags.toString()).put("players",5));}
            catch(java.io.IOException invalid){rejected156=true;}
            check(rejected156&&GameMetadata156.restore(vault,new JSONObject().put("catalogue156",catalog)).getInt("year")==1999,
                "Invalid input and automatic matches cannot overwrite manual edits");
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
            check(GameMetadata156.read(renamed).getJSONArray("genres").length()==2&&
                GameMetadata156.read(renamed).getJSONArray("developers").length()==2,"Portable tags after a new binding");
            check(vault.home.equals(renamed.home),"Display title cannot relocate existing game data");
            GameVault106 other=new GameVault106(context,console,"n64",gameId,GameTree106.key("modified"),"Jogo Teste",()->false);
            check(!vault.home.equals(other.home),"Same name different versions have independent folders");
            // A previously established 1.1.16 vault still opens in place.
            File legacyIdentity=new File(vault.conf,"identidade.json");
            File legacyRoot=new File(vault.home,"Saves/Retro");
            Files.move(vault.identity153.toPath(),legacyIdentity.toPath());
            Files.move(vault.roots.get("cart").toPath(),legacyRoot.toPath());
            GameVault106 prior153=new GameVault106(context,console,"n64",gameId,identity,"Jogo Teste",()->false);
            check(prior153.roots.get("cart").equals(legacyRoot)&&
                Arrays.equals(newer,Files.readAllBytes(new File(legacyRoot,"cart.sram").toPath())),"Legacy engine storage retained");
            check(prior153.restoreForLaunch113()==null,"Launch with prior layout");
            String controlOldId="saf53:n64:content://test/control-old",controlNewId="saf53:n64:content://test/control-new";
            String controlHash=GameTree106.key("control-identity");
            GameVault106 controlOriginal=new GameVault106(context,console,"n64",controlOldId,controlHash,"Controles",()->false);
            String oldScope=UUID.nameUUIDFromBytes(("n64\n"+controlOldId).getBytes(StandardCharsets.UTF_8)).toString();
            String newScope=UUID.nameUUIDFromBytes(("n64\n"+controlNewId).getBytes(StandardCharsets.UTF_8)).toString();
            String oldPreferences="forja-touch-v1-"+oldScope,newPreferences="forja-touch-v1-"+newScope;
            context.getSharedPreferences(oldPreferences,Context.MODE_PRIVATE).edit().putString("fixture","preservado").commit();
            GameVault106 controlMoved=new GameVault106(context,console,"n64",controlNewId,controlHash,"Controles",null,false,()->false);
            controlMoved.restore();
            check("preservado".equals(context.getSharedPreferences(newPreferences,Context.MODE_PRIVATE).getString("fixture","")),"Cartridge controls follow a new identity");
            check("preservado".equals(context.getSharedPreferences(oldPreferences,Context.MODE_PRIVATE).getString("fixture","")),"Cartridge control alias is preserved");
            context.getSharedPreferences(newPreferences,Context.MODE_PRIVATE).edit().putString("fixture","conflito").commit();
            rejects(()->controlMoved.restore(),"Conflicting cartridge controls must not be overwritten");
            check("conflito".equals(context.getSharedPreferences(newPreferences,Context.MODE_PRIVATE).getString("fixture","")),"Conflicting destination remains unchanged");
            check("preservado".equals(context.getSharedPreferences(oldPreferences,Context.MODE_PRIVATE).getString("fixture","")),"Conflicting source remains unchanged");
            context.getSharedPreferences(oldPreferences,Context.MODE_PRIVATE).edit().clear().commit();
            context.getSharedPreferences(newPreferences,Context.MODE_PRIVATE).edit().clear().commit();
            String persistentId="forja-"+UUID.randomUUID(),vnId="saf53:vn:content://test/persistent";
            String first=GameTree106.key("first"),second=GameTree106.key("second");
            GameVault106 original=new GameVault106(context,console,"vn",vnId,first,"Persistente",persistentId,true,()->false);
            GameVault106 updated=new GameVault106(context,console,"vn",vnId,second,"Persistente",persistentId,true,()->false);
            check(original.home.equals(updated.home)&&updated.sha.equals(first)&&updated.currentSha.equals(second),"Persistent VN identity survives content update");
            String movedId="saf53:vn:content://test/moved";
            GameVault106 moved=new GameVault106(context,console,"vn",movedId,second,"Persistente",persistentId,true,()->false);
            check(moved.home.equals(original.home)&&moved.owner.equals(original.owner)&&moved.alias(vnId),"Persistent VN identity survives URI change");
            rejects(()->new GameVault106(context,console,"vn",vnId,second,"Persistente","forja-outro",true,()->false),"Different persistent identity must not claim the same vault");
            String duplicateId="saf53:vn:content://test/duplicate";
            GameVault106 duplicate=new GameVault106(context,console,"vn",duplicateId,second,"Duplicate","forja-duplicate",true,()->false);
            JSONObject duplicateIdentity=GameVault106.read(duplicate.identity153);
            duplicateIdentity.put("persistentId",persistentId);
            GameVault106.write(duplicate.identity153,duplicateIdentity);
            rejects(()->new GameVault106(context,console,"vn",duplicateId,second,"Duplicate",persistentId,true,()->false),"Duplicate persistent identity must be ambiguous");
            String legacyId="saf53:vn:content://test/legacy",legacyHash=GameTree106.key("legacy");
            GameVault106 legacy=new GameVault106(context,console,"vn",legacyId,legacyHash,"Legacy",()->false);
            String legacyCloneId="saf53:vn:content://test/legacy-clone";
            rejects(()->new GameVault106(context,console,"vn",legacyCloneId,legacyHash,"Legacy clone","forja-legacy-clone",true,()->false),"Legacy content-only clone must not be claimed");
            GameVault106 legacyUpdated=new GameVault106(context,console,"vn",legacyId,GameTree106.key("legacy-updated"),"Legacy","forja-legacy",true,()->false);
            check(legacyUpdated.home.equals(legacy.home),"Legacy location must survive a content update");
            for(String system:new String[]{"vn","rpgm","gba"}){
                StringBuilder longPath=new StringBuilder();
                for(int i=0;i<40;i++)longPath.append("long%20folder%2F");
                String longId="saf53:"+system+":content://com.android.externalstorage.documents/document/primary%3ADocuments%2F.Forja%2F"+longPath+"game";
                String hash=GameTree106.key(longId);
                check(longId.length()>256&&GameVault106.validPersistent(longId,system),"Long legacy URI is a valid identity");
                GameVault106 longVault=new GameVault106(context,console,system,longId,hash,"Long "+system,()->false);
                check(longVault.persistentId.equals(longId)&&longVault.home.isDirectory(),"Long URI does not block vault");
            }
            check(!GameVault106.validPersistent("forja-"+String.format("%0300d",0),"vn"),"Generated IDs remain bounded");
            rejects(()->new GameVault106(context,console,"vn","saf53:vn:content://test/"+"x".repeat(8193),
                GameTree106.key("oversize"),"Invalid","forja-bounded",true,()->false),"Explicit persistent ID must not bypass URI bound");
            check(!ScanRules.isHidden(".Forja")&&!ScanRules.isHidden(".FORJA")&&ScanRules.isHidden(".cache"),"General scan includes hidden Forja root only");
            for(String sys:new String[]{"vn","rpgm","nes","snes","n64","gb","gbc","gba","ps1"}){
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

    private static void storageRecovery121(Context context)throws Exception{
        File volume=Files.createTempDirectory(context.getCacheDir().toPath(),"storage-recovery").toFile().getCanonicalFile();
        try{
            File docs=GameTree106.directory(volume,"Documents");
            File legacy=GameTree106.directory(docs,"Forja");
            File old=GameTree106.directory(legacy,"Game");
            File hidden=LocalGameDiscovery121.documentsLibrary111(volume,true);
            check(LocalGameDiscovery121.defaultLibraries(volume).equals(Collections.singletonList(hidden)),"Only hidden managed root");
            JSONObject row=new JSONObject().put("id","vn").put("brand","PC").put("folder","Visual Novel");
            check(ForjaFolders.readPersistentBindingsAt121(hidden,row).isEmpty()&&!new File(hidden,"PC").exists(),"Missing save data is a read-only lookup");
            File pc=GameTree106.directory(hidden,"PC");
            File console=GameTree106.directory(pc,"Visual Novel");
            File data=GameTree106.directory(console,GameTree106.DATA);
            File home=GameTree106.directory(data,"Test");
            File conf=GameTree106.directory(home,"Confs");
            GameVault106.write(new File(conf,"identidade.json"),new JSONObject().put("system","vn").put("owner","saf53:vn:content://test/game").put("persistentId","forja-test"));
            check(ForjaFolders.readPersistentBindingsAt121(hidden,row).size()==1,"Existing identity readable");
            JSONObject bad=new JSONObject().put("id","rpgm").put("brand","PC").put("folder","RPG Maker");
            GameTree106.atomic(new File(pc,"RPG Maker"),new byte[]{1});
            rejects(()->ForjaFolders.readPersistentBindingsAt121(hidden,bad),"Occupied save folder is not overwritten");
            check(new File(pc,"RPG Maker").isFile(),"Data folder conflict preserved");
            String authority="com.android.externalstorage.documents";
            android.net.Uri oldTree=android.provider.DocumentsContract.buildTreeDocumentUri(authority,"primary:Documents/Forja");
            android.net.Uri oldDocument=android.provider.DocumentsContract.buildDocumentUriUsingTree(oldTree,"primary:Documents/Forja/Game");
            Map<String,File> roots=Collections.singletonMap("primary",volume);
            check(ForjaFolders.resolveLocal121(oldDocument,roots).equals(old),"Existing game reference can be read with independent filesystem permission");
            android.net.Uri direct=android.provider.DocumentsContract.buildDocumentUri(authority,"primary:Documents/Forja/Game");
            JSONObject bound=new JSONObject().put("owner","saf53:vn:"+oldDocument);
            check(GameVault106.identityLocation106(bound,"saf53:vn:"+direct,""),"Reauthorization keeps the same PC document identity");
            check(!GameVault106.identityLocation106(bound,"saf53:vn:"+android.provider.DocumentsContract.buildDocumentUri(authority,"primary:Documents/.Forja/Game"),""),"Different location does not claim a vault");
            android.net.Uri outside=android.provider.DocumentsContract.buildDocumentUriUsingTree(oldTree,"primary:Documents/.Forja");
            boolean denied=false;
            try{ForjaFolders.resolveLocal121(outside,roots);}catch(SecurityException expected){denied=true;}
            check(denied,"Tree URI cannot escape its document boundary");
            check(legacy.isDirectory()&&old.isDirectory(),"Legacy source untouched");
        }finally{ZipExtraction.remove(volume);}
    }
    // Exercise the common initialization used by VN, RPG Maker, Retro and
    // PSP with a genuinely empty, mounted .Forja and then reopen each vault.
    private static void firstLaunchStorage150(Context context)throws Exception{
        File area=Files.createTempDirectory(context.getCacheDir().toPath(),"first-launch-storage").toFile().getCanonicalFile();
        File volume=GameTree106.directory(area,"volume"),priv=GameTree106.directory(area,"private");
        String prefix="forja-first-launch-"+UUID.randomUUID()+"-";
        Set<String> touched=new HashSet<>();
        Context sandbox=new android.content.ContextWrapper(context){
            @Override public File getFilesDir(){return priv;}
            @Override public android.content.SharedPreferences getSharedPreferences(String name,int mode){
                String isolated=prefix+name;touched.add(isolated);return context.getSharedPreferences(isolated,mode);
            }
        };
        try{
            File docs=GameTree106.directory(volume,"Documents");
            Map<String,File> volumes=Collections.singletonMap("primary",volume);
            File root=LocalGameDiscovery121.dataLibrary139(volumes,"primary:Documents/.Forja",true,true);
            check(root.equals(new File(docs,".Forja"))&&root.isDirectory(),"First launch creates selected .Forja");
            String[][] platforms={{"vn","PC","Visual Novel"},{"rpgm","PC","RPG Maker"},{"nes","Nintendo","NES"},
                {"snes","Nintendo","SNES"},{"n64","Nintendo","Nintendo 64"},{"gb","Nintendo","Game Boy"},
                {"gbc","Nintendo","Game Boy Color"},{"gba","Nintendo","Game Boy Advance"},
                {"ps1","Sony","PlayStation"},{"psp","Sony","PlayStation Portable"}};
            for(String[] platform:platforms){
                String sys=platform[0];
                File brand=LocalGameDiscovery121.ensureDirectory139(root,platform[1]);
                File console=LocalGameDiscovery121.ensureDirectory139(brand,platform[2]);
                check(!new File(console,GameTree106.DATA).exists(),"Truly new game "+sys);
                String id="saf53:"+sys+":content://fixture/first-launch/"+sys,hash=GameTree106.key(id);
                String persistent=ScanRules.isPcSystem(sys)?"forja-"+UUID.randomUUID():null;
                try{
                    new GameVault106(sandbox,console,root,sys,id,hash,"First "+sys,persistent,false,true,()->false);
                    throw new AssertionError("Lookup bound an unopened game "+sys);
                }catch(GameVault106.Unopened expected){}
                check(!new File(console,GameTree106.DATA).exists(),"Read-only lookup before launch "+sys);
                GameVault106 first=new GameVault106(sandbox,console,root,sys,id,hash,"First "+sys,persistent,false,()->false);
                first.restoreForLaunch113();
                File nativeRoot=first.prepareEngineStorage139();
                for(String sub:new String[]{"Capas","Saves","Slots"})
                    check(new File(first.home,sub).isDirectory(),"First launch creates "+sub+" "+sys);
                check(new File(first.home,"identidade.json").isFile(),"Independent identity "+sys);
                for(String folder:new String[]{"Saves","Slots"}){
                    File[] nested=new File(first.home,folder).listFiles(File::isDirectory);
                    check(nested!=null&&nested.length==0,"Flat game folder "+sys+" "+folder);
                }
                android.content.SharedPreferences touch=ExternalControlPrefs147.openAt(sandbox,first.controlsDir147(),"forja-touch-v1-"+hash);
                first.snapshotFile(new JSONObject().put("configuration",new JSONObject().put("preferences",new JSONObject())));
                first.backup();
                for(String sub:new String[]{"Confs","Controles","Traduções"})
                    check(!new File(first.home,sub).exists(),"No unused "+sub+" "+sys);
                check(touch.edit().putInt("x",42).commit()&&new File(first.home,"Controles/Ativos/touch.json").isFile(),"First control change "+sys);
                JSONObject custom=new JSONObject().put("configuration",new JSONObject().put("mappings",new JSONObject().put("A","B")));
                GameVault106.write(first.snapshotFile(custom),custom);
                check(first.snapshotFile(null).equals(new File(first.home,"Confs/automatico.json")),"First custom configuration "+sys);
                if(ScanRules.isPcSystem(sys)){
                    check(first.prepareText147().equals(new File(first.home,"Traduções/Ativas"))&&first.roots.get("text").isDirectory(),"First translation action "+sys);
                }
                check(nativeRoot.isDirectory()&&LocalGameDiscovery121.within(root,nativeRoot),"Shared native path "+sys);
                String relative="psp".equals(sys)?"MemoryStick/PSP/SAVEDATA/FORJA_TEST":sys.equals("vn")?"RenPy8/Saves":sys.equals("rpgm")?"Saves":"";
                File saveParent=relative.isEmpty()?nativeRoot:VnLaunchSource.within(nativeRoot,relative);
                check(saveParent.isDirectory()||saveParent.mkdirs(),"First save parent "+sys);
                File save=new File(saveParent,"fixture.save");
                byte[] payload=("preserved-"+sys).getBytes(StandardCharsets.UTF_8);
                GameTree106.atomic(save,payload);
                GameVault106 reopened=new GameVault106(sandbox,console,root,sys,id,hash,"First "+sys,persistent,false,true,()->false);
                reopened.restoreForLaunch113();
                check(first.home.equals(reopened.home)&&nativeRoot.equals(reopened.prepareEngineStorage139()),"Reopen exact vault "+sys);
                check(Arrays.equals(payload,Files.readAllBytes(save.toPath())),"Reopen keeps prior save "+sys);
                File[] homes=new File(console,GameTree106.DATA).listFiles(File::isDirectory);
                check(homes!=null&&homes.length==1,"No duplicate game vault "+sys);
            }
        }finally{
            for(String name:touched)context.deleteSharedPreferences(name);
            ZipExtraction.remove(area);
        }
    }
    private static void restoreConflicts109(Context context)throws Exception{
        File root=Files.createTempDirectory(context.getCacheDir().toPath(),"restore-conflict").toFile().getCanonicalFile();
        String id="saf53:n64:content://test/restore-conflict";
        String scope=UUID.nameUUIDFromBytes(("n64\n"+id).getBytes(StandardCharsets.UTF_8)).toString();
        String touch="forja-touch-v1-"+scope,pad="forja-pad-v1-"+scope;
        try{
            File console=GameTree106.directory(root,"Console");
            GameVault106 vault=new GameVault106(context,console,"n64",id,GameTree106.key("restore-conflict"),"Restore Conflict",()->false);
            File save=new File(vault.roots.get("cart"),"cart.sram");
            check(save.getParentFile().isDirectory()||save.getParentFile().mkdirs(),"Restore fixture directory");
            byte[] backup={1,2,3},local={9,8,7};
            GameTree106.atomic(save,backup);
            check(context.getSharedPreferences(touch,Context.MODE_PRIVATE).edit().putString("fixture","backup").commit(),"Preference fixture");
            vault.backup();
            GameTree106.atomic(save,local);
            rejects(()->vault.restore(),"Occupied destination must conflict");
            check(Arrays.equals(local,Files.readAllBytes(save.toPath())),"Occupied destination overwritten");
            check(vault.restoreConflicts109().getJSONArray("conflicts").length()==1,"File conflict not registered");
            GameTree106.atomic(save,backup);
            check(context.getSharedPreferences(touch,Context.MODE_PRIVATE).edit().putString("fixture","local").commit(),"Preference conflict fixture");
            rejects(()->vault.restore(),"Preference conflict must be rejected");
            check("local".equals(context.getSharedPreferences(touch,Context.MODE_PRIVATE).getString("fixture","")),"Preference overwritten");
            check(vault.restoreConflicts109().getJSONArray("conflicts").length()==2,"Preference conflict not registered");
            check(Files.deleteIfExists(save.toPath()),"Remove restore fixture save");
            rejects(()->vault.restore(),"Conflict must abort before file publication");
            check(!save.exists(),"Partial restore published a file");
            check("local".equals(context.getSharedPreferences(touch,Context.MODE_PRIVATE).getString("fixture","")),"Preference changed during rollback");
            GameTree106.atomic(save,backup);
            check(context.getSharedPreferences(touch,Context.MODE_PRIVATE).edit().putString("fixture","backup").commit(),"Restore identical fixture");
            vault.restore();
            check(Arrays.equals(backup,Files.readAllBytes(save.toPath())),"Identical restore changed data");
            check(Files.deleteIfExists(save.toPath()),"Remove empty restore fixture");
            check(context.getSharedPreferences(touch,Context.MODE_PRIVATE).edit().clear().commit(),"Clear preference fixture");
            vault.restore();
            check(Arrays.equals(backup,Files.readAllBytes(save.toPath())),"Empty destination not restored");
            check("backup".equals(context.getSharedPreferences(touch,Context.MODE_PRIVATE).getString("fixture","")),"Empty preferences not restored");
            check(vault.restoreConflicts109().getJSONArray("conflicts").length()==2,"Conflict journal was not preserved");
            byte[] newer={4,5,6};
            GameTree106.atomic(save,newer);
            check(context.getSharedPreferences(touch,Context.MODE_PRIVATE).edit().putString("fixture","newer").commit(),"New generation fixture");
            vault.backup();
            GameTree106.atomic(save,backup);
            check(context.getSharedPreferences(touch,Context.MODE_PRIVATE).edit().putString("fixture","backup").commit(),"Previous generation destination");
            vault.restore();
            check(Arrays.equals(backup,Files.readAllBytes(save.toPath())),"Compatible previous generation not selected");
            check(vault.restoreConflicts109().getJSONArray("conflicts").length()==2,"Speculative conflict was registered");
            check(new File(vault.conf,"anterior.json").delete(),"Remove previous generation fixture");
            GameTree106.atomic(save,local);
            check(context.getSharedPreferences(touch,Context.MODE_PRIVATE).edit().putString("fixture","local").commit(),"Uncompatible generation destination");
            rejects(()->vault.restore(),"Incompatible generations must preserve destination");
            check(Arrays.equals(local,Files.readAllBytes(save.toPath())),"Incompatible generation overwritten destination");
            check(vault.restoreConflicts109().getJSONArray("conflicts").length()==3,"Generation conflict not registered");
        }finally{
            context.deleteSharedPreferences(touch);context.deleteSharedPreferences(pad);ZipExtraction.remove(root);
        }
    }

    private static JSONObject indexedFile123(GameVault106 vault,String scope,String path)throws Exception{
        JSONArray files=GameVault106.read(vault.index).optJSONArray("files");
        if(files!=null)for(int i=0;i<files.length();i++){
            JSONObject row=files.getJSONObject(i);
            if(scope.equals(row.optString("scope"))&&path.equals(row.optString("path")))return row;
        }
        return new JSONObject();
    }
    private static void looseTranslation126(Context context)throws Exception{
        File area=Files.createTempDirectory(context.getCacheDir().toPath(),"loose-translation").toFile().getCanonicalFile();
        File root=GameTree106.directory(area,".Forja"),privateFiles=GameTree106.directory(area,"private");
        String prefix="forja-text-fixture-"+UUID.randomUUID()+"-";
        Set<String> touched=new HashSet<>();
        Context sandbox=new android.content.ContextWrapper(context){
            @Override public File getFilesDir(){return privateFiles;}
            @Override public android.content.SharedPreferences getSharedPreferences(String name,int mode){
                String isolated=prefix+name;touched.add(isolated);return context.getSharedPreferences(isolated,mode);
            }
        };
        try{
            for(String sys:new String[]{"vn","rpgm"}){
                boolean rpg=sys.equals("rpgm");
                File console=GameTree106.directory(root,sys);
                String uri="content://fixture/loose/"+sys,id="saf53:"+sys+":"+uri,hash=GameTree106.key(id);
                GameVault106 v=new GameVault106(sandbox,console,root,sys,id,hash,"Copied",null,false,()->false);
                String token=rpg?"\\V[1]":"[hero]",source="Hello "+token,initial="Olá "+token,edited="Oi "+token;
                JSONObject cat=new JSONObject().put("entries",new JSONArray().put(new JSONObject()
                    .put("id",ForjaTranslations.digest(source)).put("source",source)));
                JSONObject patch=new JSONObject().put(source,initial);
                File external=GameTree106.directory(v.home,"Traduções"),rawCat=new File(external,"catalog.json"),rawPatch=new File(external,"patch.json");
                GameVault106.write(rawCat,cat);GameVault106.write(rawPatch,patch);
                GameTree106.atomic(new File(external,"enabled"),"pt-BR".getBytes(StandardCharsets.UTF_8));
                byte[] catBytes=Files.readAllBytes(rawCat.toPath()),patchBytes=Files.readAllBytes(rawPatch.toPath());
                check(v.restoreForLaunch113()==null,"Recognize copied translation "+sys);
                File local=v.roots.get("text");
                check(local.equals(new File(v.home,"Traduções/Ativas"))&&LocalGameDiscovery121.within(root,local),"External runtime translation identity "+sys);
                check(source.equals(ForjaTranslations.catalog(local).get(ForjaTranslations.digest(source))),"Copied catalog recognized "+sys);
                check(initial.equals(ForjaTranslations.patch(local).getString(source))&&ForjaTranslations.enabled(local),"Copied patch and activation recognized "+sys);
                check(Arrays.equals(catBytes,Files.readAllBytes(rawCat.toPath()))&&Arrays.equals(patchBytes,Files.readAllBytes(rawPatch.toPath())),"External originals preserved "+sys);
                String savePath=rpg?"Saves/Save01.rvdata2":"RenPy8/Saves/a.save";
                File save=new File(v.roots.get("pc"),savePath);
                check(save.getParentFile().mkdirs()||save.getParentFile().isDirectory(),"Native save fixture parent");
                GameTree106.atomic(save,new byte[]{1,2,3});v.backup();

                // An unchanged copied file is not an authoritative live
                // mirror; it must not undo later private edits or disabling.
                GameVault106.write(new File(local,"patch.json"),new JSONObject().put(source,edited));
                ForjaTranslations.enable(local,false);v.backup();
                check(v.restoreForLaunch113()==null,"Unchanged copied source does not conflict with legitimate edit "+sys);
                check(edited.equals(ForjaTranslations.patch(local).getString(source))&&!ForjaTranslations.enabled(local),"Edited patch and disabled state preserved "+sys);
                ZipExtraction.remove(local);
                check(v.restoreForLaunch113()==null,"Reinstall restores latest verified translation "+sys);
                check(edited.equals(ForjaTranslations.patch(local).getString(source))&&!ForjaTranslations.enabled(local),"Historical loose copy did not undo newer backup "+sys);

                // A changed raw file is not silently merged over a current
                // translation; a verified save checkpoint remains independent.
                GameVault106.write(rawPatch,new JSONObject().put(source,"Outro "+token));
                check(v.restoreForLaunch113() instanceof GameVault106.LooseTextWarning126,"Divergent copied translation reported "+sys);
                check(edited.equals(ForjaTranslations.patch(local).getString(source)),"Current patch preserved on conflict "+sys);
                check(("Outro "+token).equals(GameVault106.read(rawPatch).getString(source)),"Changed raw patch preserved "+sys);
                byte[] fresh={9,8,7};GameTree106.atomic(save,fresh);v.backup();
                check(profileDigest122(fresh).equals(indexedFile123(v,"pc",savePath).getString("hash")),"Save backup independent of loose conflict "+sys);

                String badId="saf53:"+sys+":content://fixture/invalid/"+sys;
                GameVault106 bad=new GameVault106(sandbox,console,root,sys,badId,GameTree106.key(badId),"Invalid",null,false,()->false);
                File badExternal=GameTree106.directory(bad.home,"Traduções"),badPatch=new File(badExternal,"patch.json");
                GameVault106.write(new File(badExternal,"catalog.json"),cat);
                GameVault106.write(badPatch,new JSONObject().put(source,"No required tag"));
                check(bad.restoreForLaunch113() instanceof GameVault106.LooseTextWarning126,"Invalid tokens refused "+sys);
                check(!new File(bad.roots.get("text"),"catalog.json").exists()&&!new File(bad.roots.get("text"),"patch.json").exists(),"Invalid candidate not partially installed "+sys);
                check("No required tag".equals(GameVault106.read(badPatch).getString(source)),"Rejected raw input preserved "+sys);
                GameVault106.write(badPatch,new JSONObject().put("Other game","Outro jogo"));
                check(bad.restoreForLaunch113() instanceof GameVault106.LooseTextWarning126,"Foreign catalog text refused "+sys);
                check(!new File(bad.roots.get("text"),"patch.json").exists(),"No foreign patch installed "+sys);
            }
        }finally{
            for(String name:touched)context.deleteSharedPreferences(name);
            ZipExtraction.remove(area);
        }
    }

    private static void cachedBinding125(Context context)throws Exception{
        File area=Files.createTempDirectory(context.getCacheDir().toPath(),"cached-binding").toFile().getCanonicalFile();
        File root=GameTree106.directory(area,".Forja"),privateFiles=GameTree106.directory(area,"private");
        String prefix="forja-binding-fixture-"+UUID.randomUUID()+"-";
        Set<String> touched=new HashSet<>();
        Context sandbox=new android.content.ContextWrapper(context){
            @Override public File getFilesDir(){return privateFiles;}
            @Override public android.content.SharedPreferences getSharedPreferences(String name,int mode){
                String isolated=prefix+name;touched.add(isolated);return context.getSharedPreferences(isolated,mode);
            }
        };
        try{
            for(String sys:new String[]{"gba","vn","rpgm"}){
                File console=GameTree106.directory(root,sys);
                String id="saf53:"+sys+":content://fixture/cache/"+sys,hash=GameTree106.key(id);
                String persistent=sys.equals("gba")?null:"forja-fixture-"+sys;
                byte[] saved={1,3,9},fresh={4,2,7};
                GameVault106 old=new GameVault106(sandbox,console,root,sys,id,hash,"Cached",persistent,false,()->false);
                old.restore();
                String scope=sys.equals("gba")?"cart":"pc";
                String rel=sys.equals("gba")?"cart.sram":sys.equals("vn")?"RenPy8/Saves/a.save":"Saves/Save01.rvdata2";
                File save=new File(old.roots.get(scope),rel);
                check(save.getParentFile().mkdirs()||save.getParentFile().isDirectory(),"Create cached save fixture");
                GameTree106.atomic(save,saved);old.backup();
                old.verifyBinding125();
                File relocated=new File(old.home.getParentFile(),"Relocated");
                check(old.home.renameTo(relocated),"Move verified vault");
                rejects(()->old.verifyBinding125(),"Stale binding rejected after relocation "+sys);
                rejects(()->old.backup(),"Stale checkpoint cannot recreate moved vault "+sys);
                check(!old.home.exists(),"Old data folder not recreated "+sys);
                GameVault106 recovered=new GameVault106(sandbox,console,root,sys,id,hash,"Cached",persistent,false,true,()->false);
                check(relocated.equals(recovered.home),"Reopen exact existing binding "+sys);
                File active=new File(recovered.roots.get(scope),rel);
                check(Arrays.equals(saved,Files.readAllBytes(active.toPath())),"Relocated save remains intact "+sys);
                File identity=recovered.identity153;
                byte[] original=Files.readAllBytes(identity.toPath()),manifest=Files.readAllBytes(recovered.index.toPath());
                JSONObject foreign=GameVault106.read(identity).put("sha256",GameTree106.key("foreign-"+sys))
                    .put("owner","saf53:"+sys+":content://fixture/other").put("persistentId","forja-other-"+sys)
                    .put("aliases",new JSONObject());
                GameVault106.write(identity,foreign);
                rejects(()->recovered.verifyBinding125(),"Foreign binding rejected "+sys);
                rejects(()->recovered.restoreForLaunch113(),"Foreign binding cannot restore saves "+sys);
                rejects(()->recovered.snapshot109(null),"Foreign binding cannot make snapshot "+sys);
                rejects(()->recovered.indexSummary109(),"Foreign binding cannot report another game's data "+sys);
                rejects(()->recovered.backup(),"Foreign binding cannot publish backup "+sys);
                rejects(()->new GameVault106(sandbox,console,root,sys,id,hash,"Cached",persistent,false,true,()->false),
                    "Reopen must not create an empty vault "+sys);
                check(Arrays.equals(saved,Files.readAllBytes(active.toPath())),"Wrong identity cannot alter active save "+sys);
                check(Arrays.equals(manifest,Files.readAllBytes(recovered.index.toPath())),"Wrong identity cannot rotate manifest "+sys);
                check(!old.home.exists(),"Wrong identity did not create duplicate folder "+sys);
                GameTree106.atomic(identity,original);
                recovered.verifyBinding125();
                if(!sys.equals("gba")){
                    String engine=sys.equals("vn")?"RenPy8":"VX Ace";
                    File dest=new File(recovered.roots.get("pc"),sys.equals("vn")?"RenPy8/Slots":"Saves");
                    check(PcSaveImport109.destination125(recovered.roots.get("pc"),sys,engine,dest,true).isDirectory(),
                        "Import destination uses verified external vault "+sys);
                    JSONObject missingHash=GameVault106.read(identity);missingHash.remove("sha256");
                    GameVault106.write(identity,missingHash);
                    rejects(()->new GameVault106(sandbox,console,root,sys,id,hash,"Cached",persistent,true,true,()->false),
                        "Missing identity hash cannot bind an existing vault "+sys);
                    GameTree106.atomic(identity,original);
                }

                // The binding may change after data has been read, just before
                // the checkpoint is published. Preserve the original index.
                GameTree106.atomic(active,fresh);
                String stamp=recovered.snapshot109(null);
                rejects(()->recovered.backup109(stamp,()->{
                    try{GameVault106.write(identity,foreign);return true;}
                    catch(Exception failure){throw new IllegalStateException(failure);}
                }),"Binding changed during checkpoint must reject publication "+sys);
                check(Arrays.equals(manifest,Files.readAllBytes(recovered.index.toPath())),"Interrupted publication left old index "+sys);
                check(Arrays.equals(fresh,Files.readAllBytes(active.toPath())),"Interrupted publication preserved active save "+sys);
                GameTree106.atomic(identity,original);
                recovered.backup();
                check(profileDigest122(fresh).equals(indexedFile123(recovered,scope,rel).getString("hash")),"Recovered identity can back up newest save "+sys);
            }
        }finally{
            for(String name:touched)context.deleteSharedPreferences(name);
            ZipExtraction.remove(area);
        }
    }

    private static void primaryRestore124(Context context)throws Exception{
        File area=Files.createTempDirectory(context.getCacheDir().toPath(),"primary-restore").toFile().getCanonicalFile();
        File root=GameTree106.directory(area,".Forja"),privateFiles=GameTree106.directory(area,"private");
        String prefix="forja-primary-fixture-"+UUID.randomUUID()+"-";
        Set<String> touched=new HashSet<>();
        Context sandbox=new android.content.ContextWrapper(context){
            @Override public File getFilesDir(){return privateFiles;}
            @Override public android.content.SharedPreferences getSharedPreferences(String name,int mode){
                String isolated=prefix+name;touched.add(isolated);return context.getSharedPreferences(isolated,mode);
            }
        };
        try{
            byte[] saved={1,7,3},local={8,2,9},textBytes={4,6,5};
            for(String sys:new String[]{"vn","rpgm"}){
                File console=GameTree106.directory(root,sys);
                String id="saf53:"+sys+":content://fixture/primary/"+sys,hash=GameTree106.key(id);
                GameVault106 vault=new GameVault106(sandbox,console,root,sys,id,hash,"Primary restore",null,false,()->false);
                vault.restore();
                String rel="vn".equals(sys)?"RenPy8/Saves/a.save":"Saves/Save01.rvdata2";
                File pc=vault.roots.get("pc"),save=new File(pc,rel);
                File text=vault.roots.get("text"),patch=new File(text,"patch.json");
                check(save.getParentFile().mkdirs()||save.getParentFile().isDirectory(),"Save fixture folder");
                check(text.mkdirs()||text.isDirectory(),"Translation fixture folder");
                // Keep an older, fully valid generation to prove that a
                // secondary failure cannot roll back a newer native save.
                GameTree106.atomic(save,local);GameTree106.atomic(patch,local);
                vault.backup();
                GameTree106.atomic(save,saved);GameTree106.atomic(patch,textBytes);
                vault.backup();
                byte[] manifest=Files.readAllBytes(vault.index.toPath());
                String digest=indexedFile123(vault,"text","patch.json").getString("hash");
                File blob=new File(vault.home,"Traduções/"+digest+".data");

                // A private edited translation must not prevent the lost
                // native save folder from recovering, nor overwrite that edit.
                ZipExtraction.remove(pc);GameTree106.atomic(patch,local);
                check(vault.restoreForLaunch113()!=null,"Translation conflict reported "+sys);
                check(Arrays.equals(saved,Files.readAllBytes(save.toPath())),"Native save recovered despite translation conflict "+sys);
                check(Arrays.equals(local,Files.readAllBytes(patch.toPath())),"Private translation preserved "+sys);
                check(Arrays.equals(manifest,Files.readAllBytes(vault.index.toPath())),"Unresolved backup untouched "+sys);

                // Missing/corrupt secondary data also cannot veto restoration
                // from the same generation's verified primary save bytes.
                ZipExtraction.remove(pc);ZipExtraction.remove(text);
                check(blob.delete(),"Missing translation blob fixture");
                check(vault.restoreForLaunch113()!=null,"Missing translation reported "+sys);
                check(Arrays.equals(saved,Files.readAllBytes(save.toPath())),"Native save recovered with missing translation blob "+sys);
                check(!patch.exists(),"No incomplete translation published "+sys);
                check(Arrays.equals(manifest,Files.readAllBytes(vault.index.toPath())),"Damaged backup not republished "+sys);
                // Non-launch callers still cannot proceed to a new backup
                // while secondary restoration was refused.
                ZipExtraction.remove(pc);
                rejects(()->vault.restoreForUse123(),"Non-launch operation refuses unresolved translation "+sys);
                check(Arrays.equals(saved,Files.readAllBytes(save.toPath())),"Primary recovered before non-launch warning "+sys);
                GameTree106.atomic(blob,textBytes);
                check(vault.restoreForLaunch113()==null,"Valid translation recovers "+sys);
                check(Arrays.equals(textBytes,Files.readAllBytes(patch.toPath())),"Translation restored "+sys);

                // A malformed secondary preference must likewise not select
                // the previous generation's older save.
                JSONObject damaged=GameVault106.read(vault.index);
                damaged.put("controls",new JSONObject().put("-1",new JSONObject().put(sys+"."+hash+".audio",new JSONArray().put("invalid").put(true))));
                GameVault106.write(vault.index,damaged);
                ZipExtraction.remove(pc);
                check(vault.restoreForLaunch113()!=null,"Invalid preferences reported "+sys);
                check(Arrays.equals(saved,Files.readAllBytes(save.toPath())),"Latest native save restored despite preferences "+sys);
                GameTree106.atomic(vault.index,manifest);
            }

            File console=GameTree106.directory(root,"gba");
            String id="saf53:gba:content://fixture/primary/conflict";
            GameVault106 vault=new GameVault106(sandbox,console,root,"gba",id,GameTree106.key(id),"Primary conflict",null,false,()->false);
            File save=new File(vault.roots.get("cart"),"cart.sram");
            check(save.getParentFile().mkdirs(),"Uninitialized direct save fixture");
            GameTree106.atomic(save,saved);vault.backup();
            GameTree106.atomic(save,local);
            // An occupied but not yet established direct scope is ambiguous.
            // It must not be accepted as a mere supplementary warning.
            rejects(()->vault.restoreForLaunch113(),"Primary conflict must block shared launch");
            check(Arrays.equals(local,Files.readAllBytes(save.toPath())),"Primary conflict preserves local file");
            check(!new File(vault.conf,"armazenamento-direto-110.json").exists(),"Conflict not marked migrated");
        }finally{
            for(String name:touched)context.deleteSharedPreferences(name);
            ZipExtraction.remove(area);
        }
    }

    private static void liveData123(Context context)throws Exception{
        File area=Files.createTempDirectory(context.getCacheDir().toPath(),"direct-data").toFile().getCanonicalFile();
        File root=GameTree106.directory(area,".Forja"),privateFiles=GameTree106.directory(area,"private");
        String prefix="forja-direct-fixture-"+UUID.randomUUID()+"-";
        Set<String> touched=new HashSet<>();
        Context sandbox=new android.content.ContextWrapper(context){
            @Override public File getFilesDir(){return privateFiles;}
            @Override public android.content.SharedPreferences getSharedPreferences(String name,int mode){
                String isolated=prefix+name;touched.add(isolated);return context.getSharedPreferences(isolated,mode);
            }
        };
        try{
            File brand=GameTree106.directory(root,"Test");
            String longUri="content://fixture/"+"%20".repeat(1800);
            for(String sys:new String[]{"vn","rpgm"}){
                String id="saf53:"+sys+":"+longUri;
                GameVault106 v=new GameVault106(sandbox,GameTree106.directory(brand,"long-"+sys),root,sys,id,GameTree106.key(id),"Long URI",null,false,()->false);
                File oldDir=new File(privateFiles,"translation-data/"+sys+"/"+ForjaTranslations.digest(sys+"\n"+longUri));
                check(oldDir.mkdirs(),"Legacy translation fixture");
                byte[] prior="{\"entries\":[]}".getBytes(StandardCharsets.UTF_8);
                GameTree106.atomic(new File(oldDir,"catalog.json"),prior);
                check(v.restoreForLaunch113()==null,"Migrate legacy translation");
                File translation=v.prepareText147();
                check(Arrays.equals(prior,Files.readAllBytes(new File(translation,"catalog.json").toPath()))&&new File(oldDir,"catalog.json").isFile(),"Translation migrated without deleting the original");
                check(translation.isDirectory()&&LocalGameDiscovery121.within(root,translation),"Long URI external translation identity "+sys);
            }
            for(String sys:new String[]{"nes","snes","n64","gb","gbc","gba","ps1","vn","rpgm"}){
                File console=GameTree106.directory(brand,sys);
                String id="saf53:"+sys+":content://fixture/direct/"+sys;
                String hash=GameTree106.key(id);
                GameVault106 v=new GameVault106(sandbox,console,root,sys,id,hash,"Active data",null,false,()->false);
                // Complete initial migration so the active engine folders are
                // established, as on a normal updated 1.1.9 installation.
                v.restore();
                boolean cart=ScanRules.isCartridgeSystem(sys);
                String scope=cart?"cart":"pc";
                File nativeRoot=v.prepareEngineStorage139();
                check(nativeRoot.equals(v.roots.get(scope))&&nativeRoot.isDirectory()&&LocalGameDiscovery121.within(root,nativeRoot),"Verified native save root "+sys);
                // Exercise the common native PNG writer inside the chosen root.
                File captures=GameTree106.directory(root,"- Capturas de Tela");
                LocalGameDiscovery121.verifyWritable139(captures);
                android.graphics.Bitmap bitmap=android.graphics.Bitmap.createBitmap(2,2,android.graphics.Bitmap.Config.ARGB_8888);
                try{
                    File shot=GameCapture112.write(captures,sys,bitmap);
                    check(shot.isFile()&&shot.length()>0&&LocalGameDiscovery121.within(root,shot),"Capture in selected library "+sys);
                }finally{bitmap.recycle();}
                String[] active="vn".equals(sys)?new String[]{"RenPy7","RenPy8"}:new String[]{""};
                String prefName="forja-console-v1",setting=sys+"."+hash+".audio";
                byte[] old={1,2,3},fresh={4,5,6},slot={7,8,9};
                for(String engine:active){
                    File base=v.roots.get(scope),at=engine.isEmpty()?base:new File(base,engine);
                    check(at.isDirectory()||at.mkdirs(),"Create fixture native scope "+sys);
                    File save=cart?new File(at,"cart.sram"):new File(GameTree106.directory(at,"Saves"),"1.save");
                    GameTree106.atomic(save,old);
                    // Synthetic slot bytes exercise vault routing, not engine state decoding.
                    File q=cart?new File(at,"slot-1.current"):new File(GameTree106.directory(at,"Slots"),"forja-quick.save");
                    GameTree106.atomic(q,slot);
                }
                check(sandbox.getSharedPreferences(prefName,0).edit().putBoolean(setting,true).commit(),"Initial control setting");
                v.backup();
                for(String engine:active){
                    File base=v.roots.get(scope),at=engine.isEmpty()?base:new File(base,engine);
                    String relSave=cart?"cart.sram":"Saves/1.save";
                    GameTree106.atomic(new File(at,relSave),fresh);
                }
                check(sandbox.getSharedPreferences(prefName,0).edit().putBoolean(setting,false).commit(),"Edited setting");
                check(v.restoreForLaunch113()==null,"Live data changes must not block a launch "+sys);
                check(!sandbox.getSharedPreferences(prefName,0).getBoolean(setting,true),"Stale setting not restored "+sys);
                v.backup();
                v=new GameVault106(sandbox,console,root,sys,id,hash,"Active data",null,false,()->false);
                for(String engine:active){
                    String rel=(engine.isEmpty()?"":engine+"/")+(cart?"cart.sram":"Saves/1.save");
                    File save=new File(v.roots.get(scope),rel);
                    check(Arrays.equals(fresh,Files.readAllBytes(save.toPath())),"External replacement preserved "+sys);
                    check(profileDigest122(fresh).equals(indexedFile123(v,scope,rel).optString("hash")),"New direct save indexed "+sys);
                    check(save.delete(),"Remove active save fixture");
                    String slotRel=(engine.isEmpty()?"":engine+"/")+(cart?"slot-1.current":"Slots/forja-quick.save");
                    File q=new File(v.roots.get(scope),slotRel);
                    check(Arrays.equals(slot,Files.readAllBytes(q.toPath())),"Other scope slot preserved "+sys);
                    check(q.delete(),"Remove slot fixture");
                }
                // Empty established scopes represent current data, not a
                // request to restore a past generation.
                v.restoreForUse123();v.backup();
                for(String engine:active){
                    String rel=(engine.isEmpty()?"":engine+"/")+(cart?"cart.sram":"Saves/1.save");
                    check(!new File(v.roots.get(scope),rel).exists(),"Deleted save not resurrected "+sys);
                    check(indexedFile123(v,scope,rel).length()==0,"Removed direct save no longer listed "+sys);
                }
                check(new File(v.conf,"recuperacao.json").isFile(),"Prior generation protected "+sys);
                check(v.restoreConflicts109().getJSONArray("conflicts").length()==0,"Normal writes not called conflicts "+sys);
            }
            // Live overwrites should only leave a current, verifiable recovery
            // file for each logical slot. Rename the display label, never the
            // internal name expected by Ren'Py or the console core.
            for(String sys:new String[]{"vn","rpgm","nes","snes","gb","gbc","gba","ps1","n64","psp"}){
                String id="saf53:"+sys+":content://fixture/replacement/"+sys;
                String hash=GameTree106.key(id);
                File console=GameTree106.directory(brand,"overwrite-"+sys);
                GameVault106 v=new GameVault106(sandbox,console,root,sys,id,hash,"Overwrite",null,false,()->false);
                v.restore();
                File target=v.prepareEngineStorage139();
                String scope=sys.equals("psp")?"psp":ScanRules.isCartridgeSystem(sys)?"cart":"pc";
                String rel=sys.equals("vn")?"RenPy8/Slots/forja-1-LT1.save":sys.equals("rpgm")?"Slots/forja-1.save":
                    (sys.equals("psp")?"Slots/":"")+"slot-1-"+UUID.randomUUID()+".state";
                File activeFile=new File(target,rel);
                check(activeFile.getParentFile().isDirectory()||activeFile.getParentFile().mkdirs(),"Prepare active slot "+sys);
                File backupRoot=new File(v.home,"Slots"),loose=new File(backupRoot,"manual.data");
                GameTree106.atomic(loose,new byte[]{99});
                for(int generation=0;generation<3;generation++){
                    if(sys.equals("vn")){
                        File labels=new File(GameTree106.directory(new File(target,"RenPy8"),"Saves"),"forja-slot-labels.json");
                        GameVault106.write(labels,new JSONObject().put("forja-1",generation==0?"Início":"Ato 2"));
                    }
                    if(scope.equals("cart")&&generation>0){
                        check(activeFile.delete(),"Replace old state fixture");
                        rel="slot-1-"+UUID.randomUUID()+".state";
                        activeFile=new File(target,rel);
                    }
                    GameTree106.atomic(activeFile,new byte[]{(byte)generation,9});
                    v.backup109(v.snapshot109(null));
                    JSONObject entry=indexedFile123(v,scope,rel);
                    File published=new File(backupRoot,BackupNames152.leaf(entry));
                    check(published.isFile()&&published.getParentFile().equals(backupRoot),"Missing recovery file "+sys);
                    check(Arrays.equals(Files.readAllBytes(published.toPath()),Files.readAllBytes(activeFile.toPath())),"Flat slot bytes "+sys);
                    check(!sys.equals("vn")||published.getName().endsWith(".save")&&!PcSaveImport109.candidate(published,"RenPy8"),"Native slot not listed as foreign import");
                    check(generation==0||!sys.equals("vn")||published.getName().contains("Ato 2"),"Renamed slot filename");
                    check(backupRoot.listFiles().length==2&&loose.isFile(),"Obsolete backup or lost manual file "+sys);
                    check(!new File(v.conf,"recuperacao.json").exists(),"Ordinary overwrite recorded as data loss "+sys);
                }
                ZipExtraction.remove(target);
                v.restoreForUse123();
                check(Arrays.equals(new byte[]{2,9},Files.readAllBytes(activeFile.toPath())),"Restore latest overwrite "+sys);
            }
            // A PSP Memory Stick is a tree of normal saves, not Retro SRAM.
            File pspConsole=GameTree106.directory(brand,"psp");
            String pspId="saf53:psp:content://fixture/direct/psp",pspHash=GameTree106.key(pspId);
            GameVault106 pspVault=new GameVault106(sandbox,pspConsole,root,"psp",pspId,pspHash,"PSP fixture",null,false,()->false);
            pspVault.restore();
            File pspRoot=pspVault.prepareEngineStorage139();
            check(pspRoot.equals(pspVault.roots.get("psp"))&&!pspVault.roots.containsKey("cart")&&
                LocalGameDiscovery121.within(root,pspRoot),"PSP native root under selected library, not Retro");
            PspStorage140 pspStorage=PspStorage140.prepare(pspRoot);
            String pspRel="MemoryStick/PSP/SAVEDATA/FORJA0144/game.bin";
            File pspSave=new File(GameTree106.directory(pspStorage.savedata,"FORJA0144"),"game.bin");
            byte[] pspOld={4,4,1},pspNew={4,4,2};
            GameTree106.atomic(pspSave,pspOld);
            PspSlot142 codec=new PspSlot142(GameTree106.key("core fixture"),pspHash);
            codec.write(pspStorage.slots,"continue.state",java.nio.ByteBuffer.wrap(new byte[]{7,8,9}));
            File pspSystem=GameTree106.directory(new File(pspStorage.memoryStick,"PSP"),"SYSTEM");
            GameTree106.atomic(new File(pspSystem,"config.ini"),new byte[]{4});
            JSONObject pspSummary=pspVault.backup();
            check("verified".equals(pspSummary.getString("status"))&&
                indexedFile123(pspVault,"psp",pspRel).length()>0&&
                indexedFile123(pspVault,"psp","Slots/continue.state").length()>0&&
                indexedFile123(pspVault,"psp","MemoryStick/PSP/SYSTEM/config.ini").length()==0,
                "Only PSP normal saves and slots indexed, not system files");

            // Recovery of an entirely missing live scope uses the verified backup.
            ZipExtraction.remove(pspRoot);
            check(!pspRoot.exists(),"Disposable PSP scope removed");
            pspVault.restoreForUse123();
            pspStorage=PspStorage140.prepare(pspVault.prepareEngineStorage139());
            check(Arrays.equals(pspOld,Files.readAllBytes(pspSave.toPath()))&&
                codec.verify(pspStorage.slots,"continue.state")==3&&
                !new File(pspSystem,"config.ini").exists(),"PSP saves/slots restored, system data excluded");

            // Existing progress beats the previous snapshot; deletions must
            // not be silently restored while the live directory still exists.
            GameTree106.atomic(pspSave,pspNew);
            check(pspVault.restoreForLaunch113()==null&&Arrays.equals(pspNew,Files.readAllBytes(pspSave.toPath())),
                "Existing PSP normal save preserved");
            pspVault.backup();
            check(pspSave.delete(),"Remove disposable PSP save");
            pspVault.restoreForUse123();pspVault.backup();
            check(!pspSave.exists()&&indexedFile123(pspVault,"psp",pspRel).length()==0&&
                codec.verify(pspStorage.slots,"continue.state")==3,"PSP deletion preserved, slot unaffected");
            GameVault106 secondPsp=new GameVault106(sandbox,pspConsole,root,"psp",pspId,GameTree106.key("another PSP"),"PSP fixture",null,false,()->false);
            secondPsp.restore();
            PspStorage140 secondStick=PspStorage140.prepare(secondPsp.prepareEngineStorage139());
            check(!secondPsp.home.equals(pspVault.home)&&!secondStick.memoryStick.equals(pspStorage.memoryStick)&&
                !new File(secondStick.slots,"continue.state").exists(),"Different PSP game has isolated Memory Stick and slots");
            // Missing active folder is distinct from an existing empty one;
            // an exact verified historical copy can recover a missing folder.
            File console=GameTree106.directory(brand,"missing");
            String id="saf53:gba:content://fixture/missing",hash=GameTree106.key(id);
            GameVault106 v=new GameVault106(sandbox,console,root,"gba",id,hash,"Missing",null,false,()->false);
            v.restore();
            File dir=v.roots.get("cart");check(dir.mkdir(),"Active folder fixture");
            File save=new File(dir,"cart.sram");byte[] bytes={8,6,4};
            GameTree106.atomic(save,bytes);v.backup();
            String digest=indexedFile123(v,"cart","cart.sram").getString("hash");
            File blob=new File(v.home,"Saves/"+BackupNames152.leaf(indexedFile123(v,"cart","cart.sram")));
            // With the live folder still present the launch is allowed, but
            // the corrupt historical generation is not silently re-published.
            check(blob.delete(),"Missing backup fixture");
            check(v.restoreForLaunch113()==null,"Missing historical blob must not force private play");
            check(Arrays.equals(bytes,Files.readAllBytes(save.toPath())),"Live data preserved despite missing backup");
            final GameVault106 missingBackup=v;
            rejects(()->missingBackup.backup(),"Broken historical checkpoint cannot be declared verified");
            GameTree106.atomic(blob,bytes);
            check(save.delete()&&dir.delete(),"Remove whole live folder fixture");
            v.restoreForUse123();
            check(Arrays.equals(bytes,Files.readAllBytes(save.toPath())),"Missing native scope recovered from verified backup");
        }finally{
            for(String name:touched)context.deleteSharedPreferences(name);
            ZipExtraction.remove(area);
        }
    }

    private static byte[] profileLibrary122(String title)throws Exception{
        String id="b864aa52-2b5c-44b3-886c-6b6a1e73a89a";
        return new JSONObject().put("version",1).put("profiles",new JSONObject().put(id,
            new JSONObject().put("name",title).put("system","n64").put("settings",new JSONObject().put("button.v1.a","a"))))
            .put("links",new JSONObject().put("n64\nfixture",id)).put("universalId",JSONObject.NULL)
            .put("universalActive",false).put("general",new JSONObject()).put("systems",new JSONObject())
            .toString().getBytes(StandardCharsets.UTF_8);
    }
    private static String profileDigest122(byte[] data){return GameTree106.hex(GameTree106.digest().digest(data));}
    private static void legacyProfile122(GameVault106 v,byte[] bytes)throws Exception{
        String hash=profileDigest122(bytes);
        GameTree106.atomic(new File(v.conf,hash+".data"),bytes);
        JSONObject doc=GameVault106.read(v.index);
        if(!doc.has("files"))doc.put("sha256",v.sha).put("files",new JSONArray()).put("controls",new JSONObject());
        JSONArray files=doc.getJSONArray("files"),next=new JSONArray();
        for(int i=0;i<files.length();i++)if(!"profiles".equals(files.getJSONObject(i).optString("scope")))next.put(files.getJSONObject(i));
        next.put(new JSONObject().put("scope","profiles").put("path","library.json").put("hash",hash));
        GameVault106.write(v.index,doc.put("files",next));
    }
    private static byte[] centralLibrary122(File backup)throws Exception{
        JSONObject wrapper=new JSONObject(new String(Files.readAllBytes(backup.toPath()),StandardCharsets.UTF_8));
        byte[] bytes=wrapper.getString("library").getBytes(StandardCharsets.UTF_8);
        check(profileDigest122(bytes).equals(wrapper.getString("sha256")),"Central library digest");
        return bytes;
    }
    private static void externalControls147(Context context)throws Exception{
        File area=Files.createTempDirectory(context.getCacheDir().toPath(),"external-controls").toFile().getCanonicalFile();
        String legacy="forja-touch-v1-fixture-"+UUID.randomUUID();
        try{
            File dir=GameTree106.directory(GameTree106.directory(area,"Controles"),"Ativos");
            File file=new File(dir,"touch.json");
            android.content.SharedPreferences clean=ExternalControlPrefs147.openAt(context,dir,legacy);
            check(!file.exists()&&clean.getAll().isEmpty(),"Factory controls not duplicated");
            check(context.getSharedPreferences(legacy,0).edit().putInt("size",81).putFloat("layout.v1.start.x",0.2f).commit(),"Legacy control fixture");
            android.content.SharedPreferences migrated=ExternalControlPrefs147.openAt(context,dir,legacy);
            check(file.isFile()&&migrated.getInt("size",0)==81,"Legacy custom controls migrated");
            check(!migrated.contains("layout.v1.start.x"),"Retire old touch positions");
            check(migrated.edit().putFloat("layout.v1.start.x",0.6f).putInt("size",82).putString("button","confirm").commit(),"Control edit persisted externally");
            check(context.getSharedPreferences(legacy,0).getInt("size",0)==81,"Private legacy original unchanged");
            context.deleteSharedPreferences(legacy);
            android.content.SharedPreferences reopened=ExternalControlPrefs147.openAt(context,dir,legacy);
            check(reopened.getFloat("layout.v1.start.x",0)==0.6f,"Keep new touch positions");
            check(reopened.getInt("size",0)==82&&"confirm".equals(reopened.getString("button","")),"Custom controls survive private deletion");
            check(reopened.edit().clear().commit(),"Reset controls to bundled defaults");
            check(context.getSharedPreferences(legacy,0).edit().putInt("size",81).commit(),"Stale legacy fixture");
            check(ExternalControlPrefs147.openAt(context,dir,legacy).getAll().isEmpty(),"Reset never restores stale controls");
        }finally{context.deleteSharedPreferences(legacy);ZipExtraction.remove(area);}
    }
    private static void centralProfiles122(Context context)throws Exception{
        File area=Files.createTempDirectory(context.getCacheDir().toPath(),"central-profiles").toFile().getCanonicalFile();
        File root=GameTree106.directory(area,".Forja"),privateFiles=GameTree106.directory(area,"private");
        String prefix="forja-central-profile-fixture-"+UUID.randomUUID()+"-";
        Set<String> touchedPrefs=new HashSet<>();
        Context sandbox=new android.content.ContextWrapper(context){
            @Override public File getFilesDir(){return privateFiles;}
            @Override public android.content.SharedPreferences getSharedPreferences(String name,int mode){
                String isolated=prefix+name;touchedPrefs.add(isolated);return context.getSharedPreferences(isolated,mode);
            }
        };
        try{
            File brand=GameTree106.directory(root,"Nintendo"),console=GameTree106.directory(brand,"Nintendo 64");
            GameVault106 a=new GameVault106(sandbox,console,root,"n64","saf53:n64:content://fixture/a",
                GameTree106.key("central-a"),"First",null,false,()->false);
            GameVault106 b=new GameVault106(sandbox,console,root,"n64","saf53:n64:content://fixture/b",
                GameTree106.key("central-b"),"Second",null,false,()->false);
            File privateDir=GameTree106.directory(privateFiles,"control-profiles"),library=new File(privateDir,"library.json");
            File backup=new File(root,"- Dados/Controles/biblioteca.json");
            byte[] old=profileLibrary122("Original"),newer=profileLibrary122("Edited"),other=profileLibrary122("External");
            legacyProfile122(a,old);
            // Upgrade from a legacy per-game backup with the current private profiles.
            GameTree106.atomic(library,old);
            a.restore();a.backup();b.restore();b.backup();
            File active=new File(root,"- Dados/Controles/library.json");
            check(Arrays.equals(old,Files.readAllBytes(active.toPath())),"Active external library migrated");
            check(new File(a.conf,profileDigest122(old)+".data").isFile(),"Legacy data preserved");
            check(!new File(b.conf,profileDigest122(old)+".data").exists(),"No per-game global profile blob");
            check(!new File(b.home,"Controles/forja-controles.json").exists(),"No mirror without game-specific preferences");
            String scope=UUID.nameUUIDFromBytes(("n64\n"+a.id).getBytes(StandardCharsets.UTF_8)).toString();
            check(sandbox.getSharedPreferences("forja-touch-v1-"+scope,0).edit().putInt("size",81).commit(),"Game-specific control fixture");
            a.backup();
            JSONObject individual=GameVault106.read(new File(a.home,"Controles/forja-controles.json"));
            check(individual.getJSONObject("preferences").getJSONObject("0").has("size")&&!individual.has("profiles"),
                "Individual control data contains no global library");
            GameTree106.atomic(active,newer);b.backup();a.restore();
            check(Arrays.equals(newer,Files.readAllBytes(active.toPath())),"External edit remains authoritative");
            check(Arrays.equals(old,Files.readAllBytes(library.toPath())),"Legacy private original not updated");
            check(library.delete(),"Simulate reinstall without private profile data");
            b.restore();
            check(Arrays.equals(newer,Files.readAllBytes(active.toPath()))&&!library.exists(),"Portable profile survives reinstall without private recreation");
            GameTree106.atomic(library,other);
            a.restore();
            check(Arrays.equals(newer,Files.readAllBytes(active.toPath()))&&Arrays.equals(other,Files.readAllBytes(library.toPath())),"Stale legacy data never replaces active profile");
            check(!new File(a.conf,profileDigest122(newer)+".data").exists()&&!new File(b.conf,profileDigest122(newer)+".data").exists(),"No extra profile per game");
            File save=new File(b.roots.get("cart"),"cart.sram");
            check(save.getParentFile().isDirectory()||save.getParentFile().mkdirs(),"Fixture save directory");
            byte[] saved={5,6,7};
            GameTree106.atomic(save,saved);b.backup();
            check(profileDigest122(saved).equals(indexedFile123(b,"cart","cart.sram").getString("hash")),"Native saves checkpoint independently");
        }finally{
            for(String name:touchedPrefs)context.deleteSharedPreferences(name);
            ZipExtraction.remove(area);
        }
    }

    private boolean storageOnly,pspOnly,storageRoute149;
    private String reinstall112;
    private static void libraryData109(Context context,File root)throws Exception{
        for(String sys:new String[]{"vn","rpgm","nes","snes","n64","gb","gbc","gba","ps1"}){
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
            if("ps1".equals(sys)){
                android.graphics.Bitmap bmp=android.graphics.Bitmap.createBitmap(80,64,android.graphics.Bitmap.Config.ARGB_8888);
                byte[] jpg;
                try{
                    bmp.eraseColor(0xff1357ab);
                    ByteArrayOutputStream out=new ByteArrayOutputStream();
                    check(bmp.compress(android.graphics.Bitmap.CompressFormat.JPEG,88,out),"JPEG fixture");
                    jpg=out.toByteArray();
                }finally{bmp.recycle();}
                File looseJpg=new File(vault.covers,"Capa_3x4.JpG");
                GameTree106.atomic(looseJpg,jpg);
                check(!LocalGameCover.thumbnail(looseJpg).isEmpty(),"Mixed-case external JPEG decodes");
                check(LibraryData109.inspect(vault.home,sys,identity,()->false).covers==1,"External JPEG counted");
                LocalGameCover.saveShape112(vault.covers,"3x4",jpg);
                byte[] png=Files.readAllBytes(new File(vault.covers,"3x4.png").toPath());
                check(png.length>8&&png[0]==(byte)137&&png[1]==(byte)80,"JPEG saved as valid PNG");
                check(Arrays.equals(jpg,Files.readAllBytes(looseJpg.toPath())),"Original external JPEG preserved");
            }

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
        pspOnly=arguments!=null&&"true".equals(arguments.getString("pspOnly"));
        storageRoute149=arguments!=null&&"true".equals(arguments.getString("storageRoute149"));
        start();
    }
    // Read the actual dialog on the UI thread. During cold boot the active
    // accessibility window can still be the launcher or a system overlay.
    private static boolean clickRoot149(android.view.View window,String path){
        ArrayList<android.view.View> labels=new ArrayList<>();
        window.findViewsWithText(labels,path,android.view.View.FIND_VIEWS_WITH_TEXT);
        for(android.view.View label:labels){
            if(!(label instanceof android.widget.TextView)||!path.contentEquals(((android.widget.TextView)label).getText())
                ||!label.isShown()||!label.getGlobalVisibleRect(new android.graphics.Rect()))continue;
            android.view.View row=label;
            while(row.getParent() instanceof android.view.View){
                android.view.View parent=(android.view.View)row.getParent();
                if(parent instanceof android.widget.ListView){
                    android.widget.ListView list=(android.widget.ListView)parent;
                    int position=list.getPositionForView(row);
                    if(position>=0&&list.isEnabled()&&row.isEnabled()&&path.equals(list.getItemAtPosition(position)))
                        return list.performItemClick(row,position,list.getItemIdAtPosition(position));
                    break;
                }
                row=parent;
            }
        }
        return false;
    }
    private String evaluateScan150(android.webkit.WebView web,String script)throws Exception{
        java.util.concurrent.CompletableFuture<String> answer=new java.util.concurrent.CompletableFuture<>();
        runOnMainSync(()->web.evaluateJavascript(script,answer::complete));
        return answer.get(10,java.util.concurrent.TimeUnit.SECONDS);
    }
    private JSONObject scanResult150(android.webkit.WebView web,JSONObject platform,String request)throws Exception{
        // Re-enter through the production WebView bridge. A previous scan
        // was explicitly cancelled above, so a fresh ScanJob is essential.
        long deadline=android.os.SystemClock.elapsedRealtime()+45000;
        while(!"true".equals(evaluateScan150(web,"typeof window.ForjaNativeScanResult==='function'"))){
            check(android.os.SystemClock.elapsedRealtime()<deadline,"Scan bridge initialization");
            android.os.SystemClock.sleep(150);
        }
        String config=JSONObject.quote(new JSONArray().put(platform).toString());
        String begin="(()=>{const previous=window.ForjaNativeScanResult;window.scanResult150=null;"+
            "window.ForjaNativeScanResult=function(id,data){if(id==="+JSONObject.quote(request)+"){"+
            "window.scanResult150=data;window.ForjaNativeScanResult=previous;}return previous.apply(this,arguments);};"+
            "window.ForjaFolders.scanGames("+config+","+JSONObject.quote(request)+");return true;})()";
        check("true".equals(evaluateScan150(web,begin)),"Start scan through launcher");
        while(android.os.SystemClock.elapsedRealtime()<deadline){
            String response=evaluateScan150(web,"window.scanResult150");
            if(response!=null&&response.startsWith("{"))return new JSONObject(response);
            android.os.SystemClock.sleep(150);
        }
        throw new AssertionError("Timeout waiting for library scan");
    }
    private void storageRoute149(Context context)throws Exception{
        check(android.os.Build.VERSION.SDK_INT>=33&&android.os.Environment.isExternalStorageManager(),"Real Android 13 all-files access required");
        File root=new File(android.os.Environment.getExternalStorageDirectory(),".Forja").getCanonicalFile();
        File oldMarker=new File(context.getFilesDir(),"forja-storage149-marker"),externalMarker=new File(root,"storage149-original");
        check("before-update".equals(new String(Files.readAllBytes(oldMarker.toPath()),StandardCharsets.UTF_8)),"Old app data survived actual install -r");
        check("external-original".equals(new String(Files.readAllBytes(externalMarker.toPath()),StandardCharsets.UTF_8)),"Original external data survived update");
        Activity launcher=startActivitySync(new android.content.Intent().setClassName(context,MainActivity.class.getName()).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK));
        Activity psp=null;
        try{
            java.lang.reflect.Field bf=MainActivity.class.getDeclaredField("folders");bf.setAccessible(true);
            ForjaFolders bridge=(ForjaFolders)bf.get(launcher);
            java.lang.reflect.Field wf=ForjaFolders.class.getDeclaredField("worker");wf.setAccessible(true);
            java.util.concurrent.ScheduledExecutorService worker=(java.util.concurrent.ScheduledExecutorService)wf.get(bridge);
            java.lang.reflect.Method rr=ForjaFolders.class.getDeclaredMethod("interactiveRoot113");rr.setAccessible(true);
            // The real persisted stale tree was seeded before the APK update.
            // Exercise the old cancelled-scan flag as well, so the root dialog
            // must accept a fresh user selection independently.
            bridge.cancel106();
            java.util.concurrent.Future<File> repair=worker.submit(()->(File)rr.invoke(bridge));
            long deadline=android.os.SystemClock.elapsedRealtime()+30000;
            java.util.concurrent.atomic.AtomicBoolean clicked=new java.util.concurrent.atomic.AtomicBoolean();
            while(!repair.isDone()&&!clicked.get()&&android.os.SystemClock.elapsedRealtime()<deadline){
                runOnMainSync(()->{
                    for(android.view.View window:android.view.inspector.WindowInspector.getGlobalWindowViews()){
                        if(window==launcher.getWindow().getDecorView())continue;
                        if(clickRoot149(window,root.getPath())){clicked.set(true);break;}
                    }
                });
                if(!clicked.get())android.os.SystemClock.sleep(200);
            }
            if(repair.isDone())repair.get(); // Surface an early worker failure.
            check(clicked.get(),"Stale root must offer the actual existing .Forja");
            check(root.equals(repair.get(30,java.util.concurrent.TimeUnit.SECONDS)),"Repair selected the original external directory");
            check("primary:.Forja".equals(launcher.getPreferences(0).getString("forjaDirectRoot139","")),"Verified direct destination persisted");
            check(!new File(android.os.Environment.getExternalStoragePublicDirectory(android.os.Environment.DIRECTORY_DOCUMENTS),".Forja").exists(),"No duplicate .Forja in Documents");
            java.lang.reflect.Method prepare=ForjaFolders.class.getDeclaredMethod("prepareVault108",JSONObject.class);prepare.setAccessible(true);
            java.lang.reflect.Method lookup=ForjaFolders.class.getDeclaredMethod("existingVault150",JSONObject.class);lookup.setAccessible(true);
            java.lang.reflect.Method preview=ForjaFolders.class.getDeclaredMethod("unopenedCovers150",JSONObject.class);preview.setAccessible(true);
            File portable=new File(root,"Sony/PlayStation Portable");
            check(portable.isDirectory()||portable.mkdirs(),"PlayStation Portable folder");
            File iso=new File(portable,"Discovery.ISO");
            try(InputStream stream=getContext().getAssets().open("psp146/discovery.iso")){Files.copy(stream,iso.toPath());}
            java.lang.reflect.Field webField=MainActivity.class.getDeclaredField("web");webField.setAccessible(true);
            android.webkit.WebView web=(android.webkit.WebView)webField.get(launcher);
            check("Fixture".equals(PspImage140.inspect(iso).title),"ISO metadata from shared storage");
            Map<String,Set<String>> formats=Collections.singletonMap("psp",new HashSet<>(Arrays.asList("iso","cso","pbp")));
            Map<String,String> hints=Collections.singletonMap("playstation portable","psp");
            check(iso.equals(LocalGameDiscovery121.manualSelection149(iso,root,formats,hints,"").root),"Manual ISO selection");
            for(boolean automatic:new boolean[]{true,false}){
                JSONObject platform=new JSONObject().put("id","psp").put("brand","Sony").put("folder","PlayStation Portable")
                    .put("automatic",automatic).put("ext",new JSONArray().put("iso").put("cso").put("pbp"));
                JSONObject result=scanResult150(web,platform,automatic?"150001":"150002");
                check(!result.has("error")&&!result.optBoolean("cancelled"),"Fresh scan after cancelled scan");
                JSONArray groups=result.getJSONArray("groups");
                boolean found=false;
                for(int i=0;i<groups.length();i++){
                    JSONObject game=groups.getJSONObject(i);
                    if("psp".equals(game.optString("system"))&&iso.getName().equals(game.optString("name"))&&
                        GameTree106.sha(iso,()->false).equals(game.optString("sha106")))found=true;
                }
                check(found,"PSP ISO discovery automatic "+automatic+" matches "+groups.length()+" invalid "+result.optInt("invalidRoms"));
                check(!new File(portable,GameTree106.DATA).exists(),"No PSP game data before opening");
                System.out.println("PASS PSP ISO discovery after cancellation, automatic="+automatic);
            }
            String[][] systems={{"vn","PC","Visual Novel"},{"rpgm","PC","RPG Maker"},{"nes","Nintendo","Nintendo Entertainment System"},{"snes","Nintendo","Super Nintendo"},{"n64","Nintendo","Nintendo 64"},{"gb","Nintendo","Game Boy"},{"gbc","Nintendo","Game Boy Color"},{"gba","Nintendo","Game Boy Advance"},{"ps1","Sony PlayStation","PlayStation"},{"psp","Sony PlayStation","PlayStation Portable"}};
            for(String[] row:systems){
                String sys=row[0],title="Route149 "+sys;
                File console=new File(root,row[1]+"/"+row[2]);check(console.isDirectory()||console.mkdirs(),"Console fixture "+sys);
                File source=new File(console,title+".fixture");Files.write(source.toPath(),new byte[]{4,1,9});
                String uri=android.provider.DocumentsContract.buildDocumentUri("com.android.externalstorage.documents","primary:.Forja/"+row[1]+"/"+row[2]+"/"+source.getName()).toString();
                JSONObject data=new JSONObject().put("system",sys).put("brand",row[1]).put("console",row[2]).put("name",title).put("uri",uri)
                    .put("gameId","saf53:"+sys+":"+uri).put("sha106",GameTree106.key("route149-"+sys)).put("extractOnly113",true);
                File expected=new File(console,"- Dados dos Jogos/"+title);
                File cover=new File(expected,"Capas/1x1.png");
                if("n64".equals(sys)){
                    check(cover.getParentFile().mkdirs(),"Pre-existing user cover folder");
                    try(InputStream stream=context.getAssets().open("android-presplash.png")){Files.copy(stream,cover.toPath());}
                }
                check(worker.submit(()->lookup.invoke(bridge,data)).get(45,java.util.concurrent.TimeUnit.SECONDS)==null,"No bound game during scan "+sys);
                JSONObject before=(JSONObject)worker.submit(()->preview.invoke(bridge,data)).get(45,java.util.concurrent.TimeUnit.SECONDS);
                if("n64".equals(sys)){
                    check(!before.optString("1x1").isEmpty()&&!new File(expected,"Saves").exists(),"Read user cover before first launch");
                    bridge.rememberCover111(data.toString(),before.getString("1x1"));
                    JSONObject cached=(JSONObject)worker.submit(()->preview.invoke(bridge,data)).get(45,java.util.concurrent.TimeUnit.SECONDS);
                    check(!cached.optString("original").isEmpty()&&!cached.optString("1x1").isEmpty(),"Read cached and custom covers independently");
                    check(!new File(expected,"Saves").exists(),"Cache never initializes a vault");
                }else check(!expected.exists(),"Library preview never creates a game folder "+sys);
                GameVault106 v=worker.submit(()->(GameVault106)prepare.invoke(bridge,data)).get(45,java.util.concurrent.TimeUnit.SECONDS);
                check(v.home.equals(expected.getCanonicalFile()),"Existing or first-use vault path "+sys+" "+v.home);
                File saves=v.prepareEngineStorage139();
                check(LocalGameDiscovery121.within(root,saves)&&LocalGameDiscovery121.within(root,v.controlsDir147()),"Real external saves and controls "+sys);
                check(new File(v.home,"Slots").isDirectory()&&new File(v.home,"Capas").isDirectory(),"Slots and covers "+sys);
                if("n64".equals(sys))check(!LocalGameCover.thumbnail(cover).isEmpty(),"Existing custom cover retained");
                File marker=new File(saves,"storage149-test.save");Files.write(marker.toPath(),new byte[]{9,8,7});
                bridge.returned106();
                worker.submit(()->null).get(45,java.util.concurrent.TimeUnit.SECONDS);
                GameVault106 resumed=worker.submit(()->(GameVault106)prepare.invoke(bridge,data)).get(45,java.util.concurrent.TimeUnit.SECONDS);
                check(resumed.home.equals(v.home)&&Arrays.equals(Files.readAllBytes(marker.toPath()),new byte[]{9,8,7}),"External save survives next launch "+sys);
                bridge.returned106();
                worker.submit(()->null).get(45,java.util.concurrent.TimeUnit.SECONDS);
                System.out.println("PASS shared launch storage "+sys);
            }
            // Start the genuine PSP Activity from the launcher bridge, with
            // a new source and no pre-created per-game vault or fake ticket.
            File source=new File(root,"Sony PlayStation/PlayStation Portable/Route149-launch.pbp");
            try(InputStream stream=getContext().getAssets().open("psp146/EBOOT.PBP")){Files.copy(stream,source.toPath());}
            String uri=android.provider.DocumentsContract.buildDocumentUri("com.android.externalstorage.documents","primary:.Forja/Sony PlayStation/PlayStation Portable/"+source.getName()).toString();
            JSONObject data=new JSONObject().put("system","psp").put("brand","Sony PlayStation").put("console","PlayStation Portable").put("name","Route149 launch")
                .put("uri",uri).put("gameId","saf53:psp:"+uri).put("filename",source.getName());
            ActivityMonitor monitor=addMonitor("com.mxlfall.forjaemulador.PspActivity146",null,false);
            try{bridge.launchRetro105(data.toString(),"149999");psp=waitForMonitorWithTimeout(monitor,90000);}
            finally{removeMonitor(monitor);}
            check(psp!=null,"Real PSP Activity opened by the production launcher");
            long end=android.os.SystemClock.elapsedRealtime()+45000;
            long[] counts=pspCounters146(psp);
            while((counts[0]!=1||counts[2]==0)&&android.os.SystemClock.elapsedRealtime()<end){android.os.SystemClock.sleep(150);counts=pspCounters146(psp);}
            pspCheck146(counts[0]==1&&counts[2]>0,"PSP gameplay through real launcher on Android 13",psp);
            check(new File(root,"Sony PlayStation/PlayStation Portable/- Dados dos Jogos/Route149 launch/identidade.json").isFile(),"PSP launcher bound first-use external data");
            check("external-original".equals(new String(Files.readAllBytes(externalMarker.toPath()),StandardCharsets.UTF_8)),"No original external data overwritten");
            System.out.println("PASS Android 13 stale root, real update, all launch storage routes and real PSP launch");
        }finally{
            Activity active=psp;
            runOnMainSync(()->{if(active!=null)active.finish();launcher.finish();});
        }
    }
    private long[] pspCounters146(Activity active)throws Exception{
        java.lang.reflect.Method method=active.getClass().getDeclaredMethod("inputCounters146");
        method.setAccessible(true);
        return (long[])method.invoke(active);
    }
    private String pspDiagnostic146(Activity active)throws Exception{
        java.lang.reflect.Method method=active.getClass().getDeclaredMethod("inputDiagnostic146");
        method.setAccessible(true);
        java.util.concurrent.atomic.AtomicReference<String> diagnostic=new java.util.concurrent.atomic.AtomicReference<>("diagnostic unavailable");
        runOnMainSync(()->{
            try{diagnostic.set((String)method.invoke(active));}
            catch(ReflectiveOperationException error){diagnostic.set("diagnostic "+error.getClass().getSimpleName());}
        });
        return diagnostic.get();
    }
    private void pspCheck146(boolean condition,String reason,Activity active)throws Exception{
        if(!condition){System.out.println("PSP diagnostic "+pspDiagnostic146(active));check(false,reason);}
    }
    private static android.view.View pspAction151(android.view.View view,String label){
        if(label.equals(view.getContentDescription())&&view.isShown())return view;
        if(view instanceof android.view.ViewGroup){
            android.view.ViewGroup group=(android.view.ViewGroup)view;
            for(int i=0;i<group.getChildCount();i++){
                android.view.View found=pspAction151(group.getChildAt(i),label);
                if(found!=null)return found;
            }
        }
        return null;
    }
    private static android.view.View pspCross146(android.view.View view){
        if("×".contentEquals(view.getContentDescription()==null?"":view.getContentDescription())&&view.isShown())return view;
        if(view instanceof android.view.ViewGroup){
            android.view.ViewGroup group=(android.view.ViewGroup)view;
            for(int i=0;i<group.getChildCount();i++){
                android.view.View match=pspCross146(group.getChildAt(i));
                if(match!=null)return match;
            }
        }
        return null;
    }
    private static int pspDevice146(){
        // Match the existing console instrumentation: use a registered,
        // non-virtual Android input device, never an invented device ID.
        int fallback=-1;
        for(int id:android.view.InputDevice.getDeviceIds()){
            android.view.InputDevice device=android.view.InputDevice.getDevice(id);
            if(device==null||device.isVirtual())continue;
            if(device.supportsSource(android.view.InputDevice.SOURCE_GAMEPAD))return id;
            if(fallback<0)fallback=id;
        }
        return fallback;
    }
    private boolean pspPad146(Activity active,int device,int action,long downTime){
        java.util.concurrent.atomic.AtomicBoolean consumed=new java.util.concurrent.atomic.AtomicBoolean();
        runOnMainSync(()->consumed.set(active.dispatchKeyEvent(new android.view.KeyEvent(
            downTime,android.os.SystemClock.uptimeMillis(),action,android.view.KeyEvent.KEYCODE_BUTTON_A,0,0,device,0,0,android.view.InputDevice.SOURCE_GAMEPAD))));
        return consumed.get();
    }
    private void pspTouch146(int action,long downTime,int[] location){
        android.view.MotionEvent event=android.view.MotionEvent.obtain(downTime,android.os.SystemClock.uptimeMillis(),action,location[0],location[1],0);
        try{event.setSource(android.view.InputDevice.SOURCE_TOUCHSCREEN);sendPointerSync(event);}finally{event.recycle();}
    }
    private static boolean pspMarker146(File file,String expected)throws IOException{
        return file.isFile()&&Arrays.equals(Files.readAllBytes(file.toPath()),expected.getBytes(StandardCharsets.UTF_8));
    }
    private void pspApp146(Context context)throws Exception{
        // Only the PSP validation branch stages this original guest.
        if(!Arrays.asList(getContext().getAssets().list("psp146")).contains("EBOOT.PBP")){
            check(!pspOnly,"PSP fixture missing");return;
        }
        // Preserve both original PBP input tests. Each disc container must
        // independently boot the same guest, render and write its own save.
        pspSession146(context,true,"EBOOT.PBP");
        pspSession146(context,false,"EBOOT.PBP");
        pspSession146(context,false,"Forja.iso");
        pspSession146(context,false,"Forja.cso");
    }
    // A valid offscreen FBO alone doesn't prove that the user sees the game.
    // Read the actual Android Surface after the fixture switches red to green.
    private boolean pspGreen155(Activity active)throws Exception{
        java.lang.reflect.Field field=active.getClass().getDeclaredField("holder");
        field.setAccessible(true);
        android.view.Surface screen=((android.view.SurfaceHolder)field.get(active)).getSurface();
        android.os.Handler ui=new android.os.Handler(android.os.Looper.getMainLooper());
        long deadline=android.os.SystemClock.elapsedRealtime()+8000;
        while(android.os.SystemClock.elapsedRealtime()<deadline){
            android.graphics.Bitmap sample=android.graphics.Bitmap.createBitmap(16,16,android.graphics.Bitmap.Config.ARGB_8888);
            java.util.concurrent.CountDownLatch done=new java.util.concurrent.CountDownLatch(1);
            java.util.concurrent.atomic.AtomicBoolean green=new java.util.concurrent.atomic.AtomicBoolean();
            android.view.PixelCopy.request(screen,sample,result->{
                if(result==android.view.PixelCopy.SUCCESS){
                    int c=sample.getPixel(8,8);
                    green.set(android.graphics.Color.green(c)>180&&android.graphics.Color.red(c)<80&&android.graphics.Color.blue(c)<80);
                }
                sample.recycle();done.countDown();
            },ui);
            if(!done.await(2,java.util.concurrent.TimeUnit.SECONDS))return false;
            if(green.get())return true;
            android.os.SystemClock.sleep(100);
        }
        return false;
    }
    private void pspSession146(Context context,boolean physical,String fileName)throws Exception{
        String mode=(physical?"gamepad":"touch")+"-"+fileName;
        File root=Files.createTempDirectory(context.getCacheDir().toPath(),"psp-app-proof").toFile().getCanonicalFile();
        Activity launched=null;PspTicket146 ticket=null;PspLaunch140 lease=null;
        try{
            File fixture=new File(root,fileName);
            try(InputStream in=getContext().getAssets().open("psp146/"+fileName);FileOutputStream out=new FileOutputStream(fixture)){
                byte[] bytes=new byte[4096];int n;while((n=in.read(bytes))!=-1)out.write(bytes,0,n);
            }
            lease=PspLaunch140.prepare(context.getCacheDir().getCanonicalFile(),fixture,()->false);
            File psp=new File(root,"PSP");check(psp.mkdir(),"PSP storage fixture");
            PspStorage140 storage=PspStorage140.prepare(psp);
            File save=new File(storage.savedata,"FORJA0141");check(save.mkdir(),"PSP guest directory");
            ticket=PspTicket146.issue(lease,storage,root);
            android.content.Intent intent=new android.content.Intent().setClassName(context,"com.mxlfall.forjaemulador.PspActivity146")
                .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK).putExtra("id","saf53:psp:content://fixture/psp-"+mode).putExtra("pspTicket146",ticket.token);
            java.util.concurrent.CountDownLatch ready=new java.util.concurrent.CountDownLatch(1);java.util.concurrent.atomic.AtomicInteger status=new java.util.concurrent.atomic.AtomicInteger();
            java.util.concurrent.atomic.AtomicReference<String> bootDiagnostic=new java.util.concurrent.atomic.AtomicReference<>("no callback");
            intent.putExtra("ready",new android.os.ResultReceiver(new android.os.Handler(android.os.Looper.getMainLooper())){
                @Override protected void onReceiveResult(int code,Bundle b){status.set(code);bootDiagnostic.set(b==null?"callback":b.getString("pspBoot","callback"));ready.countDown();}
            });
            launched=startActivitySync(intent);Activity active=launched;
            check(ready.await(90,java.util.concurrent.TimeUnit.SECONDS)&&status.get()==1,"Real PSP Activity boot "+mode+" "+bootDiagnostic.get());
            long playbackDeadline=android.os.SystemClock.elapsedRealtime()+15000;
            long[] counters=pspCounters146(active);
            while((counters[0]!=1||counters[2]==0)&&android.os.SystemClock.elapsedRealtime()<playbackDeadline){
                android.os.SystemClock.sleep(100);counters=pspCounters146(active);
            }
            pspCheck146(counters[0]==1&&counters[2]>0,"PSP gameplay loop did not advance "+mode,active);
            File bootMarker=new File(save,"boot.bin"),marker=new File(save,"probe.bin");
            // First rendered frame is not proof that the guest finished its
            // initialization. Wait for the actual guest write, never a fake file.
            long guestDeadline=android.os.SystemClock.elapsedRealtime()+20000;
            while(!pspMarker146(bootMarker,"FORJA-BOOT-143\n")&&android.os.SystemClock.elapsedRealtime()<guestDeadline)
                android.os.SystemClock.sleep(100);
            pspCheck146(pspMarker146(bootMarker,"FORJA-BOOT-143\n"),"PSP guest boot marker missing "+mode,active);
            check(!marker.exists(),"PSP guest save existed before Cross input "+mode);
            int device=-1;int[] point=new int[2];
            if(physical){
                android.view.InputDevice original=android.view.InputDevice.getDevice(0);
                System.out.println("PSP previous fixed device 0 valid="+(original!=null&&!original.isVirtual()));
                device=pspDevice146();
                check(device>=0,"No registered nonvirtual input device for PSP gamepad proof");
                System.out.println("PSP testing registered input device id="+device);
                long virtualDown=android.os.SystemClock.uptimeMillis();
                pspPad146(active,android.view.KeyCharacterMap.VIRTUAL_KEYBOARD,android.view.KeyEvent.ACTION_DOWN,virtualDown);
                check(pspCounters146(active)[1]==0,"Virtual controller incorrectly accepted by PSP");
                pspPad146(active,android.view.KeyCharacterMap.VIRTUAL_KEYBOARD,android.view.KeyEvent.ACTION_UP,virtualDown);
            }else{
                android.graphics.Rect sr=new android.graphics.Rect(),sl=new android.graphics.Rect();
                runOnMainSync(()->{
                    android.view.View root154=active.getWindow().getDecorView();
                    android.view.View start154=pspAction151(root154,"Start"),select154=pspAction151(root154,"Select");
                    if(start154!=null)start154.getGlobalVisibleRect(sr);
                    if(select154!=null)select154.getGlobalVisibleRect(sl);
                });
                check(!sr.isEmpty()&&!sl.isEmpty()&&sl.right<sr.left&&sl.centerY()==sr.centerY(),
                    "PSP Select/Start geometry "+sl+" / "+sr);
                for(android.graphics.Rect button154:new android.graphics.Rect[]{sr,sl}){
                    int[] center154={button154.centerX(),button154.centerY()};
                    long pressed154=android.os.SystemClock.uptimeMillis();
                    pspTouch146(android.view.MotionEvent.ACTION_DOWN,pressed154,center154);
                    try{pspCheck146(pspCounters146(active)[1]==(button154==sr?8:4),"PSP Start/Select isolation "+mode,active);}
                    finally{pspTouch146(android.view.MotionEvent.ACTION_UP,pressed154,center154);}
                    check(pspCounters146(active)[1]==0,"PSP Start/Select release");
                }
                java.util.concurrent.atomic.AtomicBoolean located=new java.util.concurrent.atomic.AtomicBoolean();
                runOnMainSync(()->{
                    android.view.View cross=pspCross146(active.getWindow().getDecorView());
                    if(cross!=null&&cross.getWidth()>0&&cross.getHeight()>0){
                        cross.getLocationOnScreen(point);point[0]+=cross.getWidth()/2;point[1]+=cross.getHeight()/2;located.set(true);
                    }
                });
                check(located.get(),"PSP on-screen Cross control missing");
            }
            long down=android.os.SystemClock.uptimeMillis();boolean released=false;
            try{
                if(physical)check(pspPad146(active,device,android.view.KeyEvent.ACTION_DOWN,down),"PSP real-device event not consumed");
                else pspTouch146(android.view.MotionEvent.ACTION_DOWN,down,point);
                long[] pressed=pspCounters146(active);
                pspCheck146((pressed[1]&1)==1,"PSP Cross input did not reach Java bridge "+mode,active);
                System.out.println("PSP Cross reached bridge "+mode);
                long end=android.os.SystemClock.elapsedRealtime()+25000;
                while(!pspMarker146(marker,"FORJA-PSP-141\n")&&android.os.SystemClock.elapsedRealtime()<end)android.os.SystemClock.sleep(100);
                pspCheck146(pspMarker146(marker,"FORJA-PSP-141\n"),"PSP Cross input did not trigger guest save "+mode,active);
                System.out.println("PSP real guest save verified "+mode);
                long nextFrameDeadline=android.os.SystemClock.elapsedRealtime()+2000;
                while(pspCounters146(active)[2]<=pressed[2]&&android.os.SystemClock.elapsedRealtime()<nextFrameDeadline)android.os.SystemClock.sleep(50);
                pspCheck146(pspCounters146(active)[2]>pressed[2],"PSP gameplay loop stalled during Cross input "+mode,active);
            }finally{
                if(physical)released=pspPad146(active,device,android.view.KeyEvent.ACTION_UP,down);
                else{pspTouch146(android.view.MotionEvent.ACTION_UP,down,point);released=true;}
            }
            pspCheck146(released,"PSP gamepad release not consumed",active);
            pspCheck146(pspCounters146(active)[1]==0,"PSP Cross release left a stuck input "+mode,active);
            java.lang.reflect.Field lit=active.getClass().getDeclaredField("lit151");
            lit.setAccessible(true);
            long colorDeadline=android.os.SystemClock.elapsedRealtime()+10000;
            while(lit.getLong(active)==0&&android.os.SystemClock.elapsedRealtime()<colorDeadline)android.os.SystemClock.sleep(50);
            pspCheck146(lit.getLong(active)>0,"PSP guest only produced black frames "+mode,active);
            pspCheck146(pspGreen155(active),"PSP green guest frame missing from Android surface "+mode,active);
            java.lang.reflect.Field direct=active.getClass().getDeclaredField("direct155");
            direct.setAccessible(true);
            System.out.println("PASS PSP green Android surface "+mode+" direct presentations="+direct.getLong(active));
            java.util.concurrent.atomic.AtomicBoolean panel=new java.util.concurrent.atomic.AtomicBoolean();
            runOnMainSync(()->{
                active.onBackPressed();
                android.view.View rootView=active.getWindow().getDecorView();
                android.view.View resume=pspAction151(rootView,"Continuar");
                panel.set(resume!=null&&pspAction151(rootView,"Diagnóstico")!=null&&
                    pspAction151(rootView,"Configurações")!=null&&pspAction151(rootView,"Desempenho")!=null&&
                    pspAction151(rootView,"Vídeo por software")!=null&&pspAction151(rootView,"Salvar & Carregar")!=null&&resume.performClick());
            });
            pspCheck146(panel.get(),"PSP shared grid or resume action missing "+mode,active);
            String diagnostic=new String(java.nio.file.Files.readAllBytes(new File(context.getFilesDir(),"diagnostic-psp.txt").toPath()),java.nio.charset.StandardCharsets.UTF_8);
            check(diagnostic.contains("PPSSPP")&&diagnostic.contains("Em execução")&&!diagnostic.contains(fixture.getAbsolutePath()),"PSP diagnostic missing or private path leaked");
            System.out.println("PASS PSP visible guest, in-game diagnostic menu and resume "+mode);
            System.out.println("PSP input released; closing Activity "+mode);
            runOnMainSync(active::finish);long until=android.os.SystemClock.elapsedRealtime()+30000;
            while(PspTicket146.active()&&android.os.SystemClock.elapsedRealtime()<until)android.os.SystemClock.sleep(100);
            check(!PspTicket146.active()&&pspMarker146(marker,"FORJA-PSP-141\n"),"PSP Activity close with save preserved "+mode);
            String scope=RecoveryScope147.key(storage.root,lease.hash);
            File continued=new File(context.getFilesDir().getCanonicalFile(),"recovery/psp/"+scope+"/continue.state");
            check(continued.isFile()&&continued.length()>0,"PSP automatic checkpoint missing "+mode);
            String trusted=context.getSharedPreferences("psp-state-trust",0).getString("vault147."+scope,"");
            check(!trusted.isEmpty(),"PSP automatic checkpoint trust missing "+mode);
            System.out.println("PASS PSP Activity launch, "+mode+", real Memory Stick save and close; automatic checkpoint");
            if(physical){
                // Same vault and game identity, but new native session. The real
                // Activity must read and restore its own checkpoint, not just boot.
                lease=PspLaunch140.prepare(context.getCacheDir().getCanonicalFile(),fixture,()->false);
                ticket=PspTicket146.issue(lease,storage,root);
                java.util.concurrent.CountDownLatch reopened=new java.util.concurrent.CountDownLatch(1);
                java.util.concurrent.atomic.AtomicInteger resumedStatus=new java.util.concurrent.atomic.AtomicInteger();
                intent.putExtra("pspTicket146",ticket.token).putExtra("ready",new android.os.ResultReceiver(new android.os.Handler(android.os.Looper.getMainLooper())){
                    @Override protected void onReceiveResult(int code,Bundle b){resumedStatus.set(code);reopened.countDown();}
                });
                launched=startActivitySync(intent);Activity restored=launched;
                check(reopened.await(90,java.util.concurrent.TimeUnit.SECONDS)&&resumedStatus.get()==1,"PSP continuity reopen failed");
                java.lang.reflect.Method restoredMethod=restored.getClass().getDeclaredMethod("restoredContinuation148");
                restoredMethod.setAccessible(true);
                check(Boolean.TRUE.equals(restoredMethod.invoke(restored)),"PSP checkpoint not restored");
                long resumedDeadline=android.os.SystemClock.elapsedRealtime()+15000;
                while(pspCounters146(restored)[2]==0&&android.os.SystemClock.elapsedRealtime()<resumedDeadline)android.os.SystemClock.sleep(100);
                check(pspCounters146(restored)[2]>0,"PSP did not execute after restore");
                runOnMainSync(restored::finish);until=android.os.SystemClock.elapsedRealtime()+30000;
                while(PspTicket146.active()&&android.os.SystemClock.elapsedRealtime()<until)android.os.SystemClock.sleep(100);
                check(!PspTicket146.active()&&pspMarker146(marker,"FORJA-PSP-141\n"),"PSP restored session close lost save");
                System.out.println("PASS PSP Activity restores checkpoint and closes reopened session");
            }
        }finally{
            if(launched!=null){Activity active=launched;runOnMainSync(active::finish);}
            else if(ticket!=null)ticket.close();
            if(!PspTicket146.active()){if(lease!=null)lease.close();remove(root);}
        }
    }
    @Override public void onStart(){
        Bundle result=new Bundle();
        try{
            Context context=getTargetContext();
            if(storageRoute149){storageRoute149(context);result.putString("forja_block7","PASS");finish(Activity.RESULT_OK,result);return;}
            if(pspOnly){
                pspApp146(context);result.putString("forja_block7","PASS");finish(Activity.RESULT_OK,result);return;
            }
            if("seed".equals(reinstall112)||"verify".equals(reinstall112)||"upgrade".equals(reinstall112)||"upgrade119".equals(reinstall112)){
                if("upgrade119".equals(reinstall112))Reinstall112.verifyUpgrade119(context);
                else Reinstall112.run(context,"seed".equals(reinstall112),"upgrade".equals(reinstall112));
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
            storageRecovery121(context);
            firstLaunchStorage150(context);
            restoreConflicts109(context);
            centralProfiles122(context);
            externalControls147(context);
            liveData123(context);
            primaryRestore124(context);
            cachedBinding125(context);
            looseTranslation126(context);
            new com.mxlfall.forja.RetroAndroid(this).run();
            pspApp146(context);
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
            check(menu[6].equals(muted?"sound":"mute"),"Wrong audio icon next to controls");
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

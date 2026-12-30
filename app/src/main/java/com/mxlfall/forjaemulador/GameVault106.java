package com.mxlfall.forjaemulador;

import android.content.*;
import java.io.*;
import java.nio.file.Files;
import java.util.*;
import java.util.function.BooleanSupplier;
import org.json.*;
import static java.nio.charset.StandardCharsets.UTF_8;
import static com.mxlfall.forjaemulador.GameTree106.*;

/** A game has one external data directory. Its first owner remains valid when
 * the source changes URI. Never derive a private destination from a manifest. */
final class GameVault106 {
    final File home,conf,covers;
    final String sys,id,owner,displayName;
    String sha,currentSha,persistentId;
    final Context ctx;
    final BooleanSupplier stop;
    final Map<String,File> roots=new LinkedHashMap<>();
    private final Map<String,File> legacyPrivate=new LinkedHashMap<>();
    final List<String> controls=new ArrayList<>();
    final File index,identity153;
    final boolean flat153;
    private final CentralProfiles122 centralProfiles;
    private File legacyText147;
    private final Set<String> aliases=new HashSet<>();
    static JSONObject read(File f)throws Exception{
        if(!f.isFile())return new JSONObject();
        if(!LocalGameDiscovery121.safe(f)||f.length()>4194304)throw new IOException("Índice inválido");
        return new JSONObject(new String(Files.readAllBytes(f.toPath()),UTF_8));
    }
    static void write(File f,JSONObject o)throws Exception{
        byte[] b=o.toString().getBytes(UTF_8);
        if(b.length>4194304)throw new IOException("Índice muito grande");
        atomic(f,b);
    }
    /** Sanitize a display name for use as a directory name. */
    static String safeDirName(String name){
        if(name==null||name.trim().isEmpty())return "";
        String cleaned=name.replaceAll("[\\\\/:*?\"<>|\\p{Cntrl}]","_").trim();
        if(cleaned.isEmpty()||cleaned.equals(".")||cleaned.equals(".."))return "Jogo";
        while(cleaned.getBytes(UTF_8).length>160)cleaned=cleaned.substring(0,cleaned.offsetByCodePoints(cleaned.length(),-1));
        return cleaned;
    }
    // The user may prepare the cover layout before a game has ever run.
    // Adopt only an exact-name, unbound folder containing covers or empty
    // standard directories. Never claim another game's unindexed saves.
    static boolean coverOnly149(File folder)throws IOException{
        if(!LocalGameDiscovery121.safe(folder)||!folder.isDirectory())return false;
        File[] entries=folder.listFiles();
        if(entries==null)return false;
        for(File entry:entries){
            if(!LocalGameDiscovery121.safe(entry)||!entry.isDirectory())return false;
            if(entry.getName().equalsIgnoreCase("Capas")){
                File[] covers=entry.listFiles();
                if(covers==null)return false;
                for(File cover:covers)if(!LocalGameDiscovery121.safe(cover)||!cover.isFile()||
                    !cover.getName().matches("(?i)(capa|original|(?:capa_)?(?:1x1|3x4|4x3))\\.(png|jpe?g|webp)"))return false;
            }else{
                if(!Arrays.asList("Confs","Saves","Slots","Controles","Traduções").contains(entry.getName()))return false;
                File[] content=entry.listFiles();
                if(content==null||content.length!=0)return false;
            }
        }
        return true;
    }
    GameVault106(Context c,File console,String system,String gameId,String hash,BooleanSupplier cancel)throws Exception{
        this(c,console,system,gameId,hash,null,null,false,cancel);
    }
    GameVault106(Context c,File console,String system,String gameId,String hash,String displayName,BooleanSupplier cancel)throws Exception{
        this(c,console,system,gameId,hash,displayName,null,false,cancel);
    }
    GameVault106(Context c,File console,String system,String gameId,String hash,String displayName,String persistentId,boolean allowIdentityChange,BooleanSupplier cancel)throws Exception{
        this(c,console,libraryRoot122(console),system,gameId,hash,displayName,persistentId,allowIdentityChange,cancel);
    }
    private static File libraryRoot122(File console){
        for(File parent=console.getParentFile();parent!=null;parent=parent.getParentFile())
            if(LocalGameDiscovery121.library109(parent.getName()))return parent;
        return console.getParentFile(); // isolated test vaults
    }
    GameVault106(Context c,File console,File libraryRoot,String system,String gameId,String hash,String displayName,String persistentId,boolean allowIdentityChange,BooleanSupplier cancel)throws Exception{
        this(c,console,libraryRoot,system,gameId,hash,displayName,persistentId,allowIdentityChange,false,cancel);
    }
    static final class Unopened extends IOException {
        Unopened(){super("Pasta de dados vinculada não localizada. Confira a .Forja.");}
    }
    // Older vaults keep their original layout. New identity and recovery
    // records are independent of optional user configuration.
    static File metadata(File home)throws IOException{
        File legacy=child(home,"Confs"),meta=child(home,".forja-meta");
        if(child(legacy,"identidade.json").exists()){
            if(child(meta,"identidade.json").exists())throw new IOException("Identidade ambígua");
            return legacy;
        }
        return meta;
    }
    // The recognition file selects the layout. Never infer it from an
    // empty/missing save directory or silently mix two generations.
    static File identity153(File home)throws IOException{
        File current=child(home,"identidade.json"),older=child(metadata(home),"identidade.json");
        if(current.exists()&&older.exists())throw new IOException("Identidade ambígua");
        return older.exists()?older:current;
    }
    // When a previously bound folder disappears or changes identity, only
    // rebind to a verified existing vault; never silently start empty data.
    GameVault106(Context c,File console,File libraryRoot,String system,String gameId,String hash,String displayName,String persistentId,boolean allowIdentityChange,boolean existingOnly,BooleanSupplier cancel)throws Exception{
        ctx=c;sys=system;id=gameId;sha=hash;currentSha=hash;stop=cancel;
        this.displayName=safeDirName(displayName);
        boolean explicit=persistentId!=null&&!persistentId.isEmpty();
        this.persistentId=explicit?persistentId:id;
        if(!sys.matches("[a-z0-9]{1,16}")||!id.startsWith("saf53:"+sys+":content://")||id.length()>8192||!sha.matches("[0-9a-f]{64}")||!validPersistent(this.persistentId,sys))throw new IOException();
        boolean change=allowIdentityChange&&explicit;
        String requestedSha=hash;
        String defaultOwner=explicit&&persistentId.startsWith("saf53:"+sys+":")?persistentId:id;
        File data=existingOnly?LocalGameDiscovery121.existingDirectory(console,DATA):directory(console,DATA);
        if(data==null)throw new Unopened();
        String legacy="Jogo-"+key(sys+"\n"+id);
        File preferred=child(data,legacy),match=null;
        File[] dirs=data.listFiles();
        if(dirs==null||dirs.length>6000)throw new IOException();
        for(File f:dirs){
            check(stop);
            if(!LocalGameDiscovery121.safe(f)||!f.isDirectory())continue;
            JSONObject b;
            try{
                File binding=identity153(f);
                if(!binding.exists())continue;
                b=read(binding);
            }catch(IOException|JSONException broken){
                if(f.equals(preferred)||f.getName().equalsIgnoreCase(this.displayName)
                        ||f.getName().endsWith("-"+sha.substring(0,12)))
                    throw new IOException("Identidade de jogo ilegível",broken);
                continue;
            }
            String boundSha=b.optString("sha256"),boundOwner=b.optString("owner",id),boundPersistent=b.optString("persistentId",boundOwner);
            boolean sameSystem=sys.equals(b.optString("system")),sameContent=sameSystem&&requestedSha.equals(boundSha),samePersistent=sameSystem&&this.persistentId.equals(boundPersistent);
            boolean sameLocation=sameSystem&&identityLocation106(b,id,this.persistentId);
            if(explicit&&sameSystem&&b.has("persistentId")&&samePersistent&&b.has("sha256")&&!identityHash106(boundSha))throw new IOException("Identidade ambígua");
            // Legacy vaults (pre-1.1.7) have no persistentId. Match them by
            // location or content and migrate in place instead of creating a
            // duplicate folder when the content hash changes after an update.
            boolean legacyVault=sameSystem&&!b.has("persistentId")&&(sameLocation||!explicit&&sameContent);
            if(explicit&&sameSystem&&b.has("persistentId")&&!boundPersistent.equals(this.persistentId)&&(sameContent||sameLocation))throw new IOException("Identidade ambígua");
            if(explicit&&sameSystem&&!b.has("persistentId")&&sameContent&&!sameLocation)throw new IOException("Identidade ambígua");
            if(sameSystem&&(sameContent||change&&samePersistent||legacyVault&&explicit)){
                if(!identityHash106(boundSha))throw new IOException("Hash da identidade existente ausente ou inválido");
                if(match!=null&&!match.equals(f))throw new IOException("Identidade ambígua");
                match=f;sha=boundSha;
                if(!explicit)this.persistentId=boundPersistent;
            }else if(explicit&&change&&sameLocation&&!sameContent)throw new IOException("Identidade ambígua");
            else if(explicit&&samePersistent&&!sameContent&&!change)throw new IOException("Conflito de versões");
            else if(f.equals(preferred))preferred=child(data,"Jogo-"+key(sys+"\n"+id+"\n"+requestedSha));
        }
        if(existingOnly&&match==null)throw new Unopened();
        File target=preferred;
        if(match==null&&!this.displayName.isEmpty()){
            File named=child(data,this.displayName);
            if(!named.exists()||coverOnly149(named))target=named;
            else {
                File distinct=child(data,this.displayName+"-"+sha.substring(0,12));
                if(!distinct.exists())target=distinct;
            }
            if(preferred.exists())target=preferred;
        }
        home=directory(data,(match==null?target:match).getName());
        conf=directory(home,metadata(home).getName());covers=directory(home,"Capas");
        directory(home,"Saves");directory(home,"Slots");
        File binding=identity153=identity153(home);
        flat153=binding.getParentFile().equals(home);
        File engineRoot=flat153?conf:child(home,"Saves");
        JSONObject b=read(binding);
        if(b.length()>0&&(!sha.equals(b.optString("sha256"))||!sys.equals(b.optString("system"))))throw new IOException("Conflito de versões");
        owner=b.optString("owner",defaultOwner);
        if(!owner.startsWith("saf53:"+sys+":content://")||owner.length()>8192)throw new IOException();
        String boundPersistent=b.optString("persistentId",owner);
        if(!validPersistent(boundPersistent,sys))throw new IOException();
        if(!explicit)this.persistentId=boundPersistent;
        if(explicit&&b.has("persistentId")&&!boundPersistent.equals(this.persistentId)&&!sha.equals(b.optString("sha256")))throw new IOException("Conflito de versões");
        JSONObject aliases=b.optJSONObject("aliases");
        if(aliases==null)aliases=new JSONObject();
        boolean changed=b.length()==0||!b.has("owner");
        if(!aliases.has(key(id))){aliases.put(key(id),id);changed=true;}
        else if(!id.equals(aliases.optString(key(id))))throw new IOException("Alias de identidade inválido");
        if(explicit&&!this.persistentId.equals(boundPersistent))changed=true;
        if(changed){
            if(explicit||b.has("persistentId"))b.put("persistentId",this.persistentId);
            write(binding,b.put("system",sys).put("sha256",sha).put("owner",owner).put("aliases",aliases).put("displayName",this.displayName));
        }
        for(Iterator<String> it=aliases.keys();it.hasNext();){
            String name=it.next(),value=aliases.getString(name);
            if(value.startsWith("saf53:"+sys+":content://")&&name.equals(key(value)))this.aliases.add(value);
        }
        index=child(conf,"arquivos.json");
        String uri=id.substring(("saf53:"+sys+":").length()),ownerUri=owner.substring(("saf53:"+sys+":").length());
        File files=c.getFilesDir().getCanonicalFile();
        if(sys.equals("vn")||sys.equals("rpgm")){
            String digest=key(sys+"\n"+(sys.equals("vn")?owner:ownerUri));
            legacyPrivate.put("pc",new File(files,sys+"-data/"+digest));
            roots.put("pc",child(engineRoot,sys.equals("vn")?"RenPy":"RPG Maker"));
            legacyText147=new File(files,"translation-data/"+sys+"/"+key(sys+"\n"+ownerUri));
            roots.put("text",child(child(home,"Traduções"),"Ativas"));
            controls.add(key(ownerUri));
            for(String name:new String[]{"Visual Novel","RPG Maker XP","RPG Maker VX","RPG Maker VX Ace","RPG Maker"})
                controls.add(UUID.nameUUIDFromBytes((name+"\n"+ownerUri).getBytes(UTF_8)).toString());
        }else if(ScanRules.isCartridgeSystem(sys)){
            legacyPrivate.put("cart",new File(files,"cartridges/"+sys+"/"+sha));
            roots.put("cart",child(engineRoot,"Retro"));
            controls.add(UUID.nameUUIDFromBytes((sys+"\n"+id).getBytes(UTF_8)).toString());
        }else if("psp".equals(sys)){
            // PSP is not a cartridge SRAM file and must never use Retro.
            // No automatic migration of data from abandoned PSP experiments.
            roots.put("psp",child(engineRoot,PspStorage140.ROOT));
            controls.add(UUID.nameUUIDFromBytes((sys+"\n"+id).getBytes(UTF_8)).toString());
        }
        centralProfiles=new CentralProfiles122(libraryRoot,new File(files,"control-profiles"),stop);
        roots.put("profiles",centralProfiles.activeDir147());
        verifyBinding125();
    }
    // Only after restoration: pre-creating an empty live generation would
    // prevent the conservative migration of existing private saves.
    File prepareEngineStorage139()throws IOException{
        verifyBinding125();
        File target=roots.get("psp".equals(sys)?"psp":ScanRules.isCartridgeSystem(sys)?"cart":"pc");
        if(target==null)throw new IOException("Motor de saves indisponível");
        File checked=directory(target.getParentFile(),target.getName());
        LocalGameDiscovery121.verifyWritable139(checked);
        if(roots.containsKey("text")&&roots.get("text").exists())prepareText147();
        if(controlsDir147().exists())LocalGameDiscovery121.verifyWritable139(controlsDir147());
        if("psp".equals(sys))PspStorage140.prepare(checked);
        verifyBinding125();
        return checked;
    }
    /** A cached path is not proof of ownership. Re-read the small identity
     * record before access/publication, including during a live checkpoint. */
    void verifyBinding125()throws IOException{
        check(stop);
        try{
            if(!home.isDirectory()||!conf.isDirectory()||!LocalGameDiscovery121.safe(home)||!LocalGameDiscovery121.safe(conf)||
                Files.isSymbolicLink(home.toPath())||Files.isSymbolicLink(conf.toPath()))throw new IOException("Pasta de dados mudou");
            File binding=identity153(home);
            if(!binding.equals(identity153))throw new IOException("Identidade do jogo movida");
            if(!binding.isFile())throw new IOException("Identidade do jogo ausente");
            JSONObject b=read(binding),linked=b.optJSONObject("aliases");
            if(!sys.equals(b.optString("system"))||!sha.equals(b.optString("sha256"))||!owner.equals(b.optString("owner"))||
                !persistentId.equals(b.optString("persistentId",owner))||linked==null||!id.equals(linked.optString(key(id))))
                throw new IOException("Identidade da pasta de dados mudou");
            // Aliases may have been added by a confirmed move or removed in
            // another installation. Do not keep obsolete authorizations.
            Set<String> verified=new HashSet<>();
            for(Iterator<String> it=linked.keys();it.hasNext();){
                String name=it.next(),value=linked.optString(name,"");
                if(value.length()<=8192&&value.startsWith("saf53:"+sys+":content://")&&name.equals(key(value)))verified.add(value);
            }
            aliases.clear();aliases.addAll(verified);
        }catch(InterruptedIOException cancelled){throw cancelled;}
        catch(IOException invalid){throw invalid;}
        catch(Exception invalid){throw new IOException("Identidade da pasta de dados ilegível",invalid);}
    }
    static boolean validPersistent(String value,String system){
        return value!=null&&value.length()>=8&&
            (value.length()<=8192&&value.startsWith("saf53:"+system+":content://")||
             value.length()<=256&&value.matches("forja-[A-Za-z0-9-]+"));
    }
    static boolean identityHash106(String value){
        return value!=null&&value.matches("[0-9a-f]{64}");
    }
    // An Android tree grant can change without the underlying document moving.
    // Compare only the exact ExternalStorage document id for PC game URIs,
    // never a similar name or an equal content hash.
    private static boolean samePcDocument121(String left,String right){
        if(left.equals(right))return true;
        for(String system:new String[]{"vn","rpgm"}){
            String prefix="saf53:"+system+":";
            if(!left.startsWith(prefix)||!right.startsWith(prefix))continue;
            try{
                android.net.Uri a=android.net.Uri.parse(left.substring(prefix.length()));
                android.net.Uri b=android.net.Uri.parse(right.substring(prefix.length()));
                if("content".equals(a.getScheme())&&"content".equals(b.getScheme())&&
                    "com.android.externalstorage.documents".equals(a.getAuthority())&&a.getAuthority().equals(b.getAuthority()))
                    return android.provider.DocumentsContract.getDocumentId(a).equals(android.provider.DocumentsContract.getDocumentId(b));
            }catch(RuntimeException invalid){return false;}
        }
        return false;
    }
    static boolean identityLocation106(JSONObject binding,String id,String persistent){
        String owner=binding.optString("owner","");
        if(samePcDocument121(id,owner)||persistent!=null&&!persistent.isEmpty()&&persistent.equals(owner))return true;
        JSONObject aliases=binding.optJSONObject("aliases");
        if(aliases==null)return false;
        String currentAlias=aliases.optString(key(id),"");
        if(aliases.has(key(id))&&id.equals(currentAlias))return true;
        String persistentAlias=persistent==null?"":aliases.optString(key(persistent),"");
        if(persistent!=null&&!persistent.isEmpty()&&persistent.equals(persistentAlias))return true;
        for(Iterator<String> it=aliases.keys();it.hasNext();){
            String value=aliases.optString(it.next(),"");
            if(samePcDocument121(id,value)||persistent!=null&&!persistent.isEmpty()&&persistent.equals(value))return true;
        }
        return false;
    }
    String bucket(String scope,String rel){
        if(scope.equals("profiles"))return "Confs";
        if(scope.equals("text"))return "Traduções";
        if(flat153&&BackupNames152.internal153(scope,rel))return ".forja-meta";
        return rel.startsWith("slot-")||rel.startsWith("Slots/")||rel.contains("/Slots/")||rel.matches("continue(-[0-9a-f]{64})?\\.state")?"Slots":"Saves";
    }
    private String prefName109(int i){
        if(i<0)return "forja-console-v1";
        return prefName109(i,controls.get(i/2));
    }
    private String prefName109(int i,String scope){
        return i<0?"forja-console-v1":(i%2==0?"forja-touch-v1-":"forja-pad-v1-")+scope;
    }
    private File prefFile109(int i)throws IOException{
        return VaultPrefs109.file(ctx,prefName109(i));
    }
    private boolean realPreferenceFiles109()throws IOException{
        return ctx.getFilesDir().getCanonicalFile().equals(new File(ctx.getApplicationInfo().dataDir,"files").getCanonicalFile());
    }
    /** Only private save/config trees and committed preference files are polled.
     * Names, sizes and high-resolution attributes detect writes; verification
     * of the actual bytes is still performed by backup before publishing. */
    String snapshot109(Set<File> directories)throws Exception{
        verifyBinding125();
        StringBuilder key=new StringBuilder();
        for(Map.Entry<String,File> root:roots.entrySet()){
            File base=root.getValue();
            watchParent109(base,directories);
            key.append(root.getKey()).append(':').append(base.exists()).append('\n');
            if(!base.exists())continue;
            if("vn".equals(sys)&&"pc".equals(root.getKey()))
                for(String engine:new String[]{"RenPy7","RenPy8"})
                    key.append(engine).append(':').append(child(base,engine).exists()).append('\n');
            for(File file:new GameTree106(base,stop).items){
                if(file.isDirectory()){if(directories!=null)directories.add(file);continue;}
                if(capturable109(root.getKey(),rel109(base,file)))
                    stamp109(key,base,file);
            }
        }
        if(realPreferenceFiles109())for(int i=-1;i<controls.size()*2;i++){
            File pref=prefFile109(i);watchParent109(pref,directories);
            if(VaultPrefs109.pending(pref).exists())throw new IOException("Preferências em gravação");
            if(pref.exists())stamp109(key,pref.getParentFile(),pref);
        }else{
            JSONObject controls=new JSONObject();preferences(controls,false);
            key.append(controls.toString());
        }
        return GameTree106.key(key.toString());
    }
    private static String rel109(File root,File file){return file.getPath().substring(root.getPath().length()+1);}
    private static void watchParent109(File f,Set<File> dirs)throws IOException{
        if(dirs==null)return;
        File parent=f.getParentFile();
        while(parent!=null&&!parent.isDirectory())parent=parent.getParentFile();
        if(parent!=null&&LocalGameDiscovery121.safe(parent))dirs.add(parent);
    }
    private static void stamp109(StringBuilder key,File base,File file)throws IOException{
        java.nio.file.attribute.BasicFileAttributes attrs=Files.readAttributes(file.toPath(),java.nio.file.attribute.BasicFileAttributes.class,java.nio.file.LinkOption.NOFOLLOW_LINKS);
        if(!attrs.isRegularFile()||!LocalGameDiscovery121.safe(file))throw new IOException("Arquivo de dados inválido");
        key.append(rel109(base,file)).append('\0').append(attrs.size()).append('\0').append(attrs.lastModifiedTime()).append('\0').append(attrs.fileKey()).append('\n');
        if(key.length()>16777216)throw new IOException("Inventário muito grande");
    }
    boolean tracks109(File file){
        String path=file.getAbsolutePath();
        for(Map.Entry<String,File> root:roots.entrySet()){
            String prefix=root.getValue().getAbsolutePath()+File.separator;
            if(path.startsWith(prefix)&&capturable109(root.getKey(),path.substring(prefix.length())))return true;
        }
        try{if(realPreferenceFiles109())for(int i=-1;i<controls.size()*2;i++)if(path.equals(prefFile109(i).getAbsolutePath()))return true;}
        catch(IOException ignored){}
        return false;
    }
    private static final String RESTORE_CONFLICTS109="conflitos-restauracao.json";
    private String restoreGeneration108="";
    private static final class RestoreConflict109 extends IOException{
        final String scope,path,reason,generation;
        RestoreConflict109(String scope,String path,String reason,String generation){
            super("Conflito de restauração: "+scope+"/"+path);this.scope=scope;this.path=path;this.reason=reason;this.generation=generation;
        }
    }
    private JSONObject restoreConflictJournal108()throws Exception{
        JSONObject journal=read(child(conf,RESTORE_CONFLICTS109));
        if(journal.length()==0)return new JSONObject().put("version",1).put("conflicts",new JSONArray());
        if(journal.optInt("version")!=1||journal.optJSONArray("conflicts")==null)throw new IOException("Registro de conflitos inválido");
        return journal;
    }
    private RestoreConflict109 restoreConflict108(String scope,String path,String reason,boolean register)throws Exception{
        if(register){
            verifyBinding125();
            JSONObject journal=restoreConflictJournal108();JSONArray rows=journal.getJSONArray("conflicts");
            boolean present=false;
            for(int i=0;i<rows.length();i++){
                JSONObject old=rows.getJSONObject(i);
                if(sha.equals(old.optString("sha256"))&&restoreGeneration108.equals(old.optString("generation"))&&scope.equals(old.optString("scope"))&&path.equals(old.optString("path"))&&reason.equals(old.optString("reason"))){present=true;break;}
            }
            if(!present){
                if(rows.length()>=256)throw new IOException("Registro de conflitos cheio");
                rows.put(new JSONObject().put("scope",scope).put("path",path).put("reason",reason)
                    .put("sha256",sha).put("persistentId",persistentId).put("generation",restoreGeneration108).put("checked",System.currentTimeMillis()));
                write(child(conf,RESTORE_CONFLICTS109),journal);
            }
        }
        return new RestoreConflict109(scope,path,reason,restoreGeneration108);
    }
    JSONObject restoreConflicts109()throws Exception{return restoreConflictJournal108();}
    private Object preferenceValue109(JSONArray pair)throws Exception{
        if(pair.length()!=2)throw new IOException("Preferência inválida");
        switch(pair.getString(0)){
            case "Integer":return pair.getInt(1);
            case "Long":return pair.getLong(1);
            case "Boolean":return pair.getBoolean(1);
            case "Float":return (float)pair.getDouble(1);
            case "String":return pair.getString(1);
            case "StringSet":{
                JSONArray array=pair.getJSONArray(1);Set<String> strings=new HashSet<>();
                for(int i=0;i<array.length();i++){
                    Object item=array.get(i);if(!(item instanceof String))throw new IOException("Preferência de conjunto inválida");
                    strings.add((String)item);
                }
                return strings;
            }
            default:throw new IOException("Tipo de preferência incompatível");
        }
    }
    private boolean activeControl147(int i)throws IOException{
        if(i<0)return false;
        File dir=child(child(home,"Controles"),"Ativos");
        File file=child(dir,i%2==0?"touch.json":"pad.json");
        return file.isFile()||child(dir,file.getName()+".bak").isFile();
    }
    private void checkPreferences108(JSONObject state,boolean register,boolean preferCurrent)throws Exception{
        String prefix=sys+"."+sha+".";
        for(int i=-1;i<controls.size()*2;i++){
            if(activeControl147(i))continue;
            JSONObject values=state.optJSONObject(String.valueOf(i));if(values==null)continue;
            Map<String,Object> expected=new HashMap<>();
            for(Iterator<String> it=values.keys();it.hasNext();){
                String k=it.next();if((i<0&&!k.startsWith(prefix))||k.length()>300)continue;
                expected.put(k,preferenceValue109(values.getJSONArray(k)));
            }
            boolean real=realPreferenceFiles109();
            Map<String,?> disk=real?VaultPrefs109.read(prefFile109(i)):null;
            SharedPreferences p=ctx.getSharedPreferences(prefName109(i),real?Context.MODE_MULTI_PROCESS:Context.MODE_PRIVATE);
            if(real&&!p.getAll().equals(disk))throw new IOException("Preferências locais ainda não sincronizadas");
            Map<String,?> stored=real?disk:p.getAll();Map<String,Object> current=new HashMap<>();
            for(Map.Entry<String,?> entry:stored.entrySet()){
                if(i<0&&!entry.getKey().startsWith(prefix))continue;
                current.put(entry.getKey(),entry.getValue());
            }
            if(current.equals(expected))continue;
            if(!current.isEmpty()&&!preferCurrent)throw restoreConflict108("preferences",String.valueOf(i),"Preferência local diverge do backup",register);
        }
    }
    private void preferences(JSONObject state,boolean restore)throws Exception{preferences(state,restore,false);}
    private void preferences(JSONObject state,boolean restore,boolean preferCurrent)throws Exception{
        if(restore)checkPreferences108(state,true,preferCurrent);
        for(int i=-1;i<controls.size()*2;i++){
            String prefix=sys+"."+sha+".";
            String name=prefName109(i);
            String index=String.valueOf(i);
            if(restore){
                if(activeControl147(i))continue;
                JSONObject values=state.optJSONObject(index);
                if(values==null)continue;
                boolean real=realPreferenceFiles109();
                Map<String,?> disk=real?VaultPrefs109.read(prefFile109(i)):null;
                if(real){
                    boolean missing=false;
                    for(Iterator<String> it=values.keys();it.hasNext();){
                        String k=it.next();
                        if(!disk.containsKey(k)&&(i>=0||k.startsWith(prefix))&&k.length()<=300){missing=true;break;}
                    }
                    if(!missing)continue;
                }
                // Ask Android to reload the preference cache, and verify it
                // against the committed on-disk map before editing any key.
                SharedPreferences p=ctx.getSharedPreferences(name,real?Context.MODE_MULTI_PROCESS:Context.MODE_PRIVATE);
                if(real&&!p.getAll().equals(disk))throw new IOException("Preferências locais ainda não sincronizadas");
                // The active game's existing settings are authoritative during
                // normal use. Never mix missing keys from an older generation into
                // an already populated group. Explicit restoration remains strict.
                if(preferCurrent){
                    boolean populated=false;
                    for(String k:p.getAll().keySet())if(i>=0||k.startsWith(prefix)){populated=true;break;}
                    if(populated)continue;
                }
                SharedPreferences.Editor edit=p.edit();
                for(Iterator<String> it=values.keys();it.hasNext();){
                    String k=it.next();
                    if(p.contains(k)||(i<0&&!k.startsWith(prefix))||k.length()>300)continue;
                    JSONArray pair=values.getJSONArray(k);
                    switch(pair.getString(0)){
                        case "Integer":edit.putInt(k,pair.getInt(1));break;
                        case "Long":edit.putLong(k,pair.getLong(1));break;
                        case "Boolean":edit.putBoolean(k,pair.getBoolean(1));break;
                        case "Float":edit.putFloat(k,(float)pair.getDouble(1));break;
                        case "String":edit.putString(k,pair.getString(1));break;
                        case "StringSet":{
                            JSONArray array=pair.getJSONArray(1);
                            Set<String> strings=new HashSet<>();
                            for(int j=0;j<array.length();j++){
                                Object item=array.get(j);
                                if(!(item instanceof String))throw new IOException("Preferência de conjunto inválida");
                                strings.add((String)item);
                            }
                            edit.putStringSet(k,strings);
                            break;
                        }
                    }
                }
                if(!edit.commit())throw new IOException("Não foi possível restaurar preferências");
            }else{
                JSONObject obj=new JSONObject();
                Map<String,?> values=realPreferenceFiles109()?VaultPrefs109.read(prefFile109(i)):ctx.getSharedPreferences(name,Context.MODE_PRIVATE).getAll();
                for(Map.Entry<String,?> e:values.entrySet()){
                    if(i<0&&!e.getKey().startsWith(prefix))continue;
                    Object v=e.getValue();
                    if(v instanceof Set<?>){
                        // Preserve the typed set, including empty sets, deterministically.
                        List<String> strings=new ArrayList<>();
                        for(Object item:(Set<?>)v){
                            if(!(item instanceof String))throw new IOException("Preferência de conjunto inválida");
                            strings.add((String)item);
                        }
                        Collections.sort(strings);
                        obj.put(e.getKey(),new JSONArray().put("StringSet").put(new JSONArray(strings)));
                    }else if(v instanceof Integer||v instanceof Long||v instanceof Boolean||v instanceof Float||v instanceof String){
                        obj.put(e.getKey(),new JSONArray().put(v.getClass().getSimpleName()).put(v));
                    }else if(v!=null)throw new IOException("Tipo de preferência incompatível");
                }
                if(obj.length()>0)state.put(index,obj);
            }
        }
    }
    static boolean allowed(String scope,String rel){
        if(scope.equals("profiles"))return rel.equals("library.json");
        if(scope.equals("psp"))return PspStorage140.backupPath(rel);
        if(scope.equals("cart"))return rel.equals("pcsx-card2.mcd")||rel.matches("cart\\.(sram|rtc)|continue(-[0-9a-f]{64})?\\.state|slot-[1-7](\\.current|-[0-9a-f-]{36}\\.(state|png))");
        return !rel.endsWith("checkpoint.flag")&&!rel.endsWith(".partial")&&!rel.endsWith(".lock")&&!rel.endsWith(".tmp")&&!rel.startsWith(".");
    }
    // A legacy manifest may already contain temporary files; keep it readable,
    // but do not admit new working files into the verified snapshot.
    private static boolean sessionLog152(String scope,String rel){
        return scope.equals("pc")&&rel.matches("RenPy[78]/logs/(startup|progress|traceback|error|log)\\.txt");
    }
    private static boolean capturable109(String scope,String rel){
        if(!allowed(scope,rel)||rel.endsWith(".part"))return false;
        // Session diagnostics are recreated on launch and do not carry progress.
        if(sessionLog152(scope,rel))return false;
        for(String segment:rel.split("/"))if(segment.startsWith(".forja-")||segment.startsWith(".restore-"))return false;
        return true;
    }
    boolean alias(String identity){return aliases.contains(identity)||owner.equals(identity)||persistentId.equals(identity);}
    private String profileKey(String system,String gameId){
        String uri=gameId.substring(("saf53:"+sys+":").length());
        String key=system.equals("RPG Maker MV")||system.equals("RPG Maker MZ")?key(uri):
            UUID.nameUUIDFromBytes((system+"\n"+(sys.equals("vn")||sys.equals("rpgm")?uri:gameId)).getBytes(UTF_8)).toString();
        return system+"\n"+key;
    }
    // Keep the original assignment and never replace another explicit selection.
    private void aliasProfiles()throws Exception{
        File folder=roots.get("profiles"),file=child(folder,"library.json");
        if(aliases.size()<2||!file.isFile())return;
        try(RandomAccessFile lock=new RandomAccessFile(child(folder,"library.lock"),"rw");
            java.nio.channels.FileLock held=lock.getChannel().lock()){
            byte[] committed=centralProfiles.privateBytes(file);
            if(committed==null)return;
            JSONObject library=new JSONObject(new String(committed,UTF_8)),links=library.optJSONObject("links");
            if(links==null)return;
            String[] systems=sys.equals("vn")?new String[]{"Visual Novel"}:sys.equals("rpgm")?
                new String[]{"RPG Maker XP","RPG Maker VX","RPG Maker VX Ace","RPG Maker MV","RPG Maker MZ"}:new String[]{sys};
            boolean changed=false;
            for(String system:systems){
                String target=profileKey(system,id);
                Set<String> from=new HashSet<>();
                for(String origin:aliases){
                    String name=profileKey(system,origin);
                    if(links.has(name))from.add(links.getString(name));
                }
                if(from.size()>1)throw new IOException("Perfis ambíguos");
                if(links.has(target)){
                    if(from.size()==1&&!from.contains(links.getString(target)))throw new IOException("Conflito de perfil");
                    continue;
                }
                if(from.size()==1){
                    if(links.length()>=10000)throw new IOException("Limite de vínculos de perfis atingido");
                    links.put(target,from.iterator().next());changed=true;
                }
            }
            if(changed){
                byte[] updated=library.toString().getBytes(UTF_8);
                if(updated.length>8*1024*1024)throw new IOException("Biblioteca de perfis muito grande");
                centralProfiles.restorePrivate(file,updated);
            }
        }
    }
    private void aliasControls()throws Exception{
        if((!ScanRules.isCartridgeSystem(sys)&&!"psp".equals(sys))||aliases.size()<2||controls.isEmpty())return;
        String target=controls.get(0);
        Set<String> origins=new HashSet<>();
        for(String alias:aliases){
            if(alias.equals(id))continue;
            String scope=UUID.nameUUIDFromBytes((sys+"\n"+alias).getBytes(UTF_8)).toString();
            if(!scope.equals(target))origins.add(scope);
        }
        List<JSONObject> groups=new ArrayList<>();
        for(String origin:origins)for(int i=0;i<controls.size()*2;i++){
            String oldName=prefName109(i,origin),newName=prefName109(i,target);
            if(oldName.equals(newName))continue;
            JSONObject group=RootMigrationPrefsAndroid109.prepareControlCopy(ctx,oldName,newName);
            if(group.getJSONObject("values").length()>0)groups.add(group);
        }
        for(JSONObject group:groups)RootMigrationPrefsAndroid109.applyControlCopy(ctx,group);
    }
    // Ren'Py 7 and 8 use distinct private directories. An existing Ren'Py 7
    // save must not block restoration of an entirely absent Ren'Py 8 data set.
    private String generation108(String scope,String rel){
        if(sys.equals("vn")&&scope.equals("pc")){
            for(String engine:new String[]{"RenPy7","RenPy8"})if(rel.startsWith(engine+"/"))return scope+"/"+engine;
        }
        return scope;
    }
    private Set<String> liveDirect123()throws Exception{
        Set<String> live=new HashSet<>();
        File marker=directMarker110();
        if(!marker.exists())return live;
        if(!sha.equals(read(marker).optString("sha256")))throw new IOException("Migração de saves divergente");
        for(String scope:new String[]{"cart","pc","psp"}){
            File base=roots.get(scope);
            if(base==null)continue;
            if(scope.equals("pc")&&sys.equals("vn")){
                if(base.exists()&&(!LocalGameDiscovery121.safe(base)||!base.isDirectory()))throw new IOException("Pasta de saves inválida");
                for(String engine:new String[]{"RenPy7","RenPy8"}){
                    File target=child(base,engine);
                    if(directDirectory123(target))live.add("pc/"+engine);
                }
            }else if(directDirectory123(base))live.add(scope);
        }
        if(roots.containsKey("text")&&child(conf,"traducao-direta-147.json").isFile()&&directDirectory123(roots.get("text")))live.add("text");
        return live;
    }
    private boolean directDirectory123(File target)throws IOException{
        if(!target.exists())return false;
        if(!LocalGameDiscovery121.safe(target)||!target.isDirectory()||
            !LocalGameDiscovery121.within(home,target))throw new IOException("Pasta de saves inválida");
        return true;
    }
    private String directGeneration123(String scope,String prefix){
        if(scope.equals("pc")&&sys.equals("vn"))
            return prefix.equals("RenPy7/")||prefix.equals("RenPy8/")?"pc/"+prefix.substring(0,prefix.length()-1):"";
        return scope;
    }
    private boolean occupied108(String scope,File target)throws IOException{
        if(!target.exists())return false;
        if(!LocalGameDiscovery121.safe(target)||!target.isDirectory())throw new IOException("Destino privado inválido");
        if(scope.equals("profiles"))return new File(target,"library.json").exists();
        String[] entries=target.list();
        if(entries==null)throw new IOException("Destino privado inacessível");
        return entries.length>0;
    }
    private boolean restoreRequired108(String scope,String rel)throws IOException{
        File target=roots.get(scope);
        if(sys.equals("vn")&&scope.equals("pc")&&occupied108(scope,target)){
            for(String engine:new String[]{"RenPy7","RenPy8"})
                if(rel.startsWith(engine+"/"))return !occupied108(scope,child(target,engine));
            return false;
        }
        return !occupied108(scope,target);
    }
    private File stored152(JSONObject item)throws Exception{
        String bucket=bucket(item.getString("scope"),item.getString("path"));
        return VnLaunchSource.within(home,bucket+"/"+BackupNames152.leaf(item));
    }
    private Map<String,String> expectedRestore108(JSONArray list,String scope,String prefix,boolean verify)throws Exception{
        Map<String,String> expected=new LinkedHashMap<>();
        for(int i=0;i<list.length();i++){
            JSONObject item=list.getJSONObject(i);if(!scope.equals(item.getString("scope")))continue;
            String rel=item.getString("path");if(!rel.startsWith(prefix))continue;
            String hash=item.getString("hash");if(!allowed(scope,rel)||!hash.matches("[a-f0-9]{64}"))throw new IOException();
            if(verify){File stored=stored152(item);if(!hash.equals(sha(stored,stop)))throw new IOException("Cópia externa inválida");}
            String name=rel.substring(prefix.length());if(expected.containsKey(name))throw new IOException("Índice de restauração ambíguo");
            expected.put(name,hash);
        }
        return expected;
    }
    private boolean restoreScopeNeeded108(JSONArray list,String scope,File target,String prefix,boolean register,Set<String> live)throws Exception{
        if(live.contains(directGeneration123(scope,prefix))){
            if(!directDirectory123(target))throw new IOException("Pasta de saves mudou durante a leitura");
            // Validate the filesystem structure without comparing current
            // saves against stale checkpoint hashes. Never overwrite a live tree.
            new GameTree106(target,stop);
            return false;
        }
        if(!occupied108(scope,target))return true;
        Map<String,String> expected=expectedRestore108(list,scope,prefix,true);if(expected.isEmpty())return false;
        GameTree106 tree=new GameTree106(target,stop);Map<String,String> actual=new HashMap<>();
        for(File file:tree.items)if(file.isFile()){
            String rel=tree.relative(file);if(!capturable109(scope,rel))continue;
            actual.put(rel,sha(file,stop));
        }
        if(!actual.keySet().equals(expected.keySet()))throw restoreConflict108(scope,prefix,"Escopo ocupado diverge do backup",register);
        for(Map.Entry<String,String> entry:expected.entrySet())if(!entry.getValue().equals(actual.get(entry.getKey())))
            throw restoreConflict108(scope,prefix,"Arquivo de destino diverge do backup",register);
        return false;
    }
    private void preflightRestore108(JSONArray list,JSONObject settings,boolean register,Set<String> live,boolean primaryOnly)throws Exception{
        for(Map.Entry<String,File> root:roots.entrySet()){
            String scope=root.getKey();File target=root.getValue();
            if(scope.equals("profiles")||primaryOnly&&scope.equals("text"))continue; // secondary data handled after saves
            if(sys.equals("vn")&&scope.equals("pc")&&occupied108(scope,target)){
                for(String engine:new String[]{"RenPy7","RenPy8"})restoreScopeNeeded108(list,scope,child(target,engine),engine+"/",register,live);
            }else restoreScopeNeeded108(list,scope,target,"",register,live);
        }
        if(!primaryOnly&&settings!=null)checkPreferences108(settings,register,false);
    }
    private void restoreScope108(JSONArray list,String scope,File target,String prefix,Set<String> live)throws Exception{
        if(!restoreScopeNeeded108(list,scope,target,prefix,true,live))return;
        boolean found=false;
        for(int i=0;i<list.length();i++){
            JSONObject item=list.getJSONObject(i);
            if(scope.equals(item.getString("scope"))&&item.getString("path").startsWith(prefix)){found=true;break;}
        }
        if(!found)return;
        if(!target.getParentFile().isDirectory()&&!target.getParentFile().mkdirs())throw new IOException();
        File stage=child(target.getParentFile(),".restore-"+UUID.randomUUID());
        if(!stage.mkdir())throw new IOException();
        try{
            for(int i=0;i<list.length();i++){
                JSONObject item=list.getJSONObject(i);
                if(!scope.equals(item.getString("scope")))continue;
                String rel=item.getString("path"),hash=item.getString("hash");
                if(!rel.startsWith(prefix))continue;
                if(!allowed(scope,rel)||!hash.matches("[a-f0-9]{64}"))throw new IOException();
                File stored=stored152(item);
                if(!hash.equals(sha(stored,stop)))throw new IOException("Cópia externa inválida");
                File dst=VnLaunchSource.within(stage,rel.substring(prefix.length()));
                if(!dst.getParentFile().isDirectory()&&!dst.getParentFile().mkdirs())throw new IOException();
                copyFile(stored,dst,stop,null,0,0);
                if(!hash.equals(sha(dst,stop)))throw new IOException("Cópia mudou durante a restauração");
            }
            check(stop);
            verifyBinding125();
            if(occupied108(scope,target))throw new IOException("Destino privado mudou durante a restauração");
            if(stage.list()!=null&&stage.list().length>0){
                if(scope.equals("profiles")){
                    directory(target.getParentFile(),target.getName());
                    publish(child(stage,"library.json"),child(target,"library.json"),false);
                }else if(!target.exists())publish(stage,target,false);
                else if(target.list()!=null&&target.list().length==0)publish(stage,target,true);
            }
        }finally{if(stage.exists())ZipExtraction.remove(stage);}
    }
    // Select one complete manifest, never combine files from different generations.
    // A malformed current index may be recovered from the last valid index.
    private JSONObject restoreManifest108(boolean verifyAll)throws Exception{return restoreManifest108(verifyAll,false,Collections.emptySet(),false);}
    private JSONObject restoreManifest108(boolean verifyAll,boolean checkDestination,Set<String> live,boolean primaryOnly)throws Exception{
        boolean present=false;RestoreConflict109 lastConflict=null;
        for(File manifest:new File[]{index,child(conf,"anterior.json"),child(conf,"recuperacao.json")}){
            check(stop);
            if(!manifest.exists())continue;
            present=true;
            try{
                JSONObject doc=read(manifest);
                if(!sha.equals(doc.optString("sha256")))continue;
                JSONArray list=doc.getJSONArray("files");
                Set<String> seen=new HashSet<>();
                for(int i=0;i<list.length();i++){
                    check(stop);
                    JSONObject item=list.getJSONObject(i);
                    String scope=item.getString("scope"),rel=item.getString("path"),hash=item.getString("hash");
                    if(!roots.containsKey(scope)||!allowed(scope,rel)||!hash.matches("[a-f0-9]{64}")||!seen.add(scope+"\n"+rel))
                        throw new IOException("Índice de dados inválido");
                    VnLaunchSource.within(roots.get(scope),rel);
                    if(scope.equals("profiles"))continue; // legacy global backup, never required to restore a game
                    // For normal use select a coherent generation by its save
                    // data. Missing/corrupt translation blobs are reported
                    // separately after the authoritative save restoration.
                    if(primaryOnly&&scope.equals("text"))continue;
                    // Launch/use may use established live saves even when their
                    // historical backup is missing. Full backup verification
                    // still requires the recorded blobs before replacing an index.
                    if(live.contains(generation108(scope,rel)))continue;
                    File stored=stored152(item);
                    if(!stored.isFile())throw new IOException("Arquivo de backup ausente");
                    // Verify blobs that will actually be restored before publishing
                    // any private scope. A corrupt current generation can fall
                    // back to a complete older one, never a mix of generations.
                    if((verifyAll||restoreRequired108(scope,rel))&&!hash.equals(sha(stored,stop)))
                        throw new IOException("Arquivo de backup danificado");
                }
                if(checkDestination){restoreGeneration108=GameTree106.key(doc.toString());preflightRestore108(list,doc.optJSONObject("controls"),false,live,primaryOnly);}
                return doc;
            }catch(InterruptedIOException cancelled){throw cancelled;}
            catch(RestoreConflict109 conflict){check(stop);lastConflict=conflict;}
            catch(Exception invalid){check(stop);}
        }
        if(present){
            if(lastConflict!=null){restoreGeneration108=lastConflict.generation;throw restoreConflict108(lastConflict.scope,lastConflict.path,lastConflict.reason,true);}
            throw new IOException("Nenhuma geração válida dos dados do jogo");
        }
        return new JSONObject();
    }
    private boolean legacyManaged110(String scope,String rel){
        if(!capturable109(scope,rel))return false;
        if(scope.equals("text"))return true;
        if(scope.equals("cart"))return allowed(scope,rel);
        if(sys.equals("vn"))return rel.startsWith("RenPy7/")||rel.startsWith("RenPy8/");
        return rel.startsWith("Saves/")||rel.startsWith("Slots/")||rel.startsWith("Confs/")||rel.startsWith("logs/");
    }
    /** Publish one complete seed tree. Old sources and blobs are never removed.
     * A crash before the final directory move leaves no partially live scope. */
    private boolean seed110(File from,File to,String scope)throws Exception{
        return seed110(from,to,scope,"");
    }
    private boolean seed110(File from,File to,String scope,String prefix)throws Exception{
        if(!from.isDirectory()||to.exists())return false;
        if(!LocalGameDiscovery121.safe(from)||!LocalGameDiscovery121.safe(to.getParentFile()))throw new IOException("Origem de migração inválida");
        GameTree106 tree=new GameTree106(from,stop);
        File stage=child(to.getParentFile(),".forja-seed-"+UUID.randomUUID());
        boolean found=false;
        try{
            for(File src:tree.items){
                if(!src.isFile())continue;
                String rel=tree.relative(src);
                if(!legacyManaged110(scope,rel)||!rel.startsWith(prefix))continue;
                rel=rel.substring(prefix.length());
                if(!stage.exists()&&!stage.mkdir())throw new IOException("Área de migração indisponível");
                File dst=VnLaunchSource.within(stage,rel);
                if(!dst.getParentFile().isDirectory()&&!dst.getParentFile().mkdirs())throw new IOException("Pasta de migração indisponível");
                copyFile(src,dst,stop,null,0,0);found=true;
            }
            if(found){verifyBinding125();publish(stage,to,false);}
            return found;
        }finally{if(stage.exists())ZipExtraction.remove(stage);}
    }
    private File directMarker110()throws IOException{return child(conf,"armazenamento-direto-110.json");}
    private void seedDirect110()throws Exception{
        File marker=directMarker110();
        if(marker.exists()){
            if(!sha.equals(read(marker).optString("sha256")))throw new IOException("Migração de saves divergente");
            return; // Never resurrect stale originals after the first migration.
        }
        File saves=child(home,"Saves");
        for(Map.Entry<String,File> entry:legacyPrivate.entrySet()){
            String scope=entry.getKey();File target=roots.get(scope);
            if(sys.equals("vn")){
                if(!target.exists()&&!target.mkdir())throw new IOException("Pasta RenPy indisponível");
                for(String engine:new String[]{"RenPy7","RenPy8"}){
                    File engineTarget=child(target,engine);
                    if(engineTarget.exists())continue;
                    String prefix=engine+"/";
                    if(seed110(child(saves,key("vn\n"+id)),engineTarget,scope,prefix))continue;
                    if(!owner.equals(id)&&seed110(child(saves,key("vn\n"+owner)),engineTarget,scope,prefix))continue;
                    seed110(entry.getValue(),engineTarget,scope,prefix);
                }
                continue;
            }
            if(target.exists())continue;
            // Prefer actual direct saves from 1.1.0 for cartridges; no merging
            // of competing active generations. Private originals remain.
            if(scope.equals("cart")&&seed110(saves,target,scope))continue;
            if(seed110(entry.getValue(),target,scope))continue;
            // RPGM 1.1.0 could import externally but still ran privately.
            if(sys.equals("rpgm"))seed110(saves,target,scope);
        }
    }
    private void markDirect110()throws Exception{
        verifyBinding125();
        File marker=directMarker110();
        if(!marker.exists())write(marker,new JSONObject().put("sha256",sha));
    }
    static final class ProfileWarning122 extends IOException{
        ProfileWarning122(Throwable cause){super("Cópia central de perfis pendente; dados do jogo preservados",cause);}
    }
    // An unindexed loose copy cannot invalidate a verified private
    // translation or suspend unrelated save checkpoints.
    static final class LooseTextWarning126 extends IOException{
        LooseTextWarning126(Throwable cause){super("Tradução copiada não reconhecida; arquivos mantidos",cause);}
    }
    // Restore portable data first; then seed an absent active directory from
    // the old private translation only once. Never overwrite external edits.
    private void migrateText147()throws Exception{
        if(legacyText147==null)return;
        File marker=child(conf,"traducao-direta-147.json");
        if(marker.exists())return;
        File target=roots.get("text");
        if(target.exists()&&!occupied108("text",target)){if(!target.delete())throw new IOException("Pasta de tradução ativa indisponível");}
        if(!target.exists()&&legacyText147.isDirectory()){
            directory(home,"Traduções");
            seed110(legacyText147,target,"text");
        }
        verifyBinding125();
        write(marker,new JSONObject().put("sha256",sha));
    }
    File controlsDir147()throws IOException{return child(child(home,"Controles"),"Ativos");}
    File prepareText147()throws IOException{
        File target=roots.get("text");
        if(target==null)throw new IOException("Tradução indisponível");
        File dir=directory(directory(home,"Traduções"),target.getName());
        LocalGameDiscovery121.verifyWritable139(dir);
        return dir;
    }
    private Exception restoreLooseText126()throws Exception{
        if(!roots.containsKey("text"))return null;
        try{new LooseTranslation126(this).recover();migrateText147();return null;}
        catch(InterruptedIOException cancelled){throw cancelled;}
        catch(Exception failure){return new LooseTextWarning126(failure);}
    }
    private Exception reportLooseText126(Exception loose,Exception profile,boolean launching)throws Exception{
        if(loose==null)return profile;
        if(profile!=null)loose.addSuppressed(profile);
        if(!launching)throw loose;
        return loose;
    }
    private Exception restoreProfiles122(JSONObject doc,boolean launching)throws Exception{
        try{centralProfiles.activateExternal147(doc,home);aliasProfiles();return null;}
        catch(InterruptedIOException cancelled){throw cancelled;}
        catch(Exception failure){
            ProfileWarning122 warning=new ProfileWarning122(failure);
            if(!launching)throw warning;
            return warning;
        }
    }
    void restore()throws Exception{restore113(false,false);}
    void restoreForUse123()throws Exception{restore113(false,true);}
    // First restore the engine's authoritative files. Secondary data is retried
    // independently on the next launch, without replacing its backup meanwhile.
    Exception restoreForLaunch113()throws Exception{return restore113(true,true);}
    private Exception restore113(boolean launching,boolean normalUse)throws Exception{
        verifyBinding125();
        seedDirect110();
        Set<String> live=normalUse?liveDirect123():Collections.emptySet();
        JSONObject doc;
        restoreGeneration108="";
        // A conflicting primary save is never a secondary warning. The caller
        // must refuse shared play or offer its explicit private-data alternative.
        doc=restoreManifest108(false,true,live,normalUse);
        if(doc.length()==0){
            markDirect110();
            try{aliasControls();}catch(Exception e){if(!launching||e instanceof InterruptedIOException)throw e;return e;}
            Exception loose=normalUse?restoreLooseText126():null;
            Exception profile=restoreProfiles122(doc,launching);
            verifyBinding125();
            return reportLooseText126(loose,profile,launching);
        }
        Exception deferred=null,loose=null;
        JSONArray list=doc.getJSONArray("files");
        preflightRestore108(list,doc.optJSONObject("controls"),true,live,normalUse);
        for(Map.Entry<String,File> root:roots.entrySet()){
            String scope=root.getKey();File target=root.getValue();
            if(scope.equals("profiles")||normalUse&&scope.equals("text"))continue;
            try{
                if(sys.equals("vn")&&scope.equals("pc")&&occupied108(scope,target)){
                    for(String engine:new String[]{"RenPy7","RenPy8"})restoreScope108(list,scope,child(target,engine),engine+"/",live);
                }else restoreScope108(list,scope,target,"",live);
            }catch(Exception ex){
                if(!launching||ex instanceof InterruptedIOException||scope.equals("pc")||scope.equals("cart")||scope.equals("psp"))throw ex;
                deferred=ex;
            }
        }
        // Restore preferences only after file restoration has completed.
        JSONObject settings=doc.optJSONObject("controls");
        markDirect110();
        // For ordinary launch/import never let translation damage or a
        // preference conflict select an older save generation. Do not rotate
        // unresolved backups; the caller keeps the secondary warning.
        if(normalUse&&roots.containsKey("text"))try{
            restoreScope108(list,"text",roots.get("text"),"",live);
            loose=restoreLooseText126();
        }catch(Exception ex){
            if(ex instanceof InterruptedIOException)throw ex;
            deferred=ex;
        }
        try{
            if(settings!=null)preferences(settings,true,normalUse);
            aliasControls();
        }catch(Exception ex){
            if(!launching||ex instanceof InterruptedIOException)throw ex;
            if(deferred==null)deferred=ex;
            else deferred.addSuppressed(ex);
        }
        // In non-launch operations the caller may publish a checkpoint.
        // Refuse that while a secondary restore remains unresolved.
        if(deferred!=null&&!launching)throw deferred;
        Exception profileWarning=restoreProfiles122(doc,launching);
        verifyBinding125();
        return deferred==null?reportLooseText126(loose,profileWarning,launching):deferred;
    }
    /** Report the contents of the protected external copy separately from
     * the loose files that the user may choose to import. */
    private JSONObject summary109(JSONObject doc,String status)throws Exception{
        JSONArray files=doc.optJSONArray("files"),quick=new JSONArray();
        int saves=0,slots=0,text=0,configs=0;
        if(files!=null)for(int i=0;i<files.length();i++){
            JSONObject entry=files.getJSONObject(i);
            String scope=entry.getString("scope"),rel=entry.getString("path"),hash=entry.getString("hash");
            if(scope.equals("profiles"))continue; // legacy global copy is not a verified game configuration
            switch(bucket(scope,rel)){
                case "Saves":saves++;break;
                case "Slots":slots++;break;
                case "Traduções":text++;break;
                case "Confs":configs++;break;
            }
            if(sys.equals("vn")&&scope.equals("pc")&&rel.matches("RenPy[78]/Slots/forja-quick[^/]*\\.save")&&quick.length()<8)
                quick.put(new JSONObject().put("engine",rel.substring(0,6)).put("file",BackupNames152.leaf(entry)));
        }
        JSONObject controls=doc.optJSONObject("controls");
        int conflicts=restoreConflictJournal108().getJSONArray("conflicts").length();
        return new JSONObject().put("status",status).put("checked",System.currentTimeMillis())
            .put("saves",saves).put("slots",slots).put("translations",text).put("configs",configs)
            .put("controlGroups",controls==null?0:controls.length()).put("conflicts",conflicts).put("quick",quick);
    }
    /** On a library refresh, check the current manifest and referenced file
     * locations, but do not reread every potentially large backup blob. */
    JSONObject indexSummary109()throws Exception{
        verifyBinding125();
        if(!index.exists()){
            if(child(conf,"anterior.json").exists()||child(conf,"recuperacao.json").exists())
                throw new IOException("Índice atual ausente; existe geração anterior");
            return summary109(new JSONObject(),"empty");
        }
        JSONObject doc=read(index);
        if(!sha.equals(doc.optString("sha256")))throw new IOException("Identidade de backup divergente");
        JSONArray files=doc.getJSONArray("files");Set<String> seen=new HashSet<>();
        for(int i=0;i<files.length();i++){
            check(stop);JSONObject item=files.getJSONObject(i);
            String scope=item.getString("scope"),rel=item.getString("path"),hash=item.getString("hash");
            if(!roots.containsKey(scope)||!allowed(scope,rel)||!hash.matches("[a-f0-9]{64}")||!seen.add(scope+"\n"+rel))
                throw new IOException("Índice de dados inválido");
            VnLaunchSource.within(roots.get(scope),rel);
            if(scope.equals("profiles"))continue;
            File stored=stored152(item);
            if(!stored.isFile())throw new IOException("Arquivo de backup ausente");
        }
        return summary109(doc,"indexed");
    }
    // The verified manifest remains authoritative for restoration, including
    // older installations. Publish a readable control copy only after commit.
    private void mirrorControls112(JSONObject controls)throws Exception{
        if(controls.length()==0)return;
        verifyBinding125();
        File target=child(directory(home,"Controles"),"forja-controles.json");
        JSONObject previous=read(target);
        if(target.exists()&&(!sha.equals(previous.optString("sha256"))||!sys.equals(previous.optString("system"))))return;
        JSONObject copy=new JSONObject().put("system",sys).put("sha256",sha).put("preferences",controls);
        if(!copy.toString().equals(previous.toString()))write(target,copy);
    }
    File snapshotFile(JSONObject data)throws Exception{
        File folder=child(home,"Confs");
        JSONObject config=data==null?null:data.optJSONObject("configuration");
        if(config!=null){
            for(String name:new String[]{"preferences","configuration","mappings","controlStyles","combos"}){
                JSONObject obj=config.optJSONObject(name);JSONArray array=config.optJSONArray(name);
                if((obj!=null&&obj.length()>0)||(array!=null&&array.length()>0))
                    return child(directory(home,"Confs"),"automatico.json");
            }
        }
        File custom=child(folder,"automatico.json");
        return custom.exists()?custom:child(conf,"automatico.json");
    }
    JSONObject backup()throws Exception{return backup109(null);}
    JSONObject backup109(String snapshot)throws Exception{return backup109(snapshot,()->true);}
    JSONObject backup109(String snapshot,BooleanSupplier stable)throws Exception{
        verifyBinding125();
        // Keep game backup publication independent of a global profile conflict.
        Exception profileFailure=null;
        try{centralProfiles.activateExternal147(null,home);}catch(InterruptedIOException cancelled){throw cancelled;}
        catch(Exception failure){profileFailure=failure;}
        JSONObject result=backupGame122(snapshot,stable);
        if(profileFailure!=null)throw new ProfileWarning122(profileFailure);
        return result;
    }
    private JSONObject backupGame122(String snapshot,BooleanSupplier stable)throws Exception{
        JSONArray list=new JSONArray();JSONObject controls=new JSONObject();
        // Never rotate a malformed or incomplete current generation over a good prior.
        // Verify the fallback before publishing a new index, including occupied scopes.
        JSONObject previous=restoreManifest108(true);
        JSONArray oldFiles=sha.equals(previous.optString("sha256"))?previous.optJSONArray("files"):null;
        JSONObject oldControls=sha.equals(previous.optString("sha256"))?previous.optJSONObject("controls"):null;
        if(oldControls!=null)for(Iterator<String> it=oldControls.keys();it.hasNext();){
            String k=it.next();controls.put(k,oldControls.get(k));
        }
        preferences(controls,false);
        Set<String> live=liveDirect123();
        Set<String> populated=new HashSet<>(live);
        BackupNames152 names=new BackupNames152(this);
        List<File> newBlobs=new ArrayList<>();
        for(Map.Entry<String,File> root:roots.entrySet()){
            if(root.getKey().equals("profiles")||!root.getValue().isDirectory())continue;
            GameTree106 tree=new GameTree106(root.getValue(),stop);
            for(File src:tree.items)if(src.isFile()){
                String scope=root.getKey(),rel=tree.relative(src);
                if(!capturable109(scope,rel))continue;
                String hash=sha(src,stop);
                JSONObject entry=new JSONObject().put("scope",scope).put("path",rel).put("hash",hash);
                if(flat153||live.contains(generation108(scope,rel)))names.describe(entry,scope,rel);
                if(flat153)entry.put("flat153",true);
                File dir=directory(home,bucket(scope,rel)),dst=child(dir,BackupNames152.leaf(entry));
                if(!dst.exists()){
                    File stage=child(dir,".forja-"+UUID.randomUUID());
                    try{
                        copyFile(src,stage,stop,null,0,0);
                        if(!hash.equals(sha(stage,stop)))throw new IOException("Dados em uso");
                        verifyBinding125();
                        publish(stage,dst,false);newBlobs.add(dst);
                    }finally{stage.delete();}
                }else if(!hash.equals(sha(dst,stop)))throw new IOException("Cópia externa danificada");
                list.put(entry);
                populated.add(generation108(scope,rel));
            }
        }
        // Missing private scopes can mean app data was cleared or restoration was
        // incomplete. Do not publish an empty replacement for their last backup.
        if(oldFiles!=null)for(int i=0;i<oldFiles.length();i++){
            JSONObject item=oldFiles.getJSONObject(i);
            String scope=item.getString("scope");
            if(!populated.contains(generation108(scope,item.getString("path")))&&roots.containsKey(scope))list.put(item);
        }
        verifyBinding125();
        if(!live.equals(liveDirect123())||snapshot!=null&&(!snapshot.equals(snapshot109(null))||!stable.getAsBoolean())){
            // Never delete through a path whose binding changed during this
            // attempt. Leave any unreferenced blobs for later inspection.
            verifyBinding125();
            for(File blob:newBlobs)blob.delete();
            throw new IOException("Dados mudaram durante a cópia");
        }
        verifyBinding125();
        if(list.length()==0&&controls.length()==0&&previous.length()==0)return summary109(new JSONObject(),"empty");
        JSONObject next=new JSONObject().put("sha256",sha).put("files",list).put("controls",controls);
        // If a nonempty scope lost individual files, retain one protected
        // pre-loss generation for recovery instead of discarding its blobs.
        File recovery=child(conf,"recuperacao.json");
        if(oldFiles!=null&&!recovery.exists()){
            Set<String> paths=new HashSet<>();
            for(int i=0;i<list.length();i++){
                JSONObject item=list.getJSONObject(i);
                paths.add(BackupNames152.logical(item));
            }
            for(int i=0;i<oldFiles.length();i++){
                JSONObject item=oldFiles.getJSONObject(i);
                if(!sessionLog152(item.getString("scope"),item.getString("path"))&&!paths.contains(BackupNames152.logical(item))){
                    write(recovery,previous);break;
                }
            }
        }
        File prior=child(conf,"anterior.json");
        // A valid fallback must be republished even when its contents did not change.
        JSONObject current=new JSONObject(),old=new JSONObject();
        boolean safeCleanup=true;
        try{current=read(index);}catch(Exception invalid){safeCleanup=false;}
        try{old=read(prior);}catch(Exception invalid){safeCleanup=false;}
        if(!previous.toString().equals(current.toString()))safeCleanup=false;
        verifyBinding125();
        boolean unchanged=safeCleanup&&previous.toString().equals(next.toString());
        // Only retire an overwritten generation for a stable direct snapshot.
        // Keep a coherent manifest, never mix paths from different generations.
        // Legacy migrations and changes to translations retain their fallback.
        boolean compact=safeCleanup&&snapshot!=null&&oldFiles!=null&&!live.isEmpty();
        if(compact){
            Set<String> active=new HashSet<>();
            for(int i=0;i<list.length();i++){
                JSONObject entry=list.getJSONObject(i);
                String scope=entry.getString("scope"),path=entry.getString("path");
                active.add(BackupNames152.logical(entry)+
                    (scope.equals("text")||!live.contains(generation108(scope,path))?"\n"+entry.getString("hash"):""));
            }
            for(int i=0;i<oldFiles.length();i++){
                JSONObject entry=oldFiles.getJSONObject(i);
                String scope=entry.getString("scope"),path=entry.getString("path");
                if(sessionLog152(scope,path))continue;
                if(!active.remove(BackupNames152.logical(entry)+
                    (scope.equals("text")||!live.contains(generation108(scope,path))?"\n"+entry.getString("hash"):""))){
                    compact=false;break;
                }
            }
        }
        JSONObject fallback=compact?next:previous;
        if(unchanged&&(!compact||old.length()==0||old.toString().equals(fallback.toString()))){
            mirrorControls112(controls);
            return summary109(next,"verified");
        }
        if(previous.length()>0&&!previous.toString().equals(old.toString()))write(prior,previous);
        verifyBinding125();
        write(index,next);
        mirrorControls112(controls);
        if(compact){
            verifyBinding125();
            if(!next.toString().equals(read(index).toString()))throw new IOException("Índice de saves alterado");
            write(prior,fallback);
        }
        if(safeCleanup)retire152(next,fallback,recovery,old,compact?previous:null);
        return summary109(next,"verified");
    }

    // Never sweep the user's directory. Only retire verified files explicitly
    // referenced by an expired manifest and absent from every retained index.
    private void retire152(JSONObject next,JSONObject fallback,File recovery,JSONObject... expired)throws Exception{
        Set<File> keep=new HashSet<>();
        JSONObject protectedCopy;
        try{protectedCopy=read(recovery);}catch(Exception invalid){return;}
        for(JSONObject active:new JSONObject[]{next,fallback,protectedCopy}){
            if(active.length()==0)continue;
            if(!sha.equals(active.optString("sha256"))||active.optJSONArray("files")==null)return;
            JSONArray files=active.getJSONArray("files");
            for(int i=0;i<files.length();i++)keep.add(stored152(files.getJSONObject(i)));
        }
        for(JSONObject manifest:expired){
            if(manifest==null||!sha.equals(manifest.optString("sha256"))||manifest.optJSONArray("files")==null)continue;
            JSONArray files=manifest.getJSONArray("files");
            for(int i=0;i<files.length();i++){
                JSONObject entry=files.getJSONObject(i);
                String scope=entry.getString("scope"),path=entry.getString("path"),digest=entry.getString("hash");
                if(scope.equals("profiles")||!roots.containsKey(scope)||!allowed(scope,path)||!digest.matches("[a-f0-9]{64}"))continue;
                File file=stored152(entry);
                if(keep.contains(file)||!file.isFile()||!LocalGameDiscovery121.safe(file))continue;
                verifyBinding125();
                if(sha(file,stop).equals(digest))file.delete();
            }
        }
    }
}

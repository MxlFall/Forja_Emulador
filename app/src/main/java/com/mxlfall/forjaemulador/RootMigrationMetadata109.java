package com.mxlfall.forjaemulador;

import android.net.Uri;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import org.json.*;

/**
 * Prepare private ownership/configuration edits using real on-disk manifests.
 * Never invent an owner from an unrelated game's hash. The caller must
 * journal the returned file operations before it moves any public directory.
 */
final class RootMigrationMetadata109 {
    private final Map<String,JSONObject> rows=new LinkedHashMap<>();
    private final RootMigration109.Plan plan;
    private final Uri oldTree,parentTree;
    RootMigrationMetadata109(JSONArray mappings,RootMigration109.Plan plan,Uri oldTree,Uri parentTree)throws Exception{
        this.plan=plan;this.oldTree=oldTree;this.parentTree=parentTree;
        RootMigrationAndroid109.checkParent(parentTree,plan);
        Set<String> destinations=new HashSet<>();
        for(int i=0;i<mappings.length();i++){
            JSONObject r=mappings.getJSONObject(i);
            String system=r.getString("system"),id=r.getString("from"),oldUri=r.getString("oldUri"),uri=r.getString("uri");
            if(!uri.equals(RootMigrationAndroid109.rewrite(Uri.parse(oldUri),plan,parentTree).toString())||
                !r.getString("to").equals(RootMigration109.migratedGameId(system,oldUri,uri,id,r.optString("member")))||
                !destinations.add(r.getString("to"))||rows.putIfAbsent(id,r)!=null)
                throw new IOException("Vínculo de migração inválido");
        }
        for(String target:destinations)if(rows.containsKey(target))throw new IOException("Vínculos sobrepostos");
    }
    private static String configPath(String system,String id){return "game-configs/"+RootMigration109.digest(system+"\n"+id)+".json";}
    private static byte[] bytes(File file,int limit)throws IOException{
        if(!file.isFile()||Files.isSymbolicLink(file.toPath())||!file.getCanonicalFile().equals(file.getAbsoluteFile())||file.length()>limit)
            throw new IOException("Registro de dados inválido");
        byte[] data=Files.readAllBytes(file.toPath());
        if(data.length>limit)throw new IOException("Registro acima do limite");
        return data;
    }
    private static JSONObject json(byte[] data)throws JSONException{return new JSONObject(new String(data,StandardCharsets.UTF_8));}
    private static byte[] encoded(JSONObject data){return data.toString().getBytes(StandardCharsets.UTF_8);}
    private boolean affectedUri(String raw)throws IOException{
        Uri uri=Uri.parse(raw);
        return !uri.equals(RootMigrationAndroid109.rewrite(uri,plan,parentTree));
    }
    private boolean affectedId(String id)throws IOException{
        if(!id.startsWith("saf53:"))return false;
        int colon=id.indexOf(':',6);
        if(colon<0)return false;
        String raw=id.substring(colon+1);
        int member=raw.indexOf('\n');if(member>=0)raw=raw.substring(0,member);
        return affectedUri(raw);
    }
    private JSONObject row(String id,String sys)throws IOException{
        JSONObject r=rows.get(id);
        if(r==null&&affectedId(id))throw new IOException("Registro de jogo fora da biblioteca");
        if(r!=null&&!sys.equals(r.optString("system")))throw new IOException("Sistema divergente");
        return r;
    }
    private static String replaceKey(String key,String old,String next){
        for(String prefix:new String[]{"","game:","layout:game:","skipAuto.","view.","cover.shape."}){
            String start=prefix+old;
            if(key.equals(start)||key.startsWith(start+"|"))return prefix+next+key.substring(start.length());
        }
        return key;
    }
    // Only known key scopes and explicit identity fields are rewritten.
    // Arbitrary strings, scripts, translated text and custom names stay intact.
    private static Object rekey(Object value,String old,String next,int depth)throws Exception{
        if(depth>64)throw new IOException("Configuração profunda");
        if(value instanceof JSONArray){
            JSONArray src=(JSONArray)value,dest=new JSONArray();
            for(int i=0;i<src.length();i++)dest.put(rekey(src.get(i),old,next,depth+1));
            return dest;
        }
        if(!(value instanceof JSONObject))return value;
        JSONObject src=(JSONObject)value,dest=new JSONObject();
        for(Iterator<String> keys=src.keys();keys.hasNext();){
            String key=keys.next(),target=replaceKey(key,old,next);
            if(dest.has(target))throw new IOException("Configurações conflitantes");
            Object child=src.get(key);
            if(key.equals("gameId")&&old.equals(child))child=next;
            dest.put(target,rekey(child,old,next,depth+1));
        }
        return dest;
    }
    private static File[] list(File base,String name)throws IOException{
        File folder=new File(base,name);
        if(!Files.exists(folder.toPath(),LinkOption.NOFOLLOW_LINKS))return new File[0];
        if(!folder.isDirectory()||!folder.getCanonicalFile().equals(folder.getAbsoluteFile()))throw new IOException("Diretório de registros inválido");
        File[] files=folder.listFiles();
        if(files==null||files.length>8192)throw new IOException("Diretório de registros indisponível");
        Arrays.sort(files,Comparator.comparing(File::getName));
        return files;
    }
    List<RootMigrationFile109> prepare(File filesDir)throws Exception{
        File base=filesDir.getCanonicalFile();
        List<RootMigrationFile109> edits=new ArrayList<>();
        // Detect backups left by AtomicFile: do not edit while recovery of
        // the original local configuration is unresolved.
        for(File f:list(base,"game-configs")){
            String name=f.getName();
            if(name.endsWith(".bak")||name.endsWith(".new"))throw new IOException("Configuração local ainda não finalizada");
            if(!name.matches("[0-9a-f]{64}\\.json"))continue;
            byte[] before=bytes(f,RootMigrationFile109.LIMIT);
            JSONObject config=json(before);
            if(!"forja-game-config".equals(config.optString("format"))||config.optInt("version")!=1)
                throw new IOException("Configuração local incompatível");
            String system=config.getString("system"),id=config.getString("gameId"),relative="game-configs/"+name;
            if(!relative.equals(configPath(system,id)))throw new IOException("Identidade de configuração inválida");
            JSONObject row=row(id,system);if(row==null)continue;
            String next=row.getString("to");
            JSONObject moved=(JSONObject)rekey(config,id,next,0);
            edits.add(RootMigrationFile109.prepare(base,relative,configPath(system,next),before,encoded(moved)));
        }
        for(File f:list(base,"extracted-games")){
            String name=f.getName();
            if(!name.matches("game-[0-9a-f-]{36}\\.json"))continue;
            byte[] before=bytes(f,32768);
            JSONObject owner=json(before);
            String id=owner.getString("gameId"),sys=owner.getString("system"),uri=owner.getString("uri");
            JSONObject row=row(id,sys);
            if(row==null){if(affectedUri(uri))throw new IOException("Origem de extração sem vínculo");continue;}
            if(!uri.equals(row.getString("oldUri"))||!owner.optString("member").equals(row.optString("member")))
                throw new IOException("Identidade de extração divergente");
            owner.put("gameId",row.getString("to")).put("uri",row.getString("uri"));
            String relative="extracted-games/"+name;
            edits.add(RootMigrationFile109.prepare(base,relative,relative,before,encoded(owner)));
        }
        for(File f:list(base,"public-copy-records")){
            String name=f.getName();
            if(name.endsWith(".pending"))throw new IOException("Cópia pública ainda não finalizada");
            if(!name.endsWith(".json"))continue;
            byte[] before=bytes(f,32768);
            JSONObject owner=json(before);
            String id=owner.getString("gameId"),sys=owner.getString("system"),document=owner.getString("document");
            JSONObject row=row(id,sys);
            boolean moves=plan.containsPrevious(document);
            if(!moves){if(row!=null)throw new IOException("Destino público fora da raiz");continue;}
            if(!oldTree.toString().equals(owner.getString("tree"))||
                !owner.optString("hash").matches("[0-9a-f]{64}")||
                !name.equals(owner.getString("name")+".json"))
                throw new IOException("Identidade de cópia pública divergente");
            if(row!=null)owner.put("gameId",row.getString("to"));
            owner.put("tree",parentTree.toString()).put("document",plan.document(document));
            String relative="public-copy-records/"+name;
            edits.add(RootMigrationFile109.prepare(base,relative,relative,before,encoded(owner)));
        }
        return edits;
    }
}

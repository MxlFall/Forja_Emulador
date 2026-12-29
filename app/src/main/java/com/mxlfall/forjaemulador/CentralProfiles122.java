package com.mxlfall.forjaemulador;

import android.util.AtomicFile;
import org.json.*;
import java.io.*;
import java.util.*;
import java.util.function.BooleanSupplier;
import static java.nio.charset.StandardCharsets.UTF_8;
import static com.mxlfall.forjaemulador.GameTree106.*;

/** One portable copy of the app-wide profile library, not one per game.
 * The engines keep their existing private AtomicFile + cross-process lock. */
final class CentralProfiles122 {
    private static final int LIMIT=8*1024*1024;
    private static final String FORMAT="forja-control-profiles-backup";
    private final File root,privateDir;
    private final BooleanSupplier stop;
    CentralProfiles122(File root,File privateDir,BooleanSupplier stop){
        this.root=root;this.privateDir=privateDir;this.stop=stop;
    }
    private static String hash(byte[] bytes){return hex(digest().digest(bytes));}
    private byte[] bounded(InputStream in,int limit)throws IOException{
        try(InputStream input=in;ByteArrayOutputStream out=new ByteArrayOutputStream()){
            byte[] buffer=new byte[8192];int n;
            while((n=input.read(buffer))!=-1){
                check(stop);
                if(out.size()+n>limit)throw new IOException("Biblioteca de perfis muito grande");
                out.write(buffer,0,n);
            }
            return out.toByteArray();
        }
    }
    private byte[] readBytes(File file,int limit)throws IOException{
        if(!LocalGameDiscovery121.safe(file)||!file.isFile()||file.length()>limit)throw new IOException("Arquivo de perfis inválido");
        return bounded(new FileInputStream(file),limit);
    }
    // Same structural bounds as the engine store. Reject malformed portable
    // data before publishing it to the private AtomicFile.
    private static void settings(JSONObject values)throws IOException,JSONException{
        if(values.length()>4096)throw new IOException("Configuração de perfil muito grande");
        for(Iterator<String> it=values.keys();it.hasNext();){
            String k=it.next();Object value=values.get(k);
            if(k.isEmpty()||k.length()>256||!(value instanceof String)||((String)value).length()>4096)
                throw new IOException("Configuração de perfil inválida");
        }
    }
    private static void system(String system)throws IOException{
        if(system.trim().isEmpty()||system.length()>128||system.indexOf('\n')>=0)
            throw new IOException("Sistema de perfil inválido");
    }
    static void validate(byte[] bytes)throws IOException{
        try{
            JSONObject doc=new JSONObject(new String(bytes,UTF_8)),profiles=doc.getJSONObject("profiles"),links=doc.getJSONObject("links");
            if(doc.getInt("version")!=1||profiles.length()>512||links.length()>10000)throw new IOException("Versão de perfis inválida");
            if(doc.has("general"))settings(doc.getJSONObject("general"));
            if(doc.has("systems")){
                JSONObject systems=doc.getJSONObject("systems");
                if(systems.length()>128)throw new IOException("Sistemas inválidos");
                for(Iterator<String> it=systems.keys();it.hasNext();){
                    String target=it.next();system(target);settings(systems.getJSONObject(target));
                }
            }
            String universal=doc.isNull("universalId")?null:doc.getString("universalId");
            if(doc.getBoolean("universalActive")&&universal==null)throw new IOException("Perfil universal inválido");
            for(Iterator<String> it=profiles.keys();it.hasNext();){
                String id=it.next();JSONObject p=profiles.getJSONObject(id);
                String name=p.getString("name").trim();
                if(!UUID.fromString(id).toString().equals(id)||name.isEmpty()||name.length()>80)
                    throw new IOException("Identidade de perfil inválida");
                settings(p.getJSONObject("settings"));
                if(!p.isNull("system"))system(p.getString("system"));
            }
            for(Iterator<String> it=links.keys();it.hasNext();){
                String link=it.next(),id=links.getString(link);
                int split=link.indexOf('\n');
                if(split<=0||split>128||split==link.length()-1||link.length()-split-1>1024||link.indexOf('\n',split+1)>=0||
                    !profiles.has(id)||profiles.getJSONObject(id).isNull("system")||
                    !link.substring(0,split).equals(profiles.getJSONObject(id).getString("system")))
                    throw new IOException("Vínculo de perfil inválido");
            }
            if(universal!=null&&(!profiles.has(universal)||!profiles.getJSONObject(universal).isNull("system")))
                throw new IOException("Perfil universal inválido");
        }catch(JSONException|IllegalArgumentException invalid){throw new IOException("Biblioteca de perfis inválida",invalid);}
    }
    private byte[] portable(File file)throws Exception{
        if(!file.exists())return null;
        JSONObject doc=new JSONObject(new String(readBytes(file,LIMIT*3),UTF_8));
        if(!FORMAT.equals(doc.optString("format"))||doc.optInt("version")!=1)throw new IOException("Backup de perfis inválido");
        byte[] data=doc.getString("library").getBytes(UTF_8);
        if(data.length>LIMIT||!hash(data).equals(doc.optString("sha256")))throw new IOException("Backup de perfis danificado");
        validate(data);return data;
    }
    private void publishPortable(File file,byte[] data,byte[] expected)throws Exception{
        byte[] encoded=new JSONObject().put("format",FORMAT).put("version",1)
            .put("sha256",hash(data)).put("library",new String(data,UTF_8)).toString().getBytes(UTF_8);
        if(encoded.length>LIMIT*3)throw new IOException("Backup de perfis muito grande");
        if(!Arrays.equals(expected,portable(file)))throw new IOException("Backup central foi alterado durante a cópia");
        atomic(file,encoded);
        if(!Arrays.equals(data,portable(file)))throw new IOException("Cópia de perfis não confirmada");
    }
    byte[] privateBytes(File file)throws IOException{
        File bak=child(file.getParentFile(),"library.json.bak"),pending=child(file.getParentFile(),"library.json.new");
        if(!file.exists()&&!bak.exists()){
            if(pending.exists())throw new IOException("Gravação de perfis pendente");
            return null;
        }
        if(file.exists()&&!file.isFile()||bak.exists()&&!bak.isFile())throw new IOException("Biblioteca de perfis inválida");
        byte[] bytes=bounded(new AtomicFile(file).openRead(),LIMIT);
        validate(bytes);return bytes;
    }
    void restorePrivate(File file,byte[] bytes)throws Exception{
        check(stop);
        if(bytes.length>LIMIT)throw new IOException("Biblioteca de perfis muito grande");
        validate(bytes);
        atomic(file,bytes);
        if(!Arrays.equals(bytes,privateBytes(file)))throw new IOException("Restauração de perfis não confirmada");
    }
    private static String legacyHash(JSONObject manifest)throws Exception{
        JSONArray list=manifest.optJSONArray("files");
        String found=null;
        if(list==null)return null;
        for(int i=0;i<list.length();i++){
            JSONObject item=list.getJSONObject(i);
            if(!"profiles".equals(item.optString("scope")))continue;
            String value=item.optString("hash");
            if(found!=null||!"library.json".equals(item.optString("path"))||!value.matches("[a-f0-9]{64}"))
                throw new IOException("Backup legado de perfis ambíguo");
            found=value;
        }
        return found;
    }
    private File[] children(File dir)throws IOException{
        File[] files=dir.listFiles();
        if(files==null||files.length>10000)throw new IOException("Inventário de perfis legados indisponível");
        return files;
    }
    // Only recover from an old per-game snapshot when all readable current
    // legacy manifests agree. Never choose one game's possibly stale library.
    // Older generations and originals stay untouched for manual recovery.
    private byte[] legacy(JSONObject manifest,File home)throws Exception{
        String selected=legacyHash(manifest);
        if(selected==null)return null;
        File source=child(child(home,"Confs"),selected+".data");
        byte[] bytes=readBytes(source,LIMIT);
        if(!selected.equals(hash(bytes)))throw new IOException("Backup legado de perfis danificado");
        validate(bytes);
        int visited=0;
        for(File brand:children(root)){
            check(stop);
            if(brand.getName().startsWith(".")||brand.getName().startsWith("-")||!brand.isDirectory()||!LocalGameDiscovery121.safe(brand))continue;
            for(File console:children(brand)){
                check(stop);
                if(!console.isDirectory()||!LocalGameDiscovery121.safe(console))continue;
                File data=child(console,DATA);
                if(!data.exists())continue;
                for(File game:children(data)){
                    check(stop);
                    if(++visited>10000)throw new IOException("Inventário de perfis legados muito grande");
                    if(!game.isDirectory()||!LocalGameDiscovery121.safe(game))continue;
                    File conf=GameVault106.metadata(game),index=child(conf,"arquivos.json");
                    if(!index.exists())continue;
                    String other=legacyHash(GameVault106.read(index));
                    if(other!=null&&!selected.equals(other))throw new IOException("Existem versões diferentes dos perfis legados; originais preservados");
                }
            }
        }
        return bytes;
    }
    File activeDir147()throws IOException{return child(child(root,"- Dados"),"Controles");}
    // Move the existing library into a single active external file. The old
    // private and portable generations are retained as migration originals.
    void activateExternal147(JSONObject legacyManifest,File home)throws Exception{
        check(stop);
        File dir=directory(directory(root,"- Dados"),"Controles");
        File active=child(dir,"library.json"),marker=child(dir,".forja-profiles-147");
        try(RandomAccessFile lock=new RandomAccessFile(child(dir,"library.lock"),"rw");
            java.nio.channels.FileLock held=lock.getChannel().lock()){
            byte[] existing=privateBytes(active);
            if(marker.isFile()||existing!=null){
                if(!marker.exists())atomic(marker,"1".getBytes(UTF_8));
                return;
            }
            File previous=child(dir,"biblioteca.json");
            byte[] local=privateBytes(child(privateDir,"library.json")),portable=portable(previous);
            if(local!=null&&portable!=null&&!Arrays.equals(local,portable)){
                File lastFile=child(privateDir,"central-"+key(root.getCanonicalPath())+".sha256");
                String last=lastFile.isFile()?new String(readBytes(lastFile,64),UTF_8):"";
                if(last.equals(hash(local)))local=portable;
                else if(!last.equals(hash(portable)))throw new IOException("Bibliotecas de perfis divergentes; ambas preservadas");
            }else if(local==null)local=portable;
            if(local==null&&legacyManifest!=null)local=legacy(legacyManifest,home);
            if(local!=null)restorePrivate(active,local);
            atomic(marker,"1".getBytes(UTF_8));
        }
    }
    void sync(JSONObject legacy,File home)throws Exception{
        check(stop);
        File global=child(root,"- Dados"),controls=child(global,"Controles"),external=child(controls,"biblioteca.json");
        File privateFile=child(privateDir,"library.json"),bak=child(privateDir,"library.json.bak"),pending=child(privateDir,"library.json.new");
        // Normal clean installs with no saved controls should not create files.
        if(!privateFile.exists()&&!bak.exists()&&!pending.exists()&&!external.exists()&&
            (legacy==null||legacyHash(legacy)==null))return;
        if(!privateDir.isDirectory()&&!privateDir.mkdir()&&!privateDir.isDirectory())throw new IOException("Pasta privada de perfis indisponível");
        try(RandomAccessFile lock=new RandomAccessFile(child(privateDir,"library.lock"),"rw");
            java.nio.channels.FileLock held=lock.getChannel().lock()){
            byte[] local=privateBytes(privateFile),publicCopy=portable(external);
            File marker=child(privateDir,"central-"+key(root.getCanonicalPath())+".sha256");
            String last=marker.exists()?new String(readBytes(marker,64),UTF_8):"";
            if(!last.isEmpty()&&!last.matches("[a-f0-9]{64}"))throw new IOException("Registro de perfis inválido");
            if(local==null&&publicCopy==null&&legacy!=null)local=legacy(legacy,home);
            if(local==null&&publicCopy==null)return;
            if(publicCopy==null){
                // A deleted previously synchronized copy is recreated from
                // private data, never from an older game's manifest.
                directory(directory(root,"- Dados"),"Controles");
                publishPortable(external,local,publicCopy);
                if(!privateFile.exists())restorePrivate(privateFile,local);
            }else if(local==null){
                restorePrivate(privateFile,publicCopy);local=publicCopy;
            }else if(!Arrays.equals(local,publicCopy)){
                String localHash=hash(local),publicHash=hash(publicCopy);
                if(last.equals(publicHash))publishPortable(external,local,publicCopy);
                else if(last.equals(localHash)){
                    restorePrivate(privateFile,publicCopy);local=publicCopy;
                }else throw new IOException("Bibliotecas de perfis divergentes; ambas preservadas");
            }
            byte[] next=hash(local).getBytes(UTF_8);
            if(!new String(next,UTF_8).equals(last))atomic(marker,next);
        }
    }
}

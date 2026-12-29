package com.mxlfall.forjaemulador;

import java.io.*;
import java.nio.file.*;
import java.security.MessageDigest;
import java.util.*;
import org.json.*;
import static com.mxlfall.forjaemulador.GameTree106.*;

/** Recognize the existing text-only catalog/patch files copied into a bound
 * game's external Traduções folder. Never execute, overwrite or delete a
 * user's files. The runtime continues to use its existing private text path. */
final class LooseTranslation126 {
    private static final String[] NAMES={"catalog.json","patch.json","enabled"};
    private final GameVault106 vault;
    private final File external,local,receipt;
    LooseTranslation126(GameVault106 v)throws IOException{
        vault=v;external=child(v.home,"Traduções");local=v.roots.get("text");
        receipt=child(v.conf,"traducao-copiada-126.json");
    }
    private Map<String,String> fingerprints()throws IOException{
        Map<String,String> result=new LinkedHashMap<>();
        if(!external.exists())return result;
        if(!external.isDirectory()||!LocalGameDiscovery121.safe(external))throw new IOException("Pasta de tradução inválida.");
        for(String name:NAMES){
            check(vault.stop);
            File f=child(external,name);
            if(!f.exists())continue;
            result.put(name,capture(f,null,limit(name)));
        }
        return result;
    }
    private static long limit(String name){return name.equals("enabled")?16:ForjaTranslations.MAX_TOTAL;}
    private String capture(File source,File target,long max)throws IOException{
        if(!LocalGameDiscovery121.safe(source)||!Files.isRegularFile(source.toPath(),LinkOption.NOFOLLOW_LINKS)||source.length()>max)
            throw new IOException("Arquivo de tradução inválido.");
        if(target!=null&&!target.createNewFile())throw new IOException("Destino temporário ocupado.");
        long expected=source.length(),count=0;MessageDigest digest=digest();
        try(InputStream in=Files.newInputStream(source.toPath(),LinkOption.NOFOLLOW_LINKS);
            FileOutputStream out=target==null?null:new FileOutputStream(target)){
            byte[] buf=new byte[65536];int n;
            while((n=in.read(buf))!=-1){
                check(vault.stop);count+=n;
                if(count>max)throw new IOException("Arquivo de tradução excede limite técnico.");
                digest.update(buf,0,n);if(out!=null)out.write(buf,0,n);
            }
            if(out!=null)out.getFD().sync();
        }
        if(count!=expected||source.length()!=expected)throw new IOException("Tradução mudou durante a leitura.");
        String hash=hex(digest.digest());
        if(target!=null&&(target.length()!=count||!hash.equals(sha(target,vault.stop))))throw new IOException("Cópia de tradução inválida.");
        return hash;
    }
    private static boolean samePatch(JSONObject left,JSONObject right)throws JSONException{
        if(left.length()!=right.length())return false;
        for(Iterator<String> keys=left.keys();keys.hasNext();){
            String k=keys.next();
            if(!(left.opt(k) instanceof String)||!left.getString(k).equals(right.opt(k)))return false;
        }
        return true;
    }
    private static JSONObject validatedPatch(File f,Map<String,String> catalog,boolean rpg)throws Exception{
        JSONObject doc=new JSONObject(TranslationFiles.read(f,ForjaTranslations.MAX_TOTAL));
        if(doc.length()>ForjaTranslations.MAX_ROWS)throw new IOException("Tradução grande demais.");
        for(Iterator<String> keys=doc.keys();keys.hasNext();){
            String source=keys.next();Object value=doc.opt(source);
            if(source.length()>65536||!source.equals(catalog.get(ForjaTranslations.digest(source)))||
                !(value instanceof String)||!ForjaTranslations.safeText(source,(String)value,rpg))
                throw new IOException("Tradução copiada não corresponde ao catálogo ou contém tags inválidas.");
        }
        return doc;
    }
    void recover()throws Exception{
        if(local==null)return;
        vault.verifyBinding125();
        Map<String,String> hashes=fingerprints();
        if(hashes.isEmpty())return;
        if(!hashes.containsKey("catalog.json")&&!hashes.containsKey("patch.json")||
            hashes.containsKey("enabled")&&!hashes.containsKey("patch.json"))
            throw new IOException("Cópia de tradução incompleta.");
        String fingerprint=key(hashes.toString());
        File privateCatalog=child(local,"catalog.json"),privatePatch=child(local,"patch.json"),privateEnabled=child(local,"enabled");
        // A copied source is not a live mirror. Once recognized, subsequent
        // legitimate private edits must not be treated as external conflicts.
        JSONObject accepted=GameVault106.read(receipt);
        if(vault.sha.equals(accepted.optString("sha256"))&&fingerprint.equals(accepted.optString("source"))&&
            privateCatalog.isFile()&&(!hashes.containsKey("patch.json")||privatePatch.isFile()))return;
        File parent=local.getParentFile();
        if(!LocalGameDiscovery121.safe(parent)||!parent.isDirectory()&&!parent.mkdirs())throw new IOException("Pasta privada indisponível.");
        File stage=child(parent,".forja-text-126-"+UUID.randomUUID());
        if(!stage.mkdir())throw new IOException("Área temporária indisponível.");
        try{
            for(Map.Entry<String,String> item:hashes.entrySet()){
                File dst=child(stage,item.getKey());
                if(!item.getValue().equals(capture(child(external,item.getKey()),dst,limit(item.getKey()))))throw new IOException("Tradução mudou durante a leitura.");
            }
            File sourceCatalog=child(stage,"catalog.json"),sourcePatch=child(stage,"patch.json"),sourceEnabled=child(stage,"enabled");
            if(privateCatalog.exists()&&!privateCatalog.isFile()||privatePatch.exists()&&!privatePatch.isFile()||
                privateEnabled.exists()&&!privateEnabled.isFile())throw new IOException("Pasta de tradução privada inválida.");
            if(!privateCatalog.exists()&&child(local,"rgss-catalog.hex").exists())
                throw new IOException("Catálogo RGSS privado existente; prepare o catálogo antes de recuperar a cópia.");
            Map<String,String> catalog=privateCatalog.isFile()?ForjaTranslations.readCatalogJson126(privateCatalog,true).texts:null;
            if(sourceCatalog.isFile()){
                Map<String,String> copied=ForjaTranslations.readCatalogJson126(sourceCatalog,true).texts;
                if(catalog!=null&&!catalog.equals(copied))throw new IOException("Catálogo copiado diverge do catálogo atual.");
                if(catalog==null)catalog=copied;
            }
            if(catalog==null)throw new IOException("Falta o catálogo correspondente à tradução.");
            boolean rpg="rpgm".equals(vault.sys);
            JSONObject copied=sourcePatch.isFile()?validatedPatch(sourcePatch,catalog,rpg):null;
            if(privatePatch.isFile()){
                JSONObject current=validatedPatch(privatePatch,catalog,rpg);
                if(copied!=null&&!samePatch(current,copied))throw new IOException("Tradução copiada diverge da tradução atual.");
            }
            if(sourceEnabled.isFile()&&(!"pt-BR".equals(TranslationFiles.read(sourceEnabled,16))||copied==null||copied.length()==0))
                throw new IOException("Ativação de tradução inválida.");
            boolean needsCatalog=!privateCatalog.exists()&&sourceCatalog.isFile();
            boolean needsPatch=!privatePatch.exists()&&copied!=null;
            vault.verifyBinding125();
            if(!hashes.equals(fingerprints()))throw new IOException("Tradução copiada mudou.");
            if(!local.isDirectory()&&!local.mkdir())throw new IOException("Pasta privada indisponível.");
            // No replacement: publication fails if a concurrent writer
            // created the destination. A partial recovery is safely retryable.
            if(needsCatalog)publish(sourceCatalog,privateCatalog,false);
            if(needsPatch)publish(sourcePatch,privatePatch,false);
            if(needsPatch&&sourceEnabled.isFile()&&!privateEnabled.exists())publish(sourceEnabled,privateEnabled,false);
            vault.verifyBinding125();
            GameVault106.write(receipt,new JSONObject().put("sha256",vault.sha).put("source",fingerprint));
        }finally{if(stage.exists())ZipExtraction.remove(stage);}
    }
}

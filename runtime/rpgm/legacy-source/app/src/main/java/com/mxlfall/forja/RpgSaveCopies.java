package com.mxlfall.forja;

import java.io.*;
import java.security.*;
import java.util.*;

/** Immutable, conventional RGSS save copies. Never writes to the game or active Saves. */
public final class RpgSaveCopies {
    private static final long MAX_FILE=64L*1024*1024, MAX_TOTAL=256L*1024*1024;
    private static final int MAX_FILES=128;
    private static final String MANIFEST="manifest.properties";
    private static String ext(int version)throws IOException{
        switch(version){case 1:return "rxdata";case 2:return "rvdata";case 3:return "rvdata2";default:throw new IOException("Motor RGSS inválido.");}
    }
    private static File directory(File f)throws IOException{
        if(!f.getAbsoluteFile().equals(f.getCanonicalFile())||!f.isDirectory())throw new IOException("Pasta inválida: "+f.getName());
        return f;
    }
    private static File child(File dir,String name)throws IOException{
        if(name==null||name.isEmpty()||name.equals(".")||name.equals("..")||name.contains("/")||name.contains("\\"))throw new IOException("Nome inválido.");
        File f=new File(directory(dir),name);
        if(!f.getAbsoluteFile().equals(f.getCanonicalFile()))throw new IOException("Link não permitido: "+name);
        return f;
    }
    private static boolean conventional(String name,int version)throws IOException{
        return name.matches("(?i)Save[0-9]{1,6}\\."+ext(version));
    }
    private static File[] saves(File dir,int version)throws IOException{
        directory(dir);File[] files=dir.listFiles();
        if(files==null)throw new IOException("Não foi possível listar os saves.");
        ArrayList<File> result=new ArrayList<>();HashSet<String> names=new HashSet<>();long total=0;
        for(File f:files){
            if(!conventional(f.getName(),version))continue;
            child(dir,f.getName());
            if(!f.isFile()||f.length()<=0||f.length()>MAX_FILE||!names.add(f.getName().toLowerCase(Locale.ROOT)))throw new IOException("Save inválido: "+f.getName());
            total+=f.length();result.add(f);
            if(result.size()>MAX_FILES||total>MAX_TOTAL)throw new IOException("Limite de tamanho das cópias excedido.");
        }
        result.sort(Comparator.comparing(File::getName));
        if(result.isEmpty())throw new IOException("Nenhum save convencional encontrado. Salve pelo menu do jogo primeiro.");
        return result.toArray(new File[0]);
    }
    private static String digest(File src,File dest)throws IOException{
        MessageDigest sha;
        try{sha=MessageDigest.getInstance("SHA-256");}catch(NoSuchAlgorithmException e){throw new IOException(e);}
        long total=0;
        try(InputStream in=new BufferedInputStream(new FileInputStream(src));
            OutputStream out=dest==null?null:new BufferedOutputStream(new FileOutputStream(dest))){
            byte[] buf=new byte[32768];int n;
            while((n=in.read(buf))!=-1){
                total+=n;if(total>MAX_FILE)throw new IOException("Save grande demais.");
                sha.update(buf,0,n);if(out!=null)out.write(buf,0,n);
            }
        }
        if(total==0)throw new IOException("Save vazio.");
        StringBuilder result=new StringBuilder();
        for(byte b:sha.digest())result.append(String.format(Locale.ROOT,"%02x",b&255));
        return result.toString();
    }
    private static void distinct(File a,File b)throws IOException{
        directory(a);directory(b);
        String x=a.getAbsolutePath(),y=b.getAbsolutePath();
        if(x.equals(y)||x.startsWith(y+File.separator)||y.startsWith(x+File.separator))throw new IOException("Saves e Slots devem ser separados.");
    }
    private static File fresh(File slots,String prefix)throws IOException{
        File f=child(slots,prefix+UUID.randomUUID());
        if(!f.mkdir())throw new IOException("Não foi possível criar pasta temporária.");
        return f;
    }
    private static void cleanup(File temporary){
        // Only flat files created in our private staging directory.
        File[] files=temporary.listFiles();
        if(files!=null)for(File f:files)if(f.isFile())f.delete();
        temporary.delete();
    }
    private static File publish(File temporary,File slots,String prefix)throws IOException{
        File target=child(slots,prefix+UUID.randomUUID());
        if(target.exists()||!temporary.renameTo(target))throw new IOException("Não foi possível publicar a cópia.");
        return target;
    }
    public static File create(File active,File slots,int version)throws IOException{
        distinct(active,slots);
        File[] initial=saves(active,version);
        File staging=fresh(slots,".pending-");
        boolean committed=false;
        try{
            Properties manifest=new Properties();
            manifest.setProperty("version",Integer.toString(version));
            manifest.setProperty("created",Long.toString(System.currentTimeMillis()));
            for(File src:initial){
                File dst=child(staging,src.getName());
                String hash=digest(src,dst);
                if(!hash.equals(digest(dst,null)))throw new IOException("Falha na verificação da cópia.");
                manifest.setProperty("sha256."+src.getName(),hash);
            }
            File[] finalFiles=saves(active,version);
            if(finalFiles.length!=initial.length)throw new IOException("Saves mudaram durante a cópia. Tente novamente.");
            long total=0;
            for(File src:finalFiles){
                total+=src.length();
                if(total>MAX_TOTAL||!digest(src,null).equals(manifest.getProperty("sha256."+src.getName())))throw new IOException("Saves mudaram durante a cópia. Tente novamente.");
            }
            try(FileOutputStream out=new FileOutputStream(child(staging,MANIFEST))){manifest.store(out,"Forja RGSS save copy");out.getFD().sync();}
            File result=publish(staging,slots,"slot-");committed=true;return result;
        }finally{if(!committed)cleanup(staging);}
    }
    public static File[] list(File slots)throws IOException{
        directory(slots);
        File[] files=slots.listFiles(f->f.getName().matches("slot-[0-9a-f-]{36}")&&f.isDirectory());
        if(files==null)throw new IOException("Não foi possível listar Slots.");
        ArrayList<File> safe=new ArrayList<>();
        for(File f:files)try{safe.add(child(slots,f.getName()));}catch(IOException ignored){}
        safe.sort(Comparator.comparingLong(File::lastModified).reversed());
        return safe.toArray(new File[0]);
    }
    private static Properties verified(File slot,int version)throws IOException{
        File manifest=child(slot,MANIFEST);
        if(!manifest.isFile()||manifest.length()>32768)throw new IOException("Manifesto inválido.");
        Properties p=new Properties();
        try(InputStream in=new FileInputStream(manifest)){p.load(in);}catch(IllegalArgumentException e){throw new IOException("Manifesto inválido.",e);}
        if(!Integer.toString(version).equals(p.getProperty("version")))throw new IOException("Cópia de outro motor.");
        File[] files=saves(slot,version);
        if(p.size()!=files.length+2||p.getProperty("created")==null)throw new IOException("Manifesto incompleto.");
        for(File f:files){
            String hash=p.getProperty("sha256."+f.getName());
            if(hash==null||!hash.matches("[0-9a-f]{64}")||!hash.equals(digest(f,null)))throw new IOException("Cópia danificada: "+f.getName());
        }
        return p;
    }
    /** Extract a verified copy into a NEW recovery folder, never overwrite active saves. */
    public static File recover(File slots,String slotName,int version)throws IOException{
        return recoverTo(slots,slotName,version,slots);
    }
    /** New destination only; caller owns the separate recovery directory. */
    static File recoverTo(File slots,String slotName,int version,File destination)throws IOException{
        if(slotName==null||!slotName.matches("slot-[0-9a-f-]{36}"))throw new IOException("Slot inválido.");
        File source=child(slots,slotName);
        Properties manifest=verified(source,version);
        directory(destination);
        if(!destination.equals(slots))distinct(slots,destination);
        File staging=fresh(destination,".pending-");boolean committed=false;
        try{
            long total=0;
            for(File src:saves(source,version)){
                File target=child(staging,src.getName());String hash=digest(src,target);
                total+=target.length();
                if(total>MAX_TOTAL||!hash.equals(manifest.getProperty("sha256."+src.getName()))||!hash.equals(digest(target,null)))throw new IOException("Cópia mudou ou está danificada.");
            }
            File result=publish(staging,destination,"recuperacao-");committed=true;return result;
        }finally{if(!committed)cleanup(staging);}
    }
    /** Remove only our verified flat snapshot after explicit slot replacement/deletion. */
    static void discard(File slots,String name,int version)throws IOException{
        if(name==null||!name.matches("slot-[0-9a-f-]{36}"))throw new IOException("Slot inválido.");
        File folder=child(slots,name);
        verified(folder,version);
        File[] entries=folder.listFiles();
        if(entries==null)throw new IOException("Cópia inacessível.");
        for(File f:entries){
            child(folder,f.getName());
            if(!f.isFile()||(!f.getName().equals(MANIFEST)&&!conventional(f.getName(),version)))
                throw new IOException("Cópia contém arquivos adicionais; preservada.");
        }
        for(File f:entries)if(!f.delete())throw new IOException("Não foi possível remover toda a cópia.");
        if(!folder.delete())throw new IOException("Não foi possível remover pasta da cópia.");
    }
}

package com.mxlfall.forjaemulador;

import java.io.*;
import java.nio.file.*;
import java.security.*;
import java.util.*;
import java.util.function.BooleanSupplier;

/** Import once per engine, without deleting or replacing original/active saves. API 26+. */
final class RenPyOriginalSaves {
    static final class Result {
        int copied, conflicts;
        boolean skipped;
        String message(){return "Saves originais: "+copied+" copiado(s), "+conflicts+" conflito(s) preservado(s).";}
    }
    private static boolean same(File a,File b,BooleanSupplier cancelled)throws IOException{
        if(!a.isFile()||!b.isFile()||a.length()!=b.length())return false;
        return MessageDigest.isEqual(digest(a,cancelled),digest(b,cancelled));
    }
    private static byte[] digest(File file,BooleanSupplier cancelled)throws IOException{
        try{
            MessageDigest d=MessageDigest.getInstance("SHA-256");
            try(InputStream in=new FileInputStream(file)){byte[] buf=new byte[65536];int n;while((n=in.read(buf))!=-1){checkCancelled(cancelled);d.update(buf,0,n);}}
            return d.digest();
        }catch(NoSuchAlgorithmException e){throw new IOException(e);}
    }
    private static boolean plain(File f)throws IOException{return f.getCanonicalFile().equals(f.getAbsoluteFile());}
    private static void checkCancelled(BooleanSupplier cancelled)throws InterruptedIOException{
        if(cancelled.getAsBoolean())throw new InterruptedIOException("Importação de saves cancelada.");
    }
    static Result run(File game,File target)throws IOException{return run(game,target,()->false);}
    static Result run(File game,File target,BooleanSupplier cancelled)throws IOException{
        checkCancelled(cancelled);
        Result result=new Result();
        game=game.getCanonicalFile();target=target.getCanonicalFile();
        if(!target.isDirectory())throw new IOException("Pasta de saves indisponível.");
        File marker=new File(target,".forja-original-saves-imported");
        if(marker.isFile()){result.skipped=true;return result;}
        List<File> dirs=new ArrayList<>();
        dirs.add(new File(game,"saves"));
        if("game".equalsIgnoreCase(game.getName())&&game.getParentFile()!=null)dirs.add(new File(game.getParentFile(),"saves"));
        boolean found=false;
        int inspected=0;
        for(File dir:dirs){
            if(!dir.exists())continue;
            if(!dir.isDirectory()||!plain(dir))continue;
            if(dir.getCanonicalFile().equals(target))continue;
            File[] files=dir.listFiles();
            if(files==null)throw new IOException("Não foi possível ler saves originais.");
            Arrays.sort(files,Comparator.comparing(File::getName));
            for(File src:files){
                checkCancelled(cancelled);
                String name=src.getName();
                // Do not import arbitrary scripts, caches, Forja slots or persistence shared across engine versions.
                if(!name.endsWith(".save")||name.startsWith("forja-")||!src.isFile()||!plain(src))continue;
                found=true;
                if(++inspected>1000)throw new IOException("Muitos saves originais; importação parcial preservada.");
                File dst=new File(target,name);
                if(dst.exists()){
                    if(!plain(dst)||!same(src,dst,cancelled))result.conflicts++;
                    continue;
                }
                long size=src.length(),mtime=src.lastModified();
                if(size>256L*1024*1024||size<=0||target.getUsableSpace()<size+16L*1024*1024)
                    throw new IOException("Espaço insuficiente ou save fora do limite de importação.");
                File tmp=File.createTempFile(".forja-original-",".tmp",target);
                try{
                    try(InputStream in=new FileInputStream(src);FileOutputStream out=new FileOutputStream(tmp)){
                        byte[] buf=new byte[65536];int n;long total=0;
                        while((n=in.read(buf))!=-1){checkCancelled(cancelled);total+=n;if(total>size)throw new IOException("Save mudou durante a cópia.");out.write(buf,0,n);}
                        out.getFD().sync();
                    }
                    if(src.length()!=size||src.lastModified()!=mtime||!same(src,tmp,cancelled))throw new IOException("Save mudou ou cópia não verificada.");
                    checkCancelled(cancelled);
                    try{Files.move(tmp.toPath(),dst.toPath());result.copied++;}
                    catch(FileAlreadyExistsException e){result.conflicts++;}
                }finally{tmp.delete();}
            }
        }
        // A later launch must not resurrect saves the player deliberately deletes.
        checkCancelled(cancelled);
        if(found&&!marker.createNewFile()&&!marker.isFile())throw new IOException("Não foi possível registrar a importação.");
        return result;
    }
}

package com.mxlfall.forjaemulador;

import java.io.*;
import java.nio.file.*;
import java.security.MessageDigest;
import java.util.*;

/**
 * Replayable edits of private metadata. A record can be rewritten in place
 * or rekeyed to a new filename. The original is retained until the prepared
 * destination is durably written and verified. No unrelated file is replaced.
 * Caller serializes these operations and journals the plan before mutation.
 */
final class RootMigrationFile109 {
    static final int LIMIT=512*1024;
    final String source,destination;
    private final byte[] previousHash,replacement;

    RootMigrationFile109(String source,String destination,byte[] previousHash,byte[] replacement){
        if(previousHash==null||previousHash.length!=32||replacement==null||replacement.length>LIMIT||
           !relative(source)||!relative(destination))throw new IllegalArgumentException("Invalid metadata edit");
        this.source=source;this.destination=destination;
        this.previousHash=previousHash.clone();this.replacement=replacement.clone();
    }
    private static boolean relative(String path){
        if(path==null||path.length()>512||path.indexOf('\\')>=0||path.chars().anyMatch(Character::isISOControl))return false;
        for(String part:path.split("/",-1))
            if(part.isEmpty()||part.equals(".")||part.equals(".."))return false;
        return true;
    }
    private static File safe(File root,String rel)throws IOException{
        File base=root.getCanonicalFile(),file=new File(base,rel);
        if(!file.getAbsoluteFile().equals(file.getCanonicalFile())||!file.getPath().startsWith(base.getPath()+File.separator))
            throw new IOException("Unsafe metadata path");
        return file;
    }
    private static boolean exists(File f){return Files.exists(f.toPath(),LinkOption.NOFOLLOW_LINKS);}
    private static byte[] read(File f)throws IOException{
        if(!f.isFile()||Files.isSymbolicLink(f.toPath())||f.length()>LIMIT)throw new IOException("Invalid metadata file");
        byte[] bytes=Files.readAllBytes(f.toPath());
        if(bytes.length>LIMIT)throw new IOException("Metadata exceeds limit");
        return bytes;
    }
    static byte[] hash(byte[] bytes){
        try{return MessageDigest.getInstance("SHA-256").digest(bytes);}
        catch(java.security.NoSuchAlgorithmException e){throw new AssertionError(e);}
    }
    static RootMigrationFile109 prepare(File root,String source,String destination,byte[] original,byte[] replacement)throws IOException{
        RootMigrationFile109 edit=new RootMigrationFile109(source,destination,hash(original),replacement);
        if(!Arrays.equals(original,read(safe(root,source)))||
           (!source.equals(destination)&&exists(safe(root,destination))))throw new IOException("Metadata conflict");
        return edit;
    }
    private boolean isOriginal(File f)throws IOException{return exists(f)&&Arrays.equals(previousHash,hash(read(f)));}
    private boolean isReplacement(File f)throws IOException{return exists(f)&&Arrays.equals(replacement,read(f));}
    void apply(File root)throws IOException{
        File old=safe(root,source),next=safe(root,destination);
        if(old.equals(next)){
            if(isReplacement(old))return;
            if(!isOriginal(old))throw new IOException("Original metadata changed");
            write(next,true);
            if(!isReplacement(next))throw new IOException("Metadata write not verified");
            return;
        }
        if(exists(next)){
            if(!isReplacement(next))throw new IOException("Destination metadata conflict");
            if(!exists(old))return;
        }
        if(!isOriginal(old))throw new IOException("Original metadata changed");
        if(!exists(next))write(next,false);
        if(!isOriginal(old)||!isReplacement(next))throw new IOException("Metadata publication not verified");
        Files.delete(old.toPath());
    }
    private void write(File target,boolean replace)throws IOException{
        File parent=target.getParentFile();
        if(!parent.isDirectory()||!parent.getCanonicalFile().equals(parent.getAbsoluteFile()))
            throw new IOException("Metadata destination unavailable");
        File temp=File.createTempFile(".forja-migrate-",".tmp",parent);
        try{
            try(FileOutputStream out=new FileOutputStream(temp)){out.write(replacement);out.getFD().sync();}
            if(replace){
                if(!isOriginal(target))throw new IOException("Original metadata changed");
                Files.move(temp.toPath(),target.toPath(),StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING);
            }else{
                if(exists(target))throw new IOException("Destination metadata appeared");
                Files.move(temp.toPath(),target.toPath(),StandardCopyOption.ATOMIC_MOVE);
            }
        }finally{Files.deleteIfExists(temp.toPath());}
    }
    void writePlan(DataOutputStream out)throws IOException{
        out.writeUTF(source);out.writeUTF(destination);out.write(previousHash);
        out.writeInt(replacement.length);out.write(replacement);
    }
    static RootMigrationFile109 readPlan(DataInputStream in)throws IOException{
        String source=in.readUTF(),destination=in.readUTF();
        byte[] hash=new byte[32];in.readFully(hash);
        int n=in.readInt();if(n<0||n>LIMIT)throw new IOException("Invalid metadata plan length");
        byte[] replacement=new byte[n];in.readFully(replacement);
        try{return new RootMigrationFile109(source,destination,hash,replacement);}
        catch(IllegalArgumentException e){throw new IOException("Invalid metadata plan",e);}
    }
}

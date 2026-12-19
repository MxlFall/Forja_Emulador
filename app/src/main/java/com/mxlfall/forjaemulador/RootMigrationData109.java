package com.mxlfall.forjaemulador;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;

/**
 * Recoverable relocation of one app-private data directory. A filesystem
 * marker identifies it independently of its old/new path. No overwrite,
 * recursive deletion or copy over a potentially newer save is allowed.
 */
final class RootMigrationData109 {
    final String source,destination,token;
    RootMigrationData109(String source,String destination,String token){
        if(source==null||destination==null||source.equals(destination)||!relative(source)||!relative(destination)||
                !UUID.fromString(token).toString().equals(token))throw new IllegalArgumentException("Invalid private directory move");
        this.source=source;this.destination=destination;this.token=token;
    }
    private static boolean relative(String value){
        if(value.length()>512||value.indexOf('\\')>=0||value.chars().anyMatch(Character::isISOControl))return false;
        for(String piece:value.split("/",-1))if(piece.isEmpty()||piece.equals(".")||piece.equals(".."))return false;
        return true;
    }
    private File resolve(File root,String rel)throws IOException{
        File base=root.getCanonicalFile(),file=new File(base,rel);
        if(!file.getCanonicalFile().equals(file.getAbsoluteFile())||!file.getPath().startsWith(base.getPath()+File.separator))
            throw new IOException("Unsafe private directory");
        return file;
    }
    private static boolean exists(File path){return Files.exists(path.toPath(),LinkOption.NOFOLLOW_LINKS);}
    private File marker(File path){return new File(path,".forja-migration-"+token);}
    private boolean marked(File path)throws IOException{
        if(!path.isDirectory()||Files.isSymbolicLink(path.toPath()))return false;
        File file=marker(path);
        return file.isFile()&&!Files.isSymbolicLink(file.toPath())&&file.length()==token.length()&&
            token.equals(new String(Files.readAllBytes(file.toPath()),StandardCharsets.US_ASCII));
    }
    /** Read-only preflight; the intent is persisted before a marker is created. */
    boolean required(File root)throws IOException{
        File old=resolve(root,source),next=resolve(root,destination);
        if(exists(next))throw new IOException("Private destination already exists");
        if(!exists(old))return false;
        if(!old.isDirectory()||Files.isSymbolicLink(old.toPath()))throw new IOException("Private source is not a directory");
        return true;
    }
    /** A crash before private reservation leaves the original unmarked. */
    void cancelIfPrepared(File root)throws IOException{
        File old=resolve(root,source),next=resolve(root,destination);
        if(exists(next)||!old.isDirectory())throw new IOException("Private migration cannot be cancelled");
        if(exists(marker(old)))cancel(root);
    }
    /** Reserve only an existing source with no destination. */
    boolean prepare(File root)throws IOException{
        File old=resolve(root,source),next=resolve(root,destination);
        if(exists(next))throw new IOException("Private destination already exists");
        if(!exists(old))return false;
        if(!old.isDirectory()||Files.isSymbolicLink(old.toPath()))throw new IOException("Private source is not a directory");
        if(marked(old))return true;
        File marker=marker(old);
        if(!marker.createNewFile())throw new IOException("Private migration marker conflict");
        try(FileOutputStream out=new FileOutputStream(marker)){out.write(token.getBytes(StandardCharsets.US_ASCII));out.getFD().sync();}
        catch(IOException e){Files.deleteIfExists(marker.toPath());throw e;}
        return true;
    }
    /** Resume only when the exact reserved directory is at either endpoint. */
    void move(File root)throws IOException{
        File old=resolve(root,source),next=resolve(root,destination);
        if(!exists(old)&&marked(next))return;
        if(!marked(old)||exists(next))throw new IOException("Private migration conflict");
        File parent=next.getParentFile();
        if(!parent.isDirectory()&&!parent.mkdirs())throw new IOException("Private destination unavailable");
        if(!next.getCanonicalFile().equals(next.getAbsoluteFile()))throw new IOException("Private path changed");
        // Same app-private volume. Never fall back to non-atomic copy/delete.
        Files.move(old.toPath(),next.toPath(),StandardCopyOption.ATOMIC_MOVE);
        if(exists(old)||!marked(next))throw new IOException("Private move not verified");
    }
    /** Remove only the identity marker; the migrated data remains intact. */
    void finish(File root)throws IOException{
        File old=resolve(root,source),next=resolve(root,destination);
        if(exists(old)||!next.isDirectory())throw new IOException("Private move not complete");
        File marker=marker(next);
        if(exists(marker)){
            if(!marked(next))throw new IOException("Private marker changed");
            Files.delete(marker.toPath());
        }
    }
    void cancel(File root)throws IOException{
        File old=resolve(root,source),next=resolve(root,destination);
        if(exists(next)||!marked(old))throw new IOException("Private move cannot be cancelled");
        Files.delete(marker(old).toPath());
    }
}

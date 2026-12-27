package com.mxlfall.forjaemulador;

import java.io.*;
import java.nio.file.*;
import java.nio.file.attribute.BasicFileAttributes;
import java.security.MessageDigest;
import java.util.Locale;
import java.util.Objects;
import java.util.function.BooleanSupplier;
import static java.nio.file.LinkOption.NOFOLLOW_LINKS;

/** Prepare one verified PSP file in private cache without copying a UMD image.
 * This is not a native launch. The caller owns source availability and must
 * close the core before releasing this lease. External games must not be
 * edited while running; a stamp catches normal replacement before launch. */
final class PspLaunch140 implements AutoCloseable {
    final File source,entry;
    final String hash;
    final PspImage140.Info info;
    private final Path stage;
    private final BasicFileAttributes stamp;
    private boolean closed;
    private PspLaunch140(File source,Path stage,File entry,String hash,PspImage140.Info info,BasicFileAttributes stamp){
        this.source=source;this.stage=stage;this.entry=entry;this.hash=hash;this.info=info;this.stamp=stamp;
    }
    private static void cancellation(BooleanSupplier stop)throws InterruptedIOException{
        if(stop.getAsBoolean())throw new InterruptedIOException("Preparação PSP interrompida");
    }
    private static BasicFileAttributes stamp(File game)throws IOException{
        if(!game.isAbsolute()||!game.getCanonicalFile().equals(game))throw new IOException("Caminho PSP redirecionado");
        BasicFileAttributes a=Files.readAttributes(game.toPath(),BasicFileAttributes.class,NOFOLLOW_LINKS);
        if(!a.isRegularFile()||a.size()<40||a.size()>PspImage140.MAX_IMAGE)throw new IOException("Jogo PSP indisponível");
        return a;
    }
    private static boolean same(BasicFileAttributes a,BasicFileAttributes b){
        return a.size()==b.size()&&a.lastModifiedTime().equals(b.lastModifiedTime())&&Objects.equals(a.fileKey(),b.fileKey());
    }
    static PspLaunch140 prepare(File privateCache,File game,BooleanSupplier stop)throws IOException{
        cancellation(stop);
        if(!privateCache.isAbsolute()||!privateCache.getCanonicalFile().equals(privateCache)||
            !Files.isDirectory(privateCache.toPath(),NOFOLLOW_LINKS)||!privateCache.canWrite())throw new IOException("Cache PSP indisponível");
        File source=game.getAbsoluteFile();BasicFileAttributes before=stamp(source);
        PspImage140.Info info=PspImage140.inspect(source);cancellation(stop);
        MessageDigest digest;
        try{digest=MessageDigest.getInstance("SHA-256");}catch(java.security.NoSuchAlgorithmException e){throw new AssertionError(e);}
        long read=0;
        try(InputStream in=Files.newInputStream(source.toPath(),NOFOLLOW_LINKS)){
            byte[] bytes=new byte[262144];int n;
            while((n=in.read(bytes))!=-1){cancellation(stop);read+=n;if(read>before.size())throw new IOException("Origem PSP alterada");digest.update(bytes,0,n);}
        }
        cancellation(stop);
        if(read!=before.size()||!same(before,stamp(source)))throw new IOException("Origem PSP alterada");
        StringBuilder hash=new StringBuilder(64);for(byte b:digest.digest())hash.append(String.format(Locale.ROOT,"%02x",b&255));
        Path stage=Files.createTempDirectory(privateCache.toPath(),"psp-");
        File entry=stage.resolve("game."+info.format).toFile();
        try{
            Files.createSymbolicLink(entry.toPath(),source.toPath());
            PspLaunch140 lease=new PspLaunch140(source,stage,entry,hash.toString(),info,before);
            lease.recheck();cancellation(stop);return lease;
        }catch(IOException|RuntimeException e){
            try{cleanup(stage,entry);}catch(IOException cleanup){e.addSuppressed(cleanup);}throw e;
        }
    }
    void recheck()throws IOException{
        if(closed||!Files.isDirectory(stage,NOFOLLOW_LINKS)||!Files.isSymbolicLink(entry.toPath())||
            !Files.readSymbolicLink(entry.toPath()).equals(source.toPath())||!same(stamp,stamp(source)))
            throw new IOException("Preparação PSP inválida ou origem modificada");
    }
    private static void cleanup(Path stage,File entry)throws IOException{
        // Never walk, recurse, or delete the game source. The lease owns the
        // exact link in its private directory and no other file.
        if(Files.isDirectory(stage,NOFOLLOW_LINKS)){
            if(Files.isSymbolicLink(entry.toPath()))Files.delete(entry.toPath());
            Files.delete(stage);
        }
    }
    @Override public void close()throws IOException{
        if(!closed){cleanup(stage,entry);closed=true;}
    }
}

package com.mxlfall.forjaemulador;

import java.io.*;
import java.nio.*;
import java.nio.channels.FileChannel;
import java.nio.file.*;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Arrays;

/**
 * PSP-only slot envelope. Copies the native snapshot without a second large Java
 * heap allocation and publishes atomically. Integrity is NOT proof of trust:
 * this class does not invoke the upstream deserializer or authorize imports.
 * Core ID must include the exact source revision, patch/build configuration.
 */
final class PspSlot142 {
    static final int MAX_BYTES=128*1024*1024; // provisional ceiling; not a measured core requirement
    private static final byte[] MAGIC={'F','O','R','J','A','P','S','P'};
    private static final int VERSION=1, CHUNK=64*1024, HEADER=8+4+32+32+4, DIGEST=32;
    final byte[] core,game;
    PspSlot142(String coreSha256,String gameSha256){
        core=decode(coreSha256);game=decode(gameSha256);
    }
    private static byte[] decode(String hex){
        if(hex==null||!hex.matches("[0-9a-fA-F]{64}"))throw new IllegalArgumentException("Identidade PSP inválida");
        byte[] out=new byte[32];for(int i=0;i<out.length;i++)out[i]=(byte)Integer.parseInt(hex.substring(i*2,i*2+2),16);
        return out;
    }
    private static MessageDigest digest(){
        try{return MessageDigest.getInstance("SHA-256");}catch(NoSuchAlgorithmException e){throw new AssertionError(e);}
    }
    private static void requireSize(int n)throws IOException{
        if(n<=0||n>MAX_BYTES)throw new IOException("Tamanho do estado PSP não suportado");
    }
    private static Path checked(File dir,String name)throws IOException{
        if(dir==null||!dir.isAbsolute()||!dir.equals(dir.getCanonicalFile())||!Files.isDirectory(dir.toPath(),LinkOption.NOFOLLOW_LINKS))
            throw new IOException("Pasta de slots PSP inválida");
        if(name==null||!(name.equals("continue.state")||name.matches("slot-[1-7]-[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}\\.state")))
            throw new IOException("Nome de slot PSP inválido");
        Path target=dir.toPath().resolve(name);
        if(Files.exists(target,LinkOption.NOFOLLOW_LINKS)&&!Files.isRegularFile(target,LinkOption.NOFOLLOW_LINKS))
            throw new IOException("Slot PSP não é arquivo regular");
        return target;
    }
    private byte[] header(int size){
        return ByteBuffer.allocate(HEADER).order(ByteOrder.BIG_ENDIAN)
            .put(MAGIC).putInt(VERSION).put(core).put(game).putInt(size).array();
    }
    private int readHeader(byte[] bytes)throws IOException{
        ByteBuffer b=ByteBuffer.wrap(bytes).order(ByteOrder.BIG_ENDIAN);
        byte[] marker=new byte[8],c=new byte[32],g=new byte[32];
        b.get(marker);int version=b.getInt();b.get(c);b.get(g);int n=b.getInt();
        if(!Arrays.equals(marker,MAGIC)||version!=VERSION||!Arrays.equals(c,core)||!Arrays.equals(g,game))
            throw new IOException("Estado de outro jogo ou versão do PSP");
        requireSize(n);return n;
    }
    private static void put(FileChannel out,ByteBuffer bytes)throws IOException{
        while(bytes.hasRemaining())if(out.write(bytes)<=0)throw new IOException("Gravação do slot PSP incompleta");
    }
    private static void take(FileChannel in,ByteBuffer bytes)throws IOException{
        while(bytes.hasRemaining())if(in.read(bytes)<=0)throw new EOFException("Estado PSP truncado");
    }
    /**
     * Caller owns the immutable snapshot until return, including background writes.
     * No fallback move: failed publication keeps the previous complete file.
     */
    void write(File slots,String name,ByteBuffer snapshot)throws IOException{
        if(snapshot==null)throw new IOException("Estado PSP indisponível");
        ByteBuffer source=snapshot.asReadOnlyBuffer();int size=source.remaining();requireSize(size);
        Path target=checked(slots,name);
        Path temp=Files.createTempFile(slots.toPath(),".forja-state-",".tmp");
        try{
            MessageDigest md=digest();byte[] h=header(size);md.update(h);
            try(FileChannel out=FileChannel.open(temp,StandardOpenOption.WRITE,LinkOption.NOFOLLOW_LINKS)){
                put(out,ByteBuffer.wrap(h));
                byte[] chunk=new byte[CHUNK];
                while(source.hasRemaining()){
                    int n=Math.min(source.remaining(),chunk.length);
                    source.get(chunk,0,n);md.update(chunk,0,n);
                    put(out,ByteBuffer.wrap(chunk,0,n));
                }
                put(out,ByteBuffer.wrap(md.digest()));out.force(true);
            }
            checked(slots,name);
            Files.move(temp,target,StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING);
        }finally{Files.deleteIfExists(temp);}
    }
    /**
     * Integrity scan with bounded memory, no native load. File length and both
     * identities cover the whole stream; unexpected trailing data is rejected.
     */
    int verify(File slots,String name)throws IOException{return readVerified(slots,name,null,null);}
    interface Allocator { ByteBuffer allocate(int bytes)throws IOException; }
    /** Read and verify through the same open descriptor. Caller uses the returned
     * snapshot only for trusted app-created state, never a loose import. */
    ByteBuffer read(File slots,String name)throws IOException{
        return read(slots,name,ByteBuffer::allocateDirect);
    }
    ByteBuffer read(File slots,String name,Allocator allocator)throws IOException{
        ByteBuffer[] target={null};readVerified(slots,name,target,allocator);return target[0];
    }
    private int readVerified(File slots,String name,ByteBuffer[] snapshot,Allocator allocator)throws IOException{
        Path target=checked(slots,name);
        try(FileChannel in=FileChannel.open(target,StandardOpenOption.READ,LinkOption.NOFOLLOW_LINKS)){
            long fileSize=in.size();
            if(fileSize<HEADER+DIGEST+1L||fileSize>HEADER+DIGEST+(long)MAX_BYTES)
                throw new IOException("Tamanho do arquivo PSP inválido");
            byte[] h=new byte[HEADER];take(in,ByteBuffer.wrap(h));int n=readHeader(h);
            if(fileSize!=HEADER+DIGEST+(long)n)throw new IOException("Tamanho do estado PSP inconsistente");
            MessageDigest md=digest();md.update(h);
            ByteBuffer payload=snapshot==null?null:allocator.allocate(n);
            if(snapshot!=null&&(payload==null||!payload.isDirect()||payload.isReadOnly()||payload.position()!=0||payload.remaining()!=n))
                throw new IOException("Memória de leitura PSP inválida");
            byte[] chunk=new byte[CHUNK];
            for(int left=n;left>0;){
                int count=Math.min(left,chunk.length);take(in,ByteBuffer.wrap(chunk,0,count));
                md.update(chunk,0,count);if(payload!=null)payload.put(chunk,0,count);left-=count;
            }
            byte[] expected=new byte[DIGEST];take(in,ByteBuffer.wrap(expected));
            if(in.read(ByteBuffer.allocate(1))!=-1||in.size()!=fileSize||!MessageDigest.isEqual(md.digest(),expected))
                throw new IOException("Estado PSP danificado");
            if(snapshot!=null){payload.flip();snapshot[0]=payload;}
            return n;
        }
    }
}

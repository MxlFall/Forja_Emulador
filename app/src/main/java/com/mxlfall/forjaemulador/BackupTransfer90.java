package com.mxlfall.forjaemulador;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.Base64;

/** Bounded staging file; the WebView bridge never receives a single giant JSON message. */
final class BackupTransfer90 implements AutoCloseable {
    static final int LIMIT=32*1024*1024, BLOCK=64*1024;
    final File file;final long length;
    private long offset;
    BackupTransfer90(File directory,long expected)throws IOException{
        if(expected<=0||expected>LIMIT||!ZipExtraction.fits(directory.getUsableSpace(),expected))throw new IOException("Espaço ou tamanho inválido");
        length=expected;file=File.createTempFile("forja-backup-", ".tmp",directory);
    }
    void append(long position,String data)throws IOException{
        if(position!=offset||data==null||data.length()>4*((BLOCK+2)/3))throw new IOException("Bloco inválido");
        byte[] raw;
        try{raw=Base64.getDecoder().decode(data);}catch(IllegalArgumentException ex){throw new IOException("Bloco inválido",ex);}
        if(raw.length==0||raw.length>BLOCK||raw.length>length-offset)throw new IOException("Tamanho inválido");
        try(FileOutputStream out=new FileOutputStream(file,true)){out.write(raw);}
        offset+=raw.length;
    }
    void verify()throws IOException{
        if(offset!=length||file.length()!=length)throw new IOException("Backup incompleto");
        try(RandomAccessFile in=new RandomAccessFile(file,"rw")){
            byte[] prefix="{\"format\":\"forja-backup\",\"version\":2,".getBytes(StandardCharsets.UTF_8);
            for(byte b:prefix)if(in.read()!=(b&255))throw new IOException("Formato inválido");
            in.getFD().sync();
        }
    }
    static String block(File file,long at)throws IOException{
        if(at<0||at>file.length())throw new IOException("Posição inválida");
        try(RandomAccessFile in=new RandomAccessFile(file,"r")){
            in.seek(at);byte[] b=new byte[(int)Math.min(BLOCK,in.length()-at)];
            in.readFully(b);return Base64.getEncoder().encodeToString(b);
        }
    }
    @Override public void close(){file.delete();}
}

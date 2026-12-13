package com.mxlfall.forjaemulador;

import java.io.*;
import java.nio.ByteBuffer;
import java.nio.charset.*;
import java.util.*;
import java.util.function.BooleanSupplier;

/** Read-only JNI adapter recovered from the old Forja. Output is validated in AdditionalArchives86. */
final class ForjaRar5Import implements AutoCloseable {
    static boolean matches(File file)throws IOException{
        try(InputStream in=new FileInputStream(file)){
            byte[] magic={0x52,0x61,0x72,0x21,0x1a,0x07,1,0};
            for(byte b:magic)if(in.read()!=(b&255))return false;return true;
        }
    }
    private static final class Native{
        static {System.loadLibrary("forja_rar5");}
        static native long open(byte[] path)throws IOException;
        static native byte[] next(long handle)throws IOException;
        static native long size(long handle)throws IOException;
        static native int read(long handle,byte[] buffer)throws IOException;
        static native void close(long handle);
    }
    private long handle;
    ForjaRar5Import(File file)throws IOException{
        if(!file.isFile()||!matches(file))throw new IOException("RAR5 inválido");
        try{handle=Native.open(file.getCanonicalPath().getBytes(StandardCharsets.UTF_8));}
        catch(LinkageError e){throw new IOException("Leitor RAR5 indisponível nesta compilação",e);}
        if(handle==0)throw new IOException("Não foi possível abrir RAR5");
    }
    AdditionalArchives86.Entry next(BooleanSupplier stop)throws IOException{
        AdditionalArchives86.check(stop);
        byte[] raw=Native.next(handle);if(raw==null)return null;
        long size=Native.size(handle);
        if(size< -1)throw new IOException("Tamanho inválido");
        String name=StandardCharsets.UTF_8.newDecoder().onMalformedInput(CodingErrorAction.REPORT).onUnmappableCharacter(CodingErrorAction.REPORT).decode(ByteBuffer.wrap(raw)).toString().replace('\\','/');
        return new AdditionalArchives86.Entry(name,size==-1,Math.max(0,size),-1);
    }
    void readTo(OutputStream out,byte[] buffer,BooleanSupplier stop)throws IOException{
        int n;
        while(true){
            AdditionalArchives86.check(stop);
            n=Native.read(handle,buffer);if(n==0)return;
            if(n<0||n>buffer.length)throw new IOException("Dados RAR5 inválidos");
            out.write(buffer,0,n);
        }
    }
    static List<AdditionalArchives86.Entry> inspect(File file,BooleanSupplier stop)throws Exception{
        List<AdditionalArchives86.Entry> out=new ArrayList<>();
        try(ForjaRar5Import ar=new ForjaRar5Import(file)){
            AdditionalArchives86.Entry e;
            while((e=ar.next(stop))!=null){
                if(out.size()>=ZipExtraction.MAX_ENTRIES)throw new IOException("Limite de entradas");
                out.add(e);
            }
        }
        return out;
    }
    @Override public void close(){long h=handle;handle=0;if(h!=0)Native.close(h);}
}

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
    // RAR5 block headers: checksum covers the encoded header size plus the header body.
    // Verify the stored payload CRC independently of libarchive's return status.
    private static long u32(DataInput in)throws IOException{
        return (long)in.readUnsignedByte()|((long)in.readUnsignedByte()<<8)|((long)in.readUnsignedByte()<<16)|((long)in.readUnsignedByte()<<24);
    }
    private static long vint(DataInput in,java.util.zip.CRC32 checksum)throws IOException{
        long result=0;
        for(int i=0;i<9;i++){
            int b=in.readUnsignedByte();
            if(checksum!=null)checksum.update(b);
            result|=(long)(b&127)<<(7*i);
            if((b&128)==0)return result;
        }
        throw new IOException("Inteiro RAR5 fora do limite");
    }
    private static long vint(DataInput in)throws IOException{return vint(in,null);}
    private static String name(byte[] raw)throws IOException{
        return StandardCharsets.UTF_8.newDecoder().onMalformedInput(CodingErrorAction.REPORT).onUnmappableCharacter(CodingErrorAction.REPORT).decode(ByteBuffer.wrap(raw)).toString().replace('\\','/');
    }
    // RAR5 file extra records: each length includes the type and its data.
    private static byte[] checkFileExtras(byte[] raw,int length,BooleanSupplier stop)throws IOException{
        if(length==0)return null;
        byte[] blake=null;
        ByteArrayInputStream bytes=new ByteArrayInputStream(raw,raw.length-length,length);
        DataInputStream in=new DataInputStream(bytes);
        int records=0;
        while(bytes.available()>0){
            AdditionalArchives86.check(stop);
            if(++records>1024)throw new IOException("Limite de registros extras RAR5");
            long size=vint(in);
            if(size<1||size>bytes.available())throw new IOException("Registro extra RAR5 inválido");
            int before=bytes.available();
            long kind=vint(in);
            int used=before-bytes.available();
            if(used>size)throw new IOException("Tipo extra RAR5 inválido");
            if(kind==1)throw new IOException("RAR5 com dados criptografados não suportado");
            if(kind==5)throw new IOException("Redirecionamento RAR5 não suportado");
            byte[] field=new byte[(int)size-used];in.readFully(field);
            if(kind==2){
                DataInputStream hash=new DataInputStream(new ByteArrayInputStream(field));
                if(vint(hash)==0){
                    if(blake!=null||hash.available()!=32)throw new IOException("Hash BLAKE2sp RAR5 inválido");
                    blake=new byte[32];hash.readFully(blake);
                }
            }
        }
        return blake;
    }
    static List<AdditionalArchives86.Entry> headers(File file,BooleanSupplier stop)throws Exception{
        if(!matches(file))throw new IOException("Assinatura RAR5 inválida");
        List<AdditionalArchives86.Entry> out=new ArrayList<>();
        try(RandomAccessFile in=new RandomAccessFile(file,"r")){
            in.seek(8);
            boolean main=false,end=false;long metadata=0;int blocks=0;
            while(in.getFilePointer()<in.length()){
                AdditionalArchives86.check(stop);
                if(++blocks>ZipExtraction.MAX_ENTRIES*2+100)throw new IOException("Limite de registros RAR5");
                long expected=u32(in);
                java.util.zip.CRC32 crc=new java.util.zip.CRC32();
                long len=vint(in,crc);
                if(len<2||len>2L*1024*1024||len>in.length()-in.getFilePointer()||(metadata+=len)>32L*1024*1024)throw new IOException("Limite de cabeçalhos RAR5");
                byte[] raw=new byte[(int)len];in.readFully(raw);crc.update(raw);
                if(crc.getValue()!=expected)throw new IOException("CRC do cabeçalho RAR5 inválido");
                ByteArrayInputStream bytes=new ByteArrayInputStream(raw);
                DataInputStream h=new DataInputStream(bytes);
                long type=vint(h),flags=vint(h),extra=(flags&1)!=0?vint(h):0,packed=(flags&2)!=0?vint(h):0;
                if((flags&0x18)!=0||extra>bytes.available()||packed>in.length()-in.getFilePointer())throw new IOException("RAR5 dividido ou inválido");
                if(type==4)throw new IOException("RAR5 com cabeçalhos criptografados não suportado");
                if(!main&&type!=1)throw new IOException("Cabeçalho principal RAR5 ausente");
                if(type==1){
                    if(main||packed!=0||(vint(h)&1)!=0)throw new IOException("RAR5 multipartes não suportado");
                    main=true;
                }else if(type==2){
                    long fileFlags=vint(h),size=vint(h);vint(h); // attributes
                    boolean directory=(fileFlags&1)!=0;
                    if((fileFlags&8)!=0)throw new IOException("Tamanho RAR5 desconhecido");
                    if((fileFlags&2)!=0)u32(h); // optional mtime
                    long dataCrc=(fileFlags&4)!=0?u32(h):-1;
                    vint(h);vint(h); // compression info, host OS
                    long nameLen=vint(h);
                    if(nameLen<1||nameLen>4096||nameLen>bytes.available()-extra||out.size()>=ZipExtraction.MAX_ENTRIES)throw new IOException("Nome RAR5 inválido");
                    byte[] n=new byte[(int)nameLen];h.readFully(n);
                    byte[] blake=checkFileExtras(raw,(int)extra,stop);
                    if(!directory&&size>0&&dataCrc<0&&blake==null)throw new IOException("RAR5 sem CRC32 ou BLAKE2sp verificável");
                    out.add(new AdditionalArchives86.Entry(name(n),directory,size,dataCrc,blake));
                }else if(type==3){
                    // Service records are not extracted, but the following data is bounded.
                }else if(type==5){
                    if(packed!=0||(vint(h)&1)!=0)throw new IOException("RAR5 multipartes ou inválido");
                    end=true;break;
                }else if((flags&4)==0)throw new IOException("Cabeçalho RAR5 desconhecido");
                in.seek(in.getFilePointer()+packed);
            }
            if(!main||!end)throw new IOException("RAR5 incompleto");
        }
        return out;
    }
    static List<AdditionalArchives86.Entry> inspect(File file,BooleanSupplier stop)throws Exception{
        List<AdditionalArchives86.Entry> planned=headers(file,stop);
        verifyIndex(file,planned,stop);return planned;
    }
    static void verifyIndex(File file,List<AdditionalArchives86.Entry> planned,BooleanSupplier stop)throws Exception{
        try(ForjaRar5Import ar=new ForjaRar5Import(file)){
            AdditionalArchives86.Entry e;int i=0;
            while((e=ar.next(stop))!=null){
                if(i>=planned.size())throw new IOException("Índice RAR5 inconsistente");
                AdditionalArchives86.Entry prior=planned.get(i++);
                if(!e.path.equals(prior.path)||e.size!=prior.size||e.directory!=prior.directory)throw new IOException("Índice RAR5 inconsistente");
            }
            if(i!=planned.size())throw new IOException("Índice RAR5 incompleto");
        }
    }
    @Override public void close(){long h=handle;handle=0;if(h!=0)Native.close(h);}
}

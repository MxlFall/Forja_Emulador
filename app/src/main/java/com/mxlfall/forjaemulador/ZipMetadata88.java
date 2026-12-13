package com.mxlfall.forjaemulador;
import java.io.*;

/** Bound the central directory before Zip4j allocates entries. ZIP64 sizes remain long. */
final class ZipMetadata88 {
    static int u16(RandomAccessFile r)throws IOException{return r.readUnsignedByte()|(r.readUnsignedByte()<<8);}
    static long u32(RandomAccessFile r)throws IOException{return (long)u16(r)|((long)u16(r)<<16);}
    static long u64(RandomAccessFile r)throws IOException{long low=u32(r),high=u32(r);if(high>0x7fffffffL)throw new IOException("Tamanho ZIP64 inválido");return low|(high<<32);}
    private static long[] zip64(byte[] extra,boolean unpack,boolean pack,boolean local,boolean disk)throws IOException{
        if(!unpack&&!pack&&!local&&!disk)return new long[0];
        try(DataInputStream in=new DataInputStream(new ByteArrayInputStream(extra))){
            while(in.available()>=4){
                int type=in.readUnsignedByte()|(in.readUnsignedByte()<<8);
                int length=in.readUnsignedByte()|(in.readUnsignedByte()<<8);
                if(length>in.available())throw new IOException("Extra ZIP incompleto");
                byte[] field=new byte[length];in.readFully(field);
                if(type!=1)continue;
                java.nio.ByteBuffer b=java.nio.ByteBuffer.wrap(field).order(java.nio.ByteOrder.LITTLE_ENDIAN);
                int needed=(unpack?8:0)+(pack?8:0)+(local?8:0)+(disk?4:0);
                if(length<needed)throw new IOException("Extra ZIP64 incompleto");
                long[] values={unpack?b.getLong():-1,pack?b.getLong():-1,local?b.getLong():-1,disk?Integer.toUnsignedLong(b.getInt()):-1};
                if(unpack&&values[0]<0||pack&&values[1]<0||local&&values[2]<0)throw new IOException("Tamanho ZIP64 inválido");
                return values;
            }
        }
        throw new IOException("Extra ZIP64 ausente");
    }
    static void check(File file)throws IOException{
        try(RandomAccessFile r=new RandomAccessFile(file,"r")){
            long len=r.length(),end=-1;
            if(len<22)throw new IOException("ZIP incompleto");
            for(long pos=len-22,min=Math.max(0,len-65557);pos>=min;pos--){
                r.seek(pos);
                if(u32(r)!=0x06054b50L)continue;
                r.seek(pos+20);if(u16(r)==len-pos-22){end=pos;break;}
            }
            if(end<0)throw new IOException("Fim ZIP inválido");
            r.seek(end+4);int disk=u16(r),cdDisk=u16(r),diskCount=u16(r),count16=u16(r);
            long size=u32(r),offset=u32(r),count=count16,limit=end;
            if(disk!=0||cdDisk!=0||diskCount!=count16)throw new IOException("ZIP multipartes");
            if(count16==65535||size==0xffffffffL||offset==0xffffffffL){
                if(end<20)throw new IOException("ZIP64 incompleto");
                r.seek(end-20);
                if(u32(r)!=0x07064b50L||u32(r)!=0)throw new IOException("Localizador ZIP64 inválido");
                long record=u64(r);if(u32(r)!=1||record>end-20-56)throw new IOException("ZIP64 multipartes ou inválido");
                r.seek(record);
                if(u32(r)!=0x06064b50L)throw new IOException("Cabeçalho ZIP64 inválido");
                long recordSize=u64(r);if(recordSize<44||recordSize>end-20-record-12)throw new IOException("Registro ZIP64 inválido");
                u16(r);u16(r);if(u32(r)!=0||u32(r)!=0)throw new IOException("ZIP64 multipartes");
                long entriesOnDisk=u64(r);count=u64(r);if(entriesOnDisk!=count)throw new IOException("ZIP64 multipartes");
                size=u64(r);offset=u64(r);limit=record;
            }
            if(count<1||count>ZipExtraction.MAX_ENTRIES||size>64L*1024*1024||offset>limit||size>limit-offset)throw new IOException("Limite de metadados ZIP");
            long finish=offset+size;r.seek(offset);
            java.util.TreeMap<Long,Long> occupied=new java.util.TreeMap<>();
            for(long i=0;i<count;i++){
                long pos=r.getFilePointer();
                if(finish-pos<46||u32(r)!=0x02014b50L)throw new IOException("Diretório ZIP inválido");
                r.seek(pos+8);
                int flags=u16(r),method=u16(r);
                r.seek(pos+20);
                long packed=u32(r),unpacked=u32(r);
                int nameLength=u16(r),extraLength=u16(r),commentLength=u16(r),entryDisk=u16(r);
                long fields=(long)nameLength+extraLength+commentLength;
                if(nameLength==0||nameLength>4096||fields>finish-pos-46)throw new IOException("Diretório ZIP incompleto");
                r.seek(pos+42);long local=u32(r);
                byte[] name=new byte[nameLength],extra=new byte[extraLength];
                r.readFully(name);r.readFully(extra);
                boolean u=unpacked==0xffffffffL,c=packed==0xffffffffL,l=local==0xffffffffL,d=entryDisk==65535;
                if(u||c||l||d){
                    long[] values=zip64(extra,u,c,l,d);
                    if(u)unpacked=values[0];if(c)packed=values[1];if(l)local=values[2];
                    if(d&&values[3]!=0)throw new IOException("ZIP multipartes");
                }
                if(entryDisk!=0&&!d)throw new IOException("ZIP multipartes");
                if(local>offset||offset-local<30)throw new IOException("Cabeçalho local ZIP fora do arquivo");
                r.seek(local);
                if(u32(r)!=0x04034b50L)throw new IOException("Cabeçalho local ZIP inválido");
                u16(r);int localFlags=u16(r),localMethod=u16(r);
                if(localMethod!=method||(localFlags&0x809)!=(flags&0x809))throw new IOException("Cabeçalho local ZIP inconsistente");
                r.seek(local+26);int localNameLength=u16(r),localExtraLength=u16(r);
                long localFields=(long)localNameLength+localExtraLength;
                if(localNameLength!=nameLength||localFields>offset-local-30||packed>offset-local-30-localFields)throw new IOException("Dados ZIP fora do arquivo");
                long payloadEnd=local+30+localFields+packed;
                java.util.Map.Entry<Long,Long> before=occupied.floorEntry(local),after=occupied.ceilingEntry(local);
                if(before!=null&&before.getValue()>local||after!=null&&after.getKey()<payloadEnd)
                    throw new IOException("Registros ZIP sobrepostos");
                occupied.put(local,payloadEnd);
                byte[] localName=new byte[localNameLength];r.readFully(localName);
                if(!java.util.Arrays.equals(name,localName))throw new IOException("Nome local ZIP inconsistente");
                r.seek(pos+46+fields);
            }
            if(r.getFilePointer()!=finish)throw new IOException("Contagem ZIP inconsistente");
        }
    }
}

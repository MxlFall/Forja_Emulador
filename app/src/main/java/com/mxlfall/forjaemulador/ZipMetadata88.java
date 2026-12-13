package com.mxlfall.forjaemulador;
import java.io.*;

/** Bound the central directory before Zip4j allocates entries. ZIP64 sizes remain long. */
final class ZipMetadata88 {
    static int u16(RandomAccessFile r)throws IOException{return r.readUnsignedByte()|(r.readUnsignedByte()<<8);}
    static long u32(RandomAccessFile r)throws IOException{return (long)u16(r)|((long)u16(r)<<16);}
    static long u64(RandomAccessFile r)throws IOException{long low=u32(r),high=u32(r);if(high>0x7fffffffL)throw new IOException("Tamanho ZIP64 inválido");return low|(high<<32);}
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
            for(long i=0;i<count;i++){
                long pos=r.getFilePointer();
                if(finish-pos<46||u32(r)!=0x02014b50L)throw new IOException("Diretório ZIP inválido");
                r.seek(pos+28);
                long fields=(long)u16(r)+u16(r)+u16(r);
                if(fields>finish-pos-46)throw new IOException("Diretório ZIP incompleto");
                r.seek(pos+46+fields);
            }
            if(r.getFilePointer()!=finish)throw new IOException("Contagem ZIP inconsistente");
        }
    }
}

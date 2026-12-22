package com.mxlfall.forjaemulador;

import java.io.*;
import java.nio.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.zip.Inflater;

/** Bounded PARAM.SFO and ICON0 reader; never mounts or extracts an ISO. */
final class PspMetadata117 {
    static final int SECTOR=2048,MAX=4*1024*1024;
    final String title,code,version,region; final byte[] icon;
    private PspMetadata117(Map<String,String> fields,byte[] icon){
        title=fields.getOrDefault("TITLE","");
        code=fields.getOrDefault("DISC_ID","");
        version=fields.getOrDefault("DISC_VERSION",fields.getOrDefault("APP_VER",""));
        region=code.matches("U[CL]US.*")?"USA":code.matches("U[CL]ES.*")?"Europe":
            code.matches("U[CL]J.*")?"Japan":code.matches("U[CL]AS.*")?"Asia":"";
        this.icon=icon;
    }
    private static ByteBuffer le(byte[] b){return ByteBuffer.wrap(b).order(ByteOrder.LITTLE_ENDIAN);}
    private static String str(byte[] b,int start,int end)throws IOException{
        if(start<0||end<start||end>b.length)throw new IOException("SFO inválido");
        int n=start;while(n<end&&b[n]!=0)n++;
        return new String(b,start,n-start,StandardCharsets.UTF_8).trim();
    }
    static Map<String,String> sfo(byte[] b)throws IOException{
        if(b.length<20||le(b).getInt()!=0x46535000)throw new IOException("PARAM.SFO inválido");
        ByteBuffer x=le(b);int keys=x.getInt(8),values=x.getInt(12),count=x.getInt(16);
        if(count<0||count>128||keys<20+count*16||values<keys||values>b.length)throw new IOException("SFO inválido");
        Map<String,String> map=new HashMap<>();
        for(int i=0;i<count;i++){
            int k=20+i*16,key=keys+(x.getShort(k)&65535),fmt=x.getShort(k+2)&65535,len=x.getInt(k+4),offset=x.getInt(k+12);
            if(key<keys||key>=values||offset<0||len<0||len>4096||(long)values+offset+len>b.length)throw new IOException("SFO fora dos limites");
            if(fmt==0x0204||fmt==0x0004)map.put(str(b,key,values),str(b,values+offset,values+offset+len));
        }
        return map;
    }
    private static byte[] read(RandomAccessFile f,long at,int n)throws IOException{
        if(at<0||n<0||n>MAX||at>f.length()-n)throw new IOException("Imagem PSP incompleta");
        byte[] b=new byte[n];f.seek(at);f.readFully(b);return b;
    }
    private static final class Disk {
        final RandomAccessFile file;long total;int shift;boolean cso;
        Disk(RandomAccessFile f)throws IOException{
            file=f;total=f.length();
            byte[] h=read(f,0,24);
            if(le(h).getInt()==0x4f534943){
                ByteBuffer b=le(h);long bytes=b.getLong(8);
                if(b.getInt(4)!=24||b.getInt(16)!=SECTOR||bytes<=0||bytes>8L*1024*1024*1024||h[20]>1||(h[21]&255)>16)throw new IOException("CSO não suportado");
                total=bytes;shift=h[21]&255;cso=true;
            }
        }
        byte[] sector(long i)throws IOException{
            if(i<0||i>=total/SECTOR)throw new IOException("Setor inválido");
            if(!cso)return read(file,i*SECTOR,SECTOR);
            ByteBuffer idx=le(read(file,24+4*i,8));
            long a=Integer.toUnsignedLong(idx.getInt()),b=Integer.toUnsignedLong(idx.getInt());
            long off=(a&0x7fffffffL)<<shift,end=(b&0x7fffffffL)<<shift;
            if((a&0x80000000L)!=0)return read(file,off,SECTOR);
            if(end<=off||end-off>MAX)throw new IOException("Bloco CSO inválido");
            Inflater inflater=new Inflater(true);
            try{
                inflater.setInput(read(file,off,(int)(end-off)));byte[] out=new byte[SECTOR];
                if(inflater.inflate(out)!=SECTOR||!inflater.finished())throw new IOException("Bloco CSO incompleto");
                return out;
            }catch(java.util.zip.DataFormatException e){throw new IOException("CSO inválido",e);}
            finally{inflater.end();}
        }
        byte[] extent(long start,int bytes)throws IOException{
            if(bytes<0||bytes>MAX||start<0||start*SECTOR+bytes>total)throw new IOException("Extensão ISO inválida");
            byte[] out=new byte[bytes];
            for(int i=0;i<bytes;i+=SECTOR)System.arraycopy(sector(start+i/SECTOR),0,out,i,Math.min(SECTOR,bytes-i));
            return out;
        }
        byte[] child(byte[] dir,String name)throws IOException{
            for(int i=0;i<dir.length;){
                int n=dir[i]&255;if(n==0){i=(i/SECTOR+1)*SECTOR;continue;}
                if(n<34||n>dir.length-i)throw new IOException("Diretório ISO inválido");
                int len=dir[i+32]&255;
                if(33+len>n)throw new IOException("Nome ISO inválido");
                String id=new String(dir,i+33,len,StandardCharsets.US_ASCII).split(";",2)[0];
                if(id.equalsIgnoreCase(name)){
                    ByteBuffer b=le(dir);return extent(Integer.toUnsignedLong(b.getInt(i+2)),b.getInt(i+10));
                }
                i+=n;
            }
            throw new FileNotFoundException(name);
        }
    }
    static PspMetadata117 read(File file,boolean icon)throws IOException{
        try(RandomAccessFile f=new RandomAccessFile(file,"r")){
            byte[] head=read(f,0,40),sfo,png=null;
            if(le(head).getInt()==0x50425000){
                ByteBuffer b=le(head);long start=Integer.toUnsignedLong(b.getInt(8)),end=Integer.toUnsignedLong(b.getInt(12)),iconEnd=Integer.toUnsignedLong(b.getInt(16));
                if(start<40||end<start||end-start>MAX||iconEnd<end||iconEnd-end>MAX)throw new IOException("PBP inválido");
                sfo=read(f,start,(int)(end-start));if(icon&&iconEnd>end)png=read(f,end,(int)(iconEnd-end));
            }else{
                Disk disk=new Disk(f);byte[] pvd=disk.sector(16);
                if(pvd[0]!=1||!"CD001".equals(new String(pvd,1,5,StandardCharsets.US_ASCII)))throw new IOException("ISO PSP inválida");
                ByteBuffer b=le(pvd);byte[] root=disk.extent(Integer.toUnsignedLong(b.getInt(158)),b.getInt(166));
                byte[] game=disk.child(root,"PSP_GAME");sfo=disk.child(game,"PARAM.SFO");
                if(icon)try{png=disk.child(game,"ICON0.PNG");}catch(FileNotFoundException ignored){}
            }
            Map<String,String> data=sfo(sfo);
            if("ME".equals(data.get("CATEGORY"))||data.getOrDefault("TITLE","").isEmpty())throw new IOException("Pacote não identificado como jogo PSP");
            return new PspMetadata117(data,png);
        }
    }
    static boolean accepts(File f){try{read(f,false);return true;}catch(IOException|RuntimeException bad){return false;}}
}

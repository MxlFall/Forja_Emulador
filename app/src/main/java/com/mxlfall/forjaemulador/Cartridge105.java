package com.mxlfall.forjaemulador;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Locale;

/** Bounded private copy. Never hand a content URI or an archive to native code. */
final class Cartridge105 {
    final File file;
    final String hash,title;
    static final int MAX=16*1024*1024;
    static class Invalid extends IOException { Invalid(String reason){super(reason);} }
    private Cartridge105(File f,String h,String t){file=f;hash=h;title=t;}
    static boolean accepts(String system,String name){
        String n=name.toLowerCase(Locale.ROOT);
        return "nes".equals(system)?(n.endsWith(".nes")||n.endsWith(".fds")||n.endsWith(".unf")||n.endsWith(".unif")):"snes".equals(system)&&(n.endsWith(".sfc")||n.endsWith(".smc"));
    }
    static Cartridge105 prepare(File cache,InputStream stream,String system,String name)throws Exception{
        if(!accepts(system,name))throw new Invalid("Use NES, UNIF, FDS, SFC ou SMC.");
        boolean nes="nes".equals(system);
        File file=File.createTempFile("cart-",name.substring(name.lastIndexOf('.')).toLowerCase(Locale.ROOT),cache);
        boolean success=false;
        try{
            try(FileOutputStream out=new FileOutputStream(file)){
                byte[] buf=new byte[65536];int total=0,n;
                while((n=stream.read(buf))!=-1){
                    total+=n;
                    if(total>MAX+512)throw new Invalid("ROM acima do limite de 16 MiB.");
                    out.write(buf,0,n);
                }
            }
            String title=inspect(file,nes);
            MessageDigest hash=MessageDigest.getInstance("SHA-256");
            try(InputStream in=new FileInputStream(file)){
                byte[] buf=new byte[65536];int n;
                while((n=in.read(buf))!=-1)hash.update(buf,0,n);
            }
            StringBuilder id=new StringBuilder();
            for(byte b:hash.digest())id.append(String.format(Locale.ROOT,"%02x",b&255));
            success=true;
            return new Cartridge105(file,id.toString(),title);
        }finally{if(!success)file.delete();}
    }
    private static long size(int low,int high,int unit){
        if(high!=15)return (low+256L*high)*unit;
        return low/4>24?MAX+1L:(1L<<(low/4))*(1+2*(low&3));
    }
    static String inspect(File file,boolean nes)throws IOException{
        try(RandomAccessFile in=new RandomAccessFile(file,"r")){
            long len=in.length();
            if(nes&&file.getName().endsWith(".fds")){
                boolean header=len>=16&&in.readInt()==0x4644531a;
                int count=header?in.read():(int)(len/65500);
                int offset=header?16:0;
                if(count<1||count>8||len!=offset+65500L*count)throw new Invalid("Tamanho de disco FDS inválido.");
                for(int i=0;i<count;i++){
                    in.seek(offset+65500L*i);
                    byte[] mark=new byte[14];
                    if(in.read()!=1)throw new Invalid("Lado FDS incompleto.");
                    in.readFully(mark);
                    if(!"*NINTENDO-HVC*".equals(new String(mark,StandardCharsets.US_ASCII)))throw new Invalid("Disco FDS inválido.");
                }
                return "";
            }
            if(nes&&(file.getName().endsWith(".unif")||file.getName().endsWith(".unf"))){
                if(len<32||len>MAX||in.readInt()!=0x554e4946)throw new Invalid("Cabeçalho UNIF inválido.");
                in.seek(32);boolean mapper=false,program=false;int chunks=0;
                while(in.getFilePointer()<len){
                    if(++chunks>4096||len-in.getFilePointer()<8)throw new Invalid("Índice UNIF inválido.");
                    int type=in.readInt(),n=Integer.reverseBytes(in.readInt());
                    long end=in.getFilePointer()+n;
                    if(n<0||end>len)throw new Invalid("Bloco UNIF incompleto.");
                    if(type==0x4d415052)mapper=n>=4&&n<=256;
                    if(type==0x50524730)program=n>=8192;
                    in.seek(end);
                }
                if(!mapper||!program)throw new Invalid("Placa ou programa UNIF ausente.");
                return "";
            }
            if(nes){
                if(len<16||len>MAX||in.readInt()!=0x4e45531a)throw new Invalid("Cabeçalho iNES inválido.");
                int p=in.read(),c=in.read(),flags=in.read(),type=in.read();
                in.read();int high=(type&12)==8?in.read():0;
                long prg=size(p,high&15,16384),chr=size(c,high>>4,8192);
                if(prg<8192||16+((flags&4)!=0?512:0)+prg+chr>len)throw new Invalid("ROM NES vazia ou incompleta.");
                return "";
            }
            int copier=len%1024==512?512:0;
            if(len-copier>=32768&&len-copier<=MAX&&(len-copier)%1024==0){
                for(int base:new int[]{0x7fc0,0xffc0,0x40ffc0,0x407fc0}){
                    if(base+64+copier>len)continue;
                    in.seek(base+copier);
                    byte[] title=new byte[21];in.readFully(title);
                    int mode=in.read()&0xef;in.read();int exponent=in.read();
                    in.seek(base+copier+0x3d);
                    if(in.read()<128||mode<0x20||mode>0x25||exponent<5||exponent>14)continue;
                    if((len-copier)<=(512L<<exponent))continue;
                    in.seek(base+copier+28);
                    int parity=in.readUnsignedShort()^in.readUnsignedShort();
                    String text=new String(title,StandardCharsets.US_ASCII).trim();
                    return parity==65535&&text.matches("[ -~]{2,21}")?text:"";
                }
            }
            throw new Invalid("Cabeçalho SNES inválido ou ROM incompleta.");
        }
    }
}

package com.mxlfall.forjaemulador;

import java.io.*;
import java.nio.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.zip.Deflater;

public final class PspImage140Test {
    static final int S=2048;
    static void check(boolean ok,String msg){if(!ok)throw new AssertionError(msg);}
    static void put(byte[] b,int p,int n){ByteBuffer.wrap(b,p,4).order(ByteOrder.LITTLE_ENDIAN).putInt(n);}
    static void put16(byte[] b,int p,int n){ByteBuffer.wrap(b,p,2).order(ByteOrder.LITTLE_ENDIAN).putShort((short)n);}
    static void both(byte[] b,int p,int n){put(b,p,n);ByteBuffer.wrap(b,p+4,4).order(ByteOrder.BIG_ENDIAN).putInt(n);}
    static void at(byte[] b,int p,String s){byte[] x=s.getBytes(StandardCharsets.ISO_8859_1);System.arraycopy(x,0,b,p,x.length);}
    static byte[] sfo(String category){
        String[] keys={"CATEGORY","TITLE","DISC_ID","DISC_VERSION"},values={category,"Forja Fixture","TEST00001","1.00"};
        int k=20+16*keys.length,v=k;
        for(String key:keys)v+=key.length()+1;
        int size=v;for(String value:values)size+=value.length()+1;
        byte[] b=new byte[size];at(b,0,"\0PSF");put(b,4,0x101);put(b,8,k);put(b,12,v);put(b,16,keys.length);
        int ko=0,vo=0;
        for(int i=0;i<keys.length;i++){
            int p=20+16*i,n=values[i].length()+1;put16(b,p,ko);put16(b,p+2,0x0204);put(b,p+4,n);put(b,p+8,n);put(b,p+12,vo);
            at(b,k+ko,keys[i]);at(b,v+vo,values[i]);ko+=keys[i].length()+1;vo+=n;
        }
        return b;
    }
    static int rec(byte[] b,int p,String name,int sector,int len,boolean dir){
        int n=33+name.length();if((n&1)!=0)n++;b[p]=(byte)n;both(b,p+2,sector);both(b,p+10,len);
        b[p+25]=(byte)(dir?2:0);b[p+28]=1;b[p+31]=1;b[p+32]=(byte)name.length();at(b,p+33,name);return p+n;
    }
    static byte[] iso(){
        byte[] b=new byte[24*S],meta=sfo("UG");
        int root=16*S;b[root]=1;at(b,root+1,"CD001");b[root+6]=1;both(b,root+80,24);put16(b,root+128,S);b[root+130]=8;
        rec(b,root+156,"\0",18,S,true);b[17*S]=(byte)255;at(b,17*S+1,"CD001");b[17*S+6]=1;
        int p=18*S;p=rec(b,p,"\0",18,S,true);p=rec(b,p,"\1",18,S,true);rec(b,p,"PSP_GAME",19,S,true);
        p=19*S;p=rec(b,p,"\0",19,S,true);p=rec(b,p,"\1",18,S,true);p=rec(b,p,"PARAM.SFO;1",21,meta.length,false);rec(b,p,"SYSDIR",20,S,true);
        p=20*S;p=rec(b,p,"\0",20,S,true);p=rec(b,p,"\1",19,S,true);rec(b,p,"EBOOT.BIN;1",22,20,false);
        System.arraycopy(meta,0,b,21*S,meta.length);at(b,22*S,"\u007fELF");b[22*S+4]=1;b[22*S+5]=1;b[22*S+18]=8;
        return b;
    }
    static byte[] cso(byte[] raw)throws IOException{
        int count=raw.length/S;byte[] h=new byte[24+(count+1)*4];at(h,0,"CISO");put(h,4,24);put(h,8,raw.length);put(h,16,S);h[20]=1;
        ByteArrayOutputStream data=new ByteArrayOutputStream();
        for(int i=0;i<count;i++){
            int offset=h.length+data.size();
            if(i==16||i==22){put(h,24+i*4,offset|0x80000000);data.write(raw,i*S,S);}
            else{
                put(h,24+i*4,offset);byte[] compressed=new byte[S+64];Deflater d=new Deflater(6,true);
                d.setInput(raw,i*S,S);d.finish();int n=d.deflate(compressed);check(d.finished(),"fixture complete");d.end();data.write(compressed,0,n);
            }
        }
        put(h,24+count*4,h.length+data.size());ByteArrayOutputStream out=new ByteArrayOutputStream();out.write(h);data.writeTo(out);return out.toByteArray();
    }
    static byte[] pbp(String category,String psar){
        byte[] s=sfo(category);int exe=40+s.length,end=exe+20;
        byte[] b=new byte[end+psar.length()];at(b,0,"\0PBP");put(b,4,0x10000);put(b,8,40);
        for(int i=1;i<=6;i++)put(b,8+i*4,exe);put(b,36,end);
        System.arraycopy(s,0,b,40,s.length);at(b,exe,"~PSP");at(b,end,psar);return b;
    }
    static void rejected(File f,byte[] b,String reason)throws Exception{
        Files.write(f.toPath(),b);try{PspImage140.inspect(f);throw new AssertionError("accepted "+reason);}catch(IOException expected){}
    }
    public static void main(String[] args)throws Exception{
        Path root=Files.createTempDirectory("forja-psp-image-");
        try{
            byte[] iso=iso(),cso=cso(iso),pbp=pbp("MG","");
            for(var e:Map.of("iso",iso,"cso",cso,"pbp",pbp).entrySet()){
                File f=root.resolve("game."+e.getKey()).toFile();Files.write(f.toPath(),e.getValue());
                PspImage140.Info info=PspImage140.inspect(f);
                check(info.title.equals("Forja Fixture")&&info.id.equals("TEST00001")&&info.format.equals(e.getKey()),"metadata "+e.getKey());
                check(Arrays.equals(e.getValue(),Files.readAllBytes(f.toPath())),"no changes "+e.getKey());
            }
            byte[] fake=iso.clone();at(fake,18*S+68+33,"NOT_GAME");
            rejected(root.resolve("notpsp.iso").toFile(),fake,"generic ISO");
            fake=iso.clone();put(fake,16*S+156+2,9999999);rejected(root.resolve("extent.iso").toFile(),fake,"outside extent");
            fake=cso.clone();put(fake,24+4,0);rejected(root.resolve("index.cso").toFile(),fake,"backwards CSO index");
            fake=cso.clone();fake[20]=2;rejected(root.resolve("version.cso").toFile(),fake,"unverified CSO version");
            rejected(root.resolve("short.cso").toFile(),Arrays.copyOf(cso,cso.length-10),"truncated CSO");
            rejected(root.resolve("ps1.pbp").toFile(),pbp("ME","PSISOIMG00"),"PS1 category");
            rejected(root.resolve("ps1fake.pbp").toFile(),pbp("MG","PSTITLEIMG"),"PS1 PSAR marker");
            fake=pbp.clone();put(fake,36,39);rejected(root.resolve("bad.pbp").toFile(),fake,"PBP descending offsets");
            System.out.println("PASS PSP ISO9660/CSO v1/PBP metadata, PSP vs PS1, malformed bounds and source preservation");
        }finally{try(var all=Files.walk(root)){for(Path f:all.sorted(Comparator.reverseOrder()).toList())Files.delete(f);}}
    }
}

package com.mxlfall.forjaemulador;
import java.io.*;
import java.nio.*;
import java.nio.file.*;
import java.nio.charset.StandardCharsets;
public final class PspMetadata117Test{
    private static void entry(ByteBuffer b,int at,String name,int sector,int size){
        byte[] n=name.getBytes(StandardCharsets.US_ASCII);
        b.position(at);b.put((byte)(33+n.length+(n.length%2==0?1:0))).put((byte)0).putInt(sector).putInt(Integer.reverseBytes(sector)).putInt(size).putInt(Integer.reverseBytes(size));
        b.position(at+32);b.put((byte)n.length).put(n);
    }
    private static byte[] iso(byte[] sfo,boolean psp){
        ByteBuffer b=ByteBuffer.allocate(24*2048).order(ByteOrder.LITTLE_ENDIAN);
        b.position(16*2048);b.put((byte)1).put("CD001".getBytes(StandardCharsets.US_ASCII));
        b.position(16*2048+156);b.put((byte)34).put((byte)0).putInt(20).putInt(Integer.reverseBytes(20)).putInt(2048).putInt(Integer.reverseBytes(2048));
        if(psp){
            entry(b,20*2048,"PSP_GAME",21,2048);
            entry(b,21*2048,"PARAM.SFO;1",22,sfo.length);
            b.position(22*2048);b.put(sfo);
        }else{
            byte[] config="BOOT = cdrom:\\SLUS_123.45;1\r\n".getBytes(StandardCharsets.US_ASCII);
            entry(b,20*2048,"SYSTEM.CNF;1",21,config.length);
            b.position(21*2048);b.put(config);
        }
        return b.array();
    }
    public static void main(String[] args)throws Exception{
        byte[] key="TITLE\0DISC_ID\0DISC_VERSION\0CATEGORY\0".getBytes(StandardCharsets.UTF_8);
        String[] strings={"Forja PSP test","ULUS12345","1.02","MG"};
        int[] keys={0,6,14,27};int values=84+key.length;
        ByteBuffer b=ByteBuffer.allocate(values+80).order(ByteOrder.LITTLE_ENDIAN);
        b.putInt(0x46535000).putInt(0x101).putInt(84).putInt(values).putInt(4);
        int offset=0;
        for(int i=0;i<4;i++){byte[] v=(strings[i]+"\0").getBytes(StandardCharsets.UTF_8);b.putShort((short)keys[i]).putShort((short)0x204).putInt(v.length).putInt(v.length).putInt(offset);offset+=v.length;}
        b.put(key);for(String v:strings)b.put((v+"\0").getBytes(StandardCharsets.UTF_8));
        byte[] sfo=b.array();ByteBuffer pbp=ByteBuffer.allocate(40+sfo.length).order(ByteOrder.LITTLE_ENDIAN);
        pbp.putInt(0x50425000).putInt(0x10000).putInt(40);
        for(int i=0;i<7;i++)pbp.putInt(40+sfo.length);
        pbp.put(sfo);
        File f=File.createTempFile("forja-psp",".pbp");
        try{
            Files.write(f.toPath(),pbp.array());PspMetadata117 m=PspMetadata117.read(f,false);
            if(!m.title.equals(strings[0])||!m.code.equals(strings[1])||!m.region.equals("USA")||!m.version.equals("1.02"))throw new AssertionError();
            Files.write(f.toPath(),new byte[50]);if(PspMetadata117.accepts(f))throw new AssertionError("Invalid PBP");
        }finally{f.delete();}
        File disk=File.createTempFile("forja-iso",".iso"),cso=File.createTempFile("forja-cso",".cso");
        try{
            byte[] image=iso(sfo,true);
            Files.write(disk.toPath(),image);
            if(!PspMetadata117.read(disk,false).code.equals(strings[1]))throw new AssertionError("PSP ISO SFO");
            int n=image.length/2048,offsetCso=24+4*(n+1);
            ByteBuffer compressed=ByteBuffer.allocate(offsetCso+image.length).order(ByteOrder.LITTLE_ENDIAN);
            compressed.putInt(0x4f534943).putInt(24).putLong(image.length).putInt(2048).put((byte)1).put((byte)0).putShort((short)0);
            for(int i=0;i<=n;i++)compressed.putInt((i<n?0x80000000:0)+offsetCso+i*2048);
            compressed.put(image);Files.write(cso.toPath(),compressed.array());
            if(!PspMetadata117.read(cso,false).title.equals(strings[0]))throw new AssertionError("PSP CSO SFO");
            Files.write(disk.toPath(),iso(sfo,false));
            if(!"SLUS-12345".equals(Cartridge105.psSerial117(disk)))throw new AssertionError("PS1 serial");
            if(PspMetadata117.accepts(disk))throw new AssertionError("PS1 ISO misclassified");
        }finally{disk.delete();cso.delete();}
        System.out.println("PSP PBP/ISO/CSO SFO and PS1 serial identity OK");
    }
}

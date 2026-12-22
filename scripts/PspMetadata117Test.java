package com.mxlfall.forjaemulador;
import java.io.*;
import java.nio.*;
import java.nio.file.*;
import java.nio.charset.StandardCharsets;
public final class PspMetadata117Test{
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
        System.out.println("PSP PBP/SFO identity and malformed file rejection OK");
    }
}

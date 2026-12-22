package com.mxlfall.forja;

import java.nio.*;
import java.nio.file.*;
import java.util.*;

/** Original minimal programs. Poll buttons and reflect them in SRAM (GB) or video (GBA). */
public final class HandheldTest {
    private static void check(boolean ok,String why){if(!ok)throw new AssertionError(why);}
    static void signature(byte[] data,int offset,String hex){
        for(int i=0;i<hex.length();i+=2)data[offset++]=(byte)Integer.parseInt(hex.substring(i,i+2),16);
    }
    static byte[] image(String system){
        byte[] data=new byte[32768];
        if(system.equals("gba")){
            ByteBuffer rom=ByteBuffer.wrap(data).order(ByteOrder.LITTLE_ENDIAN);
            rom.putInt(0xea00002e); // ARM B 0xc0
            signature(data,4,"24ffae51699aa2213d84822a09423c00");
            rom.position(0xa0);rom.put("FORJA ADV   FJAE01".getBytes(java.nio.charset.StandardCharsets.US_ASCII));
            data[0xb2]=(byte)0x96;
            int sum=-25;for(int i=0xa0;i<0xbd;i++)sum-=data[i];data[0xbd]=(byte)sum;
            rom.position(0xc0);
            // Display mode 3, BG2. Map KEYINPUT to the first pixel.
            for(int op:new int[]{0xe3a00301,0xe3a01b01,0xe2811003,0xe1c010b0,0xe3a02406,
                0xe2803e13,0xe1d310b0,0xe1c210b0,0xeafffffc})rom.putInt(op);
            rom.position(0x300);rom.put("SRAM_V110".getBytes(java.nio.charset.StandardCharsets.US_ASCII));
        }else{
            signature(data,0x104,"ceed6666cc0d000b03730083000c000d0008111f8889000edccc6ee6ddddd999bbbb67636e0eecccdddc999fbbb9333e");
            data[0x100]=(byte)0xc3;data[0x101]=0x50;data[0x102]=1;
            System.arraycopy("FORJA TEST".getBytes(java.nio.charset.StandardCharsets.US_ASCII),0,data,0x134,10);
            data[0x143]=system.equals("gbc")?(byte)0x80:0;
            data[0x147]=3;data[0x149]=2;
            int sum=0;for(int i=0x134;i<=0x14c;i++)sum-=data[i]+1;data[0x14d]=(byte)sum;
            int offset=0x150;
            for(int b:new int[]{0xf3,0x3e,0x0a,0xea,0x00,0x00,0x3e,0x10,0xe0,0,0xf0,0,0xea,0,0xa0,0x18,0xf9})data[offset++]=(byte)b;
        }
        return data;
    }
    private static void legacy(Path root,Path rom)throws Exception{
        Path old=Files.createDirectory(root.resolve("old-gba")),vault=Files.createDirectory(root.resolve("vault-gba"));
        byte[] digest=java.security.MessageDigest.getInstance("MD5").digest(Files.readAllBytes(rom));
        StringBuilder name=new StringBuilder();
        for(byte b:digest)name.append(String.format(Locale.ROOT,"%02x",b&255));
        byte[] data=new byte[65536];data[37]=91;
        Files.write(old.resolve("cart-1.00000000000000000000000000000000.sav"),data);
        check(GbaBattery111.recover(vault.toFile(),rom.toFile(),old.toFile())==null,"foreign save");
        Path original=Files.write(old.resolve("cart-2."+name+".sav"),data);
        byte[] recovered=GbaBattery111.recover(vault.toFile(),rom.toFile(),old.toFile());
        check(recovered[37]==91&&recovered.length==139264&&recovered[65536]==-1,"legacy SRAM");
        check(Arrays.equals(Files.readAllBytes(original),data),"preserve original");
        byte[] eep=new byte[512];eep[8]=45;
        Files.write(vault.resolve("cart-3."+name+".eep"),eep);
        check(GbaBattery111.recover(vault.toFile(),rom.toFile(),vault.toFile())[131080]==45,"legacy EEPROM");
        try{GbaBattery111.recover(vault.toFile(),rom.toFile(),old.toFile());throw new AssertionError("ambiguous migration");}
        catch(java.io.IOException expected){}
        Files.write(vault.resolve("cart.sram"),data);
        check(GbaBattery111.recover(vault.toFile(),rom.toFile(),old.toFile())==null,"current SRAM wins");
    }
    public static void main(String[] args)throws Exception{
        Path root=Paths.get(args[0]).toAbsolutePath();
        for(String sys:new String[]{"gb","gbc","gba"}){
            Path path=Files.write(root.resolve("test."+sys),image(sys));
            boolean advance=sys.equals("gba");
            if(advance)legacy(root,path);
            ByteBuffer screen=ByteBuffer.allocateDirect(1024*512*4);
            int[] size=new int[3];short[] samples=new short[8192];double[] av=new double[4];
            try{
                RetroNative.open(advance?4:3,path.toString(),root.toString(),0,0,0,screen);
                RetroNative.av(av);
                int pcm=0;
                for(int i=0;i<12;i++)pcm+=RetroNative.run(0,samples,size);
                int pixel=screen.getInt(0);
                if(!advance){
                    int peak=0;
                    for(int i=0;i<160*144*4;i+=4)
                        for(int channel=0;channel<3;channel++)peak=Math.max(peak,screen.get(i+channel)&255);
                    check(peak>128,sys+" bright test background too dark: "+peak);
                }
                byte[] ram=RetroNative.get(0);
                System.out.println(sys+" AV "+Arrays.toString(av)+" size "+Arrays.toString(size)+" PCM "+pcm+" RAM "+(ram==null?0:ram.length));
                check(size[0]==(advance?240:160)&&size[1]==(advance?160:144)&&pcm>0&&av[1]>=8000&&av[1]<=96000,sys+" AV");
                check(ram!=null&&ram.length>0,sys+" battery unavailable");
                byte[] state=RetroNative.get(2);check(state!=null&&state.length>0,sys+" state");
                for(int i=0;i<5;i++)RetroNative.run(256,samples,size);
                check(advance?pixel!=screen.getInt(0):(RetroNative.get(0)[0]&1)==0&&(ram[0]&1)!=0,sys+" A");
                if(advance){
                    for(int mask:new int[]{1024,2048}){
                        for(int i=0;i<4;i++)RetroNative.run(mask,samples,size);
                        check(pixel!=screen.getInt(0),"GBA shoulder "+mask);
                    }
                }
                check(RetroNative.put(2,state),sys+" restore");
                ram[72]=77;
                check(RetroNative.put(0,ram)&&RetroNative.get(0)[72]==77,sys+" battery");
            }finally{RetroNative.close();}
        }
    }
}

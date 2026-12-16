package com.mxlfall.forja;
import java.io.*;
import java.util.Arrays;

/** Original test programs. No third party ROM data. Both expose controller bits
 * and an incrementing frame counter in battery RAM, cycle colors and make sound. */
public final class Cartridges {
    private static class Code extends ByteArrayOutputStream {
        void emit(int... bytes){for(int b:bytes)write(b);}
        void set(int address,int value){emit(0xa9,value,0x8d,address,address>>8);}
        void branch(int op,int label){emit(op,label-size()-2);}
        void waitFor(int port,int value){
            int start=size(); emit(0xad,port,port>>8,0xc9,value);branch(0xd0,start);
        }
    }
    public static byte[] nes(){
        byte[] rom=new byte[16+16384+8192];
        Code c=new Code();
        c.emit(0x78,0xd8,0xa2,0xff,0x9a);
        c.set(0x2000,0);c.set(0x2001,0);
        c.set(0x4015,1);c.set(0x4000,0xbf);c.set(0x4002,0xee);c.set(0x4003,8);
        int loop=c.size();
        c.emit(0x2c,2,0x20);c.branch(0x10,loop); // wait for vblank
        c.set(0x4016,1);c.set(0x4016,0);c.emit(0xa2,8);
        int poll=c.size();
        c.emit(0xad,0x16,0x40,0x4a,0x2e,0,0x60,0xca);c.branch(0xd0,poll);
        c.emit(0xee,2,0x60);c.set(0x2006,0x3f);c.set(0x2006,0);
        c.emit(0xad,2,0x60,0x29,0x0f,0x09,0x10,0x8d,7,0x20);
        c.set(0x2006,0);c.set(0x2006,0);c.emit(0x4c,loop,0x80);
        byte[] header={78,69,83,26,1,1,2};
        System.arraycopy(header,0,rom,0,header.length);
        System.arraycopy(c.toByteArray(),0,rom,16,c.size());
        for(int i=0;i<3;i++)rom[16+16384-5+i*2]=(byte)0x80;
        return rom;
    }
    public static byte[] snes(){
        byte[] rom=new byte[32768];
        Code c=new Code();
        c.emit(0x78,0xd8);c.set(0x2100,0x8f);
        // Upload SPC700 code through the standard IPL handshake. DSP noise
        // channel 0 uses a looping silent BRR block with direct gain.
        Code apu=new Code();
        for(int[] reg:new int[][]{{0x6c,0x3a},{0x5d,3},{0x0c,80},{0x1c,80},{0,40},{1,40},{2,0},{3,16},{4,0},{5,0},{7,100},{0x3d,1},{0x5c,0},{0x4c,1}})
            apu.emit(0x8f,reg[0],0xf2,0x8f,reg[1],0xf3);
        apu.emit(0x2f,0xfe);
        byte[] data=Arrays.copyOf(apu.toByteArray(),0x110);
        data[0x100]=data[0x102]=4;data[0x101]=data[0x103]=3;data[0x104]=3;
        c.waitFor(0x2140,0xaa);
        c.set(0x2142,0);c.set(0x2143,2);c.set(0x2141,1);c.set(0x2140,0xcc);c.waitFor(0x2140,0xcc);
        for(int i=0;i<data.length;i++){c.set(0x2141,data[i]);c.set(0x2140,i);c.waitFor(0x2140,i);}
        c.set(0x2141,0);c.set(0x2140,data.length+1);
        c.set(0x4200,1);c.set(0x2100,15);
        int loop=c.size();
        c.emit(0xad,0x12,0x42);c.branch(0x30,loop);
        int blank=c.size();
        c.emit(0xad,0x12,0x42);c.branch(0x10,blank);
        int poll=c.size();
        c.emit(0xad,0x12,0x42,0x29,1);c.branch(0xd0,poll);
        for(int i=0;i<2;i++)c.emit(0xad,0x18+i,0x42,0x8f,i,0,0x70);
        c.emit(0xaf,2,0,0x70,0x1a,0x8f,2,0,0x70,0x9c,0x21,0x21,0x8d,0x22,0x21,0x9c,0x22,0x21,0x4c,loop,0x80+(loop>>8));
        System.arraycopy(c.toByteArray(),0,rom,0,c.size());
        System.arraycopy("FORJA INPUT TEST     ".getBytes(java.nio.charset.StandardCharsets.US_ASCII),0,rom,0x7fc0,21);
        byte[] info={0x20,2,5,3,1,1,0,-1,-1,0,0};
        System.arraycopy(info,0,rom,0x7fd5,info.length);rom[0x7ffd]=(byte)128;
        int sum=0;for(byte b:rom)sum+=b&255;
        for(int i=0;i<2;i++){rom[0x7fde+i]=(byte)(sum>>(8*i));rom[0x7fdc+i]=(byte)~rom[0x7fde+i];}
        return rom;
    }
}

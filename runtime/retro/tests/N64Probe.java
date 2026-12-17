package com.mxlfall.forja;
import java.io.*;
import java.nio.*;
import java.nio.file.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

/** Original MIPS program starting in DMEM, no proprietary bootstrap. The CPU
 * fills two VI buffers, feeds AI with a square wave and polls Joybus via SI. */
public final class N64Probe {
    final ByteBuffer rom=ByteBuffer.allocate(1024*1024);
    void emit(int op){rom.putInt(op);}
    void li(int r,int val){emit(0x3c000000|(r<<16)|(val>>>16));emit(0x34000000|(r<<21)|(r<<16)|(val&65535));}
    void store(int base,int offset,int val){li(9,val);emit(0xac090000|(base<<21)|offset);}
    void loop(int op,int label){emit(op|(((label-rom.position()-4)/4)&65535));emit(0);}
    void dma(int offset){
        store(14,0,0x2000);store(14,offset,0x1fc007c0);
        int label=rom.position();emit(0x8dc90018);emit(0x31290003);loop(0x15200000,label);store(14,24,0);
    }
    public static byte[] image(){return new N64Probe().assemble();}
    byte[] assemble(){
        rom.putInt(0x80371240).putInt(15).putInt(0x80000400);
        rom.position(32);rom.put("FORJA VI AND SI TEST".getBytes(StandardCharsets.US_ASCII));
        rom.put(59,(byte)'N');rom.put(60,(byte)'F');rom.put(61,(byte)'J');rom.put(62,(byte)'E');
        rom.position(64);
        li(8,0xa0100000);li(10,0xa0140000);li(11,0xa0125800);
        li(12,0xf801f801);li(13,0x07c107c1);
        int fill=rom.position();
        emit(0xad0c0000);emit(0xad4d0000);emit(0x25080004);emit(0x254a0004);loop(0x150b0000,fill);
        li(8,0xa0004000);li(10,0xa0005000);
        int wave=rom.position();
        emit(0x310b0020);emit(0x000b59c0);emit(0x000b6400);emit(0x016c5825);emit(0xad0b0000);emit(0x25080004);loop(0x150a0000,wave);
        li(8,0xa4400000);li(14,0xa4800000);li(15,0xa4500000);li(16,0xa0002000);
        int[] vi={0x320e,0x100000,320,2,0,0x3e52239,525,0xc15,0xc150c15,0x006c02ec,0x002501ff,0xe0204,0x200,0x400};
        for(int i=0;i<vi.length;i++)store(8,i*4,vi[i]);
        store(15,16,1520);store(15,20,15);store(15,8,1);
        li(17,0x100000);li(18,0x40000);
        int main=rom.position();
        store(16,0,0xff010401);store(16,4,0);store(16,8,0xfe000000);store(16,60,1);
        dma(16);dma(4);
        emit(0x8e090004);emit(0xae090080);
        emit(0x8e090084);emit(0x25290001);emit(0xae090084);
        emit(0x02328826);emit(0xad110004);
        store(15,0,0x4000);store(15,4,4096);
        int high=rom.position();emit(0x8d090010);emit(0x31290100);loop(0x11200000,high);
        int low=rom.position();emit(0x8d090010);emit(0x31290100);loop(0x15200000,low);
        loop(0x10000000,main);
        return rom.array();
    }
    public static void main(String[] args)throws Exception{
        int axis=20000<<16;
        if(RetroNative.shapeAxis108(axis,100,0)!=axis||
           RetroNative.shapeAxis108(axis,50,0)!=(10000<<16)||
           RetroNative.shapeAxis108(1000<<16,100,10)!=0||
           (RetroNative.shapeAxis108(32767<<16,150,0)>>16)!=32767)
            throw new AssertionError("analog sensitivity / dead zone");
        int diagonal=20000<<16|20000;
        int shaped=RetroNative.shapeAxis108(diagonal,75,5);
        if((shaped>>16)!=(short)shaped||shaped==0)throw new AssertionError("radial axis symmetry");
        Path dir=Paths.get(args[0]).toAbsolutePath();Files.createDirectories(dir);
        Path cart=dir.resolve("probe.z64");Files.write(cart,image());
        ByteBuffer screen=ByteBuffer.allocateDirect(1024*512*4);
        short[] sound=new short[8192];int[] dims=new int[3];double[] av=new double[4];
        try{
            RetroNative.open(2,cart.toString(),dir.toString(),0,0,0,screen);
            RetroNative.av(av);System.out.println(Arrays.toString(av));
            int heard=0;Set<Integer> colors=new HashSet<>();
            int[] masks={1,2,8,4096,64,16,128,32,4,8192,512,256,1024,2048};
            int[] joybus={0x8000,0x4000,0x1000,0x2000,0x200,0x800,0x100,0x400,0x20,0x10,8,4,2,1};
            for(int k=0;k<masks.length;k++){
                for(int j=0;j<8;j++)RetroNative.run(masks[k],sound,dims);
                if(RetroNative.probe(false)!=(joybus[k]<<16))throw new AssertionError("SI bit "+k);
            }
            for(int i=0;i<135;i++){
                RetroNative.axis(i>50?18000:0,0);
                int samples=RetroNative.run(i>50?1:0,sound,dims);
                if(i%20==0)System.out.printf("%d %dx%d %08x, samples %d pad=%08x%n",i,dims[0],dims[1],screen.getInt(4*(120*320+160)),samples,RetroNative.probe(false));
                for(int j=0;j<samples;j++)if(sound[j]!=0)heard++;
                if(i>20)colors.add(screen.getInt(4*(120*320+160)));
            }
            System.out.println("colors "+colors+" PCM "+heard);
            if(colors.size()<2||heard==0)throw new AssertionError("N64 VI/AI");
            int pad=RetroNative.probe(false);
            if((pad&0xffff0000)!=0x80000000||(pad&0xff00)==0)throw new AssertionError("analog and A");
            int countBeforeSkip=RetroNative.probe(true);
            int center=4*(120*320+160);
            screen.putInt(center,0x12345678);
            RetroNative.videoRead(false);
            for(int i=0;i<12;i++){RetroNative.run(1,sound,dims);if(dims[2]!=0)throw new AssertionError("Skipped frame marked fresh");}
            if(screen.getInt(center)!=0x12345678||RetroNative.probe(true)<=countBeforeSkip)
                throw new AssertionError("presentation skip must not stop emulation or read pixels");
            RetroNative.videoRead(true);
            boolean fresh=false;
            for(int i=0;i<12;i++){RetroNative.run(1,sound,dims);fresh|=dims[2]==1;}
            if(!fresh||screen.getInt(center)==0x12345678)throw new AssertionError("video read did not resume");
            int before=RetroNative.probe(true);
            byte[] state=RetroNative.get(2);
            RetroNative.axis(0,0);
            for(int i=0;i<10;i++)RetroNative.run(0,sound,dims);
            if(RetroNative.probe(false)!=0)throw new AssertionError("release");
            int advanced=RetroNative.probe(true);
            if(!RetroNative.put(2,state))throw new AssertionError("restore rejected");
            int restored=RetroNative.probe(true);
            System.out.println("position before="+before+" advanced="+advanced+" restored="+restored);
            if(restored>=advanced||Math.abs(before-restored)>3)throw new AssertionError("restore");
            if(RetroNative.get(0).length!=296960)throw new AssertionError("battery");
            RetroNative.reset();
            for(int i=0;i<25;i++)RetroNative.run(0,sound,dims);
            System.out.println("state "+state.length+" battery "+RetroNative.get(0).length);
        }finally{RetroNative.close();}
    }
}

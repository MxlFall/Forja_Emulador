package com.mxlfall.forja;
import java.io.*;
import java.nio.*;
import java.util.*;

public final class CoreTest {
    static void check(boolean ok,String msg){if(!ok)throw new AssertionError(msg);}
    static final ByteBuffer video=ByteBuffer.allocateDirect(1024*512*4);
    static final short[] audio=new short[8192];
    static final int[] dims=new int[2];
    static void press(int keys,int expected,boolean snes)throws Exception{
        for(int n=0;n<5;n++)RetroNative.run(keys,audio,dims);
        byte[] mem=RetroNative.get(0);
        int got=(mem[0]&255)+(snes?(mem[1]&255)<<8:0);
        check(got==expected,"keys="+keys+" got="+got+" expected="+expected);
    }
    public static void main(String[] args)throws Exception{
        File dir=new File(args[0]);dir.mkdirs();
        for(int region:new int[]{0,2})for(boolean snes:new boolean[]{false,true}){
            File file=new File(dir,snes?"test.sfc":"test.nes");
            try(FileOutputStream out=new FileOutputStream(file)){out.write(snes?Cartridges.snes():Cartridges.nes());}
            double[] av=new double[4];
            RetroNative.open(snes,file.getPath(),dir.getPath(),region,region==2?1:0,region==2?1:0,video);
            try{
                RetroNative.av(av);System.out.println(file+" "+Arrays.toString(av));
                int sound=0;Set<Integer> colors=new HashSet<>();
                long start=System.nanoTime();
                for(int i=0;i<900;i++){
                    int length=RetroNative.run(0,audio,dims);
                    for(int j=0;j<length;j++)if(audio[j]!=0)sound++;
                    colors.add(video.getInt(4*((dims[1]/2)*dims[0]+dims[0]/2)));
                }
                System.out.printf("900 frames %.3f ms/frame %dx%d colors=%d audio=%d%n",(System.nanoTime()-start)/900e6,dims[0],dims[1],colors.size(),sound);
                check(av[0]>(region==0?59:49)&&av[0]<(region==0?61:51)&&colors.size()>3&&sound>500,"AV");
                if(region==2)check(dims[1]>224,"overscan");
                int[] bits=snes?new int[]{15,14,13,12,11,10,9,8,7,6,5,4}:new int[]{6,-1,5,4,3,2,1,0,7};
                for(int k=0;k<bits.length;k++)if(bits[k]>=0)press(1<<k,1<<bits[k],snes);
                press(0x190,snes?0x980:0x89,snes);
                byte[] state=RetroNative.get(2),ram=RetroNative.get(0);
                press(0,0,snes);
                check(!RetroNative.put(2,new byte[9]),"size mismatch");
                check(RetroNative.put(2,state)&&Arrays.equals(ram,RetroNative.get(0)),"state restoration");
                RetroNative.reset();press(0,0,snes);
                check(RetroNative.put(0,ram)&&Arrays.equals(ram,RetroNative.get(0)),"SRAM");
            }finally{RetroNative.close();}
        }
    }
}

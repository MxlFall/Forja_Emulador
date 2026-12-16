package com.mxlfall.forja;

import java.io.*;
import java.nio.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.*;

/** Original mapper-0 program in UNIF and a generated self-test at the FDS reset vector.
 * The latter only exercises the system ROM socket and video. It cannot boot any game. */
public final class Formats {
    private static void chunk(ByteBuffer b,String id,byte[] bytes){
        b.put(id.getBytes(StandardCharsets.US_ASCII)).putInt(bytes.length).put(bytes);
    }
    public static byte[] unif(){
        ByteBuffer b=ByteBuffer.allocate(32768).order(ByteOrder.LITTLE_ENDIAN);
        b.putInt(0x46494e55).putInt(7);b.position(32);
        chunk(b,"MAPR","NES-NROM-128\0".getBytes(StandardCharsets.US_ASCII));
        chunk(b,"PRG0",Arrays.copyOfRange(Cartridges.nes(),16,16+16384));
        chunk(b,"CHR0",new byte[8192]);
        return Arrays.copyOf(b.array(),b.position());
    }
    public static byte[] disk(){
        byte[] data=new byte[65500*2+16];
        data[0]=70;data[1]=68;data[2]=83;data[3]=26;data[4]=2;
        for(int pos:new int[]{16,65516}){
            byte[] mark="\1*NINTENDO-HVC*".getBytes(StandardCharsets.US_ASCII);
            System.arraycopy(mark,0,data,pos,mark.length);
        }
        return data;
    }
    public static void main(String[] args)throws Exception{
        File base=new File(args[0]);
        for(String ext:new String[]{"unf","unif","fds","smc","nes"}){
            byte[] data;
            boolean snes=ext.equals("smc"),fds=ext.equals("fds");
            if(snes){
                data=new byte[32768+512];System.arraycopy(Cartridges.snes(),0,data,512,32768);
            }else if(fds){
                data=disk();
                byte[] code=Arrays.copyOfRange(Cartridges.nes(),16,16+8192);
                int i=0;
                while((code[i]&255)!=0x4c)i++;
                code[i+2]=(byte)0xe0;code[8191-2]=(byte)0xe0;
                Files.write(new File(base,"disksys.rom").toPath(),code);
            }else if(ext.equals("nes")){
                data=Cartridges.nes();data[7]=8;
            }else data=unif();
            File path=new File(base,"program."+ext);
            Files.write(path.toPath(),data);
            ByteBuffer video=ByteBuffer.allocateDirect(1024*512*4);
            int[] size=new int[2];short[] audio=new short[8192];
            try{
                RetroNative.open(snes,path.getPath(),base.getPath(),0,0,0,video);
                Set<Integer> colors=new HashSet<>();
                for(int i=0;i<100;i++){
                    RetroNative.run(i==20||i==30?2048:i==25?1024:0,audio,size);
                    colors.add(video.getInt(0));
                }
                if(colors.size()<4||!RetroNative.put(2,RetroNative.get(2)))throw new AssertionError(ext+" video or state");
                if(fds&&RetroNative.get(0).length<131000)throw new AssertionError("FDS sides");
                System.out.println("PASS "+ext+" colors="+colors.size());
            }finally{RetroNative.close();}
        }
    }
}

package com.mxlfall.forja;

import java.io.*;
import java.nio.ByteBuffer;
import java.nio.file.Files;
import java.util.*;

/** JNI test with real RetroSaves I/O. No Android Bitmap calls. */
public final class ClassicPersistence159 {
    public static void main(String[] args)throws Exception{
        int id=Integer.parseInt(args[0]);
        File dir=new File(args[1]).getCanonicalFile();
        File[] files=dir.listFiles(f->f.getName().matches("probe[.](sg|sms|md|gg|32x|xex|a26|a78|lnx|pce|ngc|ws|min)")&&f.isFile());
        if(files==null||files.length!=1)throw new AssertionError("Missing diagnostic");
        File home=new File(dir,".Forja/Test/- Dados dos Jogos/Probe");
        File root=new File(home,"Saves/Retro"),slots=new File(home,"Slots"),internal=new File(dir,"recovery");
        Files.createDirectories(root.toPath());Files.createDirectories(slots.toPath());
        String sha=new String(new char[64]).replace((char)0,'0');
        Files.write(new File(home,"Saves/.forja-159").toPath(),sha.getBytes(java.nio.charset.StandardCharsets.US_ASCII));
        ByteBuffer video=ByteBuffer.allocateDirect(1024*1024*4);
        byte[] memory=null;
        int[] shape=new int[4];short[] pcm=new short[8192];
        for(int cycle=0;cycle<2;cycle++){
            RetroSaves saves=new RetroSaves(root,internal,sha,"test-"+id);
            try{
                RetroNative.openClassic(id,files[0].getPath(),root.getPath(),dir.getPath(),0,video);
                for(int i=0;i<120;i++)RetroNative.run(0,pcm,shape);
                if(cycle==0){
                    memory=RetroNative.get(0);
                    if(memory!=null&&memory.length>0){
                        memory[memory.length-1]^=17;
                        if(!RetroNative.put(0,memory))throw new AssertionError("SRAM write");
                        saves.battery(false);
                    }
                    saves.checkpoint();
                    saves.copyImported109(saves.resumeFile(),1,new byte[]{1,2,3});
                    if(!slots.equals(saves.current(1).state.getParentFile()))throw new AssertionError("Slot route");
                }else{
                    saves.battery(true);
                    if(memory!=null&&!Arrays.equals(memory,RetroNative.get(0)))throw new AssertionError("SRAM reload");
                    if(!saves.resume())throw new AssertionError("Continuity");
                    saves.load(1);
                    for(int i=0;i<10;i++)RetroNative.run(0,pcm,shape);
                    saves.delete(1);
                    if(saves.current(1)!=null)throw new AssertionError("Deleted slot");
                    System.out.println("PASS reopen id="+id+" checkpoint, slot, SRAM bytes="+(memory==null?0:memory.length));
                }
            }finally{RetroNative.close();}
        }
    }
}

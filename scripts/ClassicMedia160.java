package com.mxlfall.forja;

import java.io.File;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.file.Files;
import java.util.HashSet;
import java.util.Set;

/**
 * Host JNI test for locally supplied media. Use a separate JVM for each case.
 * Arguments: core ID, staged media, firmware folder, mode, new disposable folder.
 * Never point this at live saves. No files from the media are bundled.
 */
public final class ClassicMedia160 {
    private static int input(int id,int frame){
        switch(id){
            case 17:return frame%120<10?8:0; // Run on PC Engine CD
            case 21:return frame%180<10?2:frame%180<40?1:0; // Keypad 1, then fire
            case 24:
                if(frame%240==0||frame%240==4){
                    boolean[] keys=new boolean[324];
                    keys[13]=frame>=720&&frame%240==0;
                    RetroNative.x68Input(keys,0,0,0);
                }
                return frame>750&&frame%160<6?1:0;
            default:return frame%60<30?0:257;
        }
    }
    public static void main(String[] args)throws Exception{
        int id=Integer.parseInt(args[0]),mode=Integer.parseInt(args[3]);
        File base=new File(args[4]).getCanonicalFile();
        Files.createDirectory(base.toPath());
        File root=new File(base,"Saves/Retro"),slots=new File(base,"Slots");
        Files.createDirectories(root.toPath());
        Files.createDirectories(slots.toPath());
        String hash="2".repeat(64);
        Files.writeString(new File(base,"Saves/.forja-159").toPath(),hash);
        ByteBuffer screen=ByteBuffer.allocateDirect(4194304);
        for(int cycle=0;cycle<2;cycle++){
            RetroSaves saves=new RetroSaves(root,new File(base,"temp"),hash,"local"+id);
            try{
                RetroNative.openClassic(id,args[1],root.getPath(),args[2],mode,screen);
                int[] shape=new int[4];
                short[] pcm=new short[8192];
                int nonzero=0,frames=0;
                Set<Integer> colors=new HashSet<>();
                if(cycle>0){saves.battery(true);saves.load(1);}
                int count=cycle>0?100:id==24?2300:id==17?780:1800;
                for(int i=0;i<count;i++){
                    int n=RetroNative.run(input(id,i),pcm,shape);
                    for(int a=0;a<n;a++)if(pcm[a]!=0)nonzero++;
                    if(shape[2]!=0){
                        frames++;
                        for(int a=0;a<shape[0]*shape[1];a+=263)colors.add(screen.getInt(a*4));
                    }
                }
                System.out.println("cycle="+cycle+" frames="+frames+" colors="+colors.size()+" nonzero="+nonzero);
                if(frames==0||cycle==0&&(colors.size()<2||nonzero==0))throw new AssertionError("no signal");
                if(cycle==0){
                    saves.battery(false);
                    saves.checkpoint();
                    saves.copyImported109(saves.resumeFile(),1,new byte[]{1,2});
                    if(!slots.equals(saves.current(1).state.getParentFile()))throw new IOException("slot path");
                }else{
                    saves.delete(1);
                    if(saves.current(1)!=null)throw new IOException("slot delete");
                }
            }finally{RetroNative.close();}
        }
        System.out.println("PASS staged boot, signals, slot reload, delete");
    }
}

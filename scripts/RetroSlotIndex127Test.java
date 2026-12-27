package com.mxlfall.forja;

import java.io.*;
import java.nio.file.*;
import java.util.*;

public final class RetroSlotIndex127Test {
    static void check(boolean yes,String why){if(!yes)throw new AssertionError(why);}
    static void invalid(File root,int slot)throws Exception{
        try{RetroSlotIndex127.resolve(root,slot);throw new AssertionError("Invalid slot accepted");}
        catch(IOException expected){}
    }
    static void pointer(File f,String base)throws Exception{
        try(DataOutputStream out=new DataOutputStream(new FileOutputStream(f))){out.writeUTF(base);}
    }
    public static void main(String[] args)throws Exception{
        Path tmp=Files.createTempDirectory("forja-slot-").toRealPath();
        File root=tmp.toFile();
        try{
            for(int slot=1;slot<=7;slot++){
                String base="slot-"+slot+"-"+UUID.randomUUID();
                File p=new File(root,"slot-"+slot+".current"),state=new File(root,base+".state"),png=new File(root,base+".png");
                check(RetroSlotIndex127.resolve(root,slot)==null,"Empty "+slot);
                pointer(p,base);invalid(root,slot);
                Files.write(state.toPath(),new byte[]{1,2,3});
                check(base.equals(RetroSlotIndex127.resolve(root,slot)),"Missing preview does not invalidate state");
                check(RetroSlotIndex127.preview(root,png)==null,"No preview");
                Files.write(png.toPath(),new byte[1024*1024+1]);
                check(RetroSlotIndex127.preview(root,png)==null,"Oversized preview");
                check(base.equals(RetroSlotIndex127.resolve(root,slot)),"Oversized preview does not invalidate state");
                Files.delete(png.toPath());Files.createSymbolicLink(png.toPath(),state.toPath());
                check(RetroSlotIndex127.preview(root,png)==null,"Linked preview");
                Files.delete(png.toPath());Files.write(png.toPath(),new byte[8]);
                check(RetroSlotIndex127.preview(root,png).length==8,"Bounded read");
                Files.delete(state.toPath());Files.createSymbolicLink(state.toPath(),png.toPath());
                invalid(root,slot);
                Files.delete(state.toPath());Files.delete(p.toPath());
                Files.createSymbolicLink(p.toPath(),state.toPath());invalid(root,slot);
                Files.delete(p.toPath());pointer(p,"../other");invalid(root,slot);
                pointer(p,base);Files.write(p.toPath(),new byte[]{1},StandardOpenOption.APPEND);invalid(root,slot);
            }
            invalid(root,0);invalid(root,8);
            System.out.println("All seven slot pointers: optional bounded preview, missing state, invalid index and links preserved OK");
        }finally{
            try(java.util.stream.Stream<Path> files=Files.walk(tmp)){
                for(Path p:files.sorted(Comparator.reverseOrder()).toArray(Path[]::new))Files.delete(p);
            }
        }
    }
}

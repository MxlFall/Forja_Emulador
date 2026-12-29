package com.mxlfall.forjaemulador;
import java.io.*;
import java.nio.ByteBuffer;
import java.nio.file.*;
import java.util.Arrays;
public final class PspOverwrite152Test {
    private static void check(boolean good){if(!good)throw new AssertionError("PSP replacement failed");}
    public static void main(String[] args)throws Exception{
        File dir=Files.createTempDirectory("slots152").toFile().getCanonicalFile();
        try{
            PspStates146 slots=new PspStates146(dir,"a".repeat(64),"b".repeat(64));
            for(int slot:new int[]{1,7}){
                slots.write(slot,ByteBuffer.wrap(new byte[]{1}),false);
                String first=slots.state(slot);
                for(int n=2;n<=20;n++){
                    slots.write(slot,ByteBuffer.wrap(new byte[]{(byte)n}),true);
                    check(first.equals(slots.state(slot))&&slots.read(slot).get()==n);
                }
                try{slots.write(slot,ByteBuffer.allocate(0),true);throw new AssertionError();}catch(IOException expected){}
                try{slots.write(slot,ByteBuffer.wrap(new byte[]{0}),false);throw new AssertionError();}catch(IOException expected){}
                check(slots.read(slot).get()==20);
            }
            check(dir.list().length==4);
            check(Arrays.stream(dir.list()).filter(s->s.endsWith(".state")).count()==2);
            System.out.println("PASS 40 PSP saves, two active states, two pointers, failed writes preserved");
        }finally{
            for(File f:dir.listFiles())Files.delete(f.toPath());
            Files.delete(dir.toPath());
        }
    }
}

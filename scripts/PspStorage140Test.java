package com.mxlfall.forjaemulador;

import java.io.*;
import java.nio.file.*;
import java.util.*;

public final class PspStorage140Test {
    static void check(boolean b,String label){if(!b)throw new AssertionError(label);}
    public static void main(String[] args)throws Exception{
        Path scratch=Files.createTempDirectory("forja-psp-data-");
        try{
            Path old=Files.createDirectories(scratch.resolve("Forja"));Files.writeString(old.resolve("keep"),"legacy");
            File root=Files.createDirectories(scratch.resolve(".Forja/Sony/PlayStation Portable/- Dados/Example/Saves/PSP")).toFile().getCanonicalFile();
            PspStorage140 first=PspStorage140.prepare(root);
            check(first.savedata.getPath().endsWith("/MemoryStick/PSP/SAVEDATA"),"native PSP memory");
            check(first.slots.getPath().endsWith("/Slots"),"separate slots");
            Path game=Files.createDirectory(first.savedata.toPath().resolve("TEST00001"));
            Files.writeString(game.resolve("DATA.BIN"),"normal save bytes");
            Files.writeString(first.slots.toPath().resolve("slot-1.current"),"slot bytes");
            // A conservative permission flag must not reject a real writable Memory Stick.
            File conservative=new File(root.getPath()){@Override public boolean canWrite(){return false;}};
            PspStorage140 reopened=PspStorage140.prepare(conservative);
            check(reopened.root.equals(first.root)&&Files.readString(game.resolve("DATA.BIN")).equals("normal save bytes"),"normal data preserved");
            check(Files.readString(first.slots.toPath().resolve("slot-1.current")).equals("slot bytes"),"slot preserved");
            check(Files.readString(old.resolve("keep")).equals("legacy"),"visible legacy untouched");
            check(first.savedata.list().length==1&&first.slots.list().length==1,"no temporary probes left");
            for(String allowed:new String[]{"MemoryStick/PSP/SAVEDATA/TEST00001/DATA.BIN","MemoryStick/PSP/SAVEDATA/TEST00001/PARAM.SFO","Slots/continue.state","Slots/slot-1.current","Slots/slot-7-12345678-1234-1234-1234-123456789abc.state"})
                check(PspStorage140.backupPath(allowed),"allowed "+allowed);
            for(String denied:new String[]{"../other","MemoryStick/PSP/SAVEDATA/../CONFIG","MemoryStick/PSP/SAVEDATA//data","MemoryStick/PSP/SAVEDATA/a/one.tmp","MemoryStick/PSP/SAVEDATA/a/.secret","MemoryStick/PSP/SYSTEM/ppsspp.ini","MemoryStick/PSP/TEXTURES/thing","Slots/untrusted.state","Slots/slot-8.current"})
                check(!PspStorage140.backupPath(denied),"denied "+denied);
            File other=Files.createDirectory(scratch.resolve("other")).toFile();
            Files.createSymbolicLink(other.toPath().resolve("MemoryStick"),first.memoryStick.toPath());
            try{PspStorage140.prepare(other);throw new AssertionError("link accepted");}catch(IOException expected){}
            File absent=scratch.resolve("absent").toFile();
            try{PspStorage140.prepare(absent);throw new AssertionError("missing root accepted");}catch(IOException expected){}
            check(!absent.exists(),"no alternate root");
            System.out.println("PASS PSP Memory Stick / slots, repeated open, no probe residue, backup allowlist and symlink rejection");
        }finally{try(var all=Files.walk(scratch)){for(Path f:all.sorted(Comparator.reverseOrder()).toList())Files.delete(f);}}
    }
}

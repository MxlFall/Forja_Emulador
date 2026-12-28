package com.mxlfall.forjaemulador;

import java.io.*;
import java.nio.file.*;
import java.util.*;

public final class LibraryData109Test {
    private static final String SHA="a".repeat(64);
    private static void state(Path file,String sha,int bytes,int actual)throws IOException{
        try(DataOutputStream out=new DataOutputStream(Files.newOutputStream(file))){
            out.writeUTF("state-v1/core/arm");out.writeUTF(sha);out.writeInt(bytes);out.write(new byte[32]);out.write(new byte[actual]);
        }
    }
    static void require(boolean ok,String message){if(!ok)throw new AssertionError(message);}
    public static void main(String[] args)throws Exception{
        Path root=Files.createTempDirectory("library-data109");
        try{
            for(String sys:new String[]{"vn","rpgm","nes","snes","n64","gb","gbc","gba","ps1","psp"}){
                Path home=Files.createDirectory(root.resolve("Meu jogo "+sys));
                Path saves=Files.createDirectory(home.resolve("Saves")),slots=Files.createDirectory(home.resolve("Slots")),covers=Files.createDirectory(home.resolve("Capas"));
                LibraryData109.Result before=LibraryData109.inspect(home.toFile(),sys,SHA,()->false);
                require(before.candidates==0&&before.covers==0&&before.activeSaves==0&&before.activeSlots==0&&!before.partial,"empty "+sys);
                Files.write(covers.resolve("capa_1x1.png"),new byte[]{1});
                Files.write(covers.resolve("unrelated.png"),new byte[]{1});
                Files.write(saves.resolve("backup.data"),new byte[]{42});
                Files.write(saves.resolve("random.txt"),new byte[]{99});
                boolean console=sys.matches("nes|snes|n64|gb|gbc|gba|ps1");
                Path renamed=slots.resolve(console?"my exported state":sys.equals("vn")?"2-1-LT1.save":"file1.rpgsave");
                if(console){
                    state(renamed,SHA,20,20);
                    state(saves.resolve("other"),"b".repeat(64),20,20);
                    state(saves.resolve("truncated"),SHA,20,8);
                    state(saves.resolve("slot-1-00000000-0000-0000-0000-000000000000.state"),SHA,20,20);
                }else Files.write(renamed,new byte[]{1,2,3});
                Path nativeSave,activeSlot;
                if(console){
                    Path retro=Files.createDirectories(saves.resolve("Retro"));nativeSave=retro.resolve("cart.sram");
                    String base="slot-1-00000000-0000-0000-0000-000000000000";
                    activeSlot=retro.resolve("slot-1.current");
                    try(DataOutputStream out=new DataOutputStream(Files.newOutputStream(activeSlot))){out.writeUTF(base);}
                    Files.write(retro.resolve(base+".state"),new byte[]{7});Files.write(retro.resolve(base+".png"),new byte[]{7});
                }else if(sys.equals("vn")){
                    nativeSave=Files.createDirectories(saves.resolve("RenPy/RenPy8/Saves")).resolve("2-1-LT1.save");
                    activeSlot=Files.createDirectories(saves.resolve("RenPy/RenPy8/Slots")).resolve("forja-quick.save");Files.write(activeSlot,new byte[]{9});
                }else if(sys.equals("rpgm")){
                    nativeSave=Files.createDirectories(saves.resolve("RPG Maker/Saves/MV")).resolve("66696c6531.save");
                    activeSlot=Files.createDirectories(saves.resolve("RPG Maker/Slots/MV")).resolve("666f726a612d717569636b.save");Files.write(activeSlot,new byte[]{9});
                }else{
                    nativeSave=Files.createDirectories(saves.resolve("PSP/MemoryStick/PSP/SAVEDATA/GAME")).resolve("SAVE.data");
                    activeSlot=Files.createDirectories(saves.resolve("PSP/Slots")).resolve("continue.state");Files.write(activeSlot,new byte[]{9});
                    Files.write(Files.createDirectories(saves.resolve("PSP/MemoryStick/PSP/SYSTEM")).resolve("config.ini"),new byte[]{1});
                }
                Files.write(nativeSave,new byte[]{8});Files.write(nativeSave.resolveSibling("ignore.tmp"),new byte[]{7});
                try{Files.createSymbolicLink(saves.resolve(console?"linked":"link"+(sys.equals("vn")?".save":".rpgsave")),renamed);}catch(UnsupportedOperationException|IOException ignored){}
                byte[] original=Files.readAllBytes(renamed);
                LibraryData109.Result after=LibraryData109.inspect(home.toFile(),sys,SHA,()->false);
                require(after.candidates==(sys.equals("psp")?0:1)&&after.covers==1,"candidate/cover "+sys);
                require(after.activeSaves==1&&after.activeSlots==1,"active inventory "+sys);
                require(Arrays.equals(Files.readAllBytes(nativeSave),new byte[]{8}),"active file not rewritten "+sys);
                if(console){Files.write(activeSlot,new byte[]{0,2,65,66});
                    LibraryData109.Result broken=LibraryData109.inspect(home.toFile(),sys,SHA,()->false);
                    require(broken.activeSlots==0&&broken.invalid==2,"broken pointer not active "+sys);}
                require(after.foreign==(console?1:0)&&after.invalid==(console?1:0),"foreign/truncated "+sys);
                require(Arrays.equals(original,Files.readAllBytes(renamed)),"no rewriting");
                Files.delete(renamed);Files.delete(covers.resolve("capa_1x1.png"));Files.delete(nativeSave);Files.delete(activeSlot);
                LibraryData109.Result deleted=LibraryData109.inspect(home.toFile(),sys,SHA,()->false);
                require(deleted.candidates==0&&deleted.covers==0&&deleted.activeSaves==0&&deleted.activeSlots==0,"deletion recognized "+sys);
                try{LibraryData109.inspect(home.toFile(),sys,SHA,()->true);throw new AssertionError("cancel");}
                catch(InterruptedIOException expected){}
            }
            System.out.println("Library inventory: VN/RPGM/NES/SNES/N64/GB/GBC/GBA/PS1/PSP active and loose additions, removals, renamed states, conflicts, cancellation, no writes OK");
        }finally{
            try(java.util.stream.Stream<Path> walk=Files.walk(root)){for(Path p:walk.sorted(Comparator.reverseOrder()).toList())Files.deleteIfExists(p);}
        }
    }
}

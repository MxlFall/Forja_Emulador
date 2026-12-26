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
            for(String sys:new String[]{"vn","rpgm","nes","snes","n64","gb","gbc","gba","ps1"}){
                Path home=Files.createDirectory(root.resolve("Meu jogo "+sys));
                Path saves=Files.createDirectory(home.resolve("Saves")),slots=Files.createDirectory(home.resolve("Slots")),covers=Files.createDirectory(home.resolve("Capas"));
                LibraryData109.Result before=LibraryData109.inspect(home.toFile(),sys,SHA,()->false);
                require(before.candidates==0&&before.covers==0,"empty "+sys);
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
                try{Files.createSymbolicLink(saves.resolve(console?"linked":"link"+(sys.equals("vn")?".save":".rpgsave")),renamed);}catch(UnsupportedOperationException|IOException ignored){}
                byte[] original=Files.readAllBytes(renamed);
                LibraryData109.Result after=LibraryData109.inspect(home.toFile(),sys,SHA,()->false);
                require(after.candidates==1&&after.covers==1,"candidate/cover "+sys);
                require(after.foreign==(console?1:0)&&after.invalid==(console?1:0),"foreign/truncated "+sys);
                require(Arrays.equals(original,Files.readAllBytes(renamed)),"no rewriting");
                Files.delete(renamed);Files.delete(covers.resolve("capa_1x1.png"));
                LibraryData109.Result deleted=LibraryData109.inspect(home.toFile(),sys,SHA,()->false);
                require(deleted.candidates==0&&deleted.covers==0,"deletion recognized "+sys);
                try{LibraryData109.inspect(home.toFile(),sys,SHA,()->true);throw new AssertionError("cancel");}
                catch(InterruptedIOException expected){}
            }
            System.out.println("Library inventory: VN/RPGM/NES/SNES/N64/GB/GBC/GBA/PS1 additions, removals, renamed states, conflicts, cancellation, no writes OK");
        }finally{
            try(java.util.stream.Stream<Path> walk=Files.walk(root)){for(Path p:walk.sorted(Comparator.reverseOrder()).toList())Files.deleteIfExists(p);}
        }
    }
}

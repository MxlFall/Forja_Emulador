package com.mxlfall.forjaemulator;
import java.io.*;
import java.nio.file.*;
import java.util.Comparator;
public final class RpgLaunchSource113Test {
    static void put(File root,String relative)throws IOException{File f=new File(root,relative);Files.createDirectories(f.getParentFile().toPath());Files.write(f.toPath(),new byte[]{1});}
    static void check(boolean ok,String msg){if(!ok)throw new AssertionError(msg);}
    public static void main(String[] args)throws Exception{
        File root=Files.createTempDirectory("rpg-port").toFile().getCanonicalFile();
        try{
            File mv=new File(root,"MV");
            put(mv,"www/index.html");put(mv,"www/js/rpg_core.js");put(mv,"www/data/System.json");
            check("modern".equals(RpgLaunchSource113.kind(mv)),"MV");
            check(RpgLaunchSource113.archive(root,"MV/www/data/System.json").equals(mv),"MV wrapper");
            File xp=new File(root,"XP");put(xp,"Game.ini");put(xp,"Data/System.rxdata");put(xp,"Data/Actors.rxdata");put(xp,"Data/Scripts.rxdata");
            check("classic".equals(RpgLaunchSource113.kind(xp)),"XP");
            check(RpgLaunchSource113.archive(root,"XP/Data/Scripts.rxdata").equals(xp),"RGSS root");
            File old=new File(root,"2000");put(old,"RPG_RT.ldb");put(old,"RPG_RT.lmt");put(old,"RPG_RT.ini");
            try{RpgLaunchSource113.kind(old);throw new AssertionError("2000 incorrectly supported");}catch(IOException expected){}
            try{RpgLaunchSource113.archive(root,"../outside");throw new AssertionError("traversal");}catch(IOException expected){}
            for(String invalid:new String[]{"/MV","MV//www","MV/../XP","MV\\www","MV/./www"}){
                try{RpgLaunchSource113.archive(root,invalid);throw new AssertionError("invalid path accepted: "+invalid);}catch(IOException expected){}
            }
            Files.createSymbolicLink(new File(root,"linked").toPath(),mv.toPath());
            try{RpgLaunchSource113.archive(root,"linked/www");throw new AssertionError("symbolic link accepted");}catch(IOException expected){}
            System.out.println("RPG Maker original detector and extraction routing passed");
        }finally{try(java.util.stream.Stream<Path> files=Files.walk(root.toPath())){for(Path p:files.sorted(Comparator.reverseOrder()).toArray(Path[]::new))Files.deleteIfExists(p);}}
    }
}

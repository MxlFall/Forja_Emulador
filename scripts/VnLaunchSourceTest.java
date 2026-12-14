package com.mxlfall.forjaemulador;
import java.io.*;
import java.nio.file.*;
import java.nio.charset.StandardCharsets;
import java.util.Comparator;
public final class VnLaunchSourceTest {
    static void check(boolean value,String message){if(!value)throw new AssertionError(message);}
    static void put(File root,String path,String content)throws Exception{
        File f=new File(root,path);Files.createDirectories(f.getParentFile().toPath());Files.write(f.toPath(),content.getBytes(StandardCharsets.UTF_8));
    }
    static void rejected(File root,String path)throws Exception{
        try{VnLaunchSource.within(root,path);throw new AssertionError("Accepted "+path);}catch(IOException expected){}
    }
    public static void main(String[] args)throws Exception{
        File root=Files.createTempDirectory("forja-vn-test").toFile().getCanonicalFile();
        try{
            File wrapper=new File(root,"wrapped");
            put(wrapper,"game/script.rpy","label start:\n    return\n");
            put(wrapper,"game/options.rpy","define config.name = 'Test'");
            check(VnLaunchSource.gameDirectory(wrapper)==null,"two files insufficient");
            put(wrapper,"game/screens.rpy","screen main_menu():\n    pass");
            put(wrapper,"renpy/version.txt","7.8.7\n");
            File game=VnLaunchSource.gameDirectory(wrapper);
            check(game.equals(new File(wrapper,"game")),"game folder");
            check(VnLaunchSource.archiveDirectory(root,"wrapped/game/script.rpy").equals(game),"wrapped archive");
            File privateRoot=new File(root,"private");
            VnLaunchSource.Plan a=VnLaunchSource.plan(game,privateRoot,"one","auto");
            VnLaunchSource.Plan b=VnLaunchSource.plan(game,privateRoot,"one","8");
            VnLaunchSource.Plan c=VnLaunchSource.plan(game,privateRoot,"two","auto");
            check(a.engine.equals("7")&&a.version.equals("7.8.7"),"auto legacy");
            check(b.engine.equals("8")&&!a.saves.equals(b.saves),"separate engines");
            check(!a.saves.equals(c.saves)&&!a.saves.equals(a.slots)&&!privateRoot.exists(),"separate games and no writes");
            put(wrapper,"renpy/version.py","version = '8.5.0'");
            check(VnLaunchSource.detect(game).isEmpty(),"ambiguous version");
            check(VnLaunchSource.plan(game,privateRoot,"one","auto").engine.equals("8"),"unknown default");
            check(VnLaunchSource.parseVersion("version = '7.8.7'\nversion = '8.5.0'",false).isEmpty(),"conflicting assignment");
            rejected(root,"../escape");rejected(root,"/absolute");rejected(root,"wrapped//game");rejected(root,"wrapped/./game");rejected(root,"wrapped\\game");
            Files.createSymbolicLink(new File(root,"link").toPath(),wrapper.toPath());rejected(root,"link/game");
            try{VnLaunchSource.plan(game,privateRoot,"one","bad");throw new AssertionError("invalid engine");}catch(IOException expected){}
            File packed=new File(root,"packed");put(packed,"game/data.rpa","RPA-3.0 0000000000000000");
            check(VnLaunchSource.gameDirectory(packed)==null,"archive alone");
            put(packed,"renpy/__init__.py","version = '8.5.0'");put(packed,"game.sh","launcher");
            check(VnLaunchSource.gameDirectory(packed)!=null,"RPA plus engine evidence");
            System.out.println("VN source preparation tests passed");
        }finally{try(java.util.stream.Stream<Path> paths=Files.walk(root.toPath())){for(Path p:paths.sorted(Comparator.reverseOrder()).toArray(Path[]::new))Files.deleteIfExists(p);}}
    }
}

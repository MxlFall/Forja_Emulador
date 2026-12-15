package com.mxlfall.forjaemulador;
import java.io.*;
import java.nio.file.*;
public final class RenPyOriginalSavesTest {
    static void put(File dir,String name,String value)throws Exception{Files.write(new File(dir,name).toPath(),value.getBytes("UTF-8"));}
    static void check(boolean ok){if(!ok)throw new AssertionError();}
    public static void main(String[] args)throws Exception{
        File root=Files.createTempDirectory("forja-save-test").toFile();
        File game=new File(root,"game"),inside=new File(game,"saves"),outside=new File(root,"saves"),target=new File(root,"ForjaSaves");
        check(inside.mkdirs()&&outside.mkdirs()&&target.mkdir());
        put(inside,"1-LT1.save","game");put(outside,"2-LT1.save","root");
        put(outside,"1-LT1.save","conflict");put(outside,"3-LT1.save","old");
        put(target,"3-LT1.save","active");put(inside,"script.rpy","ignore");put(inside,"persistent","ignore");
        try{
            final int[] checks={0};
            RenPyOriginalSaves.run(game,target,()->++checks[0]>=3);
            throw new AssertionError("Expected cancelled copy");
        }catch(InterruptedIOException expected){}
        check(target.list().length==1&&new File(target,"3-LT1.save").exists());
        RenPyOriginalSaves.Result first=RenPyOriginalSaves.run(game,target);
        check(first.copied==2&&first.conflicts==2);
        check(new String(Files.readAllBytes(new File(target,"1-LT1.save").toPath()),"UTF-8").equals("game"));
        check(new String(Files.readAllBytes(new File(target,"3-LT1.save").toPath()),"UTF-8").equals("active"));
        check(new File(outside,"1-LT1.save").isFile()&&!new File(target,"script.rpy").exists()&&!new File(target,"persistent").exists());
        check(new File(target,"2-LT1.save").delete());
        check(RenPyOriginalSaves.run(game,target).skipped&&!new File(target,"2-LT1.save").exists());
        System.out.println("Original RenPy saves import, conflicts, source preservation and no resurrection: OK");
    }
}

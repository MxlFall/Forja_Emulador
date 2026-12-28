package com.mxlfall.forjaemulador;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;

public final class RecoveryScope147Test {
    private static void check(boolean condition,String message){if(!condition)throw new AssertionError(message);}
    private static void rejects(File root,String sha)throws Exception{
        try{RecoveryScope147.key(root,sha);throw new AssertionError("Invalid recovery identity accepted");}
        catch(IOException expected){}
    }
    public static void main(String[] args)throws Exception{
        File parent=Files.createTempDirectory("forja-recovery-scope").toFile().getCanonicalFile();
        File a=new File(parent,"gamepad"),b=new File(parent,"touch");
        try{
            check(a.mkdir()&&b.mkdir(),"fixture roots");
            String sha="a".repeat(64), other="b".repeat(64);
            String first=RecoveryScope147.key(a,sha), second=RecoveryScope147.key(b,sha);
            check(first.matches("[0-9a-f]{64}"),"safe path key");
            check(!first.equals(second),"same ROM in separate vaults must never share recovery");
            check(first.equals(RecoveryScope147.key(a,sha)),"same game and vault resume consistently");
            check(first.equals(RecoveryScope147.key(new File(a,"."),sha)),"canonical path aliases identify the same vault");
            check(!first.equals(RecoveryScope147.key(a,other)),"different ROMs must never share recovery");
            rejects(null,sha);rejects(a,"../bad");rejects(a,null);rejects(new File(parent,"missing"),sha);
            rejects(new File("relative"),sha);
            System.out.println("PASS private recovery isolation and stable same-vault identity");
        }finally{Files.deleteIfExists(a.toPath());Files.deleteIfExists(b.toPath());Files.deleteIfExists(parent.toPath());}
    }
}

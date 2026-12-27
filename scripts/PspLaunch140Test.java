package com.mxlfall.forjaemulador;

import java.io.*;
import java.nio.file.*;
import java.security.MessageDigest;
import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;

public final class PspLaunch140Test {
    static void check(boolean ok,String reason){if(!ok)throw new AssertionError(reason);}
    interface Attempt {void run()throws Exception;}
    static void rejects(Attempt test,String reason)throws Exception{
        try{test.run();throw new AssertionError("accepted "+reason);}catch(IOException expected){}
    }
    public static void main(String[] args)throws Exception{
        Path root=Files.createTempDirectory("forja-psp-launch-");
        try{
            File cache=Files.createDirectory(root.resolve("private")).toFile().getCanonicalFile();
            byte[] iso=PspImage140Test.iso();byte[] cs=PspImage140Test.cso(iso);byte[] pbp=PspImage140Test.pbp("MG","");
            for(var data:Map.of("iso",iso,"cso",cs,"pbp",pbp).entrySet()){
                File game=Files.write(root.resolve("My UMD."+data.getKey()),data.getValue()).toFile().getCanonicalFile();
                try(PspLaunch140 a=PspLaunch140.prepare(cache,game,()->false)){
                    check(a.info.format.equals(data.getKey())&&a.entry.getName().equals("game."+data.getKey()),"format");
                    check(Files.isSymbolicLink(a.entry.toPath())&&a.entry.getCanonicalFile().equals(game),"no oversized copy");
                    check(a.hash.equals(HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(data.getValue()))),"content identity");
                    a.recheck();
                }
                check(Arrays.equals(Files.readAllBytes(game.toPath()),data.getValue()),"source preserved");
                check(cache.list().length==0,"lease cleanup");
            }
            File original=root.resolve("My UMD.iso").toFile().getCanonicalFile();
            File symlink=Files.createSymbolicLink(root.resolve("redirect.iso"),original.toPath()).toFile();
            rejects(()->PspLaunch140.prepare(cache,symlink,()->false),"source link");
            File bad=Files.write(root.resolve("ps1.pbp"),PspImage140Test.pbp("ME","PSISOIMG00")).toFile();
            rejects(()->PspLaunch140.prepare(cache,bad,()->false),"PS1 PBP");
            AtomicInteger calls=new AtomicInteger();
            rejects(()->PspLaunch140.prepare(cache,original,()->calls.incrementAndGet()>=3),"cancel during hash");
            check(cache.list().length==0,"no cache on cancellation or rejection");
            try(PspLaunch140 a=PspLaunch140.prepare(cache,original,()->false)){
                Files.write(original.toPath(),new byte[]{3},StandardOpenOption.APPEND);
                rejects(a::recheck,"source length changed");
            }
            check(original.length()==iso.length+1&&cache.list().length==0,"source kept and stage removed");
            System.out.println("PASS PSP private launch lease / ISO CSO PBP / identity / cancellation / source replacement / original preservation");
        }finally{try(var all=Files.walk(root)){for(Path f:all.sorted(Comparator.reverseOrder()).toList())Files.delete(f);}}
    }
}

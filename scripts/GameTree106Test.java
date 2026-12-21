package com.mxlfall.forjaemulador;

import java.io.*;
import java.nio.file.*;
import java.util.*;
import static com.mxlfall.forjaemulador.GameTree106.*;

public class GameTree106Test {
    static void check(boolean ok){if(!ok)throw new AssertionError();}
    public static void main(String[] args)throws Exception{
        File base=Files.createTempDirectory("forja106").toFile();
        try{
            byte[] rom=new byte[32768];new Random(112).nextBytes(rom);
            File raw=child(base,"test.sfc"),copier=child(base,"test.smc");
            atomic(raw,rom);byte[] header=new byte[33280];System.arraycopy(rom,0,header,512,rom.length);atomic(copier,header);
            GameTree106 clean=new GameTree106(raw,()->false),padded=new GameTree106(copier,()->false);
            check(clean.identity("snes").equals(sha(raw,()->false))&&padded.identity("snes").equals(sha(copier,()->false)));
            check(clean.titleKey112.equals(padded.titleKey112)&&clean.titleKey112.length()==40);
            File src=directory(base,"VN"),target=directory(base,".Forja");
            File asset=child(directory(src,"game"),"main.rpa");
            atomic(asset,new byte[99871]);atomic(child(src,"boot.exe"),new byte[6]);
            GameTree106 tree=new GameTree106(src,()->false);
            String id=tree.identity("vn");
            check(tree.size==99877);
            File dest=tree.copy(target,"Novo",null);
            check(id.equals(new GameTree106(dest,()->false).identity("vn")));
            try{tree.copy(target,"Novo",null);throw new AssertionError();}catch(IOException ok){}
            boolean[] stop={false};
            try{new GameTree106(src,()->stop[0]).copy(target,"Cancelado",(n,total)->stop[0]=true);throw new AssertionError();}catch(InterruptedIOException ok){}
            check(!child(target,"Cancelado").exists()&&src.exists());
            atomic(child(directory(src,"saves"),"slot.save"),new byte[77]);
            check(id.equals(new GameTree106(src,()->false).identity("vn")));
            check(!tree.removeAfterCopy(dest));
            atomic(asset,new byte[8]);check(!tree.identity("vn").equals(id));
            File next=new GameTree106(src,()->false).copy(target,"Outra",null);
            check(new GameTree106(src,()->false).removeAfterCopy(next)&&!src.exists()&&next.isDirectory());
            File data=directory(next,"Data"),rgss=child(data,"Map001.rvdata2");
            atomic(rgss,new byte[]{1});
            GameTree106 classic=new GameTree106(next,()->false);
            String previous=classic.identity("rpgm");
            atomic(child(next,"Save01.rvdata2"),new byte[]{4});
            check(previous.equals(new GameTree106(next,()->false).identity("rpgm")));
            atomic(rgss,new byte[]{2});
            check(!previous.equals(classic.identity("rpgm")));
            try(RandomAccessFile large=new RandomAccessFile(child(base,"large.bin"),"rw")){large.setLength(3221225472L);}
            check(new GameTree106(child(base,"large.bin"),()->false).size==3221225472L);
            Files.createSymbolicLink(child(dest,"alias").toPath(),base.toPath());
            try{new GameTree106(dest,()->false);throw new AssertionError();}catch(IOException ok){}
            Files.delete(new File(dest,"alias").toPath());
            System.out.println("PASS 106 total 64-bit, identities, conflict, cancellation, verification, transfer and symlinks");
        }finally{ZipExtraction.remove(base);}
    }
}

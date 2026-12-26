package com.mxlfall.forjaemulador;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.zip.*;

public final class PcSaveImport109Test {
    static void check(boolean value,String msg){if(!value)throw new AssertionError(msg);}
    interface Checked {void run()throws Exception;}
    static void rejects(Checked op)throws Exception{try{op.run();throw new AssertionError("Accepted invalid save");}catch(IOException expected){}}
    static final class Bits {
        StringBuilder result=new StringBuilder();int value,n;
        void write(int code,int bits){for(int i=0;i<bits;i++){value=value*2+((code>>i)&1);if(++n==6){result.append(PcSaveImport109.ALPHABET.charAt(value));n=value=0;}}}
        String finish(){if(n>0){result.append(PcSaveImport109.ALPHABET.charAt(value<<(6-n)));}while(result.length()%4!=0)result.append('=');return result.toString();}
    }
    // Literal-only independent encoder for the LZ-string wire format. Exercises dynamic bit widths.
    static String mvLiteral(String s){
        Bits out=new Bits();out.write(s.charAt(0)<256?0:1,2);out.write(s.charAt(0),s.charAt(0)<256?8:16);
        int bits=3,remaining=4;
        for(int i=1;i<s.length();i++){
            char c=s.charAt(i);out.write(c<256?0:1,bits);out.write(c,c<256?8:16);
            if(--remaining==0)remaining=1<<bits++;
            if(--remaining==0)remaining=1<<bits++;
        }
        out.write(2,bits);return out.finish();
    }
    static void renpy(Path f,String version,boolean log)throws Exception{
        try(ZipOutputStream out=new ZipOutputStream(Files.newOutputStream(f))){
            ZipEntry e=new ZipEntry("renpy_version");out.putNextEntry(e);out.write(version.getBytes(StandardCharsets.UTF_8));out.closeEntry();
            if(log){out.putNextEntry(new ZipEntry("log"));out.write(new byte[]{1,2,3});out.closeEntry();}
        }
    }
    public static void main(String[] args)throws Exception{
        Path root=Files.createTempDirectory("pc-save109");
        try{
            String text="{\"system\":{},\"party\":{},\"map\":{},\"player\":{\"title\":\"Ação 世界\"}}";
            Path m=root.resolve("random");Files.writeString(m,mvLiteral(text));
            check(text.equals(PcSaveImport109.modernContents(m.toFile(),"MV",()->false)),"MV literal / Unicode");
            Bits dict=new Bits();dict.write(0,2);dict.write('a',8);dict.write(3,3);dict.write(4,3);dict.write(2,3);
            check("aaaa".equals(PcSaveImport109.mv(dict.finish(),()->false)),"MV dictionary references");
            rejects(()->PcSaveImport109.mv("====",()->false));
            rejects(()->PcSaveImport109.mv(mvLiteral(text)+"BBBB",()->false));
            rejects(()->PcSaveImport109.mv(mvLiteral(text),()->true));
            ByteArrayOutputStream compressed=new ByteArrayOutputStream();
            try(DeflaterOutputStream deflate=new DeflaterOutputStream(compressed)){deflate.write(text.getBytes(StandardCharsets.UTF_8));}
            Path z=root.resolve("renamed");byte[] bytes=compressed.toByteArray();Files.write(z,bytes);
            check(text.equals(PcSaveImport109.modernContents(z.toFile(),"MZ",()->false)),"MZ raw zlib");
            Files.writeString(z,new String(bytes,StandardCharsets.ISO_8859_1),StandardCharsets.UTF_8);
            check(text.equals(PcSaveImport109.modernContents(z.toFile(),"MZ",()->false)),"MZ zip string");
            Files.write(z,Arrays.copyOf(bytes,5));rejects(()->PcSaveImport109.modernContents(z.toFile(),"MZ",()->false));
            PcSaveImport109.jsonBounds(text);rejects(()->PcSaveImport109.jsonBounds("[".repeat(129)+"]".repeat(129)));
            Path f=root.resolve("named arbitrarily");
            for(String engine:new String[]{"RenPy7","RenPy8"}){
                renpy(f,engine.endsWith("7")?"Ren'Py 7.8.0":"Ren'Py 8.5.0",true);
                check(PcSaveImport109.candidate(f.toFile(),engine),"renamed VN");
                PcSaveImport109.renpy(f.toFile(),engine,()->false);
                rejects(()->PcSaveImport109.renpy(f.toFile(),engine.endsWith("7")?"RenPy8":"RenPy7",()->false));
            }
            renpy(f,"Ren'Py 8.5.0",false);rejects(()->PcSaveImport109.renpy(f.toFile(),"RenPy8",()->false));
            Files.write(f,new byte[]{4,8,0,1});
            for(String engine:new String[]{"XP","VX","VX Ace"})check(PcSaveImport109.candidate(f.toFile(),engine),"RGSS header");
            Path wrong=root.resolve("Save01.rvdata2");Files.write(wrong,new byte[]{4,8,0});
            check(!PcSaveImport109.candidate(wrong.toFile(),"XP"),"wrong RGSS extension");
            check("Save1.rxdata".equals(PcSaveImport109.targetName("XP",1)),"XP filename");
            check("Save1.rvdata".equals(PcSaveImport109.targetName("VX",1)),"VX filename");
            check("Save01.rvdata2".equals(PcSaveImport109.targetName("VX Ace",1)),"Ace filename");
            check(PcSaveImport109.occupied(root.toFile(),"VX Ace",1),"occupied Ace slot");
            Files.write(root.resolve("Save01.rxdata"),new byte[]{4,8});
            check(PcSaveImport109.occupied(root.toFile(),"XP",1),"padded alias conflict");
            Files.write(root.resolve("forja-2-LT1.save"),new byte[]{1});
            check(PcSaveImport109.occupied(root.toFile(),"RenPy7",2),"VN suffix collision");
            Files.write(root.resolve("forja-import-3.pending"),new byte[]{1});
            check(PcSaveImport109.occupied(root.toFile(),"RenPy8",3),"staged VN collision");
            check("666f726a612d36.save".equals(PcSaveImport109.targetName("MZ",6)),"modern private slot key");
            rejects(()->PcSaveImport109.targetName("MV",7));
            // The real direct-save import caller must accept precisely the
            // external per-game engine directory, not a generic private root.
            File external=Files.createDirectories(root.resolve(".Forja/PC/- Dados dos Jogos/Teste/Saves")).toFile().getCanonicalFile();
            File vnHome=new File(external,"RenPy"),rpgHome=new File(external,"RPG Maker");
            for(String engine:new String[]{"RenPy7","RenPy8","XP","VX","VX Ace","MV","MZ"}){
                boolean vn=PcSaveImport109.vn(engine);
                File home=vn?vnHome:rpgHome;
                String system=vn?"vn":"rpgm";
                String relative=vn?engine+"/Slots":PcSaveImport109.classic(engine)?"Saves":"Slots/"+engine;
                File target=new File(home,relative);
                check(target.equals(PcSaveImport109.destination125(home,system,engine,target,false)),"Expected external destination "+engine);
                check(target.equals(PcSaveImport109.destination125(home,system,engine,target,true))&&target.isDirectory(),"Create correct external directory "+engine);
                rejects(()->PcSaveImport109.destination125(home,system,engine,new File(root.toFile(),"private/"+relative),true));
                rejects(()->PcSaveImport109.destination125(home,system,engine,new File(home,"../Outro/"+relative),true));
                rejects(()->PcSaveImport109.destination125(home,vn?"rpgm":"vn",engine,target,true));
            }
            File symbolic=new File(vnHome,"RenPy7/Slots");
            Files.delete(symbolic.toPath());
            Files.createSymbolicLink(symbolic.toPath(),root);
            rejects(()->PcSaveImport109.destination125(vnHome,"vn","RenPy7",symbolic,true));
            Files.delete(symbolic.toPath());
            check(!Files.exists(root.resolve("private"))&&!Files.exists(root.resolve(".Forja/PC/- Dados dos Jogos/Teste/Saves/Outro")),"Refused paths not created");
            System.out.println("PC save adapters: RenPy7/8, XP/VX/Ace, MV LZ-string, MZ zlib, Unicode, truncation, slot conflicts, direct destinations and cancellation OK");
        }finally{
            try(java.util.stream.Stream<Path> walk=Files.walk(root)){for(Path p:walk.sorted(Comparator.reverseOrder()).toList())Files.deleteIfExists(p);}
        }
    }
}

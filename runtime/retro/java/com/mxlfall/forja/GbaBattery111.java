package com.mxlfall.forja;

import java.io.*;
import java.nio.file.*;
import java.security.MessageDigest;
import java.util.Arrays;

/** Previous Beetle builds used cart-<random>.<rom digest>.sav/.eep. Keep all originals. */
final class GbaBattery111 {
    static byte[] recover(File root,File rom,File previous)throws Exception{
        if(new File(root,"cart.sram").exists())return null;
        byte[] active=readLegacy(root,rom);
        if(root.getCanonicalFile().equals(previous)||!previous.isDirectory())return active;
        byte[] other=readLegacy(previous,rom);
        if(other==null)return active;
        if(active!=null&&!Arrays.equals(active,other))throw new IOException("Saves GBA diferentes nas duas pastas. Originais preservados.");
        return other;
    }
    private static byte[] readLegacy(File root,File rom)throws Exception{
        File[] candidates=root.listFiles((dir,name)->name.matches("cart-[0-9]+\\.[a-f0-9]{32}\\.(sav|eep)"));
        if(candidates==null)throw new IOException("Pasta de saves GBA inacessível.");
        if(candidates.length==0)return null;
        // For matching the old core's basename only. The containing vault uses SHA-256.
        MessageDigest legacy=MessageDigest.getInstance("MD5");
        try(InputStream stream=new FileInputStream(rom)){
            byte[] block=new byte[65536];int count;
            while((count=stream.read(block))!=-1)legacy.update(block,0,count);
        }
        StringBuilder suffix=new StringBuilder();
        for(byte b:legacy.digest())suffix.append(String.format(java.util.Locale.ROOT,"%02x",b&255));
        byte[] out=new byte[0x22000];Arrays.fill(out,(byte)0xff);
        boolean found=false;
        for(File file:candidates){
            if(!file.getName().contains("."+suffix+"."))continue;
            boolean eeprom=file.getName().endsWith(".eep");
            int offset=eeprom?0x20000:0;
            long length=file.length();
            if(!file.isFile()||!file.equals(file.getCanonicalFile())||Files.isSymbolicLink(file.toPath())||
                !(eeprom?length==512||length==8192:length==32768||length==65536||length==131072))
                throw new IOException("Save GBA antigo inválido. Originais preservados.");
            byte[] bytes=new byte[(int)length];
            try(DataInputStream in=new DataInputStream(new FileInputStream(file))){
                in.readFully(bytes);if(in.read()!=-1)throw new IOException("Save GBA em uso.");
            }
            boolean blank=true;
            for(byte b:bytes)if(b!=(byte)0xff){blank=false;break;}
            if(blank)continue;
            byte[] next=new byte[out.length];Arrays.fill(next,(byte)0xff);
            System.arraycopy(bytes,0,next,offset,bytes.length);
            if(found&&!Arrays.equals(out,next))throw new IOException("Há saves GBA diferentes para esta ROM. Separe a cópia desejada antes de jogar. Originais preservados.");
            out=next;found=true;
        }
        return found?out:null;
    }
}

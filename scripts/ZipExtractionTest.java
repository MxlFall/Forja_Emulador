package com.mxlfall.forjaemulador;
import java.io.*;
import java.nio.file.Files;
import java.util.zip.*;

public final class ZipExtractionTest {
    static void check(boolean ok){if(!ok)throw new AssertionError();}
    static File zip(File parent,String name,String... paths)throws IOException{
        File file=new File(parent,name);
        try(ZipOutputStream out=new ZipOutputStream(new FileOutputStream(file))){
            for(String path:paths){out.putNextEntry(new ZipEntry(path));if(!path.endsWith("/"))out.write(new byte[]{1,2,3});out.closeEntry();}
        }
        return file;
    }
    static void reject(File zip,File dest,String member)throws IOException{
        try{ZipExtraction.extract(zip,dest,member,()->false);throw new AssertionError("Accepted invalid ZIP");}
        catch(IOException expected){check(!dest.exists());}
    }
    public static void main(String[] args)throws Exception{
        File root=Files.createTempDirectory("forja-zip-test").toFile();
        try{
            File archive=zip(root,"ok.zip","Game/","Game/game.z64","Game/data.bin");
            File dest=new File(root,"valid");
            ZipExtraction.Result r=ZipExtraction.extract(archive,dest,"Game/game.z64",()->false);
            check(r.bytes==6&&r.files==2&&new File(dest,"Game/game.z64").length()==3&&archive.exists());
            reject(zip(root,"bad.zip","../outside"),new File(root,"bad"),"../outside");
            reject(zip(root,"case.zip","A/game.z64","a/data"),new File(root,"case"),"A/game.z64");
            reject(zip(root,"conflict.zip","A","A/game.z64"),new File(root,"conflict"),"A/game.z64");
            reject(archive,new File(root,"missing"),"no.z64");
            File cancel=new File(root,"cancel");
            try{ZipExtraction.extract(archive,cancel,"Game/game.z64",()->true);throw new AssertionError();}catch(IOException expected){check(!cancel.exists());}
            try{ZipExtraction.extract(archive,dest,"Game/game.z64",()->false);throw new AssertionError();}catch(IOException expected){check(new File(dest,"Game/game.z64").exists());}
            // Alter a stored payload while preserving the central-directory CRC.
            File crcFile=new File(root,"crc.zip");
            byte[] payload={41,42,43,44,45,46};
            CRC32 crc=new CRC32();crc.update(payload);
            try(ZipOutputStream out=new ZipOutputStream(new FileOutputStream(crcFile))){
                ZipEntry e=new ZipEntry("game.z64");e.setMethod(ZipEntry.STORED);e.setSize(payload.length);e.setCompressedSize(payload.length);e.setCrc(crc.getValue());out.putNextEntry(e);out.write(payload);out.closeEntry();
            }
            try(RandomAccessFile f=new RandomAccessFile(crcFile,"rw")){f.seek(30+"game.z64".length());f.write(99);}
            reject(crcFile,new File(root,"crc"),"game.z64");
            long[] reported={0};
            File tracked=new File(root,"tracked");
            ZipExtraction.extract(archive,tracked,"Game/game.z64",()->false,(done,total)->{check(done>=reported[0]&&done<=total);reported[0]=done;});
            check(reported[0]==6);
            File interrupted=new File(root,"interrupted");
            boolean[] stop={false};
            try{ZipExtraction.extract(archive,interrupted,"Game/game.z64",()->stop[0],(done,total)->{if(done>0)stop[0]=true;});throw new AssertionError();}catch(IOException expected){check(!interrupted.exists());}
            check(ZipExtraction.hasEntry(dest,"Game/game.z64"));
            check(!ZipExtraction.hasEntry(dest,"Game/missing.z64"));
            ZipExtraction.Result measured=ZipExtraction.measure(dest,()->false);
            check(measured.bytes==6&&measured.files==2);
            check(ZipExtraction.copyRoot(root,"game-12345678-1234-1234-1234-123456789abc").getParentFile().equals(root));
            try{ZipExtraction.copyRoot(root,"../outside");throw new AssertionError();}catch(IOException expected){}
            System.out.println("ZIP extraction and copy management: paths, size, CRC, conflicts and missing entries checked.");
        }finally{ZipExtraction.remove(root);}
    }
}

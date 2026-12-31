package com.mxlfall.forjaemulador;

import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.zip.*;

public final class Firmware160Test {
    static byte[] pack(String... names)throws IOException{
        ByteArrayOutputStream bytes=new ByteArrayOutputStream();
        try(ZipOutputStream z=new ZipOutputStream(bytes)){
            for(String name:names){
                z.putNextEntry(new ZipEntry(name));
                z.write(new byte[name.endsWith("exec.bin")?8192:2048]);z.closeEntry();
            }
        }
        return bytes.toByteArray();
    }
    static void reject(File root,String name,byte[] bytes)throws Exception{
        try{Firmware160.install(root,root,name,new ByteArrayInputStream(bytes));throw new AssertionError("Invalid firmware accepted");}
        catch(IOException expected){}
    }
    public static void main(String[] args)throws Exception{
        File root=Files.createTempDirectory("firmware160").toRealPath().toFile();
        try{
            File console=Files.createDirectories(root.toPath().resolve("Mattel/Intellivision")).toFile();
            File dir=new File(root,"BIOS");
            reject(root,"wrong.zip",pack("../exec.bin"));
            reject(root,"duplicate.zip",pack("exec.bin","a/exec.bin"));
            reject(root,"missing.zip",pack("sram.dat"));
            reject(root,"exec.bin",new byte[8191]);
            reject(root,"neogeo.zip",pack("sp-u2.sp1"));
            if(dir.exists())throw new AssertionError("Invalid pack created files");
            byte[] roms=pack("a/exec.bin","GROM.BIN","keropi/sram.dat","unrelated.txt");
            for(int i=0;i<2;i++)Firmware160.install(root,root,"pack.zip",new ByteArrayInputStream(roms));
            if(!dir.equals(Firmware160.resolve(console,"intv",0))||dir.list().length!=2)throw new AssertionError("Shared BIOS");
            byte[] changed=new byte[8192];changed[1024]=3;
            reject(root,"exec.bin",changed);
            if(Files.readAllBytes(new File(dir,"exec.bin").toPath())[1024]!=0)throw new AssertionError("Replaced firmware");
            File local=new File(console,"BIOS");
            Files.createDirectories(local.toPath());
            for(String file:dir.list())Files.copy(new File(dir,file).toPath(),new File(local,file).toPath());
            if(!local.equals(Firmware160.resolve(console,"intv",0)))throw new AssertionError("Local priority");
            System.out.println("PASS firmware import, path limits, selection, conflict, deduplication, local priority");
        }finally{
            try(java.util.stream.Stream<Path> paths=Files.walk(root.toPath())){
                for(Path path:paths.sorted(Comparator.reverseOrder()).toArray(Path[]::new))Files.delete(path);
            }
        }
    }
}

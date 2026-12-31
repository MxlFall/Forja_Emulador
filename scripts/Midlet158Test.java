package com.mxlfall.forjaemulador;

import java.io.*;
import java.nio.file.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.zip.*;

public final class Midlet158Test {
    static final String manifest="Manifest-Version: 1.0\r\nMIDlet-Name: Test\r\nMIDlet-Vendor: Forja\r\nMIDlet-Version: 1.0\r\n"+
        "MicroEdition-Profile: MIDP-2.0\r\nMicroEdition-Configuration: CLDC-1.1\r\nMIDlet-1: Test,,te\r\n st.Main\r\n";
    static void reject(File f)throws Exception{
        try{Midlet158.inspect(f);throw new AssertionError("accepted "+f);}
        catch(IOException expected){}
    }
    public static void main(String[] args)throws Exception{
        File dir=Files.createTempDirectory("midlet-test").toRealPath().toFile();
        File jar=new File(dir,"Test game.jar"),jad=new File(dir,"Test.jad");
        try{
            try(ZipOutputStream z=new ZipOutputStream(new FileOutputStream(jar))){
                z.putNextEntry(new ZipEntry("META-INF/MANIFEST.MF"));
                z.write(manifest.getBytes(StandardCharsets.UTF_8));
                z.putNextEntry(new ZipEntry("test/Main.class"));
                z.write(new byte[]{-54,-2,-70,-66,0,0,0,48,0,0,0,0,0,0,0,0});
            }
            String descriptor=manifest+"MIDlet-Jar-Size: "+jar.length()+"\nMIDlet-Jar-URL: Test%20game.jar\n";
            Files.writeString(jad.toPath(),descriptor);
            Map<String,Set<String>> formats=Map.of("j2me",Set.of("jar","jad"));
            for(File file:new File[]{jar,jad}){
                Midlet158 inspected=Midlet158.inspect(file);
                if(!inspected.jar.equals(jar)||!inspected.entry.equals("test.Main"))throw new AssertionError();
                LocalGameDiscovery121.Game auto=LocalGameDiscovery121.rom(file,formats,Map.of(),"",false);
                LocalGameDiscovery121.Game manual=LocalGameDiscovery121.manualSelection149(file,dir,formats,Map.of(),"j2me");
                if(auto==null||manual==null||!jar.equals(auto.root)||!jar.equals(manual.entry))throw new AssertionError();
            }
            for(String invalid:new String[]{descriptor.replace("Test%20","../"),descriptor.replace("Test%20","https://host/"),
                    descriptor.replace("Forja","Other"),descriptor.replace("Size: ","Size: 1"),descriptor.repeat(600)}){
                Files.writeString(jad.toPath(),invalid);reject(jad);
            }
            Files.writeString(jar.toPath(),"not a MIDlet");reject(jar);
            System.out.println("PASS MIDP JAR/JAD, manual and automatic selection, local identity and invalid inputs");
        }finally{Files.deleteIfExists(jar.toPath());Files.deleteIfExists(jad.toPath());Files.deleteIfExists(dir.toPath());}
    }
}

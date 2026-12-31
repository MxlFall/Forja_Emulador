package com.mxlfall.forjaemulador;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.zip.*;

/** Read only the local suite metadata and class header. Never fetch a JAD URL
 * or load untrusted game classes into Android's application class loader. */
final class Midlet158 {
    final File jar;
    final String name,version,vendor,entry,profile,configuration;
    private Midlet158(File file,Map<String,String> fields,String main)throws IOException{
        jar=file;entry=main;name=required(fields,"midlet-name");
        version=required(fields,"midlet-version");vendor=required(fields,"midlet-vendor");
        profile=required(fields,"microedition-profile");
        configuration=required(fields,"microedition-configuration");
        if(!profile.matches("MIDP-[12]\\.[0-9]( .*)?")||!configuration.matches("CLDC-1\\.[01]"))
            throw new IOException("Perfil Java ME incompatível");
    }
    private static String required(Map<String,String> fields,String key)throws IOException{
        String s=fields.get(key);
        if(s==null||s.trim().isEmpty()||s.length()>512||s.indexOf(0)>=0)throw new IOException("Campo Java ME inválido: "+key);
        return s;
    }
    private static Map<String,String> read(InputStream in)throws IOException{
        try(InputStream src=in;ByteArrayOutputStream bytes=new ByteArrayOutputStream()){
            byte[] block=new byte[2048];int n;
            while((n=src.read(block))!=-1){
                if(bytes.size()+n>65536)throw new IOException("Descritor Java ME grande demais");
                bytes.write(block,0,n);
            }
            String text=new String(bytes.toByteArray(),StandardCharsets.UTF_8).replace("\r\n","\n").replace('\r','\n').replace("\n ","");
            Map<String,String> fields=new HashMap<>();
            for(String line:text.replaceFirst("^\ufeff","").split("\n")){
                if(line.trim().isEmpty())break;
                int pos=line.indexOf(':');
                if(pos<1)throw new IOException("Descritor Java ME inválido");
                String key=line.substring(0,pos).trim().toLowerCase(Locale.ROOT);
                if(fields.put(key,line.substring(pos+1).trim())!=null)throw new IOException("Campo duplicado: "+key);
            }
            return fields;
        }
    }
    static Midlet158 inspect(File file)throws IOException{
        if(!file.isFile()||!file.getAbsoluteFile().equals(file.getCanonicalFile()))throw new IOException("Origem Java ME inválida");
        Map<String,String> jad=null;
        if(file.getName().toLowerCase(Locale.ROOT).endsWith(".jad")){
            jad=read(new FileInputStream(file));
            String local=required(jad,"midlet-jar-url").replace("%20"," ");
            if(!local.matches("(?i)[^:/\\\\%?#]+\\.jar")||local.startsWith("."))throw new IOException("Use o JAR local na mesma pasta do JAD");
            file=new File(file.getParentFile(),local);
            if(!file.getAbsoluteFile().equals(file.getCanonicalFile())||!file.isFile()||
                    !Long.toString(file.length()).equals(required(jad,"midlet-jar-size")))
                throw new IOException("JAR ausente ou tamanho diferente do JAD");
        }
        if(!file.getName().toLowerCase(Locale.ROOT).endsWith(".jar")||file.length()>32*1024*1024)
            throw new IOException("Pacote Java ME inválido");
        try(ZipFile zip=new ZipFile(file)){
            if(zip.size()>8192)throw new IOException("Muitas entradas no JAR");
            Set<String> seen=new HashSet<>();
            long size=0;
            for(Enumeration<? extends ZipEntry> e=zip.entries();e.hasMoreElements();){
                ZipEntry item=e.nextElement();String path=item.getName();
                if(item.getSize()<0||item.getSize()>32*1024*1024||(size+=item.getSize())>96*1024*1024||
                    path.startsWith("/")||path.contains("\\")||path.contains("../")||!seen.add(path))
                    throw new IOException("Estrutura JAR inválida");
            }
            ZipEntry manifest=zip.getEntry("META-INF/MANIFEST.MF");
            if(manifest==null)throw new IOException("JAR sem manifesto");
            Map<String,String> fields=read(zip.getInputStream(manifest));
            if(jad!=null){
                for(String k:new String[]{"midlet-name","midlet-vendor","midlet-version"})
                    if(!required(jad,k).equals(required(fields,k)))throw new IOException("JAD não corresponde ao JAR");
                for(String k:new String[]{"microedition-configuration","microedition-profile","midlet-1"})
                    if(!fields.containsKey(k)&&jad.containsKey(k))fields.put(k,jad.get(k));
            }
            String[] app=required(fields,"midlet-1").split(",",-1);
            if(app.length!=3||!app[2].trim().matches("[a-zA-Z_$][a-zA-Z0-9_$]*(\\.[a-zA-Z_$][a-zA-Z0-9_$]*)*"))
                throw new IOException("MIDlet inválido");
            String main=app[2].trim();
            ZipEntry entry=zip.getEntry(main.replace('.','/')+".class");
            if(entry==null||entry.getSize()<16)throw new IOException("Classe MIDlet ausente");
            try(DataInputStream data=new DataInputStream(zip.getInputStream(entry))){
                if(data.readInt()!=0xcafebabe)throw new IOException("Classe MIDlet inválida");
                data.readUnsignedShort();int major=data.readUnsignedShort();
                if(major<45||major>52)throw new IOException("Versão da classe incompatível");
            }
            return new Midlet158(file,fields,main);
        }catch(IllegalArgumentException e){throw new IOException("JAR inválido",e);}
    }
}

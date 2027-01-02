package com.mxlfall.forjaemulador;

import com.android.dx.cf.direct.*;
import com.android.dx.command.dexer.DxContext;
import com.android.dx.dex.*;
import com.android.dx.dex.cf.*;
import com.android.dx.dex.file.DexFile;
import java.io.*;
import java.util.*;
import java.util.zip.*;

/** Converts a bounded CLDC suite. Called inside the isolated service, never by the launcher. */
final class MidletPackage161 {
    final Map<String,byte[]> resources=new HashMap<>();
    final Map<String,String> manifest;
    final String entry;
    final byte[] dex;
    MidletPackage161(InputStream input)throws IOException{
        DexOptions options=new DexOptions();
        options.minSdkVersion=29;
        DexFile file=new DexFile(options);
        DxContext context=new DxContext();
        CfOptions cf=new CfOptions();
        cf.optimize=false;
        Set<String> seen=new HashSet<>();
        int total=0,count=0;
        try(ZipInputStream z=new ZipInputStream(new BufferedInputStream(input))){
            byte[] block=new byte[16384];
            for(ZipEntry e;(e=z.getNextEntry())!=null;){
                String name=e.getName();
                if(!seen.add(name)||seen.size()>8192||name.contains("..")||name.startsWith("/")||name.contains("\\"))
                    throw new IOException("Entrada JAR inválida");
                ByteArrayOutputStream out=new ByteArrayOutputStream();
                for(int n;(n=z.read(block))!=-1;){
                    if((total+=n)>32*1024*1024||out.size()+n>8*1024*1024)throw new IOException("JAR excede o limite de memória");
                    out.write(block,0,n);
                }
                byte[] bytes=out.toByteArray();
                if(name.endsWith(".class")){
                    if(++count>2048||name.startsWith("java/")||name.startsWith("javax/")||name.startsWith("android/")||
                        name.startsWith("dalvik/")||name.startsWith("com/mxlfall/"))throw new IOException("Classe incompatível");
                    DirectClassFile cl=new DirectClassFile(bytes,name,false);
                    cl.setAttributeFactory(StdAttributeFactory.THE_ONE);
                    if(!name.equals(cl.getThisClass().getClassType().getClassName()+".class")||cl.getMajorVersion()>52)
                        throw new IOException("Classe inválida");
                    byte[] adapted=ResourceCalls166.adapt(cl,bytes);
                    if(adapted!=bytes){
                        bytes=adapted;
                        cl=new DirectClassFile(bytes,name,false);
                        cl.setAttributeFactory(StdAttributeFactory.THE_ONE);
                    }
                    file.add(CfTranslator.translate(context,cl,bytes,cf,options,file));
                }else if(!e.isDirectory())resources.put(name,bytes);
            }
        }
        byte[] meta=resources.get("META-INF/MANIFEST.MF");
        if(meta==null||meta.length>65536)throw new IOException("Manifesto MIDP ausente ou inválido");
        manifest=Midlet158.read(new ByteArrayInputStream(meta));
        String row=manifest.get("midlet-1");
        if(row==null||row.split(",",-1).length!=3)throw new IOException("MIDlet ausente");
        entry=row.split(",",-1)[2].trim();
        if(!seen.contains(entry.replace('.','/')+".class"))throw new IOException("Classe inicial ausente");
        dex=file.toDex(null,false);
    }
}

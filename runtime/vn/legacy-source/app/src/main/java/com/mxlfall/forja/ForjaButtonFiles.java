package com.mxlfall.forja;

import android.content.Context;
import java.io.*;
import java.nio.charset.StandardCharsets;

/** Read-only button-pack locator shared with the Ren'Py Gradle library. */
final class ForjaButtonFiles {
    private ForjaButtonFiles(){}
    static File current(Context context)throws IOException{
        File base=new File(context.getFilesDir(),"forja-buttons").getCanonicalFile();
        File marker=new File(base,"active.txt");
        if(!marker.isFile())return null;
        String name;
        try(InputStream in=new FileInputStream(marker);ByteArrayOutputStream out=new ByteArrayOutputStream()){
            byte[] bytes=new byte[256];int n;
            while((n=in.read(bytes))!=-1){
                if(out.size()+n>256)throw new IOException("Arquivo grande demais.");
                out.write(bytes,0,n);
            }
            name=new String(out.toByteArray(),StandardCharsets.UTF_8).trim();
        }
        if(!name.matches("[a-f0-9-]{36}"))return null;
        File child=new File(base,name);
        if(!child.getAbsolutePath().equals(child.getCanonicalPath()))throw new IOException("Caminho inválido.");
        return child.isDirectory()?child:null;
    }
}

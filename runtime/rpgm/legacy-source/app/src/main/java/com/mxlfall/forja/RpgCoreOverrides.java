package com.mxlfall.forja;

import java.io.*;
import java.util.*;

/** Explicitly supplied complete core set, never installed into the original game. */
final class RpgCoreOverrides {
    static final int MAX=16*1024*1024;
    static final String[] PARTS={"core","managers","objects","scenes","sprites","windows"};
    private final Map<String,File> files;
    private RpgCoreOverrides(Map<String,File> files){this.files=files;}
    static RpgCoreOverrides load(File directory,String engine)throws IOException{
        if(!"MV".equals(engine)&&!"MZ".equals(engine))throw new IOException("Motor inválido");
        if(!directory.isDirectory()||!directory.getCanonicalFile().equals(directory.getAbsoluteFile()))throw new IOException("Pasta CoreScripts inválida");
        String prefix=engine.equals("MV")?"rpg_":"rmmz_";
        Map<String,File> set=new HashMap<>();
        for(String part:PARTS){
            String name=prefix+part+".js";
            File f=new File(directory,name);
            if(!f.getCanonicalFile().equals(f.getAbsoluteFile())||!f.isFile()||!f.canRead()||f.length()==0||f.length()>MAX)
                throw new IOException("CoreScript ausente ou inválido: "+name);
            set.put(name,f);
        }
        return new RpgCoreOverrides(set);
    }
    File file(String basename){return files.get(basename);}
}

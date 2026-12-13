package com.mxlfall.forjaemulador;

import java.io.*;
import java.nio.file.Files;
import java.util.*;
import java.util.function.BooleanSupplier;

/** Only Forja-owned transient names; never remove completed copies, saves, backups or WebView data. */
final class StorageMaintenance89 {
    static final long DAY=24L*60*60*1000;
    static final String TOKEN="game-[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}";
    static final class Result {
        long bytes,removedBytes;int count,removed,errors;boolean partial;
    }
    static boolean temporary(String name,boolean cache){
        return cache?(name.matches("forja-(extract|index)-[0-9]+\\.(zip|rar|7z)")||name.matches("forja-cover-[0-9]+\\.img")||name.matches("forja-backup-[0-9]+\\.tmp")):
          (name.matches(TOKEN+"\\.partial")||name.matches(TOKEN+"\\.json\\.partial")||name.matches("forja-extract-[0-9]+\\.(zip|rar|7z)"));
    }
    static Result run(File parent,boolean cache,long now,boolean remove,BooleanSupplier stop)throws IOException{
        Result r=new Result();
        if(!parent.exists())return r;
        if(Files.isSymbolicLink(parent.toPath())||!parent.isDirectory())throw new IOException("Pasta inválida");
        File canonical=parent.getCanonicalFile();File[] files=canonical.listFiles();
        if(files==null)throw new IOException("Pasta indisponível");
        int checked=0;
        for(File f:files){
            if(stop.getAsBoolean()||++checked>6000){r.partial=true;break;}
            if(!temporary(f.getName(),cache)||Files.isSymbolicLink(f.toPath())||!f.getCanonicalFile().equals(f.getAbsoluteFile()))continue;
            long modified=f.lastModified();
            if(modified<=0||modified>=now-DAY)continue;
            try{
                long size=f.isDirectory()?ZipExtraction.measure(f,stop).bytes:f.isFile()?f.length():-1;
                if(size<0||size>Long.MAX_VALUE-r.bytes)throw new IOException("Tamanho inválido");
                r.bytes+=size;r.count++;
                if(remove&&!stop.getAsBoolean()){
                    ZipExtraction.remove(f);r.removed++;r.removedBytes+=size;
                }
            }catch(Exception ex){r.errors++;}
        }
        return r;
    }
}

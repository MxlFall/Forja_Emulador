package com.mxlfall.forjaemulador;

import java.io.*;
import java.nio.file.Files;
import java.util.*;
import java.util.function.BooleanSupplier;

/** Only Forja-owned transient names; never remove completed copies, saves, backups or WebView data. */
final class StorageMaintenance89 {
    static final long DAY=24L*60*60*1000;
    private static final String UUID_NAME="[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}";
    static final String TOKEN="game-"+UUID_NAME;
    private static final java.util.regex.Pattern UI_FILE=java.util.regex.Pattern.compile(
        "(?:(?:state|input-state|held-keys|performance-game|performance-general)\\.json|slot-[1-7]\\.png)(?:\\.tmp)?"
        +"|held-keys\\.tmp|[0-9]{20}-[0-9]{8}(?:-quick)?\\.(?:cmd|tmp)");
    private static boolean staleInterface(File session,long now){
        if(!session.isDirectory()||Files.isSymbolicLink(session.toPath()))return false;
        File[] entries=session.listFiles();
        if(entries==null||entries.length>64)return false;
        for(File entry:entries){
            if(!UI_FILE.matcher(entry.getName()).matches()||Files.isSymbolicLink(entry.toPath())||
                !entry.isFile()||entry.lastModified()<=0||entry.lastModified()>=now-DAY)return false;
        }
        return true;
    }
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
            boolean ui=cache&&f.getName().startsWith("vn-ui-")&&f.getName().matches("vn-ui-"+UUID_NAME);
            if((!ui&&!temporary(f.getName(),cache))||Files.isSymbolicLink(f.toPath())||!f.getCanonicalFile().equals(f.getAbsoluteFile()))continue;
            long modified=f.lastModified();
            if(modified<=0||modified>=now-DAY)continue;
            if(ui&&!staleInterface(f,now))continue;
            try{
                long size=f.isDirectory()?ZipExtraction.measure(f,stop).bytes:f.isFile()?f.length():-1;
                if(size<0||size>Long.MAX_VALUE-r.bytes)throw new IOException("Tamanho inválido");
                r.bytes+=size;r.count++;
                if(remove&&!stop.getAsBoolean()){
                    if(ui){
                        // Never recursively remove an unexpected save or subfolder.
                        File[] entries=f.listFiles();
                        if(entries==null||!staleInterface(f,now))continue;
                        for(File entry:entries){
                            if(stop.getAsBoolean()||!UI_FILE.matcher(entry.getName()).matches())break;
                            Files.deleteIfExists(entry.toPath());
                        }
                        if(!f.delete()){r.partial=true;continue;}
                    }else ZipExtraction.remove(f);
                    r.removed++;r.removedBytes+=size;
                }
            }catch(Exception ex){r.errors++;}
        }
        return r;
    }
}

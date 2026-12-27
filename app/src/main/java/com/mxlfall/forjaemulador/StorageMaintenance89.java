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
    // A directory's timestamp alone does not prove that nested writes stopped.
    // Collect a bounded, postorder snapshot; never follow links or delete new children.
    private static List<File> staleTree(File root,long now,BooleanSupplier stop)throws IOException{
        List<File> nodes=new ArrayList<>();
        ArrayDeque<File> pending=new ArrayDeque<>();pending.add(root);
        while(!pending.isEmpty()){
            if(stop.getAsBoolean()||nodes.size()>=ZipExtraction.MAX_ENTRIES*4)throw new IOException("Limite de limpeza");
            File f=pending.removeFirst();
            if(Files.isSymbolicLink(f.toPath())||!f.getCanonicalFile().equals(f.getAbsoluteFile())||
                f.lastModified()<=0||f.lastModified()>=now-DAY)return null;
            nodes.add(f);
            if(f.isDirectory()){
                File[] children=f.listFiles();if(children==null)throw new IOException("Pasta indisponível");
                for(File child:children){
                    if(pending.size()+nodes.size()>=ZipExtraction.MAX_ENTRIES*4)throw new IOException("Limite de limpeza");
                    pending.add(child);
                }
            }else if(!f.isFile())return null;
        }
        Collections.reverse(nodes);return nodes;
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
            boolean partialDir=!cache&&f.getName().matches(TOKEN+"\\.partial");
            // Archive/cache/manifest names are files, not arbitrary directory trees.
            if((!ui&&!partialDir&&!f.isFile())||(partialDir&&!f.isDirectory()))continue;
            try{
                List<File> nodes=staleTree(f,now,stop);
                if(nodes==null)continue;
                long size=0;
                for(File node:nodes)if(node.isFile())size=Math.addExact(size,node.length());
                if(size>Long.MAX_VALUE-r.bytes)throw new IOException("Tamanho inválido");
                r.bytes+=size;r.count++;
                if(remove&&stop.getAsBoolean()){r.partial=true;break;}
                if(remove){
                    if(ui&&!staleInterface(f,now)){r.partial=true;continue;}
                    // Recheck before each deletion. Nonempty/new directories cannot
                    // be removed by File.delete(); never recurse into a changed tree.
                    boolean complete=true;
                    long deleted=0;
                    for(File node:nodes){
                        if(stop.getAsBoolean()||Files.isSymbolicLink(node.toPath())||
                            !node.getCanonicalFile().equals(node.getAbsoluteFile())||
                            (!node.isDirectory()&&(!node.isFile()||node.lastModified()<=0||node.lastModified()>=now-DAY))){
                            complete=false;break;
                        }
                        long length=node.isFile()?node.length():0;
                        if(!node.delete()){complete=false;break;}
                        deleted=Math.addExact(deleted,length);
                    }
                    r.removedBytes=Math.addExact(r.removedBytes,deleted);
                    if(complete)r.removed++;else r.partial=true;
                }
            }catch(Exception ex){r.errors++;r.partial=true;}
        }
        return r;
    }
}

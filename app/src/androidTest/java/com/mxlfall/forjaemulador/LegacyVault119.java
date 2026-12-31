package com.mxlfall.forjaemulador;

import android.content.*;
import java.io.*;
import java.nio.file.Files;
import java.util.*;
import java.util.function.BooleanSupplier;
import org.json.*;
import static java.nio.charset.StandardCharsets.UTF_8;
import static com.mxlfall.forjaemulador.GameTree106.*;

/** Only the upgrade tests may generate pre-1.1.20 recovery trees.
 * Keep exercising historical conflicts, restoration and retirement with
 * the old format, without packaging the duplicate writer in the app. */
final class LegacyVault119 extends GameVault106 {
    LegacyVault119(Context c,File console,String system,String gameId,String hash,BooleanSupplier cancel)throws Exception{
        super(c,console,system,gameId,hash,cancel);
    }
    LegacyVault119(Context c,File console,String system,String gameId,String hash,String displayName,BooleanSupplier cancel)throws Exception{
        super(c,console,system,gameId,hash,displayName,cancel);
    }
    LegacyVault119(Context c,File console,String system,String gameId,String hash,String displayName,String persistentId,boolean allowIdentityChange,BooleanSupplier cancel)throws Exception{
        super(c,console,system,gameId,hash,displayName,persistentId,allowIdentityChange,cancel);
    }
    LegacyVault119(Context c,File console,File libraryRoot,String system,String gameId,String hash,String displayName,String persistentId,boolean allowIdentityChange,BooleanSupplier cancel)throws Exception{
        super(c,console,libraryRoot,system,gameId,hash,displayName,persistentId,allowIdentityChange,cancel);
    }
    LegacyVault119(Context c,File console,File libraryRoot,String system,String gameId,String hash,String displayName,String persistentId,boolean allowIdentityChange,boolean existingOnly,BooleanSupplier cancel)throws Exception{
        super(c,console,libraryRoot,system,gameId,hash,displayName,persistentId,allowIdentityChange,existingOnly,cancel);
    }
    @Override void restore()throws Exception{restore113(false,false);}
    @Override void restoreForUse123()throws Exception{restore113(false,true);}
    @Override Exception restoreForLaunch113()throws Exception{return restore113(true,true);}

    @Override JSONObject checkpoint159(String snapshot,BooleanSupplier stable)throws Exception{
        JSONArray list=new JSONArray();JSONObject controls=new JSONObject();
        // Never rotate a malformed or incomplete current generation over a good prior.
        // Verify the fallback before publishing a new index, including occupied scopes.
        JSONObject previous=restoreManifest108(true);
        JSONArray oldFiles=sha.equals(previous.optString("sha256"))?previous.optJSONArray("files"):null;
        JSONObject oldControls=sha.equals(previous.optString("sha256"))?previous.optJSONObject("controls"):null;
        if(oldControls!=null)for(Iterator<String> it=oldControls.keys();it.hasNext();){
            String k=it.next();controls.put(k,oldControls.get(k));
        }
        preferences(controls,false);
        Set<String> live=liveDirect123();
        Set<String> populated=new HashSet<>(live);
        BackupNames152 names=new BackupNames152(this);
        List<File> newBlobs=new ArrayList<>();
        for(Map.Entry<String,File> root:roots.entrySet()){
            if(root.getKey().equals("profiles")||!root.getValue().isDirectory())continue;
            GameTree106 tree=new GameTree106(root.getValue(),stop);
            for(File src:tree.items)if(src.isFile()){
                String scope=root.getKey(),rel=tree.relative(src);
                if(!capturable109(scope,rel))continue;
                String hash=sha(src,stop);
                JSONObject entry=new JSONObject().put("scope",scope).put("path",rel).put("hash",hash);
                if(flat153||live.contains(generation108(scope,rel)))names.describe(entry,scope,rel);
                if(flat153)entry.put("flat153",true);
                File dir=directory(home,bucket(scope,rel)),dst=child(dir,BackupNames152.leaf(entry));
                if(!dst.exists()){
                    File stage=child(dir,".forja-"+UUID.randomUUID());
                    try{
                        copyFile(src,stage,stop,null,0,0);
                        if(!hash.equals(sha(stage,stop)))throw new IOException("Dados em uso");
                        verifyBinding125();
                        publish(stage,dst,false);newBlobs.add(dst);
                    }finally{stage.delete();}
                }else if(!hash.equals(sha(dst,stop)))throw new IOException("Cópia externa danificada");
                list.put(entry);
                populated.add(generation108(scope,rel));
            }
        }
        // Missing private scopes can mean app data was cleared or restoration was
        // incomplete. Do not publish an empty replacement for their last backup.
        if(oldFiles!=null)for(int i=0;i<oldFiles.length();i++){
            JSONObject item=oldFiles.getJSONObject(i);
            String scope=item.getString("scope");
            if(!populated.contains(generation108(scope,item.getString("path")))&&roots.containsKey(scope))list.put(item);
        }
        verifyBinding125();
        if(!live.equals(liveDirect123())||snapshot!=null&&(!snapshot.equals(snapshot109(null))||!stable.getAsBoolean())){
            // Never delete through a path whose binding changed during this
            // attempt. Leave any unreferenced blobs for later inspection.
            verifyBinding125();
            for(File blob:newBlobs)blob.delete();
            throw new IOException("Dados mudaram durante a cópia");
        }
        verifyBinding125();
        if(list.length()==0&&controls.length()==0&&previous.length()==0)return summary109(new JSONObject(),"empty");
        JSONObject next=new JSONObject().put("sha256",sha).put("files",list).put("controls",controls);
        // If a nonempty scope lost individual files, retain one protected
        // pre-loss generation for recovery instead of discarding its blobs.
        File recovery=child(conf,"recuperacao.json");
        if(oldFiles!=null&&!recovery.exists()){
            Set<String> paths=new HashSet<>();
            for(int i=0;i<list.length();i++){
                JSONObject item=list.getJSONObject(i);
                paths.add(BackupNames152.logical(item));
            }
            for(int i=0;i<oldFiles.length();i++){
                JSONObject item=oldFiles.getJSONObject(i);
                if(!sessionLog152(item.getString("scope"),item.getString("path"))&&!paths.contains(BackupNames152.logical(item))){
                    write(recovery,previous);break;
                }
            }
        }
        File prior=child(conf,"anterior.json");
        // A valid fallback must be republished even when its contents did not change.
        JSONObject current=new JSONObject(),old=new JSONObject();
        boolean safeCleanup=true;
        try{current=read(index);}catch(Exception invalid){safeCleanup=false;}
        try{old=read(prior);}catch(Exception invalid){safeCleanup=false;}
        if(!previous.toString().equals(current.toString()))safeCleanup=false;
        verifyBinding125();
        boolean unchanged=safeCleanup&&previous.toString().equals(next.toString());
        // Only retire an overwritten generation for a stable direct snapshot.
        // Keep a coherent manifest, never mix paths from different generations.
        // Legacy migrations and changes to translations retain their fallback.
        boolean compact=safeCleanup&&snapshot!=null&&oldFiles!=null&&!live.isEmpty();
        if(compact){
            Set<String> active=new HashSet<>();
            for(int i=0;i<list.length();i++){
                JSONObject entry=list.getJSONObject(i);
                String scope=entry.getString("scope"),path=entry.getString("path");
                active.add(BackupNames152.logical(entry)+
                    (scope.equals("text")||!live.contains(generation108(scope,path))?"\n"+entry.getString("hash"):""));
            }
            for(int i=0;i<oldFiles.length();i++){
                JSONObject entry=oldFiles.getJSONObject(i);
                String scope=entry.getString("scope"),path=entry.getString("path");
                if(sessionLog152(scope,path))continue;
                if(!active.remove(BackupNames152.logical(entry)+
                    (scope.equals("text")||!live.contains(generation108(scope,path))?"\n"+entry.getString("hash"):""))){
                    compact=false;break;
                }
            }
        }
        JSONObject fallback=compact?next:previous;
        if(unchanged&&(!compact||old.length()==0||old.toString().equals(fallback.toString()))){
            mirrorControls112(controls);
            return summary109(next,"verified");
        }
        if(previous.length()>0&&!previous.toString().equals(old.toString()))write(prior,previous);
        verifyBinding125();
        write(index,next);
        mirrorControls112(controls);
        if(compact){
            verifyBinding125();
            if(!next.toString().equals(read(index).toString()))throw new IOException("Índice de saves alterado");
            write(prior,fallback);
        }
        if(safeCleanup)retire152(next,fallback,recovery,old,compact?previous:null);
        return summary109(next,"verified");
    }

    // Never sweep the user's directory. Only retire verified files explicitly
    // referenced by an expired manifest and absent from every retained index.
    private void retire152(JSONObject next,JSONObject fallback,File recovery,JSONObject... expired)throws Exception{
        Set<File> keep=new HashSet<>();
        JSONObject protectedCopy;
        try{protectedCopy=read(recovery);}catch(Exception invalid){return;}
        for(JSONObject active:new JSONObject[]{next,fallback,protectedCopy}){
            if(active.length()==0)continue;
            if(!sha.equals(active.optString("sha256"))||active.optJSONArray("files")==null)return;
            JSONArray files=active.getJSONArray("files");
            for(int i=0;i<files.length();i++)keep.add(stored152(files.getJSONObject(i)));
        }
        for(JSONObject manifest:expired){
            if(manifest==null||!sha.equals(manifest.optString("sha256"))||manifest.optJSONArray("files")==null)continue;
            JSONArray files=manifest.getJSONArray("files");
            for(int i=0;i<files.length();i++){
                JSONObject entry=files.getJSONObject(i);
                String scope=entry.getString("scope"),path=entry.getString("path"),digest=entry.getString("hash");
                if(scope.equals("profiles")||!roots.containsKey(scope)||!allowed(scope,path)||!digest.matches("[a-f0-9]{64}"))continue;
                File file=stored152(entry);
                if(keep.contains(file)||!file.isFile()||!LocalGameDiscovery121.safe(file))continue;
                verifyBinding125();
                if(sha(file,stop).equals(digest))file.delete();
            }
        }
    }
}

package com.mxlfall.forjaemulador;

import android.os.FileObserver;
import org.json.JSONObject;
import java.io.*;
import java.util.*;

/** Serial, low-frequency checkpointing while the game is open. Detect writes
 * without reading every save on each tick. FileObserver catches in-flight
 * writes, while periodic attributes also catch missed events and new dirs. */
final class LiveVault109 implements AutoCloseable {
    private final GameVault106 vault;
    private final Map<File,FileObserver> watches=new HashMap<>();
    private final Set<File> writing=new HashSet<>();
    private String observed,published;
    private long changes,previousChanges,publishedChanges=-1;
    private boolean closed;
    LiveVault109(GameVault106 v){vault=v;}
    private synchronized void event(File parent,int mask,String name){
        if(closed||name==null)return;
        File file=new File(parent,name);
        if(!vault.tracks109(file))return;
        // The backup reader does not trigger any of these write-side events.
        changes++;
        if((mask&FileObserver.MODIFY)!=0)writing.add(file);
        if((mask&(FileObserver.CLOSE_WRITE|FileObserver.MOVED_TO|FileObserver.MOVED_FROM|FileObserver.DELETE))!=0)writing.remove(file);
    }
    private void watch(Set<File> dirs){
        for(Iterator<Map.Entry<File,FileObserver>> it=watches.entrySet().iterator();it.hasNext();){
            Map.Entry<File,FileObserver> item=it.next();
            if(!dirs.contains(item.getKey())){item.getValue().stopWatching();it.remove();}
        }
        // The polling fallback covers very large save trees without one watch per directory.
        for(File dir:dirs){
            if(watches.size()>=256)break;
            if(watches.containsKey(dir))continue;
            FileObserver observer=new FileObserver(dir,FileObserver.MODIFY|FileObserver.CLOSE_WRITE|
                FileObserver.MOVED_TO|FileObserver.MOVED_FROM|FileObserver.DELETE){
                @Override public void onEvent(int mask,String name){event(dir,mask,name);}
            };
            observer.startWatching();watches.put(dir,observer);
        }
    }
    /** Must be called on the same worker as restore/backup/root changes. */
    JSONObject tick()throws Exception{
        Set<File> dirs=new LinkedHashSet<>();
        String stamp=vault.snapshot109(dirs);
        watch(dirs);
        long sequence;
        synchronized(this){
            writing.removeIf(file->!file.exists());
            if(!writing.isEmpty()||!stamp.equals(observed)||changes!=previousChanges){
                observed=stamp;previousChanges=changes;return null;
            }
            if(stamp.equals(published)&&changes==publishedChanges)return null;
            sequence=changes;
        }
        JSONObject result=vault.backup109(stamp,()->{
            synchronized(this){return !closed&&writing.isEmpty()&&changes==sequence;}
        });
        // The index is an exact verified snapshot, but changes during the
        // publication window must schedule another checkpoint, not be lost.
        synchronized(this){published=stamp;publishedChanges=sequence;}
        return result;
    }
    @Override public void close(){
        synchronized(this){closed=true;writing.clear();}
        for(FileObserver watcher:watches.values())watcher.stopWatching();
        watches.clear();
    }
}

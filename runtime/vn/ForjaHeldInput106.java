package org.renpy.android;

import android.os.Handler;
import android.os.Looper;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import org.json.*;

/** Bounded transition journal plus authoritative held state; written atomically.
 * Ren'Py consumes a single batch on its own event loop, never on Android's UI thread.
 * A missed journal can recover the current held state without replaying stale keys.
 */
final class ForjaHeldInput106 {
    private final File file;
    private final Handler clock=new Handler(Looper.getMainLooper());
    private final ArrayDeque<JSONArray> journal=new ArrayDeque<>();
    private final TreeSet<Integer> held=new TreeSet<>();
    private long sequence;
    private boolean scheduled;
    private int failures;
    private final Runnable write=this::flush;
    ForjaHeldInput106(File bridge){file=new File(bridge,"held-keys.json");}
    void key(int code,boolean down){
        if(!(code==66||code==111||code==54||code==52||code==19||code==20||code==21||code==22))return;
        if(!(down?held.add(code):held.remove(code)))return;
        journal.add(new JSONArray().put(++sequence).put(code).put(down));
        while(journal.size()>128)journal.removeFirst();
        failures=0;
        if(!scheduled){scheduled=true;clock.post(write);}
    }
    void releaseAll(){
        for(int code:new ArrayList<>(held))key(code,false);
        flush();
    }
    void flush(){
        clock.removeCallbacks(write);scheduled=false;
        File temp=new File(file.getParentFile(),"held-keys.tmp");
        try{
            JSONArray events=new JSONArray(),state=new JSONArray();
            for(JSONArray entry:journal)events.put(entry);
            for(int code:held)state.put(code);
            JSONObject value=new JSONObject().put("sequence",sequence).put("events",events).put("held",state);
            try(FileOutputStream out=new FileOutputStream(temp)){out.write(value.toString().getBytes(StandardCharsets.UTF_8));}
            if(!temp.renameTo(file))throw new IOException("VN input journal");
            failures=0;
        }catch(Exception error){
            temp.delete();
            if(++failures<4){scheduled=true;clock.postDelayed(write,100);}
            else android.util.Log.w("Forja","VN input journal write failed");
        }
    }
}

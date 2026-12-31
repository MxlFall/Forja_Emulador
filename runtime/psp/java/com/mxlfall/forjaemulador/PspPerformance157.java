package com.mxlfall.forjaemulador;

import java.util.Map;

/** PSP settings are integers in the existing console and game preference scopes. */
final class PspPerformance157 {
    static final int PROFILE=0, DISPLAY=1, AUDIO=2;
    private static final String[] KEYS={"performance157","display157","audio157"};
    private static final int[] LIMITS={2,1,3};
    static final String[] PROFILES={"Original","Equilibrado","Desempenho"};

    static String key(String hash,int field){
        return (hash==null?"psp.":"psp."+hash+".")+KEYS[field];
    }
    static int pinned(Map<String,?> prefs,String hash,int field){
        Object v=prefs.get(key(hash,field));
        return v instanceof Integer&&(int)v>=0&&(int)v<=LIMITS[field]?(int)v:-1;
    }
    static int value(Map<String,?> prefs,String hash,int field){
        int v=pinned(prefs,hash,field);
        return v>=0?v:Math.max(0,pinned(prefs,null,field));
    }
    static int reserveMs(int mode,int activeProfile){
        switch(mode){
            case 1:return 33;
            case 2:return 80;
            case 3:return 120;
            default:return activeProfile==0?33:80;
        }
    }

    // An adaptive PPSSPP frame may cover several emulated refreshes. Do not
    // count a 30 Hz game as running at half speed or halve its output again.
    static long intervalNs(int profile,int samples,double hz,double rate){
        long base=Math.round(1_000_000_000d/rate);
        if(profile==0||samples<=0)return base;
        return base*Math.max(1,Math.min(10,Math.round(samples*rate/(2*hz))));
    }
    static boolean skip(boolean previous,boolean limited,long elapsed,long lateness,long base){
        if(previous)return false;
        // Keep full-speed emulation and its audio. Limit only the final display
        // transfer, allowing jitter and never skipping consecutive transfers.
        return elapsed<30_000_000L && (limited||lateness>base/2);
    }
    private PspPerformance157(){}
}

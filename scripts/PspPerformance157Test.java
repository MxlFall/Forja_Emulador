package com.mxlfall.forjaemulador;

import java.util.HashMap;
import static com.mxlfall.forjaemulador.PspPerformance157.*;

public final class PspPerformance157Test {
    private static void check(boolean ok){if(!ok)throw new AssertionError();}
    public static void main(String[] args){
        HashMap<String,Object> prefs=new HashMap<>();
        check(value(prefs,"a",PROFILE)==0&&pinned(prefs,"a",PROFILE)==-1);
        prefs.put(key(null,PROFILE),2);
        prefs.put(key("a",PROFILE),0);
        prefs.put(key(null,AUDIO),3);
        prefs.put(key("b",DISPLAY),1);
        check(value(prefs,"a",PROFILE)==0&&value(prefs,"b",PROFILE)==2);
        check(value(prefs,"a",AUDIO)==3&&value(prefs,"a",DISPLAY)==0);
        check(value(prefs,"b",DISPLAY)==1&&value(prefs,null,DISPLAY)==0);
        prefs.remove(key("a",PROFILE));
        check(value(prefs,"a",PROFILE)==2);
        prefs.put(key("a",PROFILE),3);
        prefs.put(key(null,AUDIO),"invalid");
        check(value(prefs,"a",PROFILE)==2&&value(prefs,"a",AUDIO)==0);
        check(reserveMs(0,0)==33&&reserveMs(0,1)==80&&reserveMs(0,2)==80);
        check(reserveMs(1,2)==33&&reserveMs(2,0)==80&&reserveMs(3,0)==120);
        long tick=Math.round(1e9/59.94);
        check(intervalNs(0,2944,44100,59.94)==tick);
        check(intervalNs(1,1472,44100,59.94)==tick);
        check(intervalNs(1,2944,44100,59.94)==tick*2);
        check(intervalNs(2,0,44100,59.94)==tick);
        check(intervalNs(2,16000,48000,59.94)==tick*10);
        check(intervalNs(2,32768,48000,59.94)==tick*10);
        check(!skip(false,false,tick,0,tick));
        check(skip(false,true,tick,0,tick));
        check(skip(false,false,tick,tick,tick));
        check(!skip(true,true,tick,tick,tick));
        check(!skip(false,true,tick*2,tick,tick));
        // A core already outputting at 30 Hz must not be reduced to 15 Hz.
        for(int stride:new int[]{1,2}){
            long last=0;
            int shown=1;
            boolean skipped=false;
            for(int i=stride;i<60;i+=stride){
                skipped=skip(skipped,true,i*tick-last,0,tick);
                if(!skipped){shown++;last=i*tick;}
            }
            check(shown==30);
        }
        System.out.println("PASS PSP profiles, inheritance, audio reserve, adaptive timing and presentation");
    }
}

package com.mxlfall.forjaemulador;

/** Pure numerical rules for Android gamepads; usable in host JVM regression tests. */
final class GamepadMotion {
    private GamepadMotion() {}
    static float normalize(float raw,float min,float max,float flat,boolean trigger){
        if(!Float.isFinite(raw)||!Float.isFinite(min)||!Float.isFinite(max)||max<=min)return 0;
        if(trigger)return clamp((raw-min)/(max-min),0,1);
        if(Math.abs(raw)<=Math.max(0,Float.isFinite(flat)?flat:0))return 0;
        float scale=raw<0?-min:max;
        return scale<=0?0:clamp(raw/scale,-1,1);
    }
    private static float clamp(float n,float min,float max){return Math.max(min,Math.min(max,n));}
    static int digital(float x,float y,float left,float right){
        return (x<-.5f?1:0)|(x>.5f?2:0)|(y<-.5f?4:0)|(y>.5f?8:0)|(left>.5f?16:0)|(right>.5f?32:0);
    }
}

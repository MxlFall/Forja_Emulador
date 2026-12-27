package com.mxlfall.forja;

/** Stable ownership for the two existing PS1 controller ports. UI-thread only. */
final class RetroPadRouter132 {
    static final int NONE=0, ONE=1, TWO=2;
    private int first=-1,second=-1;
    int first(){return first;}
    int second(){return second;}
    int owner(int id){return id<0?NONE:id==first?ONE:id==second?TWO:NONE;}
    int route(int id,boolean physical,boolean touchFirst,boolean claim){
        if(id<0||!physical)return NONE;
        int existing=owner(id);
        if(existing!=NONE||!claim)return existing;
        if(!touchFirst&&first<0){first=id;return ONE;}
        if(second<0){second=id;return TWO;}
        return NONE;
    }
    int forget(int id){
        int port=owner(id);
        if(port==ONE)first=-1;
        if(port==TWO)second=-1;
        return port;
    }
    void reset(){first=second=-1;}
    static float axis(float raw,float min,float max,float flat,boolean trigger){
        if(!Float.isFinite(raw)||!Float.isFinite(min)||!Float.isFinite(max)||max<=min)return 0;
        if(trigger)return Math.max(0f,Math.min(1f,(raw-min)/(max-min)));
        if(Math.abs(raw)<=Math.max(0f,Float.isFinite(flat)?flat:0f))return 0;
        float bound=raw<0?-min:max;
        return bound>0?Math.max(-1f,Math.min(1f,raw/bound)):0;
    }
}

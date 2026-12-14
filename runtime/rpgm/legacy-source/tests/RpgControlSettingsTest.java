package com.mxlfall.forja;
public final class RpgControlSettingsTest {
    static void check(boolean c){if(!c)throw new AssertionError("config mismatch");}
    static void rejects(String value){
        try{RpgControlSettings.decode(value);}catch(IllegalArgumentException expected){return;}
        throw new AssertionError("accepted invalid config: "+value);
    }
    public static void main(String[] args){
        for(int size:new int[]{80,100,120})for(int alpha:new int[]{50,75,100})for(boolean visible:new boolean[]{true,false}){
            RpgControlSettings p=new RpgControlSettings(size,alpha,visible);
            RpgControlSettings q=RpgControlSettings.decode(p.encode());
            check(q.sizePercent==size&&q.opacityPercent==alpha&&q.visibleInitially==visible);
            check(q.scaledDp(50)==size/2);
            check(RpgControlSettings.decode(p.encode().replace("\n","\r\n")).encode().equals(p.encode()));
        }
        rejects(null);rejects("");rejects("forja-rgss-controls-v2\n100\n100\n1\n");
        rejects("forja-rgss-controls-v1\n0\n100\n1\n");
        rejects("forja-rgss-controls-v1\n120\n101\n1\n");
        rejects("forja-rgss-controls-v1\n100\n75\ntrue\n");
        rejects("forja-rgss-controls-v1\n100\n75\n1\nextra\n");
        rejects("forja-rgss-controls-v1\n../\n75\n1\n");
        check(!RpgControlSettings.DEFAULT.visibleInitially&&RpgControlSettings.DEFAULT.sizePercent==100);
        System.out.println("RGSS controls: all 18 combinations, invalid config, defaults, scaling: PASS");
    }
}

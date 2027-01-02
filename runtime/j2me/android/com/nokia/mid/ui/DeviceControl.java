package com.nokia.mid.ui;
import com.mxlfall.forjaemulador.Midp161;
public final class DeviceControl {
    private DeviceControl(){}
    public static void startVibra(int frequency,long duration){
        if(frequency<0||frequency>100||duration<0)throw new IllegalArgumentException();
        Midp161.vibrate(frequency==0?0:(int)Math.min(400,duration));
    }
    public static void stopVibra(){Midp161.vibrate(0);}
}

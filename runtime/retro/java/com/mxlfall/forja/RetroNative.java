package com.mxlfall.forja;

import java.io.IOException;
import java.nio.ByteBuffer;

/** All operations belong to the same worker, including unload on failure. */
final class RetroNative {
    static native void x68Input(boolean[] keys,int dx,int dy,int buttons);
    static native int pads(int right,int buttons,int left2,int right2);
    static native int disc(int index)throws java.io.IOException;
    static { System.loadLibrary("forja_retro"); }
    static void open(boolean snes,String path,String folder,int region,int crop,int palette,ByteBuffer frame) throws IOException{
        open(snes?1:0,path,folder,region,crop,palette,frame);
    }
    static native void openClassic(int system,String path,String folder,String bios,int mode,ByteBuffer frame) throws IOException;
    static native void open(int system,String path,String folder,int region,int crop,int palette,ByteBuffer frame) throws IOException;
    static native ByteBuffer stateBuffer(boolean capture);
    static native void releaseState();
    static native void applyState()throws IOException;
    static native int probe(boolean counter);
    // Radial dead zone and gain, with bounded output and preserved diagonals.
    static int shapeAxis108(int packed,int sensitivity,int deadZone){
        if(sensitivity==100&&deadZone==0)return packed;
        double x=(packed>>16)/32767.0,y=((short)packed)/32767.0;
        double magnitude=Math.hypot(x,y),dead=Math.max(0,Math.min(30,deadZone))/100.0;
        if(magnitude<=dead)return 0;
        double gain=Math.max(25,Math.min(150,sensitivity))/100.0;
        double scale=Math.min(1.0,(magnitude-dead)/(1.0-dead)*gain)/magnitude;
        int sx=(int)Math.round(x*scale*32767),sy=(int)Math.round(y*scale*32767);
        return (sx<<16)|(sy&65535);
    }
    static native void axis(int x,int y);
    static native void av(double[] values);
    static native void videoRead(boolean enabled);
    // Object is an Android Surface. Host tests also compile this class without android.jar.
    static native boolean presentN64(Object surface,int left,int top,int right,int bottom,boolean smooth);
    static native void detachN64();
    static native boolean snapshotN64();
    static native int run(int mask,short[] pcm,int[] geometry) throws IOException;
    static native byte[] get(int memory) throws IOException;
    static native boolean put(int memory,byte[] data);
    static native void reset();
    static native void close();
}

package com.mxlfall.forja;

import java.io.IOException;
import java.nio.ByteBuffer;

/** All operations belong to the same worker, including unload on failure. */
final class RetroNative {
    static { System.loadLibrary("forja_retro"); }
    static void open(boolean snes,String path,String folder,int region,int crop,int palette,ByteBuffer frame) throws IOException{
        open(snes?1:0,path,folder,region,crop,palette,frame);
    }
    static native void open(int system,String path,String folder,int region,int crop,int palette,ByteBuffer frame) throws IOException;
    static native ByteBuffer stateBuffer(boolean capture);
    static native void releaseState();
    static native void applyState()throws IOException;
    static native int probe(boolean counter);
    static native void axis(int x,int y);
    static native void av(double[] values);
    static native void videoRead(boolean enabled);
    static native int run(int mask,short[] pcm,int[] geometry) throws IOException;
    static native byte[] get(int memory) throws IOException;
    static native boolean put(int memory,byte[] data);
    static native void reset();
    static native void close();
}

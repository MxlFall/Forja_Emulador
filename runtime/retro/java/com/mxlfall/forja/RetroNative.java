package com.mxlfall.forja;

import java.io.IOException;
import java.nio.ByteBuffer;

/** All operations belong to the same worker, including unload on failure. */
final class RetroNative {
    static { System.loadLibrary("forja_retro"); }
    static native void open(boolean snes,String path,String folder,int region,int crop,int palette,ByteBuffer frame) throws IOException;
    static native void av(double[] values);
    static native int run(int mask,short[] pcm,int[] geometry) throws IOException;
    static native byte[] get(int memory) throws IOException;
    static native boolean put(int memory,byte[] data);
    static native void reset();
    static native void close();
}

package com.mxlfall.forjaemulador;

import java.io.IOException;
import java.io.File;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;

/** PSP-specific API. Lifetime and all operations belong to one worker thread. */
final class PspNative145 {
    static { System.loadLibrary("forja_psp_bridge"); }
    static final int WIDTH=480,HEIGHT=272,PCM=32768;
    private PspNative145(){}
    private static byte[] path(File f)throws IOException{
        if(f==null||!f.isAbsolute()||!f.equals(f.getCanonicalFile()))throw new IOException("Caminho PSP inválido");
        return f.getPath().getBytes(StandardCharsets.UTF_8);
    }
    static void open(File library,File game,File assets,File memory,boolean software)throws IOException{
        open(library,game,assets,memory,software,0);
    }
    static void open(File library,File game,File assets,File memory,boolean software,int profile)throws IOException{
        if(!library.isFile()||!game.isFile()||!assets.isDirectory()||!memory.isDirectory()||assets.equals(memory))
            throw new IOException("Arquivos do PSP indisponíveis");
        open(path(library),path(game),path(assets),path(memory),software,profile);
    }
    private static native void open(byte[] library,byte[] game,byte[] assets,byte[] memory,boolean software,int profile)throws IOException;
    static native int run(int keys,int x,int y,boolean video,ByteBuffer pixels,short[] pcm,int[] geometry)throws IOException;
    static native boolean present(android.view.Surface surface)throws IOException;
    static native void detach()throws IOException;
    static native void screenshot(ByteBuffer pixels)throws IOException;
    static native void av(double[] values)throws IOException;
    static native boolean ready()throws IOException;
    static native int stateSize()throws IOException;
    static native void capture(ByteBuffer snapshot,int size)throws IOException;
    static native void restore(ByteBuffer snapshot,int size)throws IOException;
    static native void close()throws IOException;
    static ByteBuffer pixels(){return ByteBuffer.allocateDirect(WIDTH*HEIGHT*4).order(ByteOrder.nativeOrder());}
}

package com.mxlfall.forjaemulador;

import android.os.SharedMemory;
import android.system.ErrnoException;
import java.io.IOException;
import java.nio.ByteBuffer;

/** One anonymous mapping per operation. Android's allocateDirect can charge
 * the entire state to ART. The mapping outlives the fd, but never its owner. */
final class PspBuffer164 implements AutoCloseable, PspSlot142.Allocator {
    private ByteBuffer mapping;

    @Override public ByteBuffer allocate(int bytes)throws IOException{
        if(mapping!=null||bytes<=0||bytes>PspSlot142.MAX_BYTES)
            throw new IOException("Tamanho ou uso inválido da memória PSP");
        try(SharedMemory memory=SharedMemory.create("Forja-PSP",bytes)){
            mapping=memory.mapReadWrite();
            return mapping;
        }catch(ErrnoException e){
            throw new IOException("Memória indisponível para o estado PSP",e);
        }
    }

    @Override public void close(){
        if(mapping!=null){
            SharedMemory.unmap(mapping);
            mapping=null;
        }
    }
}

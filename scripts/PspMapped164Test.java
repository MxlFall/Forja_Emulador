package com.mxlfall.forjaemulador;

import java.io.*;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.file.Files;
import java.nio.file.StandardOpenOption;

/** Model Android's anonymous mapping with host file mappings under small JVM limits. */
public final class PspMapped164Test {
    private static final int SIZE=40*1024*1024;
    private static void check(boolean ok){if(!ok)throw new AssertionError("PSP mapped state");}
    private static ByteBuffer map(File dir,String name)throws IOException{
        try(FileChannel file=FileChannel.open(new File(dir,name).toPath(),StandardOpenOption.CREATE_NEW,
                StandardOpenOption.READ,StandardOpenOption.WRITE)){
            return file.map(FileChannel.MapMode.READ_WRITE,0,SIZE);
        }
    }
    public static void main(String[] args)throws Exception{
        File dir=Files.createTempDirectory("psp164-").toFile().getCanonicalFile();
        try{
            PspStates146 slots=new PspStates146(dir,"a".repeat(64),"b".repeat(64));
            ByteBuffer src=map(dir,"capture"),dst=map(dir,"restore");
            for(int i=0;i<SIZE;i+=4093)src.put(i,(byte)(i/4093));
            src.put(SIZE-1,(byte)99);
            PspSlot142.Allocator mapped=n->{check(n==SIZE);return dst.clear();};
            slots.codec.write(dir,"continue.state",src.asReadOnlyBuffer());
            check(slots.codec.verify(dir,"continue.state")==SIZE);
            check(slots.codec.read(dir,"continue.state",mapped).equals(src));
            slots.write(7,src.asReadOnlyBuffer(),false);
            src.put(1,(byte)42);
            slots.write(7,src.asReadOnlyBuffer(),true);
            check(slots.read(7,mapped).equals(src));
            try{slots.read(7,n->ByteBuffer.allocateDirect(10));throw new AssertionError("Short mapping accepted");}
            catch(IOException expected){}
            try{slots.read(7,n->{throw new IOException("No mapping");});throw new AssertionError("Read failure ignored");}
            catch(IOException expected){}
            check(slots.read(7,mapped).equals(src));
            try(RandomAccessFile bad=new RandomAccessFile(new File(dir,"continue.state"),"rw")){
                bad.seek(SIZE/2);bad.write(65);
            }
            try{slots.codec.read(dir,"continue.state",mapped);throw new AssertionError("Corrupt state accepted");}
            catch(IOException expected){}
            System.out.println("PASS PSP 40 MiB mapped checkpoint, overwrite, restore, allocation failure and corruption");
        }finally{
            for(File f:dir.listFiles())Files.delete(f.toPath());
            Files.delete(dir.toPath());
        }
    }
}

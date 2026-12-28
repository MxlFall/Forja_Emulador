package com.mxlfall.forjaemulador;
import java.io.*;
import java.nio.*;
import java.nio.file.*;
import java.util.*;
public final class PspSlot142Test {
    interface Attempt {void run()throws Exception;}
    static void reject(Attempt attempt)throws Exception{
        try{attempt.run();}catch(IOException expected){return;}
        throw new AssertionError("Invalid PSP slot accepted");
    }
    static void check(boolean value){if(!value)throw new AssertionError("PSP slot contract");}
    public static void main(String[] args)throws Exception{
        Path dir=Files.createTempDirectory("psp-slot142-");
        try{
            File root=dir.toFile().getCanonicalFile();
            String a="a".repeat(64),b="b".repeat(64),c="c".repeat(64);
            PspSlot142 codec=new PspSlot142(a,b);
            final String name="continue.state";
            Path file=dir.resolve(name);
            ByteBuffer direct=ByteBuffer.allocateDirect(131073);
            for(int i=0;i<direct.capacity();i++)direct.put((byte)i);
            direct.flip();direct.position(1);
            codec.write(root,name,direct);
            check(direct.position()==1&&codec.verify(root,name)==131072);
            ByteBuffer restored=codec.read(root,name);check(restored.isDirect()&&restored.remaining()==131072);
            for(int i=0;i<131072;i++)check(restored.get()==(byte)(i+1));
            byte[] good=Files.readAllBytes(file);
            reject(()->new PspSlot142(c,b).verify(root,name));
            reject(()->new PspSlot142(a,c).verify(root,name));
            reject(()->codec.write(root,name,ByteBuffer.allocate(0)));
            check(Arrays.equals(good,Files.readAllBytes(file)));
            reject(()->codec.write(root,"../outside.state",direct));
            byte[] broken=good.clone();broken[100]^=1;Files.write(file,broken);
            reject(()->codec.verify(root,name));reject(()->codec.read(root,name));
            Files.write(file,Arrays.copyOf(good,good.length-1));reject(()->codec.verify(root,name));
            Files.write(file,Arrays.copyOf(good,good.length+1));reject(()->codec.verify(root,name));
            broken=good.clone();ByteBuffer.wrap(broken).putInt(76,Integer.MAX_VALUE);Files.write(file,broken);
            reject(()->codec.verify(root,name));
            Files.write(file,good);
            String slot="slot-1-12345678-1234-1234-1234-123456789abc.state";
            codec.write(root,slot,direct);check(codec.verify(root,slot)==131072);
            Files.delete(dir.resolve(slot));Files.createSymbolicLink(dir.resolve(slot),file);
            reject(()->codec.verify(root,slot));reject(()->codec.write(root,slot,direct));
            check(Arrays.equals(good,Files.readAllBytes(file)));
            try(java.util.stream.Stream<Path> children=Files.list(dir)){check(children.noneMatch(p->p.getFileName().toString().endsWith(".tmp")));}
            System.out.println("PASS PSP bounded slot atomic write, game/core identity, truncation, checksum, symlink, rollback");
        }finally{
            try(java.util.stream.Stream<Path> all=Files.walk(dir)){
                for(Path p:(Iterable<Path>)all.sorted(Comparator.reverseOrder())::iterator)Files.deleteIfExists(p);
            }
        }
    }
}

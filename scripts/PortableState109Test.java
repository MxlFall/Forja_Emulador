package com.mxlfall.forja;
import java.io.*;
import java.nio.file.*;
import java.security.MessageDigest;
import java.util.*;

public final class PortableState109Test {
    static void check(boolean pass){if(!pass)throw new AssertionError();}
    static void write(File file,String rom)throws Exception{
        byte[] bytes=new byte[76001];new Random(42).nextBytes(bytes);
        try(DataOutputStream out=new DataOutputStream(new FileOutputStream(file))){
            out.writeUTF("state-v1/test");out.writeUTF(rom);out.writeInt(bytes.length);
            out.write(MessageDigest.getInstance("SHA-256").digest(bytes));out.write(bytes);
        }
    }
    static void reject(PortableState109 reader,File file)throws Exception{
        try{reader.verify(file);throw new AssertionError("Unexpected acceptance");}catch(IOException expected){}
    }
    public static void main(String[] args)throws Exception{
        Path tmp=Files.createTempDirectory("forja-import-").toRealPath();
        try{
            File home=tmp.resolve("Jogo-"+"a".repeat(64)).toFile();
            File slots=new File(home,"Slots"),saves=new File(home,"Saves");
            check(slots.mkdirs()&&saves.mkdir());
            File a=new File(slots,"A - minha fase"),b=new File(saves,"B.versão.2");
            write(a,"rom");write(b,"rom");
            File other=new File(slots,"outra ROM");write(other,"other");
            write(new File(slots,"indice.current"),"rom");write(new File(saves,"privado.data"),"rom");
            write(new File(saves,"slot-6-"+UUID.randomUUID()+".state"),"rom");
            Files.write(slots.toPath().resolve("foto.png"),new byte[100]);
            Files.createSymbolicLink(slots.toPath().resolve("link"),a.toPath());
            PortableState109 reader=new PortableState109("state-v1/test","rom");
            PortableState109.Listing list=reader.discover(home);
            check(!list.partial&&list.files.equals(Arrays.asList(a,b))&&list.incompatible==1);
            check(reader.verify(a)==76001&&reader.verify(b)==76001);
            reject(reader,other);reject(new PortableState109("state-v1/old","rom"),a);
            Files.write(a.toPath(),new byte[]{1},StandardOpenOption.APPEND);reject(reader,a);
            try(RandomAccessFile file=new RandomAccessFile(b,"rw")){
                file.seek(file.length()-1);int last=file.read();file.seek(file.length()-1);file.write(last^1);
                reject(reader,b);file.setLength(25);
            }
            reject(reader,b);
            Files.delete(a.toPath());Files.createSymbolicLink(a.toPath(),other.toPath());
            try(InputStream ignored=PortableState109.open(home,a)){throw new AssertionError("Symlink");}catch(IOException expected){}
            System.out.println("Portable state discovery, identity, limits, integrity and links OK");
        }finally{
            try(java.util.stream.Stream<Path> files=Files.walk(tmp)){
                for(Path p:files.sorted(Comparator.reverseOrder()).toArray(Path[]::new))Files.delete(p);
            }
        }
    }
}

package com.mxlfall.forjaemulador;

import java.io.*;
import java.nio.file.*;
import java.util.UUID;

/** Host fixtures only; never touch a real .Forja library. */
public final class StorageMaintenance134Test {
    static void check(boolean ok,String msg){if(!ok)throw new AssertionError(msg);}
    static File write(File parent,String name,long age)throws IOException{
        File file=new File(parent,name);Files.createDirectories(file.getParentFile().toPath());
        Files.write(file.toPath(),new byte[]{1,2,3});
        check(file.setLastModified(age),"Timestamp");
        return file;
    }
    static File partial(File parent){return new File(parent,"game-"+UUID.randomUUID()+".partial");}
    public static void main(String[] args)throws Exception{
        File root=Files.createTempDirectory("forja-storage134").toFile().getCanonicalFile();
        long now=System.currentTimeMillis(),old=now-2*StorageMaintenance89.DAY;
        try{
            File cache=new File(root,"cache");check(cache.mkdir(),"Cache");
            File valid=write(cache,"forja-index-123.zip",old);
            File fake=write(cache,"forja-index-456.zip/keep",old);
            check(fake.getParentFile().setLastModified(old),"Fake directory age");
            File original=write(cache,"original.save",old);
            StorageMaintenance89.Result inventory=StorageMaintenance89.run(cache,true,now,false,()->false);
            check(inventory.count==1&&inventory.bytes==3&&valid.exists(),"Read-only preview");
            StorageMaintenance89.Result cleanup=StorageMaintenance89.run(cache,true,now,true,()->false);
            check(cleanup.removed==1&&cleanup.removedBytes==3&&!valid.exists()&&fake.exists()&&original.exists(),"Expected file only");
            File copies=new File(root,"copies");check(copies.mkdir(),"Copies");
            File abandoned=partial(copies),active=partial(copies),linked=partial(copies);
            File oldFile=write(abandoned,"sub/old.bin",old);
            check(oldFile.getParentFile().setLastModified(old)&&abandoned.setLastModified(old),"Old subtree");
            File newFile=write(active,"sub/new.bin",now);
            check(newFile.getParentFile().setLastModified(old)&&active.setLastModified(old),"Active subtree");
            check(linked.mkdir(),"Linked subtree");
            Files.createSymbolicLink(new File(linked,"link").toPath(),original.toPath());
            check(linked.setLastModified(old),"Linked age");
            check(StorageMaintenance89.run(copies,false,now,true,()->true).partial&&oldFile.exists(),"Cancelled before delete");
            StorageMaintenance89.Result copiesClean=StorageMaintenance89.run(copies,false,now,true,()->false);
            check(copiesClean.removed==1&&copiesClean.removedBytes==3&&!abandoned.exists()&&newFile.exists()&&original.exists()&&linked.exists(),"Preserve recent writes and links");
            System.out.println("Temporary cleanup: exact type, preview, nested age, cancellation and links OK");
        }finally{ZipExtraction.remove(root);}
    }
}

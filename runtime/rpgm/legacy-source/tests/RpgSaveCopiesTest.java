package com.mxlfall.forja;
import java.io.*;
import java.nio.file.*;
import java.util.*;

public class RpgSaveCopiesTest {
    static void check(boolean value,String label){if(!value)throw new AssertionError(label);}
    interface Operation {void run()throws Exception;}
    static void fails(Operation op)throws Exception{
        try{op.run();}catch(IOException expected){return;}
        throw new AssertionError("Expected refusal");
    }
    static void write(File f,String s)throws Exception{Files.write(f.toPath(),s.getBytes("UTF-8"));}
    static String read(File f)throws Exception{return new String(Files.readAllBytes(f.toPath()),"UTF-8");}
    public static void main(String[] args)throws Exception{
        File temp=Files.createTempDirectory("forja-slots").toFile().getCanonicalFile();
        try{
            for(int version=1;version<=3;version++){
                final int v=version;
                String ext=new String[]{"","rxdata","rvdata","rvdata2"}[v];
                File active=new File(temp,"Saves "+v),slots=new File(temp,"Slots ["+v+"]");
                check(active.mkdir()&&slots.mkdir(),"setup");
                fails(()->RpgSaveCopies.create(active,slots,v));
                File save=new File(active,"Save01."+ext),asset=new File(active,"System."+ext);
                write(save,"first");write(asset,"asset");
                File slot=RpgSaveCopies.create(active,slots,v);
                check(RpgSaveCopies.list(slots).length==1,"listed");
                check(!new File(slot,asset.getName()).exists(),"exclude assets");
                write(save,"second");
                File recovered=RpgSaveCopies.recover(slots,slot.getName(),v);
                check(read(new File(recovered,save.getName())).equals("first"),"recover old bytes");
                check(read(save).equals("second"),"active untouched");
                check(!recovered.equals(RpgSaveCopies.recover(slots,slot.getName(),v)),"new recovery always");
                fails(()->RpgSaveCopies.recover(slots,slot.getName(),v==3?1:v+1));
                fails(()->RpgSaveCopies.recover(slots,"../Saves "+v,v));
                write(new File(slot,save.getName()),"tampered");
                fails(()->RpgSaveCopies.recover(slots,slot.getName(),v));
                fails(()->RpgSaveCopies.create(active,active,v));
                File link=new File(active,"Save02."+ext);
                Files.createSymbolicLink(link.toPath(),asset.toPath());
                fails(()->RpgSaveCopies.create(active,slots,v));
                check(RpgSaveCopies.list(slots).length==1,"failed operation not published");
                System.out.println("RGSS"+v+" copies, recovery, integrity, traversal, symlink, no overwrite: PASS");
            }
        }finally{
            try(java.util.stream.Stream<Path> paths=Files.walk(temp.toPath())){
                for(Path path:(Iterable<Path>)paths.sorted(Comparator.reverseOrder())::iterator)Files.deleteIfExists(path);
            }
        }
    }
}

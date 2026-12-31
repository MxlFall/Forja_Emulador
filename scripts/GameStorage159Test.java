package com.mxlfall.forjaemulador;

import java.io.*;
import java.nio.file.*;
import java.util.*;
import static com.mxlfall.forjaemulador.GameTree106.*;

public final class GameStorage159Test {
    private static void check(boolean b,String detail){if(!b)throw new AssertionError(detail);}
    interface Attempt {void run()throws Exception;}
    static void reject(Attempt action)throws Exception{
        try{action.run();throw new AssertionError("Unsafe migration allowed");}
        catch(IOException expected){}
    }
    public static void main(String[] args)throws Exception{
        File home=Files.createTempDirectory("single159").toRealPath().toFile();
        try{
            File saves=directory(home,"Saves"),slots=directory(home,"Slots"),old=directory(directory(home,".forja-meta"),"Retro");
            File normal=child(old,"cart.sram"),state=child(old,"slot-1.current"),target=child(slots,"slot-1.current");
            atomic(normal,new byte[]{11});atomic(state,new byte[]{12});atomic(target,new byte[]{13});
            GameStorage159 layout=new GameStorage159(home,"nes",()->false);
            reject(()->layout.relocate(old,()->{}));
            check(normal.exists()&&state.exists()&&Files.readAllBytes(target.toPath())[0]==13,"preflight");
            Files.delete(target.toPath());
            Files.createSymbolicLink(target.toPath(),normal.toPath());
            reject(()->layout.relocate(old,()->{}));
            Files.delete(target.toPath());
            int[] moved={0};
            reject(()->layout.relocate(old,()->{if(++moved[0]==2)throw new InterruptedIOException();}));
            File active=layout.destination("cart.sram");
            check(active.exists()&&!normal.exists()&&state.exists()&&!target.exists(),"interrupted at a file boundary");
            layout.relocate(old,()->{});
            check(active.isFile()&&!normal.exists()&&target.isFile()&&!state.exists(),"resume");
            atomic(state,new byte[]{12});
            layout.relocate(old,()->{});
            check(!state.exists()&&target.length()==1,"identical duplicate");
            reject(()->layout.destination("../foreign"));
            GameStorage159 vn=new GameStorage159(home,"vn",()->false);
            check(vn.destination("RenPy7/Slots/1.save").equals(new File(slots,"RenPy7/1.save")),"VN 7");
            check(vn.destination("RenPy8/Saves/1.save").equals(new File(saves,"RenPy8/1.save")),"VN 8");
            check(vn.destination("RenPy8/logs/error.txt")==null,"logs are not saves");
            GameStorage159 psp=new GameStorage159(home,"psp",()->false);
            check(psp.destination("MemoryStick/PSP/SAVEDATA/A/1.bin").equals(new File(saves,"PSP/MemoryStick/PSP/SAVEDATA/A/1.bin")),"PSP hierarchy");
            check(psp.destination("Slots/slot-1.current").equals(target),"PSP slot");
            System.out.println("PASS single storage, conflict, symlink, interrupted move, resume, duplicate and engine paths");
        }finally{ZipExtraction.remove(home);}
    }
}

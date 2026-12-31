package com.mxlfall.forjaemulador;

import android.content.Context;
import java.io.*;
import java.nio.file.*;
import java.util.*;
import static com.mxlfall.forjaemulador.GameTree106.*;

public final class StorageUpgrade159Test {
    private static void check(boolean value,String message){if(!value)throw new AssertionError(message);}
    public static void run(Context context,File root)throws Exception{
        File brand=directory(root,"Upgrade159");
        for(String system:("vn rpgm psp nes snes gb gbc gba n64 ps1 sg1000 ms md gg cd 32x atari 2600 7800 lynx pce pcecd neo ngp ws coleco intv mini x68").split(" ")){
            File console=directory(brand,system);
            String id="saf53:"+system+":content://test/upgrade/"+system,hash=key(id);
            GameVault106 old=new LegacyVault119(context,console,root,system,id,hash,"Upgrade",null,false,()->false);
            String scope=system.equals("psp")?"psp":ScanRules.isCartridgeSystem(system)?"cart":"pc";
            File origin=old.roots.get(scope);
            String state="slot-1-"+UUID.randomUUID()+".state";
            String slot=system.equals("vn")?"RenPy8/Slots/forja-1.save":system.equals("rpgm")?"Slots/MV/0102.save":
                scope.equals("psp")?"Slots/"+state:state;
            String normal=system.equals("vn")?"RenPy8/Saves/normal.save":system.equals("rpgm")?"Saves/MV/0304.save":
                system.equals("psp")?"MemoryStick/PSP/SAVEDATA/TEST/normal.bin":"cart.sram";
            byte[] bytes={1,2,3,4,5};
            for(String name:new String[]{slot,normal}){
                File file=new File(origin,name);Files.createDirectories(file.getParentFile().toPath());atomic(file,bytes);
            }
            old.backup();
            File duplicate=null;
            org.json.JSONArray prior=GameVault106.read(old.index).getJSONArray("files");
            for(int i=0;i<prior.length();i++){
                org.json.JSONObject item=prior.getJSONObject(i);
                if(slot.equals(item.getString("path")))duplicate=old.stored152(item);
            }
            check(duplicate!=null&&duplicate.isFile(),"1.1.19 copy fixture "+system);
            File manual=new File(old.home,"Slots/manual.data");atomic(manual,new byte[]{11,22});
            GameVault106 current=new GameVault106(context,console,root,system,id,hash,"Upgrade",null,false,true,()->false);
            current.useSingle159();current.restoreForLaunch113();
            File direct=current.prepareEngineStorage139();
            check(!duplicate.exists(),"Remove verified duplicate "+system);
            File live=new File(current.home,system.equals("vn")?"Slots/RenPy8/forja-1.save":system.equals("rpgm")?slot:"Slots/"+state);
            File save=new File(current.home,system.equals("vn")?"Saves/RenPy8/normal.save":system.equals("rpgm")?normal:
                system.equals("psp")?"Saves/PSP/"+normal:"Saves/Retro/cart.sram");
            if(system.equals("psp")){
                PspStorage140 storage=PspStorage140.prepare(direct);
                check(storage.slots.equals(live.getParentFile())&&new File(storage.savedata,"TEST/normal.bin").equals(save),"PSP routes");
            }
            if(system.equals("vn"))check(PcSaveImport109.destination125(direct,system,"RenPy8",live.getParentFile(),false).isDirectory(),"VN import");
            check(Arrays.equals(Files.readAllBytes(live.toPath()),bytes)&&Arrays.equals(Files.readAllBytes(save.toPath()),bytes),"Migrated "+system);
            check(!new File(origin,normal).exists()&&!new File(origin,slot).exists(),"Inactive duplicate "+system);
            for(int i=0;i<3;i++){
                if(system.equals("vn")){
                    File labels=new File(save.getParentFile(),"forja-slot-labels.json");
                    GameVault106.write(labels,new org.json.JSONObject().put("forja-1",i==0?"Início":"Ato 2"));
                }
                bytes=new byte[]{(byte)i,7,9};
                atomic(live,bytes);current.backup109(current.snapshot109(null));
                int count=0;
                for(File f:new GameTree106(current.home,()->false).items)if(f.isFile()&&f.length()==bytes.length&&Arrays.equals(bytes,Files.readAllBytes(f.toPath())))count++;
                check(count==1&&manual.isFile(),"Store once, preserve imports "+system);
            }
            // A damaged historical index must never override the current file or block launch.
            if(system.equals("vn"))check(GameVault106.read(new File(save.getParentFile(),"forja-slot-labels.json"))
                .getString("forja-1").equals("Ato 2"),"Renamed slot keeps its engine key");
            atomic(current.index,new byte[]{1,2});
            Files.delete(new File(current.home,"Saves/.forja-159").toPath());
            GameVault106 reopened=new GameVault106(context,console,root,system,id,hash,"Upgrade",null,false,true,()->false);
            reopened.useSingle159();reopened.restoreForLaunch113();
            check(reopened.prepareEngineStorage139().equals(direct)&&Arrays.equals(Files.readAllBytes(live.toPath()),bytes),"Reopen "+system);
            Files.delete(live.toPath());reopened.restoreForUse123();reopened.backup();
            check(!live.exists()&&save.isFile()&&manual.isFile(),"Do not resurrect deleted state "+system);
        }
    }
}

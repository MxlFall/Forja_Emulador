package com.mxlfall.forjaemulador;

import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.function.BooleanSupplier;
import static com.mxlfall.forjaemulador.GameTree106.*;

/** One-time relocation inside a bound game directory. No links or private
 * fallback. All collisions are checked before moving the first file. A move
 * interrupted before the marker commit can resume from remaining sources. */
final class GameStorage159 {
    final File home,saves,slots,marker;
    final String sys;
    final BooleanSupplier stop;
    GameStorage159(File home,String sys,BooleanSupplier stop)throws IOException{
        this.sys=sys;this.stop=stop;this.home=home;
        saves=child(home,"Saves");slots=child(home,"Slots");
        marker=child(saves,".forja-159");
    }
    File engine()throws IOException{
        if(sys.equals("vn")||sys.equals("rpgm"))return home;
        if(sys.equals("j2me"))return child(saves,"RMS");
        return child(saves,sys.equals("psp")?"PSP":"Retro");
    }
    File destination(String path)throws IOException{
        File base=engine();
        String[] parts=path.split("/",-1);
        int start=0;
        if(sys.equals("vn")){
            if(parts.length<3||!parts[0].matches("RenPy[78]")||!parts[1].matches("Saves|Slots"))
                return null;
            base=child(parts[1].equals("Slots")?slots:saves,parts[0]);start=2;
        }else if(sys.equals("rpgm")){
            if(parts.length<2||!parts[0].matches("Saves|Slots|Confs"))return null;
            if(path.equalsIgnoreCase("Confs/identidade.json")||path.equalsIgnoreCase("Saves/.forja-159"))
                throw new IOException("Arquivo reservado de identificação");
        }else if(sys.equals("psp")){
            if(parts[0].equals("Slots")){base=slots;start=1;}
            else if(!parts[0].equals("MemoryStick"))return null;
        }else if(parts.length==1&&path.matches("slot-[1-7](\\.current|-[0-9a-f-]{36}\\.(state|png))")){
            base=slots;
        }
        for(int i=start;i<parts.length;i++)base=child(base,parts[i]);
        return base;
    }
    private boolean equal(File a,File b)throws IOException{
        return a.isFile()&&b.isFile()&&a.length()==b.length()&&sha(a,stop).equals(sha(b,stop));
    }
    void relocate(File old,Guard guard)throws IOException{
        if(!old.exists())return;
        if(!old.isDirectory()||!old.equals(old.getCanonicalFile())||!LocalGameDiscovery121.within(home,old))
            throw new IOException("Pasta antiga inválida");
        Map<File,File> plan=new LinkedHashMap<>();
        GameTree106 tree=new GameTree106(old,stop);
        for(File source:tree.items)if(source.isFile()){
            check(stop);
            File target=destination(tree.relative(source));
            if(target==null||target.equals(source))continue;
            if(target.exists()&&!equal(source,target))
                throw new IOException("Dois arquivos diferentes em "+target.getName()+". Ambos foram mantidos.");
            plan.put(source,target);
        }
        for(Map.Entry<File,File> pair:plan.entrySet()){
            check(stop);guard.verify();
            File source=pair.getKey(),target=pair.getValue();
            File parent=home;
            for(Path part:home.toPath().relativize(target.getParentFile().toPath()))
                parent=directory(parent,part.toString());
            if(!source.equals(source.getCanonicalFile())||!target.equals(target.getCanonicalFile())||
                Files.isSymbolicLink(source.toPath())||Files.isSymbolicLink(target.toPath()))
                throw new IOException("Caminho de dados alterado");
            if(!target.exists())publish(source,target,false);
            else if(equal(source,target))Files.delete(source.toPath());
            else throw new IOException("Destino alterado durante a migração");
        }
    }
    interface Guard {void verify()throws IOException;}
}

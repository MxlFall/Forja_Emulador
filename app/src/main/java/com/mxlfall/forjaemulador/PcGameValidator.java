package com.mxlfall.forjaemulador;

import java.io.*;
import java.util.*;

/** Bounded, read-only validation of a game's actual folder layout.
 * No script execution, archive extraction or Python pickle loading.
 */
final class PcGameValidator {
    static boolean pc(String system){return "Visual Novel".equals(system)||"RPG Maker".equals(system);}
    static boolean safe(File f){
        try{return f.getAbsolutePath().equals(f.getCanonicalPath());}catch(IOException e){return false;}
    }
    static File[] files(File folder){
        if(folder==null||!safe(folder)||!folder.isDirectory())return new File[0];
        File[] files=folder.listFiles(PcGameValidator::safe);
        return files==null?new File[0]:files;
    }
    static File child(File folder,String name){
        if(folder==null||!safe(folder)||!folder.isDirectory())return null;
        File exact=new File(folder,name);
        if(exact.exists()&&safe(exact))return exact;
        // Fast path for standard names; only list once when casing differs.
        String[] names=folder.list();
        if(names!=null)for(String candidate:names)if(candidate.equalsIgnoreCase(name)){
            File f=new File(folder,candidate);if(safe(f))return f;
        }
        return null;
    }
    static File directory(File folder,String name){
        File f=child(folder,name);return f!=null&&f.isDirectory()?f:null;
    }
    static boolean file(File folder,String name){
        File f=child(folder,name);return f!=null&&f.isFile()&&f.length()>0;
    }
    static boolean either(File folder,String... names){
        for(String name:names)if(file(folder,name))return true;return false;
    }
    static boolean prefix(File f,String prefix){
        if(f==null||!f.isFile()||!safe(f))return false;
        try(InputStream in=new FileInputStream(f)){
            byte[] bytes=prefix.getBytes("US-ASCII");
            for(byte b:bytes)if(in.read()!=(b&255))return false;
            return true;
        }catch(IOException e){return false;}
    }
    static boolean rpa(File f){
        if(f.length()<20)return false;
        return prefix(f,"RPA-2.0 ")||prefix(f,"RPA-3.0 ")||prefix(f,"RPA-3.2 ")||prefix(f,"RPA-4.0 ");
    }
    static boolean script(File f){
        String name=f.getName().toLowerCase(Locale.ROOT);
        if(!f.isFile()||f.length()==0)return false;
        if(name.endsWith(".rpyc"))return prefix(f,"RENPY RPC2")||zlib(f);
        return name.endsWith(".rpy");
    }
    static boolean zlib(File f){
        try(InputStream in=new FileInputStream(f)){
            int a=in.read(),b=in.read();
            return a>=0&&b>=0&&(a&15)==8&&(a>>4)<=7&&((a*256+b)%31)==0;
        }catch(IOException e){return false;}
    }
    static boolean namedScript(File dir,String stem){
        File plain=child(dir,stem+".rpy"),compiled=child(dir,stem+".rpyc");
        return (plain!=null&&script(plain))||(compiled!=null&&script(compiled));
    }
    private static final java.util.regex.Pattern START=java.util.regex.Pattern.compile(
        "\\s*label\\s+start\\s*(?:\\([^)]*\\)\\s*)?:\\s*(?:#.*)?");
    private static boolean startsLabel(StringBuilder line){
        return line.length()<=4096&&START.matcher(line).matches();
    }
    static boolean startsGame(File f){
        if(!f.getName().toLowerCase(Locale.ROOT).endsWith(".rpy"))return false;
        // A single line can occupy an entire script. Never allocate a line
        // larger than the probe needs or read past the inspection budget.
        try(Reader in=new InputStreamReader(new FileInputStream(f),"UTF-8")){
            char[] block=new char[4096];
            StringBuilder line=new StringBuilder();
            int remaining=262144;
            while(remaining>0){
                int n=in.read(block,0,Math.min(block.length,remaining));
                if(n<0)return startsLabel(line);
                remaining-=n;
                for(int i=0;i<n;i++){
                    if(block[i]=='\n'||block[i]=='\r'){
                        if(startsLabel(line))return true;
                        line.setLength(0);
                    }else if(line.length()<=4096)line.append(block[i]);
                }
            }
        }catch(IOException ignored){}
        return false;
    }
    static boolean engineEvidence(File root){
        File engine=directory(root,"renpy");
        if(engine==null||!either(engine,"__init__.py","__init__.pyc","bootstrap.py"))return false;
        for(File f:files(root)){
            String n=f.getName().toLowerCase(Locale.ROOT);
            if(f.isFile()&&f.length()>0&&(n.endsWith(".exe")||n.endsWith(".sh")||n.endsWith(".py"))&&!n.equals("renpy.py"))return true;
        }
        return file(root,"renpy.py");
    }
    static boolean renpyContent(File content,boolean engine){
        boolean options=namedScript(content,"options"),screens=namedScript(content,"screens"),gui=namedScript(content,"gui");
        boolean entry=namedScript(content,"script"),archive=false,other=false;
        if(entry&&options&&(screens||gui))return true;
        int scripts=0;
        for(File f:files(content)){
            String n=f.getName().toLowerCase(Locale.ROOT);
            if(n.endsWith(".rpa")&&rpa(f)){archive=true;if(engine)return true;}
            if(script(f)){
                scripts++;
                if(!n.matches("(options|screens|gui)\\.rpyc?")){other=true;if(!entry&&startsGame(f))entry=true;}
            }
        }
        // Three distinct core roles, or the equivalent packaged/compiled layout.
        if((entry||other||archive)&&options&&(screens||gui))return true;
        if(entry&&scripts>=3&&(options||screens||gui))return true;
        if(archive&&engine)return true; // archive + actual engine + launcher.
        if(engine&&(entry||other)&&scripts>=2)return true;
        return false;
    }
    static File renpy(File root){
        if(root==null||!root.isDirectory()||!safe(root))return null;
        boolean engine=engineEvidence(root);
        File game=directory(root,"game");
        if(game!=null&&renpyContent(game,engine))return game;
        return renpyContent(root,engine)?root:null;
    }
    static String modern(File root){
        File js=directory(root,"js"),data=directory(root,"data");
        if(js==null||data==null||!file(root,"index.html")||!file(data,"System.json"))return "";
        if(file(js,"rmmz_core.js"))return "RPG Maker MZ";
        if(file(js,"rpg_core.js"))return "RPG Maker MV";
        return "";
    }
    static String rpg(File root){
        if(root==null||!root.isDirectory()||!safe(root))return "";
        String direct=modern(root);if(!direct.isEmpty())return direct;
        File www=directory(root,"www");if(www!=null){String result=modern(www);if(!result.isEmpty())return result;}
        File data=directory(root,"Data");
        if(file(root,"RPG_RT.ldb")&&file(root,"RPG_RT.lmt")&&either(root,"RPG_RT.ini","RPG_RT.exe"))return "RPG Maker 2000/2003";
        if(!file(root,"Game.ini"))return "";
        // Classic encrypted releases use an engine-specific RGSS archive.
        String[][] classic={{"rxdata","rgssad","RPG Maker XP"},{"rvdata","rgss2a","RPG Maker VX"},{"rvdata2","rgss3a","RPG Maker VX Ace"}};
        for(String[] version:classic){
            String ext=version[0];
            if(data!=null&&file(data,"System."+ext)&&file(data,"Actors."+ext)&&either(data,"MapInfos."+ext,"Scripts."+ext))return version[2];
            File archive=child(root,"Game."+version[1]);
            if(archive!=null&&archive.length()>8&&prefix(archive,"RGSSAD")&&either(root,"Game.exe","Game.rxproj","Game.rvproj","Game.rvproj2"))return version[2];
        }
        return "";
    }
    static boolean valid(File root,String system){
        if("Visual Novel".equals(system))return renpy(root)!=null;
        if("RPG Maker".equals(system))return !rpg(root).isEmpty();
        return false;
    }
    static String requirements(String system){
        return "Visual Novel".equals(system)
            ?"Não foram encontrados os arquivos-base do Ren’Py. Selecione a pasta principal do jogo, com a pasta game e scripts como script, options e screens/gui (rpy ou rpyc), ou um pacote RPA acompanhado dos arquivos do motor."
            :"Não foram encontrados os arquivos-base do RPG Maker. Selecione a pasta principal do jogo descompactado, com os arquivos do motor (Game.ini e dados/arquivo RGSS, ou index.html, js e data para MV/MZ).";
    }
}

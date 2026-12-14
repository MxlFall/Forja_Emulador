package com.mxlfall.forja;

import android.content.Context;
import android.content.SharedPreferences;
import java.io.*;
import java.util.*;
import java.util.regex.*;
import org.json.*;

final class GameData {
    static final String DIR="- Dados dos Jogos";
    static SharedPreferences prefs(Context c){return c.getSharedPreferences("MainActivity",0);}
    static File base(Context c,String system)throws IOException{
        if(!RenPyGames.hasStorageAccess(c))throw new IOException("Autorize o acesso aos arquivos.");
        File root=ForjaFolders.root();
        for(int i=0;i<Systems.GROUPS.length;i++)for(int j=1;j<Systems.GROUPS[i].length;j++){
            if(Systems.GROUPS[i][j].equals(system))return ForjaFolders.dir(ForjaFolders.dir(ForjaFolders.dir(root,ForjaFolders.FOLDERS[i][0]),ForjaFolders.FOLDERS[i][j]),DIR);
        }
        throw new IOException("Sistema desconhecido.");
    }
    static File safeChild(File parent,String name)throws IOException{
        if(name==null||name.isEmpty()||name.equals(".")||name.equals("..")||name.contains("/")||name.contains("\\"))throw new IOException("Nome inválido.");
        File f=new File(parent.getCanonicalFile(),name);
        if(!f.getAbsolutePath().equals(f.getCanonicalPath()))throw new IOException("Caminho inválido: "+f.getPath());
        return f;
    }
    static String read(File f,int limit)throws IOException{
        try(InputStream in=new FileInputStream(f);ByteArrayOutputStream out=new ByteArrayOutputStream()){
            byte[] buf=new byte[8192];int n;while((n=in.read(buf))!=-1){if(out.size()+n>limit)throw new IOException("Arquivo grande demais.");out.write(buf,0,n);}
            return new String(out.toByteArray(),java.nio.charset.StandardCharsets.UTF_8);
        }
    }
    static void write(File f,String value)throws IOException{
        android.util.AtomicFile atomic=new android.util.AtomicFile(f);
        FileOutputStream out=null;
        try{out=atomic.startWrite();out.write(value.getBytes(java.nio.charset.StandardCharsets.UTF_8));atomic.finishWrite(out);}
        catch(IOException e){if(out!=null)atomic.failWrite(out);throw e;}
    }
    static JSONObject meta(File home)throws IOException{
        try{return new JSONObject(read(safeChild(home,"jogo.json"),65536));}catch(Exception e){throw new IOException("Metadados inválidos: "+home.getName(),e);}
    }
    static String source(Game g){return ForjaFolders.identity(g.uri);}
    static String engineId(Context c,Game g){
        if(!"Visual Novel".equals(g.system))return "";
        try{
            File game=RenPyGames.resolveExternalGame(c,g.uri);
            String s=read(safeChild(game,"options.rpy"),1024*1024);
            Matcher m=Pattern.compile("(?m)^\\s*define\\s+config\\.save_directory\\s*=\\s*(?:u)?[\"']([^\"'\\r\\n]{1,200})[\"']\\s*(?:#.*)?$").matcher(s);
            if(m.find()){String id=m.group(1);if(!m.find())return id;}
        }catch(Exception ignored){}
        return "";
    }
    static String binding(Game g)throws Exception{return "data_binding_"+RenPyGames.digest(source(g));}
    static File[] homes(Context c,String system)throws IOException{
        File[] files=base(c,system).listFiles(f->f.isDirectory()&&ForjaFolders.safe(f)&&new File(f,"jogo.json").isFile());
        if(files==null)throw new IOException("Não foi possível ler os dados.");
        Arrays.sort(files,Comparator.comparing(File::getName,String.CASE_INSENSITIVE_ORDER));return files;
    }
    // An engine save_directory can be reused by unrelated games or templates.
    // Only an exclusive original source is proof of ownership. Old ambiguous
    // folders are deliberately not assigned or modified by automatic recovery.
    static boolean ownsSource(JSONObject j,String source){
        JSONArray a=j.optJSONArray("sources");
        return a!=null&&a.length()==1&&source.equals(a.optString(0));
    }
    static File find(Context c,Game g)throws Exception{
        File root=base(c,g.system);
        String origin=source(g),bound=prefs(c).getString(binding(g),"");
        if(!bound.isEmpty()){
            File f=safeChild(root,bound);
            if(f.isDirectory()&&new File(f,"jogo.json").isFile())
                try{if(ownsSource(meta(f),origin))return f;}catch(IOException ignored){}
        }
        File exact=null;int count=0;
        for(File f:homes(c,g.system)){
            JSONObject j;try{j=meta(f);}catch(IOException e){continue;}
            if(ownsSource(j,origin)){exact=f;count++;}
        }
        return count==1?exact:null;
    }
    static synchronized void bind(Context c,Game g,File home)throws Exception{
        if(!home.getCanonicalFile().getParentFile().equals(base(c,g.system).getCanonicalFile()))throw new IOException("Dados fora do sistema.");
        JSONObject j=meta(home);
        if(!ownsSource(j,source(g)))throw new IOException("Dados de outra origem ou de jogos misturados. Pasta preservada; recupere manualmente apenas saves identificados.");
        prefs(c).edit().putString(binding(g),home.getName()).apply();
    }
    static synchronized File ensure(Context c,Game g)throws Exception{
        File home=find(c,g);
        if(home==null){
            String name=g.name.replaceAll("[^\\p{L}\\p{N} ._-]","_").trim().replaceAll("^\\.+","");
            if(name.isEmpty())name="Jogo";
            if(name.length()>70)name=name.substring(0,70);
            home=ForjaFolders.dir(base(c,g.system),name+" ["+UUID.randomUUID().toString().substring(0,8)+"]");
            JSONObject j=new JSONObject().put("name",g.name).put("engineId",engineId(c,g)).put("sources",new JSONArray().put(source(g)));
            write(safeChild(home,"jogo.json"),j.toString(2));
        }
        for(String name:new String[]{"Confs","Slots","Saves"})ForjaFolders.dir(home,name);
        bind(c,g,home);
        return home;
    }
    static File engineFile(File home)throws IOException{return safeChild(ForjaFolders.dir(home,"Confs"),"motor.txt");}
    static String engineChoice(File home){
        try{File file=engineFile(home);return file.isFile()?RenPyEngineChoice.normalize(read(file,128).trim()):RenPyEngineChoice.MODERN;}
        catch(Exception e){return RenPyEngineChoice.MODERN;}
    }
    static void saveEngineChoice(Context c,Game g,String choice)throws Exception{
        write(engineFile(ensure(c,g)),RenPyEngineChoice.normalize(choice));
    }
    static File conf(File home)throws IOException{return safeChild(ForjaFolders.dir(home,"Confs"),"config.json");}
    static boolean hasConfig(Context c,Game g){
        try{File home=find(c,g);return (home!=null&&conf(home).isFile())||prefs(c).contains(RenPyConfig.key(g));}catch(Exception e){return prefs(c).contains(RenPyConfig.key(g));}
    }
    static File generalFile(Context c){return new File(c.getFilesDir(),"renpy-general.json");}
    static RenPyConfig general(Context c){
        RenPyConfig d=RenPyConfig.general(prefs(c));
        try{File file=generalFile(c);if(file.isFile())return RenPyConfig.read(read(file,65536),d);}catch(Exception ignored){}
        return d;
    }
    static void saveGeneral(Context c,RenPyConfig config)throws IOException{write(generalFile(c),config.encode());}
    static RenPyConfig effective(Context c,Game g){
        RenPyConfig d=general(c);if(g==null)return d;
        try{File home=find(c,g);if(home!=null){File f=conf(home);if(f.isFile())return RenPyConfig.read(read(f,65536),d);}}catch(Exception ignored){}
        return RenPyConfig.read(prefs(c).getString(RenPyConfig.key(g),""),d);
    }
    static void saveConfig(Context c,Game g,RenPyConfig config)throws Exception{
        File home=ensure(c,g);write(conf(home),config.encode());prefs(c).edit().remove(RenPyConfig.key(g)).apply();
    }
    static void clearConfig(Context c,Game g)throws Exception{
        File home=find(c,g);if(home!=null){File f=conf(home);if(f.exists()&&!f.delete())throw new IOException("Não foi possível apagar configuração.");}
        prefs(c).edit().remove(RenPyConfig.key(g)).apply();
    }
    static void copyNew(File src,File dst)throws IOException{
        if(dst.exists())return;
        File tmp=File.createTempFile(".forja-import-",".tmp",dst.getParentFile());
        try{
            try(InputStream in=new FileInputStream(src);OutputStream out=new FileOutputStream(tmp)){byte[] b=new byte[65536];int n;while((n=in.read(b))!=-1)out.write(b,0,n);}
            if(!dst.exists()&&!tmp.renameTo(dst))throw new IOException("Falha ao migrar "+src.getName());
        }finally{tmp.delete();}
    }
    static void migrate(Context c,Game g,File home)throws Exception{
        String hash=RenPyGames.digest(g.uri);
        File marker=safeChild(home,".migrated-"+hash);
        if(marker.exists())return;
        File previous=new File(c.getFilesDir(),"forja-games/"+hash+"/saves");
        File[] files=previous.listFiles();
        if(files!=null)for(File f:files){
            if(!f.isFile()||!ForjaFolders.safe(f))continue;
            String name=f.getName();
            File dest=ForjaFolders.dir(home,name.startsWith("forja-")?"Slots":"Saves");
            copyNew(f,safeChild(dest,name));
        }
        String old=prefs(c).getString(RenPyConfig.key(g),"");
        if(!old.isEmpty()&&!conf(home).exists())write(conf(home),old);
        prefs(c).edit().remove(RenPyConfig.key(g)).apply();
        write(marker,"ok");
    }
}

package com.mxlfall.forjaemulador;

import org.json.JSONObject;
import org.json.JSONTokener;
import java.io.*;

/** Optional display metadata. A bad or missing field never prevents a launch. */
final class RpgMetadata {
    private static String clean(String raw){
        String value=raw.trim();
        if(value.length()>256||value.indexOf('\ufffd')>=0)return "";
        for(int i=0;i<value.length();i++)if(Character.isISOControl(value.charAt(i)))return "";
        String lower=value.toLowerCase(java.util.Locale.ROOT);
        if(lower.equals("version")||lower.equals("game")||lower.equals("windows")||lower.equals("pc")||lower.equals("ren'py")||lower.equals("renpy"))return "";
        return value;
    }
    private static String read(File base,String path,int limit)throws IOException{
        File file=base;
        for(String part:path.split("/"))file=PcGameValidator.child(file,part);
        if(file==null||!file.isFile()||file.length()>limit)return "";
        String text=TranslationFiles.read(file,limit);
        return text.startsWith("\ufeff")?text.substring(1):text;
    }
    private static String field(File base,String path,String key,int limit){
        try{
            String text=read(base,path,limit);
            if(text.isEmpty())return "";
            // System.json includes nested lists. Bound the decoder's depth and
            // work even if a malformed file consists entirely of tiny values.
            JSONTokener reader=new JSONTokener(text){
                int depth,values;
                @Override public Object nextValue()throws org.json.JSONException{
                    if(++depth>48||++values>65536)throw syntaxError("Metadados extensos");
                    try{return super.nextValue();}finally{depth--;}
                }
            };
            Object parsed=reader.nextValue();
            if(!(parsed instanceof JSONObject)||reader.nextClean()!=0)return "";
            JSONObject object=(JSONObject)parsed;
            if(key.equals("window.title")){
                object=object.optJSONObject("window");
                if(object==null)return "";
                key="title";
            }
            Object value=object.opt(key);
            return value instanceof String?clean((String)value):"";
        }catch(IOException|org.json.JSONException|RuntimeException ignored){return "";}
    }
    private static String iniTitle(File root,String file,String section,String key){
        try{
            String text=read(root,file,128*1024),value="";
            boolean matching=false;
            for(String raw:text.split("\\r?\\n")){
                String line=raw.trim();
                if(line.startsWith("\ufeff"))line=line.substring(1).trim();
                if(line.startsWith("[")&&line.endsWith("]")){
                    matching=line.substring(1,line.length()-1).trim().equalsIgnoreCase(section);
                    continue;
                }
                if(!matching||line.startsWith(";")||line.startsWith("#"))continue;
                int equal=line.indexOf('=');
                if(equal<0||!line.substring(0,equal).trim().equalsIgnoreCase(key))continue;
                String next=clean(line.substring(equal+1));
                if(next.isEmpty()||!value.isEmpty()&&!value.equals(next))return "";
                value=next;
            }
            return value;
        }catch(IOException ignored){return "";}
    }
    static String titleImage(File content){
        return field(content,"data/System.json","title1Name",1024*1024);
    }
    private static String windowTitle(File root){
        String name=field(root,"package.json","window.title",128*1024);
        return name.matches("(?i)(RPG Maker( MV| MZ)?|NW[.]js|Project[0-9]*)")?"":name;
    }
    static String[] read(File root){
        File base=PcGameValidator.modern(root).isEmpty()?PcGameValidator.directory(root,"www"):root;
        String name=base==null?"":field(base,"data/System.json","gameTitle",1024*1024);
        String version=field(root,"package.json","version",128*1024);
        if(version.isEmpty()&&base!=null&&!base.equals(root))version=field(base,"package.json","version",128*1024);
        if(name.isEmpty())name=iniTitle(root,"Game.ini","Game","Title");
        if(name.isEmpty()&&PcGameValidator.rpg(root).equals("RPG Maker 2000/2003"))
            name=iniTitle(root,"RPG_RT.ini","RPG_RT","GameTitle");
        if(name.isEmpty()&&base!=null){
            name=windowTitle(root);
            if(name.isEmpty()&&!base.equals(root))name=windowTitle(base);
        }
        return new String[]{name,version};
    }
}

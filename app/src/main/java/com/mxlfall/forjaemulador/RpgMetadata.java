package com.mxlfall.forjaemulador;

import org.json.JSONObject;
import org.json.JSONTokener;
import java.io.*;
import java.util.regex.*;

/** Optional display metadata. A bad or missing field never prevents a launch. */
final class RpgMetadata {
    private static String clean(String raw){
        String value=raw.trim();
        if(value.length()>256||value.indexOf('\ufffd')>=0)return "";
        for(int i=0;i<value.length();i++)if(Character.isISOControl(value.charAt(i)))return "";
        return value;
    }
    private static String read(File base,String path,int limit)throws IOException{
        File file=VnLaunchSource.within(base,path);
        if(!file.isFile()||file.length()>limit)return "";
        return TranslationFiles.read(file,limit);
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
            Object value=((JSONObject)parsed).opt(key);
            return value instanceof String?clean((String)value):"";
        }catch(IOException|org.json.JSONException|RuntimeException ignored){return "";}
    }
    static String[] read(File root){
        File base=PcGameValidator.modern(root).isEmpty()?PcGameValidator.directory(root,"www"):root;
        String name=base==null?"":field(base,"data/System.json","gameTitle",1024*1024);
        String version=field(root,"package.json","version",128*1024);
        if(version.isEmpty()&&base!=null&&base!=root)version=field(base,"package.json","version",128*1024);
        if(name.isEmpty())try{
            String ini=read(root,"Game.ini",128*1024);
            Matcher title=Pattern.compile("(?im)^[ \\t]*Title[ \\t]*=[ \\t]*([^\\r\\n]+)").matcher(ini);
            if(title.find())name=clean(title.group(1));
        }catch(IOException ignored){}
        return new String[]{name,version};
    }
}

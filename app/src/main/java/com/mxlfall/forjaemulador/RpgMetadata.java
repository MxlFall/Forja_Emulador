package com.mxlfall.forjaemulador;

import android.util.JsonReader;
import android.util.JsonToken;
import java.io.*;
import java.util.regex.*;

/** Optional display metadata. A bad or missing field never prevents a launch. */
final class RpgMetadata {
    private static String clean(String raw){
        String value=raw.trim();
        return value.length()>256||value.indexOf('\ufffd')>=0||value.matches("(?s).*\\p{Cntrl}.*")?"":value;
    }
    private static String read(File base,String path,int limit)throws IOException{
        File file=VnLaunchSource.within(base,path);
        if(!file.isFile()||file.length()>limit)return "";
        return TranslationFiles.read(file,limit);
    }
    private static String field(File base,String path,String key,int limit){
        try(JsonReader json=new JsonReader(new StringReader(read(base,path,limit)))){
            String value="";
            json.beginObject();
            while(json.hasNext()){
                if(json.nextName().equals(key)&&json.peek()==JsonToken.STRING)value=clean(json.nextString());
                else json.skipValue();
            }
            json.endObject();
            return json.peek()==JsonToken.END_DOCUMENT?value:"";
        }catch(IOException|RuntimeException ignored){return "";}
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

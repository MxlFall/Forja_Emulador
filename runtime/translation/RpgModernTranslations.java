package com.mxlfall.forja;

import java.io.*;
import com.mxlfall.forjaemulador.ForjaTranslations;
import java.nio.charset.StandardCharsets;
import java.util.*;
import org.json.*;

/** Stock MV/MZ database text only. No scripts, notes, filenames or arbitrary fields. */
public final class RpgModernTranslations {
    public static int extractGame(File game,File dir)throws Exception{return extract(new RpgWebFiles(game,ForjaTranslations.digest(game.getCanonicalPath())),dir);}
    private static final int MAX_FILE=16*1024*1024,MAX_CATALOG=24*1024*1024;
    private static final String[] DATABASE={"Actors.json","Classes.json","Skills.json","Items.json","Weapons.json","Armors.json","Enemies.json","States.json","Troops.json","CommonEvents.json","System.json"};
    private interface Text {String apply(String source)throws Exception;}
    private static boolean supported(String name){
        return name.matches("Map[0-9]{3,6}\\.json")||Arrays.asList(DATABASE).contains(name);
    }
    static boolean isData(RpgWebFiles files,File f){
        return f.getParentFile().equals(new File(files.root,"data"))&&supported(f.getName())&&PcGameValidator.safe(f);
    }
    private static void field(JSONObject o,String key,Text t)throws Exception{
        if(o==null)return;
        Object v=o.opt(key);if(v instanceof String&&!((String)v).trim().isEmpty())o.put(key,t.apply((String)v));
    }
    private static void elements(JSONArray a,Text t)throws Exception{
        if(a==null)return;
        for(int i=0;i<a.length();i++){Object v=a.opt(i);if(v instanceof String&&!((String)v).trim().isEmpty())a.put(i,t.apply((String)v));}
    }
    private static void at(JSONArray a,int index,Text t)throws Exception{
        if(a!=null&&a.opt(index) instanceof String&&!a.optString(index).trim().isEmpty())a.put(index,t.apply(a.getString(index)));
    }
    private static void commands(JSONArray a,Text t)throws Exception{
        if(a==null)return;
        for(int i=0;i<a.length();i++){
            JSONObject c=a.optJSONObject(i);if(c==null)continue;
            JSONArray p=c.optJSONArray("parameters");if(p==null)continue;
            switch(c.optInt("code")){
                case 401:case 405:at(p,0,t);break; // dialogue / scrolling text
                case 101:at(p,4,t);break; // MZ speaker name; face filename is untouched
                case 102:elements(p.optJSONArray(0),t);break; // choice captions, not indices
                // 402 duplicates the choice for editor display; leave branch data unchanged.
                // Scripts, labels, notes, plugin commands and assets are never translated.
            }
        }
    }
    private static void pages(JSONArray a,Text t)throws Exception{
        if(a==null)return;
        for(int i=0;i<a.length();i++){JSONObject p=a.optJSONObject(i);if(p!=null)commands(p.optJSONArray("list"),t);}
    }
    private static Object walk(File f,Text t)throws Exception{
        Object doc=new JSONTokener(GameData.read(f,MAX_FILE)).nextValue();
        String name=f.getName();
        if(name.equals("System.json")){
            JSONObject sys=(JSONObject)doc;
            field(sys,"currencyUnit",t);field(sys,"gameTitle",t);
            for(String k:new String[]{"elements","skillTypes","weaponTypes","armorTypes","equipTypes"})elements(sys.optJSONArray(k),t);
            JSONObject terms=sys.optJSONObject("terms");
            if(terms!=null){
                for(String k:new String[]{"basic","params","commands"})elements(terms.optJSONArray(k),t);
                JSONObject messages=terms.optJSONObject("messages");
                if(messages!=null){Iterator<String> it=messages.keys();while(it.hasNext())field(messages,it.next(),t);}
            }
        }else if(name.startsWith("Map")){
            JSONObject map=(JSONObject)doc;field(map,"displayName",t);
            JSONArray events=map.optJSONArray("events");
            if(events!=null)for(int i=0;i<events.length();i++){JSONObject event=events.optJSONObject(i);if(event!=null)pages(event.optJSONArray("pages"),t);}
        }else{
            JSONArray rows=(JSONArray)doc;
            for(int i=0;i<rows.length();i++){
                JSONObject o=rows.optJSONObject(i);if(o==null)continue;
                if(name.equals("CommonEvents.json"))commands(o.optJSONArray("list"),t);
                else if(name.equals("Troops.json"))pages(o.optJSONArray("pages"),t);
                else{
                    field(o,"name",t);
                    field(o,"description",t);
                    if(name.equals("Actors.json")){field(o,"nickname",t);field(o,"profile",t);}
                    if(name.equals("States.json")||name.equals("Skills.json"))
                        for(String k:new String[]{"message1","message2","message3","message4"})field(o,k,t);
                }
            }
        }
        return doc;
    }
    static int extract(RpgWebFiles files,File dir)throws Exception{
        File data=PcGameValidator.directory(files.root,"data");
        if(data==null||!data.equals(new File(files.root,"data")))throw new IOException("Pasta data padrão não encontrada.");
        File[] candidates=PcGameValidator.files(data);
        Arrays.sort(candidates,Comparator.comparing(File::getName));
        LinkedHashMap<String,String> texts=new LinkedHashMap<>();Map<String,Set<String>> origins=new LinkedHashMap<>();long[] size={0};
        for(File f:candidates)if(f.isFile()&&isData(files,f))walk(f,source->{
            if(source.length()>65536)throw new IOException("Texto excede limite técnico.");
            String id=ForjaTranslations.digest(source);
            if(!texts.containsKey(id)){
                size[0]+=source.getBytes(StandardCharsets.UTF_8).length+100;
                if(texts.size()>=ForjaTranslations.MAX_ROWS||size[0]>MAX_CATALOG)throw new IOException("Catálogo excede limite técnico.");
                texts.put(id,source);
            }
            Set<String> names=origins.computeIfAbsent(id,k->new LinkedHashSet<>());
            if(names.add("data/"+f.getName()))size[0]+=f.getName().length()+12;
            if(size[0]>MAX_CATALOG)throw new IOException("Catálogo excede limite técnico.");
            return source;
        });
        if(texts.isEmpty())throw new IOException("Nenhum texto compatível encontrado.");
        JSONArray rows=new JSONArray();
        for(Map.Entry<String,String> e:texts.entrySet())rows.put(new JSONObject().put("id",e.getKey()).put("source",e.getValue()).put("files",new JSONArray(origins.get(e.getKey()))));
        String result=new JSONObject().put("entries",rows).toString();
        if(result.getBytes(StandardCharsets.UTF_8).length>ForjaTranslations.MAX_TOTAL)throw new IOException("Catálogo excede limite técnico.");
        GameData.write(ForjaTranslations.file(dir,"catalog.json"),result);
        return texts.size();
    }
    static byte[] translated(RpgWebFiles files,File f,JSONObject patch)throws Exception{
        if(patch==null||patch.length()==0||!isData(files,f))return null;
        boolean[] changed={false};
        Object doc=walk(f,source->{
            Object value=patch.opt(source);
            if(value instanceof String&&ForjaTranslations.safeText(source,(String)value,true)){
                changed[0]|=!source.equals(value);return (String)value;
            }
            return source;
        });
        return changed[0]?doc.toString().getBytes(StandardCharsets.UTF_8):null;
    }
}

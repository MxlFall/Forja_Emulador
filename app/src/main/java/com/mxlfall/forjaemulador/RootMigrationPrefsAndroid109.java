package com.mxlfall.forjaemulador;

import android.content.Context;
import android.content.SharedPreferences;
import java.io.IOException;
import java.util.*;
import org.json.*;

/** Typed SharedPreferences snapshot, with idempotent publication. */
final class RootMigrationPrefsAndroid109 {
    private RootMigrationPrefsAndroid109(){}
    private static Map<String,Object> snapshot(SharedPreferences p){
        Map<String,Object> out=new TreeMap<>();
        for(Map.Entry<String,?> pair:p.getAll().entrySet()){
            Object v=pair.getValue();
            out.put(pair.getKey(),v instanceof Set<?>?new HashSet<>((Set<?>)v):v);
        }
        return out;
    }
    private static JSONObject encode(Map<String,Object> map)throws Exception{
        JSONObject result=new JSONObject();
        for(Map.Entry<String,Object> pair:map.entrySet()){
            Object v=pair.getValue();JSONArray row=new JSONArray();
            if(v instanceof Integer)row.put("i").put(v);
            else if(v instanceof Long)row.put("l").put(v.toString());
            else if(v instanceof Float)row.put("f").put(v.toString());
            else if(v instanceof Boolean)row.put("b").put(v);
            else if(v instanceof String)row.put("s").put(v);
            else if(v instanceof Set<?>){
                List<String> members=new ArrayList<>();
                for(Object member:(Set<?>)v){if(!(member instanceof String))throw new IOException("Invalid preference set");members.add((String)member);}
                Collections.sort(members);row.put("set").put(new JSONArray(members));
            }else throw new IOException("Invalid preference type");
            result.put(pair.getKey(),row);
        }
        return result;
    }
    private static Map<String,Object> decode(JSONObject obj)throws Exception{
        Map<String,Object> out=new TreeMap<>();
        for(Iterator<String> keys=obj.keys();keys.hasNext();){
            String key=keys.next();JSONArray row=obj.getJSONArray(key);
            if(row.length()!=2)throw new IOException("Invalid preference row");
            Object value;
            switch(row.getString(0)){
                case "i":value=row.getInt(1);break;
                case "l":value=Long.parseLong(row.getString(1));break;
                case "f":value=Float.parseFloat(row.getString(1));break;
                case "b":value=row.getBoolean(1);break;
                case "s":value=row.getString(1);break;
                case "set":{
                    Set<String> set=new HashSet<>();JSONArray items=row.getJSONArray(1);
                    for(int i=0;i<items.length();i++){
                        if(!(items.get(i) instanceof String))throw new IOException("Invalid preference set");
                        set.add(items.getString(i));
                    }
                    value=set;break;
                }
                default:throw new IOException("Invalid preference type");
            }
            out.put(key,value);
        }
        return out;
    }
    @SuppressWarnings("unchecked")
    private static void put(SharedPreferences.Editor editor,String key,Object value)throws IOException{
        if(value instanceof Integer)editor.putInt(key,(Integer)value);
        else if(value instanceof Long)editor.putLong(key,(Long)value);
        else if(value instanceof Float)editor.putFloat(key,(Float)value);
        else if(value instanceof Boolean)editor.putBoolean(key,(Boolean)value);
        else if(value instanceof String)editor.putString(key,(String)value);
        else if(value instanceof Set<?>)editor.putStringSet(key,(Set<String>)value);
        else throw new IOException("Invalid preference type");
    }
    private static void checkName(String name)throws IOException{
        if(!name.matches("forja-(touch|pad)-v1-[a-f0-9-]{32,64}"))throw new IOException("Invalid control preference name");
    }
    static JSONObject prepareControl(Context context,String old,String next)throws Exception{
        checkName(old);checkName(next);
        if(old.equals(next))throw new IOException("Repeated control scope");
        SharedPreferences src=context.getSharedPreferences(old,Context.MODE_PRIVATE),dst=context.getSharedPreferences(next,Context.MODE_PRIVATE);
        Map<String,Object> values=snapshot(src);
        if(!snapshot(dst).isEmpty())throw new IOException("Configuração de controle no destino");
        return new JSONObject().put("old",old).put("next",next).put("values",encode(values));
    }
    static void applyControl(Context context,JSONObject group)throws Exception{
        String old=group.getString("old"),next=group.getString("next");checkName(old);checkName(next);
        Map<String,Object> expected=decode(group.getJSONObject("values"));
        SharedPreferences src=context.getSharedPreferences(old,Context.MODE_PRIVATE),dst=context.getSharedPreferences(next,Context.MODE_PRIVATE);
        RootMigrationPreferences109.Action action=RootMigrationPreferences109.decide(expected,snapshot(src),snapshot(dst));
        if(action==RootMigrationPreferences109.Action.WRITE_DESTINATION){
            SharedPreferences.Editor e=dst.edit();
            for(Map.Entry<String,Object> pair:expected.entrySet())put(e,pair.getKey(),pair.getValue());
            if(!e.commit()||!expected.equals(snapshot(dst)))throw new IOException("Falha ao gravar controles");
            action=RootMigrationPreferences109.decide(expected,snapshot(src),snapshot(dst));
        }
        if(action==RootMigrationPreferences109.Action.CLEAR_SOURCE){
            if(!src.edit().clear().commit()||!snapshot(src).isEmpty())throw new IOException("Falha ao liberar controles antigos");
        }
    }
    static JSONObject prepareControlCopy(Context context,String old,String next)throws Exception{
        checkName(old);checkName(next);
        if(old.equals(next))throw new IOException("Repeated control scope");
        SharedPreferences src=context.getSharedPreferences(old,Context.MODE_PRIVATE),dst=context.getSharedPreferences(next,Context.MODE_PRIVATE);
        Map<String,Object> values=snapshot(src),destination=snapshot(dst);
        if(!destination.isEmpty()&&!destination.equals(values))throw new IOException("Configuração de controle no destino");
        return new JSONObject().put("old",old).put("next",next).put("values",encode(values));
    }
    static void applyControlCopy(Context context,JSONObject group)throws Exception{
        String old=group.getString("old"),next=group.getString("next");checkName(old);checkName(next);
        Map<String,Object> expected=decode(group.getJSONObject("values"));
        SharedPreferences src=context.getSharedPreferences(old,Context.MODE_PRIVATE),dst=context.getSharedPreferences(next,Context.MODE_PRIVATE);
        Map<String,Object> source=snapshot(src),destination=snapshot(dst);
        if(!source.equals(expected)&&!(source.isEmpty()&&destination.equals(expected)))throw new IOException("Controles de origem mudaram");
        if(!destination.isEmpty()&&!destination.equals(expected))throw new IOException("Configuração de controle no destino");
        if(destination.isEmpty()&&!expected.isEmpty()){
            SharedPreferences.Editor editor=dst.edit();
            for(Map.Entry<String,Object> pair:expected.entrySet())put(editor,pair.getKey(),pair.getValue());
            if(!editor.commit()||!expected.equals(snapshot(dst)))throw new IOException("Falha ao gravar controles");
        }
    }
    /** Atomic changes within MainActivity's preferences (bindings and root). */
    static JSONObject prepareBindings(SharedPreferences prefs,JSONArray rows,RootMigration109.Plan plan,String oldTree,String newTree)throws Exception{
        JSONObject before=new JSONObject(),after=new JSONObject();
        set(before,"forjaTree",prefs.getString("forjaTree",null));set(before,"forjaRootId",prefs.getString("forjaRootId",null));
        if(!oldTree.equals(prefs.getString("forjaTree",null))||!plan.previous.equals(prefs.getString("forjaRootId",plan.previous)))
            throw new IOException("Autorização mudou");
        set(after,"forjaTree",newTree);set(after,"forjaRootId",plan.next);
        for(int i=0;i<rows.length();i++){
            JSONObject row=rows.getJSONObject(i);
            String old=row.getString("from"),next=row.getString("to");
            String a=RootMigration109.digest(old),b=RootMigration109.digest(next);
            for(String prefix:new String[]{"game.","rootPublic109.","rootAlias109."}){
                String oldKey=prefix+a,newKey=prefix+b;
                String value=prefs.getString(oldKey,null);
                if(prefs.contains(newKey))throw new IOException("Vínculo de destino já existe");
                set(before,oldKey,value);set(before,newKey,null);
                if(prefix.equals("rootPublic109.")){
                    if(value==null)value=old;
                    if(!value.startsWith("saf53:"+row.getString("system")+":")||value.length()>8192)
                        throw new IOException("Identidade de cópia pública inválida");
                }else if(prefix.equals("rootAlias109.")){
                    Set<String> aliases=new LinkedHashSet<>();
                    JSONArray previous=value==null?new JSONArray():new JSONArray(value);
                    for(int j=0;j<previous.length();j++){
                        String alias=previous.getString(j);
                        if(!alias.startsWith("saf53:"+row.getString("system")+":")||alias.length()>8192)
                            throw new IOException("Identidade anterior inválida");
                        aliases.add(alias);
                    }
                    String original=prefs.getString("rootPublic109."+a,old);
                    if(!original.startsWith("saf53:"+row.getString("system")+":")||original.length()>8192)
                        throw new IOException("Identidade anterior inválida");
                    aliases.add(original);aliases.add(old);aliases.remove(next);
                    if(aliases.size()>32)throw new IOException("Muitas identidades anteriores");
                    value=new JSONArray(aliases).toString();
                }
                set(after,oldKey,null);set(after,newKey,value);
            }
        }
        return new JSONObject().put("before",before).put("after",after);
    }
    private static void set(JSONObject object,String key,String value)throws JSONException{object.put(key,value==null?JSONObject.NULL:value);}
    private static boolean matches(SharedPreferences prefs,JSONObject values)throws Exception{
        for(Iterator<String> keys=values.keys();keys.hasNext();){
            String k=keys.next();String expected=values.isNull(k)?null:values.getString(k);
            if(!Objects.equals(expected,prefs.getString(k,null)))return false;
        }
        return true;
    }
    static void applyBindings(SharedPreferences prefs,JSONObject change)throws Exception{
        JSONObject before=change.getJSONObject("before"),after=change.getJSONObject("after");
        if(matches(prefs,after))return;
        if(!matches(prefs,before))throw new IOException("Vínculos da biblioteca mudaram");
        SharedPreferences.Editor editor=prefs.edit();
        for(Iterator<String> keys=after.keys();keys.hasNext();){
            String k=keys.next();
            if(after.isNull(k))editor.remove(k);else editor.putString(k,after.getString(k));
        }
        if(!editor.commit()||!matches(prefs,after))throw new IOException("Falha ao confirmar vínculos da biblioteca");
    }
}

package com.mxlfall.forjaemulador;

import android.app.Activity;
import android.content.Context;
import android.content.SharedPreferences;
import android.util.AtomicFile;
import android.widget.Toast;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import org.json.*;

/** Only user overrides are persisted; factory layouts remain bundled.
 * A migrated empty document is intentional and never resurrects old preferences. */
public final class ExternalControlPrefs147 implements SharedPreferences {
    private static final int LIMIT=1024*1024;
    private final Context context;
    private final File file;
    private Map<String,Object> data=new LinkedHashMap<>();
    private boolean usable;
    private final Set<OnSharedPreferenceChangeListener> listeners=new HashSet<>();
    public static synchronized SharedPreferences open(Context context,String legacyName){
        String path=context instanceof Activity?((Activity)context).getIntent().getStringExtra("forja_controls_dir"):null;
        File dir=path==null?null:new File(path);
        return openAt(context,dir,legacyName);
    }
    static SharedPreferences openAt(Context context,File dir,String legacyName){
        String name=legacyName.startsWith("forja-touch-v1-")?"touch.json":legacyName.startsWith("forja-pad-v1-")?"pad.json":null;
        return new ExternalControlPrefs147(context,dir==null||name==null?null:new File(dir,name),legacyName);
    }
    private ExternalControlPrefs147(Context c,File f,String legacy){
        context=c.getApplicationContext();file=f;
        if(file==null)return;
        try{
            verify();
            if(file.isFile()||new File(file.getPath()+".bak").isFile())data=read();
            else{
                Map<String,?> previous=c.getSharedPreferences(legacy,Context.MODE_PRIVATE).getAll();
                if(!previous.isEmpty()){
                    Map<String,Object> migrated=new LinkedHashMap<>(previous);
                    if("touch.json".equals(file.getName()))migrated.keySet().removeIf(k->k.startsWith("layout.v1."));
                    write(migrated);data=migrated;
                }
            }
            usable=true;
        }catch(Exception failure){warn();}
    }
    private void verify()throws IOException{
        File dir=file.getParentFile();
        if((dir.exists()&&!dir.isDirectory())||!"Ativos".equals(dir.getName())||!"Controles".equals(dir.getParentFile().getName())||
            !file.getAbsoluteFile().equals(file.getCanonicalFile()))throw new IOException("Pasta de controles inválida");
    }
    private Map<String,Object> read()throws Exception{
        try(InputStream in=new AtomicFile(file).openRead();ByteArrayOutputStream out=new ByteArrayOutputStream()){
            byte[] buf=new byte[8192];int n;while((n=in.read(buf))!=-1){if(out.size()+n>LIMIT)throw new IOException("Controle muito grande");out.write(buf,0,n);}
            JSONObject doc=new JSONObject(new String(out.toByteArray(),StandardCharsets.UTF_8)),values=doc.getJSONObject("values");
            if(doc.getInt("version")!=1||values.length()>4096)throw new IOException("Controle inválido");
            Map<String,Object> result=new LinkedHashMap<>();
            for(Iterator<String> it=values.keys();it.hasNext();){String k=it.next();JSONArray a=values.getJSONArray(k);Object v;
                switch(a.getString(0)){
                    case "s":v=a.getString(1);break;
                    case "b":v=a.getBoolean(1);break;
                    case "i":v=a.getInt(1);break;
                    case "l":v=a.getLong(1);break;
                    case "f":v=(float)a.getDouble(1);break;
                    case "set":JSONArray list=a.getJSONArray(1);Set<String> set=new LinkedHashSet<>();for(int j=0;j<list.length();j++)set.add(list.getString(j));v=set;break;
                    default:throw new IOException("Tipo inválido");
                }
                result.put(k,v);
            }
            // Old touch positions are discarded in memory until the next actual edit.
            if("touch.json".equals(file.getName())&&doc.optInt("layoutGeneration",1)<2)
                result.keySet().removeIf(k->k.startsWith("layout.v1."));
            return result;
        }
    }
    private void write(Map<String,Object> values)throws Exception{
        verify();JSONObject json=new JSONObject();
        if(values.size()>4096)throw new IOException("Controle muito grande");
        for(Map.Entry<String,Object> e:values.entrySet()){
            Object v=e.getValue();String tag=v instanceof String?"s":v instanceof Boolean?"b":v instanceof Integer?"i":v instanceof Long?"l":v instanceof Float?"f":v instanceof Set?"set":null;
            if(tag==null)throw new IOException("Tipo de controle inválido");
            json.put(e.getKey(),new JSONArray().put(tag).put(v instanceof Set?new JSONArray((Set<?>)v):v));
        }
        byte[] bytes=new JSONObject().put("version",1).put("layoutGeneration",2).put("values",json).toString().getBytes(StandardCharsets.UTF_8);
        if(bytes.length>LIMIT)throw new IOException("Controle muito grande");
        File parent=file.getParentFile();
        File controls=parent.getParentFile();
        if(!controls.getParentFile().isDirectory()||(!controls.isDirectory()&&!controls.mkdir()&&!controls.isDirectory())
                ||(!parent.isDirectory()&&!parent.mkdir()&&!parent.isDirectory()))throw new IOException("Pasta de controles indisponível");
        verify();
        AtomicFile atomic=new AtomicFile(file);FileOutputStream out=null;
        try{out=atomic.startWrite();out.write(bytes);atomic.finishWrite(out);out=null;}
        catch(IOException error){if(out!=null)atomic.failWrite(out);throw error;}
        if(!read().equals(values))throw new IOException("Gravação de controle não confirmada");
    }
    private void warn(){new android.os.Handler(android.os.Looper.getMainLooper()).post(()->Toast.makeText(context,"Não foi possível gravar ou ler os controles na .Forja.",Toast.LENGTH_LONG).show());}
    @Override public synchronized Map<String,?> getAll(){return new LinkedHashMap<>(data);}
    @Override public synchronized String getString(String k,String d){Object v=data.get(k);return v instanceof String?(String)v:d;}
    @SuppressWarnings("unchecked") @Override public synchronized Set<String> getStringSet(String k,Set<String> d){Object v=data.get(k);return v instanceof Set?new HashSet<>((Set<String>)v):d;}
    @Override public synchronized int getInt(String k,int d){Object v=data.get(k);return v instanceof Integer?(Integer)v:d;}
    @Override public synchronized long getLong(String k,long d){Object v=data.get(k);return v instanceof Long?(Long)v:d;}
    @Override public synchronized float getFloat(String k,float d){Object v=data.get(k);return v instanceof Float?(Float)v:d;}
    @Override public synchronized boolean getBoolean(String k,boolean d){Object v=data.get(k);return v instanceof Boolean?(Boolean)v:d;}
    @Override public synchronized boolean contains(String k){return data.containsKey(k);}
    @Override public synchronized void registerOnSharedPreferenceChangeListener(OnSharedPreferenceChangeListener l){listeners.add(l);}
    @Override public synchronized void unregisterOnSharedPreferenceChangeListener(OnSharedPreferenceChangeListener l){listeners.remove(l);}
    @Override public Editor edit(){return new Edit();}
    private final class Edit implements Editor{
        final Map<String,Object> changes=new LinkedHashMap<>();boolean clear;
        @Override public Editor putString(String k,String v){changes.put(k,v);return this;}
        @Override public Editor putStringSet(String k,Set<String> v){changes.put(k,v==null?null:new LinkedHashSet<>(v));return this;}
        @Override public Editor putInt(String k,int v){changes.put(k,v);return this;}
        @Override public Editor putLong(String k,long v){changes.put(k,v);return this;}
        @Override public Editor putFloat(String k,float v){changes.put(k,v);return this;}
        @Override public Editor putBoolean(String k,boolean v){changes.put(k,v);return this;}
        @Override public Editor remove(String k){changes.put(k,null);return this;}
        @Override public Editor clear(){clear=true;return this;}
        @Override public boolean commit(){
            synchronized(ExternalControlPrefs147.this){
                if(!usable){warn();return false;}
                try{
                    verify();
                    Map<String,Object> before=file.isFile()?read():new LinkedHashMap<>(data);
                    Map<String,Object> next=clear?new LinkedHashMap<>():new LinkedHashMap<>(before);
                    for(Map.Entry<String,Object> e:changes.entrySet()){if(e.getValue()==null)next.remove(e.getKey());else next.put(e.getKey(),e.getValue());}
                    if(!next.equals(before))write(next);
                    data=next;
                    Set<String> keys=new HashSet<>(before.keySet());keys.addAll(next.keySet());
                    for(String k:keys)if(!Objects.equals(before.get(k),next.get(k)))for(OnSharedPreferenceChangeListener l:new ArrayList<>(listeners))l.onSharedPreferenceChanged(ExternalControlPrefs147.this,k);
                    return true;
                }catch(Exception failure){warn();return false;}
            }
        }
        @Override public void apply(){commit();}
    }
}

package com.mxlfall.forja;

import android.content.Context;
import android.util.AtomicFile;
import org.json.JSONObject;
import org.json.JSONException;
import java.io.*;
import java.nio.channels.FileLock;
import java.nio.charset.StandardCharsets;
import java.util.*;

/** App-private profile library shared by the launcher and engine processes.
 * All operations must be called on a worker thread. Updates take a cross-process
 * file lock and reread the current state before an atomic write. No engine
 * save, translation or existing control preferences are modified.
 */
final class ForjaProfileStore {
    private static final Object MUTEX=new Object();
    private static final int LIMIT=8*1024*1024;
    private static final int MAX_PROFILES=512,MAX_LINKS=10000;
    private final File directory;

    ForjaProfileStore(Context context){
        directory=new File(context.getFilesDir(),"control-profiles");
    }
    static final class Snapshot {
        final Map<String,ForjaProfileRules.Profile> profiles;
        final Map<String,String> links;
        final String universalId;
        final Map<String,String> general;
        final Map<String,Map<String,String>> systems;
        final boolean universalActive;
        Snapshot(State s){
            profiles=Collections.unmodifiableMap(new LinkedHashMap<>(s.profiles));
            links=Collections.unmodifiableMap(new LinkedHashMap<>(s.links));
            universalId=s.universalId;universalActive=s.active;
            general=Collections.unmodifiableMap(new LinkedHashMap<>(s.general));
            Map<String,Map<String,String>> copy=new LinkedHashMap<>();
            for(Map.Entry<String,Map<String,String>> e:s.systems.entrySet())copy.put(e.getKey(),Collections.unmodifiableMap(new LinkedHashMap<>(e.getValue())));
            systems=Collections.unmodifiableMap(copy);
        }
        Map<String,String> inherited(String system,String gameId){
            return ForjaProfileRules.resolve(system,Collections.emptyMap(),general,systems.get(system),
                selected(system,gameId),Collections.emptyMap(),universal(),(target,settings)->settings);
        }
        List<ForjaProfileRules.Profile> list(String system){
            List<ForjaProfileRules.Profile> result=new ArrayList<>();
            for(ForjaProfileRules.Profile p:profiles.values())
                if(system==null?p.universal():!p.universal()&&p.compatible(system))result.add(p);
            return result;
        }
        ForjaProfileRules.Profile selected(String system,String gameId){
            return profiles.get(links.get(linkKey(system,gameId)));
        }
        ForjaProfileRules.UniversalSelection universal(){
            return new ForjaProfileRules.UniversalSelection(profiles.get(universalId),universalActive);
        }
    }
    private static final class State {
        final Map<String,ForjaProfileRules.Profile> profiles=new LinkedHashMap<>();
        final Map<String,String> links=new LinkedHashMap<>();
        String universalId;
        boolean active;
        Map<String,String> general=new LinkedHashMap<>();
        final Map<String,Map<String,String>> systems=new LinkedHashMap<>();
    }
    private interface Work<T>{T apply(State state)throws IOException;}
    private <T>T transaction(boolean write,Work<T> work)throws IOException{
        synchronized(MUTEX){
            if(!directory.isDirectory()&&!directory.mkdirs()&&!directory.isDirectory())
                throw new IOException("Não foi possível criar a biblioteca de perfis.");
            try(RandomAccessFile lock=new RandomAccessFile(new File(directory,"library.lock"),"rw");
                FileLock ignored=lock.getChannel().lock()){
                AtomicFile file=new AtomicFile(new File(directory,"library.json"));
                State state=read(file);
                T result=work.apply(state);
                if(write)save(file,state);
                return result;
            }
        }
    }
    Snapshot snapshot()throws IOException{return transaction(false,Snapshot::new);}
    ForjaProfileRules.Profile create(String name,String system,Map<String,String> settings)throws IOException{
        ForjaProfileRules.Profile p=ForjaProfileRules.Profile.create(name,system,settings);
        return transaction(true,s->{
            if(s.active)throw new IOException("Desative o perfil universal antes de criar um perfil com os controles atuais.");
            add(s,p);return p;
        });
    }
    void setDefaults(String system,Map<String,String> settings)throws IOException{
        if(system!=null&&(system.trim().isEmpty()||system.length()>128||system.indexOf('\n')>=0))throw new IllegalArgumentException("Sistema inválido.");
        Map<String,String> validated=ForjaProfileRules.Profile.create("Padrão",system,settings).settings;
        transaction(true,s->{
            if(system==null)s.general=new LinkedHashMap<>(validated);
            else if(validated.isEmpty())s.systems.remove(system);
            else{
                if(!s.systems.containsKey(system)&&s.systems.size()>=128)throw new IOException("Limite de sistemas atingido.");
                s.systems.put(system,new LinkedHashMap<>(validated));
            }
            return null;
        });
    }
    void updateDefaults(String system,Map<String,String> expected,Map<String,String> captured,boolean clear)throws IOException{
        if(system!=null&&(system.trim().isEmpty()||system.length()>128||system.indexOf('\n')>=0))throw new IllegalArgumentException("Sistema inválido.");
        transaction(true,state->{
            if(!clear&&state.active)throw new IOException("Desative o perfil universal antes de salvar.");
            Map<String,String> current=system==null?state.general:state.systems.get(system);
            Map<String,String> merged=ForjaProfileRules.mergeProfileUpdate(current,expected,captured);
            if(clear)merged=Collections.emptyMap();
            if(system==null)state.general=new LinkedHashMap<>(merged);
            else if(merged.isEmpty())state.systems.remove(system);
            else{
                if(!state.systems.containsKey(system)&&state.systems.size()>=128)throw new IOException("Limite de sistemas atingido.");
                state.systems.put(system,new LinkedHashMap<>(merged));
            }
            return null;
        });
    }
    ForjaProfileRules.Profile updateCaptured(String id,Map<String,String> expected,Map<String,String> captured)throws IOException{
        return transaction(true,state->{
            if(state.active)throw new IOException("Desative o perfil universal antes de salvar.");
            ForjaProfileRules.Profile current=require(state,id);
            ForjaProfileRules.Profile updated=current.edit(ForjaProfileRules.mergeProfileUpdate(current.settings,expected,captured));
            state.profiles.put(id,updated);return updated;
        });
    }
    private static Map<String,String> readSettings(JSONObject json,String system)throws JSONException{
        Map<String,String> result=new LinkedHashMap<>();
        if(json.length()>4096)throw new IllegalArgumentException("Configuração excede limite.");
        Iterator<String> keys=json.keys();
        while(keys.hasNext()){
            String key=keys.next();Object value=json.get(key);
            if(!(value instanceof String))throw new IllegalArgumentException("Valor inválido.");
            result.put(key,(String)value);
        }
        return ForjaProfileRules.Profile.create("Padrão",system,result).settings;
    }
    private static JSONObject writeSettings(Map<String,String> settings)throws JSONException{
        JSONObject out=new JSONObject();
        for(Map.Entry<String,String> e:settings.entrySet())out.put(e.getKey(),e.getValue());
        return out;
    }
    private static void add(State s,ForjaProfileRules.Profile p)throws IOException{
        if(s.profiles.size()>=MAX_PROFILES)throw new IOException("Limite de perfis atingido.");
        s.profiles.put(p.id,p);
    }
    private static ForjaProfileRules.Profile require(State s,String id)throws IOException{
        ForjaProfileRules.Profile p=s.profiles.get(id);
        if(p==null)throw new IOException("Perfil não encontrado.");
        return p;
    }
    /** Independent draft; optimistic concurrency preserves concurrent motor edits. */
    ForjaProfileRules.Profile saveDraft(String id,Map<String,String> expected,Map<String,String> draft)throws IOException{
        return transaction(true,s->{ForjaProfileRules.Profile current=require(s,id);
            if(!current.settings.equals(expected))throw new IOException("O perfil mudou. Abra novamente.");
            ForjaProfileRules.Profile next=current.edit(draft);s.profiles.put(id,next);return next;});
    }
    void saveDefaultsDraft(String system,Map<String,String> expected,Map<String,String> draft)throws IOException{
        Map<String,String> validated=ForjaProfileRules.Profile.create("Padrão",system,draft).settings;
        transaction(true,s->{Map<String,String> current=system==null?s.general:s.systems.get(system);
            if(!Objects.equals(current==null?Collections.emptyMap():current,expected))throw new IOException("As configurações mudaram. Abra novamente.");
            if(system==null)s.general=new LinkedHashMap<>(validated);
            else if(validated.isEmpty())s.systems.remove(system);
            else{if(!s.systems.containsKey(system)&&s.systems.size()>=128)throw new IOException("Limite de sistemas atingido.");s.systems.put(system,new LinkedHashMap<>(validated));}
            return null;});
    }
    ForjaProfileRules.Profile createDraft(String name,String system,Map<String,String> settings)throws IOException{
        ForjaProfileRules.Profile p=ForjaProfileRules.Profile.create(name,system,settings);
        return transaction(true,s->{add(s,p);return p;});
    }
    ForjaProfileRules.Profile rename(String id,String name)throws IOException{
        return transaction(true,s->{ForjaProfileRules.Profile p=require(s,id).rename(name);s.profiles.put(id,p);return p;});
    }
    ForjaProfileRules.Profile edit(String id,Map<String,String> settings)throws IOException{
        return transaction(true,s->{ForjaProfileRules.Profile p=require(s,id).edit(settings);s.profiles.put(id,p);return p;});
    }
    ForjaProfileRules.Profile duplicate(String id,String name)throws IOException{
        return transaction(true,s->{ForjaProfileRules.Profile p=require(s,id).duplicate(name);add(s,p);return p;});
    }
    /** Reject deletion while in use unless caller explicitly confirms detachment. */
    void delete(String id,boolean detach)throws IOException{
        transaction(true,s->{
            require(s,id);
            boolean linked=s.links.containsValue(id)||id.equals(s.universalId);
            if(linked&&!detach)throw new IOException("Perfil em uso. Confirme a remoção dos vínculos.");
            Iterator<Map.Entry<String,String>> it=s.links.entrySet().iterator();
            while(it.hasNext())if(id.equals(it.next().getValue()))it.remove();
            if(id.equals(s.universalId)){s.universalId=null;s.active=false;}
            s.profiles.remove(id);return null;
        });
    }
    /** Create a separate editable profile and link it in a single transaction.
     * A changed link or source profile invalidates the draft; the old profile
     * and game-local settings are never modified. */
    ForjaProfileRules.Profile createLinkedDraft(String system,String gameId,String expectedId,
            Map<String,String> expectedSettings,String name,Map<String,String> values)throws IOException{
        String key=linkKey(system,gameId);
        ForjaProfileRules.Profile p=ForjaProfileRules.Profile.create(name,system,values);
        return transaction(true,s->{
            if(!Objects.equals(s.links.get(key),expectedId))throw new IOException("O vínculo do jogo mudou. Abra novamente.");
            if(expectedId!=null&&!require(s,expectedId).settings.equals(expectedSettings))throw new IOException("O perfil de origem mudou. Abra novamente.");
            if(!s.links.containsKey(key)&&s.links.size()>=MAX_LINKS)throw new IOException("Limite de vínculos atingido.");
            add(s,p);s.links.put(key,p.id);return p;
        });
    }
    void selectDraft(String system,String gameId,String expectedId,String profileId)throws IOException{
        String key=linkKey(system,gameId);
        transaction(true,s->{
            if(!Objects.equals(s.links.get(key),expectedId))throw new IOException("O vínculo do jogo mudou. Abra novamente.");
            if(profileId==null){s.links.remove(key);return null;}
            ForjaProfileRules.Profile p=require(s,profileId);
            if(p.universal()||!p.compatible(system))throw new IOException("Perfil incompatível com este sistema.");
            if(!s.links.containsKey(key)&&s.links.size()>=MAX_LINKS)throw new IOException("Limite de vínculos atingido.");
            s.links.put(key,profileId);return null;
        });
    }
    void select(String system,String gameId,String profileId)throws IOException{
        String key=linkKey(system,gameId);
        transaction(true,s->{
            if(profileId==null){s.links.remove(key);return null;}
            ForjaProfileRules.Profile p=require(s,profileId);
            if(p.universal()||!p.compatible(system))throw new IOException("Perfil incompatível com este sistema.");
            if(!s.links.containsKey(key)&&s.links.size()>=MAX_LINKS)throw new IOException("Limite de vínculos atingido.");
            s.links.put(key,profileId);return null;
        });
    }
    void selectUniversal(String profileId)throws IOException{
        transaction(true,s->{
            if(profileId!=null&&!require(s,profileId).universal())throw new IOException("Perfil não universal.");
            s.universalId=profileId;if(profileId==null)s.active=false;return null;
        });
    }
    void setUniversalActive(boolean enabled)throws IOException{
        transaction(true,s->{
            if(enabled&&(s.universalId==null||!require(s,s.universalId).universal()))
                throw new IOException("Selecione um perfil universal primeiro.");
            s.active=enabled;return null;
        });
    }
    private static String linkKey(String system,String game){
        if(system==null||system.isEmpty()||system.length()>128||system.indexOf('\n')>=0||
            game==null||game.isEmpty()||game.length()>1024||game.indexOf('\n')>=0)
            throw new IllegalArgumentException("Invalid game identity");
        return system+"\n"+game;
    }
    private static State read(AtomicFile file)throws IOException{
        byte[] bytes;
        try(InputStream in=file.openRead();ByteArrayOutputStream out=new ByteArrayOutputStream()){
            byte[] buffer=new byte[8192];int n;
            while((n=in.read(buffer))!=-1){
                if(out.size()+n>LIMIT)throw new IOException("Biblioteca de perfis excede o limite.");
                out.write(buffer,0,n);
            }
            bytes=out.toByteArray();
        }catch(FileNotFoundException e){
            if(file.getBaseFile().exists()||new File(file.getBaseFile().getPath()+".bak").exists())throw e;
            return new State();
        }
        try{
            JSONObject root=new JSONObject(new String(bytes,StandardCharsets.UTF_8));
            if(root.getInt("version")!=1)throw new IOException("Versão de perfis incompatível.");
            State s=new State();
            JSONObject profiles=root.getJSONObject("profiles");
            JSONObject links=root.getJSONObject("links");
            if(root.has("general"))s.general=new LinkedHashMap<>(readSettings(root.getJSONObject("general"),null));
            if(root.has("systems")){
                JSONObject systems=root.getJSONObject("systems");
                if(systems.length()>128)throw new IOException("Limite de sistemas excedido.");
                Iterator<String> names=systems.keys();
                while(names.hasNext()){
                    String system=names.next();
                    if(system.indexOf('\n')>=0)throw new IOException("Sistema inválido.");
                    s.systems.put(system,readSettings(systems.getJSONObject(system),system));
                }
            }
            if(profiles.length()>MAX_PROFILES||links.length()>MAX_LINKS)throw new IOException("Biblioteca excede os limites.");
            Iterator<String> ids=profiles.keys();
            while(ids.hasNext()){
                String id=ids.next();JSONObject item=profiles.getJSONObject(id),values=item.getJSONObject("settings");
                Map<String,String> settings=new LinkedHashMap<>();
                Iterator<String> keys=values.keys();
                while(keys.hasNext()){String k=keys.next();settings.put(k,values.getString(k));}
                ForjaProfileRules.Profile p=new ForjaProfileRules.Profile(id,item.getString("name"),item.isNull("system")?null:item.getString("system"),settings);
                if(!p.id.equals(id))throw new IOException("ID inválido.");
                s.profiles.put(id,p);
            }
            Iterator<String> keys=links.keys();
            while(keys.hasNext()){
                String k=keys.next(),id=links.getString(k);int sep=k.indexOf('\n');
                ForjaProfileRules.Profile p=s.profiles.get(id);
                if(sep<=0||!k.equals(linkKey(k.substring(0,sep),k.substring(sep+1)))||p==null||p.universal()||!p.compatible(k.substring(0,sep)))
                    throw new IOException("Vínculo incompatível.");
                s.links.put(k,id);
            }
            s.universalId=root.isNull("universalId")?null:root.getString("universalId");
            s.active=root.getBoolean("universalActive");
            if(s.universalId!=null&&(s.profiles.get(s.universalId)==null||!s.profiles.get(s.universalId).universal()))
                throw new IOException("Perfil universal inválido.");
            if(s.active&&s.universalId==null)throw new IOException("Perfil universal ativo ausente.");
            return s;
        }catch(JSONException|IllegalArgumentException e){throw new IOException("Biblioteca de perfis inválida; arquivo preservado.",e);}
    }
    private static void save(AtomicFile file,State s)throws IOException{
        byte[] bytes;
        try{
            JSONObject root=new JSONObject(),profiles=new JSONObject(),links=new JSONObject();
            root.put("version",1);root.put("profiles",profiles);root.put("links",links);
            root.put("general",writeSettings(s.general));
            JSONObject systems=new JSONObject();
            for(Map.Entry<String,Map<String,String>> e:s.systems.entrySet())systems.put(e.getKey(),writeSettings(e.getValue()));
            root.put("systems",systems);
            root.put("universalId",s.universalId==null?JSONObject.NULL:s.universalId);
            root.put("universalActive",s.active);
            for(ForjaProfileRules.Profile p:s.profiles.values()){
                JSONObject item=new JSONObject(),settings=new JSONObject();
                item.put("name",p.name);item.put("system",p.system==null?JSONObject.NULL:p.system);
                for(Map.Entry<String,String> e:p.settings.entrySet())settings.put(e.getKey(),e.getValue());
                item.put("settings",settings);profiles.put(p.id,item);
            }
            for(Map.Entry<String,String> e:s.links.entrySet())links.put(e.getKey(),e.getValue());
            bytes=root.toString().getBytes(StandardCharsets.UTF_8);
            if(bytes.length>LIMIT)throw new IOException("Biblioteca de perfis excede o limite.");
        }catch(JSONException e){throw new IOException(e);}
        FileOutputStream out=file.startWrite();
        try{out.write(bytes);out.getFD().sync();file.finishWrite(out);}
        catch(IOException|RuntimeException e){file.failWrite(out);throw e;}
    }
}

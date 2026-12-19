package com.mxlfall.forjaemulador;

import android.app.Activity;
import android.content.Context;
import android.content.SharedPreferences;
import android.net.Uri;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import org.json.*;

/**
 * Durable native half of changing the existing root's visibility.
 * Prepare is read-only until the WebView accepts its matching library plan.
 * Once the root moved, recovery only rolls forward, never merges directories.
 */
final class RootMigrationTransaction109 {
    private static final int MAGIC=0x46524D32,MAX=4*1024*1024;
    /** Isolate the Android document-provider boundary for disposable fixtures. */
    interface Backend {
        boolean writable(Uri parent);
        RootMigration109.Recovery rename(File parent,RootMigrationJournal109 journal,File journalFile)throws Exception;
        void confirm(Uri parent,RootMigration109.Plan plan)throws Exception;
    }
    private final Context context;
    private final SharedPreferences mainPreferences;
    private final File files,journalFile;
    private final Backend backend;
    RootMigrationTransaction109(Activity activity)throws IOException{
        this(activity,activity.getPreferences(0),new Backend(){
            public boolean writable(Uri parent){return RootMigrationAndroid109.writable(activity.getContentResolver(),parent);}
            public RootMigration109.Recovery rename(File parent,RootMigrationJournal109 journal,File file)throws Exception{
                return RootMigrationAndroid109.rename(activity,Uri.parse(journal.nextTree),parent,journal,file);
            }
            public void confirm(Uri parent,RootMigration109.Plan plan)throws Exception{RootMigrationAndroid109.confirmRenamed(activity,parent,plan);}
        });
    }
    RootMigrationTransaction109(Context context,SharedPreferences mainPreferences,Backend backend)throws IOException{
        this.context=context;this.mainPreferences=mainPreferences;this.backend=Objects.requireNonNull(backend);files=context.getFilesDir().getCanonicalFile();
        journalFile=new File(files,"root-migration109");
    }
    File journalFile(){return journalFile;}
    private static final class Payload {
        JSONArray rows,controls,moves;
        JSONObject bindings;
        final List<RootMigrationFile109> edits=new ArrayList<>();
        byte[] encode()throws Exception{
            ByteArrayOutputStream raw=new ByteArrayOutputStream();
            try(DataOutputStream out=new DataOutputStream(raw)){
                out.writeInt(MAGIC);
                string(out,rows.toString());string(out,controls.toString());string(out,moves.toString());string(out,bindings.toString());
                out.writeInt(edits.size());
                for(RootMigrationFile109 edit:edits){
                    edit.writePlan(out);
                    if(raw.size()>MAX)throw new IOException("Biblioteca acima do limite da migração");
                }
            }
            if(raw.size()>MAX)throw new IOException("Biblioteca acima do limite da migração");
            return raw.toByteArray();
        }
        static Payload decode(byte[] bytes)throws Exception{
            if(bytes.length>MAX)throw new IOException("Registro de migração muito grande");
            try(DataInputStream in=new DataInputStream(new ByteArrayInputStream(bytes))){
                if(in.readInt()!=MAGIC)throw new IOException("Registro de migração desconhecido");
                Payload p=new Payload();
                p.rows=new JSONArray(string(in));p.controls=new JSONArray(string(in));p.moves=new JSONArray(string(in));p.bindings=new JSONObject(string(in));
                int n=in.readInt();if(n<0||n>8192)throw new IOException("Registro de migração inválido");
                for(int i=0;i<n;i++)p.edits.add(RootMigrationFile109.readPlan(in));
                if(in.read()!=-1)throw new IOException("Registro de migração incompleto");
                return p;
            }
        }
        private static void string(DataOutputStream out,String value)throws IOException{
            byte[] data=value.getBytes(StandardCharsets.UTF_8);if(data.length>MAX)throw new IOException("Registro muito grande");
            out.writeInt(data.length);out.write(data);
        }
        private static String string(DataInputStream in)throws IOException{
            int n=in.readInt();if(n<0||n>MAX||n>in.available())throw new IOException("Registro inválido");
            byte[] data=new byte[n];in.readFully(data);return new String(data,StandardCharsets.UTF_8);
        }
    }
    private static void map(Map<String,String> mapping,String old,String next)throws IOException{
        String existing=mapping.putIfAbsent(old,next);
        if(existing!=null&&!existing.equals(next))throw new IOException("Identidade não é única");
    }
    private static void unique(Map<String,String> mapping)throws IOException{
        if(new HashSet<>(mapping.values()).size()!=mapping.size())throw new IOException("Identidade de destino não é única");
        for(String dest:mapping.values())if(mapping.containsKey(dest))throw new IOException("Identidades sobrepostas");
    }
    private RootMigrationFile109 profiles(Map<String,String> mapping)throws Exception{
        File folder=new File(files,"control-profiles"),file=new File(folder,"library.json");
        if(mapping.isEmpty()||!folder.exists())return null;
        if(!folder.isDirectory()||!folder.getCanonicalFile().equals(folder.getAbsoluteFile()))throw new IOException("Diretório de perfis inválido");
        try(RandomAccessFile lock=new RandomAccessFile(new File(folder,"library.lock"),"rw");
            java.nio.channels.FileLock held=lock.getChannel().lock()){
            if(new File(folder,"library.json.bak").exists()||new File(folder,"library.json.new").exists())throw new IOException("Biblioteca de perfis não finalizada");
            if(!file.exists())return null;
            if(!file.isFile()||Files.isSymbolicLink(file.toPath())||file.length()>RootMigrationFile109.LIMIT)throw new IOException("Biblioteca de perfis inválida");
            byte[] before=Files.readAllBytes(file.toPath());
            JSONObject library=new JSONObject(new String(before,StandardCharsets.UTF_8)),links=library.getJSONObject("links");
            Map<String,String> existing=new LinkedHashMap<>(),expected=new LinkedHashMap<>();
            for(Iterator<String> it=links.keys();it.hasNext();){String k=it.next();existing.put(k,links.getString(k));}
            for(String k:mapping.keySet()){
                if(existing.containsKey(mapping.get(k)))throw new IOException("Perfil de destino já vinculado");
                expected.put(k,existing.get(k));
            }
            Map<String,String> next=RootMigrationPreferences109.links(existing,mapping,expected);
            if(existing.equals(next))return null;
            library.put("links",new JSONObject(next));
            return RootMigrationFile109.prepare(files,"control-profiles/library.json","control-profiles/library.json",before,library.toString().getBytes(StandardCharsets.UTF_8));
        }
    }
    RootMigrationJournal109 plan(RootMigration109.Plan plan,Uri previous,Uri parent,JSONArray rows)throws Exception{
        if(journalFile.exists()||!backend.writable(parent))throw new IOException("Migração já em andamento ou sem autorização");
        RootMigrationAndroid109.checkParent(parent,plan);
        Payload p=new Payload();p.rows=rows;p.controls=new JSONArray();p.moves=new JSONArray();
        Map<String,String> dirs=new LinkedHashMap<>(),scopes=new LinkedHashMap<>(),links=new LinkedHashMap<>();
        for(int i=0;i<rows.length();i++){
            JSONObject r=rows.getJSONObject(i);
            String system=r.getString("system"),old=r.getString("oldUri"),next=r.getString("uri"),oldId=r.getString("from"),nextId=r.getString("to");
            Map<String,String> a=RootMigration109.privateRoots(system,old),b=RootMigration109.privateRoots(system,next);
            for(String k:a.keySet())map(dirs,a.get(k),b.get(k));
            List<String> c=RootMigration109.controlScopes(system,old,oldId),d=RootMigration109.controlScopes(system,next,nextId);
            for(int j=0;j<c.size();j++)map(scopes,c.get(j),d.get(j));
            a=RootMigration109.profileLinks(system,old,oldId);b=RootMigration109.profileLinks(system,next,nextId);
            for(String k:a.keySet())map(links,a.get(k),b.get(k));
        }
        unique(dirs);unique(scopes);unique(links);
        String probe=UUID.randomUUID().toString();
        for(Map.Entry<String,String> entry:dirs.entrySet()){
            RootMigrationData109 move=new RootMigrationData109(entry.getKey(),entry.getValue(),probe);
            if(move.required(files))p.moves.put(new JSONArray().put(entry.getKey()).put(entry.getValue()));
        }
        for(Map.Entry<String,String> entry:scopes.entrySet())for(String prefix:new String[]{"forja-touch-v1-","forja-pad-v1-"}){
            JSONObject preferences=RootMigrationPrefsAndroid109.prepareControl(context,prefix+entry.getKey(),prefix+entry.getValue());
            if(preferences.getJSONObject("values").length()>0)p.controls.put(preferences);
        }
        p.bindings=RootMigrationPrefsAndroid109.prepareBindings(mainPreferences,rows,plan,previous.toString(),parent.toString());
        p.edits.addAll(new RootMigrationMetadata109(rows,plan,previous,parent).prepare(files));
        RootMigrationFile109 profiles=profiles(links);if(profiles!=null)p.edits.add(profiles);
        return RootMigrationJournal109.create(plan,previous.toString(),parent.toString(),p.encode());
    }
    static JSONArray rows(RootMigrationJournal109 journal)throws Exception{return Payload.decode(journal.payload).rows;}
    private List<RootMigrationData109> moves(Payload p,RootMigrationJournal109 journal)throws Exception{
        List<RootMigrationData109> result=new ArrayList<>();
        for(int i=0;i<p.moves.length();i++){
            JSONArray pair=p.moves.getJSONArray(i);
            result.add(new RootMigrationData109(pair.getString(0),pair.getString(1),journal.token));
        }
        return result;
    }
    /** Prepare markers only after the durable root intent exists. */
    RootMigrationJournal109 execute(File parent,RootMigrationJournal109 journal)throws Exception{
        Payload p=Payload.decode(journal.payload);
        journal.prepare(parent,journalFile);
        for(RootMigrationData109 move:moves(p,journal))if(!move.prepare(files))throw new IOException("Dados privados desapareceram");
        RootMigration109.Recovery result=backend.rename(parent,journal,journalFile);
        if(result==RootMigration109.Recovery.BLOCK)throw new IOException("Estado da pasta não confirmado");
        return recover(parent,journal);
    }
    /** Null means no physical rename happened and the operation is cancelled. */
    RootMigrationJournal109 recover(File parent,RootMigrationJournal109 journal)throws Exception{
        RootMigration109.Recovery state=journal.inspect(parent);
        if(state==RootMigration109.Recovery.BLOCK)throw new IOException("Pasta de origem/destino em conflito");
        Payload p=Payload.decode(journal.payload);
        if(state==RootMigration109.Recovery.CANCEL_BEFORE_RENAME){
            for(RootMigrationData109 move:moves(p,journal))move.cancelIfPrepared(files);
            journal.cancel(parent,journalFile);
            return null;
        }
        backend.confirm(Uri.parse(journal.nextTree),journal.plan);
        if(journal.published)return journal;
        for(RootMigrationData109 move:moves(p,journal))move.move(files);
        for(int i=0;i<p.controls.length();i++)RootMigrationPrefsAndroid109.applyControl(context,p.controls.getJSONObject(i));
        for(RootMigrationFile109 edit:p.edits){
            if(edit.source.equals("control-profiles/library.json")){
                try(RandomAccessFile lock=new RandomAccessFile(new File(files,"control-profiles/library.lock"),"rw");
                    java.nio.channels.FileLock held=lock.getChannel().lock()){edit.apply(files);}
            }else edit.apply(files);
        }
        RootMigrationPrefsAndroid109.applyBindings(mainPreferences,p.bindings);
        return journal.publish(parent,journalFile);
    }
    void acknowledge(File parent,RootMigrationJournal109 journal)throws Exception{
        if(!journal.published||journal.inspect(parent)!=RootMigration109.Recovery.FINISH_RENAME)throw new IOException("Migração não confirmada");
        Payload p=Payload.decode(journal.payload);
        for(RootMigrationData109 move:moves(p,journal))move.finish(files);
        journal.acknowledge(parent,journalFile);
    }
}

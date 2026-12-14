package com.mxlfall.forjaemulador;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import org.json.*;

/** Additive workspace. The engines still read only patch.json and enabled. */
final class ForjaTranslationStudio {
    static final String MISSING="missing", ORIGINAL="original", MANUAL="manual", REVIEW="review";
    static final int MAX=ForjaTranslations.MAX_TOTAL;
    interface Translate { String translate(String text)throws Exception; }
    interface Progress { boolean stopped(); void update(int done,int total,int failed); }
    private static File draftFile(File dir)throws IOException{return ForjaTranslations.file(dir,"studio-draft.json");}
    private static File history(File dir)throws IOException{return TranslationFiles.dir(dir,"Historico");}
    static boolean hasDraft(File dir)throws IOException{return draftFile(dir).isFile();}
    static void discard(File dir)throws IOException{File f=draftFile(dir);if(f.exists()&&!f.delete())throw new IOException("Não foi possível apagar o rascunho.");}
    private static String revision(JSONObject patch)throws Exception{
        ArrayList<String> keys=new ArrayList<>();Iterator<String> it=patch.keys();while(it.hasNext())keys.add(it.next());Collections.sort(keys);
        StringBuilder b=new StringBuilder();for(String k:keys){b.append(ForjaTranslations.digest(k)).append(':').append(ForjaTranslations.digest(patch.getString(k))).append('\n');}
        return ForjaTranslations.digest(b.toString());
    }
    static void boundedWrite(File f,JSONObject value,int max)throws Exception{
        String text=value.toString();if(text.getBytes(StandardCharsets.UTF_8).length>max)throw new IOException("Limite técnico de armazenamento atingido; aplique ou exporte os textos em etapas.");
        TranslationFiles.write(f,text);
    }
    static void backup(File dir,JSONObject previous,boolean enabled)throws Exception{
        File folder=history(dir);
        JSONObject value=new JSONObject().put("format","forja-history-1").put("time",System.currentTimeMillis())
            .put("enabled",enabled).put("patch",previous);
        boundedWrite(ForjaTranslations.file(folder,"backup-"+System.currentTimeMillis()+"-"+UUID.randomUUID()+".json"),value,MAX+1024);
    }
    static void commitPatch(File dir,JSONObject previous,JSONObject next,boolean previousEnabled,boolean nextEnabled)throws Exception{
        String value=next.toString();
        if(value.getBytes(StandardCharsets.UTF_8).length>MAX)throw new IOException("Tradução excede limite técnico.");
        // Snapshot is required before touching the active patch. Activation is
        // a separate file; rollback on a reported failure to write that marker.
        backup(dir,previous,previousEnabled);
        TranslationFiles.write(ForjaTranslations.file(dir,"patch.json"),value);
        try{ForjaTranslations.enable(dir,nextEnabled);}
        catch(IOException activation){
            try{
                TranslationFiles.write(ForjaTranslations.file(dir,"patch.json"),previous.toString());
                ForjaTranslations.enable(dir,previousEnabled);
            }catch(IOException rollback){
                activation.addSuppressed(rollback);
                throw new IOException("Não foi possível ativar nem restaurar automaticamente. O backup anterior está no Histórico.",activation);
            }
            throw new IOException("Ativação falhou; tradução anterior restaurada.",activation);
        }
    }
    static File[] backups(File dir)throws Exception{
        File[] files=history(dir).listFiles(f->f.isFile()&&f.getName().matches("backup-[0-9]+-[0-9a-f-]{36}\\.json"));
        if(files==null)throw new IOException("Histórico indisponível.");
        Arrays.sort(files,(a,b)->b.getName().compareTo(a.getName()));return files;
    }
    private static void validate(JSONObject value,boolean rpg)throws Exception{
        Iterator<String> keys=value.keys();while(keys.hasNext()){
            String source=keys.next();Object target=value.get(source);
            if(!(target instanceof String)||!ForjaTranslations.safeText(source,(String)target,rpg))throw new IOException("Texto ou marcador inválido.");
        }
    }
    static void restore(File dir,String name,boolean rpg)throws Exception{
        if(!name.matches("backup-[0-9]+-[0-9a-f-]{36}\\.json"))throw new IOException("Backup inválido.");
        JSONObject b=new JSONObject(TranslationFiles.read(ForjaTranslations.file(history(dir),name),MAX+1024));
        if(!"forja-history-1".equals(b.getString("format")))throw new IOException("Formato de backup inválido.");
        JSONObject patch=b.getJSONObject("patch");validate(patch,rpg);
        commitPatch(dir,ForjaTranslations.patch(dir),patch,ForjaTranslations.enabled(dir),b.getBoolean("enabled"));
        // Do not delete an existing draft: it will be marked stale if the base changed.
    }
    static final class Draft {
        final File dir;final boolean rpg;final LinkedHashMap<String,String> catalog;final JSONObject base,data,updates;
        final String mode,language;final List<String> rows=new ArrayList<>();
        Draft(File dir,boolean rpg,String mode,String language)throws Exception{
            this.dir=dir;this.rpg=rpg;catalog=ForjaTranslations.catalog(dir);base=ForjaTranslations.patch(dir);
            String manifest=ForjaTranslations.manifestId(catalog),rev=revision(base);
            if(hasDraft(dir)){
                data=new JSONObject(TranslationFiles.read(draftFile(dir),MAX));
                if(!"forja-studio-1".equals(data.getString("format"))||!manifest.equals(data.getString("catalog"))||!rev.equals(data.getString("base")))
                    throw new IOException("Rascunho de uma tradução anterior. Descarte-o antes de iniciar outro; nenhuma tradução aplicada foi alterada.");
                if(mode!=null&&(!mode.equals(data.getString("mode"))||!language.equals(data.getString("language"))))
                    throw new IOException("Já existe um rascunho. Aplique, retome ou descarte antes de iniciar outro.");
            }else{
                if(mode==null)throw new IOException("Não há rascunho.");
                if(!Arrays.asList(MISSING,ORIGINAL,MANUAL).contains(mode))throw new IOException("Modo inválido.");
                data=new JSONObject().put("format","forja-studio-1").put("catalog",manifest).put("base",rev).put("mode",mode)
                    .put("language",language).put("cursor",0).put("failed",0).put("updates",new JSONObject());
            }
            this.mode=data.getString("mode");this.language=data.getString("language");updates=data.getJSONObject("updates");
            if(!Arrays.asList(MISSING,ORIGINAL,MANUAL).contains(this.mode))throw new IOException("Modo inválido.");
            ArrayList<String> ids=new ArrayList<>(catalog.keySet());Collections.sort(ids);
            for(String id:ids){String source=catalog.get(id);if(!MISSING.equals(this.mode)||base.optString(source,"").isEmpty())rows.add(source);}
            if(cursor()<0||cursor()>rows.size()||failed()<0||failed()>cursor())throw new IOException("Progresso inválido.");
            Iterator<String> keys=updates.keys();while(keys.hasNext()){String source=keys.next();if(!source.equals(catalog.get(ForjaTranslations.digest(source))))throw new IOException("Rascunho fora do catálogo.");}
            validate(updates,rpg);
        }
        int cursor(){return data.optInt("cursor",0);}
        int failed(){return data.optInt("failed",0);}
        String current(String source){return updates.optString(source,base.optString(source,""));}
        void save()throws Exception{boundedWrite(draftFile(dir),data,MAX);}
        void edit(String source,String target)throws Exception{
            if(!source.equals(catalog.get(ForjaTranslations.digest(source)))||!ForjaTranslations.safeText(source,target,rpg))throw new IOException("Preserve os marcadores e não deixe o texto vazio.");
            updates.put(source,target);save();
        }
        void skipCurrent()throws Exception{
            if(MANUAL.equals(mode)||cursor()>=rows.size())throw new IOException("Não há texto pendente.");
            data.put("cursor",cursor()+1);data.put("failed",failed()+1);save();
        }
        void run(Translate translator,Progress progress)throws Exception{
            if(MANUAL.equals(mode))throw new IOException("Rascunho manual.");
            save();
            long checkpoint=System.nanoTime();
            try{
                for(int i=cursor();i<rows.size();i++){
                    if(progress.stopped())break;
                    String source=rows.get(i);
                    if(!updates.has(source)){
                        try{
                            String target=ForjaTranslations.translateProtected(source,rpg,translator);
                            if(!ForjaTranslations.safeText(source,target,rpg))throw new IOException("Marcador alterado");
                            updates.put(source,target);
                        }catch(Exception e){
                            // Backend failures stop the batch rather than marking thousands of texts complete.
                            // The cursor remains at this row; valid earlier results are checkpointed.
                            if(e instanceof InterruptedException)Thread.currentThread().interrupt();
                            throw new IOException("Tradução interrompida no texto "+(i+1)+". Retome após verificar o modelo ou edite o texto manualmente.",e);
                        }
                    }
                    data.put("cursor",i+1);
                    if((i+1)%100==0||System.nanoTime()-checkpoint>=15000000000L){save();checkpoint=System.nanoTime();}
                    progress.update(i+1,rows.size(),failed());
                }
            }finally{save();}
        }
        int apply()throws Exception{
            if(!data.getString("catalog").equals(ForjaTranslations.manifestId(ForjaTranslations.catalog(dir)))||
               !data.getString("base").equals(revision(ForjaTranslations.patch(dir))))throw new IOException("A tradução aplicada mudou; rascunho não aplicado.");
            if(updates.length()==0)throw new IOException("Nenhum texto pronto.");
            validate(updates,rpg);JSONObject merged=new JSONObject(base.toString());
            Iterator<String> keys=updates.keys();while(keys.hasNext()){String k=keys.next();merged.put(k,updates.getString(k));}
            commitPatch(dir,base,merged,ForjaTranslations.enabled(dir),true);
            int count=updates.length();discard(dir);return count;
        }
    }
}

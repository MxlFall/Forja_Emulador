package com.mxlfall.forjaemulador;

import com.google.android.gms.tasks.Tasks;
import com.google.mlkit.common.model.DownloadConditions;
import com.google.mlkit.common.model.RemoteModelManager;
import com.google.mlkit.nl.translate.TranslateLanguage;
import com.google.mlkit.nl.translate.TranslateRemoteModel;
import com.google.mlkit.nl.translate.Translation;
import com.google.mlkit.nl.translate.Translator;
import com.google.mlkit.nl.translate.TranslatorOptions;
import java.io.IOException;
import java.util.*;
import java.util.concurrent.TimeUnit;

/** Optional provider. No cloud translation API or model bundled in the APK. */
final class ForjaOfflineModels {
    static final String TARGET=TranslateLanguage.PORTUGUESE;
    static String[] languages(){
        ArrayList<String> codes=new ArrayList<>(TranslateLanguage.getAllLanguages());
        codes.remove(TARGET);Collections.sort(codes,(a,b)->name(a).compareTo(name(b)));return codes.toArray(new String[0]);
    }
    static String name(String code){return new Locale(code).getDisplayLanguage(new Locale("pt","BR"))+" ("+code+")";}
    static TranslateRemoteModel model(String code){return new TranslateRemoteModel.Builder(code).build();}
    static boolean installed(String code)throws Exception{
        return Tasks.await(RemoteModelManager.getInstance().isModelDownloaded(model(code)),20,TimeUnit.SECONDS);
    }
    static boolean ready(String source)throws Exception{
        // English is the internal pivot; ML Kit does not need a downloadable English model.
        return installed(TARGET)&&(TranslateLanguage.ENGLISH.equals(source)||installed(source));
    }
    static Translator open(String source){
        if(!Arrays.asList(languages()).contains(source))throw new IllegalArgumentException("Idioma não suportado.");
        return Translation.getClient(new TranslatorOptions.Builder().setSourceLanguage(source).setTargetLanguage(TARGET).build());
    }
    static void download(String source,boolean wifi)throws Exception{
        DownloadConditions.Builder b=new DownloadConditions.Builder();if(wifi)b.requireWifi();
        Translator t=open(source);try{Tasks.await(t.downloadModelIfNeeded(b.build()),10,TimeUnit.MINUTES);}finally{t.close();}
    }
    static Set<String> downloaded()throws Exception{
        Set<TranslateRemoteModel> models=Tasks.await(RemoteModelManager.getInstance().getDownloadedModels(TranslateRemoteModel.class),30,TimeUnit.SECONDS);
        TreeSet<String> codes=new TreeSet<>();for(TranslateRemoteModel m:models)codes.add(m.getLanguage());return codes;
    }
    static void remove(String code)throws Exception{
        Tasks.await(RemoteModelManager.getInstance().deleteDownloadedModel(model(code)),30,TimeUnit.SECONDS);
    }
    static String translate(Translator t,String text)throws Exception{return Tasks.await(t.translate(text),45,TimeUnit.SECONDS);}
}

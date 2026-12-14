package com.mxlfall.forja;

import android.content.Context;
import android.content.Intent;
import java.io.*;
import java.nio.charset.StandardCharsets;
import org.json.JSONObject;

/** Only compiled on the beta1 laboratory branch. No exported real-game activity. */
public final class RpgLabLaunch {
    private RpgLabLaunch(){}
    public static Intent intent(Context c,String name,String uri,boolean fixture){
        Intent i=new Intent();
        i.setClassName(c,"com.hatkid.mkxpz.MainActivity");
        i.putExtra("forja_rgss_uri",uri);
        i.putExtra("forja_rgss_title",name);
        i.putExtra("forja_direct_fixture",fixture);
        return i;
    }
    private static String rubyPath(File file)throws IOException{
        byte[] bytes=file.getCanonicalPath().getBytes(StandardCharsets.UTF_8);
        StringBuilder hex=new StringBuilder(bytes.length*2);
        for(byte b:bytes){int v=b&255;hex.append("0123456789abcdef".charAt(v>>>4)).append("0123456789abcdef".charAt(v&15));}
        return "[\""+hex+"\"].pack(\"H*\").force_encoding(\"UTF-8\")";
    }
    public static JSONObject prepare(Context c,Intent i)throws Exception{
        String source=i.getStringExtra("forja_rgss_uri"),title=i.getStringExtra("forja_rgss_title");
        if(source==null||title==null||title.trim().isEmpty())throw new IOException("Selecione um jogo local.");
        Game g=new Game(title,"RPG Maker",source);
        File original=RenPyGames.resolveExternalFolder(c,source).getCanonicalFile();
        int rgss=RpgLaunchPlan.generation(PcGameValidator.rpg(original));
        if(rgss==0)throw new IOException("Somente XP, VX e VX Ace são aceitos por este laboratório.");
        boolean fixture=i.getBooleanExtra("forja_direct_fixture",false);
        boolean extractOnly=i.getBooleanExtra("forja_extract_only",false)&&!fixture;
        if(fixture){
            if(!c.getPackageName().endsWith(".lab"))throw new IOException("Modo de teste indisponível.");
            File expected=new File(android.os.Environment.getExternalStorageDirectory(),"Documents/Forja-Lab-fixtures").getCanonicalFile();
            if(!original.getPath().startsWith(expected.getPath()+File.separator))throw new IOException("Pasta de teste inválida.");
        }
        File home=GameData.ensure(c,g).getCanonicalFile();
        File saves=ForjaFolders.dir(home,"Saves").getCanonicalFile();
        File slots=ForjaFolders.dir(home,"Slots").getCanonicalFile();
        if(original.equals(home)||home.getPath().startsWith(original.getPath()+File.separator)||original.getPath().startsWith(home.getPath()+File.separator))
            throw new IOException("Os dados precisam ficar separados da pasta do jogo.");
        String recovery=i.getStringExtra("forja_rgss_recovery");
        if(recovery!=null){
            if(fixture)throw new IOException("Recuperação indisponível no fixture.");
            saves=RpgClassicSlots.recoveryFolder(slots,rgss,recovery);
            if(!saves.getPath().startsWith(slots.getPath()+File.separator))throw new IOException("Recuperação fora dos dados.");
        }
        // Generate launcher-only files in private cache; never modify Game.ini/mkxp.json.
        File session=new File(c.getCacheDir(),"rgss-session-"+java.util.UUID.randomUUID());
        if(!session.mkdirs())throw new IOException("Não foi possível preparar a sessão.");
        if(extractOnly){saves=ForjaFolders.dir(session,"Saves");slots=ForjaFolders.dir(session,"Slots");}
        File preload=new File(session,"forja-save-router.rb");
        try(InputStream in=c.getAssets().open("forja-rpg-save-router.rb");OutputStream out=new FileOutputStream(preload)){
            byte[] buffer=new byte[8192];int n;
            while((n=in.read(buffer))!=-1)out.write(buffer,0,n);
            String install="\nForjaRpgSaves.install("+rubyPath(original)+", "+rubyPath(saves)+", "+rgss+")\n";
            out.write(install.getBytes(StandardCharsets.UTF_8));
            if(!extractOnly&&!fixture){
                String mask="\nif defined?(ForjaRgssDialogueMask); ForjaRgssDialogueMask.install(Graphics, "+rubyPath(new File(session,"hide-dialogue.flag"))+"); end\n";
                out.write(mask.getBytes(StandardCharsets.UTF_8));
            }
            // The translation implementation is trusted bundled code, not
            // a script from an imported ZIP. Runtime patch is data only.
            {
                File dir=ForjaFolders.dir(ForjaFolders.dir(home,"Confs"),"Traducao");
                File raw=ForjaTranslations.file(dir,"rgss-catalog.hex");
                File patch=new File(session,"translation.hex");
                boolean extracting=fixture||extractOnly||ForjaTranslations.file(dir,"extract-request").isFile();
                if(fixture){
                    GameData.write(ForjaTranslations.file(dir,"patch.json"),new JSONObject().put("Potion","Poção").toString());
                    ForjaTranslations.writeClassicPatch(dir,patch);
                }else if(!extractOnly&&ForjaTranslations.enabled(dir))ForjaTranslations.writeClassicPatch(dir,patch);
                String config="\nForjaRpgTranslations.install("+rgss+", "+rubyPath(patch)+", "+rubyPath(raw)+", "+extracting+", "+extractOnly+")\n";
                out.write(config.getBytes(StandardCharsets.UTF_8));
                // Extraction is an explicit one-launch request, never a normal startup scan.
                if(extracting&&!fixture&&!extractOnly&&!ForjaTranslations.file(dir,"extract-request").delete())
                    throw new IOException("Não foi possível consumir o pedido de extração.");
            }
        }
        JSONObject config=new JSONObject().put("rgssVersion",rgss).put("gameFolder",original.getAbsolutePath())
            .put("gameTitle",title).put("execName","Game").put("fixedAspectRatio",true)
            .put("allowSymlinks",false).put("enableSettings",false).put("JITEnable",false)
            .put("preloadScript",new org.json.JSONArray().put(preload.getAbsolutePath()));
        if(!fixture&&!extractOnly)RpgClassicPerformance.apply(config,c,home);
        File launcher=new File(session,"launcher.json");
        GameData.write(launcher,config.toString());
        File captures=fixture?ForjaFolders.dir(c.getFilesDir(),"forja-smoke-captures"):ForjaFolders.captureRoot(ForjaFolders.root());
        RpgControlSettings controls=RpgControlSettings.DEFAULT;
        if(!fixture)try{controls=RpgControlSettingsStore.read(home);}catch(Exception e){android.util.Log.w("ForjaRGSS","Invalid overlay settings; using defaults without rewriting",e);}
        JSONObject result=new JSONObject().put("controlSize",controls.sizePercent).put("controlOpacity",controls.opacityPercent)
            .put("controlVisible",controls.visibleInitially).put("game",original.getAbsolutePath()).put("saves",saves.getAbsolutePath())
            .put("slots",slots.getAbsolutePath()).put("rgss",rgss).put("launcher",launcher.getAbsolutePath())
            .put("captures",captures.getAbsolutePath()).put("fixture",fixture);
        if(fixture)GameData.write(new File(c.getFilesDir(),"forja-direct-test.json"),result.toString());
        return result;
    }
}

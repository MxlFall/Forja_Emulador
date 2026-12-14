package com.mxlfall.forja;

import android.content.Context;
import java.io.*;
import org.json.JSONObject;

/** Preparation only until a verified RGSS runtime is available. */
final class RpgLaunchPlan {
    static int generation(String type){
        switch(type){
            case "RPG Maker XP":return 1;
            case "RPG Maker VX":return 2;
            case "RPG Maker VX Ace":return 3;
            default:return 0;
        }
    }
    static File prepare(Context c,Game g)throws Exception{
        if(!"RPG Maker".equals(g.system))throw new IOException("Sistema incompatível.");
        File root=RenPyGames.resolveExternalFolder(c,g.uri);
        String type=PcGameValidator.rpg(root);
        int rgss=generation(type);
        if(rgss==0)throw new IOException("Este laboratório prepara apenas XP, VX e VX Ace.");
        File home=GameData.ensure(c,g);
        File conf=ForjaFolders.dir(home,"Confs");
        JSONObject config=new JSONObject()
            .put("rgssVersion",rgss)
            .put("gameFolder",root.getAbsolutePath())
            .put("gameTitle",g.name)
            .put("execName","Game")
            .put("fullscreen",true)
            .put("fixedAspectRatio",true)
            .put("allowSymlinks",false)
            .put("enableSettings",false)
            .put("JITEnable",false);
        // Upstream reads Game.ini and its Scripts field; encrypted archives
        // must be resolved by the engine, not by guessing or extracting here.
        // Separate Forja metadata from mkxp-z configuration.
        File saves=ForjaFolders.dir(home,"Saves"),slots=ForjaFolders.dir(home,"Slots");
        JSONObject paths=new JSONObject()
            .put("gameFolder",root.getAbsolutePath())
            .put("saves",saves.getAbsolutePath())
            .put("slots",slots.getAbsolutePath())
            .put("rgssVersion",rgss)
            .put("policy","standard-save-names-experimental")
            .put("migration","manual-only");
        GameData.write(GameData.safeChild(conf,"rgss-paths.json"),paths.toString(2));
        File dest=GameData.safeChild(conf,"rgss-launch.json");
        GameData.write(dest,config.toString(2));
        return dest;
    }
}

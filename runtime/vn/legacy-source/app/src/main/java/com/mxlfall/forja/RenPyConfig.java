package com.mxlfall.forja;

import android.content.SharedPreferences;
import org.json.JSONObject;

final class RenPyConfig {
    int fps,cache,predict;
    boolean lowMemory,reduceTransitions,gamepad;
    static RenPyConfig preset(int mode){
        RenPyConfig c=new RenPyConfig();
        c.fps=mode==0?0:mode==1?30:20;
        c.cache=mode==0?0:mode==1?128:64;
        c.predict=mode==0?-1:mode==1?8:2;
        c.lowMemory=mode!=0;c.reduceTransitions=mode!=0;c.gamepad=false;
        return c;
    }
    // Keep legacy preset(int) unchanged for migration of old preferences.
    // The three values are actual supported runtime settings, not device benchmarks.
    private static final int[][] PERFORMANCE = {
        {15,64,0}, {20,64,2}, {30,128,8}, {0,0,-1}, {60,256,32}
    };
    static String[] performanceLabels(){return new String[]{
        "Lite • 15 FPS / 64 MiB / sem pré-carregamento",
        "Baixo • 20 FPS / 64 MiB",
        "Médio • 30 FPS / 128 MiB",
        "Padrão • valores originais do motor/jogo",
        "Avançado • 60 FPS / 256 MiB",
        "Personalizado • editar valores manualmente"
    };}
    static int[] performanceValues(int index){
        if(index<0||index>=PERFORMANCE.length)throw new IllegalArgumentException("Perfil de desempenho");
        return PERFORMANCE[index].clone();
    }
    static RenPyConfig read(String value,RenPyConfig fallback){
        try{
            JSONObject j=new JSONObject(value);
            RenPyConfig c=new RenPyConfig();
            c.fps=j.optInt("fps",fallback.fps);c.cache=j.optInt("cache",fallback.cache);c.predict=j.optInt("predict",fallback.predict);
            c.lowMemory=j.optBoolean("lowMemory",fallback.lowMemory);c.reduceTransitions=j.optBoolean("reduceTransitions",fallback.reduceTransitions);c.gamepad=j.optBoolean("gamepad",fallback.gamepad);
            return c;
        }catch(Exception e){return fallback;}
    }
    String encode(){
        try{return new JSONObject().put("fps",fps).put("cache",cache).put("predict",predict).put("lowMemory",lowMemory).put("reduceTransitions",reduceTransitions).put("gamepad",gamepad).toString();}
        catch(Exception e){throw new IllegalStateException(e);}
    }
    static String key(Game g){try{return "renpy_game_config_"+RenPyGames.digest(ForjaFolders.identity(g.uri));}catch(Exception e){throw new IllegalStateException(e);}}
    static RenPyConfig general(SharedPreferences prefs){return read(prefs.getString("renpy_config",""),preset("light".equals(prefs.getString("renpy_profile","balanced"))?1:0));}
    static RenPyConfig effective(SharedPreferences prefs,Game g){RenPyConfig d=general(prefs);return g==null?d:read(prefs.getString(key(g),""),d);}
}

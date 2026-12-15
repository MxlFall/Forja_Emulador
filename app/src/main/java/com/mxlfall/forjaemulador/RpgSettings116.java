package com.mxlfall.forjaemulador;
import android.app.Activity;
import org.json.JSONObject;
public final class RpgSettings116 {
    private RpgSettings116(){}
    public static void applyOrientation(Activity activity){
        if(!activity.getIntent().getBooleanExtra("forja_portrait",false)||activity.isInMultiWindowMode())return;
        int ui=activity.getResources().getConfiguration().uiMode & android.content.res.Configuration.UI_MODE_TYPE_MASK;
        if(ui!=android.content.res.Configuration.UI_MODE_TYPE_TELEVISION)
            activity.setRequestedOrientation(android.content.pm.ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT);
    }
    public static JSONObject performance(JSONObject value)throws org.json.JSONException{
        int fps=value==null?-1:value.optInt("fps",-1),classic=value==null?-1:value.optInt("classic",-1);
        return new JSONObject().put("fps",fps==-1||fps==0||fps>=15&&fps<=60?fps:-1)
            .put("classic",classic>=0&&classic<=5?classic:-1)
            .put("skip",value!=null&&value.optBoolean("skip")).put("smooth",value!=null&&value.optBoolean("smooth"))
            .put("solid",value!=null&&value.optBoolean("solid"));
    }
    public static JSONObject read(android.content.Context context){
        try{if(context instanceof Activity){String raw=((Activity)context).getIntent().getStringExtra("forja_rpg_performance116");if(raw!=null&&raw.length()<=256)return performance(new JSONObject(raw));}}catch(Exception ignored){}
        return new JSONObject();
    }
    public static int modern(android.content.Context c,int fallback){int fps=read(c).optInt("fps",-1);return fps<0?fallback:fps;}
    public static JSONObject classic(JSONObject original,android.content.Context c)throws org.json.JSONException{
        JSONObject setting=read(c);int mode=setting.optInt("classic",-1);if(mode<0)return original;
        JSONObject out=new JSONObject().put("profile",mode);
        if(mode==5)out.put("frameSkip",setting.optBoolean("skip")).put("smoothScaling",setting.optBoolean("smooth")).put("solidFonts",setting.optBoolean("solid"));
        return out;
    }
    public static java.util.Map<String,String> controls(Activity a,java.util.Map<String,String> nativeValues,boolean nativeUniversal){
        java.util.Map<String,String> out=new java.util.LinkedHashMap<>();
        boolean universal=a.getIntent().getBooleanExtra("forja_universal112",false);
        if(!nativeUniversal||universal)try{
            String raw=a.getIntent().getStringExtra("forja_control_defaults");
            if(raw!=null&&raw.length()<=16000){JSONObject value=new JSONObject(raw);java.util.Iterator<String> keys=value.keys();while(keys.hasNext()){String key=keys.next();out.put(key,value.getString(key));}}
        }catch(Exception ignored){}
        if(!universal)out.putAll(nativeValues);
        return out;
    }
}

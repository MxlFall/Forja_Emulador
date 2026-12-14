package com.hatkid.mkxpz;

import android.app.Activity;
import android.os.Bundle;
import android.content.Intent;
import android.util.Log;
import android.widget.RelativeLayout;
import com.forja.rgss.sdl.SDLActivity;
import java.io.File;
import java.util.Locale;

/** Minimal isolated bridge for synthetic fixtures in a disposable APK.
 * Real-game support and Android-specific Ruby extensions are not enabled. */
public final class MainActivity extends SDLActivity {
    public static final String EXTRA_GAME_PATH="mkxpz.game_path", EXTRA_GAME_TITLE="mkxpz.game_title",
        EXTRA_GAME_ID="mkxpz.game_id", EXTRA_RGSS="mkxpz.rgss", EXTRA_SCRIPTS="mkxpz.scripts";
    private static String GAME_PATH;
    private String launcher;
    private File captureFolder,activeSaves,slotFolder;
    private boolean fixture=true;
    private int generation;
    private int controlSize=100,controlOpacity=100;
    private boolean controlVisible=true;
    int controlSize(){return controlSize;}
    int controlOpacity(){return controlOpacity;}
    boolean controlVisible(){return controlVisible;}
    private File fixtureSaves,fixtureCatalog;
    private android.os.Handler probeHandler;
    private String lastProbe="";
    File captureFolder(){return captureFolder;}
    boolean isFixture(){return fixture;}
    int generation(){return generation;}
    Runnable showForjaSlots(android.widget.LinearLayout drawer,android.view.ViewGroup overlay,Runnable back)throws java.io.IOException{
        if(activeSaves==null||slotFolder==null)throw new java.io.IOException("Slots indisponíveis.");
        return com.mxlfall.forja.RpgClassicSlotsPanel.open(this,drawer,overlay,activeSaves,slotFolder,generation,back);
    }
    @Override protected void onCreate(Bundle state){
        try{
            boolean rgssAvailable=false;
            for(String abi:android.os.Build.SUPPORTED_ABIS){
                if(new File(getApplicationInfo().nativeLibraryDir,"libmkxp-z.so").isFile()){rgssAvailable=true;break;}
            }
            if(!rgssAvailable)throw new IllegalStateException("Este APK de laboratório não contém RGSS para esta arquitetura.");
            Intent i=getIntent();
            if(i.hasExtra("forja_rgss_uri")){
                org.json.JSONObject prepared=com.mxlfall.forja.RpgLabLaunch.prepare(this,i);
                GAME_PATH=prepared.getString("game");
                launcher=prepared.getString("launcher");
                captureFolder=new File(prepared.getString("captures"));
            activeSaves=new File(prepared.getString("saves"));slotFolder=new File(prepared.getString("slots"));
                fixture=prepared.getBoolean("fixture");
                generation=prepared.getInt("rgss");
                controlSize=prepared.getInt("controlSize");controlOpacity=prepared.getInt("controlOpacity");controlVisible=prepared.getBoolean("controlVisible");
                if(fixture){fixtureSaves=new File(prepared.getString("saves"));fixtureCatalog=new File(fixtureSaves.getParentFile(),"Confs/Traducao/rgss-catalog.hex");}
            }else{
            int rgss=i.getIntExtra(EXTRA_RGSS,0);
            if(rgss<1||rgss>3)throw new IllegalArgumentException("Invalid fixture generation");
            File expected=new File(getFilesDir(),"forja-smoke/rgss"+rgss).getCanonicalFile();
            File actual=new File(i.getStringExtra(EXTRA_GAME_PATH)).getCanonicalFile();
            if(!expected.equals(actual)||!actual.isDirectory())throw new IllegalArgumentException("Not a synthetic fixture");
            GAME_PATH=actual.getAbsolutePath();
            generation=rgss;
            captureFolder=new File(getFilesDir(),"forja-smoke-captures");
            }
        }catch(Exception e){Log.e("ForjaRGSS","Invalid test launch",e);finish();return;}
        super.onCreate(state);
        if(mLayout!=null)new ForjaRpgControls(this,(RelativeLayout)mLayout);
        if(fixtureSaves!=null){
            probeHandler=new android.os.Handler(android.os.Looper.getMainLooper());
            probeHandler.post(probe);
        }
    }
    // Only external synthetic fixtures use this probe. Read files from the
    // real app's storage namespace, not adb run-as's potentially different
    // FUSE mount. Publish observations into private cache for the test harness.
    private String readMarker(String name){
        File file=new File(GAME_PATH,name);
        if(!file.isFile())return "";
        try(java.io.FileInputStream in=new java.io.FileInputStream(file)){
            byte[] bytes=new byte[4096];int n=in.read(bytes);
            return n>0?new String(bytes,0,n,java.nio.charset.StandardCharsets.UTF_8):"";
        }catch(java.io.IOException e){return "READ ERROR: "+e.getMessage();}
    }
    private final Runnable probe=new Runnable(){
        @Override public void run(){
            if(probeHandler==null||isFinishing())return;
            try{
                String ext=generation==1?"rxdata":generation==2?"rvdata":"rvdata2";
                File target=new File(fixtureSaves,"Save01."+ext), original=new File(GAME_PATH,"Save01."+ext);
                String graphics=readMarker("forja-smoke-started.txt"), saves=readMarker("forja-smoke-saves.txt"),
                    input=readMarker("forja-smoke-input.txt"), error=readMarker("forja-smoke-error.txt");
                boolean translated=readMarker("forja-smoke-translation.txt").contains("translation confirmed");
                boolean catalog=false;
                if(fixtureCatalog!=null&&fixtureCatalog.isFile()&&fixtureCatalog.length()<65536){
                    try(java.io.BufferedReader reader=new java.io.BufferedReader(new java.io.FileReader(fixtureCatalog))){
                        String header=reader.readLine(),line;
                        if(header!=null&&header.equals("FORJA-RGSS-CATALOG-1\t"+generation+"\t0")){
                            while((line=reader.readLine())!=null)if(line.equals("506f74696f6e"))catalog=true;
                        }
                    }
                }
                org.json.JSONObject state=new org.json.JSONObject()
                    .put("rgss",generation).put("graphics",graphics.contains("graphics initialized"))
                    .put("touch",input.contains("input received")).put("translation",translated&&catalog).put("catalog",catalog)
                    .put("saves",saves.contains("save routing confirmed")&&target.isFile()&&target.length()>0&&!original.exists())
                    .put("saveMarker",saves).put("destinationExists",target.isFile()).put("destinationBytes",target.length())
                    .put("originalExists",original.exists()).put("error",error);
                String value=state.toString();
                if(!lastProbe.equals(value)){
                    android.util.AtomicFile out=new android.util.AtomicFile(new File(getFilesDir(),"forja-direct-observation.json"));
                    java.io.FileOutputStream stream=out.startWrite();
                    try{stream.write(value.getBytes(java.nio.charset.StandardCharsets.UTF_8));out.finishWrite(stream);}
                    catch(java.io.IOException e){out.failWrite(stream);throw e;}
                    lastProbe=value;Log.i("ForjaRGSS","Fixture observation: "+value);
                }
            }catch(Exception e){Log.e("ForjaRGSS","Fixture probe failed",e);}
            if(probeHandler!=null)probeHandler.postDelayed(this,350);
        }
    };
    // The pinned mkxp-z SDL fork deliberately leaves onStart() idle.
    // Its upstream MainActivity calls resumeNativeThread() in onStart()
    // on API 24+, whereas SDLActivity.onResume() handles pre-24 devices.
    // Without this handoff the surface and JNI load, but SDLThread never starts.
    @Override protected void onStart(){
        super.onStart();
        if(GAME_PATH!=null && mLayout!=null && mHasMultiWindow){
            Log.i("ForjaRGSS","Starting/resuming SDL native thread for RGSS"+generation);
            resumeNativeThread();
        }
    }
    @Override protected void onDestroy(){
        if(probeHandler!=null){probeHandler.removeCallbacks(probe);probeHandler=null;}
        super.onDestroy();
        // This activity lives exclusively in :rgss. Ruby cannot reliably
        // reinitialize in the same process after a game has exited.
        android.os.Process.killProcess(android.os.Process.myPid());
    }
    @Override protected String[] getArguments(){return launcher==null?new String[0]:new String[]{"--conf="+launcher};}
    @Override protected String[] getLibraries(){
        return new String[]{"SDL2","SDL2_image","SDL2_ttf","SDL2_sound","openal","ruby","mkxp-z"};
    }
    public static native void nativeRequestQuit();
    private static String getSystemLanguage(){return Locale.getDefault().toString();}
    public static String getUserName(){return "Forja";}
    public static byte[] bridge(String command,byte[] arg){return new byte[0];}
    public static boolean hasVibrator(){return false;}
    public static void vibrate(int ms){}
    public static void vibrateStop(){}
    public static boolean inMultiWindow(Activity a){return a.isInMultiWindowMode();}
}

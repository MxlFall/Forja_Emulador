package com.hatkid.mkxpz;

import android.app.Activity;
import android.os.Bundle;
import android.content.Intent;
import android.util.Log;
import android.widget.RelativeLayout;
import com.forja.rgss.sdl.SDLActivity;
import java.io.File;
import java.util.Locale;

/** Private candidate: only the internal library can start this RGSS activity. */
public final class MainActivity extends SDLActivity {
    public static final String EXTRA_GAME_PATH="mkxpz.game_path", EXTRA_GAME_TITLE="mkxpz.game_title",
        EXTRA_GAME_ID="mkxpz.game_id", EXTRA_RGSS="mkxpz.rgss", EXTRA_SCRIPTS="mkxpz.scripts";
    private static String GAME_PATH;
    private String launcher;
    private File captureFolder,activeSaves,slotFolder;
    private int generation;
    private int controlSize=100,controlOpacity=100;
    private boolean controlVisible=true;
    private ForjaRpgSharedControls forjaControls;
    int controlSize(){return controlSize;}
    int controlOpacity(){return controlOpacity;}
    boolean controlVisible(){return controlVisible;}
    File captureFolder(){return captureFolder;}
    boolean isFixture(){return false;}
    int generation(){return generation;}
    void setDialogueHidden(boolean hidden){
        if(launcher==null)return;
        File flag=new File(new File(launcher).getParentFile(),"hide-dialogue.flag");
        try{
            if(hidden){if(!flag.isFile()&&!flag.createNewFile())throw new java.io.IOException("flag unavailable");}
            else if(flag.exists()&&!flag.delete())throw new java.io.IOException("flag removal failed");
        }catch(java.io.IOException|SecurityException e){Log.w("ForjaRGSS","Dialogue visibility request failed",e);}
    }
    Runnable showForjaSlots(android.widget.LinearLayout drawer,android.view.ViewGroup overlay,Runnable back)throws java.io.IOException{
        if(activeSaves==null||slotFolder==null)throw new java.io.IOException("Slots indisponíveis.");
        return com.mxlfall.forja.RpgClassicSlotsPanel.open(this,drawer,overlay,activeSaves,slotFolder,generation,back);
    }
    Runnable showForjaQuickSlot(android.widget.LinearLayout drawer,android.view.ViewGroup overlay,Runnable back,String action)throws java.io.IOException{
        if(activeSaves==null||slotFolder==null)throw new java.io.IOException("Slots indisponíveis.");
        return com.mxlfall.forja.RpgClassicSlotsPanel.open(this,drawer,overlay,activeSaves,slotFolder,generation,back,action);
    }
    @Override protected void onCreate(Bundle state){
        try{
            if(!new File(getApplicationInfo().nativeLibraryDir,"libmkxp-z.so").isFile())
                throw new IllegalStateException("Motor RGSS indisponível nesta arquitetura.");
            Intent i=getIntent();
            if(!i.hasExtra("forja_rgss_uri")||i.getBooleanExtra("forja_direct_fixture",false))
                throw new IllegalArgumentException("Selecione um jogo pela biblioteca do Forja.");
            org.json.JSONObject prepared=com.mxlfall.forja.RpgLabLaunch.prepare(this,i);
            if(prepared.getBoolean("fixture"))throw new IllegalArgumentException("Modo de teste indisponível.");
            GAME_PATH=prepared.getString("game");
            launcher=prepared.getString("launcher");
            captureFolder=new File(prepared.getString("captures"));
            activeSaves=new File(prepared.getString("saves"));slotFolder=new File(prepared.getString("slots"));
            generation=prepared.getInt("rgss");
            controlSize=prepared.getInt("controlSize");controlOpacity=prepared.getInt("controlOpacity");controlVisible=prepared.getBoolean("controlVisible");
        }catch(Exception e){
            Log.e("ForjaRGSS","Falha ao preparar jogo",e);
            android.widget.Toast.makeText(this,"RPG Maker: "+e.getMessage(),android.widget.Toast.LENGTH_LONG).show();
            finish();return;
        }
        super.onCreate(state);
        if(mLayout!=null)forjaControls=new ForjaRpgSharedControls(this,(RelativeLayout)mLayout);
    }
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
    @Override protected boolean forjaUseInternalKeyboard(){return forjaControls!=null&&forjaControls.useAutomaticKeyboard();}
    @Override protected boolean forjaInternalKeyboardVisible(){return forjaControls!=null&&forjaControls.keyboardVisible();}
    @Override protected void forjaTextInputChanged(boolean active){if(forjaControls!=null)forjaControls.textInputChanged(active);}
    @Override public void onBackPressed(){if(forjaControls!=null&&(forjaControls.dismissKeyboard()||forjaControls.restoreHiddenControls()||forjaControls.backDrawer()))return;super.onBackPressed();}
    @Override protected void onResume(){super.onResume();if(forjaControls!=null)forjaControls.resumeKeyboard();}
    @Override protected void onPause(){
        if(forjaControls!=null)forjaControls.suspend();
        super.onPause();
    }
    @Override public void onWindowFocusChanged(boolean focused){
        if(!focused&&forjaControls!=null)forjaControls.releaseInput();
        super.onWindowFocusChanged(focused);
        if(focused&&forjaControls!=null)forjaControls.onFocusRegained();
    }
    @Override public boolean dispatchKeyEvent(android.view.KeyEvent event){
        if(forjaControls!=null&&hasWindowFocus()&&forjaControls.gamepadKey(event))return true;
        return super.dispatchKeyEvent(event);
    }
    @Override public boolean dispatchGenericMotionEvent(android.view.MotionEvent event){
        if(forjaControls!=null&&hasWindowFocus()&&forjaControls.gamepadMotion(event))return true;
        return super.dispatchGenericMotionEvent(event);
    }
    @Override protected void onDestroy(){
        if(forjaControls!=null)forjaControls.dispose();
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

package com.mxlfall.forjaemulador;

import android.app.Activity;
import android.app.UiModeManager;
import android.content.pm.ActivityInfo;
import android.content.res.Configuration;
import android.webkit.JavascriptInterface;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.os.Build;
import android.view.View;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.webkit.MimeTypeMap;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.webkit.RenderProcessGoneDetail;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Button;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.util.Collections;
import java.util.Locale;

/** Hosts the original Hatchable interface from APK assets and launches internal game activities. */
public class MainActivity extends Activity {
    private static final String HOST = "appassets.androidplatform.net";
    private static final String HOME = "https://" + HOST + "/index.html";
    private static final int PICK_FILES = 40;
    private static final int STORAGE_PERMISSION = 43, ALL_FILES_SETTINGS = 44;
    private boolean storagePickerPending;
    private static final int VN_REQUEST102=45;
    private volatile boolean vnRunning102;
    static final int RPG_REQUEST113=46;
    private volatile boolean rpgRunning113;
    public static final int RESULT_RESTART_RPG=RESULT_FIRST_USER+17;
    private Intent rpgSession;
    private String rpgGameId107;
    private boolean restartRpg;
    private ForjaFolders folders;
    private final Runnable reopenRpg=()->{
        if(!restartRpg||isFinishing()||isDestroyed()||rpgSession==null)return;
        restartRpg=false;
        try{startActivityForResult(new Intent(rpgSession),RPG_REQUEST113);}
        catch(RuntimeException error){
            ForjaDiagnostics116.failure(this,"rpgm",error);
            finishRpgSession();
            if(folders!=null)folders.returned106();
            android.widget.Toast.makeText(this,"Não foi possível reiniciar o jogo.",android.widget.Toast.LENGTH_LONG).show();
        }
    };
    private void finishRpgSession(){
        rpgRunning113=false;rpgSession=null;rpgGameId107=null;restartRpg=false;
        java.io.File workspace=rpgWorkspace113;rpgWorkspace113=null;
        if(folders!=null)folders.releaseVnWorkspace103(workspace);
        finishTranslationExtraction117();
    }
    private java.io.File rpgWorkspace113;
    boolean vnSessionActive110(){return vnRunning102||rpgRunning113;}
    private java.io.File vnWorkspace103;
    private String vnGameId107;
    private boolean activityResumed;
    private boolean television;
    private volatile boolean multiWindow;
    private boolean immersiveApplied;
    private int previousSystemUi;
    private int previousInsetsBehavior;
    private int desiredOrientation=ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED;
    private WebView web;
    private NativeGamepads gamepads;
    private ValueCallback<Uri[]> pendingPicker;

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        if(state!=null&&state.getBoolean("rpg.running113",false)){
            rpgSession=state.getParcelable("rpg.session");
            String id=state.getString("rpg.game107");
            if(id!=null&&id.startsWith("saf53:rpgm:")&&id.length()<=8192)rpgGameId107=id;
            restartRpg=rpgSession!=null&&state.getBoolean("rpg.restart",false);
            rpgRunning113=true;String path=state.getString("rpg.workspace113");if(path!=null)rpgWorkspace113=new java.io.File(path);
        }
        if(state!=null&&state.getBoolean("vn.running109",false)){
            String id=state.getString("vn.game109"),path=state.getString("vn.workspace109");
            if(id!=null&&id.startsWith("saf53:vn:")&&id.length()<=8192){
                vnRunning102=true;vnGameId107=id;
                if(path!=null)vnWorkspace103=new java.io.File(path);
            }
        }
        UiModeManager mode=(UiModeManager)getSystemService(UI_MODE_SERVICE);
        television=mode!=null&&mode.getCurrentModeType()==Configuration.UI_MODE_TYPE_TELEVISION;
        multiWindow=isInMultiWindowMode();
        web = new WebView(this);
        web.setBackgroundColor(0xff111111);
        web.setOverScrollMode(WebView.OVER_SCROLL_NEVER);
        WebSettings settings = web.getSettings();
        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(true);
        settings.setAllowFileAccess(false);
        settings.setAllowContentAccess(false);
        settings.setJavaScriptCanOpenWindowsAutomatically(false);
        settings.setSupportMultipleWindows(false);
        settings.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);
        settings.setUseWideViewPort(true);
        settings.setLoadWithOverviewMode(true);
        settings.setTextZoom(100);
        web.setWebViewClient(new WebViewClient() {
            @Override public boolean onRenderProcessGone(WebView view,RenderProcessGoneDetail detail){
                if(view!=web)return true;
                // A terminated renderer cannot be reused. Cancel native work and allow an explicit retry.
                if(folders!=null){folders.close();folders=null;}
                if(gamepads!=null){gamepads.close();gamepads=null;}
                pendingPicker=null;
                desiredOrientation=ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED;
                applyGameImmersion();applyDisplayOrientation();
                web=null;
                LinearLayout recovery=new LinearLayout(MainActivity.this);
                recovery.setOrientation(LinearLayout.VERTICAL);
                int padding=(int)(24*getResources().getDisplayMetrics().density);
                recovery.setPadding(padding,padding,padding,padding);
                recovery.setGravity(android.view.Gravity.CENTER);
                recovery.setBackgroundColor(0xff111111);
                TextView message=new TextView(MainActivity.this);
                message.setTextColor(0xffffffff);
                message.setText("A interface do Forja foi interrompida. Operações em andamento podem ter sido canceladas. Reabra para recuperar os dados já gravados.");
                recovery.addView(message);
                Button retry=new Button(MainActivity.this);retry.setText("Reabrir Forja");
                retry.setOnClickListener(v->{if(!isFinishing()&&!isDestroyed())recreate();});
                recovery.addView(retry);
                setContentView(recovery);
                view.destroy();
                return true;
            }
            @Override public void onPageFinished(WebView view,String url){if(view==web&&gamepads!=null&&isLocal(Uri.parse(url)))gamepads.publish();}
            @Override public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                return !isLocal(request.getUrl());
            }
            @Override public WebResourceResponse shouldInterceptRequest(WebView view, WebResourceRequest request) {
                Uri uri = request.getUrl();
                if (!isLocal(uri)) return denied(403, "Forbidden");
                String path = uri.getPath();
                if (path == null || path.equals("/")) path = "/index.html";
                path = path.substring(1);
                if (path.contains("..") || path.contains("\\")) return denied(403, "Forbidden");
                try {
                    return new WebResourceResponse(mime(path), isText(path) ? "UTF-8" : null, getAssets().open(path));
                } catch (IOException ex) { return denied(404, "Not Found"); }
            }
        });
        web.setWebChromeClient(new WebChromeClient() {
            @Override public boolean onShowFileChooser(WebView view, ValueCallback<Uri[]> callback, FileChooserParams params) {
                if(view!=web){callback.onReceiveValue(null);return true;}
                if (pendingPicker != null) pendingPicker.onReceiveValue(null);
                pendingPicker = callback;
                try { startActivityForResult(params.createIntent(), PICK_FILES); }
                catch (ActivityNotFoundException | SecurityException ex) { pendingPicker = null; callback.onReceiveValue(null); }
                return true;
            }
        });
        folders = new ForjaFolders(this, web);
        gamepads = new NativeGamepads(this,web);
        web.addJavascriptInterface(folders, "ForjaFolders");
        web.addJavascriptInterface(new DisplayBridge(), "ForjaDisplay92");
        setContentView(web);
        if (state == null || web.restoreState(state) == null) web.loadUrl(HOME);
    }
    private final class DisplayBridge {
        @android.webkit.JavascriptInterface public String installedVersion(){
            try{return getPackageManager().getPackageInfo(getPackageName(),0).versionName;}
            catch(android.content.pm.PackageManager.NameNotFoundException e){return "";}
        }

        @JavascriptInterface public boolean isTelevision(){return television;}
        @JavascriptInterface public boolean canRotate(){return !television&&!multiWindow;}
        @JavascriptInterface public void orientation(String value){
            final int requested;
            if("portrait".equals(value))requested=ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT;
            else if("landscape".equals(value))requested=ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE;
            else if("auto".equals(value))requested=ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED;
            else return;
            runOnUiThread(()->{
                if(isFinishing()||isDestroyed())return;
                if(web==null)return;
                desiredOrientation=requested;
                applyDisplayOrientation();
                applyGameImmersion();
            });
        }
    }
    private void applyDisplayOrientation(){
        int next=television||isInMultiWindowMode()?ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED:desiredOrientation;
        if(getRequestedOrientation()!=next)setRequestedOrientation(next);
    }
    private void applyGameImmersion(){
        boolean wanted=activityResumed&&hasWindowFocus()&&!television&&!isInMultiWindowMode()
            &&desiredOrientation!=ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED;
        if(wanted==immersiveApplied)return;
        View decor=getWindow().getDecorView();
        if(Build.VERSION.SDK_INT>=30){
            WindowInsetsController controller=getWindow().getInsetsController();
            if(controller==null)return;
            if(wanted){
                previousInsetsBehavior=controller.getSystemBarsBehavior();
                controller.setSystemBarsBehavior(WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
                controller.hide(WindowInsets.Type.systemBars());
            }else{
                controller.show(WindowInsets.Type.systemBars());
                controller.setSystemBarsBehavior(previousInsetsBehavior);
            }
        }else{
            if(wanted){
                previousSystemUi=decor.getSystemUiVisibility();
                decor.setSystemUiVisibility(previousSystemUi|View.SYSTEM_UI_FLAG_FULLSCREEN|View.SYSTEM_UI_FLAG_HIDE_NAVIGATION|View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY);
            }else decor.setSystemUiVisibility(previousSystemUi);
        }
        immersiveApplied=wanted;
    }
    @Override public void onMultiWindowModeChanged(boolean inMultiWindow,Configuration config){
        super.onMultiWindowModeChanged(inMultiWindow,config);
        multiWindow=inMultiWindow;
        applyDisplayOrientation();
        applyGameImmersion();
        if(web!=null)web.evaluateJavascript("window.ForjaNativeDisplayChanged93 && window.ForjaNativeDisplayChanged93()",null);
    }
    private static boolean isLocal(Uri uri) { return "https".equals(uri.getScheme()) && HOST.equals(uri.getHost()) && (uri.getPort() == -1 || uri.getPort() == 443); }
    private static WebResourceResponse denied(int code, String reason) {
        return new WebResourceResponse("text/plain", "UTF-8", code, reason, Collections.emptyMap(), new ByteArrayInputStream(new byte[0]));
    }
    private static boolean isText(String path) {
        return path.endsWith(".html") || path.endsWith(".css") || path.endsWith(".js") || path.endsWith(".json") || path.endsWith(".svg") || path.endsWith(".webmanifest") || path.endsWith(".txt");
    }
    private static String mime(String path) {
        String p = path.toLowerCase(Locale.ROOT);
        if (p.endsWith(".js")) return "application/javascript";
        if (p.endsWith(".css")) return "text/css";
        if (p.endsWith(".svg")) return "image/svg+xml";
        if (p.endsWith(".json")) return "application/json";
        if (p.endsWith(".webmanifest")) return "application/manifest+json";
        int dot = p.lastIndexOf('.');
        String type = dot < 0 ? null : MimeTypeMap.getSingleton().getMimeTypeFromExtension(p.substring(dot + 1));
        return type == null ? "application/octet-stream" : type;
    }
    /** Called only when the user explicitly chooses storage in the library. */
    void authorizeStorageThenChoose() {
        if(storagePickerPending || folders==null || isFinishing() || isDestroyed())return;
        storagePickerPending=true;
        try {
            if(Build.VERSION.SDK_INT>=30) {
                if(!android.os.Environment.isExternalStorageManager()) {
                    Intent settings=new Intent(android.provider.Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION,Uri.parse("package:"+getPackageName()));
                    startActivityForResult(settings,ALL_FILES_SETTINGS);return;
                }
            } else if(checkSelfPermission(android.Manifest.permission.READ_EXTERNAL_STORAGE)!=android.content.pm.PackageManager.PERMISSION_GRANTED
                   || checkSelfPermission(android.Manifest.permission.WRITE_EXTERNAL_STORAGE)!=android.content.pm.PackageManager.PERMISSION_GRANTED) {
                requestPermissions(new String[]{android.Manifest.permission.READ_EXTERNAL_STORAGE,android.Manifest.permission.WRITE_EXTERNAL_STORAGE},STORAGE_PERMISSION);return;
            }
        } catch(RuntimeException ignored) { /* Scoped SAF access works even when special access is unavailable. */ }
        finishStorageAuthorization();
    }
    private void finishStorageAuthorization(){
        if(!storagePickerPending)return;
        storagePickerPending=false;
        if(folders!=null&&!isFinishing()&&!isDestroyed())folders.storageAuthorized149();
    }
    @Override public void onRequestPermissionsResult(int request,String[] permissions,int[] results){
        super.onRequestPermissionsResult(request,permissions,results);
        if(request==STORAGE_PERMISSION)finishStorageAuthorization();
    }
    private android.content.ComponentName vnComponent102(String engine) {
        if(!"7".equals(engine)&&!"8".equals(engine))throw new IllegalArgumentException("Motor VN inválido");
        return new android.content.ComponentName(this,"7".equals(engine)?"org.renpy.android.ForjaLegacyActivity":"org.renpy.android.PythonSDLActivity");
    }
    private boolean hasVnActivity102(String engine){
        try{
            android.content.pm.ActivityInfo info=getPackageManager().getActivityInfo(vnComponent102(engine),0);
            return info.enabled&&!info.exported&&(getPackageName()+":renpy"+engine).equals(info.processName);
        }catch(android.content.pm.PackageManager.NameNotFoundException|RuntimeException ex){return false;}
    }
    boolean hasVnRuntime102(){return hasVnActivity102("7")||hasVnActivity102("8");}
    void openVn102(VnLaunchSource.Plan plan,boolean showControls,String keyboardMode,String controlDefaults,String captureDir,String gameName,String gameId,String performance,String generalPerformance,boolean universal,boolean portrait) throws IOException{
        openVn102(plan,showControls,keyboardMode,controlDefaults,captureDir,gameName,gameId,performance,generalPerformance,universal,portrait,"continue");
    }
    void openVn102(VnLaunchSource.Plan plan,boolean showControls,String keyboardMode,String controlDefaults,String captureDir,String gameName,String gameId,String performance,String generalPerformance,boolean universal,boolean portrait,String entry) throws IOException{
        openVn117(plan,showControls,keyboardMode,controlDefaults,captureDir,gameName,gameId,performance,generalPerformance,universal,portrait,false,entry);
    }
    private java.io.File translationExtraction117;
    private boolean translationClassic117;
    private long translationStarted117;
    void openVn117(VnLaunchSource.Plan plan,boolean showControls,String keyboardMode,String controlDefaults,String captureDir,String gameName,String gameId,String performance,String generalPerformance,boolean universal,boolean portrait,boolean extractOnly) throws IOException{
        openVn117(plan,showControls,keyboardMode,controlDefaults,captureDir,gameName,gameId,performance,generalPerformance,universal,portrait,extractOnly,"continue");
    }
    private void openVn117(VnLaunchSource.Plan plan,boolean showControls,String keyboardMode,String controlDefaults,String captureDir,String gameName,String gameId,String performance,String generalPerformance,boolean universal,boolean portrait,boolean extractOnly,String entry) throws IOException{
        if(isFinishing()||isDestroyed()||!activityResumed||vnSessionActive110()||!hasVnActivity102(plan.engine))
            throw new IOException("Motor VN indisponível");
        Intent intent=new Intent().setComponent(vnComponent102(plan.engine));
        intent.putExtra("forja_portrait",portrait);
        if(!extractOnly)intent.putExtra("forja_entry130",pcEntry130(entry));
        intent.putExtra("forja_game_dir",plan.game.getPath());
        if(plan.workspace!=null)intent.putExtra("forja_workspace_id109",plan.workspace.getName());
        intent.putExtra("forja_save_dir",plan.saves.getPath());
        intent.putExtra("forja_storage_mode139","shared");
        // Reuse the previous motor\u0027s source-URI profile identity across engines/workspaces.
        if(gameId!=null&&gameId.startsWith("saf53:vn:")){
            String uri=gameId.substring("saf53:vn:".length());
            String identity=plan.identity.startsWith("saf53:vn:")?plan.identity.substring("saf53:vn:".length()):uri;
            intent.putExtra("forja_source_uri",uri);
            intent.putExtra("forja_identity_uri",identity);
            intent.putExtra("forja_content",getPreferences(0).getString("game."+GameTree106.key(gameId),GameTree106.key(gameId)));
            java.io.File translation=folders.activeTranslation147(gameId);
            intent.putExtra("forja_profiles_dir",folders.activeProfiles147().getPath());
        intent.putExtra("forja_controls_dir",folders.activeControls147().getPath());
            intent.putExtra("forja_translation_dir",translation.getPath());
            if(extractOnly){
                java.io.File old=ForjaTranslations.file(translation,"extract-result.json");
                if(old.exists()&&!old.delete())throw new IOException("Não foi possível preparar o relatório de extração.");
                translationExtraction117=translation;translationClassic117=false;translationStarted117=System.currentTimeMillis();
                intent.putExtra("forja_extract_only",true);
            }
        }
        intent.putExtra("forja_show_controls",showControls);
        intent.putExtra("forja_keyboard_mode",keyboardMode);
        intent.putExtra("forja_control_defaults",controlDefaults);
        intent.putExtra("forja_capture_dir",captureDir);
        intent.putExtra("forja_capture_stem",android.util.Base64.encodeToString(
            GameCapture112.stem(gameName).getBytes(java.nio.charset.StandardCharsets.UTF_8),android.util.Base64.NO_WRAP));
        intent.putExtra("forja_performance108",performance);
        intent.putExtra("forja_performance_general112",generalPerformance);
        intent.putExtra("forja_universal112",universal);
        ForjaDiagnostics116.begin(this,"vn","Ren’Py "+plan.engine);
        vnRunning102=true;vnWorkspace103=plan.workspace;vnGameId107=gameId;
        try{startActivityForResult(intent,VN_REQUEST102);}
        catch(RuntimeException ex){translationExtraction117=null;ForjaDiagnostics116.failure(this,"vn",ex);vnRunning102=false;vnWorkspace103=null;vnGameId107=null;throw ex;}
    }

    static String pcEntry130(String entry){
        return "slots".equals(entry)||"restart".equals(entry)?entry:"continue";
    }
    private android.content.ComponentName rpgComponent113(String kind){
        if("modern".equals(kind))return new android.content.ComponentName(this,"com.mxlfall.forja.RpgModernActivity");
        if("classic".equals(kind))return new android.content.ComponentName(this,"com.hatkid.mkxpz.MainActivity");
        throw new IllegalArgumentException("Motor RPG Maker inválido");
    }
    boolean hasRpgActivity113(String kind){
        try{
            android.content.pm.ActivityInfo info=getPackageManager().getActivityInfo(rpgComponent113(kind),0);
            return info.enabled&&!info.exported&&(getPackageName()+("modern".equals(kind)?":modern":":rgss")).equals(info.processName);
        }catch(Exception ex){return false;}
    }
    java.io.File rpgData110(String uri){return folders==null?null:folders.activeRpgData110(uri);}
    void openRpg113(java.io.File game,java.io.File workspace,String kind,String uri,String name,String capture,String controls,boolean show,boolean universal,String performance,boolean portrait)throws IOException{
        openRpg113(game,workspace,kind,uri,name,capture,controls,show,universal,performance,portrait,"continue");
    }
    void openRpg113(java.io.File game,java.io.File workspace,String kind,String uri,String name,String capture,String controls,boolean show,boolean universal,String performance,boolean portrait,String entry)throws IOException{
        openRpg117(game,workspace,kind,uri,name,capture,controls,show,universal,performance,portrait,false,entry);
    }
    void openRpg113(java.io.File game,java.io.File workspace,String kind,String uri,String name,String capture,String controls,boolean show,boolean universal,String performance,boolean portrait,String entry,java.io.File direct,String identity)throws IOException{
        openRpg117(game,workspace,kind,uri,name,capture,controls,show,universal,performance,portrait,false,entry,direct,identity);
    }
    void openRpg117(java.io.File game,java.io.File workspace,String kind,String uri,String name,String capture,String controls,boolean show,boolean universal,String performance,boolean portrait,boolean extractOnly)throws IOException{
        openRpg117(game,workspace,kind,uri,name,capture,controls,show,universal,performance,portrait,extractOnly,"continue");
    }
    private void openRpg117(java.io.File game,java.io.File workspace,String kind,String uri,String name,String capture,String controls,boolean show,boolean universal,String performance,boolean portrait,boolean extractOnly,String entry)throws IOException{
        openRpg117(game,workspace,kind,uri,name,capture,controls,show,universal,performance,portrait,extractOnly,entry,
            rpgData110(uri),folders==null?uri:folders.activeRpgIdentity(uri));
    }
    private void openRpg117(java.io.File game,java.io.File workspace,String kind,String uri,String name,String capture,String controls,boolean show,boolean universal,String performance,boolean portrait,boolean extractOnly,String entry,java.io.File direct,String identity)throws IOException{
        if(isFinishing()||isDestroyed()||!activityResumed||vnSessionActive110()||!hasRpgActivity113(kind))throw new IOException("Motor RPG Maker indisponível");
        Intent intent=new Intent().setComponent(rpgComponent113(kind));
        if(!extractOnly)intent.putExtra("forja_entry130",pcEntry130(entry));
        String id106=GameTree106.key("saf53:rpgm:"+uri);
        intent.putExtra("forja_content",getPreferences(0).getString("game."+id106,id106));
        intent.putExtra("forja_identity_uri",identity);
        intent.putExtra("forja_uri",uri).putExtra("forja_name",name).putExtra("forja_rgss_uri",uri).putExtra("forja_rgss_title",name);
        java.io.File translation=folders.activeTranslation147("saf53:rpgm:"+uri);
        intent.putExtra("forja_translation_dir",translation.getPath());
        intent.putExtra("forja_profiles_dir",folders.activeProfiles147().getPath());
        intent.putExtra("forja_controls_dir",folders.activeControls147().getPath());
        intent.putExtra("forja_game_dir",game.getCanonicalPath()).putExtra("forja_capture_dir",capture);
        if(direct==null)throw new IOException("Pasta de saves RPG Maker não vinculada.");
        intent.putExtra("forja_rpg_data_dir",direct.getAbsolutePath());
        intent.putExtra("forja_storage_mode139","shared");

        if(workspace!=null)intent.putExtra("forja_workspace_id109",workspace.getName());
        intent.putExtra("forja_control_defaults",controls).putExtra("forja_show_controls",show).putExtra("forja_universal112",universal);
        intent.putExtra("forja_rpg_performance116",performance).putExtra("forja_portrait",portrait);
        if(extractOnly){
            if(!"classic".equals(kind))throw new IOException("Extração inválida");
            translationExtraction117=translation;translationClassic117=true;
            translationStarted117=System.currentTimeMillis();intent.putExtra("forja_extract_only",true);
        }
        ForjaDiagnostics116.begin(this,"rpgm",kind);
        rpgRunning113=true;rpgWorkspace113=workspace;rpgSession=extractOnly?null:new Intent(intent);
        if(rpgSession!=null)rpgSession.removeExtra("forja_entry130");
        rpgGameId107=extractOnly||uri==null?null:"saf53:rpgm:"+uri;
        try{startActivityForResult(intent,RPG_REQUEST113);}
        catch(RuntimeException ex){translationExtraction117=null;ForjaDiagnostics116.failure(this,"rpgm",ex);rpgRunning113=false;rpgWorkspace113=null;rpgGameId107=null;throw ex;}
    }
    private void finishTranslationExtraction117(){
        java.io.File dir=translationExtraction117;boolean classic=translationClassic117;long started=translationStarted117;
        translationExtraction117=null;
        if(dir!=null&&folders!=null)folders.translationExtractionReturned117(dir,classic,started);
    }
    @Override protected void onActivityResult(int request, int result, Intent data) {
        super.onActivityResult(request, result, data);
        if(request==ForjaFolders.FIRMWARE160){
            if(folders!=null&&result==RESULT_OK&&data!=null)folders.importFirmware160(data.getData());
            return;
        }
        if(request==7116&&folders!=null){
            folders.coverFolder116(result==RESULT_OK&&data!=null?data.getData():null,false);
            return;
        }
        if(request==RPG_REQUEST113){
            ForjaDiagnostics116.record(this,"rpgm","Retorno do motor: "+result);
            if(folders!=null&&data!=null&&rpgGameId107!=null)folders.returnRpgControlEdits107(rpgGameId107,data.getStringExtra("forja_control_edits107"));
            // Keep the verified workspace leased until the final exit. Never
            // replay an intent supplied by the game or interrupt a running VM.
            if(result==RESULT_RESTART_RPG&&rpgSession!=null){
                restartRpg=true;
                if(activityResumed)getWindow().getDecorView().postDelayed(reopenRpg,1200);
            }else finishRpgSession();
            return;
        }
        if(request==VN_REQUEST102){
            ForjaDiagnostics116.record(this,"vn","Retorno do motor: "+result);
            vnRunning102=false;java.io.File workspace=vnWorkspace103;vnWorkspace103=null;
            String gameId=vnGameId107;vnGameId107=null;
            if(folders!=null){
                folders.returnVnMetadata109(gameId);
                folders.releaseVnWorkspace103(workspace);
                if(result==RESULT_OK&&data!=null&&gameId!=null)folders.returnVnControlEdits107(gameId,data.getStringExtra("forja_control_edits107"));
            }
            finishTranslationExtraction117();
            return;
        }
        if(request==ALL_FILES_SETTINGS){finishStorageAuthorization();return;}
        if(request==ForjaFolders.ROOT_MIGRATION_REQUEST109&&folders!=null){folders.rootMigrationSelected109(result,data);return;}
        if (request == ForjaFolders.REQUEST && folders != null) { folders.selected(result, data); return; }
        if(request==ForjaFolders.TRANSLATION_REQUEST117&&folders!=null){folders.translationSelected117(result,data);return;}
        if (request == ForjaFolders.BACKUP_EXPORT_REQUEST79 && folders != null) { folders.backupExportSelected79(result, data); return; }
        if (request == PICK_FILES && pendingPicker != null) {
            ValueCallback<Uri[]> cb = pendingPicker;
            pendingPicker = null;
            cb.onReceiveValue(WebChromeClient.FileChooserParams.parseResult(result, data));
        }
    }
    @Override protected void onResume() {
        super.onResume();
        // A restart is still the same RPG session. Back up only on final return.
        if(folders!=null&&!vnSessionActive110()&&!restartRpg)folders.returned106();
        activityResumed=true;
        if(restartRpg){
            getWindow().getDecorView().removeCallbacks(reopenRpg);
            getWindow().getDecorView().postDelayed(reopenRpg,1200);
        }
        if(web!=null)web.onResume();
        syncGamepadFocus();
        applyGameImmersion();
        if(web!=null) web.evaluateJavascript("window.ForjaNativeResume56 && window.ForjaNativeResume56()",null);
    }
    private void syncGamepadFocus(){
        if(gamepads==null)return;
        if(activityResumed&&hasWindowFocus())gamepads.resume();else gamepads.pause();
    }
    @Override public void onWindowFocusChanged(boolean hasFocus){super.onWindowFocusChanged(hasFocus);syncGamepadFocus();applyGameImmersion();}
    @Override protected void onPause(){activityResumed=false;syncGamepadFocus();getWindow().getDecorView().removeCallbacks(reopenRpg);applyGameImmersion();if(web!=null)web.onPause();super.onPause();}
    @Override public boolean dispatchKeyEvent(android.view.KeyEvent event){return gamepads!=null&&gamepads.key(event)||super.dispatchKeyEvent(event);}
    @Override public boolean dispatchGenericMotionEvent(android.view.MotionEvent event){return gamepads!=null&&gamepads.motion(event)||super.dispatchGenericMotionEvent(event);}
    @Override public void onBackPressed() {
        if (web == null) { super.onBackPressed(); return; }
        // System Back is navigation, not a keyboard key that a game can remap or hold.
        // Reuse the original UI's remote navigation logic, including the virtual keyboard.
        web.evaluateJavascript("window.ForjaNativeBack92 && window.ForjaNativeBack92()", null);
    }
    @Override protected void onSaveInstanceState(Bundle state) {
        if(web!=null)web.saveState(state);
        state.putBoolean("vn.running109",vnRunning102);
        state.putBoolean("rpg.running113",rpgRunning113);
        if(rpgRunning113&&rpgSession!=null){state.putParcelable("rpg.session",rpgSession);state.putBoolean("rpg.restart",restartRpg);}
        if(rpgRunning113&&rpgGameId107!=null)state.putString("rpg.game107",rpgGameId107);
        if(rpgRunning113&&rpgWorkspace113!=null)state.putString("rpg.workspace113",rpgWorkspace113.getPath());
        if(vnRunning102&&vnGameId107!=null){
            state.putString("vn.game109",vnGameId107);
            if(vnWorkspace103!=null)state.putString("vn.workspace109",vnWorkspace103.getPath());
        }
        super.onSaveInstanceState(state);
    }
    @Override protected void onDestroy() {
        if (pendingPicker != null) { pendingPicker.onReceiveValue(null); pendingPicker = null; }
        if (folders != null) { folders.close(); folders = null; }
        if(gamepads!=null){gamepads.close();gamepads=null;}
        if (web != null) { web.removeJavascriptInterface("ForjaFolders"); web.removeJavascriptInterface("ForjaDisplay92"); web.destroy(); web = null; }
        super.onDestroy();
    }
}

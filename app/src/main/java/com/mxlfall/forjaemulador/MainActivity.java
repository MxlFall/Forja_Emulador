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
import android.webkit.MimeTypeMap;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.util.Collections;
import java.util.Locale;

/** Hosts the original Hatchable interface from APK assets, without a server or native emulator. */
public final class MainActivity extends Activity {
    private static final String HOST = "appassets.androidplatform.net";
    private static final String HOME = "https://" + HOST + "/index.html";
    private static final int PICK_FILES = 40;
    private boolean activityResumed;
    private boolean television;
    private int desiredOrientation=ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED;
    private WebView web;
    private ForjaFolders folders;
    private NativeGamepads gamepads;
    private ValueCallback<Uri[]> pendingPicker;

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        UiModeManager mode=(UiModeManager)getSystemService(UI_MODE_SERVICE);
        television=mode!=null&&mode.getCurrentModeType()==Configuration.UI_MODE_TYPE_TELEVISION;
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
            @Override public void onPageFinished(WebView view,String url){if(gamepads!=null&&isLocal(Uri.parse(url)))gamepads.publish();}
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
        @JavascriptInterface public boolean isTelevision(){return television;}
        @JavascriptInterface public void orientation(String value){
            final int requested;
            if("portrait".equals(value))requested=ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT;
            else if("landscape".equals(value))requested=ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE;
            else if("auto".equals(value))requested=ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED;
            else return;
            runOnUiThread(()->{
                if(isFinishing()||isDestroyed())return;
                desiredOrientation=requested;
                applyDisplayOrientation();
            });
        }
    }
    private void applyDisplayOrientation(){
        int next=television||isInMultiWindowMode()?ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED:desiredOrientation;
        if(getRequestedOrientation()!=next)setRequestedOrientation(next);
    }
    @Override public void onMultiWindowModeChanged(boolean inMultiWindow,Configuration config){
        super.onMultiWindowModeChanged(inMultiWindow,config);
        applyDisplayOrientation();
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
    @Override protected void onActivityResult(int request, int result, Intent data) {
        super.onActivityResult(request, result, data);
        if (request == ForjaFolders.REQUEST && folders != null) { folders.selected(result, data); return; }
        if (request == ForjaFolders.BACKUP_EXPORT_REQUEST79 && folders != null) { folders.backupExportSelected79(result, data); return; }
        if (request == PICK_FILES && pendingPicker != null) {
            ValueCallback<Uri[]> cb = pendingPicker;
            pendingPicker = null;
            cb.onReceiveValue(WebChromeClient.FileChooserParams.parseResult(result, data));
        }
    }
    @Override protected void onResume() {
        super.onResume();
        activityResumed=true;
        syncGamepadFocus();
        if(web!=null) web.evaluateJavascript("window.ForjaNativeResume56 && window.ForjaNativeResume56()",null);
    }
    private void syncGamepadFocus(){
        if(gamepads==null)return;
        if(activityResumed&&hasWindowFocus())gamepads.resume();else gamepads.pause();
    }
    @Override public void onWindowFocusChanged(boolean hasFocus){super.onWindowFocusChanged(hasFocus);syncGamepadFocus();}
    @Override protected void onPause(){activityResumed=false;syncGamepadFocus();super.onPause();}
    @Override public boolean dispatchKeyEvent(android.view.KeyEvent event){return gamepads!=null&&gamepads.key(event)||super.dispatchKeyEvent(event);}
    @Override public boolean dispatchGenericMotionEvent(android.view.MotionEvent event){return gamepads!=null&&gamepads.motion(event)||super.dispatchGenericMotionEvent(event);}
    @Override public void onBackPressed() {
        if (web == null) { super.onBackPressed(); return; }
        // System Back is navigation, not a keyboard key that a game can remap or hold.
        // Reuse the original UI's remote navigation logic, including the virtual keyboard.
        web.evaluateJavascript("window.ForjaNativeBack92 && window.ForjaNativeBack92()", null);
    }
    @Override protected void onSaveInstanceState(Bundle state) { if (web != null) web.saveState(state); super.onSaveInstanceState(state); }
    @Override protected void onDestroy() {
        if (pendingPicker != null) { pendingPicker.onReceiveValue(null); pendingPicker = null; }
        if (folders != null) { folders.close(); folders = null; }
        if(gamepads!=null){gamepads.close();gamepads=null;}
        if (web != null) { web.removeJavascriptInterface("ForjaFolders"); web.removeJavascriptInterface("ForjaDisplay92"); web.destroy(); web = null; }
        super.onDestroy();
    }
}

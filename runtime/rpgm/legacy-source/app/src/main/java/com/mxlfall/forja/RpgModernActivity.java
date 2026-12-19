package com.mxlfall.forja;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.graphics.Color;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.view.*;
import android.webkit.*;
import android.widget.*;
import java.io.*;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.*;
import org.json.JSONArray;

/** Local web runtime; the selected game is the only readable resource root. */
public final class RpgModernActivity extends Activity {
    private static boolean webDirectoryReady;
    private WebView web;
    private RpgWebFiles files;
    private RpgWebSaves saves,extraSlots;
    private byte[] savePatch,mediaPatch,desktopPatch,performancePatch=new byte[0];
    private RpgDesktopFiles desktop;
    private RpgPluginData pluginData;
    private RpgModernConfig modernConfig;
    private RpgCoreOverrides coreOverrides;
    private Game currentGame;
    private org.json.JSONObject translationPatch;
    private LinearLayout drawer;
    private ForjaControlLayout controls;
    private LinearLayout editorToolbar;
    private View menuControl,cameraControl;
    private final Map<String,View> toolButtons=new LinkedHashMap<>();
    private boolean quickLoadPending,warnedIncompatibleButtons;
    private boolean gameControlsShown;
    private boolean controlsBeforeEdit;
    private ScrollView drawerContainer;
    private View menuShade;
    private String drawerPage="home";
    private FrameLayout overlay;
    private ForjaCompactKeyboard keyboard;
    private boolean automaticKeyboard;
    private String autoInputSeen="";
    private final android.os.Handler autoKeyboardHandler=new android.os.Handler(android.os.Looper.getMainLooper());
    private final Runnable autoKeyboardTick=new Runnable(){
        @Override public void run(){
            if(closing||activityPaused||web==null||!"auto".equals(keyboardMode()))return;
            if(hasWindowFocus()&&hiddenSceneCover==null&&nativeVideo==null&&videoContainer==null&&drawerContainer!=null&&drawerContainer.getVisibility()!=View.VISIBLE&&controls!=null&&!controls.isEditing()&&(keyboard==null||automaticKeyboard)){
                final WebView current=web;
                current.evaluateJavascript("(function(){var e=document.activeElement;var f=window.__forjaInputFocus||(window.__forjaInputFocus={seq:0,field:null});var valid=e&&!e.disabled&&!e.readOnly&&(e.tagName==='TEXTAREA'||(e.tagName==='INPUT'&&/^(text|search|url|tel)$/.test(e.type)))&&typeof e.selectionStart==='number'&&typeof e.setRangeText==='function';if(!valid){f.field=null;return '';}if(f.field!==e){f.field=e;f.seq++;}return String(f.seq);})()",result->{
                    if(current!=web||closing||activityPaused||!"auto".equals(keyboardMode())||!hasWindowFocus()||drawerContainer.getVisibility()==View.VISIBLE||hiddenSceneCover!=null||nativeVideo!=null||videoContainer!=null||controls.isEditing())return;
                    String token="";try{token=new JSONArray("["+result+"]").optString(0,"");}catch(Exception ignored){}
                    if(token.isEmpty()){autoInputSeen="";if(automaticKeyboard&&keyboard!=null)keyboard.dismiss();return;}
                    if(!token.equals(autoInputSeen)){if(automaticKeyboard&&keyboard!=null)keyboard.dismiss();if(keyboard==null){autoInputSeen=token;showGameKeyboard(true);}}
                    else if(automaticKeyboard)hideAndroidKeyboard();
                });
            }
            autoKeyboardHandler.postDelayed(this,500);
        }
    };
    private ForjaGamepad gamepad;
    private ForjaVirtualStick virtualStick;
    private final java.util.List<View> directionButtons=new java.util.ArrayList<>();
    private android.content.SharedPreferences controlPrefs;
    private ForjaProfileMenu profileMenu;
    private boolean universalControls;
    private String inheritedStick;
    private int inheritedStickModel=1;
    private ForjaButtonArt buttonArt;
    private final Map<String,ImageButton> skinButtons=new LinkedHashMap<>();
    private final Map<String,android.graphics.drawable.Drawable> defaultSkins=new HashMap<>();
    private final Map<String,String> currentSkins=new LinkedHashMap<>();
    private Map<String,String> inheritedSkins=Collections.emptyMap();
    private final Map<String,View> keyViews=new LinkedHashMap<>();
    private final Map<String,Integer> baseCommands=new LinkedHashMap<>();
    private final Map<String,String> currentButtons=new LinkedHashMap<>();
    private final Map<String,String> requestedButtons=new LinkedHashMap<>();
    private Map<String,String> inheritedButtons=Collections.emptyMap();
    private static final String BUTTON_PREFIX="button.v1.";
    private static final int MAX_EXTRA_BUTTONS=12;
    private static final int[] TOUCH_KEYS=ForjaProfileRules.modernRpgKeys();
    private static final String[] TOUCH_ACTIONS=ForjaProfileRules.commandIds(ForjaProfileRules.CommandEngine.RPG_MODERN);
    private static final String[] TOUCH_LABELS=ForjaProfileRules.commandLabels(ForjaProfileRules.CommandEngine.RPG_MODERN);
    private static final String[] TOUCH_ART=ForjaControlPreviews.COMMAND_ART.clone();
    private boolean slotsBusy=false,slotsOpen=false;
    private String slotsMode="save";
    private JSONArray nativeSlots=new JSONArray();
    private boolean closing;
    private File diagnosticFile;
    private final StringBuilder diagnostic=new StringBuilder();
    private FrameLayout videoContainer,nativeVideoLayer;
    private VideoView nativeVideo;
    private String nativeVideoToken;
    private View hiddenSceneCover;
    private boolean controlsBeforeHide;
    private boolean nativePrepared,nativePaused,activityPaused;
    private AlertDialog videoFailureDialog;
    private int nativeLastPosition;
    private long nativeLastProgress;
    private WebChromeClient.CustomViewCallback videoCallback;
    static Intent intent(Context c,Game g){
        return new Intent(c,RpgModernActivity.class).putExtra("forja_name",g.name).putExtra("forja_uri",g.uri);
    }
    @Override protected void onCreate(Bundle state){
        super.onCreate(state);
        try{
            String source=getIntent().getStringExtra("forja_uri"),name=getIntent().getStringExtra("forja_name");
            if(source==null||name==null||name.trim().isEmpty())throw new IOException("Selecione um jogo na biblioteca.");
            Game game=new Game(name,"RPG Maker",source);currentGame=game;
            String controlId=RenPyGames.digest(source);
            keyboardPositionScope=controlId;
            gamepad=new ForjaGamepad(this,inputState,controlId);
            if(menuControl!=null&&cameraControl!=null)gamepad.setLauncherActions(menuControl,cameraControl);
            controlPrefs=getSharedPreferences("forja-touch-v1-"+controlId,MODE_PRIVATE);
            File original=RenPyGames.resolveExternalFolder(this,source).getCanonicalFile();
            String kind=PcGameValidator.rpg(original);
            if(!kind.equals("RPG Maker MV")&&!kind.equals("RPG Maker MZ"))throw new IOException("Selecione um jogo MV ou MZ.");
            profileMenu=new ForjaProfileMenu(this,kind,controlId,new ForjaProfileMenu.Host(){
                public Map<String,String> capture(){return captureControlProfile();}
                public void apply(ForjaProfileStore.Snapshot state){applyControlProfile(state,kind,controlId);}
            });
            File home=GameData.ensure(this,game).getCanonicalFile();
            String op=original.getPath(),hp=home.getPath();
            if(op.equals(hp)||op.startsWith(hp+File.separator)||hp.startsWith(op+File.separator))
                throw new IOException("Pasta do jogo e dados devem permanecer separadas.");
            files=new RpgWebFiles(original,RenPyGames.digest(home.getName()));
            desktop=new RpgDesktopFiles(files);
            diagnosticFile=GameData.safeChild(ForjaFolders.dir(home,"logs"),"rpg-modern.txt");
            recordDiagnostic("Motor: "+files.engine+" / Android "+Build.VERSION.SDK_INT);
            try{modernConfig=RpgModernConfig.read(home);}catch(IOException e){modernConfig=new RpgModernConfig();recordDiagnostic("Configuração MV/MZ inválida; usando padrão");}
            if(modernConfig.cores)try{coreOverrides=RpgCoreOverrides.load(RpgModernConfig.coreFolder(home),files.engine);}catch(IOException e){recordDiagnostic("CoreScripts alternativos indisponíveis; usando conjunto original: "+e.getMessage());}
            if(modernConfig.desktop)pluginData=new RpgPluginData(ForjaFolders.dir(ForjaFolders.dir(home,"Confs"),"PluginData"));
            saves=new RpgWebSaves(ForjaFolders.dir(ForjaFolders.dir(home,"Saves"),files.engine));
            extraSlots=new RpgWebSaves(ForjaFolders.dir(ForjaFolders.dir(home,"Slots"),files.engine));
            try{
                File translationDir=ForjaFolders.dir(ForjaFolders.dir(home,"Confs"),"Traducao");
                if(ForjaTranslations.enabled(translationDir))translationPatch=ForjaTranslations.patch(translationDir);
            }catch(Exception e){android.util.Log.w("ForjaModern","Translation unavailable; using original data",e);}
            try(InputStream in=getAssets().open("forja-modern-save.js")){savePatch=readBounded(in,65536);}
            try(InputStream in=getAssets().open("forja-modern-media.js")){mediaPatch=readBounded(in,65536); }
            int renderLimit=RpgModernPerformance.limit(this,home);
            if(renderLimit>0)try(InputStream in=getAssets().open("forja-modern-performance.js")){
                byte[] code=readBounded(in,65536);
                ByteArrayOutputStream out=new ByteArrayOutputStream();out.write(("\nwindow.__forjaRenderLimit="+renderLimit+";\n").getBytes(StandardCharsets.UTF_8));out.write(code);performancePatch=out.toByteArray();
            }
            if(modernConfig.desktop)try(InputStream in=getAssets().open("forja-desktop.js")){desktopPatch=readBounded(in,65536); }else desktopPatch=new byte[0];
            if(Build.VERSION.SDK_INT>=28&&!webDirectoryReady){
                WebView.setDataDirectorySuffix("forja-modern");webDirectoryReady=true;
            }
            configureWindow();
            web=new WebView(this);
            WebSettings settings=web.getSettings();
            settings.setJavaScriptEnabled(true);
            settings.setDomStorageEnabled(true);
            settings.setAllowFileAccess(false);
            settings.setAllowContentAccess(false);
            settings.setAllowFileAccessFromFileURLs(false);
            settings.setAllowUniversalAccessFromFileURLs(false);
            settings.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);
            settings.setBlockNetworkLoads(true);
            settings.setJavaScriptCanOpenWindowsAutomatically(false);
            settings.setSupportMultipleWindows(false);
            settings.setGeolocationEnabled(false);
            settings.setMediaPlaybackRequiresUserGesture(false);
            settings.setCacheMode(WebSettings.LOAD_NO_CACHE);
            if(Build.VERSION.SDK_INT>=26)settings.setSafeBrowsingEnabled(false);
            web.setBackgroundColor(Color.BLACK);
            web.addJavascriptInterface(new SaveBridge(),"ForjaSaves");
            web.addJavascriptInterface(new ResourceBridge(),"ForjaResources");
            web.addJavascriptInterface(new DesktopBridge(),"ForjaFiles");
            web.setWebViewClient(new WebViewClient(){
                @Override public WebResourceResponse shouldInterceptRequest(WebView view,WebResourceRequest request){return respond(request);}
                @Override public boolean shouldOverrideUrlLoading(WebView view,WebResourceRequest request){return !owns(request.getUrl());}
                @Override public boolean shouldOverrideUrlLoading(WebView view,String url){return !owns(Uri.parse(url));}
                @Override public void onReceivedError(WebView view,WebResourceRequest request,WebResourceError error){
                    if(request.isForMainFrame()&&!closing)Toast.makeText(RpgModernActivity.this,"Não foi possível abrir o jogo MV/MZ.",Toast.LENGTH_LONG).show();
                }
                @Override public boolean onRenderProcessGone(WebView view,RenderProcessGoneDetail detail){
                    Toast.makeText(RpgModernActivity.this,"O motor WebView encerrou a execução.",Toast.LENGTH_LONG).show();
                    if(web==view){android.view.ViewParent p=view.getParent();if(p instanceof ViewGroup)((ViewGroup)p).removeView(view);view.destroy();web=null;}
                    finish();return true;
                }
            });
            web.setWebChromeClient(new WebChromeClient(){
                @Override public void onPermissionRequest(PermissionRequest request){request.deny();}
                @Override public android.graphics.Bitmap getDefaultVideoPoster(){
                    android.graphics.Bitmap poster=android.graphics.Bitmap.createBitmap(2,2,android.graphics.Bitmap.Config.ARGB_8888);poster.eraseColor(Color.BLACK);return poster;
                }
                @Override public void onShowCustomView(View view,CustomViewCallback callback){showGameVideo(view,callback);}
                @Override public void onHideCustomView(){hideGameVideo();}
                @Override public boolean onConsoleMessage(ConsoleMessage m){
                    if(m.message().startsWith("FORJA_DIAG ")||m.messageLevel()==ConsoleMessage.MessageLevel.ERROR)
                        recordDiagnostic(m.message()+" @ "+m.sourceId()+":"+m.lineNumber());
                    if((getApplicationInfo().flags&ApplicationInfo.FLAG_DEBUGGABLE)!=0&&(m.message().startsWith("FORJA_MODERN_SMOKE")||m.message().startsWith("Forja: ")||m.messageLevel()==ConsoleMessage.MessageLevel.ERROR))
                        android.util.Log.i("ForjaModern",m.message());
                    return true;
                }
            });
            web.setDownloadListener((u,a,d,m,l)->Toast.makeText(this,"Downloads externos bloqueados.",Toast.LENGTH_SHORT).show());
            if(Build.VERSION.SDK_INT>=24){
                ServiceWorkerController sw=ServiceWorkerController.getInstance();
                ServiceWorkerWebSettings w=sw.getServiceWorkerWebSettings();
                w.setAllowFileAccess(false);w.setAllowContentAccess(false);w.setBlockNetworkLoads(true);
                sw.setServiceWorkerClient(new ServiceWorkerClient(){
                    @Override public WebResourceResponse shouldInterceptRequest(WebResourceRequest request){return respond(request);}
                });
            }
            buildLayout();
            profileMenu.refresh();
            web.loadUrl(files.entry());
        }catch(Exception e){
            android.util.Log.e("ForjaModern","Falha ao iniciar MV/MZ",e);
            Toast.makeText(this,"RPG Maker: "+e.getMessage(),Toast.LENGTH_LONG).show();finish();
        }
    }
    private void showGameVideo(View view,WebChromeClient.CustomViewCallback callback){
        finishControlLayout(false);releaseKeys();
        if(videoContainer!=null){if(callback!=null)callback.onCustomViewHidden();return;}
        recordDiagnostic("Video: fullscreen solicitado");
        ViewGroup content=findViewById(android.R.id.content);
        if(content==null||view.getParent()!=null){if(callback!=null)callback.onCustomViewHidden();return;}
        showScene();
        videoContainer=new FrameLayout(this);videoContainer.setBackgroundColor(Color.BLACK);
        videoContainer.addView(view,new FrameLayout.LayoutParams(-1,-1,Gravity.CENTER));
        content.addView(videoContainer,new ViewGroup.LayoutParams(-1,-1));videoCallback=callback;
        configureWindow();
    }
    private void hideGameVideo(){
        if(videoContainer==null)return;
        FrameLayout layer=videoContainer;WebChromeClient.CustomViewCallback callback=videoCallback;
        videoContainer=null;videoCallback=null;
        ViewParent parent=layer.getParent();if(parent instanceof ViewGroup)((ViewGroup)parent).removeView(layer);
        layer.removeAllViews();if(callback!=null)callback.onCustomViewHidden();
        configureWindow();
    }
    private void recordDiagnostic(String message){
        if(diagnosticFile==null)return;
        String line=message.length()>4096?message.substring(0,4096):message;
        diagnostic.append(android.os.SystemClock.elapsedRealtime()).append(" ").append(line).append("\n");
        if(diagnostic.length()>48000)diagnostic.delete(0,diagnostic.length()-48000);
        try{GameData.write(diagnosticFile,diagnostic.toString());}catch(IOException ignored){}
    }
    private void showDiagnostic(){
        String report=diagnostic.length()==0?"Nenhum evento registrado.":diagnostic.toString();
        new AlertDialog.Builder(this).setTitle("Diagnóstico RPG Maker").setMessage(report)
            .setPositiveButton("Fechar",null).setNeutralButton("Copiar",(d,w)->{
                ((android.content.ClipboardManager)getSystemService(CLIPBOARD_SERVICE)).setPrimaryClip(android.content.ClipData.newPlainText("Forja RPG Maker",report));
            }).show();
    }
    private void configureWindow(){
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON|WindowManager.LayoutParams.FLAG_FULLSCREEN);
        getWindow().getDecorView().setSystemUiVisibility(5894);
    }
    private boolean owns(Uri uri){try{return files.owns(URI.create(uri.toString()));}catch(Exception e){return false;}}
    private static byte[] readBounded(InputStream in,int cap)throws IOException{
        ByteArrayOutputStream out=new ByteArrayOutputStream();byte[] buffer=new byte[8192];int n;
        while((n=in.read(buffer))!=-1){if(out.size()+n>cap)throw new IOException("Arquivo excede limite.");out.write(buffer,0,n);}
        return out.toByteArray();
    }
    private WebResourceResponse message(int status,String reason){
        return new WebResourceResponse("text/plain","UTF-8",status,reason,
            Collections.singletonMap("Cache-Control","no-store"),new ByteArrayInputStream(new byte[0]));
    }
    private WebResourceResponse respond(WebResourceRequest request){
        if(!owns(request.getUrl()))return message(403,"Forbidden");
        String method=request.getMethod();
        if(!"GET".equals(method)&&!"HEAD".equals(method))return message(405,"Method Not Allowed");
        try{
            File f=files.resolve(URI.create(request.getUrl().toString()));
            if(!f.isFile()||!f.canRead()){
                URI u=URI.create(request.getUrl().toString());String p=u.getPath(),ext="";
                if(p.startsWith("/audio/")){
                    if(p.endsWith(".m4a"))ext=".ogg";else if(p.endsWith(".ogg"))ext=".m4a";
                    else if(p.endsWith(".rpgmvm"))ext=".rpgmvo";else if(p.endsWith(".rpgmvo"))ext=".rpgmvm";
                }
                if(!ext.isEmpty()){
                    File other=files.resolve(new URI("https",files.host,p.substring(0,p.lastIndexOf('.'))+ext,null));
                    if(other.isFile()&&other.canRead())f=other;
                }
                if(!f.isFile()||!f.canRead())return message(404,"Not Found");
            }
            if(coreOverrides!=null&&f.getParentFile().equals(new File(files.root,"js"))){File replacement=coreOverrides.file(f.getName());if(replacement!=null)f=replacement;}
            String mime=RpgWebFiles.mime(f);
            String encoding=mime.startsWith("text/")||mime.equals("application/javascript")||mime.equals("application/json")||mime.equals("image/svg+xml")?"UTF-8":null;
            Map<String,String> headers=new HashMap<>();
            headers.put("Cache-Control","no-store");
            headers.put("X-Content-Type-Options","nosniff");
            File requested=files.resolve(URI.create(request.getUrl().toString()));
            if(requested.equals(new File(files.root,"js/"+(files.engine.equals("MZ")?"rmmz_core.js":"rpg_core.js")))){
                byte[] code;
                try(InputStream in=new FileInputStream(f)){code=readBounded(in,16*1024*1024);}
                headers.put("Content-Length",Long.toString((long)desktopPatch.length+code.length+1+performancePatch.length));
                InputStream body="HEAD".equals(method)?new ByteArrayInputStream(new byte[0]):
                    new SequenceInputStream(new ByteArrayInputStream(code),new SequenceInputStream(new ByteArrayInputStream(new byte[]{10}),new SequenceInputStream(new ByteArrayInputStream(desktopPatch),new ByteArrayInputStream(performancePatch))));
                return new WebResourceResponse(mime,encoding,200,"OK",headers,body);
            }
            if(files.managers(requested)){
                byte[] code;
                try(InputStream in=new FileInputStream(f)){code=readBounded(in,16*1024*1024);}
                headers.put("Content-Length",Long.toString((long)code.length+savePatch.length+mediaPatch.length));
                InputStream body="HEAD".equals(method)?new ByteArrayInputStream(new byte[0]):
                    new SequenceInputStream(new ByteArrayInputStream(code),new SequenceInputStream(new ByteArrayInputStream(savePatch),new ByteArrayInputStream(mediaPatch)));
                return new WebResourceResponse(mime,encoding,200,"OK",headers,body);
            }
            if(files.engine.equals("MV")&&f.getParentFile().equals(new File(files.root,"js/plugins"))&&
                (f.getName().equals("SRD_GameUpgrade.js")||f.getName().equals("SRD_PreloaderCore.js"))&&f.length()<=2*1024*1024){
                String source;
                try(InputStream in=new FileInputStream(f)){source=new String(readBounded(in,2*1024*1024),StandardCharsets.UTF_8);}
                String adapted=RpgMvCompat.adapt(f.getName(),source);
                if(!source.equals(adapted)){
                    byte[] data=adapted.getBytes(StandardCharsets.UTF_8);
                    headers.put("Content-Length",Integer.toString(data.length));
                    return new WebResourceResponse(mime,encoding,200,"OK",headers,new ByteArrayInputStream("HEAD".equals(method)?new byte[0]:data));
                }
            }
            if(translationPatch!=null&&RpgModernTranslations.isData(files,f)){
                byte[] data=null;
                try{data=RpgModernTranslations.translated(files,f,translationPatch);}
                catch(Exception e){android.util.Log.w("ForjaModern","Translation fallback: "+f.getName(),e);}
                if(data!=null){
                    headers.put("Content-Length",Integer.toString(data.length));
                    return new WebResourceResponse(mime,encoding,200,"OK",headers,
                        new ByteArrayInputStream("HEAD".equals(method)?new byte[0]:data));
                }
            }
            long size=f.length(),first=0,length=size;int status=200;
            String range=null;
            for(Map.Entry<String,String> e:request.getRequestHeaders().entrySet())if(e.getKey().equalsIgnoreCase("Range"))range=e.getValue();
            headers.put("Accept-Ranges","bytes");
            if(range!=null){
                try{
                    RpgWebFiles.Range r=RpgWebFiles.Range.parse(range,size);
                    first=r.first;length=r.length();status=206;
                    headers.put("Content-Range","bytes "+r.first+"-"+r.last+"/"+size);
                }catch(IOException e){
                    headers.put("Content-Range","bytes */"+size);
                    return new WebResourceResponse(mime,encoding,416,"Range Not Satisfiable",headers,new ByteArrayInputStream(new byte[0]));
                }
            }
            headers.put("Content-Length",Long.toString(length));
            InputStream body="HEAD".equals(method)?new ByteArrayInputStream(new byte[0]):RpgWebFiles.stream(f,first,length);
            return new WebResourceResponse(mime,encoding,status,status==206?"Partial Content":"OK",headers,body);
        }catch(Exception e){return message(403,"Forbidden");}
    }
    private void stopNativeVideo(){
        VideoView old=nativeVideo;FrameLayout layer=nativeVideoLayer;
        nativeVideo=null;nativeVideoLayer=null;nativeVideoToken=null;nativePrepared=false;nativePaused=false;
        if(old!=null)old.stopPlayback();
        if(layer!=null&&layer.getParent() instanceof ViewGroup)((ViewGroup)layer.getParent()).removeView(layer);
    }
    private void nativeVideoResult(String token,boolean ok,int position,int duration){
        if(!token.equals(nativeVideoToken))return;
        recordDiagnostic("Video nativo "+(ok?"concluido":"falhou")+" position="+position+" duration="+duration);
        if((getApplicationInfo().flags&ApplicationInfo.FLAG_DEBUGGABLE)!=0)
            android.util.Log.i("ForjaModern","FORJA_NATIVE_VIDEO "+(ok?"COMPLETE":"ERROR")+" "+position+"/"+duration);
        stopNativeVideo();
        if(web!=null&&!closing)web.evaluateJavascript("window.ForjaNativeVideoResult&&window.ForjaNativeVideoResult("+
            org.json.JSONObject.quote(token)+","+ok+","+position+","+duration+")",null);
    }
    private void startNativeVideo(File movie,String token,float volume){
        if(closing||web==null||isFinishing())return;
        showScene();finishControlLayout(false);releaseKeys();
        stopNativeVideo();
        nativeVideoToken=token;nativePaused=activityPaused;nativeLastPosition=0;nativeLastProgress=android.os.SystemClock.elapsedRealtime();
        try{
            FrameLayout layer=new FrameLayout(this);layer.setBackgroundColor(Color.BLACK);
            VideoView player=new VideoView(this);player.setFocusable(false);player.setFocusableInTouchMode(false);
            nativeVideoLayer=layer;nativeVideo=player;
            layer.addView(player,new FrameLayout.LayoutParams(-1,-1,Gravity.CENTER));
            overlay.addView(layer,1,new FrameLayout.LayoutParams(-1,-1));
            player.setOnPreparedListener(mp->{
                if(player!=nativeVideo)return;
                nativePrepared=true;nativeLastProgress=android.os.SystemClock.elapsedRealtime();mp.setVolume(volume,volume);
                if(!nativePaused)player.start();
            });
            player.setOnCompletionListener(mp->{
                if(player!=nativeVideo)return;
                int position=mp.getCurrentPosition(),duration=mp.getDuration();
                nativeVideoResult(token,duration>0&&position>=duration-1000,position,duration);
            });
            player.setOnErrorListener((mp,what,extra)->{
                if(player==nativeVideo){recordDiagnostic("Video nativo erro "+what+"/"+extra);nativeVideoResult(token,false,0,0);}
                return true;
            });
            player.setVideoURI(Uri.fromFile(movie));
            recordDiagnostic("Video nativo iniciado: "+movie.getName());
            overlay.postDelayed(()->checkNativeProgress(token,player),1000);
        }catch(Exception e){nativeVideoResult(token,false,0,0);}
    }
    private void checkNativeProgress(String token,VideoView player){
        if(!token.equals(nativeVideoToken)||player!=nativeVideo||closing)return;
        long now=android.os.SystemClock.elapsedRealtime();
        if(nativePaused||activityPaused)nativeLastProgress=now;
        else{
            int position=0;
            try{if(nativePrepared)position=player.getCurrentPosition();}catch(Exception ignored){}
            if(position>nativeLastPosition+40){nativeLastPosition=position;nativeLastProgress=now;}
            if(now-nativeLastProgress>=15000){
                recordDiagnostic("Video nativo sem progresso: "+position);
                nativeVideoResult(token,false,position,0);return;
            }
        }
        overlay.postDelayed(()->checkNativeProgress(token,player),1000);
    }
    private void movieDecision(String id,String choice){
        if(web!=null&&!closing)web.evaluateJavascript("window.ForjaVideoDecision&&window.ForjaVideoDecision("+org.json.JSONObject.quote(id)+","+org.json.JSONObject.quote(choice)+")",null);
    }
    private void showVideoFailure(String id,String name){
        if(closing||isFinishing()||web==null)return;
        if(videoFailureDialog!=null)videoFailureDialog.dismiss();
        videoFailureDialog=new AlertDialog.Builder(this).setTitle("Não foi possível reproduzir o vídeo")
            .setMessage(name+"\nO vídeo não avançou ou apresentou erro. Você pode tentar novamente ou ignorar esta cena de vídeo. Ignorar não é uma reprodução bem-sucedida.")
            .setCancelable(false).setPositiveButton("Tentar novamente",(d,w)->movieDecision(id,"retry"))
            .setNeutralButton("Ignorar vídeo",(d,w)->movieDecision(id,"skip"))
            .setNegativeButton("Sair",(d,w)->quit()).create();
        videoFailureDialog.show();
    }
    public final class DesktopBridge {
        private String ok(Object value)throws org.json.JSONException{return new org.json.JSONObject().put("ok",true).put("value",value==null?org.json.JSONObject.NULL:value).toString();}
        private String error(Exception e){
            return "{\"ok\":false,\"error\":\"Game resource unavailable or access denied\"}";
        }
        private boolean user(String path)throws IOException{if(!modernConfig.desktop)throw new IOException("Desktop disabled");if(RpgPluginData.owns(path)){if(pluginData==null)throw new IOException("Plugin storage disabled");return true;}return false;}
        @JavascriptInterface public String stat(String path){
            try{long[] s=user(path)?pluginData.stat(path):desktop.stat(path);return ok(s==null?null:new JSONArray().put(s[0]).put(s[1]).put(s[2]));}
            catch(Exception e){return error(e);}
        }
        @JavascriptInterface public String list(String path){
            try{return ok(new JSONArray(Arrays.asList(user(path)?pluginData.list(path):desktop.list(path))));}
            catch(Exception e){return error(e);}
        }
        @JavascriptInterface public String read(String path){
            try{
                if(user(path))return ok(android.util.Base64.encodeToString(pluginData.read(path),android.util.Base64.NO_WRAP));
                File f=desktop.resolve(path);byte[] data=null;
                if(translationPatch!=null&&RpgModernTranslations.isData(files,f))
                    data=RpgModernTranslations.translated(files,f,translationPatch);
                if(data==null)data=desktop.read(path);
                if(data.length>RpgDesktopFiles.MAX_READ)throw new IOException("File too large");
                return ok(android.util.Base64.encodeToString(data,android.util.Base64.NO_WRAP));
            }catch(Exception e){return error(e);}
        }
        @JavascriptInterface public String media(String src,String kind,boolean encrypted){
            try{return desktop.media(src,kind,encrypted,kind.equals("audio")?modernConfig.audio:modernConfig.video);}catch(Exception e){return "";}
        }
        @JavascriptInterface public String write(String path,String value,boolean append){
            try{
                if(!user(path)||value==null||value.length()>6*1024*1024)throw new IOException("Read only");
                pluginData.write(path,android.util.Base64.decode(value,android.util.Base64.DEFAULT),append);return ok(true);
            }catch(Exception e){return error(e);}
        }
        @JavascriptInterface public String mkdir(String path,boolean recursive){
            try{if(!user(path))throw new IOException("Read only");pluginData.mkdir(path,recursive);return ok(true);}
            catch(Exception e){return error(e);}
        }
        @JavascriptInterface public String remove(String path,boolean directory){
            try{if(!user(path))throw new IOException("Read only");if(directory)pluginData.rmdir(path);else pluginData.unlink(path);return ok(true);}
            catch(Exception e){return error(e);}
        }
        @JavascriptInterface public boolean windowAction(String action){
            if(!modernConfig.desktop||closing)return false;
            if(action.equals("close")){runOnUiThread(()->quit());return true;}
            if(action.equals("focus")){runOnUiThread(()->{if(web!=null)web.requestFocus();});return true;}
            return false;
        }
    }
    public final class ResourceBridge {
        @JavascriptInterface public boolean nativePlay(String src,String token,double volume){
            if(token==null||!token.matches("[0-9]{1,16}")||Double.isNaN(volume)||Double.isInfinite(volume))return false;
            try{
                URI uri=URI.create(src);File movie=files.resolve(uri);
                if(!uri.getPath().startsWith("/movies/")||!movie.getName().endsWith(".mp4")||!movie.isFile()||!movie.canRead())return false;
                float v=(float)Math.max(0,Math.min(1,volume));
                runOnUiThread(()->startNativeVideo(movie,token,v));return true;
            }catch(Exception e){return false;}
        }
        @JavascriptInterface public void videoFailure(String id,String name){
            if(id==null||!id.matches("[0-9]{1,16}")||name==null||name.length()>300)return;
            runOnUiThread(()->showVideoFailure(id,name));
        }
        @JavascriptInterface public void nativeStop(String token){
            runOnUiThread(()->{if(token!=null&&token.equals(nativeVideoToken))stopNativeVideo();});
        }
        // Only names of matching game resources; no filesystem read/write or OS API.
        @JavascriptInterface public String list(String group,String folder,String extension){
            try{return new JSONArray(RpgMvCompat.list(files,group,folder,extension)).toString();}
            catch(Exception e){throw new IllegalArgumentException("Invalid game resource folder");}
        }
        @JavascriptInterface public String alternate(String src){
            try{return RpgMvCompat.alternate(files,src);}
            catch(Exception e){return "";}
        }
    }
    public final class SaveBridge {
        // Java null can become JS undefined through Chromium's Java bridge.
        // Always return a non-null JSON string with a typed payload.
        @JavascriptInterface public String read(String key){
            try{String value=saves.get(key);return new JSONArray().put(value==null?org.json.JSONObject.NULL:value).toString();}
            catch(IOException e){throw new IllegalStateException(e);}
        }
        @JavascriptInterface public void write(String key,String value){try{saves.set(key,value);}catch(IOException e){throw new IllegalStateException(e);}}
        @JavascriptInterface public void remove(String key){try{saves.remove(key);}catch(IOException e){throw new IllegalStateException(e);}}
        @JavascriptInterface public String keys(){try{return new JSONArray(Arrays.asList(saves.keys())).toString();}catch(IOException e){throw new IllegalStateException(e);}}
        private String extraKey(int id){if(id==6)return "forja-6";if(id==7)return "forja-quick";throw new IllegalArgumentException("Slot inválido.");}
        @JavascriptInterface public String slotRead(int id){
            try{String value=extraSlots.get(extraKey(id));return new JSONArray().put(value==null?org.json.JSONObject.NULL:value).toString();}
            catch(IOException e){throw new IllegalStateException(e);}
        }
        @JavascriptInterface public void slotWrite(int id,String value){try{extraSlots.set(extraKey(id),value);}catch(IOException e){throw new IllegalStateException(e);}}
        @JavascriptInterface public void slotRemove(int id){try{String key=extraKey(id);extraSlots.remove(key);try{extraSlots.preview(key,null);}catch(IOException ignored){}}catch(IOException e){throw new IllegalStateException(e);}}
        @JavascriptInterface public void slotPreview(int id,String key,String data){
            try{
                RpgWebSaves store=id>=6?extraSlots:saves;
                if(id>=6)key=extraKey(id);else if(id<1||id>5)throw new IOException("Slot inválido.");
                byte[] bytes=null;
                if(data!=null&&!data.isEmpty()){
                    if(!data.startsWith("data:image/png;base64,")||data.length()>120000)throw new IOException("Miniatura inválida.");
                    bytes=android.util.Base64.decode(data.substring(22),android.util.Base64.DEFAULT);
                }
                store.preview(key,bytes);
            }catch(Exception ex){android.util.Log.w("ForjaModern","Miniatura indisponível",ex);}
        }
    }
    private int dp(int n){return Math.round(n*getResources().getDisplayMetrics().density);}
    private LinearLayout row(){LinearLayout v=new LinearLayout(this);v.setGravity(Gravity.CENTER);v.setClipChildren(false);v.setMotionEventSplittingEnabled(true);return v;}
    private LinearLayout column(){LinearLayout v=new LinearLayout(this);v.setOrientation(LinearLayout.VERTICAL);v.setGravity(Gravity.CENTER_HORIZONTAL);v.setClipChildren(false);v.setMotionEventSplittingEnabled(true);return v;}
    private void buildLayout(){
        FrameLayout root=new FrameLayout(this);overlay=root;
        root.setMotionEventSplittingEnabled(true);
        root.setBackgroundColor(Color.BLACK);
        root.addView(web,new FrameLayout.LayoutParams(-1,-1));
        controls=new ForjaControlLayout(this,controlPrefs);
        buttonArt=new ForjaButtonArt(this);
        root.addView(controls,new FrameLayout.LayoutParams(-1,-1));
        directionButtons.add(addKey("up","▲","cursores_1/cima.png",38,29,29,false,38,67));
        directionButtons.add(addKey("left","◀","cursores_1/esquerda.png",37,29,29,false,9,38));
        directionButtons.add(addKey("right","▶","cursores_1/direita.png",39,29,29,false,67,38));
        directionButtons.add(addKey("down","▼","cursores_1/baixo.png",40,29,29,false,38,9));
        addKey("ok","OK","03_acao/ok.png",13,29,29,false,101,38);
        addKey("advance","Avançar","02_funcoes/avancar.png",90,54,24,true,9,81);
        addKey("back","Voltar","02_funcoes/voltar.png",27,54,24,true,9,57);
        addKey("menu","Menu","02_funcoes/menu.png",88,54,24,true,9,33);
        View hide=button("Ocultar","02_funcoes/ocultar.png");
        controls.add("hide","Ocultar",hide,54,24,true,9,9);
        registerSkin("hide",hide);
        hide.setOnClickListener(v->hideScene());
        virtualStick=new ForjaVirtualStick(this,inputState);
        virtualStick.setModel(preferredStickModel());
        controls.add("stick","Joystick",virtualStick,87,87,false,9,9);
        refreshButtonDefinitions(Collections.emptyMap());
        useVirtualStick(preferredStick());
        setGameControls(false);
        View menu=button("Forja","11_forja/forja.png");menuControl=menu;registerSkin("forja",menu);
        controls.addLauncher("forja","Forja",menu,72,32,0,4);
        menu.setOnClickListener(v->options());
        View camera=button("Captura","02_funcoes/captura_de_tela.png");cameraControl=camera;registerSkin("capture",camera);
        controls.addLauncher("capture","Captura",camera,62,28,-70,5);controls.setControlEnabled(camera,captureEnabled());camera.setOnClickListener(v->captureScene());
        if(gamepad!=null)gamepad.setLauncherActions(menu,camera);
        addToolShortcuts();
        drawer=column();drawer.setPadding(dp(6),dp(6),dp(6),dp(6));drawer.setBackgroundColor(0xf5222222);
        FrameLayout.LayoutParams dpLayout=new FrameLayout.LayoutParams(Math.min(dp(230),Math.max(dp(170),getResources().getDisplayMetrics().widthPixels/3)),-1,Gravity.RIGHT|Gravity.TOP);
        menuShade=ForjaVisual.modalShade(this);root.addView(menuShade,new FrameLayout.LayoutParams(-1,-1));
        ScrollView scroll=new ScrollView(this);scroll.setFillViewport(true);scroll.setBackgroundColor(0xf5222222);scroll.addView(drawer,new ScrollView.LayoutParams(-1,-2));root.addView(scroll,dpLayout);drawerContainer=scroll;scroll.setVisibility(View.GONE);controls.bringToFront();
        root.setOnApplyWindowInsetsListener((v,insets)->{
            controls.insets(insets.getSystemWindowInsetLeft(),insets.getSystemWindowInsetTop(),insets.getSystemWindowInsetRight(),insets.getSystemWindowInsetBottom());
            if(scroll.getLayoutParams() instanceof FrameLayout.LayoutParams){FrameLayout.LayoutParams current=(FrameLayout.LayoutParams)scroll.getLayoutParams();current.setMargins(insets.getSystemWindowInsetLeft(),insets.getSystemWindowInsetTop(),insets.getSystemWindowInsetRight(),insets.getSystemWindowInsetBottom());scroll.setLayoutParams(current);}
            return insets;
        });
        setContentView(root);
    }
    private void addToolShortcuts(){
        addTool("quick_save","Salvar rápido","03_comandos/salvamento_rapido.png",0);
        addTool("quick_load","Carregar rápido","03_comandos/carregamento_rapido.png",1);
        for(int i=0;i<ForjaProfileRules.OPTIONAL_TOOLS.length;i++)
            if(!ForjaProfileRules.legacyTool(ForjaProfileRules.OPTIONAL_TOOLS[i]))addTool(ForjaProfileRules.OPTIONAL_TOOLS[i],ForjaProfileRules.OPTIONAL_TOOL_LABELS[i],ForjaProfileRules.OPTIONAL_TOOL_ART[i],i+2);
        if(gamepad!=null){
            gamepad.setQuickActions(toolButtons.get("quick_save"),toolButtons.get("quick_load"));
            for(String id:ForjaProfileRules.OPTIONAL_TOOLS)gamepad.setToolAction(id,toolButtons.get(id));
        }
    }
    private void addTool(String id,String label,String path,int index){
        View view=button(label,path);toolButtons.put(id,view);registerSkin(id,view);
        if("controls_show".equals(id))
            controls.addLauncher(id,label,view,46,24,-120,5);
        else controls.add(id,label,view,46,24,true,75+(index%3)*48,12+(index/3)*28);
        controls.setControlEnabled(view,toolEnabled(id));
        view.setOnClickListener(v->runTool(id));
    }
    private boolean toolEnabled(String id){
        String value=inheritedButtons.get(BUTTON_PREFIX+id);
        if(!universalControls&&controlPrefs!=null)value=controlPrefs.getString(BUTTON_PREFIX+id,value);
        return "default".equals(value);
    }
    private void runTool(String id){
        if(hiddenSceneCover!=null){
            if("controls_show".equals(id)&&hasWindowFocus()&&!activityPaused&&!closing)showScene();
            return;
        }
        if(!gamepadInGame()||!hasWindowFocus()||slotsBusy)return;
        releaseKeys();
        switch(id){
            case "quick_save":requestSlots("quick_save",7,"-","");break;
            case "quick_load":
                quickLoadPending=true;slotsOpen=true;slotsMode="load";
                drawerContainer.setVisibility(View.VISIBLE);refreshControlVisibility();
                requestSlots("list",0,"-","");break;
            case "settings":drawerContainer.setVisibility(View.VISIBLE);refreshControlVisibility();renderSettingsMenu();break;
            case "controls_show":setGameControls(!gameControlsShown);break;
            case "slots":slotsOpen=true;slotsMode="save";drawerContainer.setVisibility(View.VISIBLE);refreshControlVisibility();requestSlots("list",0,"-","");break;
            case "keyboard":showKeyboard();break;
            case "quit":quit();refreshControlVisibility();break;
        }
    }
    private void chooseToolButtons(){
        if(!canEditGameControls()||controlPrefs==null)return;
        List<String> ids=new ArrayList<>(toolButtons.keySet());
        String[] labels=new String[ids.size()];boolean[] selected=new boolean[ids.size()];
        for(int i=0;i<ids.size();i++){String id=ids.get(i);labels[i]=("controls_show".equals(id)||"sound".equals(id))?ForjaProfileRules.OPTIONAL_TOOL_LABELS[ForjaProfileRules.toolIndex(id)]:String.valueOf(toolButtons.get(id).getContentDescription());selected[i]=toolEnabled(id);}
        new AlertDialog.Builder(this).setTitle("Funções da Forja")
            .setView(ForjaControlPreviews.choices(this,labels,selected,i->ForjaControlPreviews.view(toolButtons.get(ids.get(i)))))
            .setPositiveButton("Salvar",(d,x)->{
                if(!canEditGameControls())return;
                android.content.SharedPreferences.Editor edit=controlPrefs.edit();
                for(int i=0;i<ids.size();i++)edit.putString(BUTTON_PREFIX+ids.get(i),selected[i]?"default":"off");
                edit.apply();
                for(String id:ids)controls.setControlEnabled(toolButtons.get(id),toolEnabled(id));
            }).setNegativeButton("Cancelar",null).show();
    }
    private View button(String text,String entry){
        try{
            android.graphics.Bitmap bitmap=null;
            if(text.equals("Forja")){
                try(InputStream in=getAssets().open("forja-oval.png")){bitmap=android.graphics.BitmapFactory.decodeStream(in);}catch(IOException ignored){}
            }
            if(bitmap==null&&buttonArt!=null)bitmap=buttonArt.load(entry);
            if(bitmap==null){
                File current=VirtualButtons.current(this);
                if(current!=null){File f=new File(current,entry);if(f.isFile()&&f.getAbsoluteFile().equals(f.getCanonicalFile()))bitmap=android.graphics.BitmapFactory.decodeFile(f.getPath());}
            }
            if(bitmap!=null){ImageButton b=new ImageButton(this);b.setImageBitmap(bitmap);b.setScaleType(ImageView.ScaleType.FIT_CENTER);b.setBackgroundColor(Color.TRANSPARENT);b.setPadding(0,0,0,0);b.setContentDescription(text);return b;}
        }catch(Exception ignored){}
        Button b=new Button(this);b.setText(text);b.setContentDescription(text);b.setAllCaps(false);return b;
    }
    private final ForjaInputState inputState=new ForjaInputState(this::send);
    private final android.os.Handler touchComboClock=new android.os.Handler(android.os.Looper.getMainLooper());
    private final ForjaInputState.TimedCombos touchTimed=new ForjaInputState.TimedCombos(inputState,new ForjaInputState.TimedCombos.Scheduler(){
        public void post(Runnable task,int delayMs){if(!touchComboClock.postDelayed(task,delayMs))throw new IllegalStateException("Combo scheduler unavailable");}
        public void remove(Runnable task){touchComboClock.removeCallbacks(task);}
    });
    private final java.util.Map<View,java.util.Set<Integer>> touchPointers=new java.util.LinkedHashMap<>();
    private void pulse(View view,boolean active){
        view.animate().cancel();
        float scale=active?1.08f:1f;
        view.animate().scaleX(scale).scaleY(scale).setDuration(active?65:90).start();
    }
    private View addKey(String controlId,String text,String entry,int key,int w,int h,boolean right,int edgeX,int bottom){
        View b=button(text,entry);controls.add(controlId,text,b,w,h,right,edgeX,bottom);
        registerSkin(controlId,b);
        keyViews.put(controlId,b);baseCommands.put(controlId,key);
        final String prefix="touch:"+controlId+":";
        final java.util.Set<Integer> pointers=new java.util.HashSet<>();
        touchPointers.put(b,pointers);
        b.setOnTouchListener((v,event)->{
            int action=event.getActionMasked();
            if(action==MotionEvent.ACTION_DOWN||action==MotionEvent.ACTION_POINTER_DOWN){
                int id=event.getPointerId(event.getActionIndex());
                if(!gamepadInGame()||!gameControlsShown||!hasWindowFocus()||slotsBusy)return true;
                if(pointers.add(id)){
                    String value=buttonDefinition(controlId);
                    if(ForjaProfileRules.timedComboValue(value)){
                        ForjaProfileRules.TimedComboPlan plan=ForjaProfileRules.resolveTimedCombo(ForjaProfileRules.CommandEngine.RPG_MODERN,value,TOUCH_KEYS);
                        if(plan!=null)touchTimed.start(prefix,plan.keys,plan.holds,plan.gaps);
                    }else inputState.replace(prefix+id,commandsFor(controlId));
                    pulse(v,true);
                }
            }else if(action==MotionEvent.ACTION_UP||action==MotionEvent.ACTION_POINTER_UP){
                int id=event.getPointerId(event.getActionIndex());
                if(pointers.remove(id))inputState.release(prefix+id);
                if(pointers.isEmpty())pulse(v,false);
                if(action==MotionEvent.ACTION_UP)v.performClick();
            }else if(action==MotionEvent.ACTION_CANCEL){
                touchTimed.cancel(prefix);pointers.clear();inputState.releasePrefix(prefix);pulse(v,false);
            }
            return true;
        });
        b.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener(){
            public void onViewAttachedToWindow(View v){}
            public void onViewDetachedFromWindow(View v){touchTimed.cancel(prefix);pointers.clear();inputState.releasePrefix(prefix);}
        });
        return b;
    }
    private void send(int code,boolean down){
        if(web==null)return;
        String key,physical;
        switch(code){
            case 13:key="Enter";break;case 27:key="Escape";break;
            case 90:key="z";break;case 88:key="x";break;
            case 37:key="ArrowLeft";break;case 38:key="ArrowUp";break;
            case 39:key="ArrowRight";break;case 40:key="ArrowDown";break;
            case 16:key="Shift";break;case 33:key="PageUp";break;case 34:key="PageDown";break;
            default:return;
        }
        physical=code==90?"KeyZ":code==88?"KeyX":code==16?"ShiftLeft":key;
        web.evaluateJavascript("(function(){var e=new KeyboardEvent('"+(down?"keydown":"keyup")+"',{key:'"+key+"',code:'"+physical+"',bubbles:true,cancelable:true});try{Object.defineProperty(e,'keyCode',{get:function(){return "+code+";}});Object.defineProperty(e,'which',{get:function(){return "+code+";}});}catch(x){}document.dispatchEvent(e);})();",null);
    }
    private void releaseKeys(){
        touchTimed.cancelAll();
        if(virtualStick!=null)virtualStick.reset();
        if(gamepad!=null)gamepad.clear();
        inputState.releaseAll();
        for(java.util.Map.Entry<View,java.util.Set<Integer>> item:touchPointers.entrySet()){
            item.getValue().clear();
            View view=item.getKey();view.animate().cancel();view.setScaleX(1f);view.setScaleY(1f);
        }
    }
    @Override public void onWindowFocusChanged(boolean focused){
        super.onWindowFocusChanged(focused);
        if(!focused)releaseKeys();
    }
    private boolean gamepadInGame(){
        return !activityPaused&&!closing&&hiddenSceneCover==null&&drawerContainer!=null&&drawerContainer.getVisibility()!=View.VISIBLE&&keyboard==null&&nativeVideo==null&&videoContainer==null&&(controls==null||!controls.isEditing());
    }
    @Override public boolean dispatchKeyEvent(KeyEvent event){
        boolean allowLaunchers=!activityPaused&&!closing&&drawerContainer!=null&&keyboard==null&&nativeVideo==null&&videoContainer==null&&(controls==null||!controls.isEditing())&&hasWindowFocus();
        if(gamepad!=null&&allowLaunchers&&gamepad.key(event,gamepadInGame(),true))return true;
        return super.dispatchKeyEvent(event);
    }
    @Override public boolean dispatchGenericMotionEvent(MotionEvent event){
        if(gamepad!=null&&hasWindowFocus()&&(gamepadInGame()||hiddenSceneCover!=null)&&gamepad.motion(event,gamepadInGame()))return true;
        return super.dispatchGenericMotionEvent(event);
    }
    private boolean usingVirtualStick(){return virtualStick!=null&&controls!=null&&controls.isControlEnabled(virtualStick);}
    private void useVirtualStick(boolean enabled){
        if(controls==null)return;
        releaseKeys();
        for(Map.Entry<String,View> e:keyViews.entrySet()){
            boolean hidden="off".equals(currentButtons.get(e.getKey()))||(enabled&&directionButtons.contains(e.getValue()));
            controls.setControlEnabled(e.getValue(),!hidden);
        }
        if(virtualStick!=null)controls.setControlEnabled(virtualStick,enabled);
    }
    private static boolean extraId(String id){return id!=null&&id.matches("extra_[a-f0-9]{32}");}
    private static int actionIndex(String action){
        for(int i=0;i<TOUCH_ACTIONS.length;i++)if(TOUCH_ACTIONS[i].equals(action))return i;
        return -1;
    }
    private static String normalizeCommands(String value){
        if("off".equals(value))return value;
        if(value==null)return null;
        String normalized=ForjaProfileRules.normalizeTouchBinding(ForjaProfileRules.CommandEngine.RPG_MODERN,value);
        return normalized==null||normalized.isEmpty()?null:normalized;
    }
    private static String defaultAction(int key){
        for(int i=0;i<TOUCH_KEYS.length;i++)if(TOUCH_KEYS[i]==key)return TOUCH_ACTIONS[i];
        return "confirm";
    }
    private String buttonDefinition(String id){
        String value=currentButtons.get(id);
        Integer key=baseCommands.get(id);
        return value!=null?value:defaultAction(key==null?13:key);
    }
    private int[] commandsFor(String id){
        String value=buttonDefinition(id);
        return ForjaProfileRules.gameCommandCodes(ForjaProfileRules.CommandEngine.RPG_MODERN,value,TOUCH_KEYS);
    }
    private String commandLabel(String value){
        if("off".equals(value))return "Removido";
        if(ForjaProfileRules.timedComboValue(value)){List<ForjaProfileRules.ComboStep> steps=ForjaProfileRules.parseTimedCombo(ForjaProfileRules.CommandEngine.RPG_MODERN,value);return steps==null?"Incompatível":"Sequência • "+steps.size()+" etapas";}
        List<String> labels=new ArrayList<>();
        for(String action:value.split(",")){
            int i=actionIndex(action);if(i>=0)labels.add(TOUCH_LABELS[i]);
        }
        return android.text.TextUtils.join(" + ",labels);
    }
    private void refreshButtonDefinitions(Map<String,String> values){
        if(controls==null)return;
        releaseKeys();
        inheritedButtons=new LinkedHashMap<>(values);
        if(cameraControl!=null)controls.setControlEnabled(cameraControl,captureEnabled());
        for(String id:toolButtons.keySet())controls.setControlEnabled(toolButtons.get(id),toolEnabled(id));
        Map<String,String> effective=new LinkedHashMap<>();
        for(Map.Entry<String,String> e:values.entrySet())if(e.getKey().startsWith(BUTTON_PREFIX))
            effective.put(e.getKey().substring(BUTTON_PREFIX.length()),e.getValue());
        if(!universalControls&&controlPrefs!=null)for(Map.Entry<String,?> e:controlPrefs.getAll().entrySet())
            if(e.getKey().startsWith(BUTTON_PREFIX)&&e.getValue() instanceof String)
                effective.put(e.getKey().substring(BUTTON_PREFIX.length()),(String)e.getValue());
        for(String id:new ArrayList<>(keyViews.keySet()))if(extraId(id)){
            View old=keyViews.remove(id);controls.removeControl(old);touchPointers.remove(old);
            baseCommands.remove(id);skinButtons.remove(id);defaultSkins.remove(id);currentSkins.remove(id);
        }
        currentButtons.clear();requestedButtons.clear();
        boolean incompatible=false;
        for(Map.Entry<String,String> e:effective.entrySet()){
            String id=e.getKey(),value=normalizeCommands(e.getValue());
            if("default".equals(e.getValue())&&baseCommands.containsKey(id))value=defaultAction(baseCommands.get(id));
            if(baseCommands.containsKey(id)||extraId(id)){
                requestedButtons.put(id,e.getValue());
                if(value!=null)currentButtons.put(id,value);
                else{currentButtons.put(id,"off");incompatible=true;}
            }
        }
        if(incompatible&&!warnedIncompatibleButtons)Toast.makeText(this,"Combinações incompatíveis foram desativadas neste motor. O perfil original foi preservado.",Toast.LENGTH_LONG).show();
        warnedIncompatibleButtons=incompatible;
        int count=0;
        for(Map.Entry<String,String> e:new java.util.TreeMap<>(currentButtons).entrySet()){
            String id=e.getKey(),value=e.getValue();
            if(!extraId(id)||"off".equals(value)||count>=MAX_EXTRA_BUTTONS)continue;
            int first=actionIndex(ForjaProfileRules.firstBindingCommand(ForjaProfileRules.CommandEngine.RPG_MODERN,value));
            if(first<0)continue;
            int index=count++;
            addKey(id,"Extra "+(index+1)+" • "+commandLabel(value),TOUCH_ART[first],TOUCH_KEYS[first],
                38,32,true,75+(index%3)*42,12+(index/3)*36);
        }
        useVirtualStick(preferredStick());
    }
    private int extraCount(){
        int count=0;for(String id:keyViews.keySet())if(extraId(id))count++;
        return count;
    }
    private String customTouchName(String id){
        String key=ForjaProfileRules.TOUCH_NAME_PREFIX+id,value=inheritedButtons.get(key);
        return ForjaProfileRules.controlName(!universalControls&&controlPrefs!=null?controlPrefs.getString(key,value):value);
    }
    private String touchDisplayName(String id){
        String name=customTouchName(id);View v=keyViews.get(id);
        return name.isEmpty()?(v==null?id:String.valueOf(v.getContentDescription())):name;
    }
    private void manageTouchButtons(){
        if(!canEditGameControls())return;
        List<String> ids=new ArrayList<>(keyViews.keySet());
        List<String> labels=new ArrayList<>();labels.add("Adicionar comando do jogo");labels.add("Captura de tela • "+(captureEnabled()?"visível":"oculta"));labels.add("Funções da Forja");
        for(String id:ids)labels.add(touchDisplayName(id)+" • "+commandLabel(buttonDefinition(id)));
        new AlertDialog.Builder(this).setTitle("Gerenciar botões")
            .setAdapter(ForjaControlPreviews.mappingRows(this,labels.toArray(new String[0]),i->i==0||i==2?null:ForjaControlPreviews.view(i==1?cameraControl:keyViews.get(ids.get(i-3))),i->{if(i<3)return null;String id=ids.get(i-3);View target=keyViews.get(id);return ForjaControlPreviews.comboLine(this,buttonArt,ForjaProfileRules.CommandEngine.RPG_MODERN,buttonDefinition(id),ForjaControlPreviews.view(target),touchDisplayName(id),goldColor());}),(d,i)->{
                if(i==0)chooseTouchCommands(null);else if(i==1)chooseCaptureVisibility();else if(i==2)chooseToolButtons();else touchButtonOptions(ids.get(i-3));
            }).setNegativeButton("Fechar",null).show();
    }
    private boolean captureEnabled(){
        String inherited=inheritedButtons.get(BUTTON_PREFIX+"capture");
        return !"off".equals(!universalControls&&controlPrefs!=null?controlPrefs.getString(BUTTON_PREFIX+"capture",inherited):inherited);
    }
    private void chooseCaptureVisibility(){
        if(!canEditGameControls()||controlPrefs==null)return;
        new AlertDialog.Builder(this).setTitle("Captura de tela").setSingleChoiceItems(new String[]{"Mostrar","Ocultar"},captureEnabled()?0:1,(d,i)->{
            d.dismiss();controlPrefs.edit().putString(BUTTON_PREFIX+"capture",i==0?"default":"off").apply();
            controls.setControlEnabled(cameraControl,captureEnabled());
        }).setNegativeButton("Cancelar",null).show();
    }
    private void touchButtonOptions(String id){
        if(!canEditGameControls())return;
        boolean extra=extraId(id),removed="off".equals(buttonDefinition(id));
        List<String> labels=new ArrayList<>();List<Runnable> actions=new ArrayList<>();
        labels.add("Configurar comandos");actions.add(()->chooseTouchCommands(id));
        labels.add("Renomear");actions.add(()->ForjaControlPreviews.editControlName(this,customTouchName(id),name->{if(canEditGameControls()&&controlPrefs!=null)controlPrefs.edit().putString(ForjaProfileRules.TOUCH_NAME_PREFIX+id,name).apply();}));
        labels.add("Escolher aparência");actions.add(()->chooseSkinCategory(id));
        if(!removed){
            labels.add("Duplicar");actions.add(()->duplicateTouchButton(id));
            labels.add("Remover");actions.add(()->new AlertDialog.Builder(this).setTitle("Remover botão?")
                .setMessage("Somente a configuração deste jogo será alterada.")
                .setPositiveButton("Remover",(d,w)->saveTouchDefinition(id,"off"))
                .setNegativeButton("Cancelar",null).show());
        }
        if(!extra){labels.add("Restaurar botão padrão");actions.add(()->saveTouchDefinition(id,defaultAction(baseCommands.get(id))));}
        new AlertDialog.Builder(this).setTitle("Botão • "+commandLabel(buttonDefinition(id)))
            .setItems(labels.toArray(new String[0]),(d,i)->actions.get(i).run())
            .setNegativeButton("Voltar",(d,i)->manageTouchButtons()).show();
    }
    private boolean canAddExtra(){
        if(extraCount()<MAX_EXTRA_BUTTONS)return true;
        Toast.makeText(this,"Limite de "+MAX_EXTRA_BUTTONS+" botões extras atingido.",Toast.LENGTH_SHORT).show();return false;
    }
    private String newExtraId(){return "extra_"+UUID.randomUUID().toString().replace("-","");}
    private void chooseTouchCommands(String id){
        if(!canEditGameControls()||(id==null&&!canAddExtra()))return;
        String current=id==null?"":buttonDefinition(id);
        new AlertDialog.Builder(this).setTitle("Tipo de combinação").setItems(new String[]{"Simultânea • pressionar junto","Sequencial / mista • por etapas"},(d,i)->{
            if(i==0)chooseHeldTouchCommands(id);else ForjaControlPreviews.editTimedCombo(this,buttonArt,ForjaProfileRules.CommandEngine.RPG_MODERN,current,id==null?null:ForjaControlPreviews.view(keyViews.get(id)),id==null?"Novo botão":String.valueOf(keyViews.get(id).getContentDescription()),goldColor(),value->saveTouchDefinition(id==null?newExtraId():id,value));
        }).setNegativeButton("Cancelar",null).show();
    }
    private void chooseHeldTouchCommands(String id){
        if(!canEditGameControls()||(id==null&&!canAddExtra()))return;
        boolean[] selected=new boolean[TOUCH_ACTIONS.length];
        String current=id==null?"confirm":buttonDefinition(id);
        for(String a:current.split(",")){int i=actionIndex(a);if(i>=0)selected[i]=true;}
        AlertDialog dialog=new AlertDialog.Builder(this).setTitle("Comandos do botão")
            .setView(ForjaControlPreviews.comboChoices(this,TOUCH_LABELS,selected,i->ForjaControlPreviews.tinted(ForjaControlPreviews.command(this,buttonArt,i),goldColor()),buttonArt,ForjaProfileRules.CommandEngine.RPG_MODERN,id==null?null:ForjaControlPreviews.view(keyViews.get(id)),id==null?"Novo botão":String.valueOf(keyViews.get(id).getContentDescription()),goldColor()))
            .setPositiveButton("Salvar",null).setNegativeButton("Cancelar",null).create();
        dialog.setOnShowListener(d->dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v->{
            List<String> list=new ArrayList<>();
            for(int i=0;i<selected.length;i++)if(selected[i])list.add(TOUCH_ACTIONS[i]);
            if(list.isEmpty()){Toast.makeText(this,"Escolha pelo menos um comando.",Toast.LENGTH_SHORT).show();return;}
            dialog.dismiss();saveTouchDefinition(id==null?newExtraId():id,android.text.TextUtils.join(",",list));
        }));
        dialog.show();
    }
    private void saveTouchDefinition(String id,String value){
        if(!canEditGameControls()||controlPrefs==null)return;
        if(normalizeCommands(value)==null)return;
        if(extraId(id)&&!keyViews.containsKey(id)&&!"off".equals(value)&&!canAddExtra())return;
        controlPrefs.edit().putString(BUTTON_PREFIX+id,value).apply();
        refreshButtonDefinitions(inheritedButtons);
        setGameControls(true);
    }
    private void duplicateTouchButton(String source){
        if(!canEditGameControls()||controlPrefs==null||!canAddExtra())return;
        String value=buttonDefinition(source);
        if("off".equals(value))return;
        String id=newExtraId();
        android.content.SharedPreferences.Editor editor=controlPrefs.edit().putString(BUTTON_PREFIX+id,value);
        editor.putString(ForjaProfileRules.TOUCH_NAME_PREFIX+id,customTouchName(source));
        String skin=currentSkins.get(source);
        if(skin!=null&&!skin.isEmpty())editor.putString("skin.v1."+id,skin);
        Map<String,String> layout=controls.snapshot();
        for(String field:new String[]{"x","y","size","opacity"}){
            String v=layout.get("layout.v1."+source+"."+field);
            if(v==null)continue;
            String target="layout.v1."+id+"."+field;
            try{
                if(field.equals("x")||field.equals("y")){
                    float n=Float.parseFloat(v);
                    if(n>=0&&n<=1)editor.putFloat(target,n>0.88f?n-0.10f:n+0.10f);
                }else editor.putInt(target,Integer.parseInt(v));
            }catch(NumberFormatException ignored){}
        }
        editor.apply();refreshButtonDefinitions(inheritedButtons);setGameControls(true);
    }
    private void registerSkin(String id,View view){
        if(!(view instanceof ImageButton))return;
        ImageButton b=(ImageButton)view;
        skinButtons.put(id,b);defaultSkins.put(id,b.getDrawable());
        applySkin(id,skinPreference(id));
    }
    private String skinPreference(String id){
        String key="skin.v1."+id;
        String inherited=inheritedSkins.get(key);
        if(inherited==null)inherited="";
        return !universalControls&&controlPrefs!=null?controlPrefs.getString(key,inherited):inherited;
    }
    private String keyboardMode(){
        String inherited=inheritedSkins.get(ForjaProfileRules.KEYBOARD_MODE);
        return ForjaProfileRules.keyboardMode(!universalControls&&controlPrefs!=null?controlPrefs.getString(ForjaProfileRules.KEYBOARD_MODE,inherited):inherited);
    }
    private void refreshKeyboardMode(){
        autoKeyboardHandler.removeCallbacks(autoKeyboardTick);
        if(!"auto".equals(keyboardMode())){if(automaticKeyboard&&keyboard!=null)keyboard.dismiss();autoInputSeen="";return;}
        if(!activityPaused&&!closing&&web!=null)autoKeyboardHandler.post(autoKeyboardTick);
    }
    private boolean keyboardMedium(){
        String setting=inheritedSkins.get("keyboard.size");
        return "medium".equals(!universalControls&&controlPrefs!=null?controlPrefs.getString("keyboard.size",setting):setting);
    }
    private String keyboardPositionScope="modern";
    private String keyboardScope(){return keyboardPositionScope;}
    private void showKeyboardSettings(){
        if(!canEditGameControls()||controlPrefs==null)return;
        ForjaVisual.dialog(this).setTitle("Teclado do jogo").setItems(new String[]{
            "Modo • "+ForjaProfileRules.keyboardLabels()[ForjaProfileRules.keyboardIndex(keyboardMode())],
            "Tamanho • "+(keyboardMedium()?"Médio":"Pequeno")
        },(d,i)->{if(i==0)chooseKeyboardMode();else ForjaVisual.dialog(this).setTitle("Tamanho do teclado")
            .setSingleChoiceItems(new String[]{"Pequeno","Médio"},keyboardMedium()?1:0,(dialog,n)->{
                dialog.dismiss();if(!canEditGameControls())return;controlPrefs.edit().putString("keyboard.size",n==1?"medium":"small").apply();
            }).setNegativeButton("Cancelar",null).show();}).setNegativeButton("Fechar",null).show();
    }
    private void chooseKeyboardMode(){
        if(!canEditGameControls()||controlPrefs==null)return;
        ForjaVisual.dialog(this).setTitle("Teclado do jogo")
            .setSingleChoiceItems(ForjaProfileRules.keyboardLabels(),ForjaProfileRules.keyboardIndex(keyboardMode()),(d,i)->{
                d.dismiss();if(!canEditGameControls())return;
                controlPrefs.edit().putString(ForjaProfileRules.KEYBOARD_MODE,ForjaProfileRules.keyboardModes()[i]).apply();
                autoInputSeen="";refreshKeyboardMode();
            }).setNegativeButton("Cancelar",null).show();
    }
    private boolean goldColor(){
        String inherited=inheritedSkins.get(ForjaControlPreviews.COLOR_KEY);
        return ForjaControlPreviews.gold(!universalControls&&controlPrefs!=null?controlPrefs.getString(ForjaControlPreviews.COLOR_KEY,inherited):inherited);
    }
    private void chooseControlColor(){
        if(!canEditGameControls()||controlPrefs==null)return;
        ForjaVisual.dialog(this).setTitle("Cor dos controles").setSingleChoiceItems(new String[]{"Branco","Dourado"},goldColor()?1:0,(d,i)->{
            d.dismiss();if(!canEditGameControls())return;
            controlPrefs.edit().putString(ForjaControlPreviews.COLOR_KEY,i==1?"gold":"white").apply();
            refreshSkins(inheritedSkins);
        }).setNegativeButton("Cancelar",null).show();
    }
    private boolean soundMuted(){return false;}
    private void applySkin(String id,String path){
        ImageButton b=skinButtons.get(id);
        if(b==null)return;
        android.graphics.Bitmap bitmap=buttonArt.load(path);
        if(bitmap!=null){b.setImageBitmap(bitmap);currentSkins.put(id,path);}
        else{
            android.graphics.Bitmap stateArt=null;
            if("controls_show".equals(id))stateArt=buttonArt.load(ForjaProfileRules.controlToggleArt(gameControlsShown));
            else if("sound".equals(id))stateArt=buttonArt.load(soundMuted()?"03_comandos/reativar_audio.png":"03_comandos/silenciar.png");
            else if("forja".equals(id)&&drawerContainer!=null&&drawerContainer.getVisibility()==View.VISIBLE)stateArt=buttonArt.load("03_comandos/fechar_menu.png");
            if(stateArt!=null)b.setImageBitmap(stateArt);else b.setImageDrawable(defaultSkins.get(id));
            currentSkins.put(id,"");
        }
        if("controls_show".equals(id)){b.setSelected(gameControlsShown);b.setContentDescription(ForjaProfileRules.controlToggleLabel(gameControlsShown));}
        else if("sound".equals(id)){b.setSelected(soundMuted());b.setContentDescription(soundMuted()?"Ativar som":"Silenciar");}
        else if("forja".equals(id)){boolean open=drawerContainer!=null&&drawerContainer.getVisibility()==View.VISIBLE;b.setSelected(open);b.setContentDescription(ForjaProfileRules.menuToggleLabel(open));}
        b.setColorFilter(ForjaControlPreviews.filter(goldColor()));
    }
    private void refreshSkins(Map<String,String> values){
        inheritedSkins=new LinkedHashMap<>(values);
        for(String id:skinButtons.keySet())applySkin(id,skinPreference(id));
        if(virtualStick!=null)virtualStick.setGold(goldColor());
        if(gamepad!=null)gamepad.setGold(goldColor());
    }
    private void chooseButtonSkin(){
        if(!canEditGameControls()||buttonArt==null)return;
        List<String> ids=new ArrayList<>(skinButtons.keySet());
        if(ids.isEmpty()){Toast.makeText(this,"Nenhuma imagem de controle disponível.",Toast.LENGTH_SHORT).show();return;}
        String[] labels=new String[ids.size()+1];labels[0]="Cor dos controles • "+(goldColor()?"Dourado":"Branco");
        for(int i=1;i<labels.length;i++)labels[i]=String.valueOf(skinButtons.get(ids.get(i-1)).getContentDescription());
        ForjaVisual.dialog(this).setTitle("Aparência dos botões").setAdapter(ForjaControlPreviews.rows(this,labels,i->i==0?null:ForjaControlPreviews.view(skinButtons.get(ids.get(i-1)))),(d,i)->{if(i==0)chooseControlColor();else chooseSkinCategory(ids.get(i-1));}).setNegativeButton("Fechar",null).show();
    }
    private void chooseSkinCategory(String id){
        List<String> categories=buttonArt.categories();
        List<String> labels=new ArrayList<>();labels.add("Restaurar aparência padrão");
        for(String category:categories)labels.add(category.substring(3).replace('_',' '));
        ForjaVisual.dialog(this).setTitle("Escolher categoria")
            .setItems(labels.toArray(new String[0]),(d,i)->{
                if(i==0)saveSkin(id,"");else chooseSkinImage(id,categories.get(i-1));
            }).setNegativeButton("Voltar",(d,i)->chooseButtonSkin()).show();
    }
    private void chooseSkinImage(String id,String category){
        List<String> paths=buttonArt.inCategory(category);
        String[] labels=new String[paths.size()];
        for(int i=0;i<labels.length;i++)labels[i]=paths.get(i).substring(category.length()+1).replace(".png","").replace('_',' ');
        ForjaControlPreviews.catalog(this,"Escolher imagem",labels,i->ForjaControlPreviews.tinted(buttonArt.load(paths.get(i)),goldColor()),i->previewSkin(id,paths.get(i)),()->chooseSkinCategory(id));
    }
    private void previewSkin(String id,String path){
        android.graphics.Bitmap bitmap=buttonArt.load(path);
        if(bitmap==null){Toast.makeText(this,"Imagem indisponível.",Toast.LENGTH_SHORT).show();return;}
        ImageView preview=new ImageView(this);preview.setImageBitmap(bitmap);preview.setColorFilter(ForjaControlPreviews.filter(goldColor()));
        preview.setScaleType(ImageView.ScaleType.FIT_CENTER);preview.setAdjustViewBounds(true);
        preview.setMaxHeight(dp(120));preview.setPadding(dp(16),dp(8),dp(16),dp(8));
        ForjaVisual.dialog(this).setTitle("Prévia do botão").setView(preview)
            .setPositiveButton("Aplicar",(d,i)->saveSkin(id,path))
            .setNegativeButton("Cancelar",null).show();
    }
    private void saveSkin(String id,String path){
        if(!canEditGameControls())return;
        if(controlPrefs!=null)controlPrefs.edit().putString("skin.v1."+id,path).apply();
        releaseKeys();applySkin(id,path);
    }
    private Map<String,String> captureControlProfile(){
        Map<String,String> values=controls==null?new LinkedHashMap<>():controls.snapshot();
        values.put(ForjaControlPreviews.COLOR_KEY,goldColor()?"gold":"white");
        values.put(ForjaProfileRules.KEYBOARD_MODE,keyboardMode());
        values.put("keyboard.size",keyboardMedium()?"medium":"small");
        values.put(BUTTON_PREFIX+"capture",captureEnabled()?"default":"off");
        for(String id:toolButtons.keySet())values.put(BUTTON_PREFIX+id,toolEnabled(id)?"default":"off");
        values.put("joystick",Boolean.toString(usingVirtualStick()));
        values.put("joystick.model",Integer.toString(virtualStick==null?1:virtualStick.model()));
        for(Map.Entry<String,String> e:currentSkins.entrySet())values.put("skin.v1."+e.getKey(),e.getValue());
        for(String id:keyViews.keySet())values.put(ForjaProfileRules.TOUCH_NAME_PREFIX+id,customTouchName(id));
        for(String id:baseCommands.keySet())values.put(BUTTON_PREFIX+id,ForjaProfileRules.capturedTouchDefinition(requestedButtons.get(id),buttonDefinition(id)));
        for(Map.Entry<String,String> e:requestedButtons.entrySet())if(extraId(e.getKey())){
            values.put(BUTTON_PREFIX+e.getKey(),e.getValue());
            values.put(ForjaProfileRules.TOUCH_NAME_PREFIX+e.getKey(),customTouchName(e.getKey()));
        }
        if(gamepad!=null)values.putAll(gamepad.snapshot());
        return values;
    }
    private int preferredStickModel(){
        int model=inheritedStickModel;
        if(!universalControls&&controlPrefs!=null)model=controlPrefs.getInt("joystick.model",model);
        return Math.max(1,Math.min(5,model));
    }
    private String[] stickLabels(String[] labels){labels[virtualStick.model()-1]+=" • atual";return labels;}
    private void chooseStickModel(){
        if(!canEditGameControls()||virtualStick==null)return;
        String[] labels={"Modelo 1","Modelo 2","Modelo 3","Modelo 4","Modelo 5"};
        ForjaVisual.dialog(this).setTitle("Modelo do joystick")
            .setAdapter(ForjaControlPreviews.rows(this,stickLabels(labels),i->ForjaControlPreviews.tinted(ForjaControlPreviews.stick(this,i+1),goldColor())),(dialog,index)->{
                dialog.dismiss();releaseKeys();
                if(controlPrefs!=null)controlPrefs.edit().putInt("joystick.model",index+1).apply();
                virtualStick.setModel(index+1);
            }).setNegativeButton("Cancelar",null).show();
    }
    private boolean preferredStick(){
        boolean inherited="true".equals(inheritedStick);
        return !universalControls&&controlPrefs!=null?controlPrefs.getBoolean("joystick",inherited):inherited;
    }
    private void applyControlProfile(ForjaProfileStore.Snapshot state,String system,String gameId){
        if(controls==null||closing)return;
        finishControlLayout(false);releaseKeys();
        universalControls=state.universalActive;
        Map<String,String> values=state.inherited(system,gameId);
        inheritedStick=values.get("joystick");
        inheritedStickModel=1;
        try{inheritedStickModel=Integer.parseInt(values.get("joystick.model"));}catch(NumberFormatException ignored){}
        if(virtualStick!=null)virtualStick.setModel(preferredStickModel());
        controls.useProfile(values,universalControls);
        refreshSkins(values);
        refreshKeyboardMode();
        refreshButtonDefinitions(values);
        if(gamepad!=null)gamepad.useProfile(values,universalControls);
        useVirtualStick(preferredStick());
    }
    private boolean canEditGameControls(){
        if(universalControls){
            Toast.makeText(this,"Desative o perfil universal para alterar os controles deste jogo.",Toast.LENGTH_SHORT).show();
            return false;
        }
        if(profileMenu!=null&&profileMenu.busy()){
            Toast.makeText(this,"Biblioteca de perfis em carregamento.",Toast.LENGTH_SHORT).show();
            return false;
        }
        return true;
    }
    private void hideScene(){
        if(hiddenSceneCover!=null||overlay==null||web==null||closing||activityPaused||nativeVideo!=null||videoContainer!=null||controls==null||controls.isEditing())return;
        controlsBeforeHide=gameControlsVisible();
        closeDrawer();releaseKeys();setGameControls(false);
        controls.showLaunchers(false);
        // PIXI renderable is independent of a window's game-managed visibility.
        // Restrict this to the standard dialogue windows; never change game data.
        web.evaluateJavascript("(function(){try{var s=window.SceneManager&&SceneManager._scene;if(!s)return;var a=[],m=s._messageWindow;function add(w){if(w&&typeof w.renderable==='boolean'&&!a.some(function(x){return x.w===w;})){a.push({w:w,r:w.renderable});w.renderable=false;}}add(m);if(m&&typeof m.subWindows==='function'){var l=m.subWindows();if(l)l.forEach(add);}['_nameBoxWindow','_choiceListWindow','_numberInputWindow','_eventItemWindow','_goldWindow'].forEach(function(k){add(s[k]);if(m)add(m[k]);});window.ForjaHiddenMessageWindows=a;}catch(e){}})();",null);
        View cover=new View(this);cover.setBackgroundColor(Color.TRANSPARENT);
        cover.setContentDescription("Toque para mostrar a interface");
        cover.setClickable(true);cover.setOnClickListener(v->showScene());
        hiddenSceneCover=cover;overlay.addView(cover,new FrameLayout.LayoutParams(-1,-1));cover.bringToFront();
    }
    private void showScene(){
        if(hiddenSceneCover==null)return;
        overlay.removeView(hiddenSceneCover);hiddenSceneCover=null;
        if(web!=null)web.evaluateJavascript("(function(){var a=window.ForjaHiddenMessageWindows||[];delete window.ForjaHiddenMessageWindows;a.forEach(function(x){try{if(x.w&&!x.w.destroyed)x.w.renderable=x.r;}catch(e){}});})();",null);
        controls.showLaunchers(true);
        setGameControls(controlsBeforeHide);
    }
    private boolean gameControlsVisible(){return gameControlsShown;}
    private void setGameControls(boolean visible){
        releaseKeys();gameControlsShown=visible;refreshControlVisibility();
    }
    private void refreshControlVisibility(){if(controls!=null){boolean menuOpen=drawerContainer!=null&&drawerContainer.getVisibility()==View.VISIBLE;boolean show=gameControlsShown&&!menuOpen;if(!show)touchTimed.cancelAll();controls.showGameplay(show);controls.showMenuLauncher(menuOpen);
        View toggle=toolButtons.get("controls_show");
        if(toggle!=null&&toggle.isSelected()!=gameControlsShown)applySkin("controls_show",skinPreference("controls_show"));
        if(menuControl!=null&&menuControl.isSelected()!=menuOpen)applySkin("forja",skinPreference("forja"));
        ForjaVisual.showModal(menuShade,drawerContainer,menuOpen);if(menuOpen)controls.bringToFront();}}
    private void editControlLayout(){
        if(controls==null||controls.isEditing()||nativeVideo!=null||videoContainer!=null||!canEditGameControls())return;
        closeDrawer();releaseKeys();controlsBeforeEdit=gameControlsVisible();setGameControls(true);
        editorToolbar=column();ForjaVisual.editorSurface(editorToolbar);
        TextView title=new TextView(this);LinearLayout heading=ForjaVisual.editorHeading(editorToolbar,title);
        ForjaEditorDrag.attach(overlay,editorToolbar,title);
        LinearLayout sliders=column();sliders.setGravity(Gravity.START);editorToolbar.addView(sliders,new LinearLayout.LayoutParams(-1,-2));
        SeekBar size=new SeekBar(this);size.setMax(160);
        SeekBar alpha=new SeekBar(this);alpha.setMax(90);
        TextView sizeText=new TextView(this);sizeText.setTextColor(Color.WHITE);sizeText.setTextSize(11);
        TextView alphaText=new TextView(this);alphaText.setTextColor(Color.WHITE);alphaText.setTextSize(11);
        sliders.addView(sizeText);sliders.addView(size,new LinearLayout.LayoutParams(-1,dp(22)));
        sliders.addView(alphaText);sliders.addView(alpha,new LinearLayout.LayoutParams(-1,dp(22)));
        size.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
            public void onStartTrackingTouch(SeekBar v){}
            public void onStopTrackingTouch(SeekBar v){}
            public void onProgressChanged(SeekBar v,int progress,boolean fromUser){sizeText.setText("Tam. "+(40+progress)+"%");if(fromUser)controls.size(40+progress);}
        });
        alpha.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
            public void onStartTrackingTouch(SeekBar v){}
            public void onStopTrackingTouch(SeekBar v){}
            public void onProgressChanged(SeekBar v,int progress,boolean fromUser){alphaText.setText("Opac. "+(10+progress)+"%");if(fromUser)controls.opacity(10+progress);}
        });
        LinearLayout actions=row();editorToolbar.addView(actions,new LinearLayout.LayoutParams(-1,-2));
        for(String label:new String[]{"Padrão","Cancelar","Salvar"}){
            Button b=ForjaVisual.editorAction(this,label,()->{if(label.equals("Padrão"))controls.defaults();else finishControlLayout(label.equals("Salvar"));});
            LinearLayout.LayoutParams ap=new LinearLayout.LayoutParams(0,dp(30),1);ap.setMargins(dp(2),0,dp(2),0);actions.addView(b,ap);
        }
        ForjaVisual.editorCollapse(heading,sliders,actions,overlay,editorToolbar);
        FrameLayout.LayoutParams lp=new FrameLayout.LayoutParams(ForjaVisual.editorWidth(this),-2,Gravity.CENTER);
        overlay.addView(editorToolbar,lp);
        controls.begin((label,scale,opacity)->{title.setText("⠿  "+label);size.setProgress(scale-40);alpha.setProgress(opacity-10);sizeText.setText("Tam. "+scale+"%");alphaText.setText("Opac. "+opacity+"%");});
    }
    private void finishControlLayout(boolean save){
        if(controls==null||!controls.isEditing())return;
        controls.finish(save);
        if(editorToolbar!=null){overlay.removeView(editorToolbar);editorToolbar=null;}
        setGameControls(controlsBeforeEdit);
    }
    private void drawerItem(String label,Runnable action){drawerItem(label,0,action);}
    private void drawerItem(String label,int icon,Runnable action){
        drawer.addView(ForjaVisual.menuButton(this,label,true,action),new LinearLayout.LayoutParams(-1,-2));
    }
    private void closeDrawer(){slotDrawerWidth(false);drawerPage="home";quickLoadPending=false;slotsOpen=false;drawerContainer.setVisibility(View.GONE);if(keyboard!=null)keyboard.dismiss();refreshControlVisibility();}
    private void options(){
        releaseKeys();
        if(slotsBusy)return;
        showScene();
        if(drawerContainer.getVisibility()==View.VISIBLE){closeDrawer();return;}
        drawerContainer.setVisibility(View.VISIBLE);refreshControlVisibility();renderHomeMenu();
    }
    private void slotDrawerWidth(boolean wide){
        if(drawerContainer==null)return;
        android.view.ViewGroup.LayoutParams lp=drawerContainer.getLayoutParams();
        int available=getResources().getDisplayMetrics().widthPixels;
        if(lp instanceof android.view.ViewGroup.MarginLayoutParams){android.view.ViewGroup.MarginLayoutParams m=(android.view.ViewGroup.MarginLayoutParams)lp;available-=m.leftMargin+m.rightMargin;}
        boolean home="home".equals(drawerPage)&&!wide;int h=getResources().getDisplayMetrics().heightPixels;
        FrameLayout.LayoutParams centered=new FrameLayout.LayoutParams(ForjaVisual.menuWidth(this,available,home),ForjaVisual.menuHeight(this,h,home),Gravity.CENTER);drawerContainer.setLayoutParams(centered);drawerContainer.setBackground(ForjaVisual.surface(this,0xff2c2c2c,3,0xff554b35));
    }
    private void beginDrawerPage(String page,String title){
        drawerPage=page;slotDrawerWidth("slots".equals(page)||"slotDetail".equals(page));drawer.removeAllViews();drawer.setPadding(dp(6),dp(4),dp(6),dp(4));drawerContainer.scrollTo(0,0);
        TextView heading=new TextView(this);heading.setText(title);heading.setTextSize(13);heading.setTextColor(0xffd4b66c);heading.setPadding(dp(6),dp(4),dp(6),dp(4));drawer.addView(heading,new LinearLayout.LayoutParams(-1,-2));
    }
    private void renderSettingsMenu(){
        beginDrawerPage("console","Configurações • RPG Maker");
        drawerItem("Desempenho • MV/MZ",android.R.drawable.ic_menu_preferences,()->{closeDrawer();RpgModernPerformance.editGeneral(this);});
        drawerItem("Padrão dos controles • sistema",android.R.drawable.ic_menu_manage,()->{closeDrawer();if(profileMenu!=null)profileMenu.showDefaults(false);});
        drawerItem("Padrão geral dos controles",android.R.drawable.ic_menu_manage,()->{closeDrawer();if(profileMenu!=null)profileMenu.showDefaults(true);});
        drawerItem("Perfis de controle",android.R.drawable.ic_menu_agenda,()->{closeDrawer();if(profileMenu!=null)profileMenu.show();});
        drawerItem("Voltar",android.R.drawable.ic_media_previous,()->renderHomeMenu());
    }
    private void renderGameSettingsMenu(){
        beginDrawerPage("game","Configurações do jogo");
        drawerItem("Controles  ›",android.R.drawable.ic_menu_manage,()->renderControlsMenu());
        drawerItem("Desempenho",android.R.drawable.ic_menu_preferences,()->{closeDrawer();RpgModernPerformance.editGame(this,currentGame);});
        drawerItem("Compatibilidade MV/MZ",android.R.drawable.ic_menu_preferences,()->{closeDrawer();RpgModernConfig.edit(this,currentGame);});
        drawerItem("Diagnóstico RPG Maker",android.R.drawable.ic_menu_info_details,()->{closeDrawer();showDiagnostic();});
        drawerItem("Voltar",android.R.drawable.ic_media_previous,()->renderHomeMenu());
    }
    private void renderControlsMenu(){
        beginDrawerPage("controls","Controles");
        drawerItem(gameControlsVisible()?"Ocultar controles":"Mostrar controles",android.R.drawable.ic_menu_view,()->{setGameControls(!gameControlsVisible());closeDrawer();});
        drawerItem(universalControls?"Perfis de controle • universal ativo":"Perfis de controle",android.R.drawable.ic_menu_agenda,()->{closeDrawer();releaseKeys();if(profileMenu!=null)profileMenu.show();});
        drawerItem("Editar layout dos controles",android.R.drawable.ic_menu_crop,()->editControlLayout());
        drawerItem("Mapeamento de controle",android.R.drawable.ic_menu_manage,()->{if(profileMenu!=null&&profileMenu.busy()){Toast.makeText(this,"Carregando perfis.",Toast.LENGTH_SHORT).show();return;}closeDrawer();if(gamepad!=null)gamepad.showMapping(this);});
        drawerItem("Gerenciar botões",android.R.drawable.ic_menu_view,()->{closeDrawer();manageTouchButtons();});
        drawerItem("Aparência dos botões",android.R.drawable.ic_menu_gallery,()->{closeDrawer();chooseButtonSkin();});
        drawerItem("Teclado do jogo",android.R.drawable.ic_menu_edit,()->{closeDrawer();showKeyboardSettings();});
        drawerItem("Modelo do joystick",android.R.drawable.ic_menu_directions,()->{closeDrawer();chooseStickModel();});
        drawerItem(usingVirtualStick()?"Usar direcional digital":"Usar joystick virtual",android.R.drawable.ic_menu_directions,()->{
            if(!canEditGameControls())return;
            boolean enabled=!usingVirtualStick();
            useVirtualStick(enabled);
            if(controlPrefs!=null)controlPrefs.edit().putBoolean("joystick",enabled).apply();
            closeDrawer();
        });
        drawerItem("Voltar",android.R.drawable.ic_media_previous,()->renderGameSettingsMenu());
    }
    private void renderHomeMenu(){
        beginDrawerPage("home","Menu do jogo");
        ForjaVisual.gameMenu(drawer,ForjaVisual.MENU_LABELS,ForjaVisual.MENU_ICONS,new Runnable[]{this::closeDrawer,()->{slotsOpen=true;slotsMode="save";requestSlots("list",0,"-","");},null,this::hideScene,()->{closeDrawer();captureScene();},null,this::renderGameSettingsMenu,this::renderSettingsMenu,()->{closeDrawer();RpgModernPerformance.editGeneral(this);},()->{closeDrawer();showKeyboard();},null,this::quit},this::closeDrawer);
    }
    private void requestSlots(String action,int id,String revision,String name){
        if(web==null||slotsBusy)return;
        releaseKeys();slotsBusy=true;drawerPage="slots";slotDrawerWidth(true);drawer.removeAllViews();drawerItem("Aguarde o motor do jogo...",()->{});
        String expression="window.ForjaNativeSlots?window.ForjaNativeSlots.start("+org.json.JSONObject.quote(action)+","+id+","+org.json.JSONObject.quote(revision)+","+org.json.JSONObject.quote(name)+"):false";
        web.evaluateJavascript(expression,value->{
            if(!"true".equals(value)){slotsBusy=false;slotError("Motor de saves não disponível nesta tela.");return;}
            pollSlots(action,0);
        });
    }
    private void pollSlots(String action,int attempts){
        if(web==null||closing){slotsBusy=false;return;}
        if(attempts>=150){slotsBusy=false;slotError("O motor não respondeu. Verifique os saves pelo menu original.");return;}
        web.evaluateJavascript("window.ForjaNativeSlots?window.ForjaNativeSlots.poll():null",value->{
            if(value==null||"null".equals(value)){overlay.postDelayed(()->pollSlots(action,attempts+1),200);return;}
            slotsBusy=false;
            try{
                org.json.JSONObject data=new org.json.JSONObject(value);
                if(!data.optBoolean("ok")){slotError(data.optString("error","Operação indisponível."));return;}
                nativeSlots=data.getJSONArray("slots");
                if(quickLoadPending){quickLoadPending=false;org.json.JSONObject quick=null;for(int i=0;i<nativeSlots.length();i++){org.json.JSONObject candidate=nativeSlots.optJSONObject(i);if(candidate!=null&&candidate.optInt("id")==7){quick=candidate;break;}}if(quick!=null&&quick.optBoolean("occupied"))confirmNativeSlot("load",quick);else slotError("Slot rápido vazio.");return;}
                if(action.equals("quick_save")&&!slotsOpen){Toast.makeText(this,"Slot rápido salvo.",Toast.LENGTH_SHORT).show();return;}
                if(action.equals("load")){closeDrawer();return;}
                if(slotsOpen)renderNativeSlots();
            }catch(Exception e){slotError("Resposta inválida do motor.");}
        });
    }
    private void slotError(String message){
        if(closing)return;
        quickLoadPending=false;
        if(drawerContainer.getVisibility()!=View.VISIBLE){Toast.makeText(this,message,Toast.LENGTH_LONG).show();return;}
        drawer.removeAllViews();drawerItem(message,()->{});
        drawerItem("Voltar",()->requestSlots("list",0,"-",""));
        drawerItem("Fechar",()->closeDrawer());
    }
    private LinearLayout slotCard(org.json.JSONObject slot){
        LinearLayout card=column();card.setGravity(Gravity.CENTER_HORIZONTAL);card.setPadding(dp(2),dp(4),dp(2),dp(4));card.setBackgroundColor(0xff292929);
        ImageView image=new ImageView(this);image.setScaleType(ImageView.ScaleType.FIT_CENTER);ForjaVisual.slotThumb(image);
        String thumb=slot.optString("thumb","");
        if(thumb.startsWith("data:image/png;base64,")&&thumb.length()<=120000){
            try{byte[] bytes=android.util.Base64.decode(thumb.substring(22),android.util.Base64.DEFAULT);
                android.graphics.BitmapFactory.Options bounds=new android.graphics.BitmapFactory.Options();bounds.inJustDecodeBounds=true;
                android.graphics.BitmapFactory.decodeByteArray(bytes,0,bytes.length,bounds);
                if(bounds.outWidth>0&&bounds.outWidth<=160&&bounds.outHeight>0&&bounds.outHeight<=120)image.setImageBitmap(android.graphics.BitmapFactory.decodeByteArray(bytes,0,bytes.length));
            }catch(Exception ignored){}
        }
        card.addView(image,new LinearLayout.LayoutParams(-1,ForjaVisual.slotThumbHeight(this)));
        TextView label=new TextView(this);label.setTextSize(12);label.setTextColor(0xffe8dfcd);label.setPadding(dp(5),0,0,0);
        String name=slot.optString("name","");long time=slot.optLong("time",0);
        label.setText((slot.optInt("id")==7?"Slot rápido":String.format(Locale.ROOT,"Slot %02d",slot.optInt("id")))+(name.isEmpty()?"":" • "+name)+"\n"+(!slot.optBoolean("occupied")?"Vazio":time>0?new java.text.SimpleDateFormat("dd/MM/yy HH:mm",Locale.ROOT).format(new Date(time)):"Salvo • data indisponível"));
        card.addView(label,new LinearLayout.LayoutParams(-1,-2));return card;
    }
    private void renderNativeSlots(){
        beginDrawerPage("slots","Salvar / carregar slots");
        drawer.addView(ForjaVisual.slotPanels(this,"Carregar",(number,saving)->{
            org.json.JSONObject slot=null;for(int i=0;i<nativeSlots.length();i++){org.json.JSONObject candidate=nativeSlots.optJSONObject(i);if(candidate!=null&&candidate.optInt("id")==number){slot=candidate;break;}}
            final org.json.JSONObject selectedSlot=slot;LinearLayout cell=column();ForjaVisual.styleSlotCell(cell);
            if(slot!=null){boolean filled=slot.optBoolean("occupied");int id=slot.optInt("id");LinearLayout info=slotCard(slot);info.setEnabled(saving||filled);info.setAlpha(info.isEnabled()?1f:.45f);info.setContentDescription((saving?"Salvar ":"Carregar ")+(id==7?"slot rápido":"slot "+id));info.setOnClickListener(v->{if(!saving&&!filled)return;if(saving&&id==7)requestSlots("quick_save",id,"-","");else if(filled)confirmNativeSlot(saving?"save":"load",selectedSlot);else if(saving)requestSlots("save",id,"-","");});cell.addView(info,new LinearLayout.LayoutParams(-1,-2));
                if(filled&&!saving)cell.addView(ForjaVisual.slotMore(this,id,()->nativeSlotExtras(selectedSlot)),new LinearLayout.LayoutParams(-1,dp(24)));else cell.addView(new View(this),new LinearLayout.LayoutParams(-1,dp(24)));
            }else{TextView unavailable=ForjaVisual.text(this,"Slot "+number+" indisponível",12,ForjaVisual.MUTED);cell.addView(unavailable);}
            return cell;
        }),new LinearLayout.LayoutParams(-1,-2));
        drawerItem("Voltar",()->{closeDrawer();options();});
    }
    private void confirmNativeSlot(String action,org.json.JSONObject slot){
        drawerPage="slotDetail";drawerContainer.scrollTo(0,0);drawer.removeAllViews();drawer.addView(slotCard(slot));
        drawerItem(action.equals("load")?"Carregar? Progresso não salvo será perdido.":action.equals("delete")?"Excluir este save do jogo?":"Substituir este save do jogo?",()->{});
        drawerItem("Confirmar",()->requestSlots(action,slot.optInt("id"),slot.optString("revision"),""));
        drawerItem("Cancelar",()->renderNativeSlots());
    }
    private void nativeSlotExtras(org.json.JSONObject slot){
        drawerPage="slotDetail";drawerContainer.scrollTo(0,0);drawer.removeAllViews();drawer.addView(slotCard(slot));
        if(slot.optInt("id")!=7)drawerItem("Renomear",()->renameNativeSlot(slot));
        drawerItem("Excluir",()->confirmNativeSlot("delete",slot));
        drawerItem("Voltar",()->renderNativeSlots());
    }
    private void renameNativeSlot(org.json.JSONObject slot){
        drawerPage="slotDetail";drawerContainer.scrollTo(0,0);drawer.removeAllViews();StringBuilder name=new StringBuilder(slot.optString("name",""));
        TextView label=new TextView(this);label.setTextColor(0xffd7b66d);label.setText(name.toString());drawer.addView(label);
        Runnable save=()->{if(keyboard!=null)keyboard.dismiss();requestSlots("rename",slot.optInt("id"),slot.optString("revision"),name.toString().trim());};
        drawerItem("Salvar nome",save);drawerItem("Cancelar",()->{if(keyboard!=null)keyboard.dismiss();renderNativeSlots();});
        if(keyboard!=null)keyboard.dismiss();
        keyboard=new ForjaCompactKeyboard(this,overlay,key->{
            if(key.equals("\n")){save.run();return;}
            if(key.equals("\b")){if(name.length()>0)name.deleteCharAt(name.length()-1);}
            else if(name.length()<48)name.append(key);label.setText(name.toString());
        },()->keyboard=null,keyboardMedium(),keyboardScope());
    }
    private void hideAndroidKeyboard(){android.view.inputmethod.InputMethodManager imm=(android.view.inputmethod.InputMethodManager)getSystemService(Context.INPUT_METHOD_SERVICE);if(imm!=null&&web!=null)imm.hideSoftInputFromWindow(web.getWindowToken(),0);}
    private void restoreInputMode(){if(web!=null)web.evaluateJavascript("(function(){var f=window.__forjaSuppressedInput;if(!f)return;if(f.old===null)f.field.removeAttribute('inputmode');else f.field.setAttribute('inputmode',f.old);delete window.__forjaSuppressedInput;})()",null);}
    private void showKeyboard(){if(keyboard!=null){keyboard.dismiss();return;}showGameKeyboard(false);}
    private void showGameKeyboard(boolean automatic){
        if(keyboard!=null||web==null||hiddenSceneCover!=null)return;
        automaticKeyboard=automatic;hideAndroidKeyboard();
        if(automatic)web.evaluateJavascript("(function(){var f=window.__forjaInputFocus,e=document.activeElement;if(!f||f.field!==e||!e)return;window.__forjaSuppressedInput={field:e,old:e.getAttribute('inputmode')};e.setAttribute('inputmode','none');})()",null);
        keyboard=new ForjaCompactKeyboard(this,overlay,text->{
            if(web==null)return;
            String value=org.json.JSONObject.quote(text);
            web.evaluateJavascript("(function(t){var e=document.activeElement;if(e&&(e.tagName==='INPUT'||e.tagName==='TEXTAREA')&&!e.readOnly&&!e.disabled){if(t==='\\n'){e.dispatchEvent(new KeyboardEvent('keydown',{key:'Enter',bubbles:true}));return;}var a=e.selectionStart,b=e.selectionEnd;if(a===null||b===null)return;if(t==='\\b'){if(a===b)a=Math.max(0,a-1);t='';}e.setRangeText(t,a,b,'end');e.dispatchEvent(new Event('input',{bubbles:true}));}else if(t==='\\n'){document.dispatchEvent(new KeyboardEvent('keydown',{key:'Enter',keyCode:13,bubbles:true}));}})("+value+");",null);
            if(automatic&&"\n".equals(text)&&keyboard!=null)keyboard.dismiss();
        },()->{keyboard=null;if(automaticKeyboard)restoreInputMode();automaticKeyboard=false;},keyboardMedium(),keyboardScope());
    }
    private void captureScene(){
        closeDrawer();if(web==null||web.getWidth()<1||web.getHeight()<1)return;
        // The WebView alone is drawn; native controls are separate siblings.
        android.graphics.Bitmap bitmap=null;
        try{
            int w=web.getWidth(),h=web.getHeight();
            float scale=Math.min(1f,1280f/Math.max(w,h));
            bitmap=android.graphics.Bitmap.createBitmap(Math.max(1,Math.round(w*scale)),Math.max(1,Math.round(h*scale)),android.graphics.Bitmap.Config.ARGB_8888);
            android.graphics.Canvas canvas=new android.graphics.Canvas(bitmap);canvas.scale(scale,scale);web.draw(canvas);
            File folder=ForjaFolders.captureRoot(ForjaFolders.root());
            File target=GameData.safeChild(folder,new java.text.SimpleDateFormat("yyyyMMdd-HHmmss",Locale.ROOT).format(new Date())+"-"+UUID.randomUUID().toString().substring(0,8)+".png");
            try(FileOutputStream out=new FileOutputStream(target)){if(!bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG,100,out))throw new IOException("PNG");}
            Toast.makeText(this,"Captura salva.",Toast.LENGTH_SHORT).show();
        }catch(Exception e){Toast.makeText(this,"Falha ao capturar a tela.",Toast.LENGTH_SHORT).show();}
        finally{if(bitmap!=null)bitmap.recycle();}
    }
    private void quit(){
        if(slotsBusy)return;
        releaseKeys();
        beginDrawerPage("quit","Sair do jogo");drawerContainer.setVisibility(View.VISIBLE);refreshControlVisibility();
        drawerItem("Sair? Salve pelo menu do jogo antes.",()->{});
        drawerItem("Confirmar",()->finish());drawerItem("Cancelar",()->renderHomeMenu());
    }
    @Override public void onBackPressed(){
        if(keyboard!=null){keyboard.dismiss();return;}
        if(hiddenSceneCover!=null){showScene();return;}
        if(controls!=null&&controls.isEditing()){finishControlLayout(false);return;}
        if(drawerContainer!=null&&drawerContainer.getVisibility()==View.VISIBLE){
            if(slotsBusy)return;
            switch(drawerPage){
                case "controls":renderGameSettingsMenu();break;
                case "slotDetail":renderNativeSlots();break;
                case "slots":slotsOpen=false;quickLoadPending=false;renderHomeMenu();break;
                case "game":case "console":renderHomeMenu();break;
                default:closeDrawer();
            }return;
        }
        if(nativeVideo!=null){quit();return;}if(videoContainer!=null){hideGameVideo();return;}quit();
    }
    @Override protected void onPause(){autoKeyboardHandler.removeCallbacks(autoKeyboardTick);if(automaticKeyboard&&keyboard!=null)keyboard.dismiss();showScene();finishControlLayout(false);activityPaused=true;if(gamepad!=null)gamepad.stop();releaseKeys();if(nativeVideo!=null){nativePaused=true;if(nativePrepared)nativeVideo.pause();}if(web!=null)web.onPause();super.onPause();}
    @Override protected void onResume(){super.onResume();activityPaused=false;refreshKeyboardMode();if(gamepad!=null)gamepad.start();nativeLastProgress=android.os.SystemClock.elapsedRealtime();if(web!=null)web.onResume();if(nativeVideo!=null){nativePaused=false;if(nativePrepared)nativeVideo.start();}}
    @Override protected void onDestroy(){
        autoKeyboardHandler.removeCallbacks(autoKeyboardTick);if(keyboard!=null)keyboard.dismiss();
        if(gamepad!=null)gamepad.stop();releaseKeys();
        if(videoFailureDialog!=null){videoFailureDialog.dismiss();videoFailureDialog=null;}
        closing=true;
        stopNativeVideo();
        hideGameVideo();
        if(Build.VERSION.SDK_INT>=24)ServiceWorkerController.getInstance().setServiceWorkerClient(null);
        if(web!=null){web.removeJavascriptInterface("ForjaFiles");web.removeJavascriptInterface("ForjaResources");web.removeJavascriptInterface("ForjaSaves");web.stopLoading();android.view.ViewParent p=web.getParent();if(p instanceof ViewGroup)((ViewGroup)p).removeView(web);web.destroy();web=null;}
        super.onDestroy();
    }
}

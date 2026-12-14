package com.mxlfall.forja;
import android.app.Activity;
import android.os.Bundle;
import android.os.Environment;
import android.provider.DocumentsContract;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.UUID;

/** Debug-only synthetic fixture. No RPG Maker engine assets or commercial game. */
public final class RpgModernSmokeActivity extends Activity {
    private void put(File root,String rel,String text)throws IOException{
        File f=new File(root,rel);
        if(!f.getParentFile().isDirectory()&&!f.getParentFile().mkdirs())throw new IOException("fixture");
        try(FileOutputStream out=new FileOutputStream(f)){out.write(text.getBytes(StandardCharsets.UTF_8));}
    }
    @Override public void onCreate(Bundle state){
        super.onCreate(state);
        String kind=getIntent().getStringExtra("kind");
        if(!"MV".equals(kind)&&!"MZ".equals(kind)){finish();return;}
        try{
            if("MV".equals(kind)){
                try{ForjaTranslationSmoke.run(this);}
                catch(Exception e){android.util.Log.e("ForjaModern","FORJA_TRANSLATION_SMOKE FAIL",e);finish();return;}
            }
            String relative="Documents/Forja-MV-MZ-fixtures/"+kind+"-"+UUID.randomUUID();
            File root=new File(Environment.getExternalStorageDirectory(),relative);
            boolean mz=kind.equals("MZ");
            File content=mz?root:new File(root,"www");
            String prefix=mz?"rmmz":"rpg";
            File movies=new File(content,"movies");if(!movies.mkdirs())throw new IOException("fixture movies");
            for(String color:new String[]{"red","green","blue"}){
                try(InputStream in=getAssets().open("forja-media-test/"+color+".webm");OutputStream out=new FileOutputStream(new File(movies,color+".webm"))){byte[] bytes=new byte[4096];int n;while((n=in.read(bytes))!=-1)out.write(bytes,0,n);}
            }
            try(InputStream in=getAssets().open("forja-media-test/long.mp4");OutputStream out=new FileOutputStream(new File(movies,"long.mp4"))){byte[] bytes=new byte[4096];int n;while((n=in.read(bytes))!=-1)out.write(bytes,0,n);}
            put(content,"movies/fallback_ptbr.mp4","invalid media");
            try(InputStream in=getAssets().open("forja-media-test/red.webm");OutputStream out=new FileOutputStream(new File(movies,"fallback_ptbr.webm"))){byte[] bytes=new byte[4096];int n;while((n=in.read(bytes))!=-1)out.write(bytes,0,n);}
            put(content,"img/pictures/Test.png","test");
            put(content,"js/"+prefix+"_core.js","var Utils={isNwjs:function(){return typeof require==='function'&&typeof process==='object';}};function WebAudio(){};WebAudio.prototype.initialize=function(url){this.url=url;};");
            put(content,"js/compat-module.js","module.exports=42;");
            File audio=new File(content,"audio/bgm");if(!audio.mkdirs())throw new IOException("fixture audio");
            for(String ext:new String[]{"ogg","m4a"}){
                try(InputStream in=getAssets().open("forja-media-test/only."+ext);OutputStream out=new FileOutputStream(new File(audio,"only_"+ext+"."+ext))){byte[] bytes=new byte[4096];int n;while((n=in.read(bytes))!=-1)out.write(bytes,0,n);}
            }
            put(content,"data/System.json","{\"fixture\":true,\"gameTitle\":\"Test game\",\"terms\":{\"commands\":[\"Attack\"],\"messages\":{\"victory\":\"%1 won!\"}}}");
            put(content,"data/Map001.json","{\"displayName\":\"Old town\",\"events\":[null,{\"pages\":[{\"list\":[{\"code\":101,\"parameters\":[\"Face\",0,0,2,\"Guide\"]},{\"code\":401,\"parameters\":[\"Hello \\\\V[1]!\"]},{\"code\":102,\"parameters\":[[\"Yes\",\"No\"],-1,0,2,0]},{\"code\":355,\"parameters\":[\"Hello \\\\V[1]!\"]}]}]}]}");
            put(content,"data/Items.json","[null,{\"name\":\"Potion\",\"description\":\"Restore HP\",\"note\":\"Potion\",\"iconIndex\":1}]");
            put(content,"js/"+prefix+"_managers.js",(mz?"":"var Graphics={_video:null,playVideo:function(src){this._playVideo(src);},_playVideo:function(src){this._video.src=src;this._video.load();}};")+"function StorageManager(){};StorageManager."+
                (mz?"forageKey=function(n){return 'rmmzsave.1.'+n;};":"webStorageKey=function(n){return 'RPG File'+n;};"));
            String operation=mz?
                "if(!StorageManager.__forjaInstalled)throw Error('MZ bridge not installed');var v=await StorageManager.loadFromForage('file1');if(v===null){if(sessionStorage.getItem('reload'))throw Error('MZ missing after reload');await StorageManager.saveToForage('file1','persist');if(await StorageManager.loadFromForage('file1')!=='persist')throw Error('MZ immediate read');sessionStorage.setItem('reload','1');location.reload();return;}if(v!=='persist'||!StorageManager.forageExists('file1')||!sessionStorage.getItem('reload'))throw Error('MZ reload value '+typeof v+' '+JSON.stringify(v));":
                "if(!StorageManager.__forjaInstalled)throw Error('MV bridge not installed');var v=localStorage.getItem('RPG File1');if(v===null){if(sessionStorage.getItem('reload'))throw Error('MV missing after reload');localStorage.setItem('RPG File1','persist');if(localStorage.getItem('RPG File1')!=='persist')throw Error('MV immediate read');if(JSON.parse(ForjaSaves.read('RPG File1'))[0]!=='persist')throw Error('MV native write');sessionStorage.setItem('reload','1');location.reload();return;}if(v!=='persist'||!sessionStorage.getItem('reload'))throw Error('MV reload value '+typeof v+' '+JSON.stringify(v));";
            put(content,"index.html","<!doctype html><meta name='viewport' content='width=device-width'><script src='js/"+prefix+"_core.js'></script><script src='js/"+prefix+"_managers.js'></script>"+
                "<body>FORJA "+kind+"<script>(async function(){try{"+
                "if(Utils.isNwjs()||typeof require!=='function'||require('./js/compat-module.js')!==42||!require('fs').statSync('/game/img/pictures').isDirectory())throw Error('desktop bootstrap');"+
                "var f=require('fs'),nw=require('nw.gui'),p=nw.App.dataPath+'/test.txt';if(sessionStorage.getItem('reload')){if(f.readFileSync(p,'utf8')!=='persist')throw Error('plugin persistence');}else f.writeFileSync(p,'persist');if(nw.Window.get().window!==window||f.existsSync('/etc/passwd'))throw Error('NW isolation');"+
                (mz?"if(window.forjaCoreOverride!==true)throw Error('core override missing');":"")+
                "var ac=new AudioContext();for(var ext of ['ogg','m4a']){var w=new WebAudio();w.initialize('audio/bgm/only_'+ext+'.'+(ext==='ogg'?'m4a':'ogg'));if(!w.url.endsWith('.'+ext))throw Error('audio format selection '+ext);var response=await fetch(w.url);var decoded=await ac.decodeAudioData(await response.arrayBuffer());if(decoded.duration<0.4)throw Error('audio decode '+ext);}await ac.close();console.log('FORJA_MODERN_SMOKE DESKTOP_AUDIO "+kind+"');"+
                "var video=document.createElement('video');video.id='"+(mz?"gameVideo":"GameVideo")+"';video.controls=true;document.body.appendChild(video);"+
                "await new Promise(function(resolve){setTimeout(resolve,100);});if(!video.playsInline||video.controls)throw Error('inline video startup');"+
                "video.controls=true;video.dispatchEvent(new Event('play'));if(video.controls)throw Error('inline video play');"+
                "console.log('FORJA_MODERN_SMOKE VIDEO_READY "+kind+"');"+operation+
                "var r=await fetch('data/System.json');var sys=await r.json();if(!sys.fixture||sys.gameTitle!=='Jogo de teste'||sys.terms.messages.victory!=='%1 venceu!')throw Error('translated system');"+
                "var map=await (await fetch('data/Map001.json')).json();var cmds=map.events[1].pages[0].list;if(cmds[0].parameters[0]!=='Face'||cmds[1].parameters[0]!=='Olá \\\\V[1]!'||cmds[2].parameters[0][0]!=='Sim'||cmds[3].parameters[0]!=='Hello \\\\V[1]!')throw Error('translated event/script isolation');"+
                "var items=await (await fetch('data/Items.json')).json();if(items[1].name!=='Poção'||items[1].note!=='Potion'||items[1].iconIndex!==1)throw Error('translated item/note isolation');"+
                "var ended=[];for(var color of ['red','green','blue']){await new Promise(function(resolve,reject){var timer=setTimeout(function(){reject(Error('video timeout '+color));},10000);video.onended=function(){clearTimeout(timer);ended.push(color);resolve();};video.onerror=function(){clearTimeout(timer);reject(Error('video error '+color));};video.loop=false;video.muted=true;video.src='movies/'+color+'.webm';video.play().catch(function(e){clearTimeout(timer);reject(e);});});}"+
                "if(ended.join(',')!=='red,green,blue')throw Error('video sequence');console.log('FORJA_MODERN_SMOKE MEDIA_SEQUENCE "+kind+"');"+
                (mz?"":"if(JSON.parse(ForjaResources.list('img','pictures','.png')).join(',')!=='Test')throw Error('resource listing');Graphics._video=video;await new Promise(function(resolve,reject){var timer=setTimeout(function(){reject(Error('fallback timeout'));},12000);video.onloadeddata=function(){video.play().catch(reject);};video.onended=function(){clearTimeout(timer);resolve();};video.onerror=function(){clearTimeout(timer);reject(Error('fallback failed'));};Graphics.playVideo('movies/fallback_ptbr.mp4');});if(!video.currentSrc.endsWith('fallback_ptbr.webm'))throw Error('wrong fallback');console.log('FORJA_MODERN_SMOKE MEDIA_FALLBACK MV');await new Promise(function(resolve,reject){var timer=setTimeout(function(){reject(Error('long MP4 timeout'));},65000);video.onloadeddata=function(){video.play().catch(reject);};video.onended=function(e){clearTimeout(timer);var endedAt=e.detail&&e.detail.forjaNative?e.detail.position/1000:video.currentTime;if(!e.detail||!e.detail.forjaNative||endedAt<45)reject(Error('MP4 native direct did not complete'));else resolve();};video.onerror=function(){clearTimeout(timer);reject(Error('long MP4 decode error'));};Graphics.playVideo('movies/long.mp4');});console.log('FORJA_MODERN_SMOKE LONG_MP4 MV');")+
                "var blocked=false;try{var e=await fetch('https://example.invalid/forja');blocked=!e.ok;}catch(x){blocked=true;}if(!blocked)throw Error('network');"+
                "console.log('FORJA_MODERN_SMOKE OK "+kind+"');}catch(e){console.log('FORJA_MODERN_SMOKE FAIL "+kind+" '+e);}})();</script>");
            String uri=DocumentsContract.buildTreeDocumentUri(ForjaFolders.AUTH,"primary:"+relative).toString();
            Game game=new Game("Forja fixture "+kind,"RPG Maker",uri);
            File dir=ForjaTranslations.folder(this,game);
            RpgWebFiles webFiles=new RpgWebFiles(root,RenPyGames.digest(dir.getPath()));
            String original=GameData.read(new File(content,"data/Map001.json"),65536);
            int count=RpgModernTranslations.extract(webFiles,dir);
            java.util.Map<String,String> catalog=ForjaTranslations.catalog(dir);
            if(count<8||catalog.containsValue("Face")||catalog.containsValue("iconIndex"))throw new IOException("Translation catalog");
            org.json.JSONObject patch=new org.json.JSONObject().put("Test game","Jogo de teste").put("%1 won!","%1 venceu!")
                .put("Hello \\V[1]!","Olá \\V[1]!").put("Yes","Sim").put("Potion","Poção");
            if(!ForjaTranslations.safeText("Hello \\V[1]!","Olá \\V[1]!")||ForjaTranslations.safeText("Hello \\V[1]!","Olá \\V[2]!")||
                ForjaTranslations.safeText("%1 won!","Venceu!")||ForjaTranslations.safeText("Wait\\!","Espere"))throw new IOException("Control token validation");
            GameData.write(ForjaTranslations.file(dir,"patch.json"),patch.toString());
            ForjaTranslations.enable(dir,true);
            if(!original.equals(GameData.read(new File(content,"data/Map001.json"),65536)))throw new IOException("Original changed");
            android.util.Log.i("ForjaModern","FORJA_RPG_TRANSLATION_CATALOG OK "+kind+" "+count);
            if(mz){
                File home=GameData.ensure(this,game),cores=RpgModernConfig.coreFolder(home);
                for(String part:RpgCoreOverrides.PARTS){
                    String name="rmmz_"+part+".js";File source=new File(content,"js/"+name);
                    if(!source.isFile())put(content,"js/"+name,"// original fixture "+part);
                    String body=GameData.read(source,65536);
                    if(part.equals("core"))body+="\nwindow.forjaCoreOverride=true;";
                    put(cores,name,body);
                }
                RpgModernConfig config=new RpgModernConfig();config.cores=true;config.video="mp4";config.save(home);
                RpgModernConfig restored=RpgModernConfig.read(home);
                if(!restored.cores||!restored.video.equals("mp4"))throw new IOException("Compatibility config roundtrip");
                if(GameData.read(new File(content,"js/rmmz_core.js"),65536).contains("forjaCoreOverride"))throw new IOException("Original core modified");
            }
            startActivity(RpgModernActivity.intent(this,game));
        }catch(Exception e){android.util.Log.e("ForjaModern","Fixture creation failed",e);}
        finally{finish();}
    }
}

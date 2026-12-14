/* MV local movie transport. One bounded attempt per backend/source, no automatic scene skip. */
;(function(){
    "use strict";
    if(typeof Graphics==="undefined"||typeof document==="undefined"||
        typeof ForjaResources==="undefined"||typeof Graphics.playVideo!=="function"||
        typeof Graphics._playVideo!=="function")return;
    var play=Graphics.playVideo,load=Graphics._playVideo,state=null,serial=0;
    var isPlaying=Graphics.isVideoPlaying;
    if(typeof isPlaying==="function")Graphics.isVideoPlaying=function(){
        return !!(state&&state.owner===this&&state.phase!=="done")||isPlaying.apply(this,arguments);
    };
    function absolute(src){try{return new URL(src,document.baseURI).href;}catch(e){return "";}}
    function report(s){console.log("FORJA_DIAG "+s);}
    function stopTimer(s){if(s.timer!==null){clearInterval(s.timer);s.timer=null;}}
    function stopNative(s){if(s.nativeToken){ForjaResources.nativeStop(s.nativeToken);s.nativeToken=null;}}
    function silence(video){
        try{video.pause();video.removeAttribute("src");video.load();}catch(e){}
    }
    function reset(s){
        if(!s)return;stopTimer(s);stopNative(s);s.phase="done";
    }
    function wait(s){
        s.owner._videoLoading=true;
        if(typeof s.owner._updateVisibility==="function")s.owner._updateVisibility(false);
    }
    function finish(s,skip,position,duration){
        if(state!==s||s.phase==="done")return;
        reset(s);s.owner._videoLoading=false;
        if(typeof s.owner._updateVisibility==="function")s.owner._updateVisibility(false);
        var v=s.owner._video;
        if(skip){
            silence(v);
            if(typeof s.owner._onVideoEnd==="function")s.owner._onVideoEnd();
            report("video ignorado explicitamente pelo jogador");
        }else{
            v.dispatchEvent(new CustomEvent("ended",{detail:{forjaNative:true,position:position,duration:duration}}));
        }
    }
    function fail(s){
        stopTimer(s);s.phase="failed";wait(s);silence(s.owner._video);
        report("video sem alternativa funcional "+s.original.split("/").pop());
        if(typeof ForjaResources.videoFailure==="function")ForjaResources.videoFailure(s.id,s.original.split("/").pop());
        else{reset(s);s.owner._videoLoading=false;if(typeof s.owner._onVideoError==="function")s.owner._onVideoError();}
    }
    function native(s,src){
        if(!/\.mp4(?:\?|$)/i.test(src)||typeof ForjaResources.nativePlay!=="function"||s.tried["native:"+src])return false;
        s.tried["native:"+src]=true;
        var v=s.owner._video,token=String(++serial);
        try{
            if(!ForjaResources.nativePlay(src,token,v.muted?0:v.volume))return false;
            s.phase="native";s.nativeToken=token;wait(s);
            // The stock _playVideo normally installs this callback. Direct playback
            // deliberately avoids its load() and play() race.
            if(typeof s.owner._onVideoEnd==="function")v.onended=s.owner._onVideoEnd.bind(s.owner);
            silence(v);report("video nativo direto "+src.split("/").pop());return true;
        }catch(e){stopNative(s);return false;}
    }
    function monitor(s){
        stopTimer(s);s.last=0;s.idle=0;s.tick=Date.now();
        s.timer=setInterval(function(){
            if(state!==s||s.phase!=="web"){stopTimer(s);return;}
            var v=s.owner._video,now=Date.now(),dt=now-s.tick;s.tick=now;
            if(document.hidden||dt>4000||v.ended){s.idle=0;return;}
            if(v.currentTime>s.last+0.05){s.last=v.currentTime;s.idle=0;return;}
            // Stock MV has no pause UI; do not interrupt an intentional pause after progress.
            if(v.paused&&s.last>0&&v.readyState>=2){s.idle=0;return;}
            s.idle+=Math.max(0,dt);
            if(s.idle>=12000){report("video sem progresso "+s.current.split("/").pop());next(s);}
        },1000);
    }
    function web(s,src){
        if(s.tried["web:"+src])return false;
        s.tried["web:"+src]=true;s.phase="web";s.current=src;
        try{load.call(s.owner,src);monitor(s);return true;}
        catch(e){report("video WebView falhou "+String(e));return false;}
    }
    function next(s){
        if(state!==s||s.phase==="done"||s.phase==="failed")return;
        stopTimer(s);stopNative(s);
        s.phase="switch";wait(s);silence(s.owner._video);
        // Prefer Android's direct-file player for MP4. If it fails, try the same
        // basename in WebM, then the remaining WebView source once.
        for(var i=0;i<s.sources.length;i++)if(native(s,s.sources[i]))return;
        for(var j=0;j<s.sources.length;j++)if(web(s,s.sources[j]))return;
        fail(s);
    }
    Graphics.playVideo=function(src){
        reset(state);
        var original=absolute(src),other="";
        try{other=ForjaResources.alternate(original);}catch(e){}
        var s={id:String(++serial),owner:this,original:original,sources:other&&other!==original?[original,other]:[original],
            tried:Object.create(null),phase:"new",current:"",nativeToken:null,timer:null};
        state=s;
        return play.apply(this,arguments);
    };
    Graphics._playVideo=function(src){
        var s=state;
        if(!s||s.owner!==this)return load.apply(this,arguments);
        if(s.phase==="new"){next(s);return;}
        // ResourceHandler retries are obsolete once Forja owns this playback.
        if(s.sources.indexOf(absolute(src))>=0)return;
        return load.apply(this,arguments);
    };
    document.addEventListener("error",function(e){
        var s=state,v=e.target;
        if(!s||v!==s.owner._video||s.phase==="done")return;
        e.stopImmediatePropagation();
        if(s.phase==="web"&&v.error&&[2,3,4].indexOf(v.error.code)>=0&&absolute(v.currentSrc||v.src)===s.current){
            report("video erro "+v.error.code+" "+s.current.split("/").pop());next(s);
        }
    },true);
    document.addEventListener("ended",function(e){
        var s=state;if(s&&e.target===s.owner._video&&s.phase==="web"){reset(s);s.owner._videoLoading=false;}
    },true);
    if(typeof window!=="undefined"){
        window.ForjaNativeVideoResult=function(token,ok,position,duration){
            var s=state;if(!s||s.nativeToken!==token)return;
            s.nativeToken=null;
            if(ok&&duration>0&&position>=duration-1000)finish(s,false,position,duration);
            else{report("video nativo falhou; tentando outra fonte");next(s);}
        };
        window.ForjaVideoDecision=function(id,choice){
            var s=state;if(!s||s.id!==id||s.phase!=="failed")return;
            if(choice==="retry"){s.tried=Object.create(null);s.phase="switch";next(s);}
            else if(choice==="skip")finish(s,true,0,0);
        };
    }
})();

;(function(){
    "use strict";
    if(typeof ForjaFiles==="undefined"||typeof document==="undefined")return;
    function select(src,kind,encrypted){
        try{
            var url=new URL(src,document.baseURI).href;
            var selected=ForjaFiles.media(url,kind,!!encrypted);
            if(selected&&selected!==url){console.log("FORJA_DIAG media selecionada "+selected.split("/").pop());return selected;}
        }catch(e){}
        return src;
    }
    if(typeof WebAudio!=="undefined"&&typeof WebAudio.prototype.initialize==="function"){
        var init=WebAudio.prototype.initialize;
        WebAudio.prototype.initialize=function(url){
            var encrypted=(typeof Decrypter!=="undefined"&&Decrypter.hasEncryptedAudio)||
                (typeof Utils!=="undefined"&&typeof Utils.hasEncryptedAudio==="function"&&Utils.hasEncryptedAudio());
            var args=Array.prototype.slice.call(arguments);args[0]=select(url,"audio",encrypted);
            return init.apply(this,args);
        };
    }
    if(typeof Graphics!=="undefined"&&typeof Graphics.playVideo==="function"){
        var play=Graphics.playVideo;
        Graphics.playVideo=function(src){var args=Array.prototype.slice.call(arguments);args[0]=select(src,"video",false);return play.apply(this,args);};
    }
    if(typeof Video!=="undefined"&&typeof Video.play==="function"){
        var mzPlay=Video.play;
        Video.play=function(src){var args=Array.prototype.slice.call(arguments);args[0]=select(src,"video",false);return mzPlay.apply(this,args);};
    }
    if(typeof XMLHttpRequest!=="undefined"){
        var open=XMLHttpRequest.prototype.open;
        XMLHttpRequest.prototype.open=function(method,url){
            var result=open.apply(this,arguments),s=String(url);
            if(/(?:^|\/)audio\//.test(s)){
                var xhr=this;
                xhr.addEventListener("loadend",function(){if(xhr.status<200||xhr.status>=300)console.log("FORJA_DIAG audio HTTP "+xhr.status+" "+s.split("/").pop());},{once:true});
            }
            return result;
        };
    }
})();

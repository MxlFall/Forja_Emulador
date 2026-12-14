
/* Appended in memory to the original manager script; never edits the game. */
;(function(){
    "use strict";
    var bridge=window.ForjaSaves;
    if(!bridge||typeof StorageManager==="undefined")throw new Error("Forja: ponte de saves indisponível");
    if(StorageManager.__forjaInstalled)return;
    StorageManager.__forjaInstalled=true;
    function get(key){
        var raw=bridge.read(String(key));
        var envelope=JSON.parse(String(raw));
        if(!Array.isArray(envelope)||envelope.length!==1||
            (envelope[0]!==null&&typeof envelope[0]!=="string"))
            throw new Error("Forja: resposta de save inválida");
        return envelope[0];
    }
    function put(key,value){bridge.write(String(key),String(value));}
    function remove(key){bridge.remove(String(key));}
    function keys(){return JSON.parse(String(bridge.keys()));}
    if(typeof StorageManager.forageKey==="function"){
        // MZ: preserve the stock compression and key-generation methods.
        // StorageManager.saveZip/loadZip continue calling the functions below.
        StorageManager.updateForageKeys=function(){
            var manager=this;
            manager._forageKeysUpdated=false;
            return Promise.resolve().then(function(){
                manager._forageKeys=keys();manager._forageKeysUpdated=true;return 0;
            });
        };
        StorageManager.forageExists=function(name){return get(this.forageKey(name))!==null;};
        StorageManager.saveToForage=function(name,zip){
            var manager=this;
            return Promise.resolve().then(function(){put(manager.forageKey(name),zip);return manager.updateForageKeys();});
        };
        StorageManager.loadFromForage=function(name){
            var manager=this;
            return Promise.resolve().then(function(){return get(manager.forageKey(name));});
        };
        StorageManager.removeForage=function(name){
            var manager=this;
            return Promise.resolve().then(function(){remove(manager.forageKey(name));return manager.updateForageKeys();});
        };
        console.log("Forja: MZ storage ready");
    }else if(typeof StorageManager.webStorageKey==="function"){
        // MV: backup and restore also use localStorage directly. Route its
        // explicit method calls, including backup keys; leave sessionStorage alone.
        var store=window.localStorage, proto=Storage.prototype;
        var read=proto.getItem,write=proto.setItem,del=proto.removeItem;
        var clear=proto.clear,keyAt=proto.key;
        proto.getItem=function(k){return this===store?get(k):read.call(this,k);};
        proto.setItem=function(k,v){if(this===store)put(k,v);else write.call(this,k,v);};
        proto.removeItem=function(k){if(this===store)remove(k);else del.call(this,k);};
        proto.key=function(n){return this===store?(keys()[Number(n)]||null):keyAt.call(this,n);};
        proto.clear=function(){if(this===store){keys().forEach(remove);}else clear.call(this);};
        // Some plugins inspect Storage.length. Standard MV saves do not need it.
        var length=Object.getOwnPropertyDescriptor(proto,"length");
        if(length&&length.configurable&&length.get)Object.defineProperty(proto,"length",{
            configurable:true,enumerable:length.enumerable,get:function(){return this===store?keys().length:length.get.call(this);}
        });
        console.log("Forja: MV storage ready");
    }else{
        throw new Error("Forja: StorageManager não reconhecido; salvamento não validado");
    }
})();

/* Stock MV/MZ save slots 1..5 plus independent Forja slots 6 and quick, NOT emulator memory snapshots.
 * Native DataManager owns the real save and global metadata. No separate
 * incompatible save format. Forja metadata is bound to the native timestamp.
 */
;(function(){
    "use strict";
    if(typeof DataManager==="undefined"||typeof StorageManager==="undefined"||!window.ForjaSaves)return;
    var mz=typeof StorageManager.forageKey==="function", bridge=window.ForjaSaves;
    var metaKey="forja.native-slot-metadata.v1",busy=false,result=null;
    function metadata(){
        try{var a=JSON.parse(String(bridge.read(metaKey)))[0];return a?JSON.parse(a):{};}catch(e){return {};}
    }
    function store(meta){bridge.write(metaKey,JSON.stringify(meta));}
    function info(id){
        if(mz&&typeof DataManager.savefileInfo==="function")return DataManager.savefileInfo(id);
        var global=DataManager.loadGlobalInfo();
        return global&&global[id];
    }
    function exists(id){
        if(mz)return StorageManager.exists("file"+id);
        return StorageManager.exists(id);
    }
    function entry(id,meta){
        if(id>=6)return extraEntry(id,readExtra(id));
        var occupied=!!exists(id),data=occupied?info(id):null;
        var revision=occupied?(data&&data.timestamp?String(data.timestamp):"unknown"):"-";
        var extras=meta[id];
        if(!extras||extras.revision!==revision||revision==="unknown")extras={};
        return {id:id,occupied:occupied,revision:revision,time:data&&data.timestamp?Number(data.timestamp):0,name:extras.name||"",thumb:extras.thumb||""};
    }
    function readExtra(id){
        if(typeof bridge.slotRead!=="function")throw new Error("Slots independentes indisponíveis.");
        var raw=JSON.parse(String(bridge.slotRead(id)))[0];
        if(raw===null)return null;
        var value=JSON.parse(raw);
        if(!value||typeof value.contents!=="string"||typeof value.revision!=="string"||!value.revision)throw new Error("Slot Forja inválido.");
        return value;
    }
    function extraEntry(id,value){
        return {id:id,occupied:!!value,revision:value?value.revision:"-",time:value?value.time:0,name:id===7||!value?"":value.name||"",thumb:value?value.thumb||"":""};
    }
    function preview(id,thumb){
        if(typeof bridge.slotPreview!=="function")return;
        try{var key=id>=6?"":mz?StorageManager.forageKey("file"+id):StorageManager.webStorageKey(id);bridge.slotPreview(id,key,thumb||"");}catch(e){}
    }
    function list(){
        var meta=metadata(),slots=[];
        if(typeof bridge.slotRead==="function"){var quick=entry(7,meta);slots.push(quick);if(quick.occupied&&quick.thumb)preview(7,quick.thumb);}
        for(var i=1;i<=5;i++){var slot=entry(i,meta);slots.push(slot);if(slot.occupied&&slot.thumb)preview(i,slot.thumb);}
        if(typeof bridge.slotRead==="function"){var sixth=entry(6,meta);slots.push(sixth);if(sixth.occupied&&sixth.thumb)preview(6,sixth.thumb);}
        return slots;
    }
    function canSave(){
        return typeof Scene_Map!=="undefined"&&typeof SceneManager!=="undefined"&&SceneManager._scene instanceof Scene_Map&&
            !SceneManager.isSceneChanging()&&typeof $gameSystem!=="undefined"&&$gameSystem&&$gameSystem.isSaveEnabled()&&
            typeof $gameParty!=="undefined"&&$gameParty&&(!$gameParty.inBattle||!$gameParty.inBattle())&&
            (typeof $gameMessage==="undefined"||!$gameMessage||!$gameMessage.isBusy())&&
            (typeof $gameMap==="undefined"||!$gameMap||!$gameMap.isEventRunning());
    }
    function canLoad(){
        // Keep loading to stable map or title; never interrupt a running event.
        if(canSave())return true;
        return typeof Scene_Title!=="undefined"&&typeof SceneManager!=="undefined"&&SceneManager._scene instanceof Scene_Title&&!SceneManager.isSceneChanging();
    }
    function thumbnail(){
        try{
            var source=Graphics._canvas;if(!source||!source.width||!source.height)return "";
            var canvas=document.createElement("canvas");canvas.width=160;canvas.height=Math.max(1,Math.round(160*source.height/source.width));
            if(canvas.height>120){canvas.height=120;canvas.width=Math.max(1,Math.round(120*source.width/source.height));}
            canvas.getContext("2d").drawImage(source,0,0,canvas.width,canvas.height);
            var value=canvas.toDataURL("image/png");return value.length<=120000?value:"";
        }catch(e){return "";}
    }
    function afterLoad(){
        // Match the stock Scene_Load transition, including map-version reload.
        if($gameSystem.versionId()!==$dataSystem.versionId){
            $gamePlayer.reserveTransfer($gameMap.mapId(),$gamePlayer.x,$gamePlayer.y);
            $gamePlayer.requestMapReload();
        }
        SceneManager.goto(Scene_Map);
        $gameSystem.onAfterLoad();
    }
    function check(id,revision){
        var slot=entry(id,metadata());
        if(slot.revision!==revision)throw new Error("O slot mudou; selecione novamente.");
        if(slot.occupied&&revision==="unknown")throw new Error("Save sem identificação segura; use o menu original.");
        return slot;
    }
    async function extraOperation(action,id,revision,name){
        var old=readExtra(id),slot=extraEntry(id,old);
        if(action==="quick_save"&&id===7)action="save";
        else if(slot.revision!==revision)throw new Error("O slot mudou; selecione novamente.");
        if(action==="save"){
            if(!canSave())throw new Error("Salve no mapa, fora de eventos, batalhas e diálogos.");
            if(typeof JsonEx==="undefined"||typeof DataManager.makeSaveContents!=="function")throw new Error("Serialização do motor indisponível.");
            var thumb=thumbnail();
            $gameSystem.onBeforeSave();
            var contents=JsonEx.stringify(DataManager.makeSaveContents()),time=Date.now();
            var value={contents:contents,revision:String(time)+"-"+Math.random().toString(36).slice(2),time:time,name:id===7?"":slot.name,thumb:thumb};
            bridge.slotWrite(id,JSON.stringify(value));
            preview(id,thumb);
        }else if(action==="load"){
            if(!old||!canLoad())throw new Error("Carregue no mapa sem eventos ou no menu inicial.");
            if(typeof JsonEx==="undefined"||typeof DataManager.createGameObjects!=="function"||typeof DataManager.extractSaveContents!=="function")throw new Error("Carregamento do motor indisponível.");
            var contents=JsonEx.parse(old.contents);
            if(!contents||!contents.system||!contents.party||!contents.map||!contents.player)throw new Error("Conteúdo do save inválido.");
            DataManager.createGameObjects();
            DataManager.extractSaveContents(contents);
            if(typeof DataManager.correctDataErrors==="function")DataManager.correctDataErrors();
            afterLoad();
        }else if(action==="rename"){
            if(id===7||!old)throw new Error("Este slot não pode ser renomeado.");
            old.name=String(name||"").slice(0,48);bridge.slotWrite(id,JSON.stringify(old));
        }else if(action==="delete"){
            if(!old||!canLoad())throw new Error("Exclua no mapa sem eventos ou no menu inicial.");
            bridge.slotRemove(id);
        }else throw new Error("Operação desconhecida.");
        return list();
    }
    async function operation(action,id,revision,name){
        if(action==="list")return list();
        if(!Number.isInteger(id)||id<1||id>7)throw new Error("Slot inválido.");
        if(id>=6)return extraOperation(action,id,revision,name);
        var slot=check(id,revision),meta=metadata();
        if(action==="save"){
            if(!canSave())throw new Error("Salve no mapa, fora de eventos, batalhas e diálogos.");
            var thumb=thumbnail();
            $gameSystem.onBeforeSave();
            var saved=await Promise.resolve(DataManager.saveGame(id));
            if(saved===false)throw new Error("O motor recusou o salvamento.");
            var updated=entry(id,{});
            if(!updated.occupied||updated.revision==="unknown")throw new Error("Não foi possível verificar o novo save.");
            meta[id]={revision:updated.revision,name:slot.name,thumb:thumb};
            try{store(meta);}catch(e){console.log("Forja: save concluído; miniatura indisponível");}
            preview(id,thumb);
        }else if(action==="load"){
            if(!slot.occupied||!canLoad())throw new Error("Carregue no mapa sem eventos ou no menu inicial.");
            var loaded=await Promise.resolve(DataManager.loadGame(id));
            if(loaded===false)throw new Error("O motor recusou o carregamento.");
            afterLoad();
        }else if(action==="rename"){
            if(!slot.occupied)throw new Error("Slot vazio.");
            meta[id]={revision:slot.revision,name:String(name||"").slice(0,48),thumb:slot.thumb};
            store(meta);
        }else if(action==="delete"){
            // Stock MV/MZ use different storage identifiers and global info.
            // Do not delete during a save/load or an active event.
            if(!slot.occupied||!canLoad())throw new Error("Exclua no mapa sem eventos ou no menu inicial.");
            if(mz){
                await Promise.resolve(StorageManager.remove("file"+id));
                DataManager._globalInfo[id]=null;
                await Promise.resolve(DataManager.saveGlobalInfo());
            }else{
                StorageManager.remove(id);
                if(typeof StorageManager.cleanBackup==="function")StorageManager.cleanBackup(id);
                var global=DataManager.loadGlobalInfo();global[id]=null;
                DataManager.saveGlobalInfo(global);
            }
            delete meta[id];try{store(meta);}catch(e){}
            preview(id,"");
        }else throw new Error("Operação desconhecida.");
        return list();
    }
    window.ForjaNativeSlots={
        start:function(action,id,revision,name){
            if(busy)return false;
            busy=true;result=null;
            Promise.resolve().then(function(){return operation(action,id,revision,name);}).then(
                function(slots){result={ok:true,slots:slots};busy=false;},
                function(error){result={ok:false,error:String(error&&error.message||error)};busy=false;}
            );
            return true;
        },
        poll:function(){if(!result)return null;var value=result;result=null;return value;}
    };
})();

/* MV/MZ stock cutscenes are inline game elements, not a separate player. */
;(function(){
    "use strict";
    if(typeof document==="undefined"||typeof MutationObserver==="undefined")return;
    function inlineVideo(){
        var video=document.getElementById("GameVideo")||document.getElementById("gameVideo");
        if(!video||String(video.tagName).toUpperCase()!=="VIDEO")return;
        if(!video.hasAttribute("playsinline"))video.setAttribute("playsinline","");
        if(!video.hasAttribute("webkit-playsinline"))video.setAttribute("webkit-playsinline","");
        if(video.controls)video.controls=false;
        if(video.hasAttribute("controls"))video.removeAttribute("controls");
        // The reflected playsinline attribute above already sets playsInline.
    }
    // Set the attributes both when the engine creates its video element and
    // before it begins playback. Leave plugin-specific media elements alone.
    var observer=new MutationObserver(inlineVideo);
    // Do not observe attributes written by this callback.
    if(document.documentElement)observer.observe(document.documentElement,{childList:true,subtree:true,attributes:true,attributeFilter:["id"]});
    document.addEventListener("DOMContentLoaded",inlineVideo,{once:true});
    document.addEventListener("loadstart",inlineVideo,true);
    document.addEventListener("play",inlineVideo,true);
    inlineVideo();
})();


/* Keep the original engine in charge of playback and error handling.
 * The local diagnostic distinguishes repeated media starts from buffering
 * and records a caught JS stack without swallowing or changing the error.
 */
;(function(){
    "use strict";
    if(typeof window==="undefined"||typeof document==="undefined")return;
    function report(message){try{console.log("FORJA_DIAG "+String(message).slice(0,3500));}catch(e){}}
    function videoEvent(e){
        var v=e.target;if(!v||String(v.tagName).toUpperCase()!=="VIDEO")return;
        var src=String(v.currentSrc||v.src||"").split("?")[0].split("/").pop();
        report("video "+e.type+" "+src+" time="+Number(v.currentTime||0).toFixed(2)+" loop="+!!v.loop+" ready="+v.readyState+(v.error?" mediaError="+v.error.code:""));
    }
    ["loadstart","playing","ended","error","waiting","seeking"].forEach(function(event){
        document.addEventListener(event,videoEvent,true);
    });
    window.addEventListener("error",function(e){if(e.error||e.message)report("JS "+(e.error&&e.error.stack||e.message));});
    window.addEventListener("unhandledrejection",function(e){report("promise "+(e.reason&&e.reason.stack||e.reason));});
    if(typeof SceneManager!=="undefined"&&typeof SceneManager.catchException==="function"){
        var original=SceneManager.catchException;
        SceneManager.catchException=function(error){report("engine "+(error&&error.stack||error));return original.apply(this,arguments);};
    }
})();


/* Independently implemented Node-style subset, before core/plugin scripts.
 * Installed immediately after the original core, before managers/plugins.
 * Not a full Node runtime. The game root is a virtual path; originals are read-only. */
;(function(global){
    "use strict";
    if(global.ForjaDesktop||!global.ForjaFiles)return;
    // Stock detection treats any require/process as a complete desktop runtime.
    // Keep the original browser storage/input branches until full NW support exists.
    if(global.Utils&&typeof global.Utils.isNwjs==="function")global.Utils.isNwjs=function(){return false;};
    var bridge=global.ForjaFiles,root="/game",userRoot="/userdata";
    function normalize(p){
        p=String(p).replace(/\\/g,"/");var absolute=p.charAt(0)==="/",parts=[];
        p.split("/").forEach(function(x){
            if(!x||x===".")return;
            if(x===".."){if(parts.length&&parts[parts.length-1]!=="..")parts.pop();else if(!absolute)parts.push(x);}
            else parts.push(x);
        });
        var out=(absolute?"/":"")+parts.join("/")||".";
        return p.endsWith("/")&&!out.endsWith("/")?out+"/":out;
    }
    var path={
        sep:"/",delimiter:":",
        normalize:normalize,
        isAbsolute:function(p){return String(p).charAt(0)==="/";},
        join:function(){return normalize(Array.prototype.slice.call(arguments).filter(function(x){return x!=="";}).join("/"));},
        resolve:function(){var p=root;for(var i=0;i<arguments.length;i++){var x=String(arguments[i]);p=x.charAt(0)==="/"?x:p+"/"+x;}return normalize(p);},
        dirname:function(p){p=normalize(p).replace(/\/$/,"")||"/";var i=p.lastIndexOf("/");return i<0?".":i===0?"/":p.slice(0,i);},
        basename:function(p,ext){p=normalize(p).replace(/\/$/,"");p=p.slice(p.lastIndexOf("/")+1);return ext&&p.endsWith(ext)?p.slice(0,-ext.length):p;},
        extname:function(p){var b=path.basename(p),i=b.lastIndexOf(".");return i>0&&b!==".."?b.slice(i):"";},
        relative:function(a,b){var x=path.resolve(a).split("/"),y=path.resolve(b).split("/");while(x.length&&y.length&&x[0]===y[0]){x.shift();y.shift();}return x.map(function(){return "..";}).concat(y).join("/");}
    };
    path.posix=path;
    function virtual(p){
        // Normalize virtual relative paths, then enforce the game root.
        p=String(p).replace(/\\/g,"/");
        var n=path.resolve(p).replace(/\/$/,"");
        if(n!==root&&n.indexOf(root+"/")!==0&&n!==userRoot&&n.indexOf(userRoot+"/")!==0)throw Error("EACCES: virtual game root");
        return n;
    }
    function result(raw){var o=JSON.parse(String(raw));if(!o.ok)throw Error(o.error||"EIO");return o.value;}
    function bytesFromBase64(s){var raw=global.atob(s),a=new Uint8Array(raw.length);for(var i=0;i<a.length;i++)a[i]=raw.charCodeAt(i);return a;}
    function base64(a){var s="";for(var i=0;i<a.length;i+=8192)s+=String.fromCharCode.apply(null,a.subarray(i,i+8192));return global.btoa(s);}
    function encode(s,encoding){
        encoding=String(encoding||"utf8").toLowerCase();
        if(encoding==="base64")return bytesFromBase64(s);
        if(encoding==="hex"){if(!/^(?:[0-9a-f]{2})*$/i.test(s))throw Error("Invalid hex");var a=new Uint8Array(s.length/2);for(var i=0;i<a.length;i++)a[i]=parseInt(s.substr(i*2,2),16);return a;}
        if(encoding==="utf8"||encoding==="utf-8")return new TextEncoder().encode(s);
        if(encoding==="binary"||encoding==="latin1")return Uint8Array.from(s.split("").map(function(c){return c.charCodeAt(0)&255;}));
        throw Error("Unsupported Buffer encoding "+encoding);
    }
    function decorate(a){Object.setPrototypeOf(a,Buffer.prototype);return a;}
    function Buffer(value,encoding){return typeof value==="number"?Buffer.alloc(value):Buffer.from(value,encoding);}
    Buffer.prototype=Object.create(Uint8Array.prototype);
    Buffer.prototype.constructor=Buffer;
    Object.defineProperty(Buffer,Symbol.species,{value:Uint8Array});
    Buffer.prototype.toString=function(enc,start,end){
        var a=this.subarray(start||0,end===undefined?this.length:end),e=String(enc||"utf8").toLowerCase();
        if(e==="base64")return base64(a);
        if(e==="hex")return Array.prototype.map.call(a,function(n){return ("0"+n.toString(16)).slice(-2);}).join("");
        if(e==="latin1"||e==="binary")return Array.prototype.map.call(a,function(n){return String.fromCharCode(n);}).join("");
        if(e==="utf8"||e==="utf-8")return new TextDecoder("utf-8").decode(a);
        throw Error("Unsupported Buffer encoding "+e);
    };
    Buffer.prototype.slice=function(a,b){return decorate(Uint8Array.prototype.subarray.call(this,a,b));};
    Buffer.from=function(v,e){return decorate(typeof v==="string"?encode(v,e):new Uint8Array(v));};
    Buffer.alloc=function(n){if(!Number.isInteger(n)||n<0||n>16777216)throw Error("Invalid buffer size");return decorate(new Uint8Array(n));};
    Buffer.isBuffer=function(v){return v instanceof Buffer;};
    Buffer.byteLength=function(s,e){return encode(String(s),e).length;};
    Buffer.concat=function(arr){var n=arr.reduce(function(t,b){return t+b.length;},0),a=Buffer.alloc(n),i=0;arr.forEach(function(b){a.set(b,i);i+=b.length;});return a;};
    var fs={
        existsSync:function(p){try{return result(bridge.stat(virtual(p)))!==null;}catch(e){return false;}},
        readdirSync:function(p){return result(bridge.list(virtual(p)));},
        statSync:function(p){var s=result(bridge.stat(virtual(p)));if(s===null)throw Error("ENOENT: "+p);return {size:s[1],mtimeMs:s[2],mtime:new Date(s[2]),isDirectory:function(){return s[0]===1;},isFile:function(){return s[0]===0;},isSymbolicLink:function(){return false;}};},
        readFileSync:function(p,options){var a=decorate(bytesFromBase64(result(bridge.read(virtual(p))))),enc=typeof options==="string"?options:options&&options.encoding;return enc?a.toString(enc):a;}
    };
    fs.lstatSync=fs.statSync;
    function writable(p){
        var n=virtual(p);
        if(n!==userRoot&&n.indexOf(userRoot+"/")!==0)throw Error("EROFS: game files are read-only");
        return n;
    }
    function write(p,v,o,append){
        var enc=typeof o==="string"?o:o&&o.encoding;
        if(o&&typeof o==="object"&&o.flag&&o.flag!=="w"&&o.flag!=="a")throw Error("Unsupported write flag");
        var bytes=typeof v==="string"?encode(v,enc):Buffer.from(v);
        if(bytes.length>4194304)throw Error("Plugin data limit");
        result(bridge.write(writable(p),base64(bytes),append||!!(o&&o.flag==="a")));
    }
    fs.writeFileSync=function(p,v,o){write(p,v,o,false);};
    fs.appendFileSync=function(p,v,o){write(p,v,o,true);};
    fs.mkdirSync=function(p,o){result(bridge.mkdir(writable(p),!!(o&&o.recursive)));};
    fs.unlinkSync=function(p){result(bridge.remove(writable(p),false));};
    fs.rmdirSync=function(p){result(bridge.remove(writable(p),true));};
    fs.copyFileSync=function(a,b){fs.writeFileSync(b,fs.readFileSync(a));};
    fs.renameSync=function(){throw Error("Forja: renameSync ainda não implementado");};
    ["readFile","readdir","stat"].forEach(function(n){fs[n]=function(p,opt,cb){if(typeof opt==="function"){cb=opt;opt=undefined;}if(typeof cb!=="function")throw Error("Callback required");Promise.resolve().then(function(){try{var value=fs[n+"Sync"](p,opt);}catch(e){cb(e);return;}cb(null,value);});};});
    fs.promises={readFile:function(p,o){return Promise.resolve().then(function(){return fs.readFileSync(p,o);});},readdir:function(p){return Promise.resolve().then(function(){return fs.readdirSync(p);});},stat:function(p){return Promise.resolve().then(function(){return fs.statSync(p);});}};
    var process={platform:"android",versions:{},env:{},argv:[root+"/index.html"],mainModule:{filename:root+"/index.html"},cwd:function(){return root;},nextTick:function(fn){var args=Array.prototype.slice.call(arguments,1);Promise.resolve().then(function(){fn.apply(null,args);});}};
    function EventEmitter(){this._events=Object.create(null);}
    EventEmitter.prototype.on=function(n,f){if(typeof f!=="function")throw TypeError("Listener required");(this._events[n]||(this._events[n]=[])).push(f);return this;};
    EventEmitter.prototype.addListener=EventEmitter.prototype.on;
    EventEmitter.prototype.removeListener=function(n,f){var a=this._events[n];if(a){var i=a.lastIndexOf(f);if(i>=0)a.splice(i,1);}return this;};
    EventEmitter.prototype.off=EventEmitter.prototype.removeListener;
    EventEmitter.prototype.removeAllListeners=function(n){if(n===undefined)this._events=Object.create(null);else delete this._events[n];return this;};
    EventEmitter.prototype.listeners=function(n){return (this._events[n]||[]).slice();};
    EventEmitter.prototype.once=function(n,f){var self=this;function once(){self.removeListener(n,once);return f.apply(self,arguments);}return this.on(n,once);};
    EventEmitter.prototype.emit=function(n){var args=Array.prototype.slice.call(arguments,1),list=this.listeners(n),self=this;list.forEach(function(f){f.apply(self,args);});return list.length>0;};
    EventEmitter.EventEmitter=EventEmitter;
    var win=new EventEmitter();
    function action(n){if(!bridge.windowAction(n))throw Error("Forja: window action unavailable: "+n);}
    win.focus=function(){action("focus");};
    win.close=function(force){if(!force&&win.emit("close"))return;action("close");};
    Object.defineProperties(win,{
        title:{get:function(){return global.document?global.document.title:"";},set:function(v){if(global.document)global.document.title=String(v);}},
        width:{get:function(){return global.innerWidth||0;}},
        height:{get:function(){return global.innerHeight||0;}},
        isFullscreen:{get:function(){return !!(global.document&&global.document.fullscreenElement);}}
    });
    win.enterFullscreen=function(){var el=global.document&&global.document.documentElement;if(!el||!el.requestFullscreen)throw Error("Fullscreen unavailable");return el.requestFullscreen();};
    win.leaveFullscreen=function(){if(!global.document||!global.document.exitFullscreen)throw Error("Fullscreen unavailable");return global.document.exitFullscreen();};
    win.toggleFullscreen=function(){return win.isFullscreen?win.leaveFullscreen():win.enterFullscreen();};
    win.window=global;
    ["resizeTo","moveTo","maximize","minimize","restore","setAlwaysOnTop","showDevTools","setMinimumSize","setMaximumSize","setResizable"].forEach(function(n){win[n]=function(){throw Error("Forja: operação de janela PC não suportada: "+n);};});
    if(typeof global.addEventListener==="function")["resize","focus","blur"].forEach(function(n){global.addEventListener(n,function(){win.emit(n);});});
    var nw={
        Window:{get:function(){return win;},open:function(){throw Error("Forja: múltiplas janelas não suportadas");}},
        App:{dataPath:userRoot,startPath:root,argv:[],quit:function(){action("close");},get manifest(){try{return JSON.parse(fs.readFileSync(root+"/package.json","utf8"));}catch(e){return {};}}},
        Shell:{openExternal:function(){throw Error("Forja: acesso externo bloqueado");},openItem:function(){throw Error("Forja: acesso externo bloqueado");}}
    };
    var modules={fs:fs,path:path,process:process,buffer:{Buffer:Buffer},events:EventEmitter,"nw.gui":nw,nw:nw,os:{platform:function(){return "android";},homedir:function(){return userRoot;},tmpdir:function(){return userRoot;},EOL:"\n"}};
    var cache=Object.create(null);
    function locate(p,depth){
        if(depth>8)throw Error("Module directory nesting exceeds limit");
        p=virtual(p);
        for(var candidate of [p,p+".js",p+".json"]){
            if(fs.existsSync(candidate)&&fs.statSync(candidate).isFile())return candidate;
        }
        if(fs.existsSync(p+"/package.json")){
            var meta=JSON.parse(fs.readFileSync(p+"/package.json","utf8"));
            if(typeof meta.main==="string"&&meta.main&&meta.main!=="."){
                var main=locate(path.join(p,meta.main),depth+1);if(main)return main;
            }
        }
        for(var index of [p+"/index.js",p+"/index.json"])if(fs.existsSync(index)&&fs.statSync(index).isFile())return index;
        return null;
    }
    function load(name,parent){
        name=String(name).replace(/^node:/,"");
        if(Object.prototype.hasOwnProperty.call(modules,name))return modules[name];
        var filename;
        if(name.startsWith("./")||name.startsWith("../")||name.startsWith("/"))
            filename=locate(path.resolve(path.dirname(parent),name),0);
        else if(/^(?:@[A-Za-z0-9_.-]+\/)?[A-Za-z0-9_.-]+(?:\/[A-Za-z0-9_.-]+)*$/.test(name))
            filename=locate(root+"/node_modules/"+name,0);
        if(!filename)throw Error("Forja: módulo Node/NW não implementado ou ausente: "+name);
        if(Object.prototype.hasOwnProperty.call(cache,filename))return cache[filename].exports;
        if(Object.keys(cache).length>=512)throw Error("Forja: module cache limit");
        var module={id:filename,filename:filename,exports:{},loaded:false};
        cache[filename]=module;
        try{
            var text=fs.readFileSync(filename,"utf8");
            if(filename.endsWith(".json"))module.exports=JSON.parse(text);
            else{
                if(!filename.endsWith(".js"))throw Error("Forja: apenas módulos JS/JSON");
                var localRequire=function(n){return load(n,filename);};
                // Game-local CommonJS code has the same sandbox as any game script.
                new Function("exports","require","module","__filename","__dirname",text).call(module.exports,module.exports,localRequire,module,filename,path.dirname(filename));
            }
            module.loaded=true;return module.exports;
        }catch(e){delete cache[filename];throw e;}
    }
    function require(name){return load(name,process.mainModule.filename);}
    require.cache=cache;
    // Advertise the supported subset, never claim a fake NW.js version.
    global.ForjaDesktop={root:root,require:require,process:process};
    if(typeof global.require==="undefined")global.require=require;
    if(typeof global.process==="undefined")global.process=process;
    if(typeof global.Buffer==="undefined")global.Buffer=Buffer;
    if(typeof global.nw==="undefined")global.nw=nw;
})(window);

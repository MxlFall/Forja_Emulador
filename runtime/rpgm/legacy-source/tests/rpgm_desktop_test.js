const vm=require("vm"),fs=require("fs"),assert=require("assert");
const code=fs.readFileSync("app/src/main/assets/forja-desktop.js","utf8");
const data={
 "/game/data/test.json":"{\"name\":\"Olá\"}",
 "/game/js/a.js":"module.exports=require('./b.json').n+1;",
 "/game/js/b.json":"{\"n\":41}",
 "/game/node_modules/example/package.json":"{\"main\":\"main.js\"}",
 "/game/node_modules/example/main.js":"module.exports=7;"
};
const dirs=new Set(["/game","/game/data","/game/js","/game/node_modules","/game/node_modules/example"]);
const ok=value=>JSON.stringify({ok:true,value});
const bad=()=>JSON.stringify({ok:false,error:"denied"});
const bridge={stat:p=>ok(dirs.has(p)?[1,0,0]:p in data?[0,Buffer.byteLength(data[p]),0]:null),
 list:p=>dirs.has(p)?ok(Object.keys(data).filter(k=>k.startsWith(p+"/")&&!k.slice(p.length+1).includes("/")).map(k=>k.slice(p.length+1))):bad(),
 read:p=>p in data?ok(Buffer.from(data[p]).toString("base64")):bad()};
const actions=[];bridge.windowAction=n=>{actions.push(n);return true;};
const window={ForjaFiles:bridge,Utils:{isNwjs:()=>true},atob,btoa,document:{title:"Test"},innerWidth:800,innerHeight:600};
vm.runInNewContext(code,{window,TextEncoder,TextDecoder,Uint8Array,Symbol,Promise,Date,console});
const req=window.require,p=req("path"),f=req("fs"),B=req("buffer").Buffer;
assert.equal(window.Utils.isNwjs(),false);
assert.equal(p.join(p.dirname(window.process.mainModule.filename),"audio/"),"/game/audio/");
assert.equal(p.join("/game","img","pictures"),"/game/img/pictures");
assert.equal(p.relative("/game/img","/game/audio"),"../audio");
assert.equal(f.readFileSync("data/test.json","utf8"),'{"name":"Olá"}');
assert.equal(f.statSync("/game/js").isDirectory(),true);
assert.equal(f.existsSync("/etc/passwd"),false);
assert.throws(()=>f.readFileSync("/game/../outside"));
assert.throws(()=>f.writeFileSync("/game/data/test.json","x"),/EROFS/);
assert.throws(()=>req("child_process"),/não implementado/);
assert.equal(req("./js/a.js"),42);assert.equal(req("example"),7);
assert.equal(B.from("Olá").toString(),"Olá");
assert.equal(B.from("abcd").slice(1,3).toString(),"bc");
assert.equal(B.from("abcd").toString("utf8",1,3),"bc");
assert.equal(B.concat([B.from("a"),B.from("b")]).toString(),"ab");
const nw=req("nw.gui"),win=nw.Window.get();assert.equal(nw,window.nw);assert.equal(nw.App.dataPath,"/userdata");
win.title="New title";assert.equal(window.document.title,"New title");assert.equal(win.width,800);
let events=0;win.once("close",()=>events++);win.close();assert.equal(events,1);win.close();win.focus();assert.deepStrictEqual(actions,["close","focus"]);
assert.throws(()=>nw.Shell.openExternal("https://example.com"),/bloqueado/);
assert.throws(()=>win.resizeTo(10,10),/não suportada/);
const writes=[];bridge.write=(p,b,a)=>{writes.push([p,Buffer.from(b,"base64").toString(),a]);return ok(true);};
bridge.mkdir=(p,a)=>ok(true);bridge.remove=(p,d)=>ok(true);
f.mkdirSync("/userdata/settings",{recursive:true});f.writeFileSync("/userdata/settings/a.txt","Olá");f.appendFileSync("/userdata/settings/a.txt","!");
assert.deepStrictEqual(writes,[["/userdata/settings/a.txt","Olá",false],["/userdata/settings/a.txt","!",true]]);
assert.throws(()=>f.writeFileSync("/userdata/../game/a","x"),/EROFS/);
assert.throws(()=>f.unlinkSync("/game/data/test.json"),/EROFS/);
(async()=>{assert.equal(await f.promises.readFile("/game/js/b.json","utf8"),'{"n":41}');console.log("Desktop compatibility: paths, buffers, read-only FS, CommonJS and browser mode passed.");})().catch(e=>{console.error(e);process.exit(1)});

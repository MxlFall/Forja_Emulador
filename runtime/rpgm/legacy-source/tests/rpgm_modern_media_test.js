const vm=require("vm"),fs=require("fs"),assert=require("assert");
const code=fs.readFileSync("app/src/main/assets/forja-modern-media.js","utf8");
const base="https://game.forja.invalid/",mp4=base+"movies/Opening_ptbr.mp4",webm=base+"movies/Opening_ptbr.webm";
function fixture(allowNative=true,alternate=true){
 let events={},loads=[],native=[],stops=[],failures=[],ended=[],timer,now=0,hidden=false;
 const video={error:null,currentSrc:"",src:"",volume:.4,muted:false,currentTime:0,readyState:4,paused:false,ended:false,pause(){this.paused=true},removeAttribute(){this.src="";this.currentSrc=""},load(){},dispatchEvent(e){ended.push(e);if(e.type==="ended"&&this.onended)this.onended()}};
 const Graphics={_video:video,_videoLoading:false,finished:0,playVideo(s){this._playVideo(s)},_playVideo(s){loads.push(s);video.currentSrc=new URL(s,base).href;video.paused=false},isVideoPlaying(){return false},_onVideoEnd(){this.finished++},_updateVisibility(){}};
 const document={baseURI:base,get hidden(){return hidden},addEventListener(n,f){events[n]=f}};
 const ForjaResources={alternate(s){return alternate?(s===mp4?webm:s===webm?mp4:""):""},nativePlay(s,t,v){native.push([s,t,v]);return allowNative},nativeStop(t){stops.push(t)},videoFailure(id,name){failures.push([id,name])}};
 const window={};class E{constructor(type,init){this.type=type;this.detail=init&&init.detail}}
 vm.runInNewContext(code,{Graphics,document,ForjaResources,window,URL,console,CustomEvent:E,Date:{now:()=>now},setInterval:f=>{timer=f;return 1},clearInterval:()=>{timer=null}});
 return {Graphics,video,window,loads,native,stops,failures,ended,error(code){video.error={code};events.error({target:video,stopImmediatePropagation(){}})},tick(n){for(let i=0;i<n;i++){now+=1000;if(timer)timer()}},hide(v){hidden=v}};
}
let f=fixture();
f.Graphics.playVideo(webm);assert.equal(f.native[0][0],mp4);assert.equal(f.loads.length,0);assert.equal(f.Graphics.isVideoPlaying(),true);
f.window.ForjaNativeVideoResult("999",true,46000,46000);assert.equal(f.ended.length,0);
f.window.ForjaNativeVideoResult(f.native[0][1],true,46000,46000);assert.equal(f.ended[0].type,"ended");assert.equal(f.Graphics.finished,1);assert.equal(f.Graphics.isVideoPlaying(),false);
f=fixture(false);f.Graphics.playVideo(webm);assert.deepStrictEqual(f.loads,[webm]);f.error(2);assert.deepStrictEqual(f.loads,[webm,mp4]);f.error(3);assert.equal(f.failures.length,1);f.Graphics._playVideo(webm);assert.equal(f.loads.length,2);assert.equal(f.ended.length,0);f.window.ForjaVideoDecision(f.failures[0][0],"skip");assert.equal(f.Graphics.finished,1);assert.equal(f.ended.length,0);
f=fixture(false,false);f.Graphics.playVideo(webm);f.hide(true);f.tick(20);assert.equal(f.failures.length,0);f.hide(false);f.tick(12);assert.equal(f.failures.length,1);f.window.ForjaVideoDecision(f.failures[0][0],"retry");assert.equal(f.loads.length,2);
f=fixture();f.Graphics.playVideo(mp4);let t=f.native[0][1];f.Graphics.playVideo(mp4);assert.deepStrictEqual(f.stops,[t]);f.window.ForjaNativeVideoResult(t,true,46000,46000);assert.equal(f.ended.length,0);f.window.ForjaNativeVideoResult(f.native[1][1],false,0,0);assert.equal(f.loads[0],mp4);
console.log("MV video: native direct, error 2, bounded attempts, watchdog, explicit retry/skip, stale callbacks passed.");

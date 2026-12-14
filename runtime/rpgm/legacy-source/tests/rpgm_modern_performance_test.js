const vm=require("vm"),fs=require("fs"),assert=require("assert");
const source=fs.readFileSync("app/src/main/assets/forja-modern-performance.js","utf8");
function test(kind,limit){
 let now=0,draws=0,updates=0,offscreen=0;
 const stage={},texture={},other={};
 const renderer={render(s,t){if(t||s!==stage)offscreen++;else draws++;}};
 const g={initialize(){if(kind==="MZ")this._app={renderer,stage};else this._renderer=renderer;},render(s){renderer.render(s);}};
 const window={Graphics:g,__forjaRenderLimit:limit};
 vm.runInNewContext(source,{window,performance:{now:()=>now}});
 g.initialize();
 for(let i=0;i<120;i++){now=i*1000/60;updates++;if(kind==="MZ")renderer.render(stage);else g.render(stage);}
 assert.equal(updates,120);
 assert.equal(draws,limit===0?120:limit===20?40:limit===30?60:limit===60?120:draws);
 const old=offscreen;renderer.render(stage,texture);renderer.render(other);assert.equal(offscreen,old+2);
 return draws;
}
for(const kind of ["MV","MZ"]){for(const rate of [0,20,30,60])test(kind,rate);const middle=test(kind,45);assert(middle>=88&&middle<=92);}
vm.runInNewContext(source,{window:{__forjaRenderLimit:20},performance:{now:()=>0}});
console.log("MV/MZ presentation limits, untouched update count, offscreen rendering and fallback passed.");

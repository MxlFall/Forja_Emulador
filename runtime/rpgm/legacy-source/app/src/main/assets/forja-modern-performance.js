
; (function(){
    "use strict";
    var fps=window.__forjaRenderLimit;
    if(typeof fps!=="number"||fps<15||fps>60||!window.Graphics)return;
    var g=window.Graphics, original=g.initialize, period=1000/fps;
    if(typeof original!=="function")return;
    // Keep the engine's update clock, requestAnimationFrame, video and audio untouched.
    // Filter only the main stage draw; offscreen render textures and other stages pass through.
    function install(){
        var app=g._app, renderer=app&&app.renderer||g._renderer;
        if(!renderer||typeof renderer.render!=="function"||renderer.__forjaRenderLimited)return;
        var draw=renderer.render, activeStage=null, last=-Infinity;
        if(!app){
            if(typeof g.render!=="function")return;
            var render=g.render;
            g.render=function(stage){
                var previous=activeStage;activeStage=stage;
                try{return render.apply(this,arguments);}finally{activeStage=previous;}
            };
        }
        renderer.render=function(stage){
            var main=app?app.stage:activeStage;
            if(!main||stage!==main||arguments.length>1&&arguments[1]!=null)return draw.apply(this,arguments);
            var now=performance.now(), elapsed=now-last;
            if(elapsed>=0&&elapsed<period-1.0)return;
            last=(!isFinite(last)||elapsed<0||elapsed>period*4)?now:last+period*Math.max(1,Math.floor((elapsed+1.0)/period));
            return draw.apply(this,arguments);
        };
        renderer.__forjaRenderLimited=true;
        if(window.console)console.log("FORJA_DIAG Limite gráfico ativo: "+fps+" FPS");
    }
    g.initialize=function(){
        var result=original.apply(this,arguments);
        try{install();}catch(e){if(window.console)console.log("FORJA_DIAG Limite gráfico indisponível");}
        return result;
    };
})();

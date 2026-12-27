import assert from 'node:assert/strict';
import vm from 'node:vm';
import fs from 'node:fs';
const source=fs.readFileSync('runtime/rpgm/continue.js','utf8');
for(const engine of ['MV','MZ']){
  const data=new Map([['forja-quick','original'],['file1','original']]);
  let loaded=0,alerts=0,blocked=false,denyRemove=false,now=200000;
  function launch(){
    class Scene_Map {}
    class Scene_Title {}
    const env={document:{addEventListener(){}},Scene_Map,Scene_Title,
      SceneManager:{_scene:new Scene_Map(),isSceneChanging:()=>false,goto(t){this._scene=new t()}},
      Utils:{RPGMAKER_NAME:engine,RPGMAKER_VERSION:'1.0'},$dataSystem:{versionId:1},
      alert(){alerts++},setInterval(callback){env.tick=callback},JsonEx:JSON,Date:{now:()=>now},
      $gamePlayer:{isTransferring:()=>false},$gameMessage:{isBusy:()=>false},
      $gameMap:{isEventRunning:()=>blocked},$gameParty:{inBattle:()=>false},
      $gameSystem:{isSaveEnabled:()=>true,onBeforeSave(){},onAfterLoad(){}},
      DataManager:{createGameObjects(){},makeSaveContents:()=>({system:{},map:{},player:{x:54}}),extractSaveContents(v){loaded=v.player.x}},
      ForjaSaves:{identity106:()=>'sha',write:(k,v)=>data.set(k,v),remove:k=>{if(denyRemove)throw Error("denied");data.delete(k)},read:k=>JSON.stringify([data.get(k)])}
    };
    env.window=env;
    vm.runInNewContext(source,env);
    return env;
  }
  const a=launch();assert.equal(a.ForjaContinueReady130(),false);blocked=true;a.tick();assert.equal(a.ForjaContinueReady130(),true);assert.equal(data.size,2);
  blocked=false;a.tick();assert.equal(data.size,3);
  const b=launch();assert.equal(b.ForjaContinueReady130(),false);b.SceneManager._scene=new b.Scene_Title();b.tick();assert.equal(b.ForjaContinueReady130(),true);assert.equal(loaded,54);
  const previous=data.get('forja-continue-v1');
  denyRemove=true;assert.equal(b.ForjaContinue106(true),false);assert.equal(data.get('forja-continue-v1'),previous);
  now+=130000;b.DataManager.makeSaveContents=()=>({system:{},map:{},player:{x:99}});b.tick();
  assert.equal(JSON.parse(JSON.parse(data.get('forja-continue-v1')).contents).player.x,99,'failed restart keeps checkpointing');
  denyRemove=false;assert.equal(b.ForjaContinue106(true),true);b.tick();assert.equal(data.size,2);
  data.set('forja-continue-v1','broken');
  const beforeAlerts=alerts;const c=launch();c.tick();c.tick();assert.equal(alerts,beforeAlerts+1);
  assert.equal(data.get('forja-quick'),'original');assert.equal(data.get('file1'),'original');
  console.log('PASS '+engine+' safe map, continue, restart, corrupt checkpoint, manual saves');
}

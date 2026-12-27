import fs from 'node:fs';
import vm from 'node:vm';
import assert from 'node:assert/strict';
const source=fs.readFileSync('app/src/main/assets/forja-start.js','utf8');
new vm.Script(source);
const start=source.indexOf('// BEGIN RPG Maker Android bridge');
const end=source.indexOf('// END RPG Maker Android bridge',start);
const init=source.lastIndexOf('loadAssets29();\ninitCovers38();\nrender();');
assert.ok(start>0&&end>start&&init>end,'RPG bridge must install before launcher initialization');
assert.ok(source.trimEnd().endsWith('})();'),'No RPG code may escape launcher closure');
const payloadStart=source.indexOf('function vnPayload102(');
const payloadEnd=source.indexOf('// END RPG Maker native launch request',payloadStart);
assert.ok(payloadStart>0&&payloadEnd>payloadStart);
const calls=[];
const ctx=vm.createContext({calls,window:{ForjaFolders:{
  rpgRuntimeAvailable113:()=>true,
  launchRpg113:(json,request)=>calls.push(['launch',JSON.parse(json),request]),
  cancelRpg113:request=>calls.push(['cancel',request])
}}});
const setup=String.raw`
const uri='content://com.android.externalstorage.documents/tree/primary%3A.Forja/document/primary%3A.Forja%2FPC%2FRPG%20Maker%2FGame';
const game={id:'saf53:rpgm:'+uri,system:'rpgm',sourceUri53:uri,name:'Teste'};
let selected=game,modal=null;const games=[game],prefs={},mappings={},V4={configs:{},controlStyles:{},combos:{}},layouts={},F11={universal:{active:false}};
function startGame(){calls.push(['previous-start'])}
function act(a){calls.push(['previous-act',a])}
function save(){calls.push(['save'])}
function render(){calls.push(['render'])}
function toast(message){calls.push(['toast',message])}
function note10(message){return message}
function dlg10(title,html,actions){modal={type:'v4html',title,html,actions};calls.push(['dialog',title])}
`;

const projection=source.slice(source.indexOf('// BEGIN VN launcher control defaults'),source.indexOf('// END VN launcher mapping projection'));
vm.runInContext(source.slice(source.indexOf('// BEGIN persistent identity 117'),source.indexOf('// END persistent identity 117'))+setup+source.slice(payloadStart,payloadEnd)+projection+source.slice(start,end),ctx);
const run=code=>vm.runInContext(code,ctx);
run('startGame()');
let launch=calls.find(x=>x[0]==='launch');
assert.ok(launch);
assert.equal(run('modal.type'),'gameLoading');
assert.equal(calls.some(call=>call[0]==='dialog'),false);
assert.equal(launch[1].system,'rpgm');
assert.equal(launch[1].portrait,false);
assert.equal(launch[1].gameId,'saf53:rpgm:'+launch[1].uri);
assert.equal(launch[1].name,'Teste');
assert.equal(launch[1].showControls,false);
assert.equal(launch[1].performance.fps,-1);
assert.equal(launch[1].controlDefaults['keyboard.mode'],'manual');
run('startGame()');assert.equal(calls.filter(x=>x[0]==='launch').length,1);
run('window.ForjaRpgResult113("stale",{launched:true})');assert.equal(run('game.playCount'),undefined);
run('window.ForjaRpgResult113('+JSON.stringify(launch[2])+',{launched:true})');
assert.equal(run('game.playCount'),1);assert.equal(run('modal'),null);
run('selected={...game,archiveMember60:"Game/www/index.html"};startGame()');
assert.equal(calls.filter(x=>x[0]==='launch').length,1);
assert.ok(run('modal.actions').includes('nativeExtract61'));
run('selected=game;prefs["console:rpgm|Vídeo|Orientação da tela"]="Retrato";prefs["console:rpgm|Controles de PC|Modo do teclado"]="Teclado Forja automático";prefs["console:rpgm|Desempenho|Predefinição"]="Leve";prefs["console:rpgm|Aparência dos controles|Estilo de botões"]="Dourado";mappings["console:rpgm|Jogador 1|Shift"]="button 4";F11.universal={active:true,byPlayer:{"Jogador 1":{Enter:"button 2"}}};startGame()');
launch=calls.filter(x=>x[0]==='launch').at(-1);
assert.equal(launch[1].controlDefaults['controls.color'],'gold');
assert.equal(launch[1].controlDefaults['keyboard.mode'],'auto');
assert.equal(launch[1].controlDefaults['pad.v1.standard:key:102'],'dash');
assert.equal(launch[1].controlDefaults['pad.v1.standard:key:99'],'confirm');
assert.equal(launch[1].performance.fps,20);
assert.equal(launch[1].performance.classic,0);
assert.equal(launch[1].universal112,true);
assert.equal(launch[1].portrait,true);
run('act("back")');
assert.equal(calls.filter(x=>x[0]==='cancel').at(-1)[1],launch[2]);
run('window.ForjaRpgResult113('+JSON.stringify(launch[2])+',{launched:true})');assert.equal(run('game.playCount'),1);
run('selected={...game,system:"vn"};startGame()');assert.equal(calls.at(-1)[0],'previous-start');
run('selected=game;startGame()');launch=calls.filter(x=>x[0]==='launch').at(-1);
run('window.ForjaRpgResult113('+JSON.stringify(launch[2])+',{launched:false,message:"Teste de erro"})');
assert.equal(calls.at(-1)[1],'Teste de erro');assert.equal(run('game.playCount'),1);
console.log('RPG Maker bridge: native request, mappings, performance, cancellation, stale result, archive refusal, history and VN delegation passed');

{
  const handlerStart=source.indexOf('  window.ForjaRpgControlEdits107=function');
  const handlerEnd=source.indexOf('  const beforeVnStart102',handlerStart);
  assert.ok(handlerStart>0&&handlerEnd>handlerStart);
  const id='saf53:rpgm:content://game',calls=[],game={id,system:'rpgm'};
  const context={window:{},games:[game,{...game,id:'demo',demo:true}],prefs:{},V4:{configs:{},controlStyles:{}},layouts:{},save(){calls.push('save')},render(){calls.push('render')},vnReturnEdits107(...args){calls.push(args);return true}};
  vm.runInNewContext(source.slice(handlerStart,handlerEnd),context);
  context.window.ForjaRpgControlEdits107('saf53:vn:content://game',{ });
  context.window.ForjaRpgControlEdits107('demo',{ });
  context.window.ForjaRpgControlEdits107(id,null);
  assert.equal(calls.length,0);
  context.window.ForjaRpgControlEdits107(id,{'controls.color':'gold'});
  assert.equal(calls.length,3);assert.equal(calls[0][7],'rpgm');assert.equal(calls[0][0],id);
  assert.ok(calls.includes('save')&&calls.includes('render'));
  console.log('RPG Maker control-edit handler rejects stale identity and delegates only real RPG games');
}

// Both stock MV and MZ create a master gain and keep adjusting it during fades.
for (const version of ['MV','MZ']) {
  const destination={}, tap={}, listeners=new Map(), video={muted:false}, music={muted:true};
  function gain(){
    return {gain:{value:1},edges:new Set(),connect(to){this.edges.add(to)},disconnect(to){assert.ok(this.edges.delete(to))}};
  }
  const engine={_context:{destination,createGain:gain},_createMasterGainNode(){
    const node=this._masterGainNode=gain();
    node.connect(destination);node.connect(tap);node.gain.value=.35;
  }};
  const page={WebAudio:engine,Html5Audio:{_audioElement:music}};
  if(version==='MV')page.Graphics={_video:video};else page.Video={_element:video};
  const document={querySelectorAll:()=>[video],addEventListener:(k,v)=>listeners.set(k,v),removeEventListener:k=>listeners.delete(k)};
  vm.runInNewContext(fs.readFileSync('runtime/rpgm/forja-game-audio.js','utf8'),{window:page,document});
  if(version==='MV')engine._createMasterGainNode();
  assert.equal(page.ForjaGameAudio(true),true);
  if(version==='MZ')engine._createMasterGainNode();
  const node=engine._masterGainNode;
  const output=[...node.edges].find(e=>e!==tap);
  assert.ok(node.edges.has(tap)&&output.edges.has(destination));
  assert.equal(node.gain.value,.35);assert.equal(output.gain.value,0);
  assert.equal(video.muted,true);
  const late={muted:false};listeners.get('play')({target:late});
  assert.equal(late.muted,true);
  node.gain.value=.6;
  page.ForjaGameAudio(false);
  assert.equal(video.muted,false);assert.equal(late.muted,false);assert.equal(music.muted,true);
  assert.equal(output.gain.value,1);assert.equal(node.gain.value,.6);assert.equal(listeners.size,0);
  page.ForjaGameAudio(true);page.ForjaGameAudio(false);
  assert.equal(node.edges.size,2);assert.ok(node.edges.has(output));
}
console.log('MV/MZ output gain, fades, late playback and previously muted media passed');

// Incompatible plugin routing must not break the stock engine or claim mute.
{
  const destination={}, plugin={}, page={};
  const engine={_context:{destination,createGain(){return {gain:{value:1},connect(){throw Error('gate output refused')}}}},
    _createMasterGainNode(){const edges=new Set([destination,plugin]);return this._masterGainNode={edges,connect(to){edges.add(to)},disconnect(to){if(!edges.delete(to))throw Error('missing route')}};}};
  const document={querySelectorAll:()=>[],addEventListener(){},removeEventListener(){}};
  vm.runInNewContext(fs.readFileSync('runtime/rpgm/forja-game-audio.js','utf8'),{window:page,document});
  assert.equal(page.ForjaGameAudio(true),false,'no engine cannot report a successful mute');
  page.WebAudio=engine;
  engine._createMasterGainNode();
  assert.equal(page.ForjaGameAudio(true),false,'failed output gate must reject the mute');
  assert.deepEqual([...engine._masterGainNode.edges],[plugin,destination],'restore original routes without a dead gate');
  assert.doesNotThrow(()=>engine._createMasterGainNode(),'failure of optional hook must not break master creation');
  assert.ok(engine._masterGainNode.edges.has(destination)&&engine._masterGainNode.edges.has(plugin));
}
console.log('MV/MZ audio: absent engine and failed output graph do not report mute or break playback');

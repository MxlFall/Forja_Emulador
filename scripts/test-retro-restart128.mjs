import fs from 'node:fs';
import vm from 'node:vm';
import assert from 'node:assert/strict';
const source=fs.readFileSync('app/src/main/assets/forja-start.js','utf8');
new vm.Script(source);
const start=source.indexOf('// BEGIN cartridge launch');
const end=source.indexOf('// END cartridge launch',start);
assert.ok(start>0&&end>start);
const calls=[],context=vm.createContext({calls,window:{ForjaFolders:{
  n64Available106:()=>true,
  launchRetro105:(json,request)=>calls.push(['launch',JSON.parse(json),request]),
  cancelRetro105:request=>calls.push(['cancel',request])
}}});
const classic158=vm.runInNewContext(source.match(/const classic158=.*?;/)[0]+'classic158');
assert.equal(classic158.size,19);
context.classic158=classic158;
const setup=`
let selected=null,modal=null;
const systems=['nes','snes','n64','gb','gbc','gba','ps1',...classic158].map(id=>({id,name:id}));
const games=systems.map(({id:sys})=>({system:sys,sourceUri53:'content://game/'+sys,filename:'fixture.'+sys,id:'saf53:'+sys+':content://game/'+sys,name:'Fixture '+sys}));
const prefs={},layouts={},mappings={},V4={configs:{},controlStyles:{},combos:{}},F11={universal:{}};
function startGame(){calls.push(['prior-start'])}
function act(a){if(a==='dismiss'||a==='back')modal=null;calls.push(['prior-act',a])}
function vnPayload102(g){return {uri:g.sourceUri53}}
function vnControlDefaults104(){return {}}
function vnMappings105(){return {}}
function safeName21(s){return s}
function validTitle118(){return false}
function render(){}
function save(){}
function toast(s){calls.push(['toast',s])}
function show(type,fields){modal={type,...fields}}
function dlg10(title,html,actions){modal={title,html,actions}}
function note10(s){return s}
`;
vm.runInContext(setup+source.slice(start,end),context);
const run=code=>vm.runInContext(code,context);
const launches=()=>calls.filter(x=>x[0]==='launch');
function finish(){const request=launches().at(-1)[2];run('window.ForjaRetroResult105('+JSON.stringify(request)+',true,"","")')}
for(let i=0;i<7+classic158.size;i++){
  run('selected=games['+i+']');
  assert.equal(run('retroRestartAction128(selected)'),'restartRetro128');
  run('startGame()');
  assert.equal(launches().at(-1)[1].restart128,false);
  assert.equal(launches().at(-1)[1].slots,false);
  finish();
  run('act("loadSlot")');
  assert.equal(launches().at(-1)[1].restart128,false);
  assert.equal(launches().at(-1)[1].slots,true);
  finish();
  const count=launches().length;
  run('act("restartRetroYes128:"+selected.id)');
  assert.equal(launches().length,count);
  run('act("restartRetro128")');
  assert.equal(run('modal.type'),'confirm');
  const confirm=run('modal.action');
  assert.equal(launches().length,count,'Opening confirmation must not launch');
  run('act("dismiss");act('+JSON.stringify(confirm)+')');
  assert.equal(launches().length,count,'Cancelled confirmation must not launch');
  run('act("restartRetro128");selected=games['+((i+1)%(7+classic158.size))+'];act('+JSON.stringify(confirm)+')');
  assert.equal(launches().length,count,'Stale identity must not launch');
  run('selected=games['+i+'];act("restartRetro128");act(modal.action)');
  const last=launches().at(-1);
  assert.equal(launches().length,count+1);
  assert.equal(last[1].restart128,true);
  assert.equal(last[1].slots,false);
  assert.equal(last[1].gameId,run('selected.id'));
  run('act('+JSON.stringify(confirm)+')');
  assert.equal(launches().length,count+1);
  finish();
}
run('selected={system:"vn"}');
assert.equal(run('retroRestartAction128(selected)'),'restartPc130');
run('selected={system:"rpgm"}');
assert.equal(run('retroRestartAction128(selected)'),'restartPc130');
run('selected={system:"n64",demo:true}');
assert.equal(run('retroRestartAction128(selected)'),'play');
assert.equal((source.match(/item\('Reiniciar','restart','[^']*',retroRestartAction128\(selected\)\)/g)||[]).length,3);
console.log('Retro library restart/continue/slots: all 26 systems, confirmation, cancellation, stale identity and duplicate launch protection OK');

// Same library session regression suite: exercise the VN and RPGM routes in addition to retro.
await import("./test-pc-session130.mjs");

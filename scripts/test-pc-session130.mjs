import fs from 'node:fs';
import vm from 'node:vm';
import assert from 'node:assert/strict';
const source=fs.readFileSync('app/src/main/assets/forja-start.js','utf8');
new vm.Script(source);
const meta=source.indexOf('// END VN runtime metadata 109');
const start=source.indexOf('if(window.ForjaFolders){',meta);
const end=source.indexOf('// END cartridge launch',start);
assert.ok(meta>0&&start>meta&&end>start);
const calls=[];
const context=vm.createContext({calls,window:{ForjaFolders:{
  vnRuntimeAvailable102:()=>true,rpgRuntimeAvailable113:()=>true,
  launchVn102:(json,request)=>calls.push(['vn',JSON.parse(json),request]),
  launchRpg113:(json,request)=>calls.push(['rpgm',JSON.parse(json),request]),
  cancelVn102:request=>calls.push(['cancelVn',request]),
  cancelRpg113:request=>calls.push(['cancelRpg',request])
}}});
const setup=`
const games=['vn','rpgm'].map(system=>({system,name:system,sourceUri53:'content://fixture/'+system,id:'saf53:'+system+':content://fixture/'+system}));
let selected=null,modal=null;
const prefs={},layouts={},mappings={},V4={configs:{},controlStyles:{},combos:{}},F11={universal:{active:false}};
function startGame(){calls.push(['prior-start'])}
function act(a){if(a==='dismiss'||a==='back')modal=null;calls.push(['prior-act',a])}
function vnPayload102(g){return g.archiveMember60?{error:'extract',extract:true}:{uri:g.sourceUri53,gameId:g.id}}
function rpgPayload113(g){return vnPayload102(g)}
function preferredVnEngine(){return ''}
function gamePortrait(){return false}
function keyboardPreference117(){return 'manual'}
function vnControlDefaults104(){return {}}
function vnMappings105(){return {}}
function vnRuntimePerformance112(){return {}}
function render(){}
function save(){}
function toast(s){calls.push(['toast',s])}
function dlg10(title,html,actions){modal={title,html,actions}}
function note10(s){return s}
`;
vm.runInContext(setup+source.slice(start,end),context);
const run=code=>vm.runInContext(code,context);
const launches=()=>calls.filter(x=>x[0]==='vn'||x[0]==='rpgm');
function finish(last,ok=true){const method=last[0]==='vn'?'ForjaVnResult102':'ForjaRpgResult113';run('window.'+method+'('+JSON.stringify(last[2])+',{launched:'+ok+'})')}
for(let i=0;i<2;i++){
  const sys=i===0?'vn':'rpgm';
  run('selected=games['+i+']');
  assert.equal(run('retroRestartAction128(selected)'),'restartPc130');
  for(const [command,entry] of [['startGame()','continue'],['act("loadSlot")','slots'],['act("restartPc130")','restart']]){
    const before=launches().length;
    run(command);
    let last=launches().at(-1);
    assert.equal(launches().length,before+1);
    assert.equal(last[0],sys);
    assert.equal(last[1].entry130,entry);
    assert.equal(last[1].gameId,run('selected.id'));
    assert.equal(run('modal.type'),'gameLoading');
    run(command);assert.equal(launches().length,before+1,'duplicate request rejected');
    finish(last);assert.equal(run('modal'),null);
  }
  run('act("loadSlot")');let last=launches().at(-1);
  run('act("back")');
  assert.ok(calls.some(c=>c[0]===(i===0?'cancelVn':'cancelRpg')&&c[1]===last[2]));
  const count=run('selected.playCount');finish(last);
  assert.equal(run('selected.playCount'),count,'cancelled result ignored');
  run('selected={...selected,archiveMember60:"game.zip/file"};act("loadSlot")');
  assert.ok(run('modal.actions').includes('nativeExtract61'));
  run('selected=games['+i+']');
}
assert.equal(calls.filter(x=>x[0]==='prior-act'&&['loadSlot','restartPc130'].includes(x[1])).length,0,'native games must not reach simulated slots');
run('selected={system:"vn",demo:true};act("loadSlot")');
assert.equal(calls.at(-1)[0],'prior-act');
console.log('PASS VN/RPG Maker library: native continue, load slots and restart confirmation entry, cancellation, duplicate rejection, archive refusal, no demo fallthrough');

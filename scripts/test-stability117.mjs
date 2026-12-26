import fs from 'node:fs';
import vm from 'node:vm';
import assert from 'node:assert/strict';

const source=fs.readFileSync('app/src/main/assets/forja-start.js','utf8');
const between=(a,b)=>source.slice(source.indexOf(a),source.indexOf(b,source.indexOf(a)));
const identity=between('// BEGIN persistent identity 117','// END persistent identity 117');
const reconciliation=between('// BEGIN native library reconciliation','// END native library reconciliation');
const context=vm.createContext({});
vm.runInContext(identity+reconciliation,context);
const plan=(records,candidates)=>vm.runInContext('planNativeLibrary54(records,candidates,false)',Object.assign(context,{records,candidates}));

const persistent='forja-persistent-1';
const old={id:'saf53:vn:content://old',system:'vn',sourceUri53:'content://old',entryUri53:'content://old/script.rpy',sha106:'a'.repeat(64),persistentId106:persistent,name:'Personalizado',nameEdited:true,favorite:true};
const moved={...old,id:'saf53:vn:content://new',sourceUri53:'content://new',entryUri53:'content://new/script.rpy',sha106:'b'.repeat(64),name:'Nome interno'};
const updated=plan([old],[moved]);
assert.equal(updated.added.length,0);
assert.equal(updated.updates.length,1);
assert.equal(updated.updates[0].patch.id,moved.id);
assert.equal(updated.updates[0].patch.sha106,moved.sha106);
assert.equal({...old,...updated.updates[0].patch}.persistentId106,persistent);
assert.equal(old.name,'Personalizado');
assert.equal(old.favorite,true);

const changedAtOld={...moved,id:old.id,sourceUri53:old.sourceUri53,entryUri53:old.entryUri53};
const conflict=plan([old],[{...changedAtOld,persistentId106:'forja-outro'}]);
assert.equal(conflict.added.length,0);
assert.equal(conflict.updates.length,0);
const unknown=plan([old],[{...changedAtOld,persistentId106:''}]);
assert.equal(unknown.added.length,0);
assert.equal(unknown.updates.length,0);
const fresh=plan([],[{...moved,persistentId106:''}]);
assert.equal(fresh.added.length,1);
assert.match(fresh.added[0].persistentId106,/^forja-/);

const renamed={...old,id:'saf53:vn:content://renamed',sourceUri53:'content://renamed',entryUri53:'content://renamed/script.rpy'};
const renamedPlan=plan([old],[renamed]);
assert.equal(renamedPlan.added.length,0);
assert.equal(renamedPlan.updates.length,1);
assert.equal(renamedPlan.updates[0].patch.id,renamed.id);
assert.equal({...old,...renamedPlan.updates[0].patch}.persistentId106,persistent);

const movedUpdated={...renamed,sha106:'b'.repeat(64)};
const movedPlan=plan([old],[movedUpdated]);
assert.equal(movedPlan.updates.length,1);
assert.equal(movedPlan.updates[0].patch.sha106,movedUpdated.sha106);
assert.equal({...old,...movedPlan.updates[0].patch}.persistentId106,persistent);

const copied={...old,id:'saf53:vn:content://copied',sourceUri53:'content://copied',entryUri53:'content://copied/script.rpy'};
const copiedPlan=plan([old],[copied]);
assert.equal(copiedPlan.updates.length,1);
assert.equal({...old,...copiedPlan.updates[0].patch}.persistentId106,persistent);
const duplicate=plan([old,copied],[copied]);
assert.equal(duplicate.updates.length,0);
assert.equal(duplicate.added.length,0);

const clone={...old,id:'saf53:vn:content://clone',sourceUri53:'content://clone',entryUri53:'content://clone/script.rpy',persistentId106:'forja-clone'};
const clonePlan=plan([old],[clone]);
assert.equal(clonePlan.updates.length,0);
assert.equal(clonePlan.added.length,1);
assert.equal(clonePlan.added[0].persistentId106,'forja-clone');

const legacy={...old,persistentId106:''};
const legacyClone={...clone,persistentId106:''};
const legacyPlan=plan([legacy],[legacyClone]);
assert.equal(legacyPlan.updates.length,0);
assert.equal(legacyPlan.added.length,1);
assert.match(legacyPlan.added[0].persistentId106,/^forja-/);

const similar={...clone,id:'saf53:vn:content://similar',sourceUri53:'content://similar',entryUri53:'content://similar/script.rpy',sha106:'c'.repeat(64),persistentId106:'forja-similar',name:old.name};
const similarPlan=plan([old],[similar]);
assert.equal(similarPlan.updates.length,0);
assert.equal(similarPlan.added.length,1);

const identityConflict=plan([old],[ {...old,persistentId106:'forja-other'} ]);
assert.equal(identityConflict.updates.length,0);
assert.equal(identityConflict.added.length,0);
console.log('P1-01: rename, move, update, copy, conflict, similar names and clones OK');

const cartridge={...old,system:'n64',id:'saf53:n64:content://old',persistentId106:undefined};
const cartridgeChanged=plan([cartridge],[{...cartridge,sha106:'c'.repeat(64)}]);
assert.equal(cartridgeChanged.added.length,0);
assert.equal(cartridgeChanged.updates.length,0);
console.log('Identidade persistente: movimento, atualização, conflito e consoles preservados OK');

const payloadContext=vm.createContext({});
vm.runInContext(identity,payloadContext);
vm.runInContext(between('// BEGIN VN native launch request','// END VN native launch request'),payloadContext);
const vn=payloadContext.vnPayload102({id:'saf53:vn:content://game',system:'vn',sourceUri53:'content://game'},'Ren’Py 8');
assert.equal(vn.engine,'8');
assert.match(vn.persistentId106,/^forja-/);
vm.runInContext(between('function rpgPayload113(','// END RPG Maker native launch request'),payloadContext);
const rpg=payloadContext.rpgPayload113({id:'saf53:rpgm:content://game',system:'rpgm',sourceUri53:'content://game',persistentId106:persistent,name:'RPG'});
assert.equal(rpg.persistentId106,persistent);
assert.equal(rpg.system,'rpgm');
const unavailable={id:'saf53:vn:content://test/unavailable',system:'vn',sourceUri53:'content://test/unavailable',bindingUnavailable121:true};
assert.equal(payloadContext.vnPayload102(unavailable,'Ren’Py 8').persistentId106,'','A failed vault lookup must not generate a competing ID');
const longUri='saf53:rpgm:content://com.android.externalstorage.documents/document/primary%3ADocuments%2F.Forja%2F'+'long%20folder%2F'.repeat(40)+'game';
assert.equal(payloadContext.persistentValid106(longUri,'rpgm'),true,'Long legacy URI remains valid');
assert.equal(payloadContext.persistentValid106('forja-'+'x'.repeat(300),'vn'),false,'Generated IDs stay bounded');
const cartridgePayload=payloadContext.vnPayload102({id:'saf53:vn:content://cartridge',system:'vn',sourceUri53:'content://cartridge'},'',false);
assert.equal(cartridgePayload.persistentId106,undefined);
console.log('Payloads VN/RPG Maker preservam a identidade persistente OK');

{
  let saves=0;
  const record={id:'saf53:vn:content://persist',system:'vn',sourceUri53:'content://persist'};
  const context=vm.createContext({games:[record],save:()=>saves++});
  vm.runInContext(identity,context);
  const first=vm.runInContext('ensurePersistent106(games[0])',context);
  const second=vm.runInContext('ensurePersistent106(games[0])',context);
  assert.equal(first,second);assert.equal(saves,1);assert.match(first,/^forja-/);
  console.log('Novos IDs persistidos uma única vez OK');
}

{
  let writes=0;
  const makeMain=()=>({dataset:{},scrollTop:0,querySelector:()=>({}),querySelectorAll:()=>[]});
  const app={main:null,querySelector(){return this.main},set innerHTML(value){writes++;this.main=makeMain()},get innerHTML(){return ''}};
  const env={app,page:'category',manufacturer:null,category:'vn',tab:'Todos',search:'',sort:'Nome',top:()=>'',categoryScreen:()=>'<main><div class="game-collection"></div></main>',renderModal(){},renderGame:()=>'<div>game</div>',settings:()=>'',editMode:false,searching:false,requestAnimationFrame:fn=>fn()};
  const render=new vm.Script('('+between('function render(){','function dialog(')+')()');
  render.runInNewContext(env);
  assert.equal(writes,1);
  const key=JSON.stringify([env.page,env.manufacturer,env.category,env.tab,env.search,env.sort]);
  app.main.dataset.list116=key;app.main.scrollTop=500;
  render.runInNewContext(env);
  assert.equal(writes,1);
  assert.equal(app.main.scrollTop,500);
  env.page='game';render.runInNewContext(env);
  env.page='category';render.runInNewContext(env);
  assert.equal(app.main.scrollTop,500);
  assert.equal(writes,3);
  console.log('Rolagem: posição preservada e HTML idêntico não recriado OK');
}

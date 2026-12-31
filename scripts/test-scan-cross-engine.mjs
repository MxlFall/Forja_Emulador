import fs from 'node:fs';
import vm from 'node:vm';
import assert from 'node:assert/strict';
const source=fs.readFileSync('app/src/main/assets/forja-start.js','utf8');
const systems=vm.runInNewContext(source.slice(source.indexOf('const systems=['),source.indexOf('const paths='))+';systems');
const modes=['forja','general'];
const extensions={vn:'script.rpy',rpgm:'Game.ini',nes:'rom.nes',snes:'rom.sfc',n64:'rom.z64',gb:'rom.gb',gbc:'rom.gbc',gba:'rom.gba',ps1:'jogo.m3u',psp:'jogo.ISO'};
const classic158=vm.runInNewContext(source.match(/const classic158=.*?;/)[0]+'classic158');
for(const id of [...classic158,'j2me'])extensions[id]='sample.'+systems.find(s=>s.id===id).ext[0];
const ids=Object.keys(extensions);
assert.equal(ids.length,30);
const diagnosticSource=fs.readFileSync('runtime/vn/shared-java/com/mxlfall/forjaemulador/ForjaDiagnostics116.java','utf8');
const accepted=JSON.parse('['+diagnosticSource.match(/CLASSICS=java\.util\.Arrays\.asList\(([^;]+)\);/)[1]+']');
assert.deepEqual([...classic158],accepted,'Every launchable console needs a valid diagnostics file');

const getGroup=(id,round)=>{
  const pc=['vn','rpgm'].includes(id),uri='content://test/'+id+'/'+round;
  return {system:id,name:'Pasta '+id,uri,sha106:(ids.indexOf(id)+1).toString(16).padStart(63,"0")+round,dir:pc,headerVerified113:id==='j2me',nativeValidated121:true,nativeTitle122:'Título '+id+' '+round,nativeVersion122:'1.0',files:[{name:extensions[id],path:extensions[id],uri:pc?uri+'/'+extensions[id]:uri,size:20}]};
};
for(const mode of modes){
  const records=[],requests=[],timers=[];
  const request=(config,request)=>requests.push({config,request});
  const ctx=vm.createContext({
    classic158,systems,games:records,prefs:{},window:{ForjaFolders:{scanGames:request,scanGeneral121:request,pspAvailable146:()=>true}},document:{hidden:false,getElementById:()=>null},Date:{now:()=>1000000},
    bottom:()=>'<button>Arquivos</button>',esc:s=>s,layoutTx14:false,
    page:'home',modal:null,editGame10:null,rootMigrationBusy109:false,category:null,nativeSerial51:0,sourceRequest56:'',nativeWriting52:false,nativeDataRequest55:'',extractRequest61:'',copyRequest62:'',recoverRequest65:'',storageRequest89:'',generalBusy78:false,generalRequest67:'',safeName21:s=>s,save:()=>{},toast:()=>{},render:()=>{},progress106:()=>{},ready106:new Set(),sync106:()=>{},act:()=>{},setTimeout:fn=>{timers.push(fn);return fn},clearTimeout:()=>{}
  });
  vm.runInContext(source.slice(source.indexOf('// BEGIN persistent identity 117'),source.indexOf('// END persistent identity 117'))+source.slice(source.indexOf("  let scanRequest53="),source.indexOf('  const beforeRenderNative57=')),ctx);
  vm.runInContext("startNativeScan53('"+mode+"')",ctx);
  const first=requests.at(-1).request,old=ids.map(id=>getGroup(id,1));
  ctx.window.ForjaScanBatch108(first,old);
  assert.equal(records.length,ids.length);
  for(const row of records){row.name='Manual '+row.system;row.nameEdited=true;row.version='Manual';row.versionEdited=true}
  vm.runInContext("scanMinimized108=true",ctx);
  ctx.window.ForjaNativeScanResult(first,{groups:old});
  assert.ok(vm.runInContext('scanPending108',ctx));
  vm.runInContext("startNativeScan53('"+mode+"')",ctx);
  assert.equal(requests.length,2);
  const second=requests.at(-1).request,newer=ids.map(id=>getGroup(id,2));
  ctx.window.ForjaScanBatch108(first,newer);assert.equal(records.length,ids.length);
  ctx.window.ForjaScanBatch108(second,[...old,...newer,...newer]);
  assert.equal(records.length,ids.length*2);
  ctx.window.ForjaNativeScanResult(second,{groups:[...old,...newer]});
  assert.equal(records.length,ids.length*2);
  for(const id of ids){
    const same=records.filter(g=>g.system===id);
    assert.equal(same.length,2);assert.equal(same[0].name,'Manual '+id);assert.equal(same[0].version,'Manual');
    assert.equal(same[1].name,'Título '+id+' 2');assert.equal(same[1].version,'1.0');
  }
  const bad={...getGroup('gba',3),incomplete106:true,sha106:''};
  ctx.bad=bad;
  assert.equal(vm.runInContext('scanCandidate53(bad).length',ctx),0);
  for(const id of ids.filter(id=>!['vn','rpgm'].includes(id))){
    ctx.pending={...getGroup(id,3),sha106:undefined,incomplete106:true,headerVerified113:true};
    assert.equal(vm.runInContext('scanCandidate53(pending).length',ctx),1);
    ctx.pending.headerVerified113=false;
    assert.equal(vm.runInContext('scanCandidate53(pending).length',ctx),0,id);
  }
  ctx.prefs.automaticDiscovery57=true;ctx.category='gba';ctx.page='category';ctx.modal=null;
  vm.runInContext('autoCategory57()',ctx);
  const config=JSON.parse(requests.at(-1).config);
  assert.deepEqual(config.map(s=>s.id),['gba']);assert.ok(config[0].ext.includes('agb'));
  const auto=getGroup('gba',3);auto.files[0].name='test.agb';
  ctx.window.ForjaNativeScanResult(requests.at(-1).request,{groups:[bad,auto,auto]});
  assert.equal(records.length,ids.length*2+1);
  assert.equal(records.at(-1).name,'Título gba 3');
  // Validated PC games are still discovered when their separate save
  // directory is unavailable; they must not receive competing identities.
  for(const system of ['vn','rpgm']){
    ctx.category=system;ctx.modal=null;ctx.prefs.automaticDiscovery57=true;
    vm.runInContext('autoLast57.clear();autoGlobal57=0;autoCategory57()',ctx);
    const group={...getGroup(system,3),bindingUnavailable121:true};
    ctx.window.ForjaNativeScanResult(requests.at(-1).request,{groups:[group],partial:true});
    const record=records.find(g=>g.sourceUri53===group.uri);
    assert.ok(record,'Automatic discovery publishes '+system+' even with inaccessible save bindings');
    assert.equal(record.sha106,group.sha106);
    assert.ok(record.bindingUnavailable121);
    assert.equal(record.persistentId106,'');
    ctx.window.ForjaFolders.chooseGame121=request;
    ctx.modal=null;
    vm.runInContext("startNativeScan53('manual')",ctx);
    const manual={...getGroup(system,4),bindingUnavailable121:true};
    ctx.window.ForjaNativeScanResult(requests.at(-1).request,{groups:[manual],partial:true});
    ctx.manualUri=manual.uri;
    assert.equal(vm.runInContext('scanCandidates53.some(g=>g.sourceUri53===manualUri&&g.bindingUnavailable121&&!g.persistentId106)',ctx),true,'Manual result stays visible with unavailable binding');
  }
  console.log(mode+' • 30 plataformas, nova leitura, 30 novas entradas, nomes personalizados e duplicatas corretos');
}
{
  const plan=vm.runInNewContext(source.slice(source.indexOf('// BEGIN persistent identity 117'),source.indexOf('// END persistent identity 117'))+source.slice(source.indexOf('// BEGIN native library reconciliation'),source.indexOf('// END native library reconciliation'))+';planNativeLibrary54');
  const batch=Array.from({length:4096},(_,i)=>{
    const uri='content://test/volume2/'+i;
    return {system:ids[i%ids.length],id:'g'+i,sourceUri53:uri,entryUri53:uri,sha106:i.toString(16).padStart(64,'0'),name:'Jogo '+i,metadataOrigin:'Catálogo ROM'};
  });
  const {added}=plan([],batch.concat(batch),false);
  assert.equal(added.length,batch.length);
  const again=plan(added.map(g=>({...g,nameEdited:true,name:'Manual'})),batch,false);
  assert.equal(again.added.length,0);assert.equal(again.updates.length,0);
  const shape=vm.runInNewContext(source.slice(source.indexOf('function coverFileShape38('),source.indexOf('async function importCoverFiles38('))+';coverFileShape38');
  for(const mode of ['1x1','3x4','4x3']){
    assert.equal(shape(mode+'.png'),mode);
    assert.equal(shape('capa_'+mode+'.WEBP'),mode);
  }
  assert.equal(shape('other_4x3.png'),'');
  console.log('4096 jogos, segunda leitura e capas antigas/atuais OK');
}

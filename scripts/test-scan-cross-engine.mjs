import fs from 'node:fs';
import vm from 'node:vm';
import assert from 'node:assert/strict';
const source=fs.readFileSync('app/src/main/assets/forja-start.js','utf8');
const systems=vm.runInNewContext(source.slice(source.indexOf('const systems=['),source.indexOf('const paths='))+';systems');
const modes=['forja','general'];
const extensions={vn:'script.rpy',rpgm:'Game.ini',nes:'rom.nes',snes:'rom.sfc',n64:'rom.z64',gb:'rom.gb',gbc:'rom.gbc',gba:'rom.gba'};
const ids=Object.keys(extensions);
const getGroup=(id,round)=>{
  const pc=['vn','rpgm'].includes(id),uri='content://test/'+id+'/'+round;
  return {system:id,name:'Pasta '+id,uri,sha106:(ids.indexOf(id)+1).toString(16).repeat(63)+round,dir:pc,nativeValidated121:true,nativeTitle122:'Título '+id+' '+round,nativeVersion122:'1.0',files:[{name:extensions[id],path:extensions[id],uri:pc?uri+'/'+extensions[id]:uri,size:20}]};
};
for(const mode of modes){
  const records=[],requests=[],timers=[];
  const request=(config,request)=>requests.push({config,request});
  const ctx=vm.createContext({
    systems,games:records,prefs:{},window:{ForjaFolders:{scanGames:request,scanGeneral121:request}},document:{hidden:false,getElementById:()=>null},Date:{now:()=>1000000},
    bottom:()=>'<button>Arquivos</button>',esc:s=>s,layoutTx14:false,
    page:'home',modal:null,editGame10:null,rootMigrationBusy109:false,category:null,nativeSerial51:0,sourceRequest56:'',nativeWriting52:false,nativeDataRequest55:'',extractRequest61:'',copyRequest62:'',recoverRequest65:'',storageRequest89:'',generalBusy78:false,generalRequest67:'',safeName21:s=>s,save:()=>{},toast:()=>{},render:()=>{},progress106:()=>{},ready106:new Set(),sync106:()=>{},act:()=>{},setTimeout:fn=>{timers.push(fn);return fn},clearTimeout:()=>{}
  });
  vm.runInContext(source.slice(source.indexOf("  let scanRequest53="),source.indexOf('  const beforeRenderNative57=')),ctx);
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
  ctx.prefs.automaticDiscovery57=true;ctx.category='gba';ctx.page='category';ctx.modal=null;
  vm.runInContext('autoCategory57()',ctx);
  const config=JSON.parse(requests.at(-1).config);
  assert.deepEqual(config.map(s=>s.id),['gba']);assert.ok(config[0].ext.includes('agb'));
  const auto=getGroup('gba',3);auto.files[0].name='test.agb';
  ctx.window.ForjaNativeScanResult(requests.at(-1).request,{groups:[bad,auto,auto]});
  assert.equal(records.length,ids.length*2+1);
  assert.equal(records.at(-1).name,'Título gba 3');
  console.log(mode+' • VN/RPG Maker/NES/SNES/N64/GB/GBC/GBA: nova leitura, oito novas entradas, nomes personalizados e duplicatas corretos');
}

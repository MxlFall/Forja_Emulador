import fs from 'node:fs';
import vm from 'node:vm';
import assert from 'node:assert/strict';
const source=fs.readFileSync('app/src/main/assets/forja-start.js','utf8');
const records=['vn','rpgm','nes','snes','n64'].map((system,i)=>({id:system,system,sourceUri53:'content://test/'+system,sha106:String(i+1).repeat(64),name:'Custom '+system,nameEdited:true,version:'1',favorite:true,last:42,archiveMember60:system==='snes'?'rom.sfc':null}));
const old=records.map(g=>({...g})),calls=[],timers=[];
const ctx=vm.createContext({games:records,selected:null,modal:null,scanRequest53:'',scanMode121:'',scanPending108:null,autoTarget57:'',nativeSerial51:0,batch109:null,
  pendingCover:{request:'old'},nativeOriginal38:new Map([['old','old']]),external106:new Map(),document:{hidden:false,getElementById:()=>null},
  window:{ForjaFolders:{
    refreshGame109:(system,uri,request)=>calls.push({stage:'metadata',system,request}),
    inspectLibraryData109:(json,include,request)=>calls.push({stage:'data',system:JSON.parse(json).system,include,request})
  }},backupBusy78:()=>false,gameSession24:()=>false,render:()=>{},dlg10:(title,body,buttons)=>{ctx.modal={title,body,buttons}},toast:()=>{},note10:s=>s,
  previousSave59:()=>{},armScan107:()=>{},clearScanTimer107:()=>{},scheduleSync108:()=>{},payload106:g=>g,scanCandidate53:g=>[g],setTimeout:fn=>timers.push(fn)});
vm.runInContext(source.slice(source.indexOf('// BEGIN persistent identity 117'),source.indexOf('// END persistent identity 117'))+source.slice(source.indexOf('  // BEGIN native library reconciliation'),source.indexOf('  // END native library reconciliation')),ctx);
vm.runInContext(source.slice(source.indexOf('  // BEGIN explicit library refresh 109'),source.indexOf('  // END explicit library refresh 109')),ctx);
ctx.bottom=()=>'';ctx.scanOnly87=null;
vm.runInContext(source.slice(source.indexOf('  let scanMinimized108='),source.indexOf('  function clearScanTimer107()')),ctx);
vm.runInContext('startLibrary109()',ctx);
assert.match(ctx.modal.buttons,/scanMinimize108/);
const requestBefore=ctx.scanRequest53;
vm.runInContext('minimizeScan108()',ctx);
assert.equal(ctx.modal,null);
assert.match(vm.runInContext('scanBadgeText108()',ctx),/Atualizando 0[/]5/);
vm.runInContext('openScan108()',ctx);
assert.equal(ctx.scanRequest53,requestBefore);
assert.match(ctx.modal.buttons,/stop106/);
assert.equal(ctx.scanMode121,'library109');
assert.equal(ctx.nativeOriginal38.size,0);
assert.equal(ctx.pendingCover,null);
for(const g of records){
  if(!g.archiveMember60){
    const last=calls.at(-1);assert.equal(last.stage,'metadata');assert.equal(last.system,g.system);
    const fresh={...g,name:'Auto',version:'2',metadataOrigin:'Metadados internos',entryUri53:g.sourceUri53};
    if(g.system==='n64')fresh.sha106='f'.repeat(64); // content changed, preserve identity and metadata.
    ctx.data={groups:[fresh]};
    vm.runInContext('libraryMetadata109(data)',ctx);
  }
  if(g===records.at(-1)){vm.runInContext('minimizeScan108()',ctx);ctx.modal={title:'Outro painel'};}
  const last=calls.at(-1);assert.equal(last.stage,'data');assert.equal(last.system,g.system);assert.equal(last.include,false);
  ctx.window.ForjaLibraryData109('outdated',{candidates:99});
  ctx.window.ForjaLibraryData109(last.request,{candidates:1,coverFiles:1,activeSaves:2,activeSlots:1,foreign:0,invalid:0});
  assert.equal(timers.length,1);timers.shift()();
}
assert.equal(ctx.scanRequest53,'');
assert.equal(ctx.modal.title,'Outro painel');
assert.equal(vm.runInContext('scanBadgeText108()',ctx),'Biblioteca atualizada');
vm.runInContext('openScan108()',ctx);
assert.equal(ctx.modal.title,'Biblioteca atualizada');
assert.match(ctx.modal.body,/5 arquivo\(s\) de save/);
assert.match(ctx.modal.body,/Dados ativos localizados: 10 arquivo\(s\) de save · 5 arquivo\(s\) de slot/);
assert.match(ctx.modal.body,/Origem não confirmada ou compactada: 2/);
for(const [i,g] of records.entries()){
  assert.equal(g.name,old[i].name);assert.equal(g.favorite,true);assert.equal(g.last,42);assert.equal(g.sha106,old[i].sha106);
  assert.equal(g.version,['snes','n64'].includes(g.system)?'1':'2');
  assert.match(ctx.window.libraryDataSummary109(g),/Arquivos de save para conferir: 1/);
  assert.match(ctx.window.libraryDataSummary109(g),/Dados ativos localizados: 2 arquivo\(s\) de save · 1 arquivo\(s\) de slot/);
}
assert.equal(vm.runInContext('libraryDirtyCovers109.size',ctx),5);
assert.match(ctx.window.libraryDataSummary109(records.at(-1)),/Conteúdo diferente/);
assert.match(ctx.window.libraryDataSummary109(records[3]),/Compactado registrado/);
assert.equal(calls.filter(c=>c.stage==='metadata').length,4);
assert.equal(calls.filter(c=>c.stage==='data').length,5);
ctx.modal=null;vm.runInContext('startLibrary109()',ctx);
assert.ok(vm.runInContext('libraryRefresh109',ctx));
const last=calls.at(-1);
vm.runInContext("libraryRefresh109=null;scanRequest53='';scanMode121=''",ctx);
ctx.window.ForjaLibraryData109(last.request,{candidates:999});
assert.equal(timers.length,0);
console.log('Manual library refresh: five platforms, archive fallback, metadata edits, changed identity, cover invalidation, stale reply and cancellation OK');
// Backup verification describes the external copy, not loose import candidates.
const vn=records[0],blob='a'.repeat(64)+'.data';
const summary={status:'verified',path:'Forja/PC/Visual Novel/- Dados dos Jogos/Jogo-fixture',checked:1234,saves:2,slots:1,translations:1,controlGroups:2,conflicts:2,quick:[{engine:'RenPy8',file:blob},{engine:'RenPy8',file:'../../evil'}]};
ctx.window.ForjaExternalBackup109(vn.id,'wrong',summary);
assert.equal(vn.backup109,undefined);
ctx.window.ForjaExternalBackup109(vn.id,vn.sha106,summary);
assert.equal(vn.backup109.quick.length,1);
assert.match(ctx.window.libraryDataSummary109(vn),/Cópia externa conferida/);
assert.ok(ctx.window.libraryDataSummary109(vn).includes('Slots/'+blob));
assert.match(ctx.window.libraryDataSummary109(vn),/Conflitos de restauração pendentes: 2/);
ctx.window.ForjaExternalBackup109(vn.id,vn.sha106,{...summary,status:'indexed'});
assert.match(ctx.window.libraryDataSummary109(vn),/integridade completa não conferida/);
ctx.window.ForjaExternalBackup109(vn.id,vn.sha106,{...summary,location:'/storage/1234-5678/.Forja/PC/Visual Novel/- Dados dos Jogos/Jogo'});
assert.match(ctx.window.libraryDataSummary109(vn),/\/storage\/1234-5678\/\.Forja\/PC\/Visual Novel/);
ctx.window.ForjaExternalBackup109(vn.id,vn.sha106,{status:'unavailable'});
assert.match(ctx.window.libraryDataSummary109(vn),/Não limpe os dados/);
vm.runInContext("externalBackupRequest109='123'",ctx);
ctx.window.ForjaBackupConfirmed109('old',vn.id,vn.sha106,summary);
assert.equal(vn.backup109.status,'unavailable');
ctx.window.ForjaBackupConfirmed109('123',vn.id,vn.sha106,summary);
assert.equal(ctx.modal.title,'Cópia externa');assert.equal(vn.backup109.status,'verified');
ctx.window.ForjaExternalBackup109(vn.id,vn.sha106,{...summary,direct159:true});
assert.match(ctx.window.libraryDataSummary109(vn),/Dados ativos na .Forja/);
assert.doesNotMatch(ctx.window.libraryDataSummary109(vn),/Arquivos copiados|Cópia externa conferida/);
console.log('External copy: verified, indexed, missing, wrong identity, quick filename and request ordering OK');

// A refreshed external original must win over a previously decoded cache;
// explicit local/shape choices still retain their existing priority.
const previewGame={id:'cover-fixture',cover:'',external:{original:'external-new'},custom:{}};
const previewCtx=vm.createContext({g:previewGame,nativeOriginal38:new Map([['cover-fixture','native-stale']]),
  externalRecord38:g=>g.external,originalKey38:g=>g.id,customCover38:(g,shape)=>g.custom[shape]||'',coverValid:value=>!!value});
vm.runInContext(source.slice(source.indexOf('function originalPreview126('),source.indexOf('function bestCover38(')),previewCtx);
const rendered=()=>vm.runInContext("coverSrc38(g,'1x1')",previewCtx);
assert.equal(rendered(),'external-new');
previewGame.external.original='external-replaced';assert.equal(rendered(),'external-replaced');
previewGame.custom['1x1']='user-shape';assert.equal(rendered(),'user-shape');
delete previewGame.custom['1x1'];previewGame.cover='user-explicit';assert.equal(rendered(),'user-explicit');
previewGame.cover='';delete previewGame.external.original;assert.equal(rendered(),'native-stale');
assert.equal(vm.runInContext('originalPreview126(g)',previewCtx),'native-stale');
console.log('External cover replacement takes precedence over stale native preview; explicit user choices and native fallback preserved');
// Simulate a new WebView with the thumbnail database intact and vault sync
// still waiting. A cache hit must paint the visible row without changing game data.
{
  const disk=new Map(),shown=[];
  const store={
    put:(v,k)=>disk.set(k,v),count:()=>({result:disk.size}),clear:()=>disk.clear(),
    get:k=>{const r={result:disk.get(k)};queueMicrotask(()=>r.onsuccess());return r}
  };
  const indexedDB={open:()=>{const r={result:{transaction:()=>({objectStore:()=>store})}};queueMicrotask(()=>r.onsuccess());return r}};
  const cold=()=>{
    const c=vm.createContext({indexedDB,originalKey38:g=>g.id+g.sha106,shape38:()=>'1x1',
      external106:new Map(),libraryDirtyCovers109:new Set(),bestCover38:g=>g.preview||'',
      showPreview:(node,url)=>shown.push(url)});
    vm.runInContext(source.slice(source.indexOf('  let previewDb151'),source.indexOf('  const visibleCovers=')),c);
    return c;
  };
  const row={isConnected:true},g={id:'psp',sha106:'a'.repeat(64)},url='data:image/webp;base64,QUJD';
  const flush=()=>new Promise(resolve=>setImmediate(resolve));
  cold().previewVisible151(row,{...g,preview:url});await flush();
  const reopened=cold();reopened.previewVisible151(row,g);await flush();
  assert.deepEqual(shown,[url]);assert.equal(reopened.external106.size,0);
  reopened.previewVisible151(row,{...g,sha106:'b'.repeat(64)});await flush();
  reopened.clearPreviews151();await flush();cold().previewVisible151(row,g);await flush();
  assert.deepEqual(shown,[url]);
  console.log('Cold visible preview before sync, changed fingerprint and folder invalidation OK');
}

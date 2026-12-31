import fs from 'node:fs';
import path from 'node:path';
import vm from 'node:vm';
import assert from 'node:assert/strict';
import { createHash } from 'node:crypto';
const root = 'app/src/main/assets';
const read = p => fs.readFileSync(path.join(root,p),'utf8');
const source = read('forja-start.js');
new vm.Script(source,{filename:'forja-start.js'});
{
  const start=source.indexOf('const COLOR12='),end=source.indexOf('const oldIcon12=iconFor11;',start);
  assert.ok(start>=0&&end>start);
  const contract=vm.runInNewContext(source.slice(start,end)+';({CONTROL_COLORS12,validControlColor12})');
  assert.deepEqual(Array.from(contract.CONTROL_COLORS12),['Branco','Dourado']);
  assert.equal(contract.validControlColor12('Branco'),'Branco');
  assert.equal(contract.validControlColor12('Dourado'),'Dourado');
  assert.equal(contract.validControlColor12('Grafite'),'Branco');
  assert.equal(contract.validControlColor12('Azul'),'Branco');
}
{
  let value='{}',writes=0,failed=false;
  const sections={v4:{scope:'game'},v10:{plugins:{a:['example']}},v11:{models:['en']}};
  const ctx={
    stored:{},V4:sections.v4,P10:sections.v10,F11:sections.v11,
    games:[{id:'g'}],prefs:{},slots:{},mappings:{},layouts:{},enabled:{},
    toast:()=>{},localStorage:{
      getItem:()=>value,
      setItem:(key,data)=>{assert.equal(key,'forja-visual-v1');if(failed)throw Error('quota');writes++;value=data}
    }
  };
  const start=source.indexOf('// BEGIN library persistence'),end=source.indexOf('// END library persistence');
  assert.ok(start>=0&&end>start);
  const lib=vm.runInNewContext(source.slice(start,end)+';({save,persistSection})',ctx);
  lib.save();
  assert.equal(writes,1);
  for(let i=0;i<10;i++)for(const [key,data] of Object.entries(sections))lib.persistSection(key,data);
  assert.equal(writes,1);
  sections.v4.scope='global';
  failed=true;lib.persistSection('v4',sections.v4);failed=false;
  assert.equal(JSON.parse(value).v4.scope,'game');
  lib.persistSection('v4',sections.v4);
  assert.equal(writes,2);
  for(const [key,data] of Object.entries(sections))assert.deepEqual(JSON.parse(value)[key],data);
  assert.deepEqual(JSON.parse(value).games,ctx.games);
}
const html = read('index.html');
// Fixed snapshot of the user-approved Hatchable v50; intentional visual changes require explicit review.
const reference=JSON.parse(fs.readFileSync('scripts/hatchable-v50-reference.json','utf8'));
assert.equal(Object.keys(reference.exactAssets).length,19);
for(const [file,expected] of Object.entries(reference.exactAssets)){
  const actual=createHash('sha256').update(fs.readFileSync(path.join(root,file))).digest('hex');
  assert.equal(actual,reference.approvedBrandAssets?.[file]||expected,'Original Hatchable alterado: '+file);
}
for(const [file,expected] of Object.entries(reference.pendingOriginalAssets||{})){
  const target=path.join(root,file);
  if(fs.existsSync(target))assert.equal(createHash('sha256').update(fs.readFileSync(target)).digest('hex'),reference.approvedBrandAssets?.[file]||expected,'Recurso original diferente: '+file);
}
const declaredFunctions=new Set([
  ...[...source.matchAll(/\bfunction\s+([A-Za-z_$][\w$]*)\s*\(/g)].map(m=>m[1]),
  ...[...source.matchAll(/\b([A-Za-z_$][\w$]*)\s*=\s*function\s*\(/g)].map(m=>m[1])
]);
const declaredActions=new Set([...source.matchAll(/(?:data-act="|case'|case"|a==='|a===")([A-Za-z][\w-]*)(?=[:'"|])/g)].map(m=>m[1]));
for(const name of reference.functions)assert.ok(declaredFunctions.has(name),'Função de referência ausente: '+name);
for(const name of reference.actions)assert.ok(declaredActions.has(name),'Ação de referência ausente: '+name);
console.log(`Referência da interface: ${Object.keys(reference.exactAssets).length} arquivos, ${reference.functions.length} funções e ${reference.actions.length} ações verificadas.`);
for (const match of html.matchAll(/<(?:script|link)\b[^>]*(?:src|href)="([^"]+)"/g)) {
  const url = match[1];
  assert.ok(url.startsWith('/'), 'Referência externa: '+url);
  const file=url.slice(1).split('?')[0];
  // Os PNGs de instalação PWA não são usados pelo launcher Android.
  if (/^assets\/app-icon-(192|512)\.png$/.test(file)) continue;
  assert.ok(fs.existsSync(path.join(root,file)), 'Arquivo ausente: '+file);
}
const data=JSON.parse(read('assets/forja-buttons.json'));
assert.equal(data.format,'forja-buttons-original');
assert.equal(Object.keys(data.paths).length,494);
for (const [name,id] of Object.entries(data.paths)) {
  assert.ok(data.assets[id]?.startsWith('data:image/webp;base64,'), 'Imagem ausente: '+name);
}
const a=source.indexOf('const systems=['),b=source.indexOf('const paths=',a);
assert.ok(a>=0 && b>a);
const systems=vm.runInNewContext(source.slice(a,b)+'; systems');
// ForjaVisual resolves these resources by name in the native game menus.
const menuPaths=vm.runInNewContext(source.slice(b,source.indexOf(';',b))+';paths');
for(const key of 'add back chip close download eye filter flash folder folderopen game globe grid info key more play restart save screen settings sort trash upload'.split(' ')){
  const xml=fs.readFileSync('app/src/main/res/drawable/forja_ui_'+key+'.xml','utf8');
  assert.equal(xml.match(/android:pathData="([^"]+)"/)?.[1],menuPaths[key],'Ícone nativo divergente: '+key);
}
assert.equal(systems.length,46);
assert.equal(new Set(systems.map(s=>s.brand)).size,15);
// The original 13 WebPs are unchanged. Mattel has a text card until supplied with art.
for(const id of ['sg1000','pcecd','intv'])assert.equal(systems.filter(s=>s.id===id).length,1);
{
  const start=source.indexOf('const brandOrder='),end=source.indexOf('function manufacturerScreen()',start);
  assert.ok(start>=0&&end>start);
  const ctx={systems,games:[{system:'vn'}],search:'',esc:String,viewClass:()=>'view-grid'};
  const {brandGrid,catGrid}=vm.runInNewContext(source.slice(start,end)+';({brandGrid,catGrid})',ctx);
  const brands=brandGrid(),categories=catGrid();
  const files='nintendo sony_playstation atari sega pc celular arcade snk nec panasonic bandai coleco sharp'.split(' ');
  const names='Nintendo Sony Atari SEGA PC Celular Arcade SNK NEC Panasonic Bandai Coleco Sharp'.split(' ');
  const hashes=["37805caef0eb4e2889f4bb7e82e5b038681138a7d6f8cf6860bd5ed06ed6968f", "d7c0b423fa9a01be1a4818062a94ec13a932e2775823296d9a29d8fbd8b379b7", "4e88392ea9254d1602d60b6e2d03a2f50ca079161c98190d704fcb0dc14f694d", "911eb6d75e888bc5aaf4931fd56d119b5183e4ff258a6de425b2a64d99996961", "6bcd963498c2122038e3cc43ffd2848ef36f1aa1c14a25149afa1acc68396356", "8f0ea493508ac06321f33c0b43167c782eee6af97c8d704c9e22a8339220ef96", "ce731792f0a84e1715f41dac2a9b8566d95edc274982d2fd38e4187fdb3abdad", "91dd11eff0858743cd73dc85ffcd4e42b3644f04a7f7c7d38b4aced914b4e2a2", "f03dcb285989f78c085002c9d5ed0cb20380ca109ec1c8a5dd2dbe352a89c6ec", "ac47cf63c947c1a2ffd17855fc02fe5b46365f5d0f4ae28287b07bc1193ecd6f", "3efcadedaaa4bc6c3c7cf16cfab9fe1b2dacafb50813f36cde6804151ff4d646", "86ffd46d1a99774bbb33e4c8a77efd56b08c5a541333585e99ba68fead007712", "1ec42dfe51856bdb8951c79096aadd6df219628c57b028f24b245b13278dd9cf"];
  assert.equal(brands.match(/<img /g).length,13);
  assert.equal(brands.match(/data-act="manufacturer:/g).length,14);
  for(const [i,card] of brands.split('<button').slice(1).entries()){
    if(i===files.length){
      assert.match(card,/manufacturer:Mattel".*>Mattel<\/span>/);
      assert.doesNotMatch(card,/<img/);
      continue;
    }
    const file='dark-legacy/'+files[i]+'.webp';
    assert.ok(card.includes('data-act="manufacturer:'+names[i]+'"')&&card.includes('src="/'+file+'"'));
    assert.equal(createHash('sha256').update(fs.readFileSync(path.join(root,file))).digest('hex'),hashes[i]);
  }
  assert.doesNotMatch(categories,/<(?:img|svg)|class="(?:brand-)?art"/);
  assert.doesNotMatch(brands+categories,/view-grid|view-list|size-medium/);
  assert.match(catGrid('Celular'),/Android antigo.*Java ME/);
  assert.equal((catGrid(null,true).match(/data-act="category:/g)||[]).length,1);
  assert.match(catGrid(null,true),/category:vn/);
  for(const brand of new Set(systems.map(s=>s.brand))){
    const display=b=>['Android','Celular antigo'].includes(b)?'Celular':b;
    assert.ok(brands.includes('data-act="manufacturer:'+display(brand)+'"'));
    const filtered=catGrid(brand);
    for(const s of systems){
      const action='data-act="category:'+s.id+'"';
      assert.ok(categories.includes(action));
      assert.equal(filtered.includes(action),display(s.brand)===display(brand));
    }
  }
  assert.ok(catGrid('PC').includes('1 jogo'));
  ctx.search='Visual Novel';
  assert.ok(catGrid().includes('data-act="category:vn"'));
  assert.ok(!catGrid().includes('data-act="category:ps1"'));
}
assert.ok(source.includes("ForjaDisplay92?.installedVersion?.()")&&source.includes("esc(installedVersion114)"),"Versão instalada no cabeçalho");
const mark101=read('assets/logos/forja-wordmark.svg');
assert.equal(createHash('sha256').update(mark101).digest('hex'),reference.originalDesignWordmarkHash,'Marca própria alterada');
assert.equal([...mark101.matchAll(/<path\b/g)].length,5,'Caminhos da marca aprovada');
assert.ok(mark101.includes('viewBox="520 124 611 241"'),'Proporção original da marca perdida');
for(const [file,hash] of Object.entries(reference.approvedBrandAssets))assert.equal(createHash('sha256').update(fs.readFileSync(path.join(root,file))).digest('hex'),hash,'Arte aprovada diferente: '+file);
assert.ok(!/<(?:text|image|use|script|foreignObject|style)\b|\bhref\s*=|\bfont-family\b/i.test(mark101),'Dependência ou conteúdo ativo na marca');
assert.ok(source.includes(mark101.trim().replace('<svg ','<svg style="display:block;width:4.5em;height:1.125em;max-width:100%" ')),'Marca própria ausente no cabeçalho');
assert.ok(!source.includes('FORJA<!-- FORJA_WORDMARK_PRIVATE -->'),'Placeholder antigo presente');
console.log('Interface: sintaxe válida, 46 plataformas, 14 categorias de fabricantes, 494 desenhos.');
console.log('Aviso: validação estática não substitui comparação visual Android; marca própria integrada; confirmar renderização física.');

const syncStart=source.indexOf('// BEGIN native library reconciliation');
const syncEnd=source.indexOf('// END native library reconciliation',syncStart);
assert.ok(syncStart>=0 && syncEnd>syncStart);
const identityStart=source.indexOf('// BEGIN persistent identity 117'),identityEnd=source.indexOf('// END persistent identity 117',identityStart);
assert.ok(identityStart>=0&&identityEnd>identityStart);
const planSync=vm.runInNewContext(source.slice(identityStart,identityEnd)+source.slice(syncStart,syncEnd)+';planNativeLibrary54');
const old={id:'old',system:'n64',entryUri53:'uri:a',sourceUri53:'uri:a',name:'Personalizado',favorite:true,last:123,cover:'capa',size:1,fileCount:1,evidence:[]};
const changed={...old,id:'new-id',name:'Original',size:2,filename:'a.z64'};
const fresh={...changed,id:'fresh',entryUri53:'uri:b',sourceUri53:'uri:b'};
{
  const original={...old,sha106:'a'.repeat(64),inside106:false,nameEdited:true,versionEdited:true,version:'Manual'};
  const inside={...fresh,sha106:original.sha106,inside106:true,name:'Title',metadataOrigin:'Metadados internos',version:'2'};
  const migration=planSync([original],[original,inside],false);
  assert.equal(migration.added.length,0);
  assert.equal(migration.updates.length,1);
  assert.equal(migration.updates[0].patch.id,inside.id);
  assert.equal(migration.updates[0].patch.name,undefined);
  assert.equal(migration.updates[0].patch.version,undefined);
  assert.equal(planSync([original],[{...inside,sha106:'b'.repeat(64)}],false).added.length,1);
  assert.equal(planSync([inside],[original],false).updates.length,0);
}
const plan=planSync([old],[changed,fresh,fresh],false);
assert.equal(plan.added.length,1);
assert.equal(plan.updates.length,1);
assert.equal(plan.updates[0].record,old);
assert.equal(old.size,1,'Prévia não deve alterar os registros');
Object.assign(old,plan.updates[0].patch);
assert.equal(old.size,2);
assert.equal(old.id,'old');
assert.equal(old.name,'Personalizado');
assert.equal(old.favorite,true);
assert.equal(old.last,123);
assert.equal(old.cover,'capa');
assert.equal(planSync([old],[changed],false).updates.length,0);
assert.equal(planSync([old],[{...changed,size:10}],true).updates.length,0);
assert.equal(planSync([old],[],false).updates.length,0);
assert.equal(planSync([old],[{...changed,system:'ps1',id:'ps1'}],false).added.length,1);
assert.equal(planSync([{...old,sourceUri53:undefined}],[changed],false).updates.length,0);
console.log('Sincronização SAF: deduplicação, atualização, preservação de dados, buscas parciais e separação por console verificadas.');

const vnRecord={...old,system:'vn',nameEdited:true,versionEdited:true,metadataOrigin:'Metadados internos',version:'Minha',engine:'Ren’Py 7'};
const rechecked={...vnRecord,name:'Original',version:'2',engine:'Ren’Py (automático)'};
assert.equal(planSync([vnRecord],[rechecked],false).updates.length,0);
assert.equal(planSync([vnRecord],[{...rechecked,sourceUri53:'other'}],false).updates.length,0);
const preferred=vm.runInNewContext(source.slice(source.indexOf('function preferredVnEngine('),source.indexOf('function engine10('))+';preferredVnEngine');
const defaultEngine={'engine.default.vn':'Ren’Py 8'};
assert.equal(preferred(vnRecord,defaultEngine),'Ren’Py 7');
assert.equal(preferred(rechecked,defaultEngine),'Ren’Py 8');
assert.equal(preferred({...rechecked,engineEdited:true},defaultEngine),'Ren’Py (automático)');
const dataStart=source.indexOf('// BEGIN native per-game export'),dataEnd=source.indexOf('// END native per-game export',dataStart);
assert.ok(dataStart>=0&&dataEnd>dataStart);
const dataPayload=vm.runInNewContext(source.slice(dataStart,dataEnd)+';nativeGamePayload55',{safeName21:s=>s});
const sample={id:'uri:one',system:'html5',name:'Teste'};
const sys55={id:'html5',brand:'Celular antigo',name:'HTML5 / JavaScript'};
const cfg55={preferences:{x:true}};
const data55=dataPayload(sample,sys55,cfg55);
assert.equal(data55.gameId,sample.id);
assert.equal(data55.console,'HTML5 - JavaScript');
assert.equal(data55.brand,'Celular');
assert.equal(data55.configuration,cfg55);
assert.equal(dataPayload({...sample,demo:true},sys55,cfg55),null);
assert.equal(dataPayload({...sample,system:'ps1'},sys55,cfg55),null);
console.log('Exportação individual: identificação estável, dados por plataforma, exclusão de demonstrações.');

const sourceStart56=source.indexOf('// BEGIN native source check'),sourceEnd56=source.indexOf('// END native source check',sourceStart56);
assert.ok(sourceStart56>=0&&sourceEnd56>sourceStart56);
const batch56=vm.runInNewContext(source.slice(sourceStart56,sourceEnd56)+';sourceBatch56');
const records56=Array.from({length:70},(_,i)=>({id:'g'+i,entryUri53:'content://g'+i}));records56.push({id:'demo',demo:true,entryUri53:'content://demo'},{id:'no-uri'});
const first56=batch56(records56,0);assert.equal(first56.items.length,32);assert.equal(first56.next,32);
const second56=batch56(records56,first56.next);assert.equal(second56.items[0].id,'g32');assert.equal(second56.next,64);
const third56=batch56(records56,second56.next);assert.equal(third56.items.length,6);assert.equal(third56.next,0);
assert.equal(batch56([],0).items.length,0);
console.log('Verificação leve de origens: lotes limitados, rotação e exclusão de demonstrações.');

const autoStart57=source.indexOf('// BEGIN automatic category discovery'),autoEnd57=source.indexOf('// END automatic category discovery',autoStart57);
assert.ok(autoStart57>=0&&autoEnd57>autoStart57);
const due57=vm.runInNewContext(source.slice(autoStart57,autoEnd57)+';autoDue57');
assert.equal(due57(undefined,0,1000),true);
assert.equal(due57(1000,1000,300999),false);
assert.equal(due57(1000,1000,301000),true);
assert.equal(due57(undefined,1000,60999),false);
assert.equal(due57(undefined,1000,61000),true);
console.log('Descoberta automática: intervalo por plataforma e limite global verificados.');
{
  const requests=[],timers=[],records=[];
  let saved=0,now=1000000;
  const bridge={scanGames:(config,request)=>requests.push({config:JSON.parse(config),request})};
  const ctx=vm.createContext({
    classic158:vm.runInNewContext(source.match(/const classic158=.*?;/)[0]+'classic158'),
    systems,games:records,prefs:{},window:{ForjaFolders:bridge},document:{hidden:false,getElementById:()=>null},Date:{now:()=>now},
    bottom:()=>'<button>Arquivos</button>',esc:s=>s,layoutTx14:false,
    page:'home',modal:null,category:null,nativeSerial51:0,sourceRequest56:'',nativeWriting52:false,rootMigrationBusy109:false,
    nativeDataRequest55:'',extractRequest61:'',copyRequest62:'',recoverRequest65:'',storageRequest89:'',
    generalBusy78:false,generalRequest67:'',safeName21:s=>s,save:()=>saved++,toast:()=>{},render:()=>{},
    setTimeout:fn=>{timers.push(fn);return fn},clearTimeout:fn=>{const i=timers.indexOf(fn);if(i>=0)timers.splice(i,1)}
  });
  vm.runInContext(source.slice(identityStart,identityEnd)+source.slice(source.indexOf("  let scanRequest53="),source.indexOf('  const beforeRenderNative57=')),ctx);
  const schedule=()=>vm.runInContext('scheduleAuto57()',ctx);
  schedule();assert.equal(timers.length,0,'A descoberta não deve iniciar sem solicitação');
  ctx.prefs.automaticDiscovery57=true;
  ctx.rootMigrationBusy109=true;schedule();assert.equal(timers.length,0,'Migração deve pausar a busca automática');ctx.rootMigrationBusy109=false;
  schedule();schedule();assert.equal(timers.length,1);timers.shift()();
  const expected158='sg1000 ms md gg cd 32x atari 2600 7800 lynx pce pcecd neo ngp ws coleco intv mini x68 j2me'.split(' ');
  assert.deepEqual(requests[0].config.map(x=>x.id).sort(),['gb','gba','gbc','n64','nes','ps1','rpgm','snes','vn',...expected158].sort());
  assert.ok(requests[0].config.every(x=>x.automatic&&(['vn','rpgm'].includes(x.id)?x.brand==='PC':x.brand===(expected158.includes(x.id)?systems.find(s=>s.id===x.id).brand:x.id==='ps1'?'Sony':'Nintendo'))));
  const game={system:'vn',name:'Pasta',nativeTitle122:'Jogo',uri:'content://test/game',dir:true,
    nativeValidated121:true,files:[{name:'script.rpy',path:'game/script.rpy',uri:'content://test/script',size:20}]};
  const data={groups:[game,game,{...game,archive:true},{...game,nativeValidated121:false}]};
  ctx.window.ForjaNativeScanResult(requests[0].request,data);
  assert.equal(records.length,1);assert.equal(records[0].name,'Jogo');assert.equal(saved,1);
  records[0].name='Título escolhido';records[0].favorite=true;
  schedule();timers.shift()();assert.equal(requests.length,1);
  now+=300001;ctx.page='category';ctx.category='vn';schedule();timers.shift()();
  ctx.window.ForjaNativeScanResult(requests[1].request,data);
  assert.equal(records.length,1);assert.equal(records[0].name,'Título escolhido');assert.ok(records[0].favorite);
  assert.equal(saved,1);
  const remove=vm.runInContext(source.slice(source.indexOf('// BEGIN local removal preferences'),source.indexOf('// END local removal preferences'))+';rememberRemovedGames',ctx);
  remove(new Set([records[0].id]));records.length=0;
  now+=300001;schedule();timers.shift()();
  ctx.window.ForjaNativeScanResult(requests.at(-1).request,data);
  assert.equal(records.length,0,'A busca automática não deve desfazer a remoção manual');
  assert.equal(planSync(records,[{...game,entryUri53:'content://test/script'}],false).added.length,1);
  ctx.document.hidden=true;schedule();assert.equal(timers.length,0);
  ctx.document.hidden=false;ctx.modal={};schedule();assert.equal(timers.length,0);
  console.log('Busca automática .Forja: disparo, reconhecimento, duplicatas, preservação e pausa.');
  ctx.modal=null;ctx.page='home';
  vm.runInContext("scanRequest53='108';scanMode121='forja';scanMinimized108=true",ctx);
  ctx.window.ForjaScanProgress107('108','Identificando',false,3,8);
  assert.equal(vm.runInContext('scanPercent108()',ctx),37);
  ctx.window.ForjaScanProgress107('108','Identificando',false,8,8);
  assert.equal(vm.runInContext('scanPercent108()',ctx),null,'Arquivos restantes ainda precisam ser conferidos');
  ctx.editGame10=null;ctx.ready106=new Set();
  const synced=[];ctx.sync106=g=>synced.push(g.id);
  const verified={...game,sha106:'a'.repeat(64)};
  ctx.window.ForjaScanBatch108('old',[verified]);assert.equal(records.length,0);
  ctx.window.ForjaScanBatch108('108',[verified,verified]);assert.equal(records.length,1);
  ctx.window.ForjaScanBatch108('108',[verified]);assert.equal(records.length,1);
  ctx.window.ForjaNativeScanResult('108',{groups:[{...verified,nativeTitle122:'Título atualizado'}]});
  assert.equal(records[0].name,'Título atualizado');
  assert.deepEqual(synced,[records[0].id]);
  assert.equal(vm.runInContext('!!scanPending108',ctx),true);
  assert.equal(ctx.modal,null,'Busca minimizada não deve abrir modal');
  assert.equal(vm.runInContext('scanRequest53',ctx),'','Resultado concluído não deve bloquear novas operações');
  assert.ok(vm.runInContext('scanBadge108()',ctx).includes('Busca concluída'));
  ctx.window.ForjaNativeScanResult('108',{error:'obsolete'});
  assert.equal(vm.runInContext('scanPending108.data.groups.length',ctx),1);
  ctx.ready106=new Set();ctx.sync106=()=>{};
  ctx.act=a=>{assert.equal(a,'nativeScanImport53');};
  vm.runInContext('openScan108()',ctx);
  assert.equal(vm.runInContext('scanPending108',ctx),null);
  assert.equal(vm.runInContext('scanRequest53',ctx),'');
  assert.equal(records.length,1,'Reabrir resultado não duplica jogo');
  ctx.nativeOriginal38=new Map();ctx.originalKey38=g=>g.id;
  records[0].nameEdited=true;records[0].name='Manual';
  ctx.selected=records[0];ctx.progress106=()=>{};
  let token109;
  bridge.refreshGame109=(system,uri,request)=>{assert.equal(system,'vn');assert.equal(uri,game.uri);token109=request};
  vm.runInContext("startNativeScan53('single109')",ctx);
  ctx.window.ForjaNativeScanResult(token109,{groups:[{...verified,nativeTitle122:'Outro',nativeVersion122:'2'}]});
  assert.equal(records[0].name,'Manual');assert.equal(records[0].version,'2');
  vm.runInContext("startNativeScan53('single109')",ctx);
  ctx.window.ForjaNativeScanResult(token109,{groups:[{...verified,sha106:'d'.repeat(64),nativeVersion122:'3'}]});
  assert.equal(records[0].version,'2','Recusar arquivo trocado');
  vm.runInContext("scanRequest53='109';scanMode121='general';scanPending108=null;scanMinimized108=true",ctx);
  const many=Array.from({length:1500},(_,i)=>({...verified,uri:'content://test/game'+i}));
  ctx.window.ForjaScanFinalChunk108('old',[verified]);
  for(let i=0;i<many.length;i+=64)ctx.window.ForjaScanFinalChunk108('109',many.slice(i,i+64));
  ctx.window.ForjaNativeScanResult('109',{partial:false});
  assert.equal(vm.runInContext('scanPending108.data.groups.length',ctx),1500);
  assert.equal(vm.runInContext('scanChunks108.length',ctx),0);
  assert.equal(ctx.modal,null);
  assert.equal(vm.runInContext('scanRequest53',ctx),'');
  assert.equal(vm.runInContext('scanPending108.mode',ctx),'general');
  // Previous minimized scan is already complete. Explicit scan should reconcile
  // and initiate a new native request, discovering files added since last run.
  vm.runInContext("scanPending108={request:'previous',data:{groups:[{...("+JSON.stringify(verified)+")}]},mode:'forja',added:0};scanRequest53='';",ctx);
  const oldRequestCount=requests.length;
  vm.runInContext("startNativeScan53('forja')",ctx);
  assert.equal(requests.length,oldRequestCount+1);
  const latest=requests.at(-1).request;
  const newGame={...verified,uri:'content://test/new-after-first-scan',sha106:'b'.repeat(64),nativeTitle122:'Novo VN',files:verified.files.map(f=>({...f,uri:'content://test/new-after-first-scan/script'}))};
  ctx.window.ForjaScanBatch108(latest,[verified,newGame]);
  assert.equal(records.length,2);
  assert.equal(records[1].name,'Novo VN');
  ctx.window.ForjaNativeScanResult(latest,{groups:[verified,newGame]});
  assert.equal(records.length,2);
  console.log('Reescaneamento • resultado anterior minimizado, nova leitura e jogo adicionado.');
  console.log('Busca em segundo plano: porcentagem real, lotes verificados, duplicatas, resultado pendente e 1500 registros fragmentados.');
}

// Regression: large library synchronization never queues thousands of native jobs.
{
  const start=source.indexOf('  const writes106=new Map()'),end=source.indexOf('  function details106',start);
  assert.ok(start>=0&&end>start);
  const rows=Array.from({length:1500},(_,i)=>({id:'g'+i,sha106:'sha'})),calls=[],timers=[];
  const ctx=vm.createContext({games:rows,selected:rows.at(-1),scanRequest53:'',document:{hidden:false},rootMigrationBusy109:true,
    gameSession24:()=>false,payload106:g=>g,setTimeout:fn=>{timers.push(fn);return fn;},
    window:{ForjaFolders:{sync106:(json,refresh)=>calls.push(JSON.parse(json).id)}}});
  vm.runInContext(source.slice(start,end),ctx);
  vm.runInContext("for(const g of games)syncQueue108.set(g.id,{sha:g.sha106,refresh:false});scheduleSync108()",ctx);
  assert.equal(timers.length,0,'Migração deve pausar a sincronização');ctx.rootMigrationBusy109=false;vm.runInContext('scheduleSync108()',ctx);
  timers.shift()();
  assert.equal(calls.length,1);assert.equal(calls[0],'g1499');
  ctx.window.ForjaSyncFailed108('other','sha');
  assert.equal(vm.runInContext('!!syncActive108',ctx),true);
  ctx.window.ForjaSyncFailed108('g1499','sha');
  vm.runInContext("syncQueue108.get('g1040').visible=true",ctx);
  timers.shift()();
  assert.equal(calls[1],'g1040','Capas visíveis têm prioridade na reabertura');
  const handler=source.slice(source.indexOf('  window.ForjaSync106='),source.indexOf('  function progress106('));
  Object.assign(ctx,{libraryDirtyCovers109:new Set(),external106:new Map(),modal:null,layoutTx14:false,render:()=>{}});
  vm.runInContext(handler,ctx);
  ctx.window.ForjaSync106('g1040','sha',{'1x1':'preview'}, {},false,false);
  assert.equal(ctx.external106.get('g1040')['1x1'],'preview');
  assert.equal(ctx.window.hasVault150('g1040'),false);
  assert.equal(calls.length,2);assert.equal(vm.runInContext('syncQueue108.size',ctx),1498);
  console.log('Sincronização: fila de 1500 jogos, prioridade, um pedido ativo, respostas obsoletas ignoradas.');
}
{
  const start=source.indexOf('function originalKey38'),end=source.indexOf('const oldCover38',start);
  const ctx=vm.createContext({external106:new Map([['g',{'1x1':'square'}]]),nativeOriginal38:new Map(),coverUrls38:{},coverRecords38:{},
    coverKey38:(id,s)=>id+s,coverValid:v=>v==='original',shape38:()=> '4x3'});
  vm.runInContext(source.slice(start,end),ctx);
  assert.equal(vm.runInContext("coverSrc38({id:'g',cover:'original'},'1x1')",ctx),'square');
  assert.equal(vm.runInContext("bestCover38({id:'g',cover:'original'})",ctx),'original');
  assert.equal(vm.runInContext("coverSrc38({id:'g',cover:'original'},'3x4')",ctx),'original');
  assert.equal(vm.runInContext("coverSrc38({id:'g'},'4x3')",ctx),'');
  vm.runInContext("nativeOriginal38.set(originalKey38({id:'g',sha106:'a'}),'preview')",ctx);
  assert.equal(vm.runInContext("coverSrc38({id:'g',sha106:'a'},'4x3')",ctx),'preview');
  assert.equal(vm.runInContext("coverSrc38({id:'g',sha106:'a'},'1x1')",ctx),'square');
  assert.equal(vm.runInContext("coverSrc38({id:'g',sha106:'b'},'4x3')",ctx),'');
  ctx.coverUrls38.g1x1='local';ctx.coverRecords38.g1x1={external108:false};
  assert.equal(vm.runInContext("coverSrc38({id:'g',cover:'original'},'1x1')",ctx),'square','A capa externa tem prioridade sobre uma cópia privada antiga');
  ctx.external106.set('g',{});
  assert.equal(vm.runInContext("coverSrc38({id:'g',cover:'original'},'1x1')",ctx),'local','Capa legada ainda não migrada permanece recuperável');
  ctx.external106.set('g',{'1x1':'square'});
  ctx.coverRecords38.g1x1.external108=true;
  assert.equal(vm.runInContext("coverSrc38({id:'g',cover:'original'},'1x1')",ctx),'square');
  ctx.external106.set('g',{capa:'general','1x1':'specific'});
  for(const shape of ['1x1','3x4','4x3'])
    assert.equal(ctx.coverSrc38({id:'g',cover:'original'},shape),shape==='1x1'?'specific':'general');
  ctx.external106.set('g',{});
  assert.equal(vm.runInContext("coverSrc38({id:'g',cover:'original'},'1x1')",ctx),'original');
  console.log('Capas: proporções independentes, prioridade externa, recuperação legada e remoção externa.');
}

{
  const start=source.indexOf('  const migratingCovers147='),end=source.indexOf('  window.ForjaSync106=',start);
  assert.ok(start>=0&&end>start);
  const blob=new Blob(['legacy']),calls=[],game={id:'g',sha106:'sha'};
  const ctx=vm.createContext({Blob,game,console,coverSlots38:[['1x1'],['3x4'],['4x3'],['capa']],
    coverRecords38:{'g|1x1':{blob,external108:false},'g|3x4':{blob,external108:false},'g|4x3':{blob,external108:true},'g|capa':{blob,external108:false}},
    coverRecordKey38:(g,shape)=>g.id+'|'+shape,
    window:{writeExternal106:async(g,shape,record)=>{calls.push([shape,record.onlyMissingShape147]);return shape==='3x4';}},
    storeCovers38:async next=>{ctx.coverRecords38=next;},sync106:()=>{}});
  vm.runInContext(source.slice(start,end),ctx);
  await vm.runInContext("migrateCovers147(game,{'1x1':'manual','4x3':'synced'})",ctx);
  assert.deepEqual(calls,[['3x4',true],['capa',true]]);
  assert.ok(ctx.coverRecords38['g|1x1'],'Conflito privado antigo preservado');
  assert.ok(ctx.coverRecords38['g|capa'],'Falha de gravação preserva o original');
  assert.ok(!ctx.coverRecords38['g|3x4']&&!ctx.coverRecords38['g|4x3'],'Só elimina cópias após confirmação externa');
  console.log('Migração de capas: não sobrescreve arquivos manuais, preserva falhas e descarta apenas cópias confirmadas.');
}

const restoreStart58=source.indexOf('// BEGIN individual restore validation'),restoreEnd58=source.indexOf('// END individual restore validation',restoreStart58);
assert.ok(restoreStart58>=0&&restoreEnd58>restoreStart58);
const restore58=vm.runInNewContext(source.slice(restoreStart58,restoreEnd58)+';validateRestore58');
const game58={id:'one',system:'n64'},config58={gameId:'one',preferences:{'game:one|audio':true},configuration:{'layout:game:one|n64':[]},mappings:{},controlStyles:{},combos:[]};
const backup58={format:'forja-game-config',version:1,gameId:'one',system:'n64',configuration:config58};
assert.equal(restore58(backup58,game58),config58);
assert.equal(restore58(backup58,{id:'two',system:'n64'}),null);
assert.equal(restore58({...backup58,system:'ps1'},game58),null);
assert.equal(restore58({...backup58,configuration:{...config58,preferences:{'global|audio':false}}},game58),null);
assert.equal(restore58({...backup58,configuration:{...config58,preferences:{'game:two|audio':false}}},game58),null);
assert.equal(restore58({...backup58,configuration:{...config58,combos:{}}},game58),null);
assert.equal(restore58({...backup58,configuration:{...config58,mappings:JSON.parse('{"game:one|key":{"__proto__":{}}}')}},game58),null);
console.log('Restauração: identidade, escopo individual, formato e chaves perigosas verificados.');

const snapshotStart59=source.indexOf('// BEGIN local snapshot scheduling'),snapshotEnd59=source.indexOf('// END local snapshot scheduling',snapshotStart59);
assert.ok(snapshotStart59>=0&&snapshotEnd59>snapshotStart59);
const snapshot59=vm.runInNewContext(source.slice(snapshotStart59,snapshotEnd59)+';localSnapshot59',{nativeGamePayload55:dataPayload,validateRestore58:restore58});
const platform59={id:'n64',brand:'Nintendo',name:'Nintendo 64'};
const json59=snapshot59(game58,platform59,config58,null);
assert.ok(json59);
assert.equal(snapshot59(game58,platform59,config58,json59),null);
assert.equal(snapshot59({...game58,demo:true},platform59,config58,null),null);
assert.equal(snapshot59(game58,platform59,{...config58,gameId:'wrong'},null),null);
console.log('Cópia automática local: validação de escopo e eliminação de gravações repetidas.');

const zipStart60=source.indexOf('// BEGIN native ZIP recognition'),zipEnd60=source.indexOf('// END native ZIP recognition',zipStart60);
assert.ok(zipStart60>=0&&zipEnd60>zipStart60);
const evidenceStart60=source.indexOf('  function vnIndex53('),evidenceEnd60=source.indexOf('  // BEGIN native ZIP recognition',evidenceStart60);
const identifyStart60=source.indexOf('function identify10('),identifyEnd60=source.indexOf('let candidate10=',identifyStart60);
assert.ok(evidenceStart60>=0&&identifyStart60>=0&&identifyEnd60>identifyStart60);
const archive60=vm.runInNewContext(source.slice(identifyStart60,identifyEnd60)+source.slice(evidenceStart60,evidenceEnd60)+source.slice(zipStart60,zipEnd60)+';archiveCandidate60');
const zip60={archive:true,uri:'content://package',name:'Game.zip',archiveSize:12,files:[{name:'game.z64',path:'game.z64',size:42}]};
const n64zip60={id:'n64',ext:['n64','v64','z64']};
const found60=archive60(zip60,n64zip60);
assert.equal(found60.length,1);assert.equal(found60[0].entryUri53,zip60.uri);assert.equal(found60[0].archiveMember60,'game.z64');assert.equal(found60[0].size,12);assert.equal(found60[0].unpackedSize60,42);
const multi60=archive60({...zip60,files:[...zip60.files,{name:'two.z64',path:'two.z64',size:90}]},n64zip60);
assert.equal(multi60.length,2);assert.equal(multi60[0].unpackedSize60,42);assert.equal(multi60[1].unpackedSize60,90);assert.equal(multi60[1].fileCount,1);
assert.equal(archive60({...zip60,files:[...zip60.files,{name:'readme.txt',path:'readme.txt',size:100}]},n64zip60)[0].unpackedSize60,42);
assert.equal(archive60({...zip60,files:[{name:'other.txt',path:'other.txt'}]},n64zip60).length,0);
const disc60=archive60({...zip60,files:[{name:'a.cue',path:'a.cue'},{name:'a.bin',path:'a.bin'}]},{id:'ps1',ext:['cue','bin']});
assert.equal(disc60.length,1);assert.equal(disc60[0].archiveMember60,'a.cue');
const rpgZip60={...zip60,files:['Game/index.html','Game/js/rpg_core.js','Game/data/System.json'].map(path=>({name:path.split('/').pop(),path,size:5}))};
assert.equal(archive60(rpgZip60,{id:'rpgm',ext:[]})[0].archiveMember60,'Game/index.html');
assert.equal(archive60({...rpgZip60,files:rpgZip60.files.slice(0,2)},{id:'rpgm',ext:[]}).length,0);
const vnFiles120=paths=>paths.map(path=>({name:path.split('/').pop(),path,size:50}));
const vnZip120=paths=>archive60({...zip60,files:vnFiles120(paths)},{id:'vn',ext:[]});
assert.equal(vnZip120(['game/script.rpy','game/options.rpy','game/screens.rpy'])[0].archiveMember60,'game/script.rpy');
assert.equal(vnZip120(['script.rpyc','options.rpyc','gui.rpy'])[0].archiveMember60,'script.rpyc');
assert.equal(vnZip120(['Wrapper/renpy/common/00start.rpy','Wrapper/game/script.rpy','Wrapper/game/options.rpy','Wrapper/game/screens.rpy'])[0].archiveMember60,'Wrapper/game/script.rpy');
assert.equal(vnZip120(['game/data.rpa','renpy/__init__.py','start.sh'])[0].archiveMember60,'game/data.rpa');
assert.equal(vnZip120(['game/script.rpy','game/options.rpy','game/story.rpy'])[0].archiveMember60,'game/script.rpy');
assert.equal(vnZip120(['game/script.rpy','game/options.rpy']).length,0);
assert.equal(vnZip120(['game/data.rpa']).length,0);
const scanStart120=source.indexOf('  function scanCandidate53('),scanEnd120=source.indexOf('  window.ForjaScanFinalChunk108=',scanStart120);
assert.ok(scanStart120>=0&&scanEnd120>scanStart120);
const scan120=vm.runInNewContext(source.slice(identityStart,identityEnd)+source.slice(identifyStart60,identifyEnd60)+source.slice(evidenceStart60,evidenceEnd60)+source.slice(zipStart60,zipEnd60)+source.slice(scanStart120,scanEnd120)+';scanCandidate53',{systems:[{id:'vn',ext:[]}]});
const local120=scan120({system:'vn',dir:true,uri:'content://game',name:'VN',files:vnFiles120(['script.rpy','options.rpy','screens.rpy']).map(f=>({...f,uri:'content://game/'+f.path}))});
assert.equal(local120.length,1);assert.equal(local120[0].entry,'script.rpy');assert.equal(local120[0].sourceUri53,'content://game');
const native120={system:'vn',dir:true,uri:'content://game',name:'VN',nativeValidated121:true,files:[{name:'script.rpy',path:'script.rpy',uri:'content://game/script.rpy',size:50}]};
assert.equal(scan120(native120)[0].size,null);assert.equal(scan120({...native120,bytes106:3145728,count106:12})[0].size,3145728);assert.equal(scan120({...native120,bytes106:3145728,count106:12})[0].fileCount,12);
console.log('ZIP e pastas: reconhecimento RenPy sem exigir a pasta renpy, entrada real do jogo e rejeição de evidências insuficientes.');

const extractStart61=source.indexOf('// BEGIN extract result binding'),extractEnd61=source.indexOf('// END extract result binding',extractStart61);
assert.ok(extractStart61>=0&&extractEnd61>extractStart61);
const bind61=vm.runInNewContext(source.slice(identityStart,identityEnd)+source.slice(extractStart61,extractEnd61)+';bindExtract61');
const game61=found60[0],expected61={id:game61.id,uri:game61.sourceUri53,member:game61.archiveMember60};
const result61={root:'game-12345678-1234-1234-1234-123456789abc',member:expected61.member,bytes:42,files:1};
assert.equal(bind61(game61,{...expected61,id:'other'},result61),false);
assert.equal(bind61(game61,expected61,{...result61,root:'../other'}),false);
assert.equal(bind61(game61,expected61,result61),true);
assert.equal(game61.extractedRoot61,result61.root);
assert.equal(game61.entryUri53,expected61.uri);
const catalogGame61={...game61,name:'Arquivo',version:'',system:'n64'};
const catalogResult61={...result61,sha106:'a'.repeat(64),nativeTitle122:'Título original',nativeVersion122:'1.2',catalog108:true,gameBytes108:42};
assert.equal(bind61(catalogGame61,expected61,catalogResult61),true);assert.equal(catalogGame61.name,'Título original');assert.equal(catalogGame61.version,'1.2');assert.equal(catalogGame61.extractedGameBytes108,42);
assert.equal(bind61({...catalogGame61,nameEdited:true,versionEdited:true},expected61,{...catalogResult61,nativeTitle122:'Outro',nativeVersion122:'2'}),true);
const edited61={...catalogGame61,name:'Meu título',version:'Minha versão',nameEdited:true,versionEdited:true};bind61(edited61,expected61,catalogResult61);assert.equal(edited61.name,'Meu título');assert.equal(edited61.version,'Minha versão');
const sizeStart108=source.indexOf('function size106('),sizeEnd108=source.indexOf('const external106=',sizeStart108);
const size108=vm.runInNewContext(source.slice(sizeStart108,sizeEnd108)+';size106',{esc:String});
assert.equal(size108({size:null}),'Tamanho desconhecido');assert.equal(size108({size:42}),'42 B');assert.ok(size108(catalogGame61).includes('42 B do jogo'));
console.log('Vínculo de extração: identidade, origem e referência original preservadas.');

const copyStart62=source.indexOf('// BEGIN extracted copy lifecycle'),copyEnd62=source.indexOf('// END extracted copy lifecycle',copyStart62);
assert.ok(copyStart62>=0&&copyEnd62>copyStart62);
const copy62=vm.runInNewContext(source.slice(copyStart62,copyEnd62)+';copyResult62');
const expected62={id:game61.id,root:game61.extractedRoot61,uri:game61.sourceUri53,member:game61.extractedEntry61};
assert.equal(copy62(game61,{...expected62,root:'other'},{status:'removed'}),false);
assert.equal(copy62(game61,expected62,{status:'incomplete'}),false);
assert.equal(copy62(game61,expected62,{status:'missing'}),true);
assert.equal(game61.extractedRoot61,undefined);
assert.equal(game61.sourceUri53,expected62.uri);
console.log('Gerenciamento de cópia: vínculo, recuperação de referência ausente e preservação de origem.');

const progressStart63=source.indexOf('// BEGIN extraction progress'),progressEnd63=source.indexOf('// END extraction progress',progressStart63);
assert.ok(progressStart63>=0&&progressEnd63>progressStart63);
const percentage63=vm.runInNewContext(source.slice(progressStart63,progressEnd63)+';progressValue63');
assert.equal(percentage63(5,10),50);assert.equal(percentage63(0,0),null);assert.equal(percentage63(15,10),100);assert.equal(percentage63(-1,10),0);
console.log('Progresso da extração: percentuais limitados e tamanho desconhecido.');

const versionStart64=source.indexOf('// BEGIN archive source version'),versionEnd64=source.indexOf('// END archive source version',versionStart64);
assert.ok(versionStart64>=0&&versionEnd64>versionStart64);
const version64=vm.runInNewContext(source.slice(versionStart64,versionEnd64)+';archiveVersion64');
const ver64={extractedRoot61:'copy',extractedUri64:'uri',sourceUri53:'uri',extractedEntry61:'game.z64',archiveMember60:'game.z64',extractedSourceSize64:10,size:10,extractedSourceModified64:20,archiveModified64:20};
assert.equal(version64(ver64),'same');
assert.equal(version64({...ver64,archiveModified64:21}),'changed');
assert.equal(version64({...ver64,size:11}),'changed');
assert.equal(version64({...ver64,sourceUri53:'other'}),'changed');
assert.equal(version64({...ver64,archiveMember60:'other.z64'}),'changed');
assert.equal(version64({...ver64,archiveModified64:0}),'unknown');
assert.equal(version64({}),'none');
console.log('Versão de ZIP: origem, entrada, data, tamanho e metadados desconhecidos.');

const rotationStart65=source.indexOf('// BEGIN global discovery rotation'),rotationEnd65=source.indexOf('// END global discovery rotation',rotationStart65);
assert.ok(rotationStart65>=0&&rotationEnd65>rotationStart65);
const rotate65=vm.runInNewContext(source.slice(rotationStart65,rotationEnd65)+';nextDiscovery65');
const platforms65=[{id:'a'},{id:'b'},{id:'c'}],seen65=new Map([['a',1000]]);
assert.equal(rotate65(platforms65,seen65,0,0,100000).sys.id,'b');
assert.equal(rotate65(platforms65,seen65,2,0,100000).next,0);
assert.equal(rotate65(platforms65,seen65,0,99999,100000),null);
const liveStart65=source.indexOf('// BEGIN live archive metadata'),liveEnd65=source.indexOf('// END live archive metadata',liveStart65);
assert.ok(liveStart65>=0&&liveEnd65>liveStart65);
const helpers65=vm.runInNewContext(source.slice(liveStart65,liveEnd65)+';({sourceVersion65,canRecover65})');
const record65={archiveMember60:'game.z64',entryUri53:'uri',size:10,archiveModified64:20};
assert.equal(helpers65.sourceVersion65(record65,{uri:'uri',status:'available',size:10,modified:20}),'same');
assert.equal(helpers65.sourceVersion65(record65,{uri:'uri',status:'available',size:11,modified:20}),'changed');
assert.equal(helpers65.sourceVersion65(record65,{uri:'other',status:'available',size:11}),'unknown');
assert.equal(helpers65.canRecover65(record65,{member:'game.z64',archiveSize:10,archiveModified:20}),true);
assert.equal(helpers65.canRecover65(record65,{member:'game.z64',archiveSize:10,archiveModified:21}),false);
assert.equal(helpers65.canRecover65({...record65,extractedRoot61:'old'},{member:'game.z64',archiveSize:10,archiveModified:20}),false);
console.log('Biblioteca global: rotação, intervalo e recuperação de cópia da versão correspondente.');

const coverStart66=source.indexOf('// BEGIN native cover selection'),coverEnd66=source.indexOf('// END native cover selection',coverStart66);
assert.ok(coverStart66>=0&&coverEnd66>coverStart66);
const covers66=vm.runInNewContext(source.slice(coverStart66,coverEnd66)+';coverImportPlan66');
const g66={id:'game',system:'n64'},c66={shape:'3x4',ext:'jpg',width:300,height:400,base64:'YQ=='};
assert.equal(covers66(g66,g66,[c66]).length,1);
assert.equal(covers66(g66,g66,['capa','1x1','3x4','4x3'].map(shape=>({...c66,shape}))).length,4);
assert.equal(covers66(g66,g66,[c66,c66]).length,1);
assert.equal(covers66(g66,{id:'other',system:'n64'},[c66]).length,0);
assert.equal(covers66(g66,g66,[{...c66,shape:'other'},{...c66,width:900},{...c66,ext:'svg'}]).length,0);
console.log('Capas SAF: identidade, proporções, dimensões e formatos permitidos.');

const generalStart67=source.indexOf('// BEGIN general backup validation'),generalEnd67=source.indexOf('// END general backup validation',generalStart67);
assert.ok(generalStart67>=0&&generalEnd67>generalStart67);
const general67=vm.runInNewContext(source.slice(generalStart67,generalEnd67)+';validateGeneral67');
const backup67={games:[{id:'a',name:'Game',system:'n64',favorite:true,last:10,playCount:1}],prefs:{'global|Aparência|Tema':'Escuro'},v4:{configs:{},profiles:{}}};
assert.equal(general67(backup67,['n64']),true);
assert.equal(general67({...backup67,games:[...backup67.games,...backup67.games]},['n64']),false);
assert.equal(general67({...backup67,games:[{...backup67.games[0],system:'other'}]},['n64']),false);
assert.equal(general67({...backup67,prefs:JSON.parse('{"__proto__":{"polluted":true}}')},['n64']),false);
assert.equal(general67({...backup67,v4:{configs:[]}},['n64']),false);
assert.equal(general67({...backup67,games:[{...backup67.games[0],playCount:-1}]},['n64']),false);
console.log('Backup geral: identidade, duplicatas, escopos estruturais, metadados e chaves perigosas.');

const resetStart68=source.indexOf('// BEGIN scoped configuration reset'),resetEnd68=source.indexOf('// END scoped configuration reset',resetStart68);
assert.ok(resetStart68>=0&&resetEnd68>resetStart68);
const reset68=vm.runInNewContext(source.slice(resetStart68,resetEnd68)+';resetScope68');
const state68={preferences:{'global|A|T':1,'console:n64|A|T':2,'game:a|A|T':3,'game:ab|A|T':4,'physical.players50':{}},configuration:{'game:a':true,'layout:game:a|n64':[],'layout:console:n64|n64':[]},mappings:{'game:a|Jogador 1|A':['Z'],'global|Jogador 1|A':['X']},styles:{'game:a|n64':{}},combos:{'game:a':[1],'console:n64':[2]},activeProfiles:{'game:a':'foo'},profiles:{'game:a':{foo:{}}}};
assert.equal(reset68('game:a',state68),true);
assert.equal(state68.preferences['game:a|A|T'],undefined);
assert.equal(state68.preferences['game:ab|A|T'],4);
assert.equal(state68.preferences['console:n64|A|T'],2);
assert.equal(state68.configuration['layout:game:a|n64'],undefined);
assert.ok(state68.configuration['layout:console:n64|n64']);
assert.ok(state68.profiles['game:a']);
assert.equal(state68.activeProfiles['game:a'],undefined);
assert.equal(reset68('console:n64',state68),true);
assert.equal(state68.preferences['global|A|T'],1);
assert.equal(reset68('global',state68),true);
assert.ok(state68.preferences['physical.players50']);
assert.equal(state68.preferences['game:ab|A|T'],4);
assert.equal(reset68('all',state68),false);
const prefStart68=source.indexOf('function prefValue4('),prefEnd68=source.indexOf('function scopedBar4(',prefStart68);
const prefContext68={prefs:{'global|A|T':true,'console:n64|A|T':false,'game:a|A|N':0},scope4:'game',page:'A',scopeKey4:()=> 'game:a',system4:()=> 'n64'};
const inherited68=vm.runInNewContext(source.slice(prefStart68,prefEnd68)+';prefValue4',prefContext68);
assert.equal(inherited68('T',true),false);
assert.equal(inherited68('N',100),0);
delete prefContext68.prefs['console:n64|A|T'];assert.equal(inherited68('T',false),true);
console.log('Configurações: isolamento dos três níveis, perfis preservados, herança e valores falsos/zero.');

const padsStart69=source.indexOf('// BEGIN native gamepad snapshot'),padsEnd69=source.indexOf('// END native gamepad snapshot',padsStart69);
assert.ok(padsStart69>=0&&padsEnd69>padsStart69);
const normalize69=vm.runInNewContext(source.slice(padsStart69,padsEnd69)+';normalizePads69');
const pad69={index:3,id:'USB pad',descriptor:'device',buttons:Array.from({length:17},()=>({pressed:false,value:0})),axes:[-2,0,3,0]};
const normalized69=normalize69([pad69,pad69,{...pad69,index:4,buttons:[]}]);
assert.equal(normalized69.length,1);assert.equal(normalized69[0].axes[0],-1);assert.equal(normalized69[0].axes[2],1);
assert.equal(normalized69[0].descriptor,'device');assert.equal(normalize69(null).length,0);
console.log('Gamepad Android: snapshot, deduplicação, limites de eixos e formato padrão.');

const virtualStart70=source.indexOf('// BEGIN virtual input math'),virtualEnd70=source.indexOf('// END virtual input math',virtualStart70);
assert.ok(virtualStart70>=0&&virtualEnd70>virtualStart70);
const virtual70=vm.runInNewContext(source.slice(virtualStart70,virtualEnd70)+';({virtualVector70,virtualDirections70,virtualDelta70})');
assert.equal(JSON.stringify(virtual70.virtualVector70(.05,.05)),'[0,0]');
assert.ok(Math.abs(Math.hypot(...virtual70.virtualVector70(2,2))-1)<1e-9);
assert.equal(JSON.stringify(virtual70.virtualDirections70(.8,-.8)),'["→","↑"]');
assert.equal(JSON.stringify(virtual70.virtualDirections70(.01,.01)),'[]');
assert.equal(JSON.stringify(virtual70.virtualDelta70(['←','↑'],['→','↑'])),JSON.stringify({release:['←'],press:['→']}));
assert.equal(JSON.stringify(virtual70.virtualDelta70(['A'],[])),JSON.stringify({release:['A'],press:[]}));
console.log('Controles virtuais: zona morta, normalização, diagonais, transições e soltura.');

const comboStart71=source.indexOf('// BEGIN combo and keyboard validation'),comboEnd71=source.indexOf('// END combo and keyboard validation',comboStart71);
assert.ok(comboStart71>=0&&comboEnd71>comboStart71);
const c71=vm.runInNewContext(source.slice(comboStart71,comboEnd71)+';({comboSpec71,keyboardMatches71,comboFor71})');
const allowed71=['A','B','X','Y','Z','↑','↓'];
const spec71={target:'Z',mode:'Simultâneo',inputs:['A','B'],delay:80};
assert.equal(c71.comboSpec71(spec71,allowed71).inputs.length,2);
assert.equal(c71.comboSpec71({...spec71,inputs:['A','Z']},allowed71),null);
assert.equal(c71.comboSpec71({...spec71,inputs:['A','B','X','Y','↑','↓','B']},allowed71),null);
assert.equal(c71.comboSpec71({...spec71,mode:'Sequencial (ordem estrita)',inputs:['A','A'],delay:0},allowed71).inputs.length,2);
assert.equal(c71.comboFor71('Z',['game:a','global'],{'global':[spec71]},allowed71).target,'Z');
assert.equal(c71.keyboardMatches71(['KeyA','Button 0'],'KeyA','a'),true);
assert.equal(c71.keyboardMatches71(['Button 0'],'Button 0','Button 0'),false);
console.log('Combos e teclado: compatibilidade, limite, recursão, herança, repetição sequencial e correspondência.');

const mixed72={target:'Z',mode:'Misto',inputs:['↑','A','B','X','Y'],joins:[false,false,true,true],delay:80};
const mixedSpec72=c71.comboSpec71(mixed72,allowed71);
assert.equal(JSON.stringify(mixedSpec72.stages),'[["↑"],["A"],["B","X","Y"]]');
assert.equal(c71.comboSpec71({...mixed72,joins:[true]},allowed71),null);
assert.equal(JSON.stringify(c71.comboSpec71({...spec71,inputs:['A','A']},allowed71).stages),'[["A"]]');
assert.equal(JSON.stringify(c71.comboSpec71({...spec71,mode:'Sequencial (ordem estrita)',inputs:['A','A']},allowed71).stages),'[["A"],["A"]]');
console.log('Combos mistos: grupos simultâneos, ordem estrita, repetição e validação de ligações.');

const ms73=source.indexOf('// BEGIN mouse state'),me73=source.indexOf('// END mouse state',ms73);
assert.ok(ms73>=0&&me73>ms73);
const release73=vm.runInNewContext(source.slice(ms73,me73)+';mouseRelease73');
const held73=new Map([['1:0',{id:1,button:0}],['1:2',{id:1,button:2}],['2:0',{id:2,button:0}]]);
assert.equal(release73(held73,1,0).length,1);assert.equal(held73.size,2);
assert.equal(release73(held73,1,0).length,0);assert.equal(release73(held73,1).length,1);
assert.equal(release73(held73).length,1);assert.equal(held73.size,0);
console.log('Mouse: soltura individual, cancelamento por ponteiro e limpeza global.');

// Rodada 3F: isolated regression checks for all three control areas.
function controlHelper74(begin,end,name){
 const a=source.indexOf(begin),b=source.indexOf(end,a);assert.ok(a>=0&&b>a);
 return vm.runInNewContext(source.slice(a,b)+';'+name);
}
const appearance74=controlHelper74('// BEGIN profile appearance isolation','// END profile appearance isolation','applyProfileAppearance74');
const pref74={'global|Aparência dos controles|Estilo de botões':'Branco','console:n64|Aparência dos controles|Estilo de botões':'Dourado','console:n64|Aparência dos controles|Modelo de joystick':'2','console:n64|Aparência dos controles|Opacidade dos botões (%)':70};
appearance74(pref74,'console:n64',{'Modelo de direcional':'3'});
assert.equal(pref74['console:n64|Aparência dos controles|Estilo de botões'],undefined);assert.equal(pref74['console:n64|Aparência dos controles|Modelo de joystick'],undefined);assert.equal(pref74['global|Aparência dos controles|Estilo de botões'],'Branco');assert.equal(pref74['console:n64|Aparência dos controles|Opacidade dos botões (%)'],70);assert.equal(pref74['console:n64|Aparência dos controles|Modelo de direcional'],'3');
const drag74=controlHelper74('// BEGIN editor drag bounds','// END editor drag bounds','editorDrag74');
assert.equal(drag74(50,50,1,1,100,100),null);assert.equal(drag74(50,50,10,10,0,100),null);assert.equal(JSON.stringify(drag74(50,50,-100,100,100,100)),'[0,100]');
const assign74=controlHelper74('// BEGIN multiplayer stable assignment','// END multiplayer stable assignment','assignPads74');
const pads74=[{index:1,descriptor:'same'},{index:2,descriptor:'same'},{index:3,descriptor:'third'},{index:4,descriptor:'fourth'}], amb74=new Set();
let result74=assign74(pads74,{},new Map(),amb74);
assert.equal(result74.size,4);assert.equal(result74.get(2),2);
const prior74=new Map(pads74.map(p=>['android|'+p.descriptor+'|'+p.index,result74.get(p.index)]));
result74=assign74(pads74.slice(1),{},prior74,amb74);assert.equal(result74.get(2),2);assert.equal(result74.get(3),3);
result74=assign74(pads74.slice(1),{1:'android|same|1',2:'android|same|2'},new Map(),amb74);assert.equal(result74.get(2),2);assert.ok(![...result74.values()].includes(1));
result74=assign74(pads74,{1:'android|same',2:'off'},new Map(),amb74);assert.ok(!result74.has(1)&&!result74.has(2));assert.ok(![...result74.values()].includes(2));
console.log('Perfis, editor e multiplayer: herança de aparência, limites de arrasto, quatro jogadores e identidade de controles.');

assert.equal(JSON.stringify(drag74(50,50,0,0,100,100,true)),'[50,50]','Arrasto já iniciado pode retornar à origem');
const release75=controlHelper74('// BEGIN gamepad release state','// END gamepad release state','padReleaseEvents75');
const events75=release75(9,{player:3,held:['A','B'],axesCount:4});
assert.equal(events75.length,4);assert.equal(events75[0].player,3);assert.equal(events75[0].pressed,false);assert.equal(JSON.stringify(events75[2].axes),'[0,0,0,0]');assert.equal(events75[3].type,'cancel-device');assert.equal(release75(9,{held:['A']}).length,0);
console.log('Controles: retorno do arrasto à origem e soltura/neutralização individual do gamepad.');

const versions76=controlHelper74('// BEGIN backup version selection','// END backup version selection','backupVersions76');
const name76='backup-1760000000000-12345678-1234-1234-1234-123456789abc.json',new76=name76.replace('1760000000000','1760000000001');
const large76=name76.replace('1760000000000','1760000000002'),max76=name76.replace('1760000000000','1760000000003'),over76=name76.replace('1760000000000','1760000000004');
const list76=versions76([{filename:name76,size:100},{filename:new76,size:200},{filename:name76,size:100},{filename:'../'+name76,size:10},{filename:large76,size:9*1024*1024},{filename:max76,size:32*1024*1024},{filename:over76,size:32*1024*1024+1}]);
assert.equal(list76.length,4);assert.equal(list76[0].filename,max76);assert.equal(list76[1].filename,large76);assert.equal(list76[2].filename,new76);assert.equal(versions76(null).length,0);
assert.equal(versions76([{filename:large76,size:9*1024*1024}],8*1024*1024).length,0);
console.log('Versões de backup: nomes seguros, ordenação, duplicatas e limites.');

const gameList77=controlHelper74('// BEGIN individual version selection','// END individual version selection','gameVersionsList77');
const old77=name76.replace('backup-','config-'),new77=new76.replace('backup-','config-');
assert.equal(gameList77([{filename:old77,size:100},{filename:new77,size:200},{filename:old77,size:100}]).length,1);assert.equal(gameList77([{filename:old77,size:100},{filename:new77,size:200}])[0].filename,new77);assert.equal(gameList77([{filename:'../'+old77,size:100},{filename:old77,size:999999}]).length,0);assert.equal(gameList77(Array.from({length:60},(_,i)=>({filename:old77.replace('1760000000000',String(1760000000000+i)),size:100}))).length,50);
console.log('Versões individuais: seleção cronológica, rejeição de duplicatas, limites e nomes seguros.');

const manifest78=controlHelper74('// BEGIN portable backup manifest','// END portable backup manifest','backupCoverPlan78');
const due78=controlHelper74('// BEGIN portable backup manifest','// END portable backup manifest','automaticBackupDue78');
const row78={id:'a',shape:'3x4',ext:'png',base64:'YWJj'};
assert.equal(manifest78(backup67,[row78]).length,1);assert.equal(manifest78(backup67,[row78,row78]),null);assert.equal(manifest78(backup67,[{...row78,id:'other'}]),null);assert.equal(manifest78(backup67,[{...row78,ext:'svg'}]),null);assert.equal(manifest78(backup67,[{...row78,base64:'../!'}]),null);assert.equal(due78(false,0,100000000),false);assert.equal(due78(true,100000000,100000001),false);assert.equal(due78(true,100000000,186400000),true);
console.log('Backup completo: manifesto de capas, identidade, duplicatas, formatos e intervalo automático.');

const recovery80=controlHelper74('// BEGIN restore recovery decision','// END restore recovery decision','restoreRecovery80');
assert.equal(recovery80(null,'old'),'none');assert.equal(recovery80({target:'new',previous:{}},'new'),'commit');assert.equal(recovery80({target:'new',previous:{}},'old'),'rollback');assert.equal(recovery80({target:'new',previous:{}},null),'rollback');assert.throws(()=>recovery80({target:'new',previous:[]},'new'));
console.log('Restauração interrompida: decisão de confirmar ou reverter antes de inicializar.');

const bigGame81={id:'big',sourceUri53:'uri',archiveMember60:'game.bin'};
assert.equal(bind61(bigGame81,{id:'big',uri:'uri',member:'game.bin'},{root:'game-12345678-1234-1234-1234-123456789abc',member:'game.bin',bytes:5*1024*1024*1024,files:4000}),true);
console.log('ZIP grande: vínculo com tamanho superior a 4 GiB sem truncamento.');

const extractableTest82=controlHelper74('// BEGIN extraction queue','// END extraction queue','extractionQueue82');
const sample82={id:'a',sourceUri53:'uri',archiveMember60:'game.bin',archive:'game.zip'};
assert.equal(JSON.stringify(extractableTest82([sample82,sample82,{...sample82,id:'b',extractedRoot61:'copy'},{...sample82,id:'c',archive:'x.rar'},{...sample82,id:'d',archive:'x.7z'},{...sample82,id:'e',archive:'x.tar'}])),'["a","c","d"]');
console.log('Fila de extração: apenas novos compactados reconhecidos, sem duplicação ou cópia já existente.');

const removeGuard83=controlHelper74('// BEGIN original deletion guard','// END original deletion guard','canRemoveOriginal83');
const game83={id:'g',sourceUri53:'uri',extractedUri64:'uri',extractedRoot61:'root'},verify83={root:'root',status:'available',deletable83:true};
assert.equal(removeGuard83(game83,verify83,[game83]),true);assert.equal(removeGuard83(game83,verify83,[game83,{sourceUri53:'uri'}]),false);assert.equal(removeGuard83(game83,{...verify83,deletable83:false},[game83]),false);assert.equal(removeGuard83({...game83,originalRemoved83:true},verify83,[]),false);
console.log('Exclusão de original: vínculo, integridade disponível, origem compartilhada e exclusão anterior.');

const exportGuard84=controlHelper74('// BEGIN public export guard','// END public export guard','canExport84');
assert.equal(exportGuard84({extractedRoot61:'r'},{root:'r',status:'available',owned:true}),true);assert.equal(exportGuard84({extractedRoot61:'r'},{root:'x',status:'available',owned:true}),false);assert.equal(exportGuard84({extractedRoot61:'r'},{root:'r',status:'incomplete',owned:true}),false);assert.equal(exportGuard84({extractedRoot61:'r'},{root:'r',status:'available',owned:false}),false);
console.log('Exportação pública: somente cópia própria e disponível.');

const display92=source.slice(source.indexOf('// BEGIN Android display bridge'),source.indexOf('// END Android display bridge'));
const bridge92=vm.runInNewContext(display92+';({nativeTv92,nativeOrientation92,installNativeBack92})');
let calls92=[], backCount92=0, target92={};
const fake92={isTelevision:()=>true,orientation:x=>calls92.push(x)};
assert.equal(bridge92.nativeTv92(fake92),true);
assert.equal(bridge92.nativeTv92(null),false);
assert.equal(bridge92.nativeTv92({isTelevision(){throw Error('unavailable')}}),false);
assert.equal(bridge92.nativeOrientation92(fake92,'portrait'),true);
assert.equal(bridge92.nativeOrientation92(fake92,'landscape'),true);
assert.equal(bridge92.nativeOrientation92(fake92,'auto'),true);
assert.equal(bridge92.nativeOrientation92(fake92,'invalid'),false);
assert.equal(bridge92.nativeOrientation92(null,'portrait'),false);
assert.equal(bridge92.nativeOrientation92({orientation(){throw Error('unavailable')}},'portrait'),false);
assert.deepEqual(calls92,['portrait','landscape','auto']);
bridge92.installNativeBack92(target92,()=>++backCount92);
assert.equal(target92.ForjaNativeBack92(),1);assert.equal(target92.ForjaNativeBack92(),2);
console.log('Display Android: orientação permitida, fallback web, TV e callback Back exportado.');

const display93=vm.runInNewContext(display92+';({nativeCanRotate93,nativeDisplayRequest93})');
assert.equal(display93.nativeCanRotate93(null),true);
assert.equal(display93.nativeCanRotate93({canRotate:()=>false}),false);
assert.equal(display93.nativeCanRotate93({canRotate(){throw Error('old bridge')}}),true);
let requests93=[],native93={orientation:x=>requests93.push(x)},current93=null;
for(const value of ['landscape','landscape','portrait','portrait','auto','auto'])current93=display93.nativeDisplayRequest93(native93,value,current93);
assert.deepEqual(requests93,['landscape','portrait','auto']);
assert.equal(current93,'auto');
assert.equal(display93.nativeDisplayRequest93(null,'portrait',current93),'auto');
assert.equal(display93.nativeDisplayRequest93({orientation(){throw Error('unavailable')}},'portrait',current93),'auto');
assert.equal(display93.nativeDisplayRequest93(native93,'invalid',current93),'auto');
console.log('Display Android: mudanças únicas, restauração automática, indisponibilidade de rotação e fallback.');

const copies95=vm.runInNewContext(source.slice(source.indexOf('// BEGIN public copy listing'),source.indexOf('// END public copy listing'))+';publicCopies95');
const folder95='Extracao-12345678-1234-1234-1234-123456789abc';
const listed95=copies95([{name:folder95,modified:1},{name:folder95+'.partial',modified:2,partial:false},{name:'../'+folder95}]);
assert.equal(listed95.length,2);assert.equal(listed95[0].partial,true);assert.equal(listed95[1].partial,false);
assert.equal(copies95(null).length,0);
console.log('Pastas públicas: identificadores limitados e distinção entre finalizadas e parciais.');

const owned96=copies95([{name:folder95,owned:true},{name:folder95+'.partial',owned:true}]);
assert.equal(owned96.find(x=>!x.partial).owned,true);
assert.equal(owned96.find(x=>x.partial).owned,false);
assert.equal(copies95([{name:folder95,owned:'true'}])[0].owned,false);
console.log('Cópias públicas: ações somente para registro de propriedade válido; parciais protegidas.');

const vnStart102=source.indexOf('// BEGIN VN native launch request'),vnEnd102=source.indexOf('// END VN native launch request',vnStart102);
assert.ok(vnStart102>=0&&vnEnd102>vnStart102);
const ensurePersistent106=vm.runInNewContext(source.slice(identityStart,identityEnd)+';ensurePersistent106');
const vnPayload102=vm.runInNewContext(source.slice(vnStart102,vnEnd102)+';vnPayload102',{ensurePersistent106});
const vnGame102={id:'saf53:vn:content://game',system:'vn',sourceUri53:'content://game'};
assert.equal(vnPayload102(vnGame102,'Ren’Py 7').engine,'7');
assert.equal(vnPayload102(vnGame102,'Ren’Py 8').engine,'8');
assert.equal(vnPayload102(vnGame102,'Ren’Py (automático)').engine,'auto');
assert.ok(vnPayload102({...vnGame102,id:'other'},'Ren’Py 7').error);
assert.ok(vnPayload102({...vnGame102,demo:true},'Ren’Py 7').error);
assert.ok(vnPayload102({...vnGame102,archiveMember60:'game/script.rpy'},'Ren’Py 7').extract);
assert.ok(vnPayload102({...vnGame102,extractedRoot61:'game-token'},'Ren’Py 7').error);
const vnArchive103={...vnGame102,archiveMember60:'game/script.rpy',extractedEntry61:'game/script.rpy',extractedRoot61:'game-token',extractedUri64:vnGame102.sourceUri53,extractedSourceSize64:10,extractedSourceModified64:20,size:10,archiveModified64:20};
assert.equal(vnPayload102(vnArchive103,'Ren’Py 7').root,'game-token');
assert.equal(vnPayload102({...vnArchive103,originalRemoved83:true},'Ren’Py 8').engine,'8');
assert.ok(vnPayload102({...vnArchive103,size:11},'Ren’Py 7').error);
assert.ok(vnPayload102({...vnArchive103,extractedUri64:'wrong'},'Ren’Py 7').error);
console.log('VN launch request validated');

const rpgPayloadTr109=vm.runInNewContext(source.slice(source.indexOf("function rpgPayload113("),source.indexOf("// END RPG Maker native launch request"))+";rpgPayload113",{vnPayload102,ensurePersistent106});
const trRequest=vm.runInNewContext(source.slice(source.indexOf("function translationRequest("),source.indexOf("if(window.ForjaFolders&&typeof window.ForjaFolders.translation117"))+";translationRequest",{vnPayload102,rpgPayload113:rpgPayloadTr109,preferredVnEngine:preferred,ensurePersistent106});
const noExtraction={...vnGame102,archiveMember60:'game/script.rpy'};
assert.equal(trRequest(noExtraction,'extract',{}).extract,true);
for(const action of ['export','toggle','import','manage','missing','offline','prompt']){
  assert.equal(trRequest(noExtraction,action,{}).gameId,noExtraction.id);
  assert.ok(trRequest({...noExtraction,id:'wrong'},action,{}).error);
}
// Translation changes must carry the same canonical vault identity even
// without an active game or a remaining extracted workspace.
for(const [system,consoleName] of [['vn','Visual Novel'],['rpgm','RPG Maker']]){
  const game={...vnGame102,system,id:'saf53:'+system+':'+vnGame102.sourceUri53,sha106:'d'.repeat(64)};
  for(const action of ['extract','toggle','import','manage','offline','export','missing']){
    const request=trRequest(game,action,{});
    assert.equal(request.brand,'PC');assert.equal(request.console,consoleName);
    assert.ok(request.name);
    assert.equal(request.sha106,game.sha106);assert.equal(request.gameId,game.id);assert.ok(request.persistentId106);
  }
  const incomplete=trRequest({...game,sha106:undefined},'manage',{});
  assert.equal(incomplete.sha106,undefined);assert.equal(incomplete.console,consoleName);
}
console.log('Translation vault binding: both PC platforms, known and incomplete identity');
const vnDefaultsStart104=source.indexOf('// BEGIN VN launcher control defaults'),vnDefaultsEnd104=source.indexOf('// END VN launcher control defaults',vnDefaultsStart104);
assert.ok(vnDefaultsStart104>=0&&vnDefaultsEnd104>vnDefaultsStart104);
const vnDefaults104=vm.runInNewContext(source.slice(vnDefaultsStart104,vnDefaultsEnd104)+';vnControlDefaults104');
const gamePortrait=vm.runInNewContext(source.slice(vnDefaultsStart104,vnDefaultsEnd104)+';gamePortrait');
const orientationPrefs={'global|Vídeo|Orientação da tela':'Retrato','console:vn|Vídeo|Orientação da tela':'Automática','game:g|Vídeo|Orientação da tela':'Retrato'};
assert.equal(gamePortrait({system:'vn',id:'x'},{}),false);
assert.equal(gamePortrait({system:'vn',id:'x'},orientationPrefs),false);
assert.equal(gamePortrait({system:'vn',id:'g'},orientationPrefs),true);
assert.equal(gamePortrait({system:'vn',id:'g'},{...orientationPrefs,'game:g|Vídeo|Orientação da tela':'Paisagem'}),false);
const vnPrefs104={'global|Aparência dos controles|Estilo de botões':'Dourado','console:vn|Controles de PC|Tamanho do teclado':'Médio','game:g|Controles de PC|Abrir teclado automaticamente':true};
const vnSettings104=vnDefaults104({id:'g'},vnPrefs104,{'layout:game:g|vn':[['Forja',50,10],['Enter',91,88],['inexistente',20,20]]},{'game:g|vn':{1:{size:150,opacity:50}}},{});
assert.equal(vnSettings104['controls.color'],'gold');assert.equal(vnSettings104['keyboard.mode'],'auto');assert.equal(vnSettings104['keyboard.size'],'medium');assert.equal(vnSettings104['layout.v1.ok.x'],'0.91');assert.equal(vnSettings104['layout.v1.ok.size'],'150');assert.equal(vnSettings104['layout.v1.ok.opacity'],'50');assert.equal(vnSettings104['layout.v1.inexistente.x'],undefined);
const directional104=vnDefaults104({id:'g'},{...vnPrefs104,'game:g|Aparência dos controles|Modelo de direcional':'4'},{},{},{});
assert.equal(directional104['cursor.model'],'4');
assert.equal(vnDefaults104({id:'g'},{},{'layout:game:g|vn':[]},{},{})['cursor.model'],undefined);
assert.equal(vnDefaults104({id:'g'},{'game:g|Aparência dos controles|Modelo de direcional':'9'},{},{},{})['cursor.model'],'5');
assert.equal(vnDefaults104({id:'g'},{...vnPrefs104,'layout.factory41.game:g|vn':'factory'},{'layout:game:g|vn':[['Forja',50,10]]},{},{} )['layout.v1.forja.x'],undefined);
for(const [label,mode] of [['Teclado do aparelho','android'],['Teclado Forja automático','auto'],['Teclado Forja manual','manual']]){
  const prefs={'global|Controles de PC|Modo do teclado':'Teclado do aparelho','console:vn|Controles de PC|Modo do teclado':'Teclado Forja manual','game:g|Controles de PC|Modo do teclado':label};
  assert.equal(vnDefaults104({id:'g'},prefs,{},{},{})['keyboard.mode'],mode);
  assert.equal(vnDefaults104({id:'g'}, {...prefs,'game:g|Controles de PC|Usar teclado Forja sempre':false},{},{},{})['keyboard.mode'],mode);
}
console.log('VN launcher control defaults and three keyboard modes validated');
{
  const shortcut=source.slice(source.indexOf('const settings117=settings;'),source.indexOf('function translationRequest(g,action,prefs)'));
  for(const [scope4,pc,expected] of [['global',false,1],['game',true,1],['console',true,1],['console',false,0]]){
    const html=vm.runInNewContext(shortcut+';settings()',{
      settings:()=>'<main class="prefs"><div class="group-title">Personalização</div></main>',
      scope4,page:'Controles',isPC10:()=>pc,prefValue4:()=>'Teclado do aparelho',
      group:(title,rows)=>rows,item:(name,icon,value,action)=>[name,value,action].join(' '),I:()=>''
    });
    assert.equal((html.match(/Ativar teclado Teclado do aparelho page:Controles de PC/g)||[]).length,expected);
    if(expected)assert.ok(html.indexOf('Ativar teclado')<html.indexOf('Personalização'));
  }
}

const vnMapsStart105=source.indexOf('// BEGIN VN launcher mapping projection'),vnMapsEnd105=source.indexOf('// END VN launcher mapping projection',vnMapsStart105);
assert.ok(vnMapsStart105>=0&&vnMapsEnd105>vnMapsStart105);
const vnMaps105=vm.runInNewContext(source.slice(vnMapsStart105,vnMapsEnd105)+';vnMappings105');
const m105={'game:g|Jogador 1|Enter':['Button 2'],'global|Jogador 1|Escape':['Button 1'],'game:g|Funções do emulador|Menu do jogo':['Button 9']};
const c105={'game:g':[{target:'Enter',mode:'Sequencial (ordem estrita)',inputs:['↑','Space'],delay:80}]};
const projection105=vnMaps105({id:'g'},m105,c105,{});
assert.equal(projection105['pad.v1.standard:key:99'],'seq.v1:100/80/up;100/80/advance');
assert.equal(projection105['pad.v1.standard:key:96'],'');
assert.equal(projection105['pad.v1.standard:key:97'],'cancel');
assert.equal(projection105['pad.v1.standard:key:108'],'forja.menu');
assert.equal(projection105['button.v1.ok'],'seq.v1:100/80/up;100/80/advance');
assert.equal(vnMaps105({id:'g'},m105,{'game:g':[{target:'Enter',mode:'Simultâneo',inputs:['↑','Space']}]}, {})['button.v1.ok'],'up,advance');
assert.equal(vnMaps105({id:'g'},m105,{'game:g':[{target:'Enter',mode:'Misto',inputs:['↑','Space','Escape'],joins:[true,false],delay:120}]}, {})['button.v1.ok'],'seq.v1:100/120/up,advance;100/120/cancel');
assert.equal(vnMaps105({id:'g'},m105,{}, {active:true,values:{Enter:['Button 3']}})['pad.v1.standard:key:100'],'confirm');
console.log('VN launcher mapping projection validated');
{
  const start=source.indexOf('function cartridge105(');
  const project=vm.runInNewContext(source.slice(start,source.indexOf('if(window.ForjaFolders)',start))+';cartridge105',
    {vnPayload102,vnControlDefaults104:vnDefaults104,vnMappings105:vnMaps105});
  for(const [id,ext] of [['nes','nes'],['snes','sfc'],['n64','z64']]){
    const files=['left','right'].map(folder=>({name:'game.'+ext,path:folder+'/game.'+ext,size:65536}));
    const records=archive60({...zip60,files},{id,ext:[ext]});
    assert.equal(records.length,2);
    const [one,two]=records;
    assert.notEqual(one.id,two.id);
    assert.equal(planSync([],records.concat(records),false).added.length,2);
    assert.equal(planSync([one],[two,one],false).added.length,1);
    assert.ok(project(one).extract);
    const copy={...one,extractedEntry61:one.archiveMember60,extractedRoot61:'game-token',extractedUri64:one.sourceUri53,extractedSourceSize64:one.size,extractedSourceModified64:0};
    assert.ok(project({...copy,id:two.id}).error);
    assert.ok(project({...copy,extractedEntry61:two.archiveMember60}).error);
    const layouts={[id]:[['A',75,54],['X',80,23]]};
    const mappings={['console:'+id+'|Jogador 1|A']:['Button 1']};
    const combos={['game:'+one.id]:[{target:'A',mode:'Simultâneo',inputs:['A','↑']}]};
    const payload=project(copy,{},{},{},layouts,mappings,combos,{active:true,values:{A:['Button 3']}});
    assert.equal(payload.system,id);
    assert.equal(payload.gameId,one.id);
    assert.equal(payload.member,files[0].path);
    assert.equal(payload.controls['layout.v1.a.x'],'0.75');
    assert.equal(payload.controls['layout.v1.x.y'],id==='snes'?'0.23':undefined);
    assert.equal(payload.controls['pad.v1.standard:key:100'],'a,up');
    assert.equal(payload.controls['button.v1.a'],'a,up');
    const individual=project(copy,{},{},{},layouts,mappings,combos,{active:false});
    assert.equal(individual.controls['pad.v1.standard:key:97'],'a,up');
  }
  console.log('NES/SNES/N64 • seleção de ROM, identidade, cópia, perfil universal, controles e combos OK');
}

const vnEditStart107=source.indexOf('// BEGIN VN return control edits'),vnEditEnd107=source.indexOf('// END VN return control edits',vnEditStart107);
assert.ok(vnEditStart107>=0&&vnEditEnd107>vnEditStart107);
const vnEdits107=vm.runInNewContext(source.slice(vnEditStart107,vnEditEnd107)+';vnReturnEdits107');
const p107={},c107={'layout:console:vn|vn':[['Menu',60,7,'menub'],['Enter',88,74,'']]},s107={'console:vn|vn':{1:{size:100}}};
assert.equal(vnEdits107('g',{'controls.color':'gold','keyboard.mode':'auto','layout.v1.ok.x':'0.5','layout.v1.ok.opacity':'60'},p107,c107,s107,{},[]),true);
assert.equal(p107['game:g|Aparência dos controles|Estilo de botões'],'Dourado');assert.equal(p107['game:g|Controles de PC|Modo do teclado'],'Teclado Forja automático');
assert.equal(c107['layout:game:g|vn'][1][1],50);assert.equal(c107['layout:console:vn|vn'][1][1],88);assert.equal(s107['game:g|vn'][1].opacity,60);
assert.equal(vnEdits107('other',{'layout.v1.ok.x':'-1','controls.color':'invalid'},{},{},{},{},[]),false);
const directionalPrefs107={};
assert.equal(vnEdits107('g',{'cursor.model':'3'},directionalPrefs107,{},{},{},{},[]),true);
assert.equal(directionalPrefs107['game:g|Aparência dos controles|Modelo de direcional'],'3');
assert.equal(vnEdits107('g',{'cursor.model':'0'},directionalPrefs107,{},{},{},{},[]),true);
assert.equal(directionalPrefs107['game:g|Aparência dos controles|Modelo de direcional'],undefined);
assert.equal(vnEdits107('g',{'cursor.model':'9'},directionalPrefs107,{},{},{},{},[]),false);
console.log('VN return control edits validated');

{
  const prefs={},configs={'layout:game:saf53:rpgm:content://game|rpgm':[['X',10,20],['Shift',30,40],['Page Up',50,60],['Z',70,80],['↑',90,10]]},styles={'game:saf53:rpgm:content://game|rpgm':{}};
  const id='saf53:rpgm:content://game';
  assert.equal(vnEdits107(id,{ 'controls.color':'gold','joystick.model':'4','cursor.model':'2','keyboard.mode':'manual','keyboard.size':'medium','layout.v1.menu.x':'0.25','layout.v1.dash.y':'0.75','layout.v1.pageup.size':'120','layout.v1.advance.opacity':'60','layout.v1.up.x':'0.4'},prefs,configs,styles,{},[],'rpgm'),true);
  assert.equal(prefs['game:'+id+'|Aparência dos controles|Estilo de botões'],'Dourado');
  assert.equal(prefs['game:'+id+'|Aparência dos controles|Modelo de joystick'],'4');
  assert.equal(prefs['game:'+id+'|Aparência dos controles|Modelo de direcional'],'2');
  assert.equal(prefs['game:'+id+'|Controles de PC|Modo do teclado'],'Teclado Forja manual');
  assert.equal(configs['layout:game:'+id+'|rpgm'][0][1],25);
  assert.equal(configs['layout:game:'+id+'|rpgm'][1][2],75);
  assert.equal(styles['game:'+id+'|rpgm'][2].size,120);
  assert.equal(styles['game:'+id+'|rpgm'][3].opacity,60);
  assert.equal(configs['layout:game:'+id+'|rpgm'][4][1],40);
  assert.equal(vnEdits107(id,{'cursor.model':'0'},prefs,configs,styles,{},[],'rpgm'),true);
  assert.equal(prefs['game:'+id+'|Aparência dos controles|Modelo de direcional'],undefined);
  const before=JSON.stringify(configs);
  assert.equal(vnEdits107(id,{'controls.color':'azul','layout.v1.menu.x':'2','layout.v1.dash.size':'10','cursor.model':'9'},prefs,configs,styles,{},[],'rpgm'),false);
  assert.equal(JSON.stringify(configs),before);
  assert.equal(vnEdits107(id,{'joystick':'false','joystick.dual':'true'},prefs,configs,styles,{},[],'rpgm'),false);
  const projected=vnDefaults104({id,system:'rpgm'},{['game:'+id+'|Aparência dos controles|Estilo de botões']:'Dourado',['game:'+id+'|Aparência dos controles|Modelo de direcional']:'3'},{}, {}, {}, 'rpgm');
  assert.equal(projected['controls.color'],'gold');assert.equal(projected['cursor.model'],'3');
  assert.ok(source.includes('window.ForjaRpgControlEdits107=function'));
  console.log('RPG Maker return control edits, aliases, validation and dual-mode constraint validated');
}

const vnPerfStart108=source.indexOf('// BEGIN VN performance projection'),vnPerfEnd108=source.indexOf('// END VN performance projection',vnPerfStart108);
assert.ok(vnPerfStart108>=0&&vnPerfEnd108>vnPerfStart108);
const vnPerf108=vm.runInNewContext(source.slice(vnPerfStart108,vnPerfEnd108)+';vnPerformance108');
assert.equal(JSON.stringify(vnPerf108({id:'g'},{})),JSON.stringify({fps:0,cache:0,predict:-1}));
assert.equal(JSON.stringify(vnPerf108({id:'g'},{'global|Desempenho|Predefinição':'Alta','console:vn|Desempenho|Predefinição':'Leve'})),JSON.stringify({fps:20,cache:64,predict:2}));
assert.equal(JSON.stringify(vnPerf108({id:'g'},{'global|Desempenho|Predefinição':'Leve','game:g|Desempenho|Predefinição':'Personalizado','game:g|Desempenho|Limite de quadros':'30 FPS','game:g|Desempenho|Memória econômica':false})),JSON.stringify({fps:30,cache:0,predict:-1}));
console.log('VN performance projection validated');

const vnStick111=vnDefaults104({id:'g'},{'game:g|Aparência dos controles|Modelo de joystick':'4'},{'layout:game:g|vn':[['Space',50,80],['Analógico 1',25,70]]},{'game:g|vn':{1:{size:120}}},{});
assert.equal(vnStick111['layout.v1.advance.x'],'0.5');
assert.equal(vnStick111['layout.v1.stick.x'],'0.25');
assert.equal(vnStick111['layout.v1.stick.size'],'120');
assert.equal(vnStick111['joystick'],'true');assert.equal(vnStick111['joystick.model'],'4');
assert.equal(vnDefaults104({id:'g'},{},{'layout:game:g|vn':[['D-pad',20,70]]},{},{})['joystick'],'false');
assert.equal(vnDefaults104({id:'g'},{},{'layout:game:g|vn':[['D-pad',20,70],['Analógico 1',20,40]]},{},{})['joystick'],undefined);
const p111={},c111={'layout:game:g|vn':[['Analógico 1',20,70]]},s111={};
assert.equal(vnEdits107('g',{'joystick.model':'5','layout.v1.stick.x':'0.35'},p111,c111,s111,{},[]),true);
assert.equal(p111['game:g|Aparência dos controles|Modelo de joystick'],'5');
assert.equal(c111['layout:game:g|vn'][0][1],35);
console.log('VN legacy joystick and current layout aliases validated');

const perfStart112=source.indexOf('// BEGIN VN persisted runtime performance'),perfEnd112=source.indexOf('// END VN persisted runtime performance',perfStart112);
assert.ok(perfStart112>=0&&perfEnd112>perfStart112);
const perf112=vm.runInNewContext(source.slice(vnPerfStart108,vnPerfEnd108)+'\n'+source.slice(perfStart112,perfEnd112)+';({resolve:vnRuntimePerformance112,save:vnSaveRuntimePerformance112})');
const perfPrefs112={},perfGame112={id:'g'};
assert.equal(perf112.resolve(perfGame112,{}).automatic,true);
for(const scope of ['global','console:vn','game:g']){
  for(const preset of ['Padrão','Alta','Leve','Personalizado'])
    assert.equal(perf112.resolve(perfGame112,{[scope+'|Desempenho|Predefinição']:preset}).automatic,undefined);
}
const explicitDefault={};
perf112.save(perfGame112,{'performance.game':{fps:0,cache:0,predict:-1,reduceTransitions:true}},explicitDefault);
assert.equal(perf112.resolve(perfGame112,explicitDefault).automatic,undefined);
assert.equal(perf112.resolve(perfGame112,explicitDefault).reduceTransitions,true);
const switched=perf112.resolve(perfGame112,{...explicitDefault,'game:g|Desempenho|Predefinição':'Alta'});
assert.equal(switched.reduceTransitions,true);assert.equal(switched.fps,60);
assert.equal(perf112.resolve({id:'other'},explicitDefault).reduceTransitions,undefined);
perf112.save(perfGame112,{'performance.game':{fps:0,cache:0,predict:-1,reduceTransitions:'true'}},explicitDefault);
assert.equal(perf112.resolve(perfGame112,explicitDefault).reduceTransitions,false);
assert.equal(perf112.save(perfGame112,{'performance.game':{fps:15,cache:64,predict:0}},perfPrefs112),true);
assert.equal(perf112.resolve(perfGame112,perfPrefs112).fps,15);
assert.equal(perf112.resolve({id:'other'},perfPrefs112).fps,0);
assert.equal(perf112.save(perfGame112,{'performance.general':{fps:20,cache:64,predict:2}},perfPrefs112),true);
assert.equal(perf112.resolve({id:'other'},perfPrefs112).fps,20);
assert.equal(perf112.resolve(perfGame112,perfPrefs112).fps,15);
perfPrefs112['game:g|Desempenho|Predefinição']='Alta';
assert.equal(perf112.resolve(perfGame112,perfPrefs112).fps,60);
assert.equal(perf112.save(perfGame112,{'performance.game':{fps:999,cache:64,predict:0}},perfPrefs112),false);
console.log('VN legacy runtime performance settings persistence validated');

// Real catalog entries, with deliberately different file/header names.
{
  const start=source.indexOf('// BEGIN art109'),end=source.indexOf('// END art109');
  assert.ok(start>0&&end>start);
  const art=vm.runInNewContext(source.slice(start,end)+';({match109,index109})');
  for(const [system,filename,name,expected] of [
    ['gb','Super Mario Land (World).gb','','Super Mario Land (World)'],
    ['gbc','Wario Land 3 (World).gbc','','Wario Land 3 (World) (En,Ja)'],
    ['gba','Advance Wars (USA).agb','','Advance Wars (USA)'],
    ['n64','GoldenEye 007 (USA).z64','GOLDENEYE','GoldenEye 007 (USA)'],
    ['n64','rom.v64','ZELDA2',"Legend of Zelda, The - Majora's Mask (USA)"],
    ['n64','South Park (Europe).n64','SOUTH PARK','South Park (Europe) (En,Fr,Es)'],
    ['snes','Super Mario World (USA) [!].smc','SUPER MARIOWORLD','Super Mario World (USA)'],
    ['nes','Super Mario Bros. (World).nes','','Super Mario Bros. (World)']
  ]){
    const text=read('covers-'+system+'.txt'),map=art.index109(text);
    assert.equal(text.split('\n')[art.match109({filename,name,system},map)],expected);
    assert.equal(art.match109({filename:'xyzzy900.z64',name:'',system},map),-1);
  }
  console.log('Capas 1.0.9: títulos, regiões, aliases e ausência de correspondência.');
}

{
  const start=source.indexOf('// BEGIN pulse109'),end=source.indexOf('// END pulse109');
  assert.ok(start>0&&end>start);
  const pulse=vm.runInNewContext(source.slice(start,end)+';pulseLevel109');
  const prefix='global|Aparência dos controles|';
  assert.equal(pulse({}),7);
  assert.equal(pulse({[prefix+'Pulsar ao toque']:false,[prefix+'Intensidade da pulsação (%)']:15}),0);
  for(const [from,to] of [[0,0],[5,5],[7,7],[10,10],[15,15],[8,7],[99,15],['inválido',7]]){
    assert.equal(pulse({[prefix+'Intensidade da pulsação (%)']:from}),to);
  }
  console.log('Pulsação global • cinco níveis e migração das preferências.');
}

{
  const unique109=vm.runInNewContext(source.slice(syncStart,syncEnd)+';uniqueImports109');
  const library=Array.from({length:1500},(_,i)=>({id:String(i),system:'n64',entryUri53:'uri:'+i}));
  const additions=library.map(g=>({...g,id:'new'+g.id,entryUri53:'extra'+g.id}));
  const pair=['a','b'].map(id=>({id,system:'snes',entryUri53:'zip',archiveMember60:id}));
  assert.equal(unique109(library,[...library,...additions,...additions,...pair,...pair]).length,1502);
  console.log('Importação • 1.500 jogos existentes, 1.500 novos, duplicatas e dois membros de um ZIP.');
}

{
  const runtime=vm.runInNewContext(source.slice(identityStart,identityEnd)+source.slice(source.indexOf('// BEGIN VN runtime metadata 109'),source.indexOf('// END VN runtime metadata 109'))+';vnMetadata109');
  const sha='a'.repeat(64),g={system:'vn',name:'Pasta',version:'',sha106:sha};
  assert.equal(runtime(g,'b'.repeat(64),'Título errado','7'),false);
  assert.equal(runtime(g,sha,'Título interno','2.3'),true);
  assert.equal(g.name,'Título interno');assert.equal(g.version,'2.3');
  g.nameEdited=true;g.versionEdited=true;
  assert.equal(runtime(g,sha,'Outro','3'),false);
  assert.equal(g.name,'Título interno');assert.equal(g.version,'2.3');
  console.log('Metadados VN durante abertura normal • identidade, versão e edição manual preservadas.');
}

{
  const block=(a,b)=>source.slice(source.indexOf(a),source.indexOf(b,source.indexOf(a)));
  const ctx=vm.createContext({coverSlots38:[['capa'],['1x1']],bestCover38:()=>'',exactCover38:(g,s)=>g[s],customCover38:()=>''});
  vm.runInContext(block('// BEGIN art109','// END art109')+block('// BEGIN manager116','// END manager116')+block('function frameStyle116','function frame116'),ctx);
  const game={system:'ps1',name:'Título personalizado',filename:'Tekken 3 (USA).bin'};
  for(const src of ['ps1','ps1-alt']){
    const lines=read('covers-'+src+'.txt').trimEnd().split('\n');
    const idx=ctx.match109(game,ctx.index109(lines.map(n=>n.split('\t')[0]).join('\n')));
    assert.match(lines[idx],/^Tekken 3 \(USA\)/);
    if(src==='ps1-alt')assert.match(lines[idx],/\t[A-Z0-9]+-\d+$/);
  }
  const local=ctx.index109('Tekken 3 (Europe)\nTekken 3 (USA)');
  assert.equal(ctx.folderMatch116(game,local),1);
  assert.equal(ctx.folderMatch116({name:'Tekken 3'},local),-1);
  assert.equal(ctx.protected116({'1x1':true}),true);
  assert.equal(ctx.protected116(game),false);
  assert.match(ctx.frameStyle116([150,25,70]),/scale\(1.5\).*25% 70%/);
  let back=0,handler;
  const context={document:{addEventListener:(n,f)=>handler=f},editable32:()=>false,backNav15:()=>back++};
  vm.runInNewContext(source.split('\n').find(l=>l.startsWith("document.addEventListener('contextmenu'")),context);
  for(const pointerType of ['touch','mouse',undefined])handler({pointerType,button:2,target:{closest:s=>!s.includes('.ctrl')},preventDefault(){}});
  assert.equal(back,0);
  const app={querySelector(){return this.main},set innerHTML(v){this.main={dataset:{},scrollTop:0,querySelector:()=>true}}};
  const env={app,page:'category',manufacturer:null,category:'ps1',tab:'Todos',search:'',sort:'Nome',top:()=>'',main:'',renderModal(){}};
  const render=new vm.Script('{'+block("const old=app.querySelector('main'),key=",'if(searching)')+'}');
  render.runInNewContext(env);app.main.scrollTop=12900;render.runInNewContext(env);
  assert.equal(app.main.scrollTop,12900);
  env.category='gb';render.runInNewContext(env);assert.equal(app.main.scrollTop,0);
  console.log('1.1.6 • rolagem, toque longo, PS1, ambiguidades, ajuste e proteção de capas OK');
}

{
  const start=source.indexOf('function validatePack13('),end=source.indexOf('function packStatusText13',start);
  assert.ok(start>0&&end>start);
  const validate=vm.runInNewContext(source.slice(start,end)+';validatePack13');
  const keys=['a'.repeat(20),'b'.repeat(20),'c'.repeat(20)],image='data:image/webp;base64,AAAA';
  const paths={'14_forja/forja.png':keys[0],'06_nintendo/a.png':keys[1],'01_joysticks/joystick_1_base.png':keys[2]};
  const assets=Object.fromEntries(keys.map(key=>[key,image]));
  const pack=validate({format:'forja-buttons-original',version:1,paths,assets});
  assert.equal(Object.keys(pack.paths).length,3);
  assert.throws(()=>validate({...pack,paths:{...paths,'bad.png':keys[0]}}),/Caminho inválido/);
  assert.throws(()=>validate({...pack,assets:{...assets,[keys[0]]:'https://example.invalid/a.webp'}}),/Imagem inválida/);
  const incomplete={...paths};delete incomplete['14_forja/forja.png'];
  assert.throws(()=>validate({...pack,paths:incomplete}),/Pacote incompleto/);
  console.log('Pacotes de botões: válido, imagem externa, caminho e integridadde rejeitados');
}

{
  const start=source.indexOf('const nativePrefs44='),end=source.indexOf("keep44('Aparência',",start);
  assert.ok(start>0&&end>start);
  const context={settingsData:{Teste:[['Grupo',[['Funcional','game','','funcional'],['Planejado','game','','planejado'],['Oculto','game','','oculto']]]]}};
  const classified=vm.runInNewContext(source.slice(start,end)+";keep44('Teste',['Funcional'],['Oculto']);({nativePrefs44,removedPrefs44,settingsData})",context);
  assert.equal(classified.settingsData.Teste[0][1][0][0],'Funcional');
  assert.equal(classified.nativePrefs44.Teste[0][1][0][0],'Planejado');
  assert.equal(JSON.stringify(classified.removedPrefs44),JSON.stringify([['Teste','Oculto']]));
  assert.ok(source.includes("keep44('Aparência dos controles',['Catálogo de botões'"));
  assert.ok(source.includes("'Botões originais do Forja','Estilo de analógico','Espaçamento (%)','Ocultar círculo do analógico','Orientação do layout'"));
  assert.ok(source.includes("prefs['global|Aparência|Colunas da biblioteca']"));
  assert.ok(source.includes("prefValue4('Orientação do layout'"));
  console.log('Opções funcionais, previstas e ocultas preservadas sem reativar fluxo incompleto');
}

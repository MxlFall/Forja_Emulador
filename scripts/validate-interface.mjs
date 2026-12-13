import fs from 'node:fs';
import path from 'node:path';
import vm from 'node:vm';
import assert from 'node:assert/strict';
const root = 'app/src/main/assets';
const read = p => fs.readFileSync(path.join(root,p),'utf8');
const source = read('forja-start.js');
new vm.Script(source,{filename:'forja-start.js'});
const html = read('index.html');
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
assert.equal(systems.length,43);
assert.equal(new Set(systems.map(s=>s.brand)).size,14);
assert.ok(source.includes('FORJA<!-- FORJA_WORDMARK_PRIVATE -->'), 'Marca privada alterada');
console.log('Interface: sintaxe válida, 43 plataformas, 14 fabricantes, 494 desenhos.');
console.log('Aviso: validação estática não substitui comparação visual Android; marca original ainda pendente.');

const syncStart=source.indexOf('// BEGIN native library reconciliation');
const syncEnd=source.indexOf('// END native library reconciliation',syncStart);
assert.ok(syncStart>=0 && syncEnd>syncStart);
const planSync=vm.runInNewContext(source.slice(syncStart,syncEnd)+';planNativeLibrary54');
const old={id:'old',system:'n64',entryUri53:'uri:a',sourceUri53:'uri:a',name:'Personalizado',favorite:true,last:123,cover:'capa',size:1,fileCount:1,evidence:[]};
const changed={...old,id:'new-id',name:'Original',size:2,filename:'a.z64'};
const fresh={...changed,id:'fresh',entryUri53:'uri:b',sourceUri53:'uri:b'};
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

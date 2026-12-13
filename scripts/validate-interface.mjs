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

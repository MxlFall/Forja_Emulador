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

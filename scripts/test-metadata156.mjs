import assert from 'node:assert/strict';
import fs from 'node:fs';
import vm from 'node:vm';

const root='app/src/main/assets';
const source=fs.readFileSync(root+'/forja-start.js','utf8');
const calls=[],ctx={
  systems:[{id:'psp',name:'PlayStation Portable'}],games:[],
  window:{metadataPayload156:g=>({gameId:g.id}),ForjaFolders:{saveMetadata156:(doc,id)=>calls.push([JSON.parse(doc),id])}},
  setTimeout:()=>{},save:()=>{},toast:()=>{}
};
const part=(from,to)=>source.slice(source.indexOf(from),source.indexOf(to,source.indexOf(from)));
const {metadata156,accept156,match156,write156}=vm.runInNewContext(
    part('function platform156(','function displayGroups156(')+
    part('// BEGIN catalogue 156','function select156(')+
    ';({metadata156,accept156,match156,write156})',ctx);
const game={id:'entry',system:'psp',name:'Jogo',sha106:'a'.repeat(64),sourceUri53:'content://example'};
ctx.games.push(game);
const fields={year:2009,players:2,developers:['Estúdio A','Estudio A','B, Inc.'],genres:['Ação','RPG']};
assert.equal(accept156(game,fields),true);
assert.equal(metadata156(game).developers.length,2);
for(const term of ['Jogo','2009','Estudio','B, Inc.','#acao #2009 #RPG','#1988 | #2 jogadores','  '])
    assert.equal(match156(game,term),true,term);
for(const term of ['#PlayStation','#200','#1 jogador','#2009 #simulacao','#1988 | #1 jogador'])
    assert.equal(match156(game,term),false,term);
for(const [system,max] of Object.entries({gb:4,gbc:4,gba:4,n64:4,nes:4,snes:8,ps1:8,psp:16,rpgm:1,vn:1})){
  const m=(players,year)=>metadata156({system,catalogue156:{players,year}});
  assert.equal(m(max,2000).players,max);
  assert.equal(m(max+1,2000).players,0);
  assert.equal(m(-1,1949).year,0);
  assert.equal(m(1,new Date().getFullYear()+1).year,0);
}
game.pending156=10;
write156(game);write156(game);
assert.equal(calls.length,1);
assert.equal(calls[0][0].fields.genres.length,2);
assert.equal(accept156(game,{...fields,year:2008}),false);
game.pending156=20;write156(game);
ctx.window.ForjaMetadata156(calls[0][1],true);
assert.equal(game.pending156,20);
ctx.window.ForjaMetadata156(calls[1][1],false);
assert.equal(game.pending156,20);
write156(game);
ctx.window.ForjaMetadata156(calls[2][1],true);
assert.equal(game.pending156,undefined);
const catalog=new Set(fs.readFileSync(root+'/metadata/rom-catalog-v1.tsv','utf8').split('\n').map(r=>r.split('\t').slice(0,2).join(':')));
let total=0;
for(const system of ['gb','gbc','gba','nes','snes','n64']){
  const ids=new Set();
  for(const line of fs.readFileSync(root+'/metadata/tags-'+system+'.tsv','utf8').trim().split('\n')){
    if(line.startsWith('#'))continue;
    const cells=line.split('\t'),[key,year,n]=cells;
    assert.equal(cells.length,5);
    assert.ok(catalog.has(system+':sha1:'+key)&&!ids.has(key));
    ids.add(key);
    assert.ok(year==='-'||(+year>=1950&&+year<=new Date().getFullYear()));
    assert.ok(n==='-'||(+n>0&&+n<=(system==='snes'?8:4)));
  }
  total+=ids.size;
}
assert.equal(total,13438);
console.log('PASS pesquisa, limites, gravação pendente e',total,'identidades do catálogo');

import assert from 'node:assert/strict';
import fs from 'node:fs';
import vm from 'node:vm';
const source=fs.readFileSync('app/src/main/assets/forja-start.js','utf8');
const code=source.slice(source.indexOf('// BEGIN root migration planning'),source.indexOf('// END root migration planning'));
const ctx=vm.createContext({shapes38:[['1x1'],['3x4'],['4x3']]});
vm.runInContext(code,ctx);
const oldUri='content://com.android.externalstorage.documents/document/primary%3ADocuments%2F.Forja%2Fgame';
const uri='content://com.android.externalstorage.documents/tree/primary%3ADocuments/document/primary%3ADocuments%2FForja%2Fgame';
const from='saf53:vn:'+oldUri,to='saf53:vn:'+uri;
const rows=[{from,to,oldUri,uri,oldEntryUri:oldUri+'%2Fgame.exe',entryUri:uri+'%2Fgame.exe'}];
const sourceGame={id:from,sourceUri53:oldUri,entryUri53:oldUri+'%2Fgame.exe',extractedUri64:oldUri,sha106:'a'.repeat(64),name:'Meu nome',favorite:true,last:123,playCount:4,libraryData109:{test:true},backup109:{path:'.Forja/PC/Visual Novel/- Dados dos Jogos/Jogo-fixture'}};
const outside={id:'outside',name:'Outro',lastPublicExtraction88:{path:'.Forja/Nintendo/Extraídos/a'}};
const state={games:[sourceGame,outside],prefs:{['game:'+from+'|video']:3,['skipAuto.'+from]:true,other:'manter'},slots:{[from]:{1:'slot'}},mappings:{['game:'+from+'|Jogador 1|A']:'button 1'},v4:{configs:{['layout:game:'+from+'|vn']:[['A',10,20]]},profiles:{['game:'+from]:{custom:{name:'perfil',mappings:{['game:'+from+'|A']:'yes'}}}}},v10:{translations:{['game:'+from]:{text:'fonte'}}},v11:{slotNames:{[from]:{1:'Nome'}}}};
const plan=()=>ctx.planRootLibrary109(state,rows,'.Forja','Forja');
const next=plan();
assert.equal(next.games[0].id,to);
assert.equal(next.games[0].sourceUri53,uri);
assert.equal(next.games[0].entryUri53,uri+'%2Fgame.exe');
assert.equal(next.games[0].extractedUri64,uri);
assert.equal(next.games[0].name,'Meu nome');
assert.equal(next.games[0].favorite,true);
assert.equal(next.games[0].last,123);
assert.equal(next.games[0].sha106,sourceGame.sha106);
assert.equal(next.games[0].libraryData109,undefined);
assert.equal(next.games[0].backup109.path,'Forja/PC/Visual Novel/- Dados dos Jogos/Jogo-fixture');
assert.equal(next.games[1].lastPublicExtraction88.path,'Forja/Nintendo/Extraídos/a');
assert.equal(next.prefs['game:'+to+'|video'],3);
assert.equal(next.prefs['game:'+from+'|video'],undefined);
assert.equal(next.prefs['skipAuto.'+to],true);
assert.equal(next.slots[to][1],'slot');
assert.equal(next.mappings['game:'+to+'|Jogador 1|A'],'button 1');
assert.equal(next.v4.profiles['game:'+to].custom.mappings['game:'+to+'|A'],'yes');
assert.equal(next.v10.translations['game:'+to].text,'fonte');
assert.equal(next.v11.slotNames[to][1],'Nome');
assert.equal(state.games[0].id,from);
assert.equal(state.prefs['game:'+from+'|video'],3);
assert.equal(JSON.stringify(ctx.planRootLibrary109(next,rows,'.Forja','Forja')),JSON.stringify(next));
assert.throws(()=>ctx.planRootLibrary109({...state,prefs:{...state.prefs,['game:'+to+'|video']:9}},rows,'.Forja','Forja'),/conflitantes/);
assert.throws(()=>ctx.planRootLibrary109({...state,games:[sourceGame,{id:to,sourceUri53:uri,entryUri53:uri+'%2Fgame.exe'}]},rows,'.Forja','Forja'),/destino/);
assert.throws(()=>ctx.planRootLibrary109({...state,games:[{...sourceGame,sourceUri53:'different'}]},rows,'.Forja','Forja'),/Origem/);
const cover={blob:Buffer.from([1,2,3])},covers={[from+'|1x1']:cover,'other|1x1':{}};
const moved=ctx.planRootCovers109(covers,rows);
assert.equal(moved[to+'|1x1'],cover);
assert.equal(moved[from+'|1x1'],undefined);
assert.equal(moved['other|1x1'],covers['other|1x1']);
assert.equal(ctx.planRootCovers109(moved,rows)[to+'|1x1'],cover);
assert.throws(()=>ctx.planRootCovers109({...covers,[to+'|1x1']:{}},rows),/Capas conflitantes/);
const cartOld=oldUri+'.zip',cartNew=uri+'.zip';
const member='nested/ROM | 1.z64',cartFrom='saf53:n64:'+cartOld+'\n'+member,cartTo='saf53:n64:'+cartNew+'\n'+member;
const cartRows=[{from:cartFrom,to:cartTo,oldUri:cartOld,uri:cartNew,oldEntryUri:cartOld,entryUri:cartNew,member}];
const cartridge={id:cartFrom,sourceUri53:cartOld,entryUri53:cartOld,archiveMember60:member};
const cartState={games:[cartridge],prefs:{['game:'+cartFrom+'|layout']:4},slots:{[cartFrom]:{2:'save'}}};
const cartNext=ctx.planRootLibrary109(cartState,cartRows,'.Forja','Forja');
assert.equal(cartNext.games[0].id,cartTo);
assert.equal(cartNext.prefs['game:'+cartTo+'|layout'],4);
assert.equal(cartNext.slots[cartTo][2],'save');
assert.throws(()=>ctx.planRootLibrary109(cartState,[{...cartRows[0],member:'other'}],'.Forja','Forja'),/Identidade/);
assert.throws(()=>ctx.planRootLibrary109({...cartState,games:[{...cartridge,entryUri53:'modified'}]},cartRows,'.Forja','Forja'),/Origem/);
console.log('PASS root migration: library, controls, profiles, slots, translations, covers, history, external copies, collision and repeat');

// Exercise the actual asynchronous launcher handshake with an in-memory
// IndexedDB transaction fixture, including interruption between the two stores.
const flowStart=source.indexOf('let rootMigrationBusy109=false');
const flowEnd=source.indexOf('try{\nif(typeof window.ForjaFolders',flowStart);
assert.ok(flowStart>=0&&flowEnd>flowStart);
const event={token:'test-token',rows,oldName:'.Forja',newName:'Forja'};
let raw=JSON.stringify(state),failWrite=false,records={'covers38':covers,'coverFolders38':{[from]:{handle:'fixture'}}};
let overlay=null;
const element=()=>({style:{},children:[],setAttribute(){},replaceChildren(){this.children=[]},appendChild(x){this.children.push(x)},remove(){overlay=null}});
const bridgeCalls=[];
const flow=vm.createContext({
  window:{ForjaFolders:{
    commitRootMigration109:(token,accept)=>bridgeCalls.push(['commit',token,accept]),
    acknowledgeRootMigration109:token=>bridgeCalls.push(['ack',token]),
    resumeRootMigration109:()=>{},authorizeRootRecovery109:()=>{}
  }},
  document:{querySelector:()=>overlay,createElement:element,body:{appendChild(x){overlay=x}}},
  localStorage:{getItem:()=>raw,setItem:(k,v)=>{if(failWrite)throw Error('quota');raw=v}},
  restoreTransaction80:work=>new Promise((resolve,reject)=>{
    const pending=[],writes={};let aborted=false;
    const st={get(key){const req={result:records[key]};pending.push(req);return req},put(value,key){writes[key]=value}};
    work(st,{abort(){aborted=true;reject(Error('transaction aborted'))}});
    queueMicrotask(()=>{
      for(const req of pending)req.onsuccess?.();
      if(!aborted){Object.assign(records,writes);resolve()}
    });
  })
});
vm.runInContext(code+source.slice(flowStart,flowEnd),flow);
let completion=vm.runInContext('rootMigrationFlow109(()=>{})',flow);
await flow.window.ForjaRootMigrationEvent109({...event,phase:'plan'});
assert.deepEqual(bridgeCalls.at(-1),['commit',event.token,true]);
assert.equal(JSON.parse(raw).games[0].id,from);
assert.equal(records.covers38[from+'|1x1'],cover);
failWrite=true;
await flow.window.ForjaRootMigrationEvent109({...event,phase:'ready'});
assert.equal(JSON.parse(raw).games[0].id,from);
assert.equal(records.covers38[to+'|1x1'],cover);
assert.equal(records.covers38[from+'|1x1'],undefined);
assert.equal(records.coverFolders38[to].handle,'fixture');
assert.equal(bridgeCalls.at(-1)[0],'commit','Native ack must wait for both stores');
failWrite=false;
await flow.window.ForjaRootMigrationEvent109({...event,phase:'ready'});
assert.equal(JSON.parse(raw).games[0].id,to);
assert.deepEqual(bridgeCalls.at(-1),['ack',event.token]);
await flow.window.ForjaRootMigrationEvent109({phase:'complete',message:'OK'});
assert.equal((await completion).complete,true);
assert.equal(overlay,null);
assert.equal(vm.runInContext('rootMigrationBusy109',flow),false);
// Conflicting covers must refuse before native rename.
raw=JSON.stringify(state);records={covers38:{...covers,[to+'|1x1']:{}},coverFolders38:{}};
completion=vm.runInContext('rootMigrationFlow109(()=>{})',flow);
await flow.window.ForjaRootMigrationEvent109({...event,phase:'plan'});
assert.deepEqual(bridgeCalls.at(-1),['commit',event.token,false]);
await flow.window.ForjaRootMigrationEvent109({phase:'cancelled',message:'cancelled'});
assert.equal((await completion).complete,false);
assert.equal(JSON.parse(raw).games[0].id,from);
assert.ok(records.covers38[from+'|1x1']);
console.log('PASS root migration handshake: preflight, cover/launcher interruption, replay, ack and conflicting covers');

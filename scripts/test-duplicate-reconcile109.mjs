import assert from 'node:assert/strict';
import fs from 'node:fs';
import vm from 'node:vm';

const source=fs.readFileSync('app/src/main/assets/forja-start.js','utf8');
const between=(a,b)=>source.slice(source.indexOf(a),source.indexOf(b,source.indexOf(a)));
const identity=between('// BEGIN identity data remapping','// END identity data remapping');
const persistent=between('// BEGIN persistent identity 117','// END persistent identity 117');
const duplicate=source.slice(source.indexOf('function duplicateEqual109'),source.indexOf('// BEGIN native library reconciliation'));
const context=vm.createContext({});
vm.runInContext(identity+persistent+duplicate,context);
const plan=(data,auxiliary={})=>vm.runInContext('planDuplicateReconciliation109(data,auxiliary)',Object.assign(context,{data,auxiliary}));
const plain=value=>JSON.parse(JSON.stringify(value));
const hash='a'.repeat(64),persistentId='forja-duplicate-test';

function fixture(){
  const primary={id:'saf53:vn:content://primary',system:'vn',sourceUri53:'content://primary',entryUri53:'content://primary/script.rpy',filename:'Jogo',name:'Jogo',nameEdited:false,sha106:hash,persistentId106:persistentId,inside106:true};
  const dup={...primary,id:'saf53:vn:content://duplicate',sourceUri53:'content://duplicate',entryUri53:'content://duplicate/script.rpy',inside106:false};
  const data={
    games:[primary,dup],
    prefs:{['game:'+primary.id+'|Audio']:2,['game:'+dup.id+'|Video']:3},
    slots:{[primary.id]:{2:222},[dup.id]:{1:123},other:{1:456}},
    mappings:{['game:'+primary.id+'|Jogador 1|A']:'KeyA',['game:'+dup.id+'|Jogador 1|B']:'KeyB'},
    layouts:{},enabled:{},
    v4:{
      profiles:{
        ['game:'+primary.id]:{primaryProfile:{gameId:primary.id,mappings:{['game:'+primary.id+'|Jogador 1|A']:'KeyA'}}},
        ['game:'+dup.id]:{dupProfile:{scope:'game:'+dup.id,gameId:dup.id,mappings:{['game:'+dup.id+'|Jogador 1|B']:'KeyB'}}}
      },
      profileOrder:{['game:'+dup.id]:['dupProfile']},
      activeProfiles:{['game:'+dup.id]:'dupProfile'},
      configs:{['game:'+primary.id]:{audio:2},['game:'+dup.id]:{video:3}},
      controlStyles:{['game:'+primary.id+'|vn']:{A:{opacity:80}},['game:'+dup.id+'|vn']:{B:{opacity:90}}},
      combos:{['game:'+dup.id]:[{target:'A',inputs:['KeyA']}]},
      cheats:{[dup.id]:[{name:'cheat',code:'x'}]},
      backups:{[dup.id]:{1:{previous:111}}},
      lastLoad:{[dup.id]:{1:123}}
    },
    v10:{translations:{['game:'+dup.id]:{gameId:dup.id,source:[{id:'1',text:'olá'}]}}},
    v11:{
      slotNames:{[primary.id]:{2:'Dois'},[dup.id]:{1:'Um'}},
      slotRecovery:{[primary.id]:{2:'r2'},[dup.id]:{1:'r1'}},
      nativeRefs:{[dup.id]:[{name:'save.sav',size:10}]},
      trans:{['game:'+dup.id]:{drafts:{1:'rascunho'}}}
    }
  };
  const auxiliary={
    coverRecords38:{[primary.id+'|capa']:'shared-cover',[dup.id+'|capa']:'shared-cover',[dup.id+'|3x4']:'dup-cover'},
    coverFolderHandles38:{[dup.id]:'folder'},
    external106:{[dup.id]:{capa:'external-url'}},
    nativeOriginal38:{[JSON.stringify([dup.id,hash,dup.sourceUri53])]:'native-cover'}
  };
  return {data,auxiliary,primary,dup};
}

{
  const {data,auxiliary,primary,dup}=fixture(),before=JSON.stringify(data);
  const result=plan(data,auxiliary);
  assert.equal(result.merged,1);
  assert.equal(result.conflicts.length,0);
  assert.equal(result.data.games.length,1);
  const game=result.data.games[0];
  assert.equal(game.id,primary.id);
  assert(game.aliases106.includes(dup.id));
  assert(game.aliases106.includes(dup.sourceUri53));
  assert.equal(result.data.slots[primary.id][1],123);
  assert.equal(result.data.slots[primary.id][2],222);
  assert.equal(result.data.slots[dup.id],undefined);
  assert.equal(result.data.slots.other[1],456);
  assert.equal(result.data.prefs['game:'+primary.id+'|Video'],3);
  assert.equal(result.data.mappings['game:'+primary.id+'|Jogador 1|B'],'KeyB');
  assert.equal(result.data.v4.profiles['game:'+primary.id].primaryProfile.gameId,primary.id);
  assert.equal(result.data.v4.profiles['game:'+primary.id].dupProfile.gameId,primary.id);
  assert.equal(result.data.v4.profiles['game:'+primary.id].dupProfile.scope,'game:'+primary.id);
  assert.deepEqual(plain(result.data.v4.profileOrder['game:'+primary.id]),['dupProfile']);
  assert.equal(result.data.v4.activeProfiles['game:'+primary.id],'dupProfile');
  assert.equal(result.data.v4.configs['game:'+primary.id].audio,2);
  assert.equal(result.data.v4.configs['game:'+primary.id].video,3);
  assert.equal(result.data.v4.controlStyles['game:'+primary.id+'|vn'].A.opacity,80);
  assert.equal(result.data.v4.controlStyles['game:'+primary.id+'|vn'].B.opacity,90);
  assert.equal(result.data.v4.combos['game:'+primary.id].length,1);
  assert.equal(result.data.v4.cheats[primary.id].length,1);
  assert.equal(result.data.v4.backups[primary.id][1].previous,111);
  assert.equal(result.data.v4.lastLoad[primary.id][1],123);
  assert.equal(result.data.v10.translations['game:'+primary.id].gameId,primary.id);
  assert.equal(result.data.v10.translations['game:'+primary.id].source[0].text,'olá');
  assert.equal(result.data.v11.slotNames[primary.id][1],'Um');
  assert.equal(result.data.v11.slotNames[primary.id][2],'Dois');
  assert.equal(result.data.v11.slotRecovery[primary.id][1],'r1');
  assert.equal(result.data.v11.nativeRefs[primary.id][0].name,'save.sav');
  assert.equal(result.data.v11.trans['game:'+primary.id].drafts[1],'rascunho');
  assert.equal(result.coverRecords38[primary.id+'|capa'],'shared-cover');
  assert.equal(result.coverRecords38[primary.id+'|3x4'],'dup-cover');
  assert.equal(result.coverFolderHandles38[primary.id],'folder');
  assert.equal(result.external106[primary.id].capa,'external-url');
  assert(result.nativeOriginal38[JSON.stringify([primary.id,hash,primary.sourceUri53])]);
  assert.equal(JSON.stringify(data),before);
  const replay=plan(result.data,{coverRecords38:result.coverRecords38,coverFolderHandles38:result.coverFolderHandles38,external106:result.external106,nativeOriginal38:result.nativeOriginal38});
  assert.equal(replay.merged,0);
  assert.equal(replay.data.games.length,1);
  console.log('P1-03: persistente único, seis grupos de dados, aliases e replay OK');
}

{
  const {data,auxiliary}=fixture();
  data.games[1].persistentId106='forja-outro';
  const result=plan(data,auxiliary);
  assert.equal(result.merged,0);
  assert.equal(result.data.games.length,2);
  assert(result.conflicts.some(c=>c.reason.includes('identidades diferentes')));
  assert.equal(result.data.slots[data.games[0].id][2],222);
  assert.equal(result.data.slots[data.games[1].id][1],123);
  console.log('P1-03: persistentIds diferentes e mesmo hash ficam separados OK');
}

{
  const {data,auxiliary}=fixture();
  for(const g of data.games)g.persistentId106='';
  const result=plan(data,auxiliary);
  assert.equal(result.merged,0);
  assert.equal(result.data.games.length,2);
  assert(result.conflicts.length>0);
  console.log('P1-03: clones sem persistente não são mesclados pelo hash OK');
}

{
  const {data,auxiliary,primary}=fixture();
  data.games[1].inside106=true;
  const result=plan(data,auxiliary);
  assert.equal(result.merged,0);
  assert.equal(result.data.games.length,2);
  assert(result.conflicts.some(c=>c.reason.includes('Primária ambígua')));
  assert.equal(result.data.games[0].id,primary.id);
  console.log('P1-03: primária ambígua não usa o primeiro registro OK');
}

for(const [label, mutate] of [
  ['slots',({data})=>{data.slots[data.games[0].id][1]=999}],
  ['translations',({data})=>{data.v10.translations['game:'+data.games[0].id]={gameId:data.games[0].id,source:[{id:'1',text:'diferente'}]}}],
  ['covers',({auxiliary})=>{auxiliary.coverRecords38['saf53:vn:content://primary|capa']='diferente'}],
  ['profiles',({data})=>{data.v4.profiles['game:'+data.games[0].id].dupProfile={gameId:data.games[0].id,mappings:{['game:'+data.games[0].id+'|Jogador 1|B']:'Diferente'}}}],
  ['configurations',({data})=>{data.v4.configs['game:'+data.games[0].id]={video:99}}]
]){
  const value=fixture();mutate(value);
  const before=JSON.stringify(value.data),result=plan(value.data,value.auxiliary);
  assert.equal(result.merged,0,label);
  assert.equal(result.data.games.length,2,label);
  assert(result.conflicts.length>0,label);
  assert.equal(JSON.stringify(value.data),before,label);
  console.log('P1-03: conflito de '+label+' preserva registros e dados OK');
}

{
  const value=fixture();
  value.data.slots[value.data.games[0].id][1]=999;
  const before=JSON.stringify(value.data),failed=plan(value.data,value.auxiliary);
  assert.equal(failed.merged,0);
  assert.equal(JSON.stringify(value.data),before);
  delete value.data.slots[value.data.games[0].id][1];
  const retry=plan(value.data,value.auxiliary);
  assert.equal(retry.merged,1);
  const replay=plan(retry.data,{coverRecords38:retry.coverRecords38,coverFolderHandles38:retry.coverFolderHandles38,external106:retry.external106,nativeOriginal38:retry.nativeOriginal38});
  assert.equal(replay.merged,0);
  console.log('P1-03: falha de migração não muta estado e replay posterior OK');
}

{
  const value=fixture();
  value.data.games[1].sha106='b'.repeat(64);
  const result=plan(value.data,value.auxiliary);
  assert.equal(result.merged,0);
  assert.equal(result.data.games.length,2);
  assert(result.conflicts.some(c=>c.reason.includes('versão')||c.reason.includes('Conteúdo')));
  console.log('P1-03: versões divergentes não são mescladas OK');
}

{
  const {data,auxiliary}=fixture();
  data.games[1].persistentId106='';
  data.games[0].persistentId106='';
  data.games[1].sourceUri53=data.games[0].sourceUri53;
  data.games[1].entryUri53=data.games[0].entryUri53;
  const result=plan(data,auxiliary);
  assert.equal(result.merged,1);
  assert.equal(result.conflicts.length,0);
  assert.equal(result.data.games.length,1);
  assert(result.data.games[0].aliases106.includes(data.games[1].id));
  console.log('P1-03: fallback legada confirmada por localização e conteúdo OK');
}

function runtime(){
  const value=fixture(),raw={value:JSON.stringify(value.data)};let failures=0;const writes=[];
  const ctx=vm.createContext({
    window:{},libraryKey:'forja-visual-v1',games:value.data.games,prefs:value.data.prefs,slots:value.data.slots,mappings:value.data.mappings,layouts:value.data.layouts,enabled:value.data.enabled,
    V4:value.data.v4,P10:value.data.v10,F11:value.data.v11,coverRecords38:value.auxiliary.coverRecords38,coverFolderHandles38:value.auxiliary.coverFolderHandles38,
    external106:new Map(Object.entries(value.auxiliary.external106)),nativeOriginal38:new Map(Object.entries(value.auxiliary.nativeOriginal38)),
    selected:value.data.games[1],editGame10:value.data.games[1].id,ready106:new Set([value.data.games[1].id]),libraryDirtyCovers109:new Set([value.data.games[1].id]),
    syncQueue108:new Map([[value.data.games[1].id,{sha:hash,refresh:true}]]),localPending59:new Map(),localLast59:new Map(),savedSections:{},
    sectionSnapshot:data=>({v4:JSON.stringify(data.v4),v10:JSON.stringify(data.v10),v11:JSON.stringify(data.v11)}),refreshCoverUrls38(){},toast(){},
    coverDB38:async(key,write,value)=>{writes.push([key,write,value]);return value},
    localStorage:{getItem:()=>raw.value,setItem:(key,value)=>{if(failures){failures--;raw.value=value;throw Error('quota')}raw.value=value},removeItem:()=>{raw.value=null}}
  });
  vm.runInContext(identity+persistent+duplicate+source.slice(source.indexOf('function identityReplace109'),source.indexOf('function alias106'))+source.slice(source.indexOf('let duplicateConflicts109'),source.indexOf('function libraryNext109')),ctx);
  return {ctx,value,raw,writes,fail:()=>{failures++}};
}

{
  const {ctx,raw}=runtime();
  assert.equal(ctx.reconcileLibrary109(),1);
  assert.equal(ctx.games.length,1);
  assert.equal(ctx.selected.id,ctx.games[0].id);
  assert.equal(ctx.editGame10,ctx.games[0].id);
  const saved=JSON.parse(raw.value);
  assert.equal(saved.slots[ctx.games[0].id][1],123);
  assert.equal(saved.v10.translations['game:'+ctx.games[0].id].gameId,ctx.games[0].id);
  assert.equal(ctx.reconcileLibrary109(),0);
  console.log('P1-03: aplicação transacional, seleção e replay OK');
}

{
  const {ctx,raw,fail}=runtime(),before=raw.value;fail();
  assert.equal(ctx.reconcileLibrary109(),0);
  assert.equal(ctx.games.length,2);
  assert.equal(raw.value,before);
  assert(ctx.window.ForjaDuplicateConflicts109().some(c=>c.reason.includes('persistência')));
  console.log('P1-03: rollback de persistência preserva biblioteca original OK');
}

console.log('P1-03: reconciliação conservadora completa OK');

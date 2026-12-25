import assert from 'node:assert/strict';
import fs from 'node:fs';
import vm from 'node:vm';

const source=fs.readFileSync('app/src/main/assets/forja-start.js','utf8');
const planner=source.slice(source.indexOf('// BEGIN identity data remapping'),source.indexOf('// END identity data remapping'));
const from='saf53:vn:content://old',to='saf53:vn:content://new';
const oldHash='a'.repeat(64),newHash='b'.repeat(64);
const state={
  prefs:{['game:'+from+'|Video']:3,['layout:game:'+from+'|vn']:4,['skipAuto.'+from]:true,['cover.frame.'+oldHash+'|capa']:[1,2,3],other:1},
  slots:{[from]:{1:123},other:{1:456}},
  mappings:{['game:'+from+'|Jogador 1|A']:'KeyA'},
  v4:{
    configs:{['game:'+from]:{video:3},['layout:game:'+from+'|vn']:[['A',10,20]]},
    profiles:{['game:'+from]:{custom:{scope:'game:'+from,gameId:from,mappings:{['game:'+from+'|A']:'KeyA'}}}},
    combos:{['game:'+from]:[{target:'A',inputs:['KeyA']}]},
    controlStyles:{['game:'+from+'|vn']:{A:{opacity:80}}},
    activeProfiles:{['game:'+from]:'custom'}
  },
  v10:{translations:{['game:'+from]:{gameId:from,source:[{id:'1',text:'olá'}]}}},
  v11:{slotNames:{[from]:{1:'Nome'}},nativeRefs:{[from]:[{name:'save.sav',size:10}]},trans:{['game:'+from]:{drafts:{1:'rascunho'}}},slotRecovery:{[from]:{1:'recovery'}}}
};
const context=vm.createContext({});
vm.runInContext(planner,context);
const next=context.planIdentityRemap109(state,from,to,oldHash,newHash);
assert.equal(next.slots[to][1],123);
assert.equal(next.slots[from],undefined);
assert.equal(next.slots.other[1],456);
assert.equal(next.prefs['game:'+to+'|Video'],3);
assert.equal(next.prefs['layout:game:'+to+'|vn'],4);
assert.equal(next.prefs['skipAuto.'+to],true);
assert.deepEqual(next.prefs['cover.frame.'+newHash+'|capa'],[1,2,3]);
assert.equal(next.prefs['cover.frame.'+oldHash+'|capa'],undefined);
assert.equal(next.mappings['game:'+to+'|Jogador 1|A'],'KeyA');
assert.equal(next.v4.configs['game:'+to].video,3);
assert.equal(next.v4.configs['layout:game:'+to+'|vn'][0][0],'A');
assert.equal(next.v4.profiles['game:'+to].custom.scope,'game:'+to);
assert.equal(next.v4.profiles['game:'+to].custom.gameId,to);
assert.equal(next.v4.profiles['game:'+to].custom.mappings['game:'+to+'|A'],'KeyA');
assert.equal(next.v4.combos['game:'+to][0].target,'A');
assert.equal(next.v4.controlStyles['game:'+to+'|vn'].A.opacity,80);
assert.equal(next.v4.activeProfiles['game:'+to],'custom');
assert.equal(next.v10.translations['game:'+to].gameId,to);
assert.equal(next.v10.translations['game:'+to].source[0].text,'olá');
assert.equal(next.v11.slotNames[to][1],'Nome');
assert.equal(next.v11.nativeRefs[to][0].name,'save.sav');
assert.equal(next.v11.trans['game:'+to].drafts[1],'rascunho');
assert.equal(next.v11.slotRecovery[to][1],'recovery');
assert.equal(state.slots[from][1],123);
assert.equal(state.v10.translations['game:'+from].gameId,from);
assert.equal(context.planIdentityRemap109(next,from,to,oldHash,newHash).slots[to][1],123);

for(const [label,target,hash] of [['rename','saf53:vn:content://renamed',oldHash],['move','saf53:vn:content://moved',oldHash],['update','saf53:vn:content://old',newHash],['copy','saf53:vn:content://copied',oldHash]]){
  const result=context.planIdentityRemap109(state,from,target,oldHash,hash);
  assert.equal(result.slots[target][1],123,label);
  assert.equal(result.v10.translations['game:'+target].gameId,target,label);
}

const cover={blob:'cover'},otherCover={blob:'other'};
const records={[from+'|capa']:cover,'other|capa':otherCover};
const copied=context.planIdentityRecords109(records,from,to,true,'Capas');
assert.equal(copied[from+'|capa'],cover);
assert.equal(copied[to+'|capa'],cover);
assert.equal(copied['other|capa'],otherCover);
const moved=context.planIdentityRecords109(records,from,to,false,'Capas');
assert.equal(moved[from+'|capa'],undefined);
assert.equal(moved[to+'|capa'],cover);
assert.throws(()=>context.planIdentityRecords109({...records,[to+'|capa']:otherCover},from,to,true,'Capas'),/Capas conflitantes/);
assert.throws(()=>context.planIdentityRemap109({...state,slots:{...state.slots,[to]:{1:999}}},from,to),/conflitantes/);
assert.throws(()=>context.planIdentityRemap109({...state,v10:{translations:{...state.v10.translations,['game:'+to]:{source:[]}}}},from,to),/conflitantes/);
assert.equal(context.identityRemapKey109('unrelated:'+from,from,to), 'unrelated:'+from);
assert.throws(()=>context.planIdentityRemap109({[from]:'value'},from,'__proto__'),/Chave inválida/);
assert.throws(()=>context.planIdentityRecords109({[from]:cover},from,'__proto__',true,'Capas'),/Chave inválida/);

const coverContext=vm.createContext({
  coverKey38:(id,shape)=>id+'|'+shape,
  coverRecords38:{[from+'|capa']:cover,[to+'|3x4']:otherCover},
  coverFolderHandles38:{},
  external106:new Map()
});
vm.runInContext(source.slice(source.indexOf('function coverIdentities38'),source.indexOf('function customCover38',source.indexOf('function coverIdentities38'))),coverContext);
assert.equal(coverContext.exactCover38({id:to,aliases106:[from]},'capa'),cover);
assert.equal(coverContext.exactCover38({id:to,aliases106:[from]},'3x4'),otherCover);
coverContext.coverRecords38={ [from+'|capa']:cover,['older|capa']:otherCover };
assert.equal(coverContext.exactCover38({id:to,aliases106:[from,'older']},'capa'),undefined);
coverContext.coverRecords38={[from+'|capa']:cover,[to+'|capa']:otherCover};
assert.equal(coverContext.exactCover38({id:to,aliases106:[from]},'capa'),otherCover);

function aliasFixture(){
  const g={id:from,sha106:oldHash,sourceUri53:'content://old',entryUri53:'content://old/script.rpy',name:'Jogo'};
  const patch={id:to,sha106:newHash,sourceUri53:'content://new',entryUri53:'content://new/script.rpy'};
  const initial={games:[g],prefs:state.prefs,slots:state.slots,mappings:state.mappings,layouts:{},enabled:{},v4:state.v4,v10:state.v10,v11:state.v11};
  let raw=JSON.stringify(initial),fail=false;
  const ctx=vm.createContext({
    games:[g],prefs:structuredClone(state.prefs),slots:structuredClone(state.slots),mappings:structuredClone(state.mappings),layouts:{},enabled:{},
    V4:structuredClone(state.v4),P10:structuredClone(state.v10),F11:structuredClone(state.v11),
    coverRecords38:{[from+'|capa']:cover},coverFolderHandles38:{[from]:{handle:'old'}},external106:new Map([[from,{capa:'external'}]]),nativeOriginal38:new Map(),
    ready106:new Set([from]),libraryDirtyCovers109:new Set([from]),syncQueue108:new Map(),localPending59:new Map(),localLast59:new Map(),editGame10:'',
    libraryKey:'forja-visual-v1',savedSections:{},sectionSnapshot:()=>({}),originalKey38:g=>JSON.stringify([g.id,g.sha106||'',g.sourceUri53||'']),
    refreshCoverUrls38(){},storeCovers38:async()=>{},coverDB38:async()=>{},toast(){},
    localStorage:{getItem:()=>raw,setItem:(key,value)=>{if(fail)throw Error('quota');raw=value},removeItem:()=>{raw=''}}
  });
  vm.runInContext(planner,ctx);
  vm.runInContext(source.slice(source.indexOf('function identityReplace109'),source.indexOf('window.ForjaSync106')),ctx);
  ctx.patch=patch;
  return {ctx,g,patch,getRaw:()=>raw,setFail:value=>{fail=value}};
}
{
  const {ctx,g,patch,getRaw}=aliasFixture();
  assert.equal(ctx.alias106(ctx.games[0],to,patch),true);
  assert.equal(g.id,to);
  assert.equal(g.sha106,newHash);
  assert.equal(JSON.stringify(g.aliases106),JSON.stringify([from]));
  const saved=JSON.parse(getRaw());
  assert.equal(saved.slots[to][1],123);
  assert.equal(saved.slots[from],undefined);
  assert.equal(saved.v10.translations['game:'+to].gameId,to);
  assert.equal(saved.games[0].id,to);
  assert.equal(ctx.coverRecords38[from+'|capa'],cover);
  assert.equal(ctx.coverRecords38[to+'|capa'],cover);
}
{
  const {ctx,g,patch,getRaw}=aliasFixture();
  ctx.slots[to]={1:999};
  const before=getRaw();
  assert.equal(ctx.alias106(ctx.games[0],to,patch),false);
  assert.equal(g.id,from);
  assert.equal(getRaw(),before);
}
{
  const {ctx,g,patch,getRaw}=aliasFixture();
  ctx.coverRecords38[to+'|capa']=otherCover;
  const before=getRaw();
  assert.equal(ctx.alias106(ctx.games[0],to,patch),false);
  assert.equal(g.id,from);
  assert.equal(getRaw(),before);
}
{
  const {ctx,g,patch,getRaw,setFail}=aliasFixture();
  const before=getRaw();setFail(true);
  assert.equal(ctx.alias106(ctx.games[0],to,patch),false);
  assert.equal(g.id,from);
  assert.equal(getRaw(),before);
}
{
  const {ctx,g,getRaw}=aliasFixture();
  assert.equal(ctx.alias106(ctx.games[0],from,{sha106:newHash}),true);
  assert.equal(g.id,from);
  assert.equal(g.sha106,newHash);
  assert.equal(g.aliases106,undefined);
  const saved=JSON.parse(getRaw());
  assert.equal(saved.prefs['cover.frame.'+newHash+'|capa'][0],1);
  assert.equal(saved.prefs['cover.frame.'+oldHash+'|capa'],undefined);
}
console.log('P1-02: identity remap, six data groups, aliases, conflicts, rollback and rename/move/update/copy OK');

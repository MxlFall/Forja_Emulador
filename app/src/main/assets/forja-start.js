(async()=>{'use strict';
const classic158=new Set('sg1000 ms md gg cd 32x atari 2600 7800 lynx pce pcecd neo ngp ws coleco intv mini x68'.split(' '));
// BEGIN restore recovery decision
function restoreRecovery80(journal,current){
  if(!journal)return 'none';
  if(typeof journal.target!=='string'||!journal.previous||typeof journal.previous!=='object'||Array.isArray(journal.previous))throw Error('Registro de recuperação inválido.');
  return current===journal.target?'commit':'rollback';
}
// END restore recovery decision
const restoreMarker80='forja-restore-pending80',restoreJournal80='restoreJournal80';
function restoreDatabase80(){return new Promise((resolve,reject)=>{
  const req=indexedDB.open('forja-original-v1',1);
  req.onupgradeneeded=()=>req.result.createObjectStore('pack');
  req.onsuccess=()=>resolve(req.result);req.onerror=()=>reject(req.error);req.onblocked=()=>reject(Error('Armazenamento ocupado.'));
})}
async function restoreTransaction80(work){
  const db=await restoreDatabase80();
  try{await new Promise((resolve,reject)=>{
    const tx=db.transaction('pack','readwrite'),st=tx.objectStore('pack');
    tx.oncomplete=resolve;tx.onerror=()=>reject(tx.error);tx.onabort=()=>reject(tx.error||Error('Operação cancelada.'));
    try{work(st,tx)}catch(e){tx.abort();reject(e)}
  })}finally{db.close()}
}
async function recoverRestore80(){
  if(localStorage.getItem(restoreMarker80)!=='1')return;
  await restoreTransaction80((st,tx)=>{
    const req=st.get(restoreJournal80);
    req.onsuccess=()=>{
      try{
        const journal=req.result,decision=restoreRecovery80(journal,localStorage.getItem('forja-visual-v1'));
        if(decision==='rollback')st.put(journal.previous,'covers38');
        if(decision!=='none')st.delete(restoreJournal80);
      }catch(e){tx.abort()}
    };
  });
  localStorage.removeItem(restoreMarker80);
}
async function stageRestore80(target,covers){
  localStorage.setItem(restoreMarker80,'1');
  await restoreTransaction80((st,tx)=>{
    const req=st.get('covers38');
    req.onsuccess=()=>{
      try{
        const previous=req.result||{};
        st.put({target,previous},restoreJournal80);
        st.put({...previous,...covers},'covers38');
      }catch(e){tx.abort()}
    };
  });
}
  // BEGIN root migration planning
  // Pure transaction plan. The native side must still prove that the parent
  // and renamed folder are the same objects before applying this plan.
  function planRootLibrary109(data,rows,oldName,newName){
    if(!data||!Array.isArray(data.games)||!Array.isArray(rows)||rows.length>4096||
        typeof oldName!=='string'||!/^\.?forja$/i.test(oldName)||!['.Forja','Forja'].includes(newName)||oldName.toLowerCase()===newName.toLowerCase())
      throw Error('Migração inválida');
    const from=new Map(),to=new Map();
    for(const r of rows){
      if(!r||!['from','to','oldUri','uri','oldEntryUri','entryUri'].every(k=>typeof r[k]==='string'&&r[k].length<=8192)||
          r.from===r.to||from.has(r.from)||to.has(r.to))throw Error('Identidade duplicada ou inválida');
      const m=/^saf53:([a-z0-9]{1,16}):/.exec(r.from);
      if(!m)throw Error('Identidade inválida');
      const oldBase=m[0]+r.oldUri,newBase=m[0]+r.uri;
      const suffix=r.from.slice(oldBase.length);
      if(!r.from.startsWith(oldBase)||r.to!==newBase+suffix||
          (suffix!==''&&(!['nes','snes','n64','gb','gbc','gba','ps1',...(typeof classic158==='undefined'?[]:classic158)].includes(m[1])||suffix!=='\n'+r.member||
            !r.member||/[\\\x00-\x1f\x7f]/.test(r.member)||r.member.split('/').some(x=>!x||x==='.'||x==='..'))))
        throw Error('Identidade inválida');
      from.set(r.from,r);to.set(r.to,r);
    }
    const ids=new Set();
    for(const g of data.games){
      const r=from.get(g.id)||to.get(g.id);
      if(r&&(g.sourceUri53!==(g.id===r.from?r.oldUri:r.uri)||
             g.entryUri53!==(g.id===r.from?r.oldEntryUri:r.entryUri)||
             (r.member||'')!==(g.archiveMember60||'')))throw Error('Origem mudou');
      const id=r?r.to:g.id;
      if(ids.has(id))throw Error('Identidade de destino já cadastrada');
      ids.add(id);
    }
    for(const r of rows)if(!ids.has(r.to))throw Error('Jogo não está mais cadastrado');
    const prefixes=['','game:','layout:game:','skipAuto.','view.','cover.shape.'];
    function rekey(k){
      const i=k.indexOf('saf53:');
      if(i<0||!prefixes.includes(k.slice(0,i)))return k;
      const rest=k.slice(i);
      let r=from.get(rest),end=rest.length;
      if(!r)for(let j=rest.lastIndexOf('|');j>=0;j=rest.lastIndexOf('|',j-1)){
        if(from.has(rest.slice(0,j))){r=from.get(rest.slice(0,j));end=j;break}
        if(!j)break;
      }
      return r?k.slice(0,i)+r.to+rest.slice(end):k;
    }
    function clone(node,depth=0){
      if(depth>64)throw Error('Configuração profunda');
      if(!node||typeof node!=='object')return node;
      if(Array.isArray(node))return node.map(v=>clone(v,depth+1));
      const out=Object.create(null);
      for(const [k,v] of Object.entries(node)){
        if(['__proto__','prototype','constructor'].includes(k))throw Error('Chave inválida');
        const name=rekey(k),next=k==='gameId'&&typeof v==='string'&&from.has(v)?from.get(v).to:clone(v,depth+1);
        if(Object.prototype.hasOwnProperty.call(out,name)&&JSON.stringify(out[name])!==JSON.stringify(next))
          throw Error('Configurações conflitantes');
        out[name]=next;
      }
      return out;
    }
    const next=clone(data);
    next.games=data.games.map(g=>{
      const r=from.get(g.id)||to.get(g.id),value=clone(g);
      if(r){
        value.id=r.to;value.sourceUri53=r.uri;value.entryUri53=r.entryUri;
        if(value.extractedUri64){
          if(value.extractedUri64!==r.oldUri&&value.extractedUri64!==r.uri)throw Error('Vínculo de extração divergente');
          value.extractedUri64=r.uri;
        }
        delete value.libraryData109;
      }
      // Public extraction directories physically move with the root, even
      // for games whose source was external to that root.
      const path=value.lastPublicExtraction88?.path;
      if(typeof path==='string'&&path.startsWith(oldName+'/'))
        value.lastPublicExtraction88.path=newName+path.slice(oldName.length);
      const backupPath=value.backup109?.path;
      if(typeof backupPath==='string'&&backupPath.startsWith(oldName+'/')){
        value.backup109.path=newName+backupPath.slice(oldName.length);
        delete value.backup109.location;
      }
      return value;
    });
    return next;
  }
  function planRootCovers109(records,rows){
    const next={...records};
    for(const r of rows)for(const shape of ['capa','1x1','3x4','4x3']){
      const old=r.from+'|'+shape,key=r.to+'|'+shape;
      if(!Object.prototype.hasOwnProperty.call(next,old))continue;
      if(Object.prototype.hasOwnProperty.call(next,key)&&next[key]!==next[old])throw Error('Capas conflitantes');
      next[key]=next[old];delete next[old];
    }
    return next;
  }
  // END root migration planning

  // BEGIN identity data remapping
  function identityRemapKey109(key,from,to,fromHash,toHash){
    if(typeof key!=='string')return key;
    if(fromHash&&toHash&&fromHash!==toHash){
      const prefix='cover.frame.'+fromHash+'|';
      if(key.startsWith(prefix))return 'cover.frame.'+toHash+'|'+key.slice(prefix.length);
    }
    const at=key.indexOf(from);
    if(at<0)return key;
    const prefix=key.slice(0,at),suffix=key.slice(at+from.length);
    if(!['','game:','layout:game:','skipAuto.','view.','cover.shape.','cover.frame.'].includes(prefix))return key;
    if(suffix&&suffix[0]!=='|'&&suffix[0]!='\n')return key;
    return prefix+to+suffix;
  }
  function identityMergeClone109(left,right,depth=0){
    if(depth>64||!left||!right||typeof left!=='object'||typeof right!=='object'||Array.isArray(left)||Array.isArray(right))throw Error('Configurações conflitantes');
    const out={...left};
    for(const [key,value] of Object.entries(right)){
      if(['__proto__','prototype','constructor'].includes(key))throw Error('Chave inválida');
      if(Object.prototype.hasOwnProperty.call(out,key)){
        if(JSON.stringify(out[key])!==JSON.stringify(value))out[key]=identityMergeClone109(out[key],value,depth+1);
      }else out[key]=value;
    }
    return out;
  }
  function identityRemapClone109(value,from,to,fromHash,toHash,depth=0,merge=false){
    if(depth>64)throw Error('Configuração profunda');
    if(Array.isArray(value))return value.map(item=>identityRemapClone109(item,from,to,fromHash,toHash,depth+1,merge));
    if(!value||typeof value!=='object')return value;
    const out={};
    for(const [key,item] of Object.entries(value)){
      if(['__proto__','prototype','constructor'].includes(key))throw Error('Chave inválida');
      const name=identityRemapKey109(key,from,to,fromHash,toHash);
      if(['__proto__','prototype','constructor'].includes(name))throw Error('Chave inválida');
      let reference;
      if(key==='scope'&&item==='game:'+from)reference='game:'+to;
      else if((key==='gameId'||key==='game')&&(item===from||item==='game:'+from))reference=item===from?to:'game:'+to;
      const next=reference!==undefined?reference:identityRemapClone109(item,from,to,fromHash,toHash,depth+1,merge);
      if(Object.prototype.hasOwnProperty.call(out,name)){
        if(JSON.stringify(out[name])!==JSON.stringify(next)){
          if(!merge)throw Error('Configurações conflitantes');
          out[name]=identityMergeClone109(out[name],next,0);
        }
      }else out[name]=next;
    }
    return out;
  }
  function planIdentityRemap109(data,from,to,fromHash,toHash,merge=false){
    if(!data||typeof data!=='object'||typeof from!=='string'||typeof to!=='string'||!from||!to||from.length>8192||to.length>8192||from===to&&(!fromHash||!toHash||fromHash===toHash))
      throw Error('Identidade inválida');
    return identityRemapClone109(data,from,to,fromHash,toHash,0,merge);
  }
  function planIdentityRecords109(records,from,to,keep,label){
    if(!records||typeof records!=='object'||Array.isArray(records))throw Error('Registro inválido');
    const next={...records};
    for(const [key,value] of Object.entries(records)){
      const name=identityRemapKey109(key,from,to);
      if(['__proto__','prototype','constructor'].includes(name))throw Error('Chave inválida');
      if(name===key)continue;
      if(Object.prototype.hasOwnProperty.call(records,name)&&records[name]!==value||Object.prototype.hasOwnProperty.call(next,name)&&next[name]!==value)
        throw Error(label+' conflitantes');
      next[name]=value;
      if(!keep)delete next[key];
    }
    return next;
  }
  // END identity data remapping

// The native journal gates normal startup until both launcher storage and
// IndexedDB have been confirmed. Replaying either half is safe.
let rootMigrationBusy109=false,rootMigrationHandler109=null;
window.ForjaRootMigrationEvent109=result=>rootMigrationHandler109?.(result);
function rootMigrationScreen109(text,blocked=false){
  let overlay=document.querySelector('#root-migration109');
  if(!overlay){
    overlay=document.createElement('div');overlay.id='root-migration109';overlay.setAttribute('role','alert');
    overlay.style.cssText='position:fixed;inset:0;z-index:2147483647;display:flex;align-items:center;justify-content:center;flex-direction:column;gap:16px;padding:24px;background:#191919;color:#d7b66d;text-align:center';
    document.body.appendChild(overlay);
  }
  overlay.replaceChildren();
  const title=document.createElement('strong');title.textContent='Pasta Forja';overlay.appendChild(title);
  const message=document.createElement('div');message.textContent=text;overlay.appendChild(message);
  if(!blocked){const progress=document.createElement('progress');progress.style.accentColor='#d7b66d';overlay.appendChild(progress);}
  else{
    const advice=document.createElement('small');advice.textContent='Não apague, mova ou renomeie as pastas durante a recuperação.';overlay.appendChild(advice);
    for(const [label,run] of [['Tentar novamente',()=>window.ForjaFolders.resumeRootMigration109()],['Autorizar pasta-pai',()=>window.ForjaFolders.authorizeRootRecovery109()]]){
      const button=document.createElement('button');button.textContent=label;button.style.cssText='padding:10px 16px;background:#292929;color:#d7b66d;border:1px solid #b59a62;border-radius:6px';
      button.onclick=()=>{rootMigrationScreen109('Verificando a pasta…');try{run()}catch(e){rootMigrationScreen109('Não foi possível recuperar a migração.',true)}};
      overlay.appendChild(button);
    }
  }
}
function rootMigrationClear109(){
  rootMigrationBusy109=false;rootMigrationHandler109=null;document.querySelector('#root-migration109')?.remove();
}
function rootMigrationData109(event){
  const data=JSON.parse(localStorage.getItem('forja-visual-v1')||'{"games":[]}');
  if(!Array.isArray(data.games))data.games=[];
  return JSON.stringify(planRootLibrary109(data,event.rows,event.oldName,event.newName));
}
function rootMigrationCoverFolders109(records,rows){
  const next={...records};
  for(const r of rows){
    if(!Object.prototype.hasOwnProperty.call(next,r.from))continue;
    if(Object.prototype.hasOwnProperty.call(next,r.to))throw Error('Vínculos de pastas de capas conflitantes');
    next[r.to]=next[r.from];delete next[r.from];
  }
  return next;
}
async function rootMigrationCovers109(event,publish){
  await restoreTransaction80((st,tx)=>{
    const covers=st.get('covers38'),folders=st.get('coverFolders38');
    let ready=0;
    const done=()=>{
      if(++ready!==2)return;
      try{
        const next=planRootCovers109(covers.result||{},event.rows);
        const nextFolders=rootMigrationCoverFolders109(folders.result||{},event.rows);
        if(publish){st.put(next,'covers38');st.put(nextFolders,'coverFolders38');}
      }catch(e){tx.abort()}
    };
    covers.onsuccess=done;folders.onsuccess=done;
  });
}
function rootMigrationFlow109(start,startup=false){
  rootMigrationBusy109=true;
  rootMigrationScreen109(startup?'Verificando migração interrompida…':'Preparando a troca de nome…');
  return new Promise(resolve=>{
    let processing=false,problem='';
    rootMigrationHandler109=async event=>{
      if(!event||processing)return;
      processing=true;
      try{
        if(event.phase==='plan'){
          try{
            rootMigrationData109(event);
            await rootMigrationCovers109(event,false);
            rootMigrationScreen109('Renomeando e preservando os dados…');
            window.ForjaFolders.commitRootMigration109(event.token,true);
          }catch(e){problem='Não foi possível preparar a biblioteca: '+e.message;window.ForjaFolders.commitRootMigration109(event.token,false)}
        }else if(event.phase==='ready'){
          rootMigrationScreen109('Confirmando jogos, configurações e capas…');
          const target=rootMigrationData109(event);
          await rootMigrationCovers109(event,true);
          localStorage.setItem('forja-visual-v1',target);
          if(localStorage.getItem('forja-visual-v1')!==target)throw Error('Biblioteca não confirmada');
          window.ForjaFolders.acknowledgeRootMigration109(event.token);
        }else if(event.phase==='blocked'){
          rootMigrationScreen109(event.message||'A pasta precisa ser conferida.',true);
        }else if(event.phase==='complete'||event.phase==='cancelled'){
          rootMigrationClear109();
          resolve({complete:event.phase==='complete',message:problem||event.message});
        }
      }catch(e){
        rootMigrationScreen109(e.message||'Não foi possível confirmar a biblioteca.',true);
      }finally{processing=false}
    };
    try{start()}catch(e){rootMigrationClear109();resolve({complete:false,message:e.message})}
  });
}
try{
if(typeof window.ForjaFolders!=='undefined'){
  await recoverRestore80();
  if(window.ForjaFolders.rootMigrationPending109?.())await rootMigrationFlow109(()=>window.ForjaFolders.resumeRootMigration109(),true);
}
const systems=[
['Sega SG-1000','SEGA','sg1000','Genesis Plus GX','sg,sg1000'],
['PC Engine CD','NEC','pcecd','Beetle PCE Fast','cue,chd,m3u'],
['Intellivision','Mattel','intv','FreeIntv','int,rom'],
['3DO','Panasonic','3do','Opera','iso,chd,cue'],['Nintendo 3DS','Nintendo','3ds','Citra','3ds,cci,cxi'],['Arcade','Arcade','arcade','FinalBurn Neo, MAME 2003 Plus, MAME 2010','zip,7z'],['Atari 8-bit','Atari','atari','Atari800','atr,xex,atx'],['Atari 2600','Atari','2600','Stella 2014','a26'],['Atari 7800','Atari','7800','ProSystem','a78'],['Atari Lynx','Atari','lynx','Handy','lnx'],['ColecoVision','Coleco','coleco','Gearcoleco','col,rom,bin'],['Dreamcast','SEGA','dc','Flycast','gdi,cdi'],['GameCube','Nintendo','gc','Dolphin','gcm,rvz'],['Game Boy','Nintendo','gb','gambatte','gb,dmg'],['Game Boy Advance','Nintendo','gba','beetle-gba','gba,agb'],['Game Boy Color','Nintendo','gbc','gambatte','gbc'],['Nintendo 64','Nintendo','n64','Mupen64Plus-Next','n64,v64,z64'],['Nintendo DS','Nintendo','nds','Nintendo DS, melonDS, melonDS DS','nds'],['Neo Geo','SNK','neo','Geolith','neo'],['Nintendo NES','Nintendo','nes','FCEUmm','nes,unf,unif,fds'],['Neo Geo Pocket','SNK','ngp','Beetle NGP','ngp,ngc'],['PC Engine','NEC','pce','Beetle PCE Fast','pce,sgx'],['Pokémon Mini','Nintendo','mini','PokeMini','min'],['PlayStation','Sony','ps1','PCSX-ReARMed','bin,cue,img,iso,pbp,chd,m3u'],['PlayStation 2','Sony','ps2','AetherSX2 (referência)','iso,chd,cso,gz'],['PlayStation Portable','Sony','psp','PPSSPP','iso,cso,pbp'],['Sharp X68000','Sharp','x68','PX68k','dim,xdf,m3u'],['Sega Saturn','SEGA','saturn','Saturn, Beetle Saturn','cue,chd'],['Sega 32X','SEGA','32x','PicoDrive','32x'],['Sega CD','SEGA','cd','Genesis Plus GX','cue,chd,iso,m3u'],['Game Gear','SEGA','gg','Genesis Plus GX','gg'],['Mega Drive','SEGA','md','Genesis Plus GX','md,gen,smd'],['Master System','SEGA','ms','Genesis Plus GX','sms'],['Super Nintendo','Nintendo','snes','Snes9x','sfc,smc'],['Wii','Nintendo','wii','Dolphin','wbfs,iso'],['WonderSwan','Bandai','ws','Beetle WonderSwan','ws,wsc'],['Visual Novel','PC','vn','Ren’Py 7, Ren’Py 8','rpy,rpyc,rpa'],['RPG Maker','PC','rpgm','RPG Maker XP, RPG Maker VX, RPG Maker VX Ace, RPG Maker MV, RPG Maker MZ, EasyRPG (referência)','rpgproject,rmmzproject,rvproj,rvproj2,rxproj'],['Construct','PC','construct','Construct 2, Construct 3','c2runtime,c3runtime'],['TyranoBuilder','PC','tyrano','TyranoBuilder','tyrano'],['Twine','PC','twine','Twine','twine'],['HTML5 / JavaScript','PC','html5','HTML5 / JavaScript','html,htm'],['Electron','PC','electron','Electron','asar'],['Adobe Flash','PC','flash','Ruffle (referência)','swf'],['Java ME','Celular antigo','j2me','Java ME · MIDP','jar,jad'],['Jogos Android','Android','android','','apk,xapk,apks']
].map(([name,brand,id,cores,ext])=>({name,brand,id,cores:cores.split(', ').filter(Boolean),ext:ext.split(',')}));
const paths={menu:'M3 6h18M3 12h18M3 18h18',back:'m15 5-7 7 7 7M8 12h13',search:'M21 21l-5-5M18 10a8 8 0 1 1-16 0 8 8 0 0 1 16 0',more:'M12 4v1M12 11v1M12 18v1',settings:'M12 8a4 4 0 1 0 0 8 4 4 0 0 0 0-8M9 2h6l.6 3 2.5 1.5 3-.9 2 4-2.2 2.3v2l2.2 2.3-2 4-3-.9-2.5 1.5L15 22H9l-.6-3-2.5-1.5-3 .9-2-4 2.2-2.3v-2L.9 9.6l2-4 3 .9L8.4 5z',game:'M7 6h10c3 0 4 3 5 8l.5 3c.3 2-2 3-3.5 1.5L16 15H8l-3 3.5C3.5 20 1 19 1.5 17l.5-3c1-5 2-8 5-8zM5 10h6M8 7v6M16 10h.1M19 12h.1',folder:'M3 5h7l2 3h9v12H3z',add:'M12 4v16M4 12h16',library:'M3 4h3v16H3zM9 4h3v16H9zM15 5l4-1 4 15-4 1z',history:'M3 4v6h6M3 10a9 9 0 1 1 0 5M12 7v6l4 2',star:'m12 2 3 6 7 1-5 5 1 7-6-3-6 3 1-7-5-5 7-1z',chev:'m9 5 7 7-7 7',down:'m5 9 7 7 7-7',lock:'M5 10h14v11H5zM8 10V6a4 4 0 0 1 8 0v4',globe:'M12 2a10 10 0 1 0 0 20 10 10 0 0 0 0-20M2 12h20M12 2c6 6 6 14 0 20-6-6-6-14 0-20',download:'M12 3v13m-5-5 5 5 5-5M4 18v3h16v-3',upload:'M12 17V4m-5 5 5-5 5 5M4 18v3h16v-3',trash:'M4 6h16M6 6l1 15h10l1-15M9 6V3h6v3M10 10v7M14 10v7',sort:'M3 5h18M3 12h13M3 19h7',filter:'M3 4h18l-7 8v7l-4 2v-9z',play:'m8 4 13 8-13 8z',restart:'M3 3v6h6M3 9a9 9 0 1 1 1 9',save:'M4 3h13l4 4v14H3V3zM7 3v7h10V3M7 21v-7h10v7',screen:'M2 4h20v14H2zM8 22h8M12 18v4',audio:'M3 9h4l5-5v16l-5-5H3zM16 8c3 2 3 6 0 8M19 5c5 4 5 10 0 14',info:'M12 2a10 10 0 1 0 0 20 10 10 0 0 0 0-20M12 11v6M12 7h.01',close:'m5 5 14 14M19 5 5 19',check:'m4 12 5 5L20 6',eye:'M2 12s4-7 10-7 10 7 10 7-4 7-10 7-10-7-10-7zM12 9a3 3 0 1 0 0 6 3 3 0 0 0 0-6',flash:'m13 2-9 12h7l-1 8 10-13h-8z',phone:'M6 2h12v20H6zM10 18h4',chip:'M5 5h14v14H5zM9 9h6v6H9zM9 2v3M15 2v3M9 19v3M15 19v3M2 9h3M2 15h3M19 9h3M19 15h3',grid:'M3 3h7v7H3zM14 3h7v7h-7zM3 14h7v7H3zM14 14h7v7h-7z',key:'M3 5h18v14H3zM6 9h2M11 9h2M16 9h2M6 13h2M11 13h2M16 13h2M8 16h8',rotate:'M3 8a9 9 0 1 1 1 11M3 3v5h5',folderopen:'M3 6h7l2 3h9l-3 11H2z'};
const I=(name)=>'<svg class="icon" viewBox="0 0 24 24" aria-hidden="true"><path d="'+(paths[name]||paths.game)+'"/></svg>';
const tabs=['Início','Consoles','Todos','Favoritos','Histórico'];
const settingsData={
'Configurações':[['Aparência',[['Modo TV','phone','Interface para dispositivos sem tela sensível ao toque','toggle'],['Galeria de jogos','grid','Configurações de exibição da biblioteca','page']]],['Dispositivo',[['Controles','game','Configurações de entrada','page'],['Vídeo','screen','Configurações gráficas','page'],['Áudio','audio','Configurações de som','page']]],['Dados',[['Gerenciar dados de jogos','save','Exportar ou importar dados de jogos','page'],['Gerenciar arquivos','folder','Configurações do navegador de arquivos','page'],['Nome do jogador','key','Nome usado dentro do jogo','text']]],['Outros',[['Redefinir configurações','restart','Restaurar os padrões','reset'],['Idioma','globe','Português (Brasil)','choice',['Português (Brasil)','English','Español']],['Ajuda','info','','page'],['Sobre','info','','page']]]],
'Galeria de jogos':[['Aparência',[['Posicionar no último item','history','','toggle',true],['Destacar último item','star','','toggle',true]]]],
'Vídeo':[['Vídeo',[['Orientação da tela','rotate','','choice',['Automática','Retrato','Paisagem']],['Filtro de vídeo padrão','screen','','choice',['Linear (suave)','Nearest (nítido)','One-Pass Smoother','Two-Pass Smoother','Three-Pass Smoother','CRT','LCD']],['Modo de escala','screen','','choice',['Original','Proporcional','Tela cheia']],['Resolução renderizada','screen','','range',100,50,100],['Modo imersivo','screen','Ocultar barras do sistema','toggle',true],['Suporte a recortes da tela','phone','','toggle',true],['Exibir taxa de quadros','screen','','toggle']]],['Posição do vídeo',[['Posição vertical','screen','','choice',['Centro','Topo','Inferior','Personalizada']],['Posição horizontal','screen','','choice',['Centro','Esquerda','Direita','Personalizada']]]]],
'Áudio':[['Áudio',[['Ativar áudio','audio','','toggle',true],['Driver de áudio','audio','','choice',['Automático','OpenSL ES','Oboe']],['Modo de alto desempenho','flash','','toggle'],['Modo exclusivo','audio','','toggle'],['Volume do canal 1','audio','','range',100,0,100],['Volume do canal 2','audio','','range',100,0,100],['Mixagem de áudio','audio','','toggle'],['Reamostragem no turbo','audio','','toggle',true]]]],
'Controles':[['Tela sensível ao toque',[['Tela sensível ao toque','game','Personalizar layout dos botões','editor'],['DualShock','game','Usar dois analógicos','toggle'],['Ativar L3 e R3','game','','toggle'],['Modo D-pad','game','','choice',['Automático','Digital','Analógico','Ambos']],['Direções do D-pad','game','','choice',['8 direções','4 direções']],['Restringir analógico a 8 direções','game','','toggle'],['Desativar analógico para digital','game','','toggle'],['Limite analógico para digital','game','','range',30,1,99],['Ocultar botões','eye','Escolher botões que serão ocultados','hidebuttons']]],['Controles auxiliares',[['Gestos','phone','Personalizar gestos','page'],['Sensor','rotate','Configurações do acelerômetro','page']]],['Controles externos',[...Array.from({length:4},(_,i)=>['Jogador '+(i+1),'game','Mapeamento de gamepad/teclado','mapping']),['Vínculo multiplayer','game','Associar controles aos jogadores','mapping'],['Associação de mapeamento','key','','toggle'],['L1 + R1 abre menu','game','','toggle']]]],
'Gerenciar arquivos':[['Navegador',[['Mostrar arquivos e pastas ocultos','folder','','toggle'],['Aviso de extração','info','','toggle',true],['Ignorar arquivo compactado com um item','folder','','toggle',true],['Extrair para nova pasta','folder','','toggle']]]],
'Gerenciar dados de jogos':[['Dados',[['Exportar dados de jogos','upload','','export'],['Importar dados de jogos','download','','import'],['Comprimir estados salvos','save','','toggle',true],['Limpar arquivos temporários','trash','','demo'],['Limpar cache ao sair','trash','','toggle',true],['Limite de cache por plataforma','save','','range',2,2,10]]]],
'Gerenciar núcleos':[['Núcleos incluídos',[['Todos os núcleos','chip','Catálogo disponível desde o início','cores'],['Núcleo padrão por console','settings','Escolher o motor de referência preferido','defaultcores'],['Processo separado','chip','','toggle']]]],
'Configurações do núcleo':[['Núcleo',[['Modo de emulação','chip','','choice',['Automático','Desempenho','Precisão']],['Otimização de loop','flash','','toggle',true],['Frameskip','screen','','choice',['Desativado','Automático','1','2','3']],['Configurações de vídeo','screen','','page','Vídeo'],['Configurações de áudio','audio','','page','Áudio'],['Usar BIOS externa','folder','','toggle'],['Selecionar BIOS','folder','','pick']]]],
'Configurações do jogo':[['Cheat',[['Cheats','flash','Adicionar ou editar códigos','page','Cheats']]],['DIP switches',[['Verificar DIP switches','settings','','demo']]],['Memória de backup',[['Exportar memória','upload','','demo'],['Importar memória','download','','pick'],['Redefinir memória','restart','','demo'],['Desfazer alteração','history','','demo']]],['Estado do jogo',[['Exportar estado salvo','save','','slots'],['Importar estado salvo','download','','pick']]]],
'Motor multimídia':[['Vídeo e áudio',[['Vídeo','screen','','page'],['Áudio','audio','','page'],['Velocidade do jogo','flash','','range',100,25,400]]]],
'Gestos':[['Gestos',[['Ativar gestos','phone','','toggle',true],['Deslizar para cima','game','','choice',['Nenhum','A','B','Start','Menu']],['Deslizar para baixo','game','','choice',['Nenhum','A','B','Start','Menu']],['Toque duplo','game','','choice',['Nenhum','A','B','Start','Menu']]]]],
'Sensor':[['Sensor',[['Ativar sensor','rotate','','toggle',true],['Sensibilidade','rotate','','range',50,0,100]]]],
'Cartões de memória':[['Dados',[['Selecionar cartão de memória','save','','pick'],['Exportar memória','upload','','demo'],['Importar memória','download','','pick']]]],
'Cheats':[['Cheats',[['Ativar cheats','flash','','toggle'],['Adicionar código','add','','text']]]]
};
const app=document.querySelector('#app'),$=s=>document.querySelector(s),esc=s=>String(s??'').replace(/[&<>"']/g,c=>({'&':'&amp;','<':'&lt;','>':'&gt;','"':'&quot;',"'":'&#39;'}[c]));
let stored={};try{stored=JSON.parse(localStorage.getItem('forja-visual-v1')||'{}')}catch{}
let games=Array.isArray(stored.games)?stored.games:[], prefs=stored.prefs||{}, slots=stored.slots||{}, mappings=stored.mappings||{}, layouts=stored.layouts||{}, enabled=stored.enabled||{}, page='home', stack=[], tab='Início', manufacturer=null, category=null, selected=null, selectedCore=null, search='', searching=false, modal=null, sort=prefs['game.sort']||'Nome (A–Z)', expanded={}, hideOverlay=false, editMode=false, slotMode='Salvar', chosenSlot=0, toastTimer, importTarget=null, calibrationTimer=null;
// BEGIN library persistence
// Keep the existing backup format. A full save must never temporarily drop
// the sections owned by the profile, PC settings and translation editors.
const libraryKey='forja-visual-v1';
function sectionSnapshot(data){
  return {v4:JSON.stringify(data?.v4),v10:JSON.stringify(data?.v10),v11:JSON.stringify(data?.v11)};
}
let savedSections=sectionSnapshot(stored);
function persistSection(key,value){
  try{
    const encoded=JSON.stringify(value);
    if(savedSections[key]===encoded)return;
    const data=JSON.parse(localStorage.getItem(libraryKey)||'{}');
    data[key]=value;
    localStorage.setItem(libraryKey,JSON.stringify(data));
    savedSections[key]=encoded;
  }catch{toast('Não foi possível guardar as preferências.')}
}
function saveLibrary(){
  try{
    const data={games,prefs,slots,mappings,layouts,enabled,v4:V4,v10:P10,v11:F11};
    const snapshot=sectionSnapshot(data);
    localStorage.setItem(libraryKey,JSON.stringify(data));
    savedSections=snapshot;
  }catch{toast('Não foi possível guardar as preferências.')}
}
let save=saveLibrary;
// END library persistence
function toast(t){$('#toast').textContent=t;$('#toast').style.display='block';clearTimeout(toastTimer);toastTimer=setTimeout(()=>$('#toast').style.display='none',2400)}
function icon(n,action,label){return '<button class="iconbtn" data-act="'+action+'" aria-label="'+esc(label)+'" title="'+esc(label)+'">'+I(n)+'</button>'}
function item(title,ico,sub,action,tail=''){return '<button class="pref" data-act="'+esc(action)+'">'+I(ico)+'<span class="info"><strong>'+esc(title)+'</strong>'+(sub?'<small>'+esc(sub)+'</small>':'')+'</span>'+tail+'</button>'}
function group(t,content){return '<div class="group-title">'+esc(t)+'</div>'+content}
function fileActions121(){return item('Autorizar arquivos, mídia e cartão SD','lock','','authorize121')+item('Escanear pasta Forja','folder','','scanForja121')+item('Escanear geral','search','','scanGeneral121')+item('Escolher manualmente','folderopen','','chooseGame121')+item('Busca automática na pasta Forja','search',prefs.automaticDiscovery57===true?'Ativada':'Desativada','autoDiscovery111')}
function go(p){stack.push({page,manufacturer,category,selected,selectedCore,tab,scope4:typeof scope4==='undefined'?'global':scope4});page=p;modal=null;searching=false;search='';render()}
function back(){if(modal){modal=null;render();return}if(searching){searching=false;search='';render();return}if(editMode){editMode=false;let s=stack.pop();if(s){page=s.page;manufacturer=s.manufacturer??null;category=s.category;selected=s.selected;selectedCore=s.selectedCore;tab=s.tab;if(s.scope4)scope4=s.scope4}else page='game';render();return}let s=stack.pop();if(s){Object.assign(window,{});page=s.page;manufacturer=s.manufacturer??null;category=s.category;selected=s.selected;selectedCore=s.selectedCore;tab=s.tab;if(s.scope4)scope4=s.scope4}else{page='home';manufacturer=null;category=null}render()}
function show(type,data={}){modal={type,...data};renderModal()}
function title(){return page==='home'?'Forja: Emulador':page==='manufacturer'?brandName(manufacturer):page==='category'?(category==='android'?'Android antigo':systems.find(x=>x.id===category)?.name)||'Consoles':page==='core'?selectedCore||'Menu do núcleo':page==='cores'?'Núcleos':page==='gameOptions'?(selected?.name||'Opções do jogo'):page==='slots'?slotMode+' estado':page==='mapping'?mappingTitle:page==='browser'?'Arquivos':page==='library'?'Biblioteca de jogos':page}
function top(){let isHome=page==='home';return '<header class="toolbar">'+icon(isHome?'menu':'back',isHome?'drawer':'back',isHome?'Menu':'Voltar')+(searching?'<input id="search" class="search" placeholder="Pesquisar..." value="'+esc(search)+'" autocomplete="off">':'<h1>'+esc(title())+'</h1>')+(['home','manufacturer','category','library','cores','browser'].includes(page)?icon(searching?'close':'search',searching?'endsearch':'search','Pesquisar'):'')+(['home','manufacturer','category','library'].includes(page)?icon('add','add','Adicionar jogos'):'')+icon('more','more','Mais opções')+'</header>'}
function bottom(){return '<nav class="bottom">'+[['settings','Configurações','settings'],['library','Biblioteca','library'],['folder','Arquivos','browser']].map(([i,t,a])=>'<button data-act="'+a+'">'+I(i)+esc(t)+'</button>').join('')+'</nav>'}
const brandOrder=['Nintendo','Sony','Atari','SEGA','PC','Celular antigo','Android','Arcade','SNK','NEC','Panasonic','Bandai','Coleco','Sharp','Mattel'];
// Forja — Dark Legacy. The display group is deliberately independent of the
// storage catalogue. Android and Java ME retain their own IDs and paths.
const artwork156={Nintendo:'nintendo',Sony:'sony_playstation',Atari:'atari',SEGA:'sega',PC:'pc',Celular:'celular',Arcade:'arcade',SNK:'snk',NEC:'nec',Panasonic:'panasonic',Bandai:'bandai',Coleco:'coleco',Sharp:'sharp'};
function group156(b){return b==='Android'||b==='Celular antigo'?'Celular':b}
function brandName(b){return b==='Sony'?'Sony PlayStation':group156(b)}
function platform156(s){return s?.id==='android'?'Android antigo':s?.name}
function displayGroups156(){
  return [...Object.keys(artwork156),'Mattel'].map(b=>[b,systems.filter(s=>group156(s.brand)===b)
    .sort((a,c)=>platform156(a).localeCompare(platform156(c),'pt-BR'))]).filter(([,ss])=>ss.length);
}
function count156(n,one,many){return n+' '+(n===1?one:many)}
function brandGrid(){
  const counts=new Map();
  for(const g of games)counts.set(g.system,(counts.get(g.system)||0)+1);
  const cards=displayGroups156().filter(([b,ss])=>
    [brandName(b),...ss.map(platform156)].join(' ').toLowerCase().includes(search.toLowerCase()));
  return '<div class="category-grid brand-grid dark156">'+cards.map(([b,ss])=>{
    const n=ss.reduce((m,s)=>m+(counts.get(s.id)||0),0);
    return '<button class="category brand-card" data-act="manufacturer:'+esc(b)+'">'+
      (artwork156[b]?'<img class="face156" width="640" height="360" decoding="async" alt="'+esc(brandName(b))+'" src="/dark-legacy/'+artwork156[b]+'.webp">':'<span class="face156" style="display:grid;place-items:center;aspect-ratio:16/9;background:#24211d;color:var(--gold)">Mattel</span>')+
      '<small><span>'+count156(ss.length,'plataforma','plataformas')+'</span><span>'+count156(n,'jogo','jogos')+'</span></small></button>';
  }).join('')+'</div>';
}
function catGrid(brand=null,occupied=false){
  const counts=new Map();
  for(const g of games)if(!occupied||!g.demo)counts.set(g.system,(counts.get(g.system)||0)+1);
  const ss=systems.filter(s=>(!occupied||counts.has(s.id))&&(!brand||group156(s.brand)===group156(brand))&&
    platform156(s).toLowerCase().includes(search.toLowerCase()));
  if(brand&&group156(brand)==='Celular')ss.sort((a,b)=>platform156(a).localeCompare(platform156(b),'pt-BR'));
  if(!ss.length)return '<div class="empty"><div>Nenhum console encontrado</div><small>Adicione jogos pelo botão + ou atualize a biblioteca.</small></div>';
  return '<div class="category-grid dark156">'+ss.map(s=>
    '<button class="category" data-act="category:'+s.id+'"><span class="face156"><strong>'+esc(platform156(s))+'</strong></span>'+
    '<small>'+count156(counts.get(s.id)||0,'jogo','jogos')+'</small></button>').join('')+'</div>';
}
function manufacturerScreen(){return '<main>'+catGrid(manufacturer)+'</main>'}
const viewModes=['Lista grande','Lista média','Lista pequena','Grade grande','Grade média','Grade pequena'];
function viewKey(){if(page==='home')return 'home:'+tab;if(page==='manufacturer')return 'manufacturer:'+manufacturer;if(page==='category')return 'console:'+category;return page}
function viewMode(){let key=viewKey();return prefs['view.'+key]||((page==='manufacturer'||page==='home'&&['Início','Consoles'].includes(tab))?'Grade média':'Lista média')}
function viewClass(){let v=viewMode();return (v.startsWith('Grade')?'view-grid':'view-list')+' size-'+(v.endsWith('grande')?'large':v.endsWith('pequena')?'small':'medium')}
function coverValid(v){return typeof v==='string'&&/^data:image\/(?:jpeg|png|webp);base64,[a-z0-9+/=]+$/i.test(v)&&v.length<450000}
function gameCover(g){return '<span class="thumb game-cover">'+(coverValid(g.cover)?'<img src="'+esc(g.cover)+'" alt="" loading="lazy" decoding="async">':'<span class="cover-fallback">'+I('game')+'<small>Sem capa</small></span>')+'</span>'}
function listGames(gs){let filtered=gs.filter(g=>match156(g,search));sortGames17(filtered);if(!filtered.length)return '<div class="empty">'+I(tab==='Favoritos'?'star':tab==='Histórico'?'history':'game')+'<div>Nenhum jogo encontrado</div><small>Toque em + para adicionar jogos.</small></div>';return '<div class="game-collection '+viewClass()+'">'+filtered.map(g=>'<button class="romrow" data-act="game:'+esc(g.id)+'">'+gameCover(g)+'<span class="info"><strong>'+esc(g.name)+'</strong><small>'+esc(systems.find(s=>s.id===g.system)?.name||'Sem categoria')+' · '+(g.version?'Versão '+esc(g.version)+' · ':'')+size106(g)+'</small></span>'+(g.favorite?'<span class="game-star">'+I('star')+'</span>':'')+'<span class="game-chevron">'+I('chev')+'</span></button>').join('')+'</div>'}
function fab(){return '<button class="fab" data-act="add" aria-label="Adicionar jogos">'+I('add')+'</button>'}
function home(){let content=tab==='Início'?brandGrid():tab==='Consoles'?catGrid():listGames(tab==='Favoritos'?games.filter(g=>g.favorite):tab==='Histórico'?games.filter(g=>g.last):games);return '<div class="tabs">'+tabs.map(t=>'<button class="'+(tab===t?'active':'')+'" data-act="tab:'+t+'">'+t+'</button>').join('')+'</div><main>'+content+'</main>'+bottom()}
function categoryScreen(){let s=systems.find(x=>x.id===category);return '<main>'+listGames(games.filter(g=>g.system===category))+'<div class="pill"><button data-act="back" aria-label="Voltar">'+I('back')+'</button><span>'+esc(s?.name)+'</span><button data-act="consoleconfig" aria-label="Configurações do console">'+I('settings')+'</button></div></main>'}
function defaultCore(s){let x=prefs['core.default.'+s.id];return s.cores.includes(x)?x:s.cores[0]}
function coreList(){let brands={};systems.filter(s=>s.cores.length).forEach(s=>{(brands[s.brand]??=[]).push(s)});return '<main><div class="notice core-notice">'+I('check')+' Todos os núcleos do catálogo estão disponíveis por padrão. Nesta base visual não há motores executáveis nem downloads.</div>'+Object.entries(brands).map(([brand,arr])=>'<button class="core-brand" data-act="expand:'+esc(brand)+'">'+I(expanded[brand]===false?'chev':'down')+'<b>'+esc(brandName(brand))+'</b><span>'+arr.reduce((n,s)=>n+s.cores.length,0)+'</span></button>'+(expanded[brand]===false?'':arr.map(s=>{let cores=s.cores.filter(c=>(c+' '+s.name).toLowerCase().includes(search.toLowerCase()));return cores.length?'<div class="core-console-title">'+esc(s.name)+'</div>'+cores.map(c=>'<div class="core-row"><button class="gear" data-act="core:'+esc(s.id)+'|'+esc(c)+'">'+I('game')+'</button><button style="text-align:left;flex:1;padding:5px 0" data-act="core:'+esc(s.id)+'|'+esc(c)+'">'+esc(c)+'<small>Disponível'+(defaultCore(s)===c?' · Padrão':'')+'</small></button><span class="core-available" aria-label="Disponível">'+I('check')+'</span></div>').join(''):''}).join(''))).join('')+'</main>'}
function gameOptions(){let g=selected;return '<main class="prefs">'+group('Opções do jogo',(['cd','pcecd','neo','coleco','intv','x68'].includes(g?.system)?item('Firmware e BIOS','chip','Importar arquivo ou pacote ZIP','firmware'):'')+(g?.system==='ps1'&&window.ForjaFolders?.choosePsBios115?item('BIOS do PlayStation','chip','Automática, HLE ou OpenBIOS','choosePsBios115'):'')+item('Continuar','play','Retomar a última sessão','resumeSelected38')+item('Reiniciar','restart','Iniciar novamente',retroRestartAction128(selected))+item('Carregar estado','download','Escolher estado salvo','loadSlot')+item('Vínculo multiplayer','game','Associar jogadores aos controles','mapping:Multiplayer')+item('Configurações do jogo','settings','Configurações avançadas do jogo','page:Configurações do jogo')+item(g?.favorite?'Remover dos favoritos':'Adicionar aos favoritos','star','','favorite')+item('Remover da lista','trash','','removegame'))+group('Seleção de jogos',item(g?.name||'Escolher um jogo','folder','Arquivo selecionado','add')+item('Importar um jogo','download','Selecionar arquivos do dispositivo','add')+item('Jogos recentes','history','','recent'))+group('Configurações da plataforma',item('Controles','game','Configurações de controle','page:Controles')+item('Configurações do console','settings','Configurações avançadas','consoleconfig')+item('Cartões de memória','save','','page:Cartões de memória')+item('Motor multimídia','screen','Configurações de áudio e vídeo','page:Motor multimídia'))+'</main>'}
function corePage(){let g=selected;return '<main class="prefs">'+group('Opções do jogo',(['cd','pcecd','neo','coleco','intv','x68'].includes(g?.system)?item('Firmware e BIOS','chip','Importar arquivo ou pacote ZIP','firmware'):'')+(g?.system==='ps1'&&window.ForjaFolders?.choosePsBios115?item('BIOS do PlayStation','chip','Automática, HLE ou OpenBIOS','choosePsBios115'):'')+item('Continuar','play','Retomar jogo','play')+item('Reiniciar','restart','Iniciar jogo',retroRestartAction128(selected))+item('Vínculo multiplayer','game','','mapping:Multiplayer')+item('Configurações do jogo','settings','','page:Configurações do jogo'))+group('Seleção de jogos',item('Escolher um jogo','folder','','add')+item('Importar um jogo','download','Selecionar arquivo no dispositivo','add')+item('Jogos recentes','history','','recent')+item('Filtrar nomes de arquivos','filter','','toggle:Filtrar nomes de arquivos'))+group('Núcleo',item('Controles','game','Configurações do núcleo atual','page:Controles')+item('Configurações do núcleo','chip','Configurações avançadas','page:Configurações do núcleo')+item('Cartões de memória','save','','page:Cartões de memória')+item('Menu do sistema','settings','','play')+item('Motor multimídia','screen','Áudio e vídeo','page:Motor multimídia'))+'</main>'}
function prefKey(t){return (['Configurações','Vídeo','Áudio','Gerenciar arquivos','Gerenciar dados de jogos','Gerenciar núcleos','Galeria de jogos'].includes(page)?'global':selectedCore||selected?.system||category||'global')+'|'+page+'|'+t}
function settings(){let sections=settingsData[page];if(!sections)return '<main class="prefs"><div class="about">'+I('info')+'<h2>'+esc(page)+'</h2><p>Forja · gerenciador de jogos e emuladores.</p></div></main>';return '<main class="prefs">'+sections.map(([g,rows])=>group(g,rows.map(([t,i,sub,type,val,min,max])=>{let k=prefKey(t),v=typeof prefValue4==='function'?prefValue4(t,val):prefs[k]??val;if(type==='range')return '<div class="range"><label>'+esc(t)+'<span id="val-'+esc(t.replace(/[^a-z0-9]/gi,''))+'">'+esc(v)+'</span></label><input data-pref="'+esc(k)+'" type="range" min="'+min+'" max="'+max+'" value="'+v+'"></div>';if(type==='toggle')return item(t,i,sub,'togglepref:'+k+'|'+(!!v),'<span class="toggle '+(v?'on':'')+'"></span>');if(type==='choice')return item(t,i,(typeof prefValue4==='function'?prefValue4(t,val[0]):prefs[k]||val[0])+(sub?' · '+sub:''),'choice:'+t,I('chev'));if(type==='text')return item(t,i,prefs[k]||sub,'text:'+t,I('chev'));return item(t,i,sub,type==='page'?'page:'+(val||t):type==='mapping'?'mapping:'+t:type,I('chev'))}).join(''))).join('')+'</main>'}
let mappingTitle='Jogador 1';
function buttons(){let id=typeof system4==='function'?system4():selected?.system||category||'n64';if(id==='n64')return ['L','R','Z','↑','↓','←','→','A','B','C↑','C↓','C←','C→','Start'];if(id==='ps1'||id==='psp')return ['L1','R1','L2','R2','↑','↓','←','→','△','○','×','□','Start','Select'];if(['nes','gb','gbc'].includes(id))return ['↑','↓','←','→','A','B','Start','Select'];if(id==='md')return ['↑','↓','←','→','A','B','C','X','Y','Z','Start'];return ['L','R','↑','↓','←','→','A','B','X','Y','Start','Select']}
function mapKey(b){return (category||selected?.system||'global')+'|'+mappingTitle+'|'+b}
function mapping(){return '<main class="prefs">'+group('Mapeamento de botões',buttons().map(b=>item(b,'game',mappings[mapKey(b)]||'Não atribuído','bind:'+b,I('chev'))).join(''))+group('Perfil',item('Limpar mapeamento','trash','','clearmap')+item('Restaurar padrão','restart','','defaultmap'))+'<div class="notice">Pressione uma tecla física ou digite um valor para testar a configuração. O protótipo não envia comandos a um motor.</div></main>'}
function gameLayout(){let id=typeof system4==='function'?system4():selected?.system||category||'n64';let base=[['D-pad',17,77,'pad'],['L',12,12,'shoulder'],['R',88,12,'shoulder'],['Menu',50,94,'menub'],['Start',58,82,'menub']];let bs=buttons().filter(x=>!['L','R','↑','↓','←','→','Start','Select'].includes(x));if(id==='n64'){base.push(['B',73,83,''],['A',87,83,''],['Z',12,30,'shoulder'],['C↑',83,45,''],['C←',73,55,''],['C→',93,55,''],['C↓',83,65,''])}else{bs.slice(0,10).forEach((b,i)=>base.push([b,76+(i%2)*13,57+Math.floor(i/2)*13,'']));base.push(['Select',42,82,'menub'])}return layouts[id]||base}
function renderGame(){let id=selected?.system||category||'n64',hidden=prefs['hidden:'+id]||[];return '<div class="game" id="gamezone"><div class="game-hint">'+(editMode?'Arraste os botões para editar o layout':'Motor de emulação ainda não integrado')+'</div><div class="game-screen">'+esc(selected?.name||(category==='android'?'Android antigo':systems.find(s=>s.id===category)?.name)||'Forja')+'<br>Sem vídeo de jogo</div>'+(editMode?'<div class="editorbar"><button data-act="editorreset">REDEFINIR</button><button data-act="editoradd">+ BOTÃO</button><button data-act="editorfinish">SALVAR</button></div>':'')+((hideOverlay&&!editMode?'<button style="position:absolute;inset:0;width:100%;color:transparent" data-act="showoverlay" aria-label="Mostrar controles">Mostrar</button>':'')+gameLayout().filter(x=>editMode||x[0]==='Menu'||(!hideOverlay&&!hidden.includes(x[0]))).map(([b,x,y,cl],i)=>'<button class="ctrl '+cl+'" data-control="'+esc(b)+'" data-index="'+i+'" style="left:'+x+'%;top:'+y+'%" '+(b==='Menu'&&!editMode?'data-act="gamemenu"':'')+'>'+esc(b==='D-pad'?'↑\n←  →\n↓':b)+'</button>').join(''))+'</div>'}
function slotList(){let key=selected?.id||'preview';let ss=slots[key]||{};return '<main><div class="slotinfo">'+(Object.keys(ss).length?'Estados demonstrativos':'Nenhum estado salvo disponível!')+'</div>'+Array.from({length:7},(_,i)=>'<button class="slot" data-act="slot:'+i+'"><input type="radio" tabindex="-1" '+(chosenSlot===i?'checked':'')+'><span class="frame"><span class="shot">'+I('screen')+'</span><strong>'+(i===0?'Slot rápido':'Slot '+i)+'</strong><small>'+esc(ss[i]?new Date(ss[i]).toLocaleString('pt-BR')+' · Simulação':'Vazio')+'</small></span></button>').join('')+'<div class="dialog-actions"><button data-act="back">Cancelar</button><button data-act="slotconfirm">'+slotMode+'</button></div></main>'}
function browser(){return '<main class="prefs">'+group('Armazenamento',item('Selecionar arquivo','folder','','pick')+item('Selecionar pasta','folderopen','','pickfolder'))+group('Biblioteca local',listGames(games))+'<div class="notice">O gerenciador de arquivos só pode acessar arquivos e pastas escolhidos por você. Nenhuma ROM é enviada ao servidor.</div></main>'}
function render(){let main=page==='home'?home():page==='manufacturer'?manufacturerScreen():page==='category'?categoryScreen():page==='cores'?coreList():page==='core'?corePage():page==='gameOptions'?gameOptions():page==='mapping'?mapping():page==='slots'?slotList():page==='browser'?browser():page==='library'?'<main>'+listGames(games)+'</main>':settings();const old=app.querySelector('main'),key=JSON.stringify([page,manufacturer,category,tab,search,sort]);
const positions=app.__listScroll116||(app.__listScroll116=new Map());
if(old?.dataset.list116)positions.set(old.dataset.list116,old.scrollTop);
if(positions.size>40)positions.delete(positions.keys().next().value);
const offset=positions.get(key)||0,html=page==='game'||page==='editor'?renderGame():top()+main;
if(app.__renderHtml116!==html){app.__renderHtml116=null;app.innerHTML=html;app.__renderHtml116=html}
renderModal();
const fresh=app.querySelector('main');
if(old&&fresh&&old!==fresh){
  const covers=new Map();
  old.querySelectorAll?.('.game-open38').forEach(row=>{const image=row.querySelector?.('.thumb img');if(image?.src)covers.set(row.dataset.act,image)});
  fresh.querySelectorAll?.('.game-open38').forEach(row=>{const image=row.querySelector?.('.thumb img'),previous=covers.get(row.dataset.act);if(previous&&image&&previous.src===image.src)image.replaceWith(previous)});
}
if(fresh?.querySelector('.game-collection')){fresh.dataset.list116=key;fresh.scrollTop=offset;
  if(offset>0&&fresh.scrollTop!==offset)requestAnimationFrame(()=>{if(fresh.isConnected)fresh.scrollTop=offset})}
if(searching){let e=$('#search');e.focus();e.setSelectionRange(e.value.length,e.value.length)}if(editMode)bindDrag()}
function dialog(title,html,actions='<button data-act="dismiss">FECHAR</button>'){return '<div class="dialog"><h2>'+esc(title)+'</h2>'+html+'<div class="dialog-actions">'+actions+'</div></div>'}
function menuRow(t,i,a){return '<button data-act="'+esc(a)+'">'+I(i)+esc(t)+'</button>'}
function renderModal(){document.querySelector('.shade')?.remove();if(!modal)return;let m=modal,html='';switch(m.type){case'drawer':html='<aside class="drawer"><div class="drawer-head">'+I('game')+'<strong>Forja: Emulador</strong><small>Base visual de referência</small></div>'+group('Núcleos',item('Menu de núcleos','chip','','cores')+item('Definir núcleo padrão','settings','','defaultcores'))+group('Aplicativo',item('Configurações','settings','','settings')+item('Biblioteca de jogos','library','','library'))+group('Outros',item('Política de privacidade','lock','','privacy'))+'</aside>';break;
case'more':html='<div class="menu">'+(['home','manufacturer','category','library','browser'].includes(page)?menuRow('Visualização','grid','viewmenu'):'')+menuRow('Pesquisar','search','search')+menuRow('Remover ROMs','trash','removeRoms')+menuRow('Ordenar','sort','sort')+menuRow('Filtrar plataformas','filter','filter')+menuRow('Exportar lista','upload','export')+menuRow('Importar lista','download','import')+menuRow('Configurações','settings','settings')+menuRow('Redefinir','restart','reset')+'</div>';break;
case'add':html=dialog('Adicionar jogos',window.ForjaFolders?fileActions121():item('Selecionar arquivos','folder','','pick')+item('Escanear pasta','folderopen','','pickfolder'));break;
case'choice':html=dialog(m.title,m.options.map(v=>item(v,'check','','choose:'+v)).join(''));break;
case'text':html=dialog(m.title,'<input id="dialogInput" class="field" value="'+esc(m.value||'')+'" placeholder="Digite aqui">','<button data-act="dismiss">Cancelar</button><button data-act="textconfirm">OK</button>');break;
case'game':html=dialog(selected?.name||'Jogo',item('Continuar','play','','resumeSelected38')+item('Reiniciar','restart','',retroRestartAction128(selected))+item('Carregar estado','download','','loadSlot')+item('Opções do jogo','game','','gameOptions')+item('Configurações do jogo','settings','','page:Configurações do jogo')+item(selected?.favorite?'Remover dos favoritos':'Adicionar aos favoritos','star','','favorite')+item('Detalhes','info','','details')+item('Remover da lista','trash','','removegame'));break;
case'gamemenu':html=dialog('Menu do jogo','<div class="gamepopup">'+[['rotate','Bloquear rotação','gamechoice:Rotação'],['game','D-pad','gamechoice:D-pad'],['audio','Áudio','gamechoice:Áudio'],['save','Salvar estado','saveSlot'],['download','Carregar estado','loadSlot'],['flash','Velocidade','gamechoice:Velocidade'],['eye','Ocultar controles','hideoverlay'],['game','Controles','page:Controles'],['settings','Núcleo','page:Configurações do núcleo'],['screen','Motor multimídia','page:Motor multimídia'],['settings','Config. gerais','settings'],['close','Sair','exitgame']].map(([i,t,a])=>'<button data-act="'+a+'">'+I(i)+esc(t)+'</button>').join('')+'</div>');break;
case'confirm':html=dialog(m.title,'<p>'+esc(m.message)+'</p>','<button data-act="dismiss">Cancelar</button><button data-act="'+esc(m.action)+'">OK</button>');break;
case'bind':html=dialog('Mapear '+m.button,'<p>Pressione uma tecla física ou informe um botão.</p><input id="bindInput" class="field" placeholder="Ex.: KeyA / Button 0">','<button data-act="dismiss">Cancelar</button><button data-act="bindconfirm">OK</button>');break;
case'hidebuttons':html=dialog('Ocultar botões',gameLayout().map(([b])=>'<label class="pref"><input type="checkbox" data-hide="'+esc(b)+'" '+((prefs['hidden:'+(selected?.system||category||'n64')]||[]).includes(b)?'checked':'')+'>'+esc(b)+'</label>').join(''));break;
case'coreselect':{let s=systems.find(s=>s.id===category);html=dialog('Selecionar núcleo',(s?.cores||[]).map(c=>item(c,'chip','','core:'+category+'|'+c)).join(''));break}
case'removeRoms':html=dialog('Remover ROMs',games.length?games.map(g=>item(g.name,'trash','','delete:'+g.id)).join(''):'<p>Nenhum jogo na biblioteca.</p>');break;
default:html=dialog(m.title||'Forja','<p>'+esc(m.message||'Recurso disponível apenas como referência visual.')+'</p>')}
let shade=document.createElement('div');shade.className='shade';shade.innerHTML=html;document.body.appendChild(shade);if(m.type==='bind')$('#bindInput')?.focus();if(m.type==='text')$('#dialogInput')?.focus()}
function importFiles(files){let count=0;for(let f of files){let ext=f.name.split('.').pop().toLowerCase(),s=systems.find(x=>x.id===importTarget)||systems.find(x=>x.ext.includes(ext));if(!s&&['zip','rar','7z'].includes(ext))s=systems.find(x=>x.id===category);if(!s&&!['zip','7z','rar','iso','bin','cue','chd','rom'].includes(ext))continue;let id=f.name+'|'+f.size+'|'+(s?.id||'unknown');if(!games.some(g=>g.id===id)){games.push({id,name:f.name.replace(/\.[^.]+$/,''),filename:f.name,system:s?.id||'unknown',size:f.size});count++}}save();modal=null;render();toast(count?count+' jogo(s) adicionados':'Nenhum novo arquivo compatível encontrado')}
$('#romInput').onchange=e=>{importFiles(e.target.files);e.target.value=''};$('#folderInput').onchange=e=>{importFiles(e.target.files);e.target.value=''};$('#listInput').onchange=async e=>{try{let d=JSON.parse(await e.target.files[0].text());let arr=Array.isArray(d)?d:d.games;if(!Array.isArray(arr))throw Error();for(let x of arr){if(typeof x.name==='string'&&typeof x.id==='string'&&!games.some(g=>g.id===x.id))games.push({id:x.id,name:x.name,filename:String(x.filename||''),system:String(x.system||'unknown'),size:Number(x.size)||0,favorite:!!x.favorite,last:Number(x.last)||0,...(coverValid(x.cover)?{cover:x.cover}:{})})}save();render();toast('Lista importada')}catch{toast('Arquivo de lista inválido')}e.target.value=''};
let coverTarget=null;
function setCoverFile(f,target){if(!f||!f.type.startsWith('image/')){toast('Selecione uma imagem válida');return}let u=URL.createObjectURL(f),img=new Image();img.onload=()=>{try{let g=games.find(x=>x.id===target);if(!g)return;let ratio=Math.min(1,280/Math.max(img.width,img.height)),cv=document.createElement('canvas');cv.width=Math.max(1,Math.round(img.width*ratio));cv.height=Math.max(1,Math.round(img.height*ratio));let ctx=cv.getContext('2d');ctx.fillStyle='#242424';ctx.fillRect(0,0,cv.width,cv.height);ctx.drawImage(img,0,0,cv.width,cv.height);let previous=g.cover;g.cover=cv.toDataURL('image/jpeg',.76);try{let raw=JSON.parse(localStorage.getItem('forja-visual-v1')||'{}');raw.games=games;localStorage.setItem('forja-visual-v1',JSON.stringify(raw))}catch(e){if(previous)g.cover=previous;else delete g.cover;toast('Armazenamento local cheio');return}save();render();toast('Capa atualizada')}catch(e){toast('Não foi possível processar a imagem')}finally{URL.revokeObjectURL(u)}};img.onerror=()=>{URL.revokeObjectURL(u);toast('Imagem inválida')};img.src=u}
$('#coverInput').onchange=e=>{let f=e.target.files[0];if(f)setCoverFile(f,coverTarget);e.target.value=''};
function exportList(){let url=URL.createObjectURL(new Blob([JSON.stringify({games},null,2)],{type:'application/json'}));let a=document.createElement('a');a.href=url;a.download='forja-biblioteca.json';a.click();URL.revokeObjectURL(url);toast('Lista exportada')}
function startGame(){if(selected){selected.last=Date.now();selected.playCount=(selected.playCount||0)+1;save()}hideOverlay=false;editMode=false;go('game')}
function act(a){let [cmd,...parts]=a.split(':'),v=parts.join(':');switch(cmd){
case'viewmenu':show('choice',{title:'Visualização',options:viewModes,kind:'view'});break;case'coverPick':if(selected){coverTarget=selected.id;modal=null;render();$('#coverInput').click()}break;case'coverRemove':if(selected){delete selected.cover;save();modal=null;render();toast('Capa removida')}break;case'back':back();break;case'dismiss':modal=null;render();break;case'drawer':show('drawer');break;case'more':show('more');break;case'tab':tab=v;search='';render();break;case'manufacturer':stack.push({page,manufacturer,category,selected,selectedCore,tab});manufacturer=v;category=null;selected=null;page='manufacturer';search='';searching=false;modal=null;render();break;case'category':stack.push({page,manufacturer,category,selected,selectedCore,tab});category=v;selected=null;page='category';search='';searching=false;modal=null;render();break;case'cores':go('cores');break;case'core':{let [id,c]=v.split('|');stack.push({page,manufacturer,category,selected,selectedCore,tab});category=id;selectedCore=c;page='core';modal=null;render();break}case'coreselect':show('coreselect');break;case'expand':expanded[v]=expanded[v]===false;render();break;case'settings':go('Configurações');break;case'page':go(v);break;case'library':go('library');break;case'browser':go('browser');break;case'search':modal=null;searching=true;render();break;case'endsearch':searching=false;search='';render();break;case'add':show('add');break;case'pick':importTarget=category;modal=null;render();$('#romInput').click();break;case'pickfolder':importTarget=category;modal=null;render();$('#folderInput').click();break;case'adddemo':{let id='demo-'+(category||'n64')+'-'+Date.now();games.push({id,name:'Jogo de demonstração',system:category||'n64',filename:'Exemplo visual',size:0});save();modal=null;render();toast('Demonstração adicionada');break}case'game':selected=games.find(g=>g.id===v);if(selected){selectedCore=systems.find(s=>s.id===selected.system)?defaultCore(systems.find(s=>s.id===selected.system)):'Núcleo';show('game')}break;case'gameOptions':go('gameOptions');break;case'play':startGame();break;case'favorite':if(selected){selected.favorite=!selected.favorite;save();toast(selected.favorite?'Adicionado aos favoritos':'Removido dos favoritos')}modal=null;render();break;case'details':show('message',{title:'Detalhes do jogo',message:(selected?.filename||'')+' · '+(systems.find(s=>s.id===selected?.system)?.name||'Sem categoria')});break;case'removegame':show('confirm',{title:'Remover jogo?',message:'Remove apenas da biblioteca visual, sem apagar o arquivo original.',action:'delete:'+selected?.id});break;case'delete':rememberRemovedGames(new Set([v]));games=games.filter(g=>g.id!==v);save();modal=null;if(page==='gameOptions')back();else render();break;case'removeRoms':show('removeRoms');break;case'sort':show('choice',{title:'Ordenar ROMs',options:['Nome (A–Z)','Nome (Z–A)','Recentes','Mais jogados'],kind:'sort'});break;case'filter':show('choice',{title:'Filtro de ROMs',options:['Todas as categorias',...systems.map(s=>s.name)],kind:'filter'});break;case'choice':{let row=settingsData[page]?.flatMap(x=>x[1]).find(r=>r[0]===v);if(row)show('choice',{title:v,options:row[4],key:prefKey(v)});break}case'choose':{let m=modal;if(m.kind==='view'){prefs['view.'+viewKey()]=v}else if(m.kind==='sort'){sort=v;prefs['game.sort']=v}else if(m.kind==='filter'){let s=systems.find(s=>s.name===v);if(s){modal=null;act('category:'+s.id);return}else{page='home';category=null;tab='Consoles'}}else if(m.key)prefs[m.key]=v;save();modal=null;render();break}case'text':show('text',{title:v,key:prefKey(v),value:prefs[prefKey(v)]});break;case'textconfirm':if(modal?.key)prefs[modal.key]=$('#dialogInput').value;save();modal=null;render();break;case'togglepref':{let ix=v.lastIndexOf('|'),k=v.slice(0,ix);prefs[k]=v.slice(ix+1)!=='true';save();render();break}case'toggle':prefs[v]=!prefs[v];save();toast('Preferência alterada');break;case'reset':show('confirm',{title:'Redefinir configurações',message:'Restaurar as preferências do protótipo?',action:'resetconfirm'});break;case'resetconfirm':prefs={};layouts={};mappings={};save();modal=null;render();break;case'export':modal=null;render();exportList();break;case'import':modal=null;render();$('#listInput').click();break;case'recent':tab='Histórico';go('home');break;case'mapping':mappingTitle=v||'Jogador 1';go('mapping');break;case'bind':show('bind',{button:v});break;case'bindconfirm':{let b=modal?.button,val=$('#bindInput')?.value?.trim();if(b&&val)mappings[mapKey(b)]=val;save();modal=null;render();break}case'clearmap':buttons().forEach(b=>delete mappings[mapKey(b)]);save();render();break;case'defaultmap':buttons().forEach((b,i)=>mappings[mapKey(b)]=['ArrowUp','ArrowDown','ArrowLeft','ArrowRight','KeyZ','KeyX'][i]||'Button '+i);save();render();break;case'editor':editMode=true;go('editor');break;case'editorfinish':save();editMode=false;back();toast('Layout salvo');break;case'editorreset':delete layouts[selected?.system||category||'n64'];save();render();break;case'editoradd':show('text',{title:'Nome do botão',key:'new-button',value:''});break;case'hidebuttons':show('hidebuttons');break;case'gamemenu':show('gamemenu');break;case'hideoverlay':hideOverlay=true;modal=null;render();break;case'showoverlay':hideOverlay=false;if(isPC10())P10.showControls=true;render();break;case'saveSlot':slotMode='Salvar';chosenSlot=0;go('slots');break;case'loadSlot':slotMode='Carregar';chosenSlot=0;go('slots');break;case'slots':slotMode='Salvar';go('slots');break;case'slot':chosenSlot=Number(v);render();break;case'slotconfirm':{let key=selected?.id||'preview';slots[key]??={};if(slotMode==='Salvar'){slots[key][chosenSlot]=Date.now();save();toast('Estado demonstrativo salvo');back()}else if(slots[key][chosenSlot]){toast('Estado demonstrativo carregado');back()}else toast('Slot vazio');break}case'exitgame':modal=null;back();break;case'gamechoice':show('choice',{title:v,options:v==='Rotação'?['Automática','Bloqueada']:v==='D-pad'?['Analógico','Digital','Ambos']:v==='Áudio'?['Ligado','Desligado']:['0,5x','1x','2x','3x'],key:'game:'+v});break;case'privacy':show('message',{title:'Privacidade',message:'Os jogos, configurações e traduções ficam no armazenamento local do Forja. O tradutor Google ML Kit processa os textos no aparelho; os modelos são baixados pela internet e o SDK pode enviar métricas técnicas de uso e desempenho e consultar atualizações. Exportar textos para uma IA externa é opcional e depende dos termos do serviço escolhido. Termos: developers.google.com/ml-kit/terms · Privacidade: policies.google.com/privacy.'});break;case'demo':show('message',{title:'Demonstração',message:'Esta operação depende de um motor ou recurso nativo Android e não está implementada no protótipo web.'});break;default:toast('Recurso visual')}
}
document.addEventListener('click',e=>{let x=e.target.closest('[data-act]');if(x){e.preventDefault();if(x.dataset.act==='textconfirm'&&modal?.key==='new-button'){let b=$('#dialogInput').value.trim();if(b){let id=selected?.system||category||'n64';layouts[id]=gameLayout().concat([[b,50,50,'']]);save()}modal=null;render();return}act(x.dataset.act)}else if(e.target.classList.contains('shade')){modal=null;render()}});
document.addEventListener('input',e=>{if(e.target.id==='search'){const term=e.target.value;let pos=e.target.selectionStart;if(term.startsWith('#')&&librarySection18()&&!gameArea43()){homeJump17('Todos');searching=true}search=term;render();$('#search')?.setSelectionRange(pos,pos)}if(e.target.dataset.pref){prefs[e.target.dataset.pref]=Number(e.target.value);e.target.previousElementSibling.lastElementChild.textContent=e.target.value;save()}});
document.addEventListener('change',e=>{if(e.target.dataset.core){enabled[e.target.dataset.core]=e.target.checked;save()}if(e.target.dataset.hide){let key='hidden:'+(selected?.system||category||'n64'),a=prefs[key]||[];prefs[key]=e.target.checked?[...new Set([...a,e.target.dataset.hide])]:a.filter(x=>x!==e.target.dataset.hide);save()}});
document.addEventListener('keydown',e=>{if(modal?.type==='bind'&&e.key!=='Enter'&&e.key!=='Tab'&&e.key!=='Escape'&&$('#bindInput')){e.preventDefault();$('#bindInput').value=e.code||e.key}if(e.key==='Escape')back();if(e.key==='Enter'&&modal?.type==='bind')act('bindconfirm')});
function bindDrag(){document.querySelectorAll('[data-control]').forEach(el=>{el.onpointerdown=e=>{e.preventDefault();el.setPointerCapture(e.pointerId);let zone=$('#gamezone').getBoundingClientRect(),id=selected?.system||category||'n64',i=Number(el.dataset.index);layouts[id]=gameLayout().map(a=>[...a]);el.onpointermove=ev=>{let x=Math.max(5,Math.min(95,(ev.clientX-zone.left)/zone.width*100)),y=Math.max(5,Math.min(95,(ev.clientY-zone.top)/zone.height*100));el.style.left=x+'%';el.style.top=y+'%';layouts[id][i][1]=x;layouts[id][i][2]=y};el.onpointerup=()=>{el.onpointermove=null;save()}}})}

// V4 — interface e preferências adaptadas de PPSSPP, sem emulação.
const V4=stored.v4||{profiles:{},configs:{},combos:{},backups:{},lastLoad:{},pinned:[],meta:{},cheats:{},controlStyles:{},scope:'global'};
for(const [k,v] of Object.entries({profiles:{},configs:{},combos:{},backups:{},lastLoad:{},pinned:[],meta:{},cheats:{},controlStyles:{},scope:'global'}))if(V4[k]==null)V4[k]=v;
function persist4(){persistSection('v4',V4)}
function save4(){saveLibrary()}
const C=(t,i,opts,sub='')=>[t,i,sub,'choice',opts],T=(t,i,def=false,sub='')=>[t,i,sub,'toggle',def],R=(t,i,def,min,max,sub='')=>[t,i,sub,'range',def,min,max],P=(t,i,dest=t,sub='')=>[t,i,sub,'page',dest];
settingsData['Configurações']=[
['Interface',[P('Aparência','grid'),P('Galeria de jogos','library'),T('Modo TV','phone')]],
['Emulação',[P('Desempenho','flash'),P('Vídeo','screen'),P('Áudio','audio'),P('Controles','game'),P('Salvamentos','save'),P('Sistema','chip')]],
['Biblioteca e recursos',[P('Gerenciar dados de jogos','save'),P('Gerenciar arquivos','folder'),P('Rede e multiplayer','globe'),P('Conquistas','star'),P('Ferramentas avançadas','settings')]],
['Outros',[['Nome do jogador','key','','text'],C('Idioma','globe',['Português (Brasil)','English','Español']),['Redefinir configurações','restart','','reset'],P('Ajuda','info'),P('Sobre','info')]]];
settingsData['Aparência']=[['Interface',[C('Tema','grid',['Dourado','Escuro','Claro','Cinza','Preto']),C('Tamanho dos ícones','grid',['Pequeno','Médio','Grande']),R('Colunas da biblioteca','grid',2,1,6),T('Animações da interface','screen',true),T('Sons da interface','audio'),T('Fundo por jogo','screen',true),T('Mostrar tempo de jogo','history',true)]]];
settingsData['Desempenho']=[['Perfil de desempenho',[C('Predefinição','flash',['Leve','Padrão','Alta','Personalizado']),C('Modo de CPU','chip',['Automático','Interpretador','Recompilador (JIT)']),R('Limite de velocidade (%)','flash',100,25,400),T('Temporização de CPU de baixa latência','chip'),T('Memória econômica','chip',true),R('Clock de CPU (MHz; 0 = automático)','chip',0,0,333)]],['Quadros',[C('Frameskip','screen',['Desativado','Automático','1','2','3','4','5']),T('Frameskip automático','screen'),C('Limite de quadros','screen',['Automático','30 FPS','60 FPS']),T('Renderizar quadros duplicados','screen'),R('Velocidade alternativa (%)','flash',200,25,400)]]];
settingsData['Vídeo'].push(['Renderização avançada',[C('Backend gráfico','screen',['Automático','OpenGL','Vulkan','Software']),C('Resolução interna','screen',['Automática','1x','2x','3x','4x','5x','6x','8x','10x']),C('Antisserrilhamento','screen',['Desativado','2x MSAA','4x MSAA','8x MSAA']),C('Filtragem anisotrópica','screen',['Desativada','2x','4x','8x','16x']),C('Filtragem de texturas','screen',['Automática','Nearest','Linear']),C('Escala de texturas','screen',['Desativada','2x','3x','4x','5x']),C('Shader de pós-processamento','screen',['Nenhum','CRT','LCD','Scanlines','Nitidez','FXAA','Bloom','Correção de cor']),T('Filtragem inteligente 2D','screen'),T('Substituir texturas','screen'),T('Salvar novas texturas','screen'),T('Cache de shaders','screen',true),T('Renderização multithread','chip',true),T('Ignorar efeitos de buffer','flash',false,'Pode causar falhas gráficas em alguns jogos'),T('Tela de baixa latência','screen'),C('Apresentação de quadros','screen',['Automática','FIFO','Mailbox','Imediata']),['Driver gráfico personalizado','folder','Selecionar arquivo de referência','pick']]] );
settingsData['Áudio'].push(['Latência e volumes',[C('Buffer de áudio','audio',['Automático','Pequeno','Médio','Grande']),T('Buffer para Bluetooth','audio'),T('Áudio de baixa latência','audio'),T('Usar novos dispositivos automaticamente','audio',true),R('Volume da interface','audio',70,0,100),R('Volume do jogo','audio',100,0,100),R('Volume em velocidade alternativa','audio',70,0,100),R('Volume de reverberação','audio',100,0,100),R('Volume de prévia','audio',50,0,100),T('Microfone','audio')]] );
settingsData['Controles'].unshift(['Personalização',[['Editar layout','game','Mover, redimensionar e ajustar botões','editor'],['Perfis de controle','game','Criar, duplicar e aplicar perfis','profiles'],['Combos','game','Comandos simultâneos ou em sequência','combos'],P('Analógicos','game'),P('Aparência dos controles','game'),P('Funções do emulador','key'),T('Vibração ao tocar','phone'),T('Manter primeiro botão ao arrastar','game'),T('Centralizar analógico automaticamente','game',true),T('Mapeamento universal','game')]]);
settingsData['Analógicos']=[['Analógico',[R('Zona morta circular (%)','game',15,0,80),R('Anti-zona morta (%)','game',0,0,50),C('Forma da zona morta','game',['Circular','Axial','Quadrada']),R('Sensibilidade (%)','game',100,10,200),R('Limite analógico (%)','game',100,10,100),T('Inverter eixo X','game'),T('Inverter eixo Y','game'),T('Analógico direito personalizado','game'),['Calibrar analógico','game','Visualizador do gamepad conectado','calibrate']]]];
settingsData['Aparência dos controles']=[['Botões virtuais',[C('Estilo de botões','game',['Branco','Dourado']),C('Estilo de analógico','game',['Circular','Circular com contorno','Sem fundo']),R('Opacidade dos botões (%)','game',75,10,100),R('Tamanho dos botões (%)','game',100,40,180),R('Espaçamento (%)','game',100,50,150),R('Ocultar após inatividade (s; 0 = nunca)','eye',0,0,30),T('Pulsar ao toque','game',true),T('Ocultar círculo do analógico','eye'),C('Orientação do layout','rotate',['Automática','Retrato','Paisagem']),T('Turbo','flash'),R('Intervalo de turbo (ms)','flash',100,20,500)]]];
settingsData['Funções do emulador']=[['Mapeamento',[...['Salvar estado','Carregar estado','Slot seguinte','Slot anterior','Menu do jogo','Velocidade alternativa','Pausa','Captura de tela','Ocultar controles','Rebobinar'].map(t=>[t,'key','','functionbind'])]]];
settingsData['Salvamentos']=[['Estados',[R('Quantidade de slots','save',6,1,20),T('Backups de slots','save',true),T('Salvamento automático','save'),T('Carregamento automático','download'),R('Intervalo de snapshots (s; 0 = desativado)','history',0,0,60),['Gerenciador de estados','save','','allslots']]]];
settingsData['Sistema']=[['Sistema',[C('Idioma do sistema','globe',['Automático','Português','English','日本語']),C('Botão de confirmação','game',['Automático','X','O','A','B']),T('Ativar cheats','flash'),T('Modo de economia de RAM','chip',true),T('PNG para capturas de tela','screen',true),['Firmware e BIOS','folder','Importar arquivo ou pacote ZIP para .Forja/BIOS','firmware'],P('Gravação','screen')]]];
settingsData['Gravação']=[['Capturas e gravações',[C('Formato de captura','screen',['PNG','JPEG']),T('Gravar áudio','audio'),T('Gravar vídeo','screen'),T('Incluir controles na captura','game'),T('Reiniciar gravação ao salvar/carregar','save')]]];
settingsData['Rede e multiplayer']=[['Rede (interface de referência)',[T('Ativar rede / WLAN','globe'),T('Servidor ad hoc integrado','globe'),['Endereço do servidor','globe','','text'],['Servidor DNS','globe','','text'],C('Transporte','globe',['TCP','UDP']),T('Chat de rede','game'),T('Usar retransmissão de pacotes','globe'),['Compartilhar arquivos de jogos','folder','Sem servidor de transferência','demo']]]];
settingsData['Conquistas']=[['RetroAchievements (referência)',[T('Ativar conquistas','star'),T('Modo hardcore','star'),T('Notificações de conquistas','star',true),R('Volume das conquistas','audio',75,0,100),['Conta de conquistas','info','Não há conexão com serviço externo','demo']]]];
settingsData['Ferramentas avançadas']=[['Diagnóstico e desenvolvimento',[T('Gráfico de tempo de quadros','screen'),T('Registrar quadros perdidos','info'),T('Cache de shaders','chip',true),T('Registrar desempenho','info'),['Verificar integridade','info','Somente metadados locais, sem leitura persistente de ROM','demo'],['Compactação ISO/CSO','folder','Requer processamento nativo','demo'],['Plugins','chip','Interface de referência','demo']]]];
settingsData['Configurações do jogo']=[['Personalização',[['Configuração individual','settings','Criar, editar ou excluir configuração por jogo','gameconfig'],P('Desempenho','flash'),P('Controles','game'),P('Vídeo','screen'),P('Áudio','audio'),P('Salvamentos','save'),['Cheats','flash','','cheatlist']]],...settingsData['Configurações do jogo'].filter(x=>x[0]!=='Cheat')];
settingsData['Configurações do núcleo'].unshift(['Configurações do console',[P('Desempenho','flash'),P('Controles','game'),P('Salvamentos','save'),P('Sistema','chip')]] );
let chosenConsole4=null;
let scope4='global',mapMode4='buttons',editIndex4=0,bindTarget4='',profileScope4='',gameFrom4=null;
function system4(){return scope4==='console'&&chosenConsole4?chosenConsole4:selected?.system||category||'n64'}
function scopeKey4(){return scope4==='game'&&selected?'game:'+selected.id:scope4==='console'?'console:'+system4():'global'}
function scopeLabel4(){return scope4==='game'&&selected?'Jogo: '+selected.name:scope4==='console'?'Console: '+(systems.find(s=>s.id===system4())?.name||system4()):'Gerais'}
function prefKey4(t){return scopeKey4()+'|'+page+'|'+t}
prefKey=prefKey4;
function prefValue4(t,fallback,p=page){let key=scopeKey4()+'|'+p+'|'+t;return prefs[key]??(scope4==='game'?prefs['console:'+system4()+'|'+p+'|'+t]:undefined)??prefs['global|'+p+'|'+t]??fallback}
function scopedBar4(){return '<div class="scopebar"><button data-act="v4scope:global" class="'+(scope4==='global'?'sel':'')+'">Gerais</button><button data-act="v4scope:console" class="'+(scope4==='console'?'sel':'')+'">Console</button><button data-act="v4scope:game" class="'+(scope4==='game'?'sel':'')+'" '+(!selected?'disabled':'')+'>Jogo</button></div><div class="scope-label">'+esc(scopeLabel4())+'</div>'}
const oldSettings4=settings;
settings=function(){let result=oldSettings4();if(settingsData[page])result=result.replace('<main class="prefs">','<main class="prefs">'+scopedBar4());return result};
const originalKey4=mapKey;
mapKey=function(b){return (prefs['global|Controles|Mapeamento universal']?'universal':scopeKey4())+'|'+mappingTitle+'|'+b};
const oldButtons4=buttons;
buttons=function(){if(mapMode4==='functions')return ['Salvar estado','Carregar estado','Slot seguinte','Slot anterior','Menu do jogo','Velocidade alternativa','Pausa','Captura de tela','Ocultar controles','Rebobinar'];return oldButtons4()};
function mapping4(){return '<main class="prefs">'+scopedBar4()+group('Mapeamento',buttons().map(b=>{let v=mappings[mapKey(b)],a=Array.isArray(v)?v:v?[v]:[];return item(b,'game',a.length?a.join(' / '):'Não atribuído','v4bind:'+b,I('chev'))}).join(''))+group('Perfil',item('Perfis de controle','game','','profiles')+item('Combos','game','','combos')+item('Configurar automaticamente','game','Padrão de teclado demonstrativo','defaultmap')+item('Limpar mapeamento','trash','','clearmap')+item('Restaurar padrão','restart','','defaultmap'))+'</main>'}
mapping=mapping4;
function profiles4(){const k=scopeKey4(),all=V4.profiles[k]||{};return '<main class="prefs">'+scopedBar4()+group('Perfil universal',item('Mapeamento universal','globe',F11.universal?.active?'Ativo · sobrepõe os comandos compatíveis':'Desativado · usar mapeamentos locais','universal11'))+group('Perfis de controle',item('Criar perfil','add','Salvar mapeamento e layout atuais','profileNew')+Object.keys(all).map(n=>item(n,'game',new Date(all[n].time).toLocaleString('pt-BR'),'profileOpen:'+n,I('chev'))).join(''))+'</main>'}
function combo4(){const k=scopeKey4(),cs=V4.combos[k]||[];return '<main class="prefs">'+scopedBar4()+group('Combos',item('Adicionar combo','add','Até seis comandos; simultâneo ou sequencial','comboNew')+cs.map((c,i)=>item(c.target,'game',c.inputs.join(c.mode==='Simultâneo'?' + ':' → ')+' · '+c.mode,'comboOpen:'+i,I('chev'))).join(''))+'<div class="notice">O combo é salvo como configuração de referência; não envia comandos a motores.</div></main>'}
function comboForm4(existing,index){let c=existing||{target:'',mode:'Simultâneo',inputs:[]};let opts=['',...oldButtons4(),'L1','R1','L2','R2','L3','R3','D-pad','Analógico direita','Analógico esquerda','Menu','Start','Select'];let select=(id,value,items)=>'<select class="field" id="'+id+'">'+[...new Set(items)].map(v=>'<option '+(v===value?'selected':'')+' value="'+esc(v)+'">'+esc(v||'—')+'</option>').join('')+'</select>';let body='<p>Escolha o botão de ativação e os comandos executados por ele.</p>'+select('comboTarget',c.target,opts)+select('comboMode',c.mode,['Simultâneo','Sequencial (ordem estrita)'])+Array.from({length:6},(_,i)=>'<label class="v4input">Comando '+(i+1)+select('comboInput'+i,c.inputs[i]||'',opts)+'</label>').join('');show('v4html',{title:'Configurar combo',html:body,actions:'<button data-act="dismiss">Cancelar</button><button data-act="comboSave:'+index+'">Salvar</button>'})}
const oldRenderModal4=renderModal;
renderModal=function(){if(modal?.type!=='v4html')return oldRenderModal4();document.querySelector('.shade')?.remove();let shade=document.createElement('div');shade.className='shade';shade.innerHTML=dialog(modal.title,modal.html,modal.actions);document.body.appendChild(shade)};
const oldTop4=top;top=function(){let h=oldTop4();if(settingsData[page]&&!searching)h=h.replace('<button class="iconbtn" data-act="more"',icon('search','search','Pesquisar configurações')+'<button class="iconbtn" data-act="more"');if(settingsData[page]&&searching)h=h.replace('<button class="iconbtn" data-act="more"',icon('close','endsearch','Fechar pesquisa')+'<button class="iconbtn" data-act="more"');return h};
function slotCount4(){return Math.max(1,Math.min(20,Number(prefValue4('Quantidade de slots',6,'Salvamentos'))))}
slotList=function(){let k=selected?.id||'preview',ss=slots[k]||{},n=slotCount4();return '<main><div class="slotinfo">'+esc(selected?.name||'Demonstração')+'<small style="display:block;color:#aaa;margin-top:5px">Estados de referência • sem motor</small></div><div class="slotgrid4"><div class="slothead">Salvar</div><div class="slothead">Carregar</div>'+Array.from({length:n+1},(_,i)=>['Salvar','Carregar'].map(m=>'<button class="slot4" data-act="v4slot:'+m+'|'+i+'"><span class="slotpic">'+I('screen')+'</span><strong>'+(i===0?'Slot rápido':'Slot '+i)+'</strong><small>'+esc(ss[i]?new Date(ss[i]).toLocaleString('pt-BR'):'Vazio')+'</small></button>').join('')).join('')+'</div><div class="v4actions"><button data-act="undoSave">Desfazer salvamento</button><button data-act="undoLoad">Desfazer carregamento</button><button data-act="exportSlots">Exportar estados</button></div></main>'};
function performSlot4(mode,i){let k=selected?.id||'preview';slots[k]??={};if(mode==='Salvar'){V4.backups[k]={i,previous:slots[k][i]??null};slots[k][i]=Date.now();save4();toast('Estado demonstrativo salvo');render()}else if(slots[k][i]){V4.lastLoad[k]={i,time:Date.now()};save4();toast('Estado demonstrativo carregado');render()}else toast('Slot vazio')}
function styles4(){return V4.controlStyles[scopeKey4()+'|'+system4()]??={}}
const origLayout4=gameLayout;
gameLayout=function(){let layout=origLayout4();let scoped=V4.configs['layout:'+scopeKey4()+'|'+system4()];return scoped||(scope4==='game'?V4.configs['layout:console:'+system4()+'|'+system4()]:null)||V4.configs['layout:global|'+system4()]||layout};
function currentLayout4(){let k='layout:'+scopeKey4()+'|'+system4();if(!Array.isArray(V4.configs[k])){let inherited=clone14(styles4());V4.configs[k]=gameLayout().map(x=>[...x]);V4.controlStyles[k.slice(7)]=inherited||{}}return V4.configs[k]}
const oldGame4=renderGame;
renderGame=function(){let html=oldGame4(),style=styles4();let gold=prefValue4('Estilo de botões','Branco','Aparência dos controles')==='Dourado',opacity=Number(prefValue4('Opacidade dos botões (%)',75,'Aparência dos controles'))/100,size=Number(prefValue4('Tamanho dos botões (%)',100,'Aparência dos controles'))/100;html=html.replace('class="game"','class="game '+(gold?'gold':'')+'" style="--ctrl-opacity:'+opacity+';--ctrl-scale:'+size+'"');if(editMode)html=html.replace('</div><div class="game-screen">','</div><div class="game-screen">').replace('<button data-act="editorreset">REDEFINIR</button>','<button data-act="editorreset">REDEFINIR</button><button data-act="v4edit">AJUSTAR</button>');return html};
bindDrag=function(){document.querySelectorAll('[data-control]').forEach(el=>{let ix=Number(el.dataset.index),st=styles4()[ix]||{};if(st.size)el.style.scale=st.size/100;if(st.opacity!=null)el.style.opacity=st.opacity/100;el.onpointerdown=e=>{if(!editMode)return;e.preventDefault();editIndex4=ix;el.setPointerCapture(e.pointerId);let zone=$('#gamezone').getBoundingClientRect(),arr=currentLayout4();el.onpointermove=ev=>{let x=Math.max(5,Math.min(95,(ev.clientX-zone.left)/zone.width*100)),y=Math.max(5,Math.min(95,(ev.clientY-zone.top)/zone.height*100));el.style.left=x+'%';el.style.top=y+'%';arr[ix][1]=x;arr[ix][2]=y};el.onpointerup=()=>{el.onpointermove=null;save4()}}})};
function applyStyle4(){if(!['game','editor'].includes(page))return;document.querySelectorAll('[data-control]').forEach(el=>{let ix=Number(el.dataset.index),st=styles4()[ix]||{};if(st.size)el.style.scale=st.size/100;if(st.opacity!=null)el.style.opacity=st.opacity/100})}
function configPage4(){return '<main class="prefs">'+scopedBar4()+group('Configuração individual',selected?item(V4.configs['game:'+selected.id]?'Editar configuração do jogo':'Criar configuração do jogo','settings',selected.name,'gameConfigCreate')+item('Excluir configuração individual','trash','','gameConfigDelete'):'<p class="notice">Selecione um jogo na biblioteca.</p>')+group('Configurações', ['Desempenho','Controles','Vídeo','Áudio','Salvamentos','Sistema'].map(t=>item(t,'settings','','page:'+t,I('chev'))).join(''))+'</main>'}
function cheatPage4(){let key=selected?.id||'preview',arr=V4.cheats[key]||[];return '<main class="prefs">'+group('Códigos de trapaça',item('Adicionar código','add','','cheatNew')+arr.map((c,i)=>item(c.name,'flash',c.code,'cheatEdit:'+i,'<span class="toggle '+(c.enabled?'on':'')+'"></span>')).join(''))+'</main>'}
function pinnedPage4(){return '<main class="prefs">'+group('Pastas fixadas',item('Fixar pasta','folderopen','Nome de referência da pasta','pinNew')+V4.pinned.map((p,i)=>item(p,'folder','','pinOpen:'+i,I('chev'))).join(''))+group('Biblioteca',listGames(games))+'</main>'}
const oldTitle4=title;title=function(){return ({profiles:'Perfis de controle',combos:'Combos',gameconfig:'Configuração individual',cheatlist:'Cheats',pinned:'Pastas fixadas'}[page]||oldTitle4())};
const oldRender4=render;
render=function(){if(['profiles','combos','gameconfig','cheatlist','pinned'].includes(page)){app.__renderHtml116=null;app.innerHTML=top()+({profiles:profiles4,combos:combo4,gameconfig:configPage4,cheatlist:cheatPage4,pinned:pinnedPage4}[page])();renderModal()}else oldRender4();let th=prefs['global|Aparência|Tema']||'Dourado';document.documentElement.dataset.theme=th;document.documentElement.style.setProperty('--columns',String(prefs['global|Aparência|Colunas da biblioteca']||2));document.documentElement.dataset.icons=prefs['global|Aparência|Tamanho dos ícones']||'Médio';applyStyle4();if(settingsData[page]&&searching&&search){let q=search.toLocaleLowerCase('pt-BR');document.querySelectorAll('main .pref,main .range').forEach(el=>{el.hidden=!el.innerText.toLocaleLowerCase('pt-BR').includes(q)})}persist4()};
const oldGameOptions4=gameOptions;gameOptions=function(){return oldGameOptions4().replace('Opções do jogo</div>','Opções do jogo</div>'+item('Configuração individual','settings','','gameconfig')+item('Informações do jogo','info','','v4details'))};
const oldCorePage4=corePage;corePage=function(){return oldCorePage4().replace('Núcleo</div>','Núcleo</div>'+item('Configurações do console','settings','','consoleconfig'))};
const oldBrowser4=browser;browser=function(){return oldBrowser4().replace('Armazenamento</div>','Armazenamento</div>'+item('Pastas fixadas','folderopen','','pinned'))};
const oldAct4=act;
act=function(a){let [cmd,...parts]=a.split(':'),v=parts.join(':');let k=scopeKey4(),gk=selected?.id||'preview';switch(cmd){
case'v4scope':if(v==='game'&&!selected){toast('Selecione um jogo');return}if(v==='console'){show('v4html',{title:'Escolher console',html:systems.map(s=>item(s.name,'game','','v4console:'+s.id)).join('')});return}scope4=v;render();return;
case'v4console':chosenConsole4=v;scope4='console';modal=null;render();return;
case'settings':scope4='global';break;
case'game':scope4='game';break;
case'core':chosenConsole4=v.split('|')[0];scope4='console';break;
case'defaultcores':show('v4html',{title:'Núcleo padrão por console',html:systems.filter(s=>s.cores.length).map(s=>item(s.name,'game',defaultCore(s),'defaultcorepick:'+s.id,I('chev'))).join('')});return;
case'defaultcorepick':{let s=systems.find(x=>x.id===v);if(s)show('v4html',{title:s.name,html:s.cores.map(c=>item(c,'chip',defaultCore(s)===c?'Padrão atual':'Disponível','defaultcoresave:'+s.id+'|'+c,I('check'))).join('')});return}
case'defaultcoresave':{let [sid,c]=v.split('|');let s=systems.find(x=>x.id===sid);if(s?.cores.includes(c)){prefs['core.default.'+sid]=c;save4();toast('Núcleo padrão definido')}modal=null;render();return}
case'consoleconfig':chosenConsole4=selected?.system||category||chosenConsole4;scope4='console';go('Configurações do núcleo');return;
case'page':if(v==='Configurações do jogo'&&selected)scope4='game';if(v==='Configurações do núcleo'){chosenConsole4=selected?.system||category||chosenConsole4;scope4='console'}break;
case'gameconfig':if(selected)scope4='game';go('gameconfig');return;
case'gameConfigCreate':if(!selected){toast('Selecione um jogo');return}V4.configs['game:'+selected.id]=true;save4();scope4='game';toast('Configuração individual ativada');render();return;
case'gameConfigDelete':if(selected){let p='game:'+selected.id;delete V4.configs[p];for(let x of Object.keys(prefs))if(x.startsWith(p+'|'))delete prefs[x];save4();scope4='console';toast('Configuração individual excluída');render()}return;
case'profiles':go('profiles');return;
case'profileNew':show('v4html',{title:'Criar perfil',html:'<input id="profileName" class="field" placeholder="Nome do perfil">',actions:'<button data-act="dismiss">Cancelar</button><button data-act="profileSave">Salvar</button>'});return;
case'profileSave':{let n=$('#profileName').value.trim();if(!n){toast('Informe o nome');return}V4.profiles[k]??={};V4.profiles[k][n]={time:Date.now(),mappings:Object.fromEntries(Object.entries(mappings).filter(([x])=>x.startsWith(k+'|')||x.startsWith('universal|'))),layout:gameLayout().map(x=>[...x]),styles:JSON.parse(JSON.stringify(styles4()))};save4();modal=null;render();return}
case'profileOpen':show('v4html',{title:v,html:item('Aplicar','check','','profileApply:'+v)+item('Duplicar','library','','profileDuplicate:'+v)+item('Renomear','key','','profileRename:'+v)+item('Excluir','trash','','profileDelete:'+v)});return;
case'profileApply':{let p=V4.profiles[k]?.[v];if(p){Object.assign(mappings,p.mappings);V4.configs['layout:'+k+'|'+system4()]=p.layout.map(x=>[...x]);V4.controlStyles[k+'|'+system4()]=JSON.parse(JSON.stringify(p.styles||{}));save4();toast('Perfil aplicado')}modal=null;render();return}
case'profileDuplicate':{let p=V4.profiles[k]?.[v];if(p){let n=v+' (cópia)',i=2;while(V4.profiles[k][n])n=v+' (cópia '+i+++')';V4.profiles[k][n]=JSON.parse(JSON.stringify(p));save4()}modal=null;render();return}
case'profileRename':show('v4html',{title:'Renomear perfil',html:'<input id="profileName" class="field" value="'+esc(v)+'">',actions:'<button data-act="dismiss">Cancelar</button><button data-act="profileRenameSave:'+esc(v)+'">Salvar</button>'});return;
case'profileRenameSave':{let n=$('#profileName').value.trim();if(n&&!V4.profiles[k][n]){V4.profiles[k][n]=V4.profiles[k][v];delete V4.profiles[k][v];save4();modal=null;render()}else toast('Nome inválido ou já existente');return}
case'profileDelete':delete V4.profiles[k][v];save4();modal=null;render();return;
case'combos':go('combos');return;
case'comboNew':comboForm4(null,-1);return;
case'comboOpen':{let c=V4.combos[k]?.[Number(v)];if(c)show('v4html',{title:c.target,html:item('Editar','game','','comboEdit:'+v)+item('Excluir','trash','','comboDelete:'+v)});return}
case'comboEdit':comboForm4(V4.combos[k][Number(v)],Number(v));return;
case'comboDelete':V4.combos[k].splice(Number(v),1);save4();modal=null;render();return;
case'comboSave':{let target=$('#comboTarget').value,mode=$('#comboMode').value,inputs=Array.from({length:6},(_,i)=>$('#comboInput'+i).value).filter(Boolean);if(!target||inputs.length<2){toast('Escolha um ativador e pelo menos dois comandos');return}V4.combos[k]??=[];let c={target,mode,inputs};if(Number(v)<0)V4.combos[k].push(c);else V4.combos[k][Number(v)]=c;save4();modal=null;render();return}
case'mapping':mapMode4='buttons';break;
case'v4bind':bindTarget4=v;{let val=mappings[mapKey(v)],arr=Array.isArray(val)?val:val?[val]:[];show('v4html',{title:'Mapear '+v,html:'<p>Adicione uma tecla física ou identificação do botão.</p><input id="bindInput4" class="field" placeholder="Ex.: KeyA / Button 0">'+arr.map((x,i)=>item(x,'key','','bindRemove:'+i,I('close'))).join(''),actions:'<button data-act="dismiss">Fechar</button><button data-act="bindAdd">Adicionar</button>'});return}
case'bindAdd':{let value=$('#bindInput4').value.trim(),key=mapKey(bindTarget4),old=mappings[key],arr=Array.isArray(old)?old:old?[old]:[];if(value){mappings[key]=[...new Set([...arr,value])];save4();act('v4bind:'+bindTarget4)}return}
case'bindRemove':{let key=mapKey(bindTarget4),old=mappings[key];let arr=Array.isArray(old)?old:old?[old]:[];arr.splice(Number(v),1);mappings[key]=arr;save4();act('v4bind:'+bindTarget4);return}
case'functionbind':mapMode4='functions';mappingTitle='Funções do emulador';go('mapping');return;
case'calibrate':{
  const update=()=>{const el=$('#calibration');if(!el)return;let pads=connectedPads50();el.innerHTML=pads.length?pads.map(p=>'<div><b>'+esc(p.id)+'</b> · Eixos: ['+p.axes.map(x=>x.toFixed(3)).join(', ')+']</div>').join(''):'Nenhum gamepad detectado. Conecte um controle e mova os analógicos.'};
  if(calibrationTimer)clearInterval(calibrationTimer);
  show('v4html',{title:'Calibrar analógico',html:'<p>Mova os analógicos do gamepad para visualizar os eixos em tempo real.</p><div class="notice" id="calibration">Leendo…</div>',actions:'<button data-act="dismiss">Fechar</button>'});
  update();
  calibrationTimer=setInterval(()=>{if(!modal||modal.type!=='v4html'||!$('#calibration')){clearInterval(calibrationTimer);calibrationTimer=null;return}update()},100);
  return}
case'readGamepad':{let pads=connectedPads50();$('#calibration').innerHTML=pads.length?pads.map(p=>'<div><b>'+esc(p.id)+'</b> · Eixos: ['+p.axes.map(x=>x.toFixed(3)).join(', ')+']</div>').join(''):'Nenhum gamepad detectado';return}
case'editorreset':delete V4.configs['layout:'+k+'|'+system4()];delete V4.controlStyles[k+'|'+system4()];break;
case'v4edit':{let l=gameLayout(),st=styles4()[editIndex4]||{};show('v4html',{title:'Ajustar botão',html:'<select class="field" id="editWhich">'+l.map((x,i)=>'<option value="'+i+'" '+(i===editIndex4?'selected':'')+'>'+esc(x[0])+'</option>').join('')+'</select><label class="v4input">Tamanho (%)<input class="field" type="number" id="editSize" min="40" max="200" value="'+(st.size||100)+'"></label><label class="v4input">Opacidade (%)<input class="field" type="number" id="editOpacity" min="10" max="100" value="'+(st.opacity??75)+'"></label>',actions:'<button data-act="v4removeButton">Remover</button><button data-act="v4editSave">Salvar</button>'});return}
case'v4editSave':{let i=Number($('#editWhich').value);styles4()[i]={size:Math.max(40,Math.min(200,Number($('#editSize').value)||100)),opacity:Math.max(10,Math.min(100,Number($('#editOpacity').value)||75))};save4();modal=null;render();return}
case'v4removeButton':{let i=Number($('#editWhich').value),arr=currentLayout4();if(arr[i]?.[0]==='Menu'){toast('O botão Menu não pode ser removido');return}arr.splice(i,1);save4();modal=null;render();return}
case'editoradd':show('v4html',{title:'Adicionar botão',html:'<input id="newCtrl4" class="field" placeholder="Nome do botão">',actions:'<button data-act="dismiss">Cancelar</button><button data-act="v4addButton">Adicionar</button>'});return;
case'v4addButton':{let n=$('#newCtrl4').value.trim();if(!n)return;if(n==='Menu'){toast('O botão Menu já existe');return}currentLayout4().push([n,50,50,'']);save4();modal=null;render();return}
case'saveSlot':case'loadSlot':case'slots':case'allslots':go('slots');return;
case'v4slot':{let [m,i]=v.split('|');performSlot4(m,Number(i));return}
case'undoSave':{let b=V4.backups[gk];if(!b){toast('Nenhum backup disponível');return}if(b.previous==null)delete slots[gk][b.i];else slots[gk][b.i]=b.previous;delete V4.backups[gk];save4();toast('Último salvamento desfeito');render();return}
case'undoLoad':if(V4.lastLoad[gk]){delete V4.lastLoad[gk];save4();toast('Último carregamento demonstrativo desfeito')}else toast('Nenhum carregamento anterior');return;
case'exportSlots':{let data={game:gk,states:slots[gk]||{}};let u=URL.createObjectURL(new Blob([JSON.stringify(data,null,2)],{type:'application/json'}));let a=document.createElement('a');a.href=u;a.download='forja-estados.json';a.click();URL.revokeObjectURL(u);return}
case'cheatlist':go('cheatlist');return;
case'cheatNew':case'cheatEdit':{let c=cmd==='cheatEdit'?V4.cheats[gk]?.[Number(v)]:null;show('v4html',{title:'Código de trapaça',html:'<input class="field" id="cheatName" placeholder="Nome" value="'+esc(c?.name||'')+'"><textarea class="field" id="cheatCode" rows="4" placeholder="Código">'+esc(c?.code||'')+'</textarea><label class="pref"><input id="cheatEnabled" type="checkbox" '+(c?.enabled?'checked':'')+'>Ativado</label>',actions:(c?'<button data-act="cheatDelete:'+v+'">Excluir</button>':'')+'<button data-act="cheatSave:'+(c?v:-1)+'">Salvar</button>'});return}
case'cheatSave':{let name=$('#cheatName').value.trim(),code=$('#cheatCode').value.trim();if(!name||!code){toast('Informe nome e código');return}V4.cheats[gk]??=[];let c={name,code,enabled:$('#cheatEnabled').checked};if(Number(v)<0)V4.cheats[gk].push(c);else V4.cheats[gk][Number(v)]=c;save4();modal=null;render();return}
case'cheatDelete':V4.cheats[gk].splice(Number(v),1);save4();modal=null;render();return;
case'pinned':go('pinned');return;
case'pinNew':show('v4html',{title:'Fixar pasta',html:'<input class="field" id="pinName" placeholder="Nome ou caminho de referência">',actions:'<button data-act="dismiss">Cancelar</button><button data-act="pinSave">Fixar</button>'});return;
case'pinSave':{let n=$('#pinName').value.trim();if(n&&!V4.pinned.includes(n))V4.pinned.push(n);save4();modal=null;render();return}
case'pinOpen':show('v4html',{title:V4.pinned[Number(v)],html:item('Selecionar pasta','folderopen','','pickfolder')+item('Desafixar','trash','','pinRemove:'+v)});return;
case'pinRemove':V4.pinned.splice(Number(v),1);save4();modal=null;render();return;
case'v4details':show('v4html',{title:selected?.name||'Informações',html:'<p>Arquivo: '+esc(selected?.filename||'—')+'<br>Console: '+esc(systems.find(s=>s.id===selected?.system)?.name||'—')+'<br>Tamanho: '+(selected?.size||0)+' bytes<br>Último acesso: '+esc(selected?.last?new Date(selected.last).toLocaleString('pt-BR'):'—')+'</p>'+(window.libraryDataSummary109?.(selected)||'')});return;
case'firmware':show('v4html',{title:'Firmware e BIOS',html:item('Importar BIOS ou pacote ZIP','folder','Selecionar no dispositivo','pickFirmware160')+'<p>O Forja guarda os arquivos reconhecidos em .Forja/BIOS. A pasta BIOS do console tem prioridade. Arquivos diferentes com o mesmo nome são preservados.</p><p>Sega CD · PC Engine CD · Neo Geo · ColecoVision · Intellivision · Sharp X68000</p>'});return;
case'pickFirmware160':if(window.ForjaFolders?.chooseFirmware160)window.ForjaFolders.chooseFirmware160();else show('v4html',{title:'Firmware e BIOS',html:'<p>Abra no Android para selecionar um arquivo.</p>'});return;
}
oldAct4(a);persist4()};
document.addEventListener('keydown',e=>{if($('#bindInput4')&&e.key!=='Tab'&&e.key!=='Escape'&&e.key!=='Enter'&&e.target.id!=='bindInput4'){e.preventDefault();$('#bindInput4').value=e.code||e.key}});


// V10 — jogos de PC, gerenciamento e ferramentas específicas por motor.
const PC10={
vn:['Ren’Py 7','Ren’Py 8','Ren’Py (automático)'],
rpgm:['RPG Maker XP','RPG Maker VX','RPG Maker VX Ace','RPG Maker MV','RPG Maker MZ','RPG Maker 2000','RPG Maker 2003','RPG Maker 2000/2003','RPG Maker (automático)'],
construct:['Construct 2','Construct 3'],tyrano:['TyranoBuilder'],twine:['Twine'],html5:['HTML5 / JavaScript'],electron:['Electron'],flash:['Adobe Flash / Ruffle']
};
const P10=stored.v10&&typeof stored.v10==='object'?stored.v10:{};
P10.plugins??={};P10.translations??={};P10.resources??={};P10.logs??={};P10.pending??={};
function persist10(){persistSection('v10',P10)}
function isPC10(s=system4()){return Object.prototype.hasOwnProperty.call(PC10,s)}
function preferredVnEngine(g,prefs){
  if(g.engineEdited||['Ren’Py 7','Ren’Py 8'].includes(g.engine))return g.engine;
  return prefs['engine.default.vn']||g.engine||'Ren’Py (automático)';
}
function engine10(){let sys=system4();if(sys==='vn'&&scope4==='game'&&selected?.system===sys)return preferredVnEngine(selected,prefs);return scope4!=='console'&&selected?.system===sys&&selected.engine?selected.engine:prefs['engine.default.'+sys]||(PC10[sys]?.includes(selectedCore)?selectedCore:'')||PC10[sys]?.[PC10[sys].length-1]||''}
function context10(){return selected&&scope4!=='console'?'game:'+selected.id:'console:'+system4()}
function data10(bucket){return P10[bucket][context10()]??=(bucket==='translations'?{source:[],translated:[],language:'pt-BR'}:[])}
function note10(text){return '<div class="notice">'+esc(text)+'</div>'}
function select10(id,options,value){return '<select class="field" id="'+id+'">'+options.map(v=>'<option value="'+esc(v)+'" '+(v===value?'selected':'')+'>'+esc(v)+'</option>').join('')+'</select>'}
function field10(id,label,value='',type='text'){return '<label class="v4input">'+esc(label)+'<input class="field" id="'+id+'" type="'+type+'" value="'+esc(value)+'"></label>'}
function dlg10(title,html,actions){show('v4html',{title,html,actions:actions||'<button data-act="dismiss">Fechar</button>'})}
function dl10(name,value){let u=URL.createObjectURL(new Blob([typeof value==='string'?value:JSON.stringify(value,null,2)],{type:'application/json;charset=utf-8'}));let a=document.createElement('a');a.href=u;a.download=name;a.click();setTimeout(()=>URL.revokeObjectURL(u),1000)}
function read10(file,limit=10*1024*1024){if(!file||file.size>limit)throw Error('Arquivo acima do limite desta ferramenta');return file.text()}
function log10(msg){let arr=data10('logs');arr.unshift({time:Date.now(),message:msg});if(arr.length>100)arr.pop();save()}
function file10(kind,accept=''){let inp=$('#pcFile10');inp.accept=accept;inp.dataset.kind=kind;inp.value='';inp.click()}
function engineRows10(){let e=engine10(),sys=system4();let rows=[['Identificação',[['Versão do motor','chip',e||'Automática','enginechoose'],['Arquivos necessários','folder','Verificar metadados da pasta selecionada','verifyPC'],P('Recursos do jogo','folder'),P('Diagnóstico','info')]]];
if(sys==='rpgm'){
if(/XP|VX/.test(e)||/automático/.test(e))rows.push(['RGSS / MKXP',[C('Versão Ruby','chip',['Automática','1.8','1.9','3.0']),T('VSync','screen',true),T('Fontes sólidas','screen'),R('Escala de fonte (%)','screen',100,50,200),T('Cache de caminhos','folder',true),T('Cache persistente de caminhos','folder'),T('Busca otimizada de arquivos','flash',true),T('Otimizar mapas','flash',true),T('Correções de scripts após carregamento','chip',true),T('Copiar textos para área de transferência','key'),['RTP e fontes','folder','Registrar arquivos locais','resourcesPC']]]);
if(/MV|MZ|automático/.test(e))rows.push(['MV / MZ — compatibilidade',[T('Servidor HTTP local','globe',true),T('Compatibilidade NW.js','chip',true),T('Compatibilidade CommonJS','chip',true),C('Renderizador Web','screen',['Automático','Canvas','WebGL','WebGL2']),T('Modo desktop WebView','screen'),T('Atualizar CoreScript','chip'),T('Usar PixiJS 5','screen'),T('Redimensionar texturas grandes','screen',true),T('Otimizar tonalidades','flash',true),T('Otimizar desfoque do menu','flash',true),T('Cache de cores dos textos','flash',true),T('Liberar texturas inutilizadas','flash',true),C('Reprodução de vídeo','screen',['Automática','WebView','Player nativo (referência)']),T('Correção de vídeos WebM','screen',true),['Plugins MV/MZ','chip','Gerenciar lista local','pluginsPC']]]);
if(/XP|automático/.test(e))rows.push(['Pokémon Essentials',[T('Correções Pokémon Essentials','chip',true),T('Correções de controles externos','game',true),T('Correção de tilesets grandes','screen',true),T('Otimização de mapas Essentials','flash',true),T('Desativar animação de autotiles','screen')]]);
if(/2000|2003/.test(e))rows.push(['EasyRPG (referência separada)',[T('Compatibilidade com RTP 2000/2003','folder'),T('Correções de gráficos e áudio','screen',true)]]);
}else if(sys==='vn'){rows.push(['Ren’Py',[T('Salvar automaticamente após escolhas','save'),T('Aceleração de hardware de vídeo','screen',true),T('Interface de telas pequenas','phone',true),T('VSync','screen',true),T('Economia de memória','chip',true),T('Reduzir atualizações da tela','flash'),T('Renderização baseada em modelos','screen'),T('Recompilar scripts ao iniciar','chip'),T('Menu rápido Ren’Py','game',true),T('Compatibilidade Live2D','screen',true),T('Histórico de diálogos','history',true),T('Acessibilidade de texto','info'),R('Velocidade de texto (%)','key',100,0,200),R('Intervalo de leitura automática (s)','history',3,1,15),['Arquivos persistentes e saves nativos','save','Gerenciar referências de arquivos','resourcesPC'],['Scripts RPYC','chip','Ferramenta nativa não incluída','demo']] ]);}
else rows.push(['Compatibilidade web / PC',[T('Modo tela cheia','screen',true),T('Aceleração gráfica','screen',true),T('Compatibilidade de entrada','game',true),T('Servidor HTTP local','globe'),T('Modo desktop','screen'),T('Cache de recursos','folder',true)]]);
return rows}
settingsData['Motor e compatibilidade']=[];
settingsData['Recursos do jogo']=[['Arquivos e recursos',[['RTP / Fontes / Saves','folder','Registrar arquivos locais','resourcesPC'],['Aplicar patch (referência)','folder','Registrar pacote sem modificar o jogo','patchPC'],['Verificar arquivos','info','','verifyPC']]]];
settingsData['Biblioteca e importação']=[['Biblioteca',[['Pasta padrão dos jogos','folder','Caminho de referência','text'],T('Detectar motor automaticamente','chip',true),T('Verificar arquivos necessários','folder',true),T('Memorizar ordenação','library',true),T('Pesquisar subpastas','folder',true),T('Ler informações de arquivos ZIP','folder',true),['Backup geral','save','Exportar biblioteca, preferências e metadados','backupPC'],['Restaurar backup','download','Importar com confirmação','restorePC']]]];
settingsData['Controles de PC']=[['Entrada',[T('Sem controles ativos por padrão','eye',true),C('Modo do teclado','key',['Teclado Forja manual','Teclado do aparelho','Teclado Forja automático']),C('Tamanho do teclado','key',['Pequeno','Médio']),T('Simulação de mouse','game',true),R('Sensibilidade do cursor (%)','game',100,20,200),T('Toque como clique','game',true),T('Ocultar controles com toque','eye',true),['Testar teclado Forja','key','','keyboardPC']]]];
settingsData['Configurações'][2][1].unshift(P('Biblioteca e importação','folder'));
settingsData['Aparência'][0][1].push(C('Cor de destaque','grid',['Padrão','Azul','Dourado','Verde','Vermelho']),T('Seguir tema do sistema','phone'));
settingsData['Sistema'][0][1].push(R('Fechar após inatividade (min; 0 = nunca)','history',0,0,120),T('Funções experimentais','chip'));
const settingsBefore10=settings;
settings=function(){if(page==='Motor e compatibilidade')settingsData[page]=engineRows10();let html=settingsBefore10();let pc=isPC10()&&(scope4==='console'||scope4==='game');if((page==='Configurações do jogo'||page==='Configurações do núcleo')&&pc)html=html.replace('</main>',group('Motor específico',item('Motor e compatibilidade','chip',engine10(),'page:Motor e compatibilidade',I('chev'))+item('Tradução','globe','Exportar e importar textos','translationPC')+item('Recursos do jogo','folder','','page:Recursos do jogo')+item('Diagnóstico','info','','diagnosticsPC'))+'</main>');return html};
function identify10(files,folder=false){let paths=files.map(f=>String(f.webkitRelativePath||f.name).replace(/\\/g,'/')),lower=paths.map(p=>p.toLowerCase()),has=re=>lower.some(p=>re.test(p));let find=re=>paths.find(p=>re.test(p.toLowerCase()))||'';let sys='',engine='',entry='',evidence=[];
function hit(s,e,re,why){sys=s;engine=e;entry=find(re);evidence.push(why)}
if(has(/(?:^|\/)game\/[^/]+\.rpyc?$|(?:^|\/)renpy\/|\.rpa$/))hit('vn','Ren’Py (automático)',/\.rpyc?$|\.rpa$/,'Scripts/arquivos Ren’Py');
else if(has(/(?:^|\/)rmmz_core\.js$|\.rmmzproject$/))hit('rpgm','RPG Maker MZ',/index\.html$|\.rmmzproject$/,'CoreScript MZ');
else if(has(/(?:^|\/)rpg_core\.js$|\.rpgproject$/))hit('rpgm','RPG Maker MV',/index\.html$|\.rpgproject$/,'CoreScript MV');
else if(has(/\.rvproj2$|\.rgss3a$|\.rvdata2$/))hit('rpgm','RPG Maker VX Ace',/game\.exe$|\.rvproj2$|\.rgss3a$/,'Arquivos RGSS3');
else if(has(/\.rvproj$|\.rgss2a$|\.rvdata$/))hit('rpgm','RPG Maker VX',/game\.exe$|\.rvproj$|\.rgss2a$/,'Arquivos RGSS2');
else if(has(/\.rxproj$|\.rgssad$|\.rxdata$/))hit('rpgm','RPG Maker XP',/game\.exe$|\.rxproj$|\.rgssad$/,'Arquivos RGSS1');
else if(has(/rpg_rt\.ldb$|rpg_rt\.lmt$/))hit('rpgm','RPG Maker 2000/2003',/rpg_rt\.exe$|rpg_rt\.ldb$/,'Banco de dados RPG_RT');
else if(has(/(?:^|\/)tyrano\/|tyrano\.js$/))hit('tyrano','TyranoBuilder',/index\.html$|tyrano\.js$/,'Recursos Tyrano');
else if(has(/c3runtime\.js$|c2runtime\.js$/))hit('construct',has(/c3runtime\.js$/)?'Construct 3':'Construct 2',/index\.html$|c[23]runtime\.js$/,'Runtime Construct');
else if(has(/app\.asar$/))hit('electron','Electron',/app\.asar$/,'Pacote Electron');
else if(has(/\.swf$/))hit('flash','Adobe Flash / Ruffle',/\.swf$/,'Arquivo SWF');
else if(has(/index\.html$|\.html?$/))hit('html5','HTML5 / JavaScript',/\.html?$/,'Documento HTML (motor a confirmar)');
else if(has(/\.rpyc?$/))hit('vn','Ren’Py (automático)',/\.rpyc?$/,'Script Ren’Py');
if(!entry&&sys)entry=find(/\.exe$|index\.html$|\.rpyc?$|\.rpa$|\.ldb$/)||paths[0];
return {system:sys,engine,entry,evidence,paths,folder:folder?paths[0]?.split('/')[0]||'':'',count:paths.length,size:files.reduce((n,f)=>n+(f.size||0),0),name:folder?paths[0]?.split('/')[0]||'Jogo':(paths[0]||'Jogo').split('/').pop().replace(/\.[^.]+$/,'')}}
let candidate10=null,editGame10=null,restoreData10=null;
// BEGIN catalogue 156
const limits156={gb:4,gbc:4,gba:4,nes:4,snes:8,n64:4,ps1:8,psp:16,vn:1,rpgm:1};
function fold156(s){return String(s??'').normalize('NFD').replace(/[\u0300-\u036f]/g,'').toLowerCase().trim()}
function names156(raw){
  const values=Array.isArray(raw)?raw:String(raw||'').split(/[;\n]/);
  const out=[],seen=new Set();
  for(const value of values){
    if(typeof value!=='string')continue;
    const v=value.trim(),k=fold156(v);
    if(k&&!seen.has(k)&&v.length<=64&&!/[\x00-\x1f]/.test(v)){out.push(v);seen.add(k)}
    if(out.length===24)break;
  }
  return out;
}
function metadata156(g){
  const m=g.catalogue156||{},year=Number(m.year),players=Number(m.players);
  return {year:Number.isInteger(year)&&year>=1950&&year<=new Date().getFullYear()?year:0,
    players:Number.isInteger(players)&&players>0&&players<=(limits156[g.system]||1)?players:0,
    developers:names156(m.developers),genres:names156(m.genres)};
}
function players156(n){return n+' '+(n===1?'jogador':'jogadores')}
function tags156(m){return [m.year||'',...m.developers,...m.genres,m.players?players156(m.players):''].filter(Boolean)}
function match156(g,term){
  if(!term?.trim())return true;
  const parts=fold156(term).split('|'),sys=systems.find(s=>s.id===g.system);
  const values=[g.name,g.system,sys?.name,platform156(sys),...tags156(metadata156(g))].map(fold156);
  return parts.filter(t=>t.trim()).some(part=>{
    const [text,...tags]=part.split('#').map(t=>t.trim());
    return (!text||values.some(v=>v.includes(text)))&&tags.filter(Boolean).every(t=>values.slice(1).includes(t));
  });
}
function accept156(g,fields){
  if(!fields||typeof fields!=='object'||g.pending156)return false;
  const fresh=metadata156({system:g.system,catalogue156:fields});
  if(JSON.stringify(g.catalogue156)===JSON.stringify(fresh))return false;
  g.catalogue156=fresh;return true;
}
// END catalogue 156
const pending156=new Map();
let serial156=0;
function write156(g){
  if(!g.pending156||!window.ForjaFolders?.saveMetadata156||g.bindingUnavailable121||!g.sha106||!g.sourceUri53)return;
  const id=String(++serial156),revision=g.pending156;
  if([...pending156.values()].some(a=>a.g===g&&a.revision===revision))return;
  const data=window.metadataPayload156(g);
  pending156.set(id,{g,revision});
  try{window.ForjaFolders.saveMetadata156(JSON.stringify({...data,fields:metadata156(g)}),id)}
  catch(e){window.ForjaMetadata156(id,false)}
  setTimeout(()=>{if(pending156.has(id))window.ForjaMetadata156(id,false)},45000);
}
window.ForjaMetadata156=(id,ok)=>{
  const p=pending156.get(id);pending156.delete(id);
  if(!p||!games.includes(p.g)||p.g.pending156!==p.revision)return;
  if(ok){delete p.g.pending156;save()}
  else toast('Tags mantidas na biblioteca. Gravação na .Forja pendente.');
};
function select156(id,label,entries,current){
  return '<label class="v4input">'+label+'<select id="'+id+'" class="field"><option value="">Não informado</option>'+
    entries.map(([v,t])=>'<option value="'+esc(v)+'"'+(String(v)===String(current)?' selected':'')+'>'+esc(t)+'</option>').join('')+'</select></label>';
}
const genres156=['Ação','Aventura','Corrida','Esporte','Estratégia','Luta','Plataforma','Quebra-cabeça','RPG','Simulação','Sobrevivência','Survival Horror','Terror','Tiro','Visual Novel'];
function form156(g){
  const m=metadata156(g),now=new Date().getFullYear(),capacity=limits156[g.system]||1;
  const known=Number(g.originalPlayers156);
  const max=Number.isInteger(known)&&known>=Math.max(1,m.players)&&known<capacity?known:capacity;
  const list=(key,label,placeholder)=>'<label class="v4input">'+label+'<input class="field" id="'+key+'156" maxlength="1582" placeholder="'+placeholder+'" value="'+esc(m[key].join('; '))+'"></label>';
  return '<section class="fields156"><h3>Informações do jogo</h3><div class="pair156">'+
    select156('year156','Lançamento',Array.from({length:now-1949},(_,i)=>[now-i,now-i]),m.year)+
    select156('players156','Jogadores',Array.from({length:max},(_,i)=>[i+1,players156(i+1)]),m.players)+'</div>'+
    '<small>Informe a capacidade do jogo original, mesmo que o Forja aceite menos controles.</small>'+
    (max<capacity?'<button type="button" id="adjustPlayers156">Corrigir limite do catálogo</button>':'')+
    list('developers','Desenvolvedores','Separe os nomes com ponto e vírgula')+
    list('genres','Gêneros','Separe com ponto e vírgula ou escolha abaixo')+
    '<select class="field" id="addGenre156" aria-label="Adicionar gênero"><option value="">+ Adicionar gênero</option>'+
    genres156.map(v=>'<option>'+v+'</option>').join('')+'</select><div class="tags156" id="tags156"></div></section>';
}
function formValue156(system){
  return metadata156({system,catalogue156:{year:$('#year156').value,players:$('#players156').value,
    developers:$('#developers156').value,genres:$('#genres156').value}});
}
function updatePlayers156(){
  const field=$('#players156'),system=$('#pcSystem10').value;
  if(!field)return;
  const max=limits156[system]||1;
  field.closest('label').outerHTML=select156('players156','Jogadores',Array.from({length:max},(_,i)=>[i+1,players156(i+1)]),field.value);
  showTags156();
}
function showTags156(){
  if(!$('#year156'))return;
  const m=formValue156($('#pcSystem10').value);
  $('#tags156').innerHTML=tags156(m).map(t=>'<span>#'+esc(t)+'</span>').join('');
}
function commit156(g){
  if(!$('#year156'))return;
  const fields=formValue156(g.system);
  if(g.pending156||JSON.stringify(fields)!==JSON.stringify(metadata156(g))){
    g.catalogue156=fields;g.catalogueEdited156=true;
    if(g.sourceUri53){g.pending156=Date.now();write156(g)}
  }
}
function filter156(){
  const list=games.filter(g=>!g.demo),all=list.map(metadata156);
  function unique(values){return [...new Set(values)].sort((a,b)=>String(a).localeCompare(String(b),'pt-BR',{numeric:true})).map(v=>[v,v])}
  dlg10('Filtrar jogos', '<div class="fields156">'+
    select156('systemFilter156','Plataforma',systems.filter(s=>list.some(g=>g.system===s.id)).map(s=>[platform156(s),platform156(s)]))+
    select156('yearFilter156','Lançamento',unique(all.map(m=>m.year).filter(Boolean)).reverse())+
    select156('devFilter156','Desenvolvedor',unique(all.flatMap(m=>m.developers)))+
    select156('genreFilter156','Gênero',unique(all.flatMap(m=>m.genres)))+
    select156('countFilter156','Jogadores',unique(all.map(m=>m.players).filter(Boolean)).map(([n])=>[players156(n),players156(n)]))+
    '<label class="v4input">Combinar filtros<select class="field" id="combine156"><option value=" ">Todas as tags</option><option value=" | ">Qualquer tag</option></select></label></div>',
    '<button data-act="clear156">Limpar</button><button data-act="apply156">Aplicar</button>');
}
function importForm10(c,editing=false){candidate10=c;editGame10=editing?selected?.id:null;let sys=c.system||'rpgm';let engines=PC10[sys]||systems.find(s=>s.id===sys)?.cores||['Automático'];let list=systems.map(s=>s.id);dlg10(editing?'Editar jogo':'Adicionar jogo de PC',field10('pcName10','Nome',c.name)+field10('pcVersion10','Versão do jogo',c.version||'')+'<label class="v4input">Plataforma'+select10('pcSystem10',list,sys)+'</label><label class="v4input">Motor'+select10('pcEngine10',[...new Set([...engines,c.engine].filter(Boolean))],c.engine||engines[0])+'</label>'+field10('pcEntry10','Executável / arquivo inicial',c.entry||c.filename||'')+field10('pcFolder10','Pasta de referência',c.folder||'')+note10(c.evidence?.length?'Detecção: '+c.evidence.join('; '):'Motor selecionado manualmente. Nenhum arquivo é enviado ao servidor.')+note10(c.sourceUri53?'A edição mantém o vínculo com os arquivos e salvamentos deste jogo.':'Selecione a pasta do jogo para verificar os arquivos.'),'<button data-act="dismiss">Cancelar</button><button data-act="pcImportSave">Salvar</button>');let sel=$('#pcSystem10');if(sel){sel.disabled=!!(editing&&c.sourceUri53);sel.innerHTML=platformOptions17(sys);sel.onchange=()=>{let opt=PC10[sel.value]||systems.find(s=>s.id===sel.value)?.cores||['Automático'];$('#pcEngine10').innerHTML=opt.map(v=>'<option value="'+esc(v)+'">'+esc(v)+'</option>').join('')}}}
const importBefore10=importFiles;
importFiles=function(files){let fs=Array.from(files);if(!fs.length)return;let folder=fs.some(f=>f.webkitRelativePath);let info=identify10(fs,folder),isPc=!!PC10[importTarget];if(info.system||isPc){if(!info.system){info.system=importTarget;info.engine=PC10[importTarget][0];info.entry=info.paths[0];info.evidence=[]}importForm10(info);return}importBefore10(fs)};
async function zipEntries10(f){if(f.size<22)throw Error('ZIP inválido');let tail=new Uint8Array(await f.slice(Math.max(0,f.size-65557)).arrayBuffer()),v=new DataView(tail.buffer),e=-1;for(let p=tail.length-22;p>=0;p--)if(v.getUint32(p,true)===0x06054b50&&p+22+v.getUint16(p+20,true)===tail.length){e=p;break}if(e<0)throw Error('Diretório ZIP não encontrado');let count=v.getUint16(e+10,true),size=v.getUint32(e+12,true),off=v.getUint32(e+16,true);if(count===65535||size>12*1024*1024||off+size>f.size)throw Error('ZIP64 ou diretório muito grande não suportado');let b=new Uint8Array(await f.slice(off,off+size).arrayBuffer()),dv=new DataView(b.buffer),names=[],encrypted=false;let p=0;for(let i=0;i<count&&p+46<=b.length;i++){if(dv.getUint32(p,true)!==0x02014b50)break;let flag=dv.getUint16(p+8,true),n=dv.getUint16(p+28,true),ex=dv.getUint16(p+30,true),c=dv.getUint16(p+32,true);if(p+46+n+ex+c>b.length)break;encrypted||=!!(flag&1);let name=new TextDecoder().decode(b.slice(p+46,p+46+n));if(!name.endsWith('/'))names.push({name:name.split('/').pop(),webkitRelativePath:name,size:dv.getUint32(p+24,true)});p+=46+n+ex+c}return {names,encrypted}}
function translationPage10(){let t=data10('translations');return '<main class="prefs">'+group('Tradução do jogo',note10('Ferramenta local de organização de textos. Não traduz automaticamente nem altera os arquivos do jogo.')+item('Selecionar textos originais','folder','TXT, JSON ou RPY; leitura local','textSourcePC')+item('Exportar para tradução por IA','upload',t.source.length+' entradas originais','translationExport')+item('Copiar comando de tradução','key','Preservar IDs, variáveis e códigos','translationPrompt')+item('Importar tradução','download',t.translated.length+' entradas traduzidas','translationImport')+item('Visualizar textos','info','','translationReview')+item('Exportar tradução validada','save','','translationDownload')+item('Restaurar idioma original','restart','Remove apenas a tradução guardada','translationClear'))+'</main>'}
function pluginPage10(){let arr=data10('plugins');return '<main class="prefs">'+group('Plugins MV / MZ',item('Importar lista plugins.js','folder','Lê configuração sem executar JavaScript','pluginImport')+item('Adicionar plugin','add','','pluginNew')+arr.map((p,i)=>item(p.name,'chip',p.description||'Configuração local','pluginEdit:'+i,'<span class="toggle '+(p.enabled?'on':'')+'"></span>')).join('')+item('Exportar configuração','upload','','pluginExport'))+note10('Alterações não modificam os arquivos originais do jogo. A exportação permite revisar a configuração.')+'</main>'}
function resourcesPage10(){let arr=data10('resources');return '<main class="prefs">'+group('Recursos registrados',item('Adicionar RTP, fonte, save ou patch','folder','Registra nomes e tamanhos locais','resourceFile')+arr.map((r,i)=>item(r.name,'folder',r.kind+' · '+r.size+' bytes','resourceOpen:'+i)).join(''))+note10('Arquivos registrados como metadados. Instalação, extração e aplicação de patches exigem o aplicativo Android.')+'</main>'}
function diagnosticPage10(){let arr=data10('logs');return '<main class="prefs">'+group('Diagnóstico',item('Verificar arquivos do jogo','info','','verifyPC')+item('Copiar diagnóstico','copy','','diagCopy116')+item('Exportar relatório','upload','','diagExport')+item('Limpar registros','trash','','diagClear')+note10('O diagnóstico nativo mostra a última sessão do motor. Os registros abaixo são da biblioteca.')+arr.map(x=>'<div class="pref"><div class="info"><strong>'+esc(x.message)+'</strong><small>'+esc(new Date(x.time).toLocaleString('pt-BR'))+'</small></div></div>').join(''))+'</main>'}
function verify10(){let g=selected;if(!g){toast('Selecione um jogo');return}let count=g.fileCount||0,ev=g.evidence||[];dlg10('Verificar arquivos',note10('Motor: '+(g.engine||'Não identificado'))+note10('Arquivo inicial: '+(g.entry||g.filename||'Não informado'))+note10('Arquivos observados na importação: '+count)+note10(ev.length?'Indícios: '+ev.join('; '):'Sem verificação de estrutura.')+note10('O navegador não mantém acesso permanente à pasta. Selecione-a novamente para conferir o estado atual.'),'<button data-act="dismiss">Fechar</button><button data-act="verifyFolderPC">Selecionar pasta</button>');log10('Verificação de metadados: '+g.name)}
let keyPanel32=null,keyTarget32=null,keyPage32=null,keyShift32=false,keySymbols32=false,keyModeRestore32=null;
function editable32(e){return !!e?.isConnected&&!e.disabled&&!e.readOnly&&(e.matches('textarea,input:not([type]),input[type="text"],input[type="search"],input[type="email"],input[type="password"],input[type="tel"],input[type="url"],input[type="number"]')||e.isContentEditable)}
function rememberKeyTarget32(e){if(!editable32(e)||keyPanel32?.contains(e))return;keyTarget32=e;keyPage32=page}
function restoreKeyMode32(){if(!keyModeRestore32)return;let [e,old]=keyModeRestore32;if(e.isConnected){if(old===null)e.removeAttribute('inputmode');else e.setAttribute('inputmode',old)}keyModeRestore32=null}
function useKeyMode32(e){if(page!=='game'||!editable32(e)||keyboardPreference117(prefs,[scopeKey4(),...(scope4==='game'?['console:'+system4()]:[]),'global'])==='android')return;if(keyModeRestore32?.[0]===e)return;restoreKeyMode32();keyModeRestore32=[e,e.getAttribute('inputmode')];e.setAttribute('inputmode','none')}
function closeKey32(){keyPanel32?.remove();keyPanel32=null;restoreKeyMode32()}
function keyBounds32(){if(!keyPanel32)return;let r=keyPanel32.getBoundingClientRect(),v=window.visualViewport,w=v?.width||innerWidth,h=v?.height||innerHeight,st=getComputedStyle(document.documentElement),safe=n=>Math.max(0,parseFloat(st.getPropertyValue('--safe-'+n+'33'))||0),l=safe('left')+4,t=safe('top')+4;let x=Math.max(l,Math.min(Math.max(l,w-r.width-safe('right')-4),r.left)),y=Math.max(t,Math.min(Math.max(t,h-r.height-safe('bottom')-4),r.top));Object.assign(keyPanel32.style,{left:x+'px',top:y+'px',bottom:'auto',right:'auto',transform:'none'});}
function keyPress32(k){if(k==='@shift'){keyShift32=!keyShift32;keyRender32();return}if(k==='@symbols'){keySymbols32=!keySymbols32;keyRender32();keyBounds32();return}let t=keyPage32===page&&editable32(keyTarget32)?keyTarget32:null;let value=k==='@space'?' ':k==='@enter'?'\n':k==='@back'?'':k;let key=k==='@space'?' ':k==='@enter'?'Enter':k==='@back'?'Backspace':k;if(t){t.focus({preventScroll:true});if(t.isContentEditable){if(k==='@back')document.execCommand('delete');else document.execCommand('insertText',false,value)}else if(k==='@enter'&&t.tagName==='INPUT'){t.dispatchEvent(new KeyboardEvent('keydown',{key:'Enter',code:'Enter',bubbles:true,cancelable:true}));t.dispatchEvent(new KeyboardEvent('keyup',{key:'Enter',code:'Enter',bubbles:true}));}else{let a=t.selectionStart??t.value.length,b=t.selectionEnd??a;if(k==='@back'&&a===b&&a>0){let before=Array.from(t.value.slice(0,a)).pop()||'';a-=before.length}try{t.setRangeText(value,a,b,'end')}catch{t.value=t.value.slice(0,a)+value+t.value.slice(b)}t.dispatchEvent(new Event('input',{bubbles:true}));}}else if(page==='game'&&!editMode&&!modal){const detail={key,text:value};sendInput34({source:'forja-keyboard',type:'key',player:1,...detail,pressed:true});sendInput34({source:'forja-keyboard',type:'key',player:1,...detail,pressed:false,text:''});let z=$('#gamezone');if(z)z.dispatchEvent(new CustomEvent('forja:keyboard',{bubbles:true,detail}))}if(keyShift32&&!keySymbols32&&k.length===1&&/[a-zç]/i.test(k)){keyShift32=false;keyRender32()}}
function keyRender32(){if(!keyPanel32)return;let rows=keySymbols32?[Array.from('1234567890'),Array.from('!@#$%&*()-'),Array.from('_+=/\\:;?.,'),Array.from('áéíóúàâêôãõçü'),['[',']','{','}','<','>','|','~','^','"',"'"]]:[Array.from('1234567890'),Array.from('qwertyuiop'),Array.from('asdfghjklç'),Array.from('zxcvbnm,.?')];let keys=keyPanel32.querySelector('.keyrows32');keys.replaceChildren();function button(k,label=k,weight=1){let b=document.createElement('button');b.type='button';b.tabIndex=0;b.dataset.key34='keyboard:'+k;b.textContent=label;b.style.flex=String(weight);b.addEventListener('pointerdown',e=>e.preventDefault());b.addEventListener('click',()=>keyPress32(k));return b}for(let row of rows){let line=document.createElement('div');for(let k of row){if(keyShift32)k=k.toUpperCase();line.append(button(k))}keys.append(line)}let line=document.createElement('div');line.append(button('@shift',keyShift32?'⇧✓':'⇧',1.2),button('@symbols',keySymbols32?'ABC':'?123',1.5),button('@space','Espaço',4),button('@back','⌫',1.4),button('@enter','↵',1.4));keys.append(line);if(focusMode15||tv15())ensureFocus15()}
function keyboard10(){if(keyPanel32){closeKey32();return}rememberKeyTarget32(document.activeElement);if(modal?.type==='gamemenu'){modal=null;document.querySelector('.shade')?.remove()}if(keyPage32!==page||!editable32(keyTarget32))keyTarget32=null;if(keyTarget32)useKeyMode32(keyTarget32);keyPage32=page;keyShift32=false;keySymbols32=false;let panel=document.createElement('section');panel.className='forja-key32'+(prefValue4('Tamanho do teclado','Pequeno','Controles de PC')==='Médio'?' medium32':'');panel.setAttribute('aria-label','Teclado Forja');panel.innerHTML='<div class="keybar32"><span class="keyhandle32" title="Arrastar teclado">⠿ Teclado Forja</span><button type="button" aria-label="Fechar teclado">×</button></div><div class="keyrows32"></div>';document.body.append(panel);keyPanel32=panel;let close=panel.querySelector('.keybar32 button');close.addEventListener('pointerdown',e=>e.preventDefault());close.addEventListener('click',closeKey32);let handle=panel.querySelector('.keyhandle32'),pos=F11.keyboard.position32;if(pos&&Number.isFinite(pos.x)&&Number.isFinite(pos.y)){panel.style.left=pos.x+'px';panel.style.top=pos.y+'px';panel.style.bottom='auto';panel.style.transform='none'}handle.addEventListener('pointerdown',e=>{e.preventDefault();let r=panel.getBoundingClientRect(),dx=e.clientX-r.left,dy=e.clientY-r.top;handle.setPointerCapture(e.pointerId);handle.onpointermove=ev=>{Object.assign(panel.style,{left:(ev.clientX-dx)+'px',top:(ev.clientY-dy)+'px',bottom:'auto',transform:'none'});keyBounds32()};let end=()=>{handle.onpointermove=null;let r=panel.getBoundingClientRect();F11.keyboard.position32={x:r.left,y:r.top};save()};handle.onpointerup=handle.onpointercancel=end});keyRender32();keyBounds32()}
function autoKey32(){return page==='game'&&keyboardPreference117(prefs,[scopeKey4(),...(scope4==='game'?['console:'+system4()]:[]),'global'])==='auto'}
document.addEventListener('pointerdown',e=>{if(editable32(e.target)&&autoKey32()){rememberKeyTarget32(e.target);useKeyMode32(e.target)}},true);
document.addEventListener('focusin',e=>{if(!editable32(e.target))return;rememberKeyTarget32(e.target);if(keyPanel32)useKeyMode32(e.target);else if(autoKey32())keyboard10()});
window.addEventListener('resize',keyBounds32);window.visualViewport?.addEventListener('resize',keyBounds32);
const oldTitle10=title;title=function(){return ({translationPC:'Tradução',pluginsPC:'Plugins',resourcesPC:'Recursos do jogo',diagnosticsPC:'Diagnóstico'}[page]||oldTitle10())};
const oldRender10=render;render=function(){let pages={translationPC:translationPage10,pluginsPC:pluginPage10,resourcesPC:resourcesPage10,diagnosticsPC:diagnosticPage10};if(pages[page]){app.__renderHtml116=null;app.innerHTML=top()+pages[page]();renderModal()}else oldRender10();let c=prefs['global|Aparência|Cor de destaque'],colors={'Azul':'#51aaff','Dourado':'#d4af37','Verde':'#64b58a','Vermelho':'#e06e69'};document.documentElement.style.setProperty('--accent',colors[c]||'');persist10()};
const oldConfig10=configPage4;configPage4=function(){let h=oldConfig10();if(isPC10())h=h.replace('</main>',group('Motor específico',item('Motor e compatibilidade','chip',engine10(),'page:Motor e compatibilidade')+item('Tradução','globe','','translationPC')+item('Recursos do jogo','folder','','resourcesPC')+item('Diagnóstico','info','','diagnosticsPC'))+'</main>');return h};
const oldGameOptions10=gameOptions;gameOptions=function(){let h=oldGameOptions10();return h.replace('</main>',group('Gerenciamento',item('Editar jogo','key','','editPC')+(window.ForjaFolders?.confirmExternalBackup109&&selected?.sourceUri53&&['vn','rpgm','nes','snes','n64','gb','gbc','gba','ps1',...(typeof classic158==='undefined'?[]:classic158)].includes(selected.system)?item('Conferir dados do jogo','save','Localizar saves, slots e configurações na .Forja','confirmExternalBackup109'):'')+(selected?.sourceUri53&&!selected.archiveMember60&&['vn','rpgm','n64','snes','nes','gb','gbc','gba','ps1'].includes(selected.system)?item('Atualizar metadados','restart','Conferir somente este jogo','refreshGame109'):'')+item('Exportar configuração do jogo','upload','','exportGamePC')+item('Localizar pasta','folder','','locatePC')+(isPC10()?item('Motor e compatibilidade','chip',engine10(),'page:Motor e compatibilidade')+item('Tradução','globe','','translationPC')+item('Recursos do jogo','folder','','resourcesPC')+item('Diagnóstico','info','','diagnosticsPC'):''))+'</main>')};
const oldModal10=renderModal;renderModal=function(){oldModal10();let dialogEl=document.querySelector('.dialog');if(!dialogEl||!modal)return;if(modal.type==='add'&&!window.ForjaFolders){let actions=dialogEl.querySelector('.dialog-actions');actions?.insertAdjacentHTML('beforebegin',group('Jogos de PC',item('Adicionar manualmente','add','','manualPC')+item('Importar pacote compactado','folder','Inspecionar ZIP ou registrar outro pacote','archivePC')))}if(modal.type==='game'){let actions=dialogEl.querySelector('.dialog-actions');actions?.insertAdjacentHTML('beforebegin',item('Editar jogo','key','','editPC')+(selected?.sourceUri53&&!selected.archiveMember60&&['vn','rpgm','n64','snes','nes','gb','gbc','gba','ps1'].includes(selected.system)?item('Atualizar metadados','restart','Conferir somente este jogo','refreshGame109'):'')+(window.ForjaFolders&&selected?.sha106&&['vn','rpgm'].includes(selected.system)&&!selected.archiveMember60&&!/2000|2003/.test(selected.engine||'')?item('Importar saves','download','Dos dados individuais do jogo','importPcSaves109'):'')+item('Exportar configuração','upload','','exportGamePC')+item('Localizar pasta','folder','','locatePC')+(isPC10()?item('Tradução','globe','','translationPC')+item('Motor e compatibilidade','chip',engine10(),'page:Motor e compatibilidade'):'') )}};
const prevButtons10=buttons;buttons=function(){if(isPC10()&&mapMode4!=='functions')return ['↑','↓','←','→','Enter','Escape','Space','Shift','Ctrl','Alt','Tab','Backspace','Clique esquerdo','Clique direito','Cursor','Avançar','Retroceder','Leitura automática','Teclado','Ocultar','Captura','Menu'];return prevButtons10()};
const prevLayout10=gameLayout;gameLayout=function(){let sys=system4();if(!isPC10())return prevLayout10();let scoped=V4.configs['layout:'+scopeKey4()+'|'+sys]||V4.configs['layout:global|'+sys];return scoped||[['Menu',50,94,'menub'],['Teclado',9,92,'menub'],['Ocultar',91,92,'menub'],['Cursor',15,72,'pad'],['Enter',85,76,''],['Escape',73,76,''],['Avançar',88,35,'shoulder'],['Retroceder',12,35,'shoulder'],['Captura',50,8,'menub']]};
const prevGame10=renderGame;renderGame=function(){let h=prevGame10();if(isPC10()&&!editMode){let hide=prefValue4('Sem controles ativos por padrão',true,'Controles de PC');if(hide&&!P10.showControls){h=h.replace(/<button class="ctrl [^"]*"[^>]*data-control="([^"]+)"[^>]*>[\s\S]*?<\/button>/g,(s,b)=>['Menu','Captura','Teclado','Ocultar'].includes(b)?s:'')}h=h.replace(/data-control="Teclado"/g,'data-control="Teclado" data-act="keyboardPC"').replace(/data-control="Ocultar"/g,'data-control="Ocultar" data-act="togglePCControls"').replace(/data-control="Captura"/g,'data-control="Captura" data-act="capturePC"')}return h};
const oldAct10=act;act=function(a){let [cmd,...parts]=a.split(':'),v=parts.join(':');switch(cmd){
case'manualPC':importForm10({system:isPC10(category)?category:'rpgm',name:'',entry:'',folder:'',evidence:[]});return;
case'editPC':if(selected)importForm10({...selected,entry:selected.entry||selected.filename,evidence:selected.evidence||[]},true);return;
case'archivePC':file10('archive','.zip,.rar,.7z,.tar,.jgp');return;
case'pcImportSave':{let name=$('#pcName10').value.trim(),sys=$('#pcSystem10').value,engine=$('#pcEngine10').value,entry=$('#pcEntry10').value.trim(),folder=$('#pcFolder10').value.trim();if(!name||!systems.some(s=>s.id===sys)){toast('Informe nome e plataforma');return}let g=editGame10?games.find(g=>g.id===editGame10):null;if(g?.sourceUri53){
  if(sys!==g.system){toast('A plataforma precisa corresponder à pasta reconhecida.');return}
  if(name!==g.name)g.nameEdited=true;
  if($('#pcVersion10').value.trim()!==(g.version||''))g.versionEdited=true;
  if(engine!==g.engine)g.engineEdited=true;
}
if(!g){let id='pc-'+Date.now()+'-'+Math.random().toString(36).slice(2,8);g={id,size:candidate10.size||0};games.push(g)}Object.assign(g,{name,system:sys,engine,version:$('#pcVersion10').value.trim(),entry,folder,filename:g.sourceUri53?g.filename:entry||name,fileCount:candidate10.count||candidate10.fileCount||0,evidence:candidate10.evidence||[],archive:candidate10.archive||g.archive||''});selected=g;commit156(g);save();modal=null;if(page==='home'&&tab==='Início')tab='Todos';render();toast(editGame10?'Jogo atualizado':'Jogo adicionado');editGame10=null;return}
case'enginechoose':{let sys=system4();dlg10('Versão do motor',(PC10[sys]||[]).map(e=>item(e,'chip',engine10()===e?'Atual':'Referência','engineSet:'+e)).join(''));return}
case'engineSet':if(selected&&scope4==='game'){selected.engine=v;selected.engineEdited=true;}else prefs['engine.default.'+system4()]=v;save();modal=null;render();return;
case'locatePC':dlg10('Pasta do jogo',note10(selected?.folder||'Nenhuma pasta registrada')+note10('O navegador não pode abrir diretamente o gerenciador de arquivos do Android.'),'<button data-act="dismiss">Fechar</button><button data-act="verifyFolderPC">Selecionar pasta</button>');return;
case'verifyPC':verify10();return;
case'verifyFolderPC':$('#verifyFolder10').click();return;
case'exportGamePC':if(selected){dl10('forja-jogo.json',{game:selected,preferences:Object.fromEntries(Object.entries(prefs).filter(([k])=>k.startsWith('game:'+selected.id+'|'))),plugins:P10.plugins['game:'+selected.id]||[],translations:P10.translations['game:'+selected.id]||{}});toast('Configuração exportada')}return;
case'backupPC':save();dl10('forja-backup.json',{format:'forja-backup',version:1,data:JSON.parse(localStorage.getItem('forja-visual-v1')||'{}')});toast('Backup exportado');return;
case'restorePC':file10('restore','.json');return;
case'restoreConfirmPC':if(restoreData10){try{localStorage.setItem('forja-visual-v1',JSON.stringify(restoreData10));location.reload()}catch{toast('Não foi possível restaurar: espaço insuficiente')}}return;
case'translationPC':case'pluginsPC':case'resourcesPC':case'diagnosticsPC':go(cmd);return;
case'page':if(v==='Motor e compatibilidade'&&scope4!=='console'&&selected&&isPC10(selected.system))scope4='game';if(v==='Diagnóstico'){go('diagnosticsPC');return}if(v==='Recursos do jogo'){go('resourcesPC');return}break;
case'textSourcePC':file10('source','.txt,.json,.rpy');return;
case'translationPrompt':{let t='Traduza somente os campos text para português do Brasil. Preserve IDs, estrutura JSON, variáveis, tags e códigos; devolva o JSON completo.';if(navigator.clipboard?.writeText)navigator.clipboard.writeText(t).then(()=>toast('Comando copiado')).catch(()=>dlg10('Comando de tradução','<textarea class="field" rows="5">'+esc(t)+'</textarea>'));else dlg10('Comando de tradução','<textarea class="field" rows="5">'+esc(t)+'</textarea>');return}
case'translationExport':{let t=data10('translations');if(!t.source.length){toast('Selecione textos originais');return}dl10('forja-traduzir.json',{language:'pt-BR',entries:t.source});return}
case'translationImport':file10('translation','.json');return;
case'translationReview':{let t=data10('translations');dlg10('Prévia dos textos',t.source.slice(0,50).map((x,i)=>'<div class="pref"><div class="info"><strong>'+esc(x.text)+'</strong><small>'+esc(t.translated.find(y=>y.id===x.id)?.text||'Sem tradução')+'</small></div></div>').join('')||note10('Nenhum texto selecionado'));return}
case'translationDownload':{let t=data10('translations');if(!t.translated.length){toast('Nenhuma tradução validada');return}dl10('forja-traducao.json',{language:'pt-BR',entries:t.translated});return}
case'translationClear':dlg10('Restaurar idioma original',note10('Remover a tradução salva? Os textos originais serão preservados.'),'<button data-act="dismiss">Cancelar</button><button data-act="translationClearYes">Restaurar</button>');return;
case'translationClearYes':data10('translations').translated=[];save();modal=null;render();return;
case'pluginImport':file10('plugins','.js,.json');return;
case'pluginNew':case'pluginEdit':{let i=cmd==='pluginNew'?-1:Number(v),p=data10('plugins')[i]||{};dlg10('Plugin',field10('pluginName10','Nome',p.name||'')+field10('pluginDesc10','Descrição',p.description||'')+'<label class="pref"><input type="checkbox" id="pluginEnable10" '+(p.enabled!==false?'checked':'')+'> Ativado</label>',(i>=0?'<button data-act="pluginDelete:'+i+'">Excluir</button>':'')+'<button data-act="pluginSave:'+i+'">Salvar</button>');return}
case'pluginSave':{let p={name:$('#pluginName10').value.trim(),description:$('#pluginDesc10').value.trim(),enabled:$('#pluginEnable10').checked};if(!p.name){toast('Informe o nome');return}let arr=data10('plugins'),i=Number(v);if(i<0)arr.push(p);else arr[i]={...arr[i],...p};save();modal=null;render();return}
case'pluginDelete':data10('plugins').splice(Number(v),1);save();modal=null;render();return;
case'pluginExport':dl10('forja-plugins.json',data10('plugins').map(p=>({name:p.name,status:p.enabled,description:p.description,parameters:p.parameters||{}})));return;
case'resourceFile':case'patchPC':file10(cmd==='patchPC'?'patch':'resource');return;
case'resourceOpen':{let r=data10('resources')[Number(v)];dlg10(r.name,note10(r.kind+' · '+r.size+' bytes'),'<button data-act="resourceDelete:'+v+'">Remover registro</button><button data-act="dismiss">Fechar</button>');return}
case'resourceDelete':data10('resources').splice(Number(v),1);save();modal=null;render();return;
case'diagCopy116':{try{window.ForjaFolders.showDiagnostic116(selected?.system==='vn'?'vn':selected?.system==='rpgm'?'rpgm':'all')}catch(e){toast('Diagnóstico nativo indisponível.')}return;}
case'diagExport':dl10('forja-diagnostico.json',{engine:engine10(),game:selected?.name||'',logs:data10('logs')});return;
case'diagClear':P10.logs[context10()]=[];save();render();return;
case'keyboardPC':keyboard10();return;
case'keyPC':keyPress32(v==='back'?'@back':v==='space'?'@space':v==='enter'?'@enter':v);return;
case'togglePCControls':P10.showControls=!P10.showControls;render();return;
case'capturePC':toast('A captura real depende do motor; esta tela não contém vídeo do jogo');return;
case'play':P10.showControls=false;break;
}oldAct10(a)};
$('#verifyFolder10').onchange=e=>{let info=identify10(Array.from(e.target.files),true);if(selected){selected.fileCount=info.count;selected.evidence=info.evidence;selected.folder=info.folder;log10('Pasta verificada: '+info.count+' arquivos; '+(info.engine||'motor não identificado'));save()}e.target.value='';verify10()};
$('#pcFile10').onchange=async e=>{let f=e.target.files[0],kind=e.target.dataset.kind;e.target.value='';if(!f)return;try{
if(kind==='archive'){let c={name:f.name.replace(/\.[^.]+$/,''),system:isPC10(category)?category:'rpgm',engine:'',archive:f.name,size:f.size,evidence:[],count:0};if(/\.zip$/i.test(f.name)){let z=await zipEntries10(f),info=identify10(z.names,false);Object.assign(c,{...info,name:c.name,system:info.system||c.system,archive:f.name,size:f.size,evidence:[...info.evidence,'ZIP: '+z.names.length+' arquivos'+(z.encrypted?' (criptografado)':'')]})}else c.evidence=['Formato registrado; conteúdo não inspecionado'];importForm10(c);return}
if(kind==='restore'){let b=JSON.parse(await read10(f,20*1024*1024));if(b.format!=='forja-backup'||!Array.isArray(b.data?.games)||typeof b.data.prefs!=='object')throw Error('Backup inválido');restoreData10=b.data;dlg10('Restaurar backup',note10('O backup contém '+b.data.games.length+' jogos. Ele substituirá os dados locais atuais.'),'<button data-act="dismiss">Cancelar</button><button data-act="restoreConfirmPC">Restaurar</button>');return}
if(kind==='source'){let str=await read10(f,2*1024*1024),entries;if(/\.json$/i.test(f.name)){let val=JSON.parse(str);let list=Array.isArray(val)?val:val.entries;if(!Array.isArray(list))throw Error('Use uma lista JSON de textos ou entradas');entries=list.map((x,i)=>({id:String(x?.id??i+1),text:typeof x==='string'?x:String(x?.text??'')})).filter(x=>x.text)}else if(/\.rpy$/i.test(f.name)){entries=str.split(/\r?\n/).flatMap((line,i)=>{let m=line.match(/^\s*(?:[\w.]+\s+)?("(?:[^"\\]|\\.)*")\s*$/);if(!m)return [];try{return [{id:String(i+1),text:JSON.parse(m[1])}]}catch{return []}})}else entries=str.split(/\r?\n/).map((text,i)=>({id:String(i+1),text})).filter(x=>x.text.trim());if(!entries.length||entries.length>10000||new Set(entries.map(x=>x.id)).size!==entries.length)throw Error('Textos vazios, IDs duplicados ou limite de 10 mil entradas');let t=data10('translations');t.source=entries;t.translated=[];save();render();toast(entries.length+' textos importados');return}
if(kind==='translation'){let obj=JSON.parse(await read10(f,2*1024*1024)),list=Array.isArray(obj)?obj:obj.entries,t=data10('translations');if(!Array.isArray(list)||!t.source.length)throw Error('Importe primeiro os textos originais');let ids=new Set(t.source.map(x=>x.id)),seen=new Set();if(list.length!==t.source.length||list.some(x=>!ids.has(String(x.id))||typeof x.text!=='string'||seen.has(String(x.id))||!seen.add(String(x.id))))throw Error('IDs ou quantidade não correspondem aos originais');t.translated=list.map(x=>({id:String(x.id),text:x.text}));save();render();toast('Tradução validada por IDs e importada');return}
if(kind==='plugins'){let str=(await read10(f,2*1024*1024)).trim().replace(/^(?:(?:\/\/[^\n]*\n|\/\*[\s\S]*?\*\/)\s*)+/,'').trim(),json=str;if(/^var\s+\$plugins\s*=/.test(str))json=str.replace(/^var\s+\$plugins\s*=\s*/,'').replace(/;\s*$/,'');let arr=JSON.parse(json);if(!Array.isArray(arr))throw Error('Lista de plugins inválida');P10.plugins[context10()]=arr.filter(x=>typeof x.name==='string').map(x=>({name:x.name,enabled:!!x.status,description:String(x.description||''),parameters:x.parameters||{}}));save();render();toast('Lista de plugins importada');return}
if(kind==='patch'||kind==='resource'){data10('resources').push({name:f.name,size:f.size,kind:kind==='patch'?'Patch (não aplicado)':'Recurso',time:Date.now()});log10('Recurso registrado: '+f.name);modal=null;render();toast('Arquivo registrado; não modificado');return}
}catch(err){toast(err.message||'Não foi possível ler o arquivo')}};


// V11: Forja visual — controle, slots, central de tradução.
const F11=stored.v11&&typeof stored.v11==='object'?stored.v11:{};
F11.slotNames??={};F11.slotRecovery??={};F11.nativeRefs??={};F11.trans??={};F11.models??=[];F11.universal??=null;F11.toolbar??={};F11.keyboard??={};F11.comboTime??={};
function persist11(){persistSection('v11',F11)}
function slotKey11(){return selected?.id||'preview'}
function state11(){return F11.trans[context10()]??={drafts:{},history:[],enabled:false,paused:false,report:[],outbox:[]}}
function safe11(x){return JSON.parse(JSON.stringify(x))}
function iconFor11(b,model=1){let p='',v='0 0 64 64';if(b==='Menu'||b==='Forja'){v='0 0 64 28';p='M2 10 5 5 10 2H53L58 5 61 10V17L58 22 53 25H10L5 22 2 17Z M3 10 8 4 13 3H50L56 6 60 10V17L55 23 50 24H13L8 22 3 17Z M17 8 24 8 25 7 46 7 46 9 41 10 36 15 40 18 40 20 30 19 29 20 23 20 23 18 27 15 24 13 20 12Z M26 9 26 13 27 15 29 17 34 17 36 16 36 14 40 10 42 10 43 9 42 8 27 8Z';}
else if(b==='Captura'){v='0 0 64 28';p='M2 10 5 5 11 2H52L58 5 61 10V17L55 24 52 25H11L5 22 2 17Z M3 10 8 4 13 3H50L55 5 60 10V17L55 22 50 24H13L8 22 3 17Z M20 9 25 8 27 6H36L38 8H43L44 10V20L43 21H21L20 20Z M25 13 30 9H34L38 12V17L35 20H29L25 16Z M28 13 31 11 34 12 36 14 35 17 33 18H30L28 16Z';}
else if(b==='Teclado'){v='0 0 64 28';p='M2 10 5 5 11 2H52L58 5 61 10V17L55 24 52 25H11L5 22 2 17Z M3 10 8 4 13 3H50L55 5 60 10V17L55 22 50 24H13L8 22 3 17Z M16 8 17 7H47L48 8V20L47 21H17L16 20Z M18 9H46V19H18Z M20 10H23V11H20Z M25 10H28V11H25Z M31 10H34V11H31Z M36 10H39V11H36Z M41 10H44V11H41Z M20 14H23V15H20Z M25 14H28V15H25Z M31 14H34V15H31Z M36 14H39V15H36Z M41 14H44V15H41Z M25 17H39V18H25Z';}
else if(['↑','↓','←','→'].includes(b)){let rot={'↑':0,'→':90,'↓':180,'←':270}[b];p=model===3?'M30 4 39 6 44 11 60 42V49L52 58 14 59 3 50V41L17 14 24 6Z M30 7 24 8 20 14 5 43V48L13 56H50L56 51 58 44 42 13 35 7Z M29 21 22 28 21 33 25 34 28 33V46L30 48H32L34 46V33L37 34 42 31 33 21Z':'M29 3 5 26V57L8 60H55L58 56V25L34 3Z M31 4 56 25V56L52 59H11L7 56V26Z M31 24 22 40 22 42H42L36 31 32 24Z';return '<svg viewBox="'+v+'" aria-hidden="true"><path fill="currentColor" fill-rule="evenodd" transform="rotate('+rot+' 32 32)" d="'+p+'"/></svg>'}
else if(b==='D-pad'){return '<svg viewBox="0 0 100 100" aria-hidden="true"><path d="M36 3H64V36H97V64H64V97H36V64H3V36H36Z" fill="none" stroke="currentColor" stroke-width="2" stroke-linejoin="round"/><path d="M50 11 43 23H57ZM50 89 43 77H57ZM11 50 23 43V57ZM89 50 77 43V57Z" fill="currentColor"/></svg>'}
else if(/Analógico|Joystick|Cursor/.test(b)){let base=model===3?'M37 4H63V37H96V63H63V96H37V63H4V37H37Z':model===2?'M50 4A46 46 0 1 1 49.99 4Z':'M30 8Q50 0 70 8L63 23Q50 17 37 23ZM92 30Q100 50 92 70L77 63Q83 50 77 37ZM70 92Q50 100 30 92L37 77Q50 83 63 77ZM8 70Q0 50 8 30L23 37Q17 50 23 63Z';return '<svg viewBox="0 0 100 100" aria-hidden="true"><path d="'+base+'" fill="none" stroke="currentColor" stroke-width="1.5"/><g class="stick-knob"><circle cx="50" cy="50" r="27" fill="none" stroke="currentColor" stroke-width="1.8"/><circle cx="50" cy="50" r="18" fill="none" stroke="currentColor" stroke-width="1"/></g></svg>'}
else if(b==='Ocultar')return '<svg viewBox="0 0 64 28"><rect x="2" y="2" width="60" height="24" rx="12" fill="none" stroke="currentColor" stroke-width="1.2"/><path d="M19 14Q31 0 45 14Q31 28 19 14M23 5L42 23" fill="none" stroke="currentColor" stroke-width="1.5"/></svg>';
else return '<span class="ctrl-label11">'+esc(b)+'</span>';
return '<svg viewBox="'+v+'" aria-hidden="true"><path d="'+p+'" fill-rule="evenodd" fill="currentColor"/></svg>'}
const prevGame11=renderGame;
renderGame=function(){let h=prevGame11();if(hideOverlay&&!editMode)h=h.replace(/<div class="game-hint">[\s\S]*?<\/div>/,'');return h};
const prevLayout11=gameLayout;
gameLayout=function(){let a=prevLayout11().map(x=>[...x]),seen=false;a=a.filter(x=>{if(x[0]==='Menu'||x[0]==='Forja'){if(seen)return false;seen=true;x[0]='Menu'}return true});if(!seen)a.push(['Menu',50,7,'menub']);return a};
const prevStyles11=styles4;
function visualModel11(b){return Number(prefValue4(/Analógico|Joystick|Cursor/.test(b)?'Modelo de joystick':'Modelo de direcional','1','Aparência dos controles'))||1}
settingsData['Aparência dos controles'][0][1].push(C('Modelo de joystick','game',['1','2','3']),C('Modelo de direcional','game',['1','2','3']),R('Intensidade da pulsação (%)','game',7,0,15));
settingsData['Controles'][0][1].push(['Perfil universal','game','Ativar ou desativar a sobreposição','universal11'],['Restaurar mapeamento herdado','restart','','inherit11']);
settingsData['Salvamentos'][0][1].push(T('Confirmar substituição de slot','save',true),['Saves nativos','folder','Referências de arquivos por jogo','native11']);
function syncControls11(){let zone=$('#gamezone');if(!zone)return;let layout=gameLayout();zone.style.setProperty('--pulse11',1+pulseLevel109(prefs)/100);document.querySelectorAll('.ctrl[data-control]').forEach(el=>{let b=el.dataset.control,ix=layout.findIndex(x=>x[0]===b);el.dataset.index=ix;el.setAttribute('aria-label',b==='Menu'?'Forja':b);if(b==='Menu')el.title='Forja';let model=visualModel11(b);el.innerHTML=iconFor11(b,model);if(['Menu','Captura','Teclado','Ocultar'].includes(b))el.classList.add('art-oval11');if(/Analógico|Joystick|Cursor/.test(b))el.classList.add('stick11','pad');if(b==='D-pad')el.classList.add('direction11');if(b==='Menu')el.classList.add('forja11');let st=styles4()[ix]||{};el.style.setProperty('--size11',String(st.size?st.size/100:Number(prefValue4('Tamanho dos botões (%)',100,'Aparência dos controles'))/100));el.style.scale='none';if(st.opacity!=null)el.style.opacity=st.opacity/100;if(editMode)return;el.onpointerdown=e=>{if(e.button!==undefined&&e.button!==0)return;el.classList.add('pressed11');try{el.setPointerCapture(e.pointerId)}catch{};if(el.classList.contains('stick11'))moveStick11(el,e)};el.onpointermove=e=>{if(el.classList.contains('pressed11')&&el.classList.contains('stick11'))moveStick11(el,e)};let release=()=>{el.classList.remove('pressed11');let knob=el.querySelector('.stick-knob');if(knob)knob.style.transform='translate(0px,0px)'};el.onpointerup=release;el.onpointercancel=release;el.onlostpointercapture=release;});if(editMode){let bar=zone.querySelector('.editorbar');if(bar){bar.insertAdjacentHTML('afterbegin','<span class="drag11" aria-label="Arrastar barra">⠿</span>');dragPanel11(bar,bar.querySelector('.drag11'),F11.toolbar,'position',zone)}}}
function moveStick11(el,e){let r=el.getBoundingClientRect(),x=(e.clientX-r.left-r.width/2)/(r.width/2)*22,y=(e.clientY-r.top-r.height/2)/(r.height/2)*22,len=Math.hypot(x,y);if(len>22){x=x*22/len;y=y*22/len}let knob=el.querySelector('.stick-knob');if(knob)knob.style.transform='translate('+x+'px,'+y+'px)'}
function dragPanel11(el,handle,store,key,zone){if(!el||!handle)return;let pos=store[key];if(pos){el.style.left=pos.x+'px';el.style.top=pos.y+'px';el.style.right='auto';el.style.transform='none'}handle.onpointerdown=e=>{e.preventDefault();handle.setPointerCapture(e.pointerId);let r=el.getBoundingClientRect(),p=zone.getBoundingClientRect(),dx=e.clientX-r.left,dy=e.clientY-r.top;handle.onpointermove=ev=>{let x=Math.max(0,Math.min(p.width-r.width,ev.clientX-p.left-dx)),y=Math.max(0,Math.min(p.height-r.height,ev.clientY-p.top-dy));el.style.left=x+'px';el.style.top=y+'px';el.style.right='auto';el.style.transform='none';store[key]={x,y}};handle.onpointerup=handle.onpointercancel=()=>{handle.onpointermove=null;save()}}}
function controlsHidden31(){return hideOverlay||(isPC10()&&prefValue4('Sem controles ativos por padrão',true,'Controles de PC')&&!P10.showControls)}
const beforeModal11=renderModal;
renderModal=function(){if(modal?.type==='gamemenu'){document.querySelector('.shade')?.remove();let pc=isPC10(selected?.system||system4());let rows=[['play','Continuar','dismiss'],['save','Salvamento rápido','quickSave31'],['save','Salvar / carregar slot','slots'],pc?['globe','Tradução','translationPC']:null,['screen','Captura de tela','capturePC'],['eye',controlsHidden31()?'Mostrar controles':'Ocultar controles','toggleControls31'],pc?['key','Teclado','keyboardPC']:null,['flash','Velocidade','gamechoice:Velocidade'],['settings','Configurações do jogo','gameconfig'],['chip','Configurações do console','consoleGame11'],['settings','Configurações gerais','settings'],null,['restart','Reiniciar','restart11'],['close','Sair','exitgame'],null,null];let shade=document.createElement('div');shade.className='shade';shade.innerHTML=dialog('Menu do jogo','<div class="gamepopup gamepopup32">'+rows.map(row=>row?'<button data-act="'+row[2]+'">'+I(row[0])+esc(row[1])+'</button>':'<span class="game-empty32" aria-hidden="true"></span>').join('')+'</div>');document.body.appendChild(shade);return}beforeModal11()};
function slotMeta11(){return F11.slotNames[slotKey11()]??={}}
slotList=function(){let ss=slots[slotKey11()]||{},names=slotMeta11(),n=slotCount4();return '<main><div class="slotinfo">'+esc(selected?.name||'Demonstração')+'<small>Estados demonstrativos · separados dos saves nativos</small></div><div class="slotgrid4"><div class="slothead">Salvar</div><div class="slothead">Carregar</div>'+Array.from({length:n+1},(_,i)=>['Salvar','Carregar'].map(m=>'<div class="slotcell11"><button class="slot4" data-act="v4slot:'+m+'|'+i+'"><span class="slotpic">'+I('screen')+'</span><strong>'+esc(names[i]||(i===0?'Slot rápido':'Slot '+i))+'</strong><small>'+esc(ss[i]?new Date(ss[i]).toLocaleString('pt-BR'):'Vazio')+'</small></button>'+(m==='Salvar'?'<button class="slotoptions11" aria-label="Opções do slot" data-act="slotOptions11:'+i+'">'+I('more')+'</button>':'')+'</div>').join('')).join('')+'</div><div class="v4actions"><button data-act="undoSave">Desfazer salvamento</button><button data-act="undoLoad">Desfazer carregamento</button><button data-act="exportSlots11">Exportar estados</button><button data-act="native11">Saves nativos</button></div></main>'};
function slotWrite11(i){let key=slotKey11(),s=slots[key]??={};F11.slotRecovery[key]={i,time:s[i]??null,name:slotMeta11()[i]??null};performSlot4('Salvar',i);save()}
function mapValue11(b){let k=mapKey(b),v=mappings[k];if(F11.universal?.active&&Object.prototype.hasOwnProperty.call(F11.universal.values,b))return {value:F11.universal.values[b],source:'Universal'};if(v!==undefined)return {value:v,source:'Local'};let fallback=[scope4==='game'?'console:'+system4():null,'global'].filter(Boolean);for(let f of fallback){let x=mappings[f+'|'+mappingTitle+'|'+b];if(x!==undefined)return {value:x,source:f==='global'?'Geral':'Console'}}return {value:[],source:''}}
mapping=function(){return '<main class="prefs">'+scopedBar4()+group('Mapeamento',buttons().map(b=>{let {value,source}=mapValue11(b),a=Array.isArray(value)?value:value?[value]:[];return '<button class="pref" data-act="v4bind:'+esc(b)+'"><span class="map-icon11">'+iconFor11(b)+'</span><span class="info"><strong>'+esc(b==='Menu'?'Forja':b)+'</strong><small>'+esc(a.length?a.join(' / ')+(source?' · '+source:''):'Não atribuído')+'</small></span>'+I('chev')+'</button>'}).join(''))+group('Perfis',item('Perfis de controle','game','','profiles')+item('Perfil universal','game',F11.universal?.active?'Ativo':'Desativado','universal11')+item('Combos','game','','combos')+item('Restaurar mapeamento herdado','restart','','inherit11')+item('Configurar automaticamente','game','','defaultmap')+item('Limpar mapeamento','trash','','clearmap'))+'</main>'};
const oldComboForm11=comboForm4;comboForm4=function(c,i){oldComboForm11(c,i);let dlg=document.querySelector('.dialog');if(dlg){dlg.querySelector('.dialog-actions')?.insertAdjacentHTML('beforebegin',field10('comboDelay11','Intervalo entre comandos (ms)',c?.delay??80,'number'))}};
const prevCombo11=combo4;combo4=function(){let h=prevCombo11();return h.replace('</main>',note10('Combos podem usar intervalos de 0 a 1000 ms. O perfil universal aplica somente botões compatíveis.')+'</main>')};
function trPage11(){let t=data10('translations'),s=state11();return '<main class="prefs">'+group('Central de tradução',note10('Os textos e rascunhos são armazenados localmente. Não há motor de tradução offline nem aplicação em jogos no Hatchable.')+item('Tradução offline','chip','Modelos e preferências de referência','offline11')+item('Tradução por IA externa','globe',t.source.length+' textos originais','translationAI11')+item('Editar tradução','key',Object.keys(s.drafts).length+' rascunhos','translationEditor11')+item('Histórico de traduções','history',s.history.length+' revisões','translationHistory11')+item('Gerenciar tradução aplicada','settings',s.enabled?'Ativa na prévia':'Desativada','translationManage11')+item('Arquivos exportados','folder','Documents/.Forja/Dados/Traduções (referência)','outbox11'))+'</main>'}
translationPage10=trPage11;
function editorPage11(){let t=data10('translations'),s=state11(),q=search.toLowerCase();let map=new Map(t.translated.map(x=>[x.id,x.text]));let arr=t.source.filter(x=>!q||(x.text+' '+(s.drafts[x.id]??map.get(x.id)??'')).toLowerCase().includes(q));return '<main class="prefs">'+group('Editor de tradução',item(s.paused?'Retomar edição':'Pausar edição','play','','pauseDraft11')+item('Pesquisar textos','search','','searchDraft11')+item('Salvar revisão','save','Valida entradas preenchidas','commitDraft11')+item('Exportar relatório','upload',s.report.length+' ocorrências','report11')+note10(s.paused?'Edição pausada. Rascunhos preservados.':arr.length+' textos encontrados. Mostrando até 100 por página.')+arr.slice(0,100).map(x=>item(x.text,'key',s.drafts[x.id]??map.get(x.id)??'Sem tradução','editText11:'+x.id)).join(''))+'</main>'}
function tokens11(t){return (String(t).match(/\{[^{}]+\}|\[[A-Za-z_][^\]\n]*\]|%[sdif]|\$\{[^}]+\}|\\[nrt]/g)||[]).sort().join('|')}
function validateDraft11(){let t=data10('translations'),s=state11(),old=new Map(t.translated.map(x=>[x.id,x.text])),good=[],bad=[];for(let x of t.source){let v=s.drafts[x.id]??old.get(x.id);if(typeof v!=='string'||!v.trim()){bad.push({id:x.id,reason:'Sem tradução'});continue}if(tokens11(v)!==tokens11(x.text)){bad.push({id:x.id,reason:'Variáveis ou tags divergentes'});continue}good.push({id:x.id,text:v})}s.report=bad;save();return {good,bad}}
function history11(){let t=data10('translations'),s=state11();s.history.unshift({time:Date.now(),entries:safe11(t.translated)});s.history=s.history.slice(0,8)}
// ZIP de armazenamento (sem compactação), interoperável, com CRC32.
function crc11(bytes){let crc=0xffffffff;for(let b of bytes){crc^=b;for(let i=0;i<8;i++)crc=(crc>>>1)^((crc&1)?0xedb88320:0)}return (crc^0xffffffff)>>>0}
function zip11(name,content){let e=new TextEncoder(),n=e.encode(name),b=e.encode(content),crc=crc11(b),local=new Uint8Array(30+n.length+b.length),v=new DataView(local.buffer);v.setUint32(0,0x04034b50,true);v.setUint16(4,20,true);v.setUint16(6,0x800,true);v.setUint32(14,crc,true);v.setUint32(18,b.length,true);v.setUint32(22,b.length,true);v.setUint16(26,n.length,true);local.set(n,30);local.set(b,30+n.length);let cd=new Uint8Array(46+n.length),c=new DataView(cd.buffer);c.setUint32(0,0x02014b50,true);c.setUint16(4,20,true);c.setUint16(6,20,true);c.setUint16(8,0x800,true);c.setUint32(16,crc,true);c.setUint32(20,b.length,true);c.setUint32(24,b.length,true);c.setUint16(28,n.length,true);cd.set(n,46);let end=new Uint8Array(22),w=new DataView(end.buffer);w.setUint32(0,0x06054b50,true);w.setUint16(8,1,true);w.setUint16(10,1,true);w.setUint32(12,cd.length,true);w.setUint32(16,local.length,true);return new Blob([local,cd,end],{type:'application/zip'})}
async function unzip11(f){if(f.size>8*1024*1024)throw Error('ZIP acima de 8 MB');let b=new Uint8Array(await f.arrayBuffer()),d=new DataView(b.buffer),e=-1;for(let i=b.length-22;i>=Math.max(0,b.length-65557);i--)if(d.getUint32(i,true)===0x06054b50){e=i;break}if(e<0)throw Error('ZIP inválido');let p=d.getUint32(e+16,true),count=d.getUint16(e+10,true);for(let i=0;i<count&&p+46<=b.length;i++){if(d.getUint32(p,true)!==0x02014b50)break;let flags=d.getUint16(p+8,true),method=d.getUint16(p+10,true),crc=d.getUint32(p+16,true),len=d.getUint32(p+20,true),raw=d.getUint32(p+24,true),n=d.getUint16(p+28,true),x=d.getUint16(p+30,true),c=d.getUint16(p+32,true),off=d.getUint32(p+42,true),name=new TextDecoder().decode(b.slice(p+46,p+46+n));p+=46+n+x+c;if(!/\.json$/i.test(name))continue;if(flags&1||raw>2*1024*1024||off+30>b.length||d.getUint32(off,true)!==0x04034b50)throw Error('ZIP criptografado ou inválido');let start=off+30+d.getUint16(off+26,true)+d.getUint16(off+28,true);if(start+len>b.length)throw Error('Arquivo ZIP truncado');let part=b.slice(start,start+len);if(method===8&&typeof DecompressionStream!=='undefined'){part=new Uint8Array(await new Response(new Blob([part]).stream().pipeThrough(new DecompressionStream('deflate-raw'))).arrayBuffer())}else if(method!==0)throw Error('Compactação não suportada neste navegador');if(part.length!==raw||crc11(part)!==crc)throw Error('Falha na verificação CRC');return JSON.parse(new TextDecoder().decode(part))}throw Error('JSON não encontrado no ZIP')}
function download11(blob,name){let u=URL.createObjectURL(blob),a=document.createElement('a');a.href=u;a.download=name;a.click();setTimeout(()=>URL.revokeObjectURL(u),1000)}
function exportTr11(mode,destination){let t=data10('translations'),entries=mode==='translated'?t.translated:t.source;if(!entries.length){toast('Nenhum texto disponível');return}let name=mode==='translated'?'forja-traducao':'forja-traduzir',json=JSON.stringify({language:'pt-BR',entries},null,2);if(destination==='local'){let s=state11();s.outbox.unshift({name:name+'.zip',time:Date.now(),json});s.outbox=s.outbox.slice(0,5);save();toast('Salvo nos arquivos virtuais do Forja');return}let blob=zip11(name+'.json',json);if(destination==='folder'&&window.showSaveFilePicker){window.showSaveFilePicker({suggestedName:name+'.zip',types:[{description:'ZIP',accept:{'application/zip':['.zip']}}]}).then(async h=>{let w=await h.createWritable();await w.write(blob);await w.close();toast('Arquivo salvo')}).catch(e=>{if(e.name!=='AbortError')download11(blob,name+'.zip')})}else download11(blob,name+'.zip')}
const beforeRender11=render;render=function(){if(page==='translationEditor11'){app.__renderHtml116=null;app.innerHTML=top()+editorPage11();renderModal()}else beforeRender11();syncControls11();persist11()};
const oldTitle11=title;title=function(){return page==='translationEditor11'?'Editor de tradução':page==='slots'?'Salvar / Carregar':oldTitle11()};
const beforeTop11=top;top=function(){let h=beforeTop11();if(page==='translationEditor11'&&!searching)h=h.replace('data-act="more"', 'data-act="more"');return h};
const beforeAct11=act;
act=function(a){let [cmd,...parts]=a.split(':'),v=parts.join(':');switch(cmd){
case'gamemenu':show('gamemenu');return;
case'restart11':dlg10('Reiniciar jogo',note10('Reiniciar a sessão demonstrativa?'),'<button data-act="dismiss">Cancelar</button><button data-act="restartYes11">Reiniciar</button>');return;
case'restartYes11':hideOverlay=false;modal=null;render();return;
case'hide11':hideOverlay=true;modal=null;render();return;
case'toggleControls31':{let showControls=controlsHidden31();hideOverlay=!showControls;if(isPC10()&&showControls)P10.showControls=true;modal=null;render();return;}
case'quickSave31':modal=null;slotWrite11(0);return;
case'consoleGame11':chosenConsole4=selected?.system||system4();scope4='console';go('Configurações do núcleo');return;
case'v4slot':{let [m,i]=v.split('|');i=Number(i);if(m==='Salvar'){if(slots[slotKey11()]?.[i]&&prefValue4('Confirmar substituição de slot',true,'Salvamentos')){dlg10('Substituir salvamento?',note10('O estado anterior será preservado para recuperação.'),'<button data-act="dismiss">Cancelar</button><button data-act="slotOverwrite11:'+i+'">Substituir</button>')}else slotWrite11(i)}else performSlot4(m,i);return}
case'slotOverwrite11':modal=null;slotWrite11(Number(v));return;
case'slotOptions11':{let i=Number(v);dlg10('Opções do slot',item('Renomear','key','','slotRename11:'+i)+item('Excluir','trash','','slotDelete11:'+i)+item('Verificar integridade','info','','slotCheck11:'+i));return}
case'slotRename11':dlg10('Renomear slot',field10('slotName11','Nome',slotMeta11()[v]||(+v===0?'Slot rápido':'Slot '+v)),'<button data-act="dismiss">Cancelar</button><button data-act="slotRenameSave11:'+v+'">Salvar</button>');return;
case'slotRenameSave11':{let name=$('#slotName11').value.trim();if(name){slotMeta11()[v]=name.slice(0,80);save();modal=null;render()}return}
case'slotDelete11':dlg10('Excluir slot?',note10('O estado ficará disponível na recuperação da última operação.'),'<button data-act="dismiss">Cancelar</button><button data-act="slotDeleteYes11:'+v+'">Excluir</button>');return;
case'slotDeleteYes11':{let k=slotKey11(),ss=slots[k]??={};F11.slotRecovery[k]={i:Number(v),time:ss[v]??null,name:slotMeta11()[v]??null};delete ss[v];delete slotMeta11()[v];save();modal=null;render();return}
case'undoSave':{let k=slotKey11(),b=F11.slotRecovery[k];if(!b){beforeAct11(a);return}let ss=slots[k]??={};if(b.time==null)delete ss[b.i];else ss[b.i]=b.time;if(b.name==null)delete slotMeta11()[b.i];else slotMeta11()[b.i]=b.name;delete F11.slotRecovery[k];delete V4.backups[k];save();toast('Estado anterior recuperado');render();return}
case'slotCheck11':{let val=slots[slotKey11()]?.[v];dlg10('Integridade do slot',note10(val===undefined?'Slot vazio':Number.isFinite(val)&&val>0?'Metadados válidos. Nenhum estado nativo ou checksum de memória neste protótipo.':'Metadados inválidos'));return}
case'exportSlots11':dl10('forja-estados.json',{game:slotKey11(),states:slots[slotKey11()]||{},names:slotMeta11(),demonstration:true});return;
case'native11':dlg10('Saves nativos',item('Registrar arquivos de save','folder','Não altera os arquivos','nativePick11')+(F11.nativeRefs[slotKey11()]||[]).map(x=>note10(x.name+' · '+x.size+' bytes')).join(''));return;
case'nativePick11':$('#nativeFile11').click();return;
case'universal11':dlg10('Perfil universal',note10(F11.universal?.active?'Ativo: sobrepõe apenas os comandos compatíveis.':'Desativado: prevalecem as configurações locais.')+item('Criar a partir do mapeamento atual','game','','universalSave11')+(F11.universal?item(F11.universal.active?'Desativar':'Ativar','check','','universalToggle11'):'') );return;
case'universalSave11':{let values={};for(let b of buttons()){let m=mapValue11(b).value;if(Array.isArray(m)?m.length:m)values[b]=safe11(m)}F11.universal={active:true,values};save();modal=null;render();toast('Perfil universal ativado');return}
case'universalToggle11':F11.universal.active=!F11.universal.active;save();modal=null;render();return;
case'inherit11':{let k=scopeKey4()+'|';for(let x of Object.keys(mappings))if(x.startsWith(k))delete mappings[x];delete V4.configs['layout:'+scopeKey4()+'|'+system4()];delete V4.controlStyles[scopeKey4()+'|'+system4()];save();modal=null;render();toast('Preferências herdadas restauradas');return}
case'comboSave':{let delay=Math.max(0,Math.min(1000,Number($('#comboDelay11')?.value??80))),k=scopeKey4(),before=(V4.combos[k]||[]).length;beforeAct11(a);let list=V4.combos[k]||[],ix=Number(v)<0?before:Number(v);if(list[ix]){list[ix].delay=delay;save()}return}
case'editoradd':dlg10('Adicionar botão','<label class="v4input">Modelo'+select10('newControl11',[...new Set([...buttons(),'D-pad','Analógico 1','Analógico 2','Teclado','Captura','Ocultar','Start','Select'].filter(b=>b!=='Menu'&&b!=='Forja'))],'A')+'</label>', '<button data-act="dismiss">Cancelar</button><button data-act="addControl11">Adicionar</button>');return;
case'addControl11':{let b=$('#newControl11').value,arr=currentLayout4();if(arr.some(x=>x[0]===b)){toast('Botão já presente');return}arr.push([b,50,50,/Analógico|Cursor|D-pad/.test(b)?'pad':['Teclado','Captura','Ocultar','Start','Select'].includes(b)?'menub':'']);save();modal=null;render();return}
case'v4removeButton':{let i=Number($('#editWhich').value),arr=currentLayout4();if(['Menu','Forja'].includes(arr[i]?.[0])){toast('O botão Forja é permanente');return}break}
case'translationPC':go('translationPC');return;
case'translationAI11':{let t=data10('translations');dlg10('Tradução por IA externa',item('Selecionar textos originais','folder','TXT, JSON, RPY','textSourcePC')+item('Exportar textos em ZIP','upload',t.source.length+' entradas','exportChoice11:source')+item('Copiar comando','key','','translationPrompt')+item('Importar tradução ZIP ou JSON','download','','translationZipPick11')+item('Exportar revisão em ZIP','save','','exportChoice11:translated'));return}
case'exportChoice11':dlg10('Destino da tradução',item('Salvar no Forja','save','Armazenamento virtual','exportTr11:'+v+'|local')+item('Escolher pasta','folder','Se disponível no navegador','exportTr11:'+v+'|folder')+item('Baixar ZIP','download','','exportTr11:'+v+'|download'));return;
case'exportTr11':{let [m,d]=v.split('|');exportTr11(m,d);return}
case'outbox11':dlg10('Arquivos exportados',state11().outbox.map((x,i)=>item(x.name,'folder',new Date(x.time).toLocaleString('pt-BR'),'outboxDownload11:'+i)).join('')||note10('Nenhum pacote salvo'));return;
case'outboxDownload11':{let x=state11().outbox[Number(v)];download11(zip11(x.name.replace(/\.zip$/,'.json'),x.json),x.name);return}
case'translationZipPick11':$('#translationFile11').click();return;
case'translationEditor11':go('translationEditor11');return;
case'pauseDraft11':state11().paused=!state11().paused;save();render();return;
case'searchDraft11':dlg10('Pesquisar textos',field10('draftSearch11','Original ou tradução',search),'<button data-act="dismiss">Cancelar</button><button data-act="draftSearchSave11">Pesquisar</button>');return;
case'draftSearchSave11':search=$('#draftSearch11').value;modal=null;render();return;
case'editText11':{let t=data10('translations'),s=state11(),x=t.source.find(e=>e.id===v);if(!x)return;if(s.paused){toast('Retome a edição primeiro');return}dlg10('Editar texto',note10(x.text)+'<textarea class="field" id="draftText11" rows="6">'+esc(s.drafts[v]??t.translated.find(e=>e.id===v)?.text??'')+'</textarea>','<button data-act="dismiss">Cancelar</button><button data-act="draftSave11:'+esc(v)+'">Salvar rascunho</button>');return}
case'draftSave11':state11().drafts[v]=$('#draftText11').value;save();modal=null;render();return;
case'commitDraft11':{let {good,bad}=validateDraft11();dlg10('Revisar tradução',note10(good.length+' entradas válidas · '+bad.length+' pendentes/rejeitadas'),'<button data-act="dismiss">Cancelar</button><button data-act="commitDraftYes11">Salvar revisão</button>');return}
case'commitDraftYes11':{let {good}=validateDraft11();history11();data10('translations').translated=good;state11().drafts={};save();modal=null;render();return}
case'report11':dl10('forja-relatorio.json',state11().report);return;
case'translationHistory11':dlg10('Histórico de traduções',state11().history.map((x,i)=>item(new Date(x.time).toLocaleString('pt-BR'),'history',x.entries.length+' textos','restoreTr11:'+i)).join('')||note10('Nenhuma revisão anterior'));return;
case'restoreTr11':{let h=state11().history[Number(v)];if(h){let e=safe11(h.entries);history11();data10('translations').translated=e;save();modal=null;render();toast('Revisão restaurada')}return}
case'translationManage11':dlg10('Gerenciar tradução',item(state11().enabled?'Desativar tradução':'Ativar tradução','check','Somente prévia local','enableTr11')+item('Restaurar idioma original','restart','','translationClear')+item('Histórico','history','','translationHistory11'));return;
case'enableTr11':state11().enabled=!state11().enabled;save();modal=null;render();return;
case'translationClearYes':history11();state11().enabled=false;break;
case'offline11':dlg10('Tradução offline',note10('Nenhum motor de inferência instalado. O catálogo abaixo apenas registra modelos para a futura versão Android.')+item('Registrar modelo de idioma','add','','modelNew11')+F11.models.map((m,i)=>item(m,'chip','Referência','modelRemove11:'+i)).join(''));return;
case'modelNew11':dlg10('Modelo de idioma',field10('modelName11','Idioma ou modelo','Inglês → Português'),'<button data-act="dismiss">Cancelar</button><button data-act="modelSave11">Registrar</button>');return;
case'modelSave11':{let n=$('#modelName11').value.trim();if(n&&!F11.models.includes(n))F11.models.push(n);save();act('offline11');return}
case'modelRemove11':F11.models.splice(Number(v),1);save();act('offline11');return;
}beforeAct11(a)};
$('#nativeFile11').onchange=e=>{let arr=F11.nativeRefs[slotKey11()]??=[];for(let f of e.target.files)arr.push({name:f.name,size:f.size});save();e.target.value='';act('native11')};
$('#translationFile11').onchange=async e=>{let f=e.target.files[0];e.target.value='';if(!f)return;try{let obj=/\.zip$/i.test(f.name)?await unzip11(f):JSON.parse(await read10(f,2*1024*1024)),list=Array.isArray(obj)?obj:obj.entries,t=data10('translations'),s=state11(),orig=new Map(t.source.map(x=>[x.id,x.text])),seen=new Set(),bad=[],good=[];if(!Array.isArray(list)||!orig.size)throw Error('Importe os originais primeiro');for(let x of list){let id=String(x?.id),txt=x?.text;if(!orig.has(id)||seen.has(id)||typeof txt!=='string'||!txt.trim()||tokens11(txt)!==tokens11(orig.get(id))){bad.push({id,reason:'ID, texto ou variáveis inválidos'});continue}seen.add(id);good.push({id,text:txt})}for(let id of orig.keys())if(!seen.has(id))bad.push({id,reason:'Entrada ausente ou rejeitada'});s.report=bad;for(let x of good)s.drafts[x.id]=x.text;save();dlg10('Importação para revisão',note10(good.length+' válidas · '+bad.length+' ocorrências. Os textos foram salvos como rascunhos.'),'<button data-act="dismiss">Fechar</button><button data-act="translationEditor11">Revisar</button>')}catch(err){toast(err.message||'Arquivo inválido')}};
document.addEventListener('visibilitychange',()=>{if(document.hidden)document.querySelectorAll('.pressed11').forEach(e=>e.classList.remove('pressed11'))});


// V12 — biblioteca vetorial compartilhada e revisão das famílias.
const COLOR12={Branco:'#ffffff',Dourado:'#d4af37',Grafite:'#666b70'};
const CONTROL_COLORS12=['Branco','Dourado'];
function validControlColor12(value){return CONTROL_COLORS12.includes(value)?value:'Branco'}
const oldIcon12=iconFor11;
const dirs12=['↑','↓','←','→'];
const functions12=['Menu','Captura','Teclado','Ocultar','Mostrar / ocultar controles','Avançar','Retroceder','Leitura automática','Pausa','Continuar','Reiniciar','Sair','Configurações','Salvar estado','Carregar estado','Slot seguinte','Slot anterior','Velocidade alternativa','Pausa','Captura de tela','Rebobinar','Turbo','Volume +','Volume −','Tela cheia','Bloquear','Desbloquear','Alternar telas','Alternar disposição','Microfone','Tradução','Histórico','Mouse virtual','Clique esquerdo','Clique direito','Clique central','Atender','Encerrar','Seleção esquerda','Seleção direita','Enter','Escape','Space','Shift','Ctrl','Alt','Tab','Backspace','Start','Select','Home','Mode','Option','Option 1','Option 2','Reset','Analog','Fire','Fire 1','Fire 2','Dificuldade A','Dificuldade B','Cor','Preto e branco'];
const layouts12={
nes:[['A','B','Start','Select'],1,0],snes:[['A','B','X','Y','L','R','Start','Select'],1,0],
n64:[['A','B','Z','L','R','Start','C↑','C→','C↓','C←'],1,1],
gc:[['A','B','X','Y','Z','L','R','Start'],1,2],
gb:[['A','B','Start','Select'],1,0],gbc:[['A','B','Start','Select'],1,0],gba:[['A','B','L','R','Start','Select'],1,0],
nds:[['A','B','X','Y','L','R','Start','Select','Touch','Microfone','Alternar telas','Alternar disposição'],1,0],
'3ds':[['A','B','X','Y','L','R','ZL','ZR','Start','Select','Home','Touch','Microfone','Alternar telas','Alternar disposição'],1,2],
ps1:[['□','○','△','×','L1','L2','L3','R1','R2','R3','Start','Select','Analog'],1,2],
ps2:[['□','○','△','×','L1','L2','L3','R1','R2','R3','Start','Select'],1,2],
psp:[['□','○','△','×','L','R','Start','Select','Home'],1,1],
sg1000:[['1','2','Pausa'],1,0],intv:[['A','B','Teclado'],1,0],pcecd:[['I','II','Run','Select'],1,0],
ms:[['1','2','Pausa'],1,0],gg:[['1','2','Start'],1,0],
md:[['A','B','C','X','Y','Z','Start','Mode'],1,0],saturn:[['A','B','C','X','Y','Z','L','R','Start'],1,1],
'32x':[['A','B','C','X','Y','Z','Start','Mode'],1,0],cd:[['A','B','C','X','Y','Z','Start','Mode'],1,0],
'2600':[['Fire','Select','Reset','Dificuldade A','Dificuldade B','Cor','Preto e branco'],1,1],
'7800':[['Fire 1','Fire 2','Select','Reset','Pausa','Dificuldade A','Dificuldade B'],1,0],
atari:[['Fire','Start','Select','Option','Reset'],1,1],lynx:[['A','B','Option 1','Option 2','Pausa'],1,0],
j2me:[['0','1','2','3','4','5','6','7','8','9','*','#','Atender','Encerrar','OK','Seleção esquerda','Seleção direita'],1,0]
};
const pcKeys12=[...Array.from('ABCDEFGHIJKLMNOPQRSTUVWXYZÇ'),'0','1','2','3','4','5','6','7','8','9',...Array.from({length:12},(_,i)=>'F'+(i+1)),'AltGr','Ctrl direito','Shift direito','Caps Lock','Num Lock','Scroll Lock','Insert','Delete','Page Up','Page Down','End','Print Screen','Pause Break','Super','Menu contexto','Numpad 0','Numpad 1','Numpad 2','Numpad 3','Numpad 4','Numpad 5','Numpad 6','Numpad 7','Numpad 8','Numpad 9','Numpad +','Numpad −','Numpad ×','Numpad ÷','Numpad .','Numpad Enter',...Array.from('.,;:?!@#$%^&*()-_+=[]{}\\/|\'"\`~´<>¨ºª')];
function family12(b,sys=system4()){if(b==='D-pad'||b==='D-pad 2')return 'direction';if(/Analógico|Joystick|Cursor|C-Stick/.test(b))return 'stick';if(dirs12.includes(b))return 'arrow';if(/^C[↑↓←→]$/.test(b))return 'cbutton';if(['Menu','Forja'].includes(b))return 'forja';if(['L','R','L1','L2','L3','R1','R2','R3','ZL','ZR','SL','SR','LB','RB','LT','RT','LS','RS'].includes(b)&&!isPC10(sys))return 'shoulder';if(b==='OK'||b==='Z'&&!isPC10(sys))return 'square';if(sys==='j2me'&&/^[0-9*#]$/.test(b))return 't9';if(/^[0-9*#]$/.test(b)||/^Numpad /.test(b)||isPC10(sys)&&pcKeys12.includes(b))return 'square';if(['△','○','×','□','A','B','X','Y'].includes(b))return 'round';if(/^Personalizável \d+$/.test(b))return 'round';if(/^Contorno /.test(b))return 'empty';return 'oval'}
function arrow12(rot,model){let outlines=['M32 4 60 28V56Q60 60 56 60H8Q4 60 4 56V28Z','M32 4 59 28V55Q59 59 55 59H9Q5 59 5 55V28Z','M32 5Q37 5 41 13L59 48Q63 58 53 59H11Q1 58 5 48L23 13Q27 5 32 5Z','M4 4H60V60H4Z','M32 3A29 29 0 1 1 31.99 3Z'];let arrow=model===3?'M32 18 20 32H28V45H36V32H44Z':'M32 19 20 41H44Z';return '<g transform="rotate('+rot+' 32 32)"><path d="'+outlines[model-1]+'" fill="none" stroke="currentColor" stroke-width="2.1" stroke-linejoin="round"/><path d="'+arrow+'" fill="currentColor"/></g>'}
function stick12(m){let base=['M30 8Q50 0 70 8L63 23Q50 17 37 23ZM92 30Q100 50 92 70L77 63Q83 50 77 37ZM70 92Q50 100 30 92L37 77Q50 83 63 77ZM8 70Q0 50 8 30L23 37Q17 50 23 63Z','M50 4A46 46 0 1 1 49.99 4Z M50 7V13M50 87V93M7 50H13M87 50H93','M36 4H64Q70 4 70 10V30H90Q96 30 96 36V64Q96 70 90 70H70V90Q70 96 64 96H36Q30 96 30 90V70H10Q4 70 4 64V36Q4 30 10 30H30V10Q30 4 36 4Z','M31 4H69L96 31V69L69 96H31L4 69V31Z',''];if(m===5){for(let i=0;i<8;i++){let a=(i*45-90)*Math.PI/180,b=(i*45-90+32)*Math.PI/180;let p=(r,t)=>[50+r*Math.cos(t),50+r*Math.sin(t)].map(v=>v.toFixed(2)).join(' ');base[4]+='M'+p(46,a)+' A46 46 0 0 1 '+p(46,b)+' L'+p(36,b)+' A36 36 0 0 0 '+p(36,a)+'Z '}}let knob='<circle cx="50" cy="50" r="24" fill="none" stroke="currentColor" stroke-width="2.4"/>';if(m===1||m===5)knob+='<circle cx="50" cy="50" r="17" fill="none" stroke="currentColor" stroke-width="1.5"/>';if(m===2)knob+='<circle cx="50" cy="50" r="2.2" fill="currentColor"/>';if(m===3)knob+='<circle cx="50" cy="50" r="17" fill="none" stroke="currentColor" stroke-width="1.5" stroke-dasharray="20 7"/>';return '<svg viewBox="0 0 100 100" aria-hidden="true"><path d="'+base[m-1]+'" fill="none" stroke="currentColor" stroke-width="1.5" stroke-linejoin="round"/><g class="stick-knob">'+knob+'</g></svg>'}
function label12(b){let s={'Escape':'ESC','Space':'SPACE','Leitura automática':'AUTO','Dificuldade A':'DIF A','Dificuldade B':'DIF B','Preto e branco':'P/B','Seleção esquerda':'SEL E','Seleção direita':'SEL D','Alternar disposição':'TELAS','Velocidade alternativa':'VEL','Ocultar controles':'OCULTAR','Captura de tela':'CAPTURA','Carregar estado':'LOAD','Salvar estado':'SAVE','Menu do jogo':'FORJA','Slot seguinte':'SLOT +','Slot anterior':'SLOT −'}[b]||b;if(/^Personalizável /.test(s))s=s.split(' ').pop();return s}
function commandPath12(b){let k={'Captura':'M21 10H26L28 7H36L38 10H43V22H21Z M37 16A5 5 0 1 1 27 16A5 5 0 1 1 37 16','Captura de tela':'M21 10H26L28 7H36L38 10H43V22H21Z M37 16A5 5 0 1 1 27 16A5 5 0 1 1 37 16','Teclado':'M15 7H49V21H15Z M19 11H22M25 11H28M31 11H34M37 11H40M43 11H46M19 15H22M25 15H28M31 15H34M37 15H40M43 15H46M23 18H41','Ocultar':'M18 14Q32 0 46 14Q32 28 18 14M21 5L43 23','Mostrar':'M18 14Q32 0 46 14Q32 28 18 14M36 14A4 4 0 1 1 28 14A4 4 0 1 1 36 14','Avançar':'M20 6L30 14 20 22M33 6L43 14 33 22','Retroceder':'M30 6L20 14 30 22M43 6L33 14 43 22','Rebobinar':'M30 6L20 14 30 22M43 6L33 14 43 22','Pausa':'M27 6V22M37 6V22','Continuar':'M26 6L41 14 26 22Z','Sair':'M24 6H34M24 6V22H34M32 14H45M39 8L45 14 39 20','Tradução':'M18 7H34M26 4V7M20 10Q24 17 32 20M32 8Q29 17 19 21M36 22L43 7 50 22M39 17H47','Volume +':'M16 12H22L29 6V22L22 16H16ZM39 7V21M32 14H46','Volume −':'M16 12H22L29 6V22L22 16H16ZM32 14H46','Microfone':'M28 8A4 4 0 1 1 36 8V14A4 4 0 1 1 28 14ZM24 13V14A8 8 0 0 0 40 14V13M32 22V25M27 25H37','Salvar estado':'M23 5H39L43 9V23H21V5Z M26 5V12H37V5M26 23V16H38V23','Carregar estado':'M18 8H28L31 11H46L42 23H18Z','Leitura automática':'M20 11H42L37 6M44 17H22L27 22','Tela cheia':'M20 12V5H28M36 5H44V12M44 16V23H36M28 23H20V16','Reiniciar':'M23 9A10 10 0 1 1 23 19M23 9V3M23 9H29','Histórico':'M23 9A10 10 0 1 1 23 19M23 9V3M23 9H29M32 8V14L37 17','Mouse virtual':'M24 12A8 8 0 0 1 40 12V18A8 8 0 0 1 24 18ZM32 5V14M24 14H40','Clique esquerdo':'M24 12A8 8 0 0 1 40 12V18A8 8 0 0 1 24 18ZM32 5V14M24 14H40M28 8V12','Clique direito':'M24 12A8 8 0 0 1 40 12V18A8 8 0 0 1 24 18ZM32 5V14M24 14H40M36 8V12','Clique central':'M24 12A8 8 0 0 1 40 12V18A8 8 0 0 1 24 18ZM32 5V14M24 14H40M32 8V12'};return k[b]||''}
function hollow12(shape){let p={'Circular':'M32 3A29 29 0 1 1 31.99 3Z','Quadrado':'M4 4H60V60H4Z','Retangular':'M3 14H61V50H3Z','Oval horizontal':'M17 14H47A18 18 0 0 1 47 50H17A18 18 0 0 1 17 14Z','Oval vertical':'M14 17A18 18 0 0 1 50 17V47A18 18 0 0 1 14 47Z','Triangular':'M32 4 61 59H3Z','Pentagonal':'M32 3 61 25 50 60H14L3 25Z','Hexagonal':'M17 4H47L62 32 47 60H17L2 32Z','Octogonal':'M20 3H44L61 20V44L44 61H20L3 44V20Z'}[shape]||'M32 3A29 29 0 1 1 31.99 3Z';return '<svg viewBox="0 0 64 64"><path d="'+p+'" fill="none" stroke="currentColor" stroke-width="2"/></svg>'}
iconFor11=function(b,model){model=Math.max(1,Math.min(5,Number(model??visualModel11(b))||1));let f=family12(b),stroke='stroke="currentColor" fill="none" stroke-width="2.1" stroke-linecap="round" stroke-linejoin="round"';if(f==='forja')return oldIcon12('Menu');if(f==='stick')return stick12(model);if(f==='direction'){let a=[[0,34,0],[90,68,34],[180,34,68],[270,0,34]];return '<svg viewBox="0 0 102 102">'+a.map(([r,x,y])=>'<g transform="translate('+x+' '+y+') scale(.53)">'+arrow12(r,model)+'</g>').join('')+'</svg>'}if(f==='arrow')return '<svg viewBox="0 0 64 64">'+arrow12({'↑':0,'→':90,'↓':180,'←':270}[b],model)+'</svg>';if(f==='empty')return hollow12(b.slice(9));if(f==='cbutton'){let r={'C↑':0,'C→':90,'C↓':180,'C←':270}[b];return '<svg viewBox="0 0 64 64"><circle cx="32" cy="32" r="29" '+stroke+'/><path d="M32 17 20 39H44Z" fill="currentColor" transform="rotate('+r+' 32 32)"/></svg>'}
let square=f==='square',oval=['oval','shoulder','t9'].includes(f),v=oval?'0 0 64 28':'0 0 64 64',outline=oval?'<rect x="2" y="2" width="60" height="24" rx="12" '+stroke+'/>':square?'<rect x="3" y="3" width="58" height="58" rx="1.2" '+stroke+'/>':'<circle cx="32" cy="32" r="29" '+stroke+'/>';let symbol={'△':'M32 16 46 43H18Z','○':'M32 16A16 16 0 1 1 31.99 16Z','×':'M20 20L44 44M44 20L20 44','□':'M18 18H46V46H18Z'}[b];if(symbol)return '<svg viewBox="'+v+'">'+outline+'<path d="'+symbol+'" '+stroke+'/></svg>';let p=commandPath12(b);if(p&&oval)return '<svg viewBox="'+v+'">'+outline+'<path d="'+p+'" '+stroke+' stroke-width="1.7"/></svg>';
let s=label12(b),sub=f==='t9'?({'0':'+','2':'ABC','3':'DEF','4':'GHI','5':'JKL','6':'MNO','7':'PQRS','8':'TUV','9':'WXYZ'}[b]||''):'',font=oval?Math.min(14,50/Math.max(1,s.length)*1.55):Math.min(29,50/Math.max(1,s.length)*1.6),y=oval?(sub?13:15):33;
return '<svg viewBox="'+v+'">'+outline+'<text x="32" y="'+y+'" text-anchor="middle" dominant-baseline="central" fill="currentColor" font-family="Arial,sans-serif" font-weight="600" font-size="'+font+'">'+esc(s)+'</text>'+(sub?'<text x="32" y="21" text-anchor="middle" fill="currentColor" font-family="Arial,sans-serif" font-size="5.5">'+sub+'</text>':'')+'</svg>'};
const priorButtons12=buttons;
buttons=function(){if(mapMode4==='functions')return priorButtons12();let s=system4(),l=layouts12[s];if(l)return [...dirs12,...l[0],...Array.from({length:l[2]},(_,i)=>'Analógico '+(i+1))];if(isPC10(s))return [...new Set([...priorButtons12(),...pcKeys12])];return priorButtons12()};
const priorLayout12=gameLayout;
gameLayout=function(){let s=system4(),l=layouts12[s],k='layout:'+scopeKey4()+'|'+s,custom=V4.configs[k]||(scope4==='game'?V4.configs['layout:console:'+s+'|'+s]:null)||V4.configs['layout:global|'+s]||layouts[s];if(!l||custom)return priorLayout12();let a=[['Menu',50,7,'menub'],['Captura',35,7,'menub'],['D-pad',17,l[2]?70:77,'pad']];if(l[2])a.push(['Analógico 1',17,39,'pad']);if(l[2]>1)a.push(['Analógico 2',57,74,'pad']);let sysButtons=l[0],face=[],should=[],misc=[];for(let b of sysButtons){let f=family12(b,s);if(f==='shoulder'||b==='Z'&&s==='n64')should.push(b);else if(['round','square','cbutton','t9'].includes(f))face.push(b);else misc.push(b)}should.forEach((b,i)=>{let right=/^R/.test(b),n=should.slice(0,i).filter(x=>/^R/.test(x)===right).length;a.push([b,right?88:12,11+n*11,'shoulder'])});let cols=face.length>8?3:face.length>4?3:2;face.forEach((b,i)=>a.push([b,cols===3?65+(i%3)*13:76+(i%2)*13,Math.min(90,Math.max(32,89-Math.ceil(face.length/cols)*12)+Math.floor(i/cols)*12),'']));misc.forEach((b,i)=>a.push([b,38+(i%3)*13,92-Math.floor(i/3)*12,'menub']));return a};
const appRows12=settingsData['Aparência dos controles'][0][1];
appRows12.find(x=>x[0]==='Estilo de botões')[4]=['Branco','Dourado','Grafite'];
appRows12.find(x=>x[0]==='Modelo de joystick')[4]=['1','2','3','4','5'];
appRows12.find(x=>x[0]==='Modelo de direcional')[4]=['1','2','3','4','5'];
appRows12.unshift(['Catálogo de botões','game','Prévia das formas e cores','catalog12']);
function artColor12(){return COLOR12[validControlColor12(prefValue4('Estilo de botões','Branco','Aparência dos controles'))]}
const beforeSync12=syncControls11;
syncControls11=function(){beforeSync12();let z=$('#gamezone');if(!z)return;let color=artColor12();z.style.setProperty('--art12',color);document.querySelectorAll('.ctrl[data-control]').forEach(el=>{let b=el.dataset.control;el.dataset.family12=family12(b);el.style.color=color;el.style.background='transparent';el.style.border='none';el.innerHTML=iconFor11(b);if(el.dataset.family12==='stick')el.classList.add('stick11');if(el.dataset.family12==='direction'||el.dataset.family12==='stick')el.classList.add('pad');el.style.setProperty('--width12',(['oval','shoulder','forja','t9'].includes(el.dataset.family12)?(el.dataset.family12==='forja'?88:74):el.dataset.family12==='stick'||el.dataset.family12==='direction'?100:54)+'px');el.style.setProperty('--height12',(['oval','shoulder','forja','t9'].includes(el.dataset.family12)?(el.dataset.family12==='forja'?38:32):el.dataset.family12==='stick'||el.dataset.family12==='direction'?100:54)+'px')})};
function catalogGroups12(){return [['Ação / PlayStation',['A','B','X','Y','□','○','△','×','C↑','C→','C↓','C←']],['Gatilhos e ombros',['L','R','L1','L2','L3','R1','R2','R3','ZL','ZR']],['Quadrados e numéricos',['OK','Z',...'0123456789','*','#']],['Funções do Forja',[...new Set(functions12)]],['Direcionais',['↑','↓','←','→','D-pad']],['Analógicos',['Analógico 1','Analógico 2','Cursor']],['Personalizáveis',Array.from({length:12},(_,i)=>'Personalizável '+(i+1))],['Contornos vazios',['Circular','Quadrado','Retangular','Oval horizontal','Oval vertical','Triangular','Pentagonal','Hexagonal','Octogonal'].map(s=>'Contorno '+s)],...(isPC10()? [['Teclado PC',pcKeys12]]:[]) ] }
let filter12='',catalogColor12='',catalogModel12=0;
function preview12(b,m){return '<span class="preview-art12 '+family12(b)+'">'+iconFor11(b,m)+'</span>'}
function catalogPage12(){let color=validControlColor12(catalogColor12||prefValue4('Estilo de botões','Branco','Aparência dos controles'));return '<main class="prefs catalog12" style="--preview12:'+COLOR12[color]+'">'+group('Aparência','<div class="palette12">'+CONTROL_COLORS12.map(c=>'<button data-act="previewColor12:'+c+'" class="'+(c===color?'selected12':'')+'"><span style="color:'+COLOR12[c]+'">◯</span>'+c+'</button>').join('')+'</div><div class="model12">'+Array.from({length:5},(_,i)=>'<button data-act="previewModel12:'+(i+1)+'" class="'+(catalogModel12===i+1?'selected12':'')+'">Modelo '+(i+1)+'</button>').join('')+'</div>'+item('Usar cor selecionada','check','','applyColor12:'+color)+item('Pesquisar botão','search',filter12||'Todos os tipos','catalogSearch12'))+catalogGroups12().map(([g,bs])=>{let filtered=bs.filter(b=>b.toLowerCase().includes(filter12.toLowerCase()));return filtered.length?group(g,'<div class="catalog-grid12">'+filtered.map(b=>'<div class="catalog-item12">'+preview12(b,catalogModel12||undefined)+'<small>'+esc(b==='Menu'?'Forja':b)+'</small></div>').join('')+'</div>'):''}).join('')+note10('Desenhos vetoriais revisados, baseados nas famílias do pacote Forja. As áreas vazias permanecem transparentes em todas as cores.')+'</main>'}
let editorPicker12=false;
function picker12(){let allowed=[...new Set([...buttons(),...functions12.filter(b=>!['Menu','Forja'].includes(b)),'D-pad','Analógico 1','Analógico 2',...Array.from({length:12},(_,i)=>'Personalizável '+(i+1)),...['Circular','Quadrado','Retangular','Oval horizontal','Oval vertical','Triangular','Pentagonal','Hexagonal','Octogonal'].map(s=>'Contorno '+s)])];let q=filter12.toLowerCase();dlg10('Adicionar botão','<div class="picker12" style="--preview12:'+artColor12()+'"><input id="pickerSearch12" class="field" placeholder="Pesquisar botão" value="'+esc(filter12)+'"><div class="catalog-grid12" id="pickerGrid12">'+allowed.filter(b=>b.toLowerCase().includes(q)).map(b=>'<button class="catalog-item12" data-act="pickerAdd12:'+esc(b)+'">'+preview12(b)+'<small>'+esc(b)+'</small></button>').join('')+'</div></div>');let inp=$('#pickerSearch12');if(inp)inp.oninput=()=>{filter12=inp.value;$('#pickerGrid12').innerHTML=allowed.filter(b=>b.toLowerCase().includes(filter12.toLowerCase())).map(b=>'<button class="catalog-item12" data-act="pickerAdd12:'+esc(b)+'">'+preview12(b)+'<small>'+esc(b)+'</small></button>').join('')}}
const oldModal12=renderModal;
renderModal=function(){oldModal12();let dlg=document.querySelector('.dialog');if(!dlg)return;let sel=dlg.querySelector('#editWhich');if(sel){let l=gameLayout();sel.insertAdjacentHTML('beforebegin','<div id="editPreview12" class="edit-preview12" style="color:'+artColor12()+'">'+preview12(l[Number(sel.value)]?.[0]||'A')+'</div>');sel.onchange=()=>{let i=Number(sel.value),st=styles4()[i]||{};$('#editPreview12').innerHTML=preview12(l[i]?.[0]||'A');$('#editSize').value=st.size||100;$('#editOpacity').value=st.opacity??75}}let combo=dlg.querySelector('#comboTarget');if(combo){let opts=['',...new Set([...buttons(),...functions12,'D-pad','Analógico 1','Analógico 2'])];for(let s of [combo,...Array.from({length:6},(_,i)=>$('#comboInput'+i))]){let val=s.value;s.innerHTML=[...new Set([...opts,val])].map(v=>'<option value="'+esc(v)+'" '+(v===val?'selected':'')+'>'+esc(v||'—')+'</option>').join('');let span=document.createElement('span');span.className='combo-preview12';span.style.color=artColor12();span.innerHTML=s.value?preview12(s.value):'';s.insertAdjacentElement('beforebegin',span);s.onchange=()=>span.innerHTML=s.value?preview12(s.value):''}}if(dlg.querySelector('#bindInput4')){dlg.querySelector('h2').insertAdjacentHTML('afterend','<div class="edit-preview12" style="color:'+artColor12()+'">'+preview12(bindTarget4)+'</div>')}};
const oldCombo12=combo4;combo4=function(){let k=scopeKey4(),cs=V4.combos[k]||[];return '<main class="prefs">'+scopedBar4()+group('Combos',item('Adicionar combo','add','Até seis comandos','comboNew')+cs.map((c,i)=>'<button class="pref combo-row12" data-act="comboOpen:'+i+'"><span class="map-icon11">'+iconFor11(c.target)+'</span><span class="info"><strong>'+esc(c.target)+'</strong><span class="combo-icons12">'+c.inputs.map((b,j)=>(j?'<span>'+ (c.mode==='Simultâneo'||c.mode==='Misto'&&c.joins?.[j-1]?'+':'→')+'</span>':'')+preview12(b)).join('')+'</span><small>'+esc(c.mode)+' · '+(c.delay??80)+' ms</small></span>'+I('chev')+'</button>').join(''))+note10('Combos emitem comandos na camada de entrada do Forja. A execução no jogo depende do motor.')+'</main>'};
const prevRender12=render;render=function(){if(page==='catalog12'){app.__renderHtml116=null;app.innerHTML=top()+catalogPage12();renderModal()}else prevRender12();document.documentElement.style.setProperty('--selected-art12',artColor12())};
const prevTitle12=title;title=function(){return page==='catalog12'?'Catálogo de botões':prevTitle12()};
const oldAct12=act;act=function(a){let [cmd,...parts]=a.split(':'),v=parts.join(':');switch(cmd){
case'catalog12':filter12='';catalogColor12='';catalogModel12=0;go('catalog12');return;
case'previewColor12':catalogColor12=v;render();return;
case'previewModel12':catalogModel12=Number(v);render();return;
case'applyColor12':if(validControlColor12(v)===v){prefs[scopeKey4()+'|Aparência dos controles|Estilo de botões']=v;save();toast('Estilo '+v+' aplicado');render()}return;
case'catalogSearch12':dlg10('Pesquisar botão',field10('catQuery12','Nome',filter12),'<button data-act="dismiss">Cancelar</button><button data-act="catSearchYes12">Pesquisar</button>');return;
case'catSearchYes12':filter12=$('#catQuery12').value;modal=null;render();return;
case'editoradd':filter12='';picker12();return;
case'pickerAdd12':{if(v==='Menu'||v==='Forja')return;let arr=currentLayout4();if(arr.some(x=>x[0]===v)){toast('Botão já presente');return}let f=family12(v);arr.push([v,50,50,['stick','direction'].includes(f)?'pad':['oval','shoulder','t9'].includes(f)?'menub':'']);save();modal=null;render();return}
}oldAct12(a)};


// V13 — arte original importável e edição diretamente sobre o jogo.
let original13=null,packStatus13='Pacote original ainda não carregado',selectedButton13='',pickGroup13='Console',pickSet13=new Set(),pickQuery13='',collapsed13=false;
let editorPosition27={};
function centerEditor27(){let zone=$('#gamezone'),panel=zone?.querySelector('.editor13');if(!panel||!editMode)return;let w=zone.clientWidth,h=zone.clientHeight,bw=panel.offsetWidth,bh=panel.offsetHeight,pos=editorPosition27.position;panel.style.left=Math.max(0,Math.min(w-bw,pos?pos.x:(w-bw)/2))+'px';panel.style.top=Math.max(0,Math.min(h-bh,pos?pos.y:(h-bh)/2))+'px';panel.style.right='auto';panel.style.transform='none'}
const originalFile13=$('#originalFile13');
const packPrefix13='forja-original-v1';
function db13(){return new Promise((resolve,reject)=>{let r=indexedDB.open(packPrefix13,1);r.onupgradeneeded=()=>r.result.createObjectStore('pack');r.onsuccess=()=>resolve(r.result);r.onerror=()=>reject(r.error)})}
async function readPack13(){let db=await db13();try{return await new Promise((res,rej)=>{let r=db.transaction('pack','readonly').objectStore('pack').get('current');r.onsuccess=()=>res(r.result);r.onerror=()=>rej(r.error)})}finally{db.close()}}
async function storePack13(pack){let db=await db13();try{await new Promise((res,rej)=>{let t=db.transaction('pack','readwrite');t.objectStore('pack').put(pack,'current');t.oncomplete=res;t.onerror=()=>rej(t.error);t.onabort=()=>rej(t.error)})}finally{db.close()}}
function validatePack13(p){if(p?.format!=='forja-buttons-original'||p.version!==1||!p.paths||!p.assets||Object.keys(p.paths).length>500||Object.keys(p.assets).length>500)throw Error('Pacote inválido');let paths={},assets={};for(let [k,u] of Object.entries(p.assets)){if(!/^[0-9a-f]{20}$/.test(k)||typeof u!=='string'||u.length>300000||!/^data:image\/webp;base64,[A-Za-z0-9+/=]+$/.test(u))throw Error('Imagem inválida');assets[k]=u}for(let [n,k] of Object.entries(p.paths)){if(!/^\d{2}_[a-z_]+\/(?:[a-z0-9_]+\/)*[a-z0-9_]+\.png$/.test(n)||!assets[k])throw Error('Caminho inválido');paths[n]=k}if(!paths['14_forja/forja.png']||!paths['06_nintendo/a.png']||!paths['01_joysticks/joystick_1_base.png'])throw Error('Pacote incompleto');return {format:p.format,version:1,paths,assets}}
function packStatusText13(){return original13?Object.keys(original13.paths).length+' desenhos originais carregados':packStatus13}
function packUrl13(path){return original13?.assets[original13.paths[path]]||''}
function mask13(path,cls=''){let url=packUrl13(path);return url?'<span aria-hidden="true" class="original-art13 '+cls+'" style="--original13:url('+url+')"></span>':''}
const rawName13=b=>({'↑':'cima','↓':'baixo','←':'esquerda','→':'direita','C↑':'c_cima','C↓':'c_baixo','C←':'c_esquerda','C→':'c_direita','X':'x_letra','□':'quadrado','○':'circulo','△':'triangulo','×':'x_cruz','Analog':'analog','Pausa':'pausar','Touch':'touch','Dificuldade A':'dificuldade_a','Dificuldade B':'dificuldade_b','Preto e branco':'preto_branco','Seleção esquerda':'selecao_esquerda','Seleção direita':'selecao_direita','*':'asterisco','#':'cerquilha','Fire 1':'fire_1','Fire 2':'fire_2','Alternar telas':'alternar_telas','Alternar disposição':'alternar_disposicao_telas','Home':'inicio'}[b]||b.toLowerCase().replace(/ /g,'_'));
function artPath13(b,sys=system4(),model=visualModel11(b)){if(b==='Menu'||b==='Forja'||b==='Menu do jogo')return '14_forja/forja.png';if(dirs12.includes(b))return '02_cursores/modelo_'+model+'/'+rawName13(b)+'.png';if(/^Personalizável /.test(b))return '15_personalizaveis/'+b.split(' ').pop()+'.png';if(/^Contorno /.test(b)){let n=b.slice(9).normalize('NFD').replace(/[\u0300-\u036f]/g,'').toLowerCase().replace(/ /g,'_');return '16_contornos_vazios/'+n+'.png'}
let cmd={'Captura':'14_forja/captura_de_tela.png','Captura de tela':'14_forja/captura_de_tela.png','Teclado':'13_vn_rpgm/teclado.png','Ocultar':'14_forja/ocultar.png','Mostrar':'14_forja/mostrar.png','Mostrar / ocultar controles':'14_forja/ativar_controle.png','Ocultar controles':'14_forja/desativar_controle.png','Avançar':'03_comandos/avancar.png','Retroceder':'03_comandos/retroceder.png','Leitura automática':'13_vn_rpgm/automatico.png','Pausa':'03_comandos/pausar.png','Continuar':'03_comandos/continuar.png','Reiniciar':'03_comandos/reiniciar.png','Sair':'14_forja/sair.png','Configurações':'14_forja/configuracoes.png','Salvar estado':'03_comandos/salvar.png','Carregar estado':'03_comandos/carregar.png','Velocidade alternativa':'03_comandos/acelerar.png','Rebobinar':'03_comandos/rebobinar.png','Turbo':'03_comandos/turbo.png','Volume +':'03_comandos/volume_mais.png','Volume −':'03_comandos/volume_menos.png','Tela cheia':'03_comandos/tela_cheia.png','Bloquear':'03_comandos/bloquear.png','Desbloquear':'03_comandos/desbloquear.png','Microfone':'03_comandos/microfone.png','Tradução':'13_vn_rpgm/traducao.png','Histórico':'13_vn_rpgm/historico.png','Mouse virtual':'12_pc/mouse_virtual.png','Clique esquerdo':'12_pc/clique_esquerdo.png','Clique direito':'12_pc/clique_direito.png','Clique central':'12_pc/clique_central.png'};
let name=rawName13(b),group=['ps1','psp'].includes(sys)?'07_playstation':['2600','7800','atari','lynx'].includes(sys)?'08_atari':['ms','gg','md','saturn','32x','cd','dc'].includes(sys)?'10_sega':sys==='j2me'?'11_celulares':isPC10(sys)?'12_pc':'06_nintendo';
if(group==='12_pc'){let pc={'Escape':'esc','Space':'espaco','Ç':'cedilha','AltGr':'alt_gr','Home':'home','Menu contexto':'menu_contexto','Numpad +':'numpad_mais','Numpad −':'numpad_menos','Numpad ×':'numpad_multiplicar','Numpad ÷':'numpad_dividir','Numpad .':'numpad_decimal','Numpad Enter':'numpad_enter','.':'ponto',',':'virgula',';':'ponto_virgula',':':'dois_pontos','?':'interrogacao','!':'exclamacao','@':'arroba','#':'cerquilha','$':'cifrao','%':'porcentagem','^':'circunflexo','&':'e_comercial','*':'asterisco','(':'parentese_esquerdo',')':'parentese_direito','-':'hifen','_':'sublinhado','+':'mais','=':'igual','[':'colchete_esquerdo',']':'colchete_direito','{':'chave_esquerda','}':'chave_direita','\\':'barra_invertida','/':'barra','|':'pipe',"'":'aspas_simples','"':'aspas_duplas','\x60':'crase','~':'til','´':'acento_agudo','<':'menor','>':'maior','¨':'trema','º':'ordinal_masc','ª':'ordinal_fem'};name=pc[b]||(/^[A-Z]$/.test(b)?'letra_'+b.toLowerCase():/^\d$/.test(b)?'numero_'+b:name)}
let candidates=[group+'/'+name+'.png',cmd[b],'05_ombro/'+name+'.png','03_comandos/'+name+'.png','04_numericos/'+name+'.png','06_nintendo/'+name+'.png'];return candidates.find(n=>n&&packUrl13(n))||''}
const priorIcon13=iconFor11;
iconFor11=function(b,model){model=Math.max(1,Math.min(5,Number(model??visualModel11(b))||1));if(original13){if(family12(b)==='direction'){let paths=['↑','←','→','↓'].map(d=>mask13(artPath13(d,system4(),model),'dir13 '+({'↑':'up13','←':'left13','→':'right13','↓':'down13'}[d])));if(paths.every(Boolean))return '<span class="original-dpad13">'+paths.join('')+'</span>'}if(family12(b)==='stick'){let base=mask13('01_joysticks/joystick_'+model+'_base.png','stick-base13'),knob=mask13('01_joysticks/joystick_'+model+'_circulo.png','stick-knob stick-center13');if(base&&knob)return '<span class="original-stick13">'+base+knob+'</span>'}let path=artPath13(b,system4(),model),html=path?mask13(path):'';if(html)return html}return priorIcon13(b,model)};
settingsData['Aparência dos controles'][0][1].unshift(['Botões originais do Forja','folder','Importar o pacote extraído do APK 0.5.1','originalPack13']);
function originalDialog13(){dlg10('Botões originais do Forja',note10(packStatusText13())+note10('Selecione Forja_Botoes_Web.json, extraído do APK original. Os desenhos ficam armazenados somente neste navegador. As três cores usam a mesma máscara transparente.')+item('Carregar pacote original','folder','Arquivo JSON preparado para o Forja','importPack13')+(!original13?note10('Até carregar o pacote, os controles usam os desenhos de referência da V12.'):''))}
originalFile13.onchange=async e=>{let f=e.target.files[0];e.target.value='';if(!f)return;try{if(f.size>5*1024*1024)throw Error('Arquivo acima de 5 MB');let p=validatePack13(JSON.parse(await f.text()));await storePack13(p);original13=p;packStatus13='Pacote carregado';modal=null;render();toast(Object.keys(p.paths).length+' botões originais disponíveis')}catch(err){toast(err.message||'Não foi possível carregar o pacote')}};
function selectedIndex13(){let l=gameLayout(),ix=l.findIndex(x=>x[0]===selectedButton13);return ix}
function applySelected13(){let zone=$('#gamezone');if(!zone||!editMode)return;let ix=selectedIndex13();let b=ix>=0?gameLayout()[ix][0]:'';document.querySelectorAll('.ctrl').forEach(e=>e.classList.toggle('chosen13',b&&e.dataset.control===b));let panel=zone.querySelector('.editor13');if(!panel)return;let t=panel.querySelector('.picked13');t.innerHTML=b?'<span class="picked-icon13">'+iconFor11(b)+'</span><strong>'+esc(b==='Menu'?'Forja':b)+'</strong>':'<strong>Toque em um botão</strong>';let controls=panel.querySelector('.adjust13');controls.hidden=!b;centerEditor27();if(!b)return;let st=styles4()[ix]||{},sz=st.size??Number(prefValue4('Tamanho dos botões (%)',100,'Aparência dos controles')),op=st.opacity??Number(prefValue4('Opacidade dos botões (%)',75,'Aparência dos controles'));for(let [name,value] of [['size',sz],['opacity',op]]){let input=panel.querySelector('#'+name+'13');input.value=value;panel.querySelector('#'+name+'Label13').textContent=value+'%'}panel.querySelector('[data-act="removeSelected13"]').disabled=b==='Menu'||b==='Forja'}
function liveAdjust13(type,value){let i=selectedIndex13();if(i<0)return;let st=styles4()[i]??={};st[type]=Number(value);let el=[...document.querySelectorAll('.ctrl')].find(e=>e.dataset.control===selectedButton13);if(el){if(type==='size')el.style.setProperty('--size11',String(value/100));else el.style.opacity=value/100}$('#'+type+'Label13').textContent=value+'%';if(type==='size')refreshControls33()}
// BEGIN editor drag bounds
function editorDrag74(x,y,dx,dy,w,h,dragged=false){if(!(w>0&&h>0)||(!dragged&&Math.hypot(dx,dy)<3))return null;return [Math.max(0,Math.min(100,x+dx/w*100)),Math.max(0,Math.min(100,y+dy/h*100))]}
// END editor drag bounds
function editorPanel13(){let zone=$('#gamezone');if(!zone||!editMode)return;zone.querySelector('.editorbar')?.remove();let old=zone.querySelector('.editor13');if(old)old.remove();let panel=document.createElement('div');panel.className='editor13'+(collapsed13?' collapsed13':'');panel.innerHTML='<div class="editor-top13"><span class="editor-handle13">⠿</span><div class="picked13"></div><button data-act="collapseEditor13" aria-label="Recolher ajustes">'+I('down')+'</button></div><div class="adjust13" hidden><label><span>Tamanho <b id="sizeLabel13"></b></span><input id="size13" type="range" min="40" max="200" step="1"></label><label><span>Opacidade <b id="opacityLabel13"></b></span><input id="opacity13" type="range" min="10" max="100" step="1"></label><div class="adjust-actions13"><button data-act="resetSelected13">'+I('restart')+' Padrão</button><button data-act="removeSelected13">'+I('trash')+' Remover</button></div></div><div class="editor-actions13"><button data-act="editoradd">'+I('add')+' Adicionar</button><button data-act="editorResetAsk13">'+I('restart')+' Redefinir</button><button data-act="editorfinish">'+I('check')+' Salvar</button></div>';zone.appendChild(panel);for(let type of ['size','opacity']){let input=$('#'+type+'13');
const step=delta=>{
 const b=document.createElement('button');b.type='button';b.className='step156';b.textContent=delta>0?'+':'−';
 b.setAttribute('aria-label',(delta>0?'Aumentar ':'Diminuir ')+(type==='size'?'tamanho':'opacidade'));
 b.onclick=e=>{e.preventDefault();input.value=String(+input.value+delta);liveAdjust13(type,input.value)};
 return b;
};
const rail=document.createElement('div');rail.className='rail156';input.replaceWith(rail);rail.append(step(-1),input,step(1));
input.oninput=()=>liveAdjust13(type,input.value);input.onchange=()=>save()}dragPanel11(panel,panel.querySelector('.editor-handle13'),editorPosition27,'position',zone);let arr=currentLayout4();document.querySelectorAll('.ctrl[data-control]').forEach(el=>{let b=el.dataset.control,ix=arr.findIndex(x=>x[0]===b);if(ix<0)return;el.onpointerdown=e=>{if((e.button!==undefined&&e.button!==0)||zone.dataset.editorPointer74!==undefined)return;e.preventDefault();selectedButton13=b;editIndex4=ix;applySelected13();let r=zone.getBoundingClientRect(),x0=e.clientX,y0=e.clientY,startX=arr[ix][1],startY=arr[ix][2],id=e.pointerId;let dragged=false;if(!r.width||!r.height)return;zone.dataset.editorPointer74=String(id);try{el.setPointerCapture(id)}catch{};el.onpointermove=ev=>{if(ev.pointerId!==id)return;let pos=editorDrag74(startX,startY,ev.clientX-x0,ev.clientY-y0,r.width,r.height,dragged);if(!pos)return;dragged=true;arr[ix][1]=pos[0];arr[ix][2]=pos[1];refreshControls33()};let done=ev=>{if(ev.pointerId!==id||zone.dataset.editorPointer74!==String(id))return;delete zone.dataset.editorPointer74;el.onpointermove=null;el.onpointerup=null;el.onpointercancel=null;el.onlostpointercapture=null;if(ev.type!=='pointerup'){arr[ix][1]=startX;arr[ix][2]=startY}refreshControls33();save()};el.onpointerup=done;el.onpointercancel=done;el.onlostpointercapture=done}});applySelected13()}
function addGroups13(){let g=catalogGroups12(),specific=[...new Set([...buttons(),'D-pad',...(gameLayout().some(x=>family12(x[0])==='stick')?['Analógico 1','Analógico 2']:[])])];return [['Console',specific],...g.filter(x=>x[0]!=='Ação / PlayStation'||true)]}
function pickRows13(){let arr=addGroups13().find(x=>x[0]===pickGroup13)?.[1]||[],active=new Set(gameLayout().map(x=>x[0])),q=pickQuery13.trim().toLowerCase();if(q)arr=[...new Set(addGroups13().flatMap(x=>x[1]))].filter(b=>b.toLowerCase().includes(q));return arr.filter(b=>b!=='Menu'&&b!=='Forja').map(b=>'<label class="add-row13 '+(active.has(b)?'already13':'')+'"><span class="add-icon13">'+iconFor11(b)+'</span><span>'+esc(b)+(active.has(b)?'<small>Já adicionado</small>':'')+'</span><input type="checkbox" data-pick13="'+esc(b)+'" '+(active.has(b)||pickSet13.has(b)?'checked':'')+' '+(active.has(b)?'disabled':'')+'></label>').join('')||note10('Nenhum botão disponível')}
function bindPicker13(){let dialog=document.querySelector('.dialog');if(!dialog||!$('#pickRows13'))return;let refresh=()=>{let rows=$('#pickRows13');if(!rows)return;rows.innerHTML=pickRows13();rows.querySelectorAll('[data-pick13]').forEach(c=>c.onchange=()=>{if(c.checked)pickSet13.add(c.dataset.pick13);else pickSet13.delete(c.dataset.pick13);$('#addCount13').textContent='Adicionar ('+pickSet13.size+')'})};$('#group13').onchange=e=>{pickGroup13=e.target.value;pickQuery13='';$('#pickSearch13').value='';refresh()};$('#pickSearch13').oninput=e=>{pickQuery13=e.target.value;refresh()};refresh()}
function pickDialog13(){dlg10('Adicionar botões','<div class="add-dialog13" style="--selected-art12:'+artColor12()+'">'+(!original13?'<button class="pack-warning13" data-act="originalPack13">Carregar desenhos originais do Forja</button>':'')+'<label class="v4input">Categoria'+select10('group13',addGroups13().map(x=>x[0]),pickGroup13)+'</label><input id="pickSearch13" class="field" placeholder="Pesquisar botão" value="'+esc(pickQuery13)+'"><div id="pickRows13" class="add-rows13"></div></div>','<button data-act="dismiss">Cancelar</button><button data-act="addChosen13" id="addCount13">Adicionar ('+pickSet13.size+')</button>');bindPicker13()}
const modalBefore13=renderModal;renderModal=function(){modalBefore13();if($('#pickRows13'))bindPicker13()};
const renderBefore13=render;render=function(){renderBefore13();if(editMode)editorPanel13()};
const actionBefore13=act;act=function(a){let [cmd,...ps]=a.split(':'),v=ps.join(':');switch(cmd){
case'originalPack13':originalDialog13();return;
case'importPack13':originalFile13.click();return;
case'editor':selectedButton13='';collapsed13=false;editorPosition27={};break;
case'editoradd':pickSet13=new Set();pickGroup13='Console';pickQuery13='';pickDialog13();return;
case'addChosen13':{let arr=currentLayout4(),added=0;for(let b of pickSet13){if(['Menu','Forja'].includes(b)||arr.some(x=>x[0]===b))continue;let f=family12(b),n=added++;arr.push([b,Math.min(85,45+(n%4)*12),Math.min(80,35+Math.floor(n/4)*11),['stick','direction'].includes(f)?'pad':['oval','shoulder','t9'].includes(f)?'menub':'']);selectedButton13=b}save();modal=null;render();toast(added+' botão(ões) adicionado(s)');return}
case'collapseEditor13':collapsed13=!collapsed13;$('#gamezone .editor13').classList.toggle('collapsed13',collapsed13);centerEditor27();return;
case'resetSelected13':{let i=selectedIndex13();if(i>=0){delete styles4()[i];save();render()}return}
case'removeSelected13':{let i=selectedIndex13(),arr=currentLayout4();if(i<0||['Menu','Forja'].includes(arr[i]?.[0]))return;arr.splice(i,1);let st=styles4();for(let j=i;j<=arr.length;j++){if(st[j+1])st[j]=st[j+1];else delete st[j]}selectedButton13='';save();render();return}
case'editorResetAsk13':dlg10('Redefinir layout?',note10('Restaura a posição e os ajustes de todos os botões deste perfil.'),'<button data-act="dismiss">Cancelar</button><button data-act="editorResetYes13">Redefinir</button>');return;
case'editorResetYes13':selectedButton13='';modal=null;actionBefore13('editorreset');return;
case'v4edit':if(editMode){collapsed13=false;$('#gamezone .editor13')?.classList.remove('collapsed13');return}break;
}actionBefore13(a)};
// O pacote integrado é carregado por loadAssets29; armazenamento local como fallback.


// V14 — edição transacional de layouts e perfis independentes.
let layoutTx14=null,profileDraft14=null,profilePlayer14='Jogador 1';
V4.profileOrder??={};V4.activeProfiles??={};
const clone14=x=>x===undefined?undefined:JSON.parse(JSON.stringify(x));
const originalSystem14=system4;
system4=function(){return profileDraft14&&(page==='profileEdit14'||editMode&&layoutTx14?.profile)?profileDraft14.system:originalSystem14()};
const rawPersist4=persist4,rawSave4=save4,rawSave14=save;
persist4=function(){if(!layoutTx14)rawPersist4()};
save4=function(){if(!layoutTx14)rawSave4()};
save=function(){if(!layoutTx14)rawSave14()};
function snapshot14(key,sys){return {key,sys,config:clone14(V4.configs[key]),styles:clone14(V4.controlStyles[key.slice(7)]),layout:clone14(layouts[sys]),toolbar:clone14(F11.toolbar.position13)}}
function restoreEntry14(obj,key,value){if(value===undefined)delete obj[key];else obj[key]=clone14(value)}
function restoreLayout14(t){restoreEntry14(V4.configs,t.key,t.config);restoreEntry14(V4.controlStyles,t.key.slice(7),t.styles);restoreEntry14(layouts,t.sys,t.layout);restoreEntry14(F11.toolbar,'position13',t.toolbar)}
const previousBack14=back;
function leaveLayout14(commit){let tx=layoutTx14;if(!tx)return;let current=clone14(gameLayout()),st=clone14(styles4()),newPos=clone14(F11.toolbar.position13);
if(tx.profile&&commit&&profileDraft14){profileDraft14.data.layout=current;profileDraft14.data.styles=st;profileDraft14.dirty=true}
if(!commit||tx.profile)restoreLayout14(tx);
else{V4.configs[tx.key]=current;V4.controlStyles[tx.key.slice(7)]=st;restoreEntry14(F11.toolbar,'position13',newPos)}
layoutTx14=null;modal=null;selectedButton13='';editMode=false;previousBack14();save();toast(commit?(tx.profile?'Layout do perfil atualizado. Salve o perfil.':'Layout salvo'):'Alterações descartadas')}
function askCancel14(){dlg10('Cancelar edição?',note10('As alterações desta edição serão descartadas. O layout anterior será mantido.'),'<button data-act="dismiss">Continuar editando</button><button data-act="layoutDiscard14">Descartar</button>')}
back=function(){if(editMode&&layoutTx14&&!modal){askCancel14();return}if(page==='profileEdit14'&&profileDraft14&&!modal){if(profileDraft14.dirty){dlg10('Sair sem salvar o perfil?',note10('As mudanças ainda não foram salvas.'),'<button data-act="dismiss">Continuar editando</button><button data-act="profileDiscard14">Descartar</button>');return}profileDraft14=null}previousBack14()};
const oldPanel14=editorPanel13;
editorPanel13=function(){oldPanel14();let panel=$('#gamezone .editor13');if(panel&&!panel.querySelector('[data-act="layoutCancel14"]')){let btn=document.createElement('button');btn.dataset.act='layoutCancel14';btn.innerHTML=I('close')+' Cancelar';panel.querySelector('.editor-actions13').insertBefore(btn,panel.querySelector('[data-act="editorfinish"]'));let x=document.createElement('button');x.dataset.act='layoutCancel14';x.className='editor-close14';x.setAttribute('aria-label','Cancelar edição');x.innerHTML=I('close');panel.querySelector('.editor-top13').appendChild(x)}};
function orderedNames14(k){let all=V4.profiles[k]||{},a=(V4.profileOrder[k]||[]).filter(n=>Object.prototype.hasOwnProperty.call(all,n));for(let n of Object.keys(all))if(!a.includes(n))a.push(n);return a}
function profileSystem14(p){return p?.system||originalSystem14()}
function profileLabel14(p){return systems.find(s=>s.id===profileSystem14(p))?.name||profileSystem14(p)}
profiles4=function(){let k=scopeKey4(),names=orderedNames14(k),all=V4.profiles[k]||{};return '<main class="prefs">'+scopedBar4()+group('Perfil universal',item('Mapeamento universal','globe',F11.universal?.active?'Ativo · sobrepõe os comandos compatíveis':'Desativado · usar mapeamentos locais','universal11'))+group('Perfis de controle',item('Criar perfil','add','Organizar layout, mapeamentos e combos','profileNew')+names.map((n,i)=>'<div class="profile-row14"><button class="pref" data-act="profileOpen:'+esc(n)+'">'+I('game')+'<span class="info"><strong>'+esc(n)+(V4.activeProfiles[k]===n?' · Ativo':'')+'</strong><small>'+esc(profileLabel14(all[n]))+' · '+(all[n].layout?.length||0)+' botões</small></span>'+I('chev')+'</button><div class="profile-order14"><button data-act="profileMove14:up|'+esc(n)+'" aria-label="Mover para cima" '+(!i?'disabled':'')+'>↑</button><button data-act="profileMove14:down|'+esc(n)+'" aria-label="Mover para baixo" '+(i===names.length-1?'disabled':'')+'>↓</button></div></div>').join(''))+note10('Editar não altera o layout ativo. Use Aplicar quando quiser utilizar um perfil.')+'</main>'};
function profileOpen14(n){let p=V4.profiles[scopeKey4()]?.[n];if(!p)return;dlg10(n,item('Editar perfil','settings','Layout, mapeamentos, combos e aparência','profileEdit14:'+n)+item('Aplicar','check','','profileApply:'+n)+item('Duplicar','library','','profileDuplicate:'+n)+item('Renomear','key','','profileRename:'+n)+item('Excluir','trash','','profileDeleteAsk14:'+n))}
function profileDefault14(sys){let old=profileDraft14,prevPage=page;profileDraft14={system:sys};page='profileEdit14';try{return clone14(gameLayout())}finally{profileDraft14=old;page=prevPage}}
function openProfile14(n,sys,newName){let k=scopeKey4(),p=n==null?null:V4.profiles[k]?.[n];if(n!=null&&!p)return;let system=sys||profileSystem14(p),data=p?clone14(p):{time:Date.now(),layout:profileDefault14(system),styles:{},mappings:{},combos:[],appearance:{}};data.layout??=profileDefault14(system);data.styles??={};data.mappings??={};data.combos??=[];data.appearance??={};profileDraft14={scope:k,original:n,name:newName??n,system,data,dirty:n==null};profilePlayer14='Jogador 1';go('profileEdit14')}
function profMapping14(b){let p=profileDraft14;return p.data.mappings[p.scope+'|'+profilePlayer14+'|'+b]??p.data.mappings['universal|'+profilePlayer14+'|'+b]??[]}
function profilePage14(){let p=profileDraft14;if(!p)return '<main>'+note10('Selecione um perfil.')+'</main>';let d=p.data,ap=d.appearance||{},cs=d.combos||[];return '<main class="prefs">'+group('Identificação',item(p.name,'key','Editar nome','profileName14')+item('Plataforma','game',systems.find(s=>s.id===p.system)?.name||p.system,'profileSystemInfo14'))+group('Controles',item('Editar layout','game',(d.layout?.length||0)+' botões · posição, tamanho e opacidade','profileLayout14')+item('Mapeamento físico','game',Object.keys(d.mappings).length+' comandos atribuídos','profileMapping14')+item('Combos','flash',cs.length+' combinações','profileCombos14')+item('Aparência dos botões','screen',ap['Estilo de botões']||'Herdar configuração','profileAppearance14'))+'<div class="profile-footer14"><button data-act="profileCancel14">Cancelar</button><button data-act="profileSaveEdit14">Salvar perfil</button></div>'+note10('As mudanças ficam no rascunho até Salvar perfil. Aplicar é uma ação separada.')+'</main>'}
function profileMapDialog14(){let p=profileDraft14;dlg10('Mapeamento do perfil','<label class="v4input">Jogador'+select10('profilePlayer14',['Jogador 1','Jogador 2','Jogador 3','Jogador 4'],profilePlayer14)+'</label><div class="profile-map14">'+buttons().map(b=>{let v=profMapping14(b),a=Array.isArray(v)?v:v?[v]:[];return '<button class="pref" data-act="profileBind14:'+esc(b)+'"><span class="map-icon11">'+iconFor11(b)+'</span><span class="info"><strong>'+esc(b)+'</strong><small>'+esc(a.join(' / ')||'Não atribuído')+'</small></span>'+I('chev')+'</button>'}).join('')+'</div>');$('#profilePlayer14').onchange=e=>{profilePlayer14=e.target.value;profileMapDialog14()}}
function profileBind14(b){let v=profMapping14(b),a=Array.isArray(v)?v:v?[v]:[];dlg10('Mapear '+b,'<div class="edit-preview12">'+preview12(b)+'</div>'+field10('profileBinding14','Teclas ou botões (separados por vírgula)',a.join(', '))+note10('Exemplos: KeyZ, ArrowUp, Button 0. Deixe vazio para remover.'),'<button data-act="profileMapping14">Voltar</button><button data-act="profileBindSave14:'+esc(b)+'">Salvar</button>')}
function profileCombos14(){let cs=profileDraft14.data.combos;dlg10('Combos do perfil',item('Adicionar combo','add','Até seis comandos','profileComboEdit14:-1')+cs.map((c,i)=>item(c.target,'game',comboLabel72(c)+' · '+(c.delay??80)+' ms','profileComboEdit14:'+i)).join(''))}
function profileComboForm14(i){let c=profileDraft14.data.combos[i]||{target:'',mode:'Simultâneo',inputs:[],delay:80},opts=['',...new Set([...buttons(),...functions12,'D-pad','Analógico 1','Analógico 2'])];dlg10('Editar combo','<label class="v4input">Ativador'+select10('pTarget14',opts,c.target)+'</label><label class="v4input">Modo'+select10('pMode14',['Simultâneo','Sequencial (ordem estrita)'],c.mode)+'</label>'+Array.from({length:6},(_,j)=>'<label class="v4input">Comando '+(j+1)+select10('pInput14_'+j,opts,c.inputs[j]||'')+'</label>').join('')+field10('pDelay14','Intervalo (ms)',c.delay??80,'number'),'<button data-act="profileCombos14">Voltar</button>'+(i>=0?'<button data-act="profileComboDelete14:'+i+'">Excluir</button>':'')+'<button data-act="profileComboSave14:'+i+'">Salvar</button>')}
function profileAppearance14(){let ap=profileDraft14.data.appearance;dlg10('Aparência do perfil','<label class="v4input">Cor'+select10('pColor14',['Herdar','Branco','Dourado'],ap['Estilo de botões']||'Herdar')+'</label><label class="v4input">Joystick'+select10('pStick14',['Herdar','1','2','3','4','5'],ap['Modelo de joystick']||'Herdar')+'</label><label class="v4input">Direcional'+select10('pDir14',['Herdar','1','2','3','4','5'],ap['Modelo de direcional']||'Herdar')+'</label>','<button data-act="dismiss">Cancelar</button><button data-act="profileAppearanceSave14">Salvar</button>')}
const oldPref14=prefValue4;prefValue4=function(t,f,p=page){if(layoutTx14?.profile&&profileDraft14&&p==='Aparência dos controles'&&profileDraft14.data.appearance[t]!=null)return profileDraft14.data.appearance[t];return oldPref14(t,f,p)};
const prevTitle14=title;title=function(){return page==='profileEdit14'?'Editar perfil':prevTitle14()};
const prevRender14=render;render=function(){if(page==='profileEdit14'){app.__renderHtml116=null;app.innerHTML=top()+profilePage14();renderModal()}else prevRender14()};
function drawer14(){document.querySelector('.shade')?.remove();let shade=document.createElement('div');shade.className='shade';shade.innerHTML='<aside class="drawer"><div class="drawer-head">'+I('game')+'<strong>Forja: Emulador</strong></div>'+group('Forja',item('Início','home','','drawerHome14')+item('Todos os jogos','library','','drawerGames14')+item('Arquivos','folder','','browser')+item('Perfis de controle','game','','profiles')+item('Configurações','settings','','settings'))+'</aside>';document.body.appendChild(shade)}
const prevModal14=renderModal;renderModal=function(){if(modal?.type==='drawer'){drawer14();return}prevModal14()};
// BEGIN profile appearance isolation
function applyProfileAppearance74(prefs,k,appearance){
  for(const field of ['Estilo de botões','Modelo de joystick','Modelo de direcional']){
    const key=k+'|Aparência dos controles|'+field;
    if(appearance&&Object.prototype.hasOwnProperty.call(appearance,field)&&appearance[field]!=null&&appearance[field]!=='Herdar')prefs[key]=appearance[field];else delete prefs[key];
  }
}
// END profile appearance isolation
function applyProfile14(n){let k=scopeKey4(),p=V4.profiles[k]?.[n];if(!p)return;let sys=p.system||originalSystem14();if(sys!==originalSystem14()){dlg10('Perfil de outra plataforma',note10('Este perfil pertence a '+profileLabel14(p)+'. Selecione essa plataforma antes de aplicar.'));return}let prefix=k+'|';for(let x of Object.keys(mappings))if(x.startsWith(prefix))delete mappings[x];Object.assign(mappings,clone14(Object.fromEntries(Object.entries(p.mappings||{}).filter(([key])=>key.startsWith(prefix)))));V4.configs['layout:'+k+'|'+sys]=clone14(p.layout||gameLayout());V4.controlStyles[k+'|'+sys]=clone14(p.styles||{});if(Array.isArray(p.combos))V4.combos[k]=clone14(p.combos);applyProfileAppearance74(prefs,k,p.appearance);V4.activeProfiles[k]=n;save();modal=null;render();toast('Perfil aplicado')}
const oldAct14=act;
act=function(a){let [cmd,...ps]=a.split(':'),v=ps.join(':');switch(cmd){
case'editor':if(!layoutTx14){let sys=system4(),key='layout:'+scopeKey4()+'|'+sys;layoutTx14={...snapshot14(key,sys),profile:false}}break;
case'editorfinish':if(layoutTx14){leaveLayout14(true);return}break;
case'layoutCancel14':askCancel14();return;
case'layoutDiscard14':leaveLayout14(false);return;
case'profileNew':dlg10('Criar perfil',field10('newProfileName14','Nome','')+'<label class="v4input">Plataforma'+select10('newProfileSys14',systems.map(s=>s.id),originalSystem14())+'</label>'+note10('O perfil será editado separadamente; não será aplicado automaticamente.'),'<button data-act="dismiss">Cancelar</button><button data-act="profileCreate14">Criar</button>');$('#newProfileSys14').innerHTML=platformOptions17(originalSystem14());return;
case'profileCreate14':{let n=$('#newProfileName14').value.trim(),sys=$('#newProfileSys14').value;if(!n||['__proto__','constructor','prototype'].includes(n)||Object.prototype.hasOwnProperty.call(V4.profiles[scopeKey4()]||{},n)){toast('Nome vazio ou já existente');return}if(scope4==='console'&&sys!==originalSystem14()||scope4==='game'&&sys!==selected?.system){toast('Escolha a plataforma desta configuração');return}openProfile14(null,sys,n);return}
case'profileOpen':profileOpen14(v);return;
case'profileRename':openProfile14(v);if(profileDraft14)act('profileName14');return;
case'profileEdit14':openProfile14(v);return;
case'profileName14':dlg10('Nome do perfil',field10('pName14','Nome',profileDraft14.name),'<button data-act="dismiss">Cancelar</button><button data-act="profileNameSave14">Salvar</button>');return;
case'profileNameSave14':{let n=$('#pName14').value.trim();if(!n||['__proto__','constructor','prototype'].includes(n)){toast('Nome inválido');return}profileDraft14.name=n;profileDraft14.dirty=true;modal=null;render();return}
case'profileSystemInfo14':dlg10('Plataforma',note10('A plataforma é definida ao criar o perfil. Crie outro perfil para um console diferente.'));return;
case'profileLayout14':{let p=profileDraft14,sys=p.system,key='layout:'+scopeKey4()+'|'+sys;layoutTx14={...snapshot14(key,sys),profile:true};V4.configs[key]=clone14(p.data.layout);V4.controlStyles[key.slice(7)]=clone14(p.data.styles);oldAct14('editor');return}
case'profileMapping14':profileMapDialog14();return;
case'profileBind14':profileBind14(v);return;
case'profileBindSave14':{let p=profileDraft14,k=p.scope+'|'+profilePlayer14+'|'+v,values=[...new Set($('#profileBinding14').value.split(',').map(x=>x.trim()).filter(Boolean))];if(values.length)p.data.mappings[k]=values;else{delete p.data.mappings[k];delete p.data.mappings['universal|'+profilePlayer14+'|'+v]}p.dirty=true;profileMapDialog14();return}
case'profileCombos14':profileCombos14();return;
case'profileComboEdit14':profileComboForm14(Number(v));return;
case'profileComboDelete14':profileDraft14.data.combos.splice(Number(v),1);profileDraft14.dirty=true;profileCombos14();return;
case'profileComboSave14':{let target=$('#pTarget14').value,inputs=Array.from({length:6},(_,j)=>$('#pInput14_'+j).value).filter(Boolean);if(!target||inputs.length<2){toast('Escolha o ativador e dois ou mais comandos');return}let c={target,inputs,mode:$('#pMode14').value,delay:Math.max(0,Math.min(1000,Number($('#pDelay14').value)||0))};if(Number(v)<0)profileDraft14.data.combos.push(c);else profileDraft14.data.combos[Number(v)]=c;profileDraft14.dirty=true;profileCombos14();return}
case'profileAppearance14':profileAppearance14();return;
case'profileAppearanceSave14':{let p=profileDraft14;for(let [key,el] of [['Estilo de botões','pColor14'],['Modelo de joystick','pStick14'],['Modelo de direcional','pDir14']]){let v=$('#'+el).value;if(v==='Herdar')delete p.data.appearance[key];else p.data.appearance[key]=v}p.dirty=true;modal=null;render();return}
case'profileSaveEdit14':{let p=profileDraft14;if(!p)return;let all=V4.profiles[p.scope]??={},order=orderedNames14(p.scope);if(p.name!==p.original&&Object.prototype.hasOwnProperty.call(all,p.name)){toast('Já existe um perfil com esse nome');return}if(p.original&&p.original!==p.name){delete all[p.original];order=order.map(n=>n===p.original?p.name:n);if(V4.activeProfiles[p.scope]===p.original)V4.activeProfiles[p.scope]=p.name}all[p.name]={...clone14(p.data),system:p.system,time:Date.now()};if(!order.includes(p.name))order.push(p.name);V4.profileOrder[p.scope]=order;profileDraft14=null;modal=null;previousBack14();save();toast('Perfil salvo');return}
case'profileCancel14':back();return;
case'profileDiscard14':profileDraft14=null;modal=null;previousBack14();return;
case'profileApply':applyProfile14(v);return;
case'profileMove14':{let i=v.indexOf('|'),dir=v.slice(0,i),n=v.slice(i+1),k=scopeKey4(),a=orderedNames14(k),j=a.indexOf(n),next=j+(dir==='up'?-1:1);if(j>=0&&next>=0&&next<a.length){[a[j],a[next]]=[a[next],a[j]];V4.profileOrder[k]=a;save();render()}return}
case'profileDeleteAsk14':dlg10('Excluir perfil?',note10(v),'<button data-act="dismiss">Cancelar</button><button data-act="profileDelete:'+esc(v)+'">Excluir</button>');return;
case'profileDelete':if(V4.activeProfiles[scopeKey4()]===v)delete V4.activeProfiles[scopeKey4()];break;
case'drawerHome14':case'drawerGames14':page='home';stack=[];category=null;manufacturer=null;selected=null;modal=null;tab=cmd==='drawerHome14'?'Início':'Todos';render();return;
}oldAct14(a)};


// V15 — adaptação de tela, orientação e navegação espacial por controle.
const portraitSystems15=new Set(['nds','3ds','j2me']);
let ownFullscreen15=false,rotationPending15=false,rotationAttempt15=0,gameView15=false,locked15=false,focusMode15=false,focusEl15=null,focusKey15='',padLast15={},navLast15=0,lastDir15='',orientationPromptDismiss15=false;
function orientation15(){let v=prefValue4('Orientação do layout','Automática','Aparência dos controles');if(v==='Automática')v=prefValue4('Orientação da tela','Automática','Vídeo');return v==='Retrato'?'portrait':v==='Paisagem'?'landscape':portraitSystems15.has(system4())?'portrait':'landscape'}
// BEGIN Android display bridge
function nativeTv92(bridge){try{return bridge?.isTelevision()===true}catch{return false}}
function nativeOrientation92(bridge,value){
  if(!bridge||!['portrait','landscape','auto'].includes(value))return false;
  try{bridge.orientation(value);return true}catch{return false}
}
function installNativeBack92(target,handler){target.ForjaNativeBack92=()=>handler()}
function nativeCanRotate93(bridge){try{return !bridge||bridge.canRotate()!==false}catch{return true}}
function nativeDisplayRequest93(bridge,value,previous){
  if(!bridge||!['portrait','landscape','auto'].includes(value))return previous;
  if(previous===value)return previous;
  return nativeOrientation92(bridge,value)?value:previous;
}
// END Android display bridge
let lastNativeDisplay93=null;
function syncNativeDisplay93(value){lastNativeDisplay93=nativeDisplayRequest93(window.ForjaDisplay92,value,lastNativeDisplay93);return lastNativeDisplay93===value}
window.ForjaNativeDisplayChanged93=()=>{orientationPromptDismiss15=false;adapt15();ensureFocus15()};
function currentOrientation15(){return innerWidth>=innerHeight?'landscape':'portrait'}
function inGame15(){return page==='game'||page==='editor'}
function isTouch15(){return (navigator.maxTouchPoints||0)>0&&matchMedia('(pointer: coarse)').matches}
function tv15(){return nativeTv92(window.ForjaDisplay92)||!!prefs['global|Configurações|Modo TV']||!!prefValue4('Modo TV',false,'Configurações')}
async function lockOrientation15(){if(!inGame15()||rotationPending15)return;if(syncNativeDisplay93(orientation15())){orientationPromptDismiss15=false;adapt15();return}let wanted=orientation15(),attempt=++rotationAttempt15;rotationPending15=true;orientationPromptDismiss15=false;try{if(!document.fullscreenElement&&document.documentElement.requestFullscreen&&isTouch15()){try{await document.documentElement.requestFullscreen({navigationUI:'hide'});if(document.fullscreenElement===document.documentElement)ownFullscreen15=true}catch(e){}}
if(attempt!==rotationAttempt15||!inGame15()){if(ownFullscreen15&&document.fullscreenElement){ownFullscreen15=false;await document.exitFullscreen().catch(()=>{})}return}
if(screen.orientation?.lock){try{await screen.orientation.lock(wanted);if(attempt!==rotationAttempt15||!inGame15()){screen.orientation.unlock?.();return}locked15=true}catch(e){locked15=false}}
}finally{rotationPending15=false;adapt15()}}
function releaseOrientation15(){syncNativeDisplay93('auto');rotationAttempt15++;if(locked15){try{screen.orientation?.unlock?.()}catch{}locked15=false}if(ownFullscreen15&&document.fullscreenElement){ownFullscreen15=false;document.exitFullscreen?.().catch(()=>{})}}
function aspect15(){let s=system4();return ['psp','wii','construct','tyrano','twine','html5','electron','flash','vn','rpgm'].includes(s)?16/9:s==='gb'||s==='gbc'?10/9:s==='gba'?3/2:s==='nds'?2/3:s==='3ds'?4/5:s==='j2me'?3/4:4/3}
function controlScale33(w,h,tv=false){let short=Math.max(1,Math.min(w,h)),long=Math.max(w,h);return Math.max(.30,Math.min(tv?2.1:1.8,short/360*Math.min(1.12,Math.max(.92,Math.sqrt(long/640)))))}
function controlRects33(entries,w,h,scale,custom=false,pulse=1.07){let pad=Math.min(5,w*.025,h*.025),out=entries.map(e=>{let size=Math.max(.1,e.size||1),bw=Math.max(1,e.bw),bh=Math.max(1,e.bh);let fit=Math.min(1,Math.max(.01,(w-2*pad)/(bw*scale*size*pulse)),Math.max(.01,(h-2*pad)/(bh*scale*size*pulse)));return {...e,fit,bw,bh,size,x:w*e.x/100,y:h*e.y/100}});
const clamp=e=>{let rx=Math.min(w/2,e.bw*e.size*scale*e.fit*pulse/2+pad),ry=Math.min(h/2,e.bh*e.size*scale*e.fit*pulse/2+pad);e.cx=Math.max(rx,Math.min(w-rx,e.x));e.cy=Math.max(ry,Math.min(h-ry,e.y))};
out.forEach(clamp);
if(!custom){for(let pass=0;pass<4;pass++){let changed=false;for(let i=0;i<out.length;i++)for(let j=i+1;j<out.length;j++){let a=out[i],b=out[j],dx=Math.abs(a.cx-b.cx),dy=Math.abs(a.cy-b.cy);let x=(a.bw*a.size*a.fit+b.bw*b.size*b.fit)*scale*pulse/2,y=(a.bh*a.size*a.fit+b.bh*b.size*b.fit)*scale*pulse/2;let f=Math.max((dx-3)/Math.max(1,x),(dy-3)/Math.max(1,y));if(f<.995){let k=Math.max(.15,f*.98);let af=Math.min(a.fit,Math.max(.42,a.fit*k)),bf=Math.min(b.fit,Math.max(.42,b.fit*k));if(af<a.fit||bf<b.fit){a.fit=af;b.fit=bf;clamp(a);clamp(b);changed=true}}}if(!changed)break}}
return out}
function fitControls33(z,w,h,scale){let style=getComputedStyle(document.documentElement),safe=n=>Math.max(0,parseFloat(style.getPropertyValue('--safe-'+n+'33'))||0),left=safe('left'),right=safe('right'),top=safe('top'),bottom=safe('bottom'),aw=Math.max(1,w-left-right),ah=Math.max(1,h-top-bottom);scale=controlScale33(aw,ah,tv15());z.style.setProperty('--device-scale15',String(scale));let layout=gameLayout(),byName=new Map(layout.map(e=>[e[0],e])),entries=[];for(let ctrl of z.querySelectorAll('.ctrl[data-control]')){let entry=byName.get(ctrl.dataset.control);if(!entry)continue;entries.push({ctrl,x:entry[1],y:entry[2],size:Number(ctrl.style.getPropertyValue('--size11'))||1,bw:parseFloat(ctrl.style.getPropertyValue('--width12'))||54,bh:parseFloat(ctrl.style.getPropertyValue('--height12'))||54})}let sys=system4(),custom=editMode||scopeChain29().some(k=>Array.isArray(V4.configs['layout:'+k+'|'+sys]))||Array.isArray(layouts[sys]),pulse=1.07;for(let e of controlRects33(entries,aw,ah,scale,custom,Math.max(1,pulse))){e.ctrl.style.setProperty('--fit33',String(e.fit));e.ctrl.style.left=(left+e.cx)/w*100+'%';e.ctrl.style.top=(top+e.cy)/h*100+'%'}}
function refreshControls33(){let z=$('#gamezone');if(z){let r=z.getBoundingClientRect();if(r.width&&r.height)fitControls33(z,r.width,r.height,controlScale33(r.width,r.height,tv15()))}}
function adapt15(){let root=document.documentElement,game=inGame15(),z=$('#gamezone'),tv=tv15();root.dataset.tv15=tv?'1':'0';root.dataset.nav15=focusMode15?'1':'0';root.dataset.wide15=innerWidth>=720?'1':'0';root.dataset.game15=game?'1':'0';if(!z)return;
let r=z.getBoundingClientRect(),w=r.width||innerWidth,h=r.height||innerHeight,ar=aspect15(),ratioChoice=prefValue4('Proporção da imagem','Automática','Vídeo');if(/16[:/]9/.test(ratioChoice))ar=16/9;else if(/4[:/]3/.test(ratioChoice))ar=4/3;
let fitW=Math.min(w,h*ar),fitH=fitW/ar;if(prefValue4('Modo de escala','Proporcional','Vídeo')==='Tela cheia'){fitW=w;fitH=h}z.style.setProperty('--screen-w15',fitW+'px');z.style.setProperty('--screen-h15',fitH+'px');let scale=controlScale33(w,h,tv);z.style.setProperty('--device-scale15',String(scale));z.dataset.orientation15=orientation15();
fitControls33(z,w,h,scale);
centerEditor27();
let notice=z.querySelector('.rotation15'),show=isTouch15()&&!tv&&nativeCanRotate93(window.ForjaDisplay92)&&currentOrientation15()!==orientation15()&&!orientationPromptDismiss15;if(show&&!notice){notice=document.createElement('div');notice.className='rotation15';notice.innerHTML='<span>Gire o dispositivo para '+(orientation15()==='landscape'?'paisagem':'retrato')+'.</span><button data-act="rotate15">Girar tela</button><button data-act="hideRotate15" aria-label="Dispensar aviso">'+I('close')+'</button>';z.appendChild(notice)}else if(!show&&notice)notice.remove()}
function visible15(e){if(!e||e.disabled||e.hidden||e.closest('[hidden]')||e.getAttribute('aria-hidden')==='true')return false;let r=e.getBoundingClientRect(),s=getComputedStyle(e);return r.width>1&&r.height>1&&s.visibility!=='hidden'&&s.display!=='none'}
let editMove34=false,selectEdit34=null;
const navSelector34='button:not([disabled]),input:not([type="hidden"]):not([type="file"]):not([disabled]),select:not([disabled]),textarea:not([disabled]),a[href],[tabindex="0"],[contenteditable="true"]';
function focusCandidates15(){let container=keyPanel32?.isConnected?keyPanel32:document.querySelector('.shade')||app;return [...container.querySelectorAll(navSelector34)].filter(e=>visible15(e)&&(!inGame15()||container!==app||editMode||!e.matches('.ctrl:not([data-act])')))}
function keyFor15(el){if(!el)return '';return el.dataset.key34||el.dataset.act||el.id||el.dataset.control||el.getAttribute('aria-label')||el.textContent.trim().slice(0,80)}
function setFocus15(el,scroll=true){if(!visible15(el))return;document.querySelectorAll('.focus15').forEach(e=>e.classList.remove('focus15'));focusEl15=el;focusKey15=keyFor15(el);el.classList.add('focus15');if(!editable32(el)&&!el.matches('select')){try{el.focus({preventScroll:true})}catch{el.focus()}}else if(document.activeElement!==el&&editable32(document.activeElement))document.activeElement.blur();if(scroll)el.scrollIntoView({block:'nearest',inline:'nearest',behavior:'instant'})}
function ensureFocus15(){if(!focusMode15&&!tv15())return;let c=focusCandidates15();if(!c.length)return;if(c.includes(focusEl15)){focusEl15.classList.add('focus15');return}let same=c.find(e=>keyFor15(e)===focusKey15),active=c.includes(document.activeElement)?document.activeElement:null;setFocus15(same||active||c[0],false)}
function enableNav15(){focusMode15=true;document.documentElement.dataset.nav15='1';document.documentElement.dataset.input34='nav';ensureFocus15()}
function activeGame34(){return page==='game'&&!editMode&&!modal&&!keyPanel32}
function moveEdit34(dir){let arr=currentLayout4(),i=arr.findIndex(x=>x[0]===selectedButton13);if(i<0){editMove34=false;return}let e=arr[i],dx=dir==='left'?-1:dir==='right'?1:0,dy=dir==='up'?-1:dir==='down'?1:0;e[1]=Math.max(0,Math.min(100,e[1]+dx*1.5));e[2]=Math.max(0,Math.min(100,e[2]+dy*1.5));refreshControls33();save()}
function changeSelect34(el,delta){let i=el.selectedIndex+delta;while(i>=0&&i<el.options.length&&el.options[i].disabled)i+=delta;if(i>=0&&i<el.options.length){el.selectedIndex=i;el.dispatchEvent(new Event('input',{bubbles:true}));el.dispatchEvent(new Event('change',{bubbles:true}))}}
function moveFocus15(dir){enableNav15();if(editMove34&&editMode&&!modal&&!keyPanel32){moveEdit34(dir);return}if(!editMode)editMove34=false;if(selectEdit34&&!selectEdit34.isConnected)selectEdit34=null;let c=focusCandidates15(),f=focusEl15;if(!f||!c.includes(f)){if(c.length)setFocus15(c[0]);return}if(f.type==='range'&&['left','right'].includes(dir)){let delta=dir==='right'?1:-1;f.value=Number(f.value)+delta*Number(f.step||1);f.dispatchEvent(new Event('input',{bubbles:true}));f.dispatchEvent(new Event('change',{bubbles:true}));return}if(f.matches('select')&&(selectEdit34===f||['left','right'].includes(dir))){changeSelect34(f,['right','down'].includes(dir)?1:-1);return}
let r=f.getBoundingClientRect(),cx=r.left+r.width/2,cy=r.top+r.height/2,best=null,score=Infinity;for(let e of c){if(e===f)continue;let b=e.getBoundingClientRect(),dx=b.left+b.width/2-cx,dy=b.top+b.height/2-cy,primary=dir==='left'?-dx:dir==='right'?dx:dir==='up'?-dy:dy,perp=dir==='left'||dir==='right'?Math.abs(dy):Math.abs(dx);if(primary<2)continue;let cost=primary+perp*2.7+(perp>primary*1.5?300:0);if(cost<score){score=cost;best=e}}if(best)setFocus15(best);else{let sc=f.closest('main,.dialog,.menu,.drawer,.add-rows13,.platform-list17');if(sc&&['up','down'].includes(dir))sc.scrollBy({top:(dir==='down'?1:-1)*Math.max(40,sc.clientHeight*.65),behavior:'instant'})}}
function confirm15(){enableNav15();let el=focusEl15;if(!el||!visible15(el))return;if(editMove34){editMove34=false;toast('Posição ajustada');return}if(editMode&&!modal&&el.matches('.ctrl[data-control]')){selectedButton13=el.dataset.control;applySelected13();editMove34=true;toast('Direcional move · confirmar termina');return}if(el.matches('select')){selectEdit34=selectEdit34===el?null:el;return}if(editable32(el)){if(el.id==='bindInput4'||el.id==='bindInput'){el.focus({preventScroll:true});return}rememberKeyTarget32(el);useKeyMode32(el);el.focus({preventScroll:true});if(!keyPanel32)keyboard10();ensureFocus15();return}if(el.matches('button,a,[data-act],input[type="checkbox"],input[type="radio"]')){el.click();ensureFocus15()}else el.focus()}
function backNav15(){if(window.closeCovers116?.())return;if(keyPanel32){closeKey32();ensureFocus15();return}if(selectEdit34){selectEdit34=null;return}if(editMove34){editMove34=false;toast('Posição ajustada');return}if(modal){act('dismiss')}else if(page==='game'){act('gamemenu')}else back()}
installNativeBack92(window,backNav15);
function scrollNav34(delta){let e=focusEl15?.closest('main,.dialog,.menu,.drawer')||document.querySelector('.shade .dialog,.shade .menu,.shade .drawer')||app.querySelector('main');if(e){e.scrollBy({top:delta*Math.max(50,e.clientHeight*.8),behavior:'instant'});let r=e.getBoundingClientRect(),c=focusCandidates15().filter(x=>{let b=x.getBoundingClientRect();return b.bottom>r.top&&b.top<r.bottom});if(c.length)setFocus15(delta>0?c[0]:c[c.length-1],false)}}
function sendInput34(detail){let z=$('#gamezone');if(z)z.dispatchEvent(new CustomEvent('forja:input',{bubbles:true,detail}))}
const arrows34={up:'↑',down:'↓',left:'←',right:'→'};
function gameCommand34(command,source='remote',pressed=true,id=''){sendInput34({command,source,pressed,id});if(isDemo20()){let k=source+':'+id+':'+command;if(pressed){demoState20.held.set(k,command);demoPress20(command)}else{demoState20.held.delete(k);updateDemo20(false)}}}
function remoteKey34(e){let k=e.key,c=e.keyCode||e.which;let dirs={ArrowUp:'up',Up:'up',ArrowDown:'down',Down:'down',ArrowLeft:'left',Left:'left',ArrowRight:'right',Right:'right'};if(dirs[k])return dirs[k];if(['Enter','OK','Select','Accept','NumpadEnter'].includes(k))return 'ok';if(['Escape','GoBack','BrowserBack','Back','Return','Exit','XF86Back'].includes(k))return 'back';if(['ContextMenu','Menu','GamepadStart'].includes(k))return 'menu';if(k==='PageUp')return 'prev';if(k==='PageDown')return 'next';if(!k||k==='Unidentified'||k==='Process'){return ({19:'up',20:'down',21:'left',22:'right',23:'ok',66:'ok',4:'back',461:'back',10009:'back',166:'back',82:'menu',37:'left',38:'up',39:'right',40:'down'})[c]||''}return ''}
document.addEventListener('keydown',e=>{if(e.defaultPrevented)return;if(window.ForjaPhysicalKey71?.(e,true)){e.preventDefault();e.stopImmediatePropagation();return}if(e.ctrlKey||e.altKey||e.metaKey)return;let k=remoteKey34(e);if(!k)return;let bind=$('#bindInput4')||$('#bindInput');if(bind&&document.activeElement===bind&&k!=='back'&&k!=='ok')return;if(editable32(e.target)&&!keyPanel32&&k!=='back')return;if(e.target.matches?.('select')&&!focusMode15&&k!=='back')return;e.preventDefault();e.stopImmediatePropagation();if(k==='back'){if(!e.repeat)backNav15();return}if(k==='menu'){if(!e.repeat&&page==='game')act('gamemenu');return}if(k==='prev'||k==='next'){scrollNav34(k==='prev'?-1:1);return}if(activeGame34()){let command=arrows34[k]||(k==='ok'?(isDemo20()?demoConfirm20():'Enter'):'');if(command)gameCommand34(command,'remote',true,e.code||e.key);return}if(k==='ok'){if(!e.repeat)confirm15()}else moveFocus15(k)},true);
document.addEventListener('keyup',e=>{if(window.ForjaPhysicalKey71?.(e,false)){e.preventDefault();e.stopImmediatePropagation();return}let k=remoteKey34(e);if(activeGame34()&&(arrows34[k]||k==='ok'))gameCommand34(arrows34[k]||(isDemo20()?demoConfirm20():'Enter'),'remote',false,e.code||e.key)},true);
document.addEventListener('focusin',e=>{if((focusMode15||tv15())&&focusCandidates15().includes(e.target)){document.querySelectorAll('.focus15').forEach(x=>x.classList.remove('focus15'));focusEl15=e.target;focusKey15=keyFor15(e.target);e.target.classList.add('focus15')}});
document.addEventListener('pointerdown',e=>{if(e.pointerType==='touch'||e.pointerType==='mouse'||e.pointerType==='pen'){focusMode15=false;editMove34=false;selectEdit34=null;cursorMode34=false;clearCursor34();document.documentElement.dataset.nav15='0';document.documentElement.dataset.input34=e.pointerType;document.querySelectorAll('.focus15').forEach(x=>x.classList.remove('focus15'))}},true);
document.addEventListener('pointermove',e=>{if(e.pointerType==='mouse'&&!e.buttons&&(e.movementX||e.movementY)){document.documentElement.dataset.input34='mouse';if(cursorMode34){cursorMode34=false;clearCursor34()}if(focusMode15){focusMode15=false;document.documentElement.dataset.nav15='0';document.querySelectorAll('.focus15').forEach(x=>x.classList.remove('focus15'))}}if(activeGame34()&&e.pointerType==='mouse'&&e.target.closest('.game-screen')){let r=e.target.closest('.game-screen').getBoundingClientRect();sendInput34({source:'mouse',type:'move',x:(e.clientX-r.left)/r.width,y:(e.clientY-r.top)/r.height})}},true);
document.addEventListener('wheel',e=>{if(activeGame34()&&e.target.closest('.game-screen'))sendInput34({source:'mouse',type:'wheel',deltaX:e.deltaX,deltaY:e.deltaY})},{passive:true});
document.addEventListener('contextmenu',e=>{if(e.target.closest('.ctrl,.game-screen')&&activeGame34()){e.preventDefault();return}if(e.target.closest('#app,.shade,.forja-key32')&&!editable32(e.target)){e.preventDefault();if(e.pointerType==='mouse'&&e.button===2&&!e.target.closest('.game-collection'))backNav15()}});
// BEGIN mouse state
function mouseRelease73(held,id,button){
  const released=[];
  for(const [key,v] of held){if((id==null||v.id===id)&&(button==null||v.button===button)){held.delete(key);released.push(v)}}
  return released;
}
// END mouse state
const mouseHeld73=new Map();
function clearMouse73(id,button){for(const v of mouseRelease73(mouseHeld73,id,button))sendInput34({source:'mouse',type:'pointerup',...v,pressed:false})}
document.addEventListener('pointerdown',e=>{
  if(!activeGame34()||e.pointerType!=='mouse'||!e.target.closest('.game-screen')||e.target.closest('button'))return;
  const id=e.pointerId,button=e.button,key=id+':'+button;
  if(mouseHeld73.has(key))return;
  mouseHeld73.set(key,{id,button});sendInput34({source:'mouse',type:'pointerdown',id,button,pressed:true});
},true);
document.addEventListener('pointerup',e=>{if(e.pointerType==='mouse')clearMouse73(e.pointerId,e.button)},true);
for(const type of ['pointercancel','lostpointercapture'])document.addEventListener(type,e=>clearMouse73(e.pointerId),true);
window.addEventListener('blur',()=>clearMouse73());
document.addEventListener('visibilitychange',()=>{if(document.hidden)clearMouse73()});
let cursorMode34=false,cursor34=null,cursorX34=innerWidth/2,cursorY34=innerHeight/2;
function clearCursor34(){cursor34?.remove();cursor34=null;document.querySelectorAll('.mouse-hover34').forEach(e=>e.classList.remove('mouse-hover34'))}
function cursorTarget34(){return document.elementFromPoint(cursorX34,cursorY34)?.closest(navSelector34)||null}
function moveCursor34(dx=0,dy=0){cursorX34=Math.max(5,Math.min(innerWidth-5,cursorX34+dx));cursorY34=Math.max(5,Math.min(innerHeight-5,cursorY34+dy));if(!cursor34){cursor34=document.createElement('div');cursor34.className='virtual-cursor34';cursor34.setAttribute('aria-hidden','true');document.body.append(cursor34)}cursor34.style.left=cursorX34+'px';cursor34.style.top=cursorY34+'px';document.documentElement.dataset.input34='virtualmouse';document.querySelectorAll('.mouse-hover34').forEach(e=>e.classList.remove('mouse-hover34'));cursorTarget34()?.classList.add('mouse-hover34')}
function toggleCursor34(){cursorMode34=!cursorMode34;focusMode15=false;document.documentElement.dataset.nav15='0';document.querySelectorAll('.focus15').forEach(e=>e.classList.remove('focus15'));if(cursorMode34){moveCursor34();toast('Mouse virtual · analógico move · A clica · B volta')}else{clearCursor34();enableNav15();toast('Navegação por direcional')}}
function clickCursor34(){let e=cursorTarget34();if(!e||!visible15(e))return;if(e.matches('select')){setFocus15(e);changeSelect34(e,1)}else if(e.type==='range'){let r=e.getBoundingClientRect(),min=Number(e.min)||0,max=Number(e.max)||100,step=Number(e.step)||1;e.value=min+Math.round((Math.max(0,Math.min(1,(cursorX34-r.left)/r.width))*(max-min))/step)*step;e.dispatchEvent(new Event('input',{bubbles:true}));e.dispatchEvent(new Event('change',{bubbles:true}))}else if(editable32(e)){rememberKeyTarget32(e);useKeyMode32(e);e.focus({preventScroll:true});if(!keyPanel32)keyboard10()}else if(editMode&&e.matches('.ctrl[data-control]')){selectedButton13=e.dataset.control;applySelected13()}else e.click();moveCursor34()}
// V50: cada controle físico tem um jogador próprio; Start pertence ao jogo.
// BEGIN native gamepad snapshot
function normalizePads69(rows){
  if(!Array.isArray(rows))return [];
  const seen=new Set();
  return rows.filter(p=>p&&Number.isSafeInteger(p.index)&&p.index>=0&&!seen.has(p.index)&&(seen.add(p.index),true)&&typeof p.id==='string'&&Array.isArray(p.buttons)&&p.buttons.length===17&&Array.isArray(p.axes)&&p.axes.length===4).slice(0,16).map(p=>({index:p.index,id:p.id.slice(0,256),descriptor:typeof p.descriptor==='string'?p.descriptor.slice(0,256):'',connected:true,buttons:p.buttons.map(b=>({pressed:b?.pressed===true,value:Number.isFinite(b?.value)?Math.max(0,Math.min(1,b.value)):0})),axes:p.axes.map(v=>Number.isFinite(v)?Math.max(-1,Math.min(1,v)):0)})).sort((a,b)=>a.index-b.index);
}
// END native gamepad snapshot
let nativePads69=null;
window.ForjaNativePads69=function(rows){nativePads69=normalizePads69(rows);syncPadTimer15();readPad15()};
function connectedPads50(){if(nativePads69!==null)return nativePads69;try{return Array.from(navigator.getGamepads?.()||[]).filter(p=>p&&p.connected!==false).sort((a,b)=>a.index-b.index)}catch{return []}}
// BEGIN multiplayer stable assignment
function padId50(p){return p.descriptor?'android|'+p.descriptor+'|'+p.index:String(p.index)+'|'+String(p.id||'')}
function assignPads74(pads,cfg,prior,ambiguous){
  const result=new Map(),used=new Set(),ids=new Map(pads.map(p=>[padId50(p),p]));
  for(const p of pads)if(p.descriptor&&pads.filter(q=>q.descriptor===p.descriptor).length>1)ambiguous.add(p.descriptor);
  const reserved=new Set();
  for(let n=1;n<=4;n++){
    const v=cfg[n];if(!v||v==='off')continue;
    let p=ids.get(v);
    if(!p){const candidates=pads.filter(q=>q.descriptor&&v==='android|'+q.descriptor);if(candidates.length===1&&!ambiguous.has(candidates[0].descriptor))p=candidates[0];else for(const q of candidates)reserved.add(q.index)}
    if(p&&!result.has(p.index)){result.set(p.index,n);used.add(n)}
  }
  for(const p of pads){if(result.has(p.index)||reserved.has(p.index))continue;const n=prior.get(padId50(p));if(n>=1&&n<=4&&!cfg[n]&&!used.has(n)){result.set(p.index,n);used.add(n)}}
  for(const p of pads){if(result.has(p.index)||reserved.has(p.index))continue;const n=[1,2,3,4].find(n=>!used.has(n)&&!cfg[n]);if(n){result.set(p.index,n);used.add(n)}}
  return result;
}
// END multiplayer stable assignment
const autoPads74=new Map(),ambiguousPads74=new Set();
function padLinks50(pads){const result=assignPads74(pads,prefs['physical.players50']||{},autoPads74,ambiguousPads74);if(!document.hidden){autoPads74.clear();for(const p of pads){const n=result.get(p.index);if(n)autoPads74.set(padId50(p),n)}}return result}
function buttonBinding50(b,player){let u=F11.universal,by=u?.byPlayer?.[player],v=by&&Object.prototype.hasOwnProperty.call(by,b)?by[b]:player==='Jogador 1'?u?.values?.[b]:undefined;if(u?.active&&v!==undefined)return {value:v,source:'Universal'};return localMap29(b,player)}
function matchesPad50(v,index){return (Array.isArray(v)?v:[v]).some(x=>String(x).toLowerCase()==='button '+index)}
function padCommands34(index,n=1){let sys=system4(),player='Jogador '+n,old=mapMode4;mapMode4='buttons';let list;try{list=buttons().filter(b=>!['Menu','Captura','Ocultar','Teclado'].includes(b))}finally{mapMode4=old}let matches=list.filter(b=>matchesPad50(buttonBinding50(b,player).value,index));if(matches.length)return matches;let ps=['ps1','ps2','psp'].includes(sys),d={0:ps?'×':'A',1:ps?'○':'B',2:ps?'□':'X',3:ps?'△':'Y',4:ps&&sys!=='psp'?'L1':'L',5:ps&&sys!=='psp'?'R1':'R',6:sys==='3ds'?'ZL':ps&&sys!=='psp'?'L2':'Z',7:sys==='3ds'?'ZR':ps&&sys!=='psp'?'R2':'R',8:'Select',9:'Start',10:'L3',11:'R3',12:'↑',13:'↓',14:'←',15:'→'};if(sys==='ms'||sys==='gg'){d[0]='1';d[1]='2';d[9]=sys==='ms'?'Pausa':'Start'}if(['2600','atari','7800'].includes(sys)){d[0]=sys==='7800'?'Fire 1':'Fire';d[1]='Fire 2'}if(sys==='pce'){d[0]='II';d[1]='I';d[9]='Run'}if(sys==='arcade'){d[8]='Coin'}if(sys==='coleco'){d[0]='Fire L';d[1]='Fire R'}if(sys==='vn'||sys==='rpgm'){d[0]='Enter';d[1]='Escape'}let b=d[index];return b&&list.includes(b)&&!buttonBinding50(b,player).source?[b]:[]}
function menuButton50(i){let b=localMap29('Menu do jogo','Funções do emulador');return b.source?matchesPad50(b.value,i):i===16}
function emitPad50(p,n,b,pressed){sendInput34({source:'gamepad',id:p,player:n,command:b,pressed})}
// BEGIN gamepad release state
function padReleaseEvents75(id,state){if(!state||!state.player)return [];const base={source:'gamepad',id,player:state.player},events=(state.held||[]).map(command=>({...base,command,pressed:false}));if(state.axesCount)events.push({...base,type:'axes',axes:Array(state.axesCount).fill(0)});events.push({...base,type:'cancel-device'});return events}
// END gamepad release state
function releasePad75(id,state){for(const e of padReleaseEvents75(id,state))sendInput34(e);state.held=[];state.axesCount=0}
function readPad15(){let pads=document.hidden?[]:connectedPads50(),links=padLinks50(pads),now=performance.now(),present=new Set();for(let p of pads){let n=links.get(p.index),down=p.buttons.map(b=>!!b.pressed),old=padLast15[p.index]||{down:[],d:'',at:0,held:[],player:n},edge=i=>down[i]&&!old.down[i],d=down[12]?'up':down[13]?'down':down[14]?'left':down[15]?'right':Math.abs(p.axes[0]||0)>.6?(p.axes[0]>0?'right':'left'):Math.abs(p.axes[1]||0)>.6?(p.axes[1]>0?'down':'up'):'',next={down,d,at:old.at,held:[],player:n,axesCount:0};present.add(p.index);if(old.player!==n)releasePad75(p.index,old);let bind=$('#bindInput4')||$('#bindInput');if(bind&&document.activeElement===bind){releasePad75(p.index,old);let target=/^Jogador ([1-4])$/.exec(mappingTitle),i=down.findIndex((v,i)=>v&&!old.down[i]);if(i>=0&&(!target||Number(target[1])===n)){bind.value='Button '+i;bind.dispatchEvent(new Event('input',{bubbles:true}));enableNav15();let add=document.querySelector('[data-act="bindAdd"],[data-act="bindconfirm"]');if(add)setFocus15(add)}padLast15[p.index]=next;continue}
if(n===1&&page==='game'&&!editMode&&down.some((v,i)=>edge(i)&&menuButton50(i))){releasePad75(p.index,old);if(keyPanel32)closeKey32();if(modal?.type==='gamemenu'){modal=null;render()}else act('gamemenu');padLast15[p.index]=next;continue}
if(activeGame34()&&n){clearCursor34();let held=new Set();for(let i=0;i<down.length;i++)if(down[i]&&!(n===1&&menuButton50(i)))for(let b of padCommands34(i,n))held.add(b);for(let b of held)if(!old.held.includes(b))emitPad50(p.index,n,b,true);for(let b of old.held)if(!held.has(b))emitPad50(p.index,n,b,false);next.held=[...held];next.axesCount=p.axes.length;sendInput34({source:'gamepad',type:'axes',id:p.index,player:n,axes:Array.from(p.axes)})}
else{if(old.held.length||old.axesCount)releasePad75(p.index,old);if(n===1){if(edge(8))toggleCursor34();if(cursorMode34){let x=p.axes[0]||0,y=p.axes[1]||0;if(Math.abs(x)<.18)x=0;if(Math.abs(y)<.18)y=0;if(d&&!x&&!y){x=d==='right'?1:d==='left'?-1:0;y=d==='down'?1:d==='up'?-1:0}moveCursor34(x*17,y*17);if(edge(0))clickCursor34();if(edge(1))backNav15()}else{if(d&&(d!==old.d||now-old.at>210)){moveFocus15(d);next.at=now}if(edge(0))confirm15();if(edge(1))backNav15()}if(edge(4))scrollNav34(-1);if(edge(5))scrollNav34(1)}}padLast15[p.index]=next}
for(let i of Object.keys(padLast15))if(!present.has(Number(i))){releasePad75(Number(i),padLast15[i]);delete padLast15[i]}if(!pads.length&&cursorMode34){cursorMode34=false;clearCursor34()}}
let padTimer15=null;
function syncPadTimer15(){
  const active=!document.hidden&&(nativePads69===null||nativePads69.length>0);
  if(!active&&padTimer15!==null){clearInterval(padTimer15);padTimer15=null}
  if(active&&padTimer15===null)padTimer15=setInterval(readPad15,65);
}
document.addEventListener('visibilitychange',syncPadTimer15);
syncPadTimer15();
const oldRender15=render;render=function(){oldRender15();let game=gameSession24();if(game&&!gameView15)orientationPromptDismiss15=false;if(window.ForjaDisplay92&&inGame15())syncNativeDisplay93(orientation15());if(!game&&gameView15)releaseOrientation15();gameView15=game;adapt15();ensureFocus15()};
const oldModal15=renderModal;renderModal=function(){oldModal15();ensureFocus15()};
const oldAct15=act;act=function(a){let cmd=a.split(':')[0],wasGame=inGame15();if(cmd==='rotate15'){lockOrientation15();return}if(cmd==='hideRotate15'){orientationPromptDismiss15=true;adapt15();return}oldAct15(a);if(inGame15()&&(!wasGame||['play','editor','profileLayout14'].includes(cmd))&&isTouch15()){lockOrientation15()}};
window.addEventListener('resize',()=>{adapt15();ensureFocus15()});screen.orientation?.addEventListener?.('change',()=>{orientationPromptDismiss15=false;adapt15()});document.addEventListener('fullscreenchange',()=>{if(!document.fullscreenElement)ownFullscreen15=false;adapt15()});
let orientationRow15=settingsData['Aparência dos controles'][0][1].find(x=>x[0]==='Orientação do layout');if(orientationRow15)orientationRow15[2]='Usada ao abrir o jogo e editar controles; automática por plataforma';
settingsData['Aparência'][0][1].push(['Navegação por controle físico','game','Direcional, gamepad, controle de TV e mouse','tvHelp15']);
const actHelp15=act;act=function(a){if(a==='tvHelp15'){dlg10('Navegação por controle físico',note10('Direcional ou analógico: mover foco. A/OK: confirmar. B/Voltar: retornar. Start: abrir menu do jogo. Select: alternar mouse virtual nos menus. L/R: rolar página. Controle remoto: setas, OK e Voltar. Mouse: clique, roda e botão direito para voltar nos menus. O navegador precisa reconhecer os dispositivos.'));return}actHelp15(a)};


// V16 — catálogo de plataformas, sem seleção pública de núcleos.
const oldTitle16=title;title=function(){return page==='Configurações do núcleo'?'Configurações do console':oldTitle16()};
settingsData['Configurações do núcleo']=settingsData['Configurações do núcleo'].map(([g,rows])=>[g==='Núcleo'?'Emulação e compatibilidade':g,rows]);
delete settingsData['Gerenciar núcleos'];
const oldAct16=act;act=function(a){let cmd=a.split(':')[0];if(['cores','core','coreselect','defaultcores','defaultcorepick','defaultcoresave'].includes(cmd)||a==='page:Gerenciar núcleos'){if(category||selected)oldAct16('consoleconfig');else oldAct16('settings');return}oldAct16(a)};


// V17: navegação direta, seletores visuais e plataformas agrupadas.
function browsing17(){return ['home','manufacturer','category','library','browser'].includes(page)}
function rootPage17(){return ['home','manufacturer','category','library','browser','profiles','Configurações'].includes(page)}
function homeJump17(t='Início'){if(editMode||page==='profileEdit14')return;page='home';tab=t;manufacturer=null;category=null;selected=null;selectedCore=null;scope4='global';chosenConsole4=null;search='';searching=false;stack=[];modal=null;render()}
function tabs17(){let active=page==='library'?'Todos':page==='manufacturer'?'Início':page==='category'?(tab==='Consoles'?'Consoles':'Início'):tab;return '<div class="tabs nav-tabs17" aria-label="Navegação da biblioteca">'+tabs.map(t=>'<button data-act="tab:'+esc(t)+'" class="'+(t===active?'active':'')+'" '+(t===active?'aria-current="page"':'')+'>'+esc(t)+'</button>').join('')+'</div>'}
top=function(){let isHome=page==='home',canJump=page!=='profileEdit14';return '<header class="toolbar toolbar17">'+(isHome?'':icon('back','back','Voltar'))+(searching?'<input id="search" class="search" placeholder="Pesquisar..." value="'+esc(search)+'" autocomplete="off">':isHome?'<h1><button class="wordmark17" data-act="home17" aria-label="Forja: voltar ao início">Forja: Emulador</button></h1>':'<h1>'+esc(title())+'</h1>'+(canJump?'<button class="compact-brand17" data-act="home17" aria-label="Forja: voltar ao início">Forja</button>':''))+(browsing17()?icon(searching?'close':'search',searching?'endsearch':'search','Pesquisar'):'')+(['home','manufacturer','category','library'].includes(page)?icon('add','add','Adicionar jogos'):'')+icon('more','more','Mais opções')+'</header>'};
bottom=function(){return '<nav class="bottom bottom17" aria-label="Atalhos principais">'+[['settings','Configurações','navSettings17',page==='Configurações'],['game','Perfis','navProfiles17',page==='profiles'],['folder','Arquivos','navFiles17',page==='browser']].map(([i,t,a,on])=>'<button data-act="'+a+'" '+(on?'class="active17" aria-current="page"':'')+' title="'+esc(t==='Perfis'?'Perfis de controle':t)+'">'+I(i)+esc(t)+'</button>').join('')+'</nav>'};
home=function(){let content=tab==='Início'?brandGrid():tab==='Consoles'?catGrid():listGames(tab==='Favoritos'?games.filter(g=>g.favorite):tab==='Histórico'?games.filter(g=>g.last):games);return tabs17()+'<main>'+content+'</main>'+bottom()};
function navigateRoot17(dest){if(editMode||page==='profileEdit14')return;modal=null;searching=false;search='';stack=page==='home'?[]:[{page:'home',manufacturer:null,category:null,selected:null,selectedCore:null,tab:'Início',scope4:'global'}];manufacturer=null;category=null;selected=null;selectedCore=null;scope4='global';chosenConsole4=null;page=dest;render()}
function platformGroups17(){let rank=b=>{let i=brandOrder.indexOf(b);return i<0?999:i};return [...new Set(systems.map(s=>s.brand))].sort((a,b)=>rank(a)-rank(b)||brandName(a).localeCompare(brandName(b),'pt-BR')).map(b=>[b,systems.filter(s=>s.brand===b).sort((a,c)=>a.name.localeCompare(c.name,'pt-BR'))])}
function platformOptions17(value){return displayGroups156().map(([b,ss])=>'<optgroup label="'+esc(brandName(b))+'">'+ss.map(s=>'<option value="'+esc(s.id)+'" '+(s.id===value?'selected':'')+'>'+esc(platform156(s))+'</option>').join('')+'</optgroup>').join('')}
let platformQuery17='';
function platformRows17(mode,q=''){let text=q.trim().toLocaleLowerCase('pt-BR');return (mode==='filter'&&!text?'<button class="pref platform-any17" data-act="filterAll17">'+I('grid')+'<span class="info"><strong>Todas as plataformas</strong></span></button>':'')+displayGroups156().map(([b,all])=>{let ss=all.filter(s=>(brandName(b)+' ' +platform156(s)+' '+s.id).toLocaleLowerCase('pt-BR').includes(text));return ss.length?'<section class="platform-group17"><h3>'+esc(brandName(b))+'</h3>'+ss.map(s=>'<button class="platform-row17" data-act="'+(mode==='filter'?'filterPlatform17:':'v4console:')+esc(s.id)+'"><span class="platform-icon17">'+I(b==='PC'?'screen':b==='Celular'?'phone':'game')+'</span><span>'+esc(platform156(s))+'</span>'+(mode==='console'&&scope4==='console'&&system4()===s.id?'<span class="platform-selected17">'+I('check')+'</span>':I('chev'))+'</button>').join('')+'</section>':''}).join('')||note10('Nenhuma plataforma encontrada.') }
function platformDialog17(mode){platformQuery17='';dlg10(mode==='filter'?'Filtrar por plataforma':'Escolher console ou plataforma','<div class="platform-picker17"><input id="platformQuery17" class="field" placeholder="Pesquisar fabricante ou console" autocomplete="off"><div id="platformRows17" class="platform-list17">'+platformRows17(mode)+'</div></div>');let input=$('#platformQuery17');if(input)input.oninput=()=>{platformQuery17=input.value;$('#platformRows17').innerHTML=platformRows17(mode,platformQuery17)}}
function viewPreview17(mode){let isGrid=mode.startsWith('Grade'),size=mode.endsWith('grande')?'large':mode.endsWith('pequena')?'small':'medium';if(isGrid){let cols=size==='large'?2:size==='medium'?3:4,rows=size==='large'?2:size==='medium'?2:3;return '<span class="view-mini17 grid-mini17" style="--mini-cols17:'+cols+'">'+Array.from({length:cols*rows},()=>'<i><b></b><em></em></i>').join('')+'</span>'}let n=size==='large'?2:size==='medium'?3:4;return '<span class="view-mini17 list-mini17 '+size+'">'+Array.from({length:n},()=>'<i><b></b><span><em></em><em></em></span></i>').join('')+'</span>'}
let viewDraft17='';
function viewDialog17(){viewDraft17=viewMode();dlg10('Visualização','<div class="view-options17">'+['Lista','Grade'].map(g=>'<div class="view-section17"><h3>'+g+'</h3><div class="view-grid17">'+viewModes.filter(v=>v.startsWith(g)).map(v=>'<button data-act="viewPick17:'+esc(v)+'" class="view-option17 '+(v===viewDraft17?'selected17':'')+'" aria-pressed="'+(v===viewDraft17)+'">'+viewPreview17(v)+'<span>'+esc(v.split(' ')[1].replace(/^./,c=>c.toUpperCase()))+'</span><i class="radio17"></i></button>').join('')+'</div></div>').join('')+'</div><div class="view-note17">A preferência é salva separadamente nesta tela.</div>','<button data-act="dismiss">Cancelar</button><button data-act="viewApply17">Aplicar</button>')}
function updateViewSelection17(){document.querySelectorAll('.view-option17').forEach(e=>{let on=e.dataset.act==='viewPick17:'+viewDraft17;e.classList.toggle('selected17',on);e.setAttribute('aria-pressed',String(on))})}
const sortLabels17={default:'Ordem padrão',name:'Nome',platform:'Plataforma',size:'Tamanho do arquivo',recent:'Último acesso',plays:'Quantidade de vezes jogado',count:'Quantidade de jogos'};
const sortSub17={default:'Organização original da biblioteca',name:'Ordem alfabética',platform:'Nome da plataforma',size:'Tamanho registrado ao importar',recent:'Data da última sessão registrada',plays:'Total de sessões iniciadas',count:'Total na biblioteca'};
let sortDraft17=null;
function sortContext17(){return page==='home'&&tab==='Início'?'brands':(page==='home'&&tab==='Consoles'||page==='manufacturer')?'platforms':'games'}
function sortFields17(){return sortContext17()==='games'?['name','platform','size','recent','plays']:['default','name','count']}
function sortState17(){let saved=prefs['sort17.'+viewKey()];if(saved&&sortFields17().includes(saved.field)&&['asc','desc'].includes(saved.direction))return saved;
if(sortContext17()!=='games')return {field:'default',direction:'asc',original:true};if(page==='home'&&tab==='Histórico')return {field:'recent',direction:'desc'};return sort==='Nome (Z–A)'?{field:'name',direction:'desc'}:sort==='Recentes'?{field:'recent',direction:'desc'}:sort==='Mais jogados'?{field:'plays',direction:'desc'}:{field:'name',direction:'asc'}}
function sortDirectionLabels17(f){return f==='default'?['Padrão','Invertida']:f==='name'||f==='platform'?['A → Z','Z → A']:f==='recent'?['Mais antigos','Mais recentes']:f==='plays'||f==='count'?['Menor quantidade','Maior quantidade']:['Menor tamanho','Maior tamanho']}
function sortBody17(){let lab=sortDirectionLabels17(sortDraft17.field);return '<div class="sort-options17"><h3>Ordenar por</h3>'+sortFields17().map(f=>'<button class="sort-row17 '+(f===sortDraft17.field?'selected17':'')+'" data-act="sortField17:'+f+'" aria-pressed="'+(f===sortDraft17.field)+'"><i class="radio17"></i><span><strong>'+esc(sortLabels17[f])+'</strong><small>'+esc(sortSub17[f])+'</small></span></button>').join('')+'<h3>Direção</h3><div class="direction17">'+['asc','desc'].map((d,i)=>'<button class="'+(d===sortDraft17.direction?'selected17':'')+'" data-act="sortDir17:'+d+'" aria-pressed="'+(d===sortDraft17.direction)+'"><span class="sort-arrow17">'+(i?'↓':'↑')+'</span>'+esc(lab[i])+'</button>').join('')+'</div></div>'}
function sortDialog17(){sortDraft17={...sortState17()};dlg10('Ordenar','<div id="sortBody17">'+sortBody17()+'</div>','<button data-act="dismiss">Cancelar</button><button data-act="sortApply17">Aplicar</button>')}
function refreshSort17(){let e=$('#sortBody17');if(e)e.innerHTML=sortBody17()}
function compare17(a,b,st){let d=typeof a==='number'&&typeof b==='number'?a-b:String(a??'').localeCompare(String(b??''),'pt-BR',{numeric:true,sensitivity:'base'});return st.direction==='desc'?-d:d}
function sortGames17(gs){let st=sortState17();if(sortContext17()!=='games')st={field:'name',direction:'asc'};let value=g=>st.field==='platform'?(systems.find(s=>s.id===g.system)?.name||''):st.field==='size'?Number(g.size)||0:st.field==='recent'?Number(g.last)||0:st.field==='plays'?Number(g.playCount)||0:g.name;return gs.sort((a,b)=>compare17(value(a),value(b),st)||String(a.name).localeCompare(String(b.name),'pt-BR',{numeric:true}))}
const prevBrand17=brandGrid;brandGrid=function(){let html=prevBrand17(),st=sortState17();if(st.original)return html;return reorderCards17(html,st,'manufacturer:')};
const prevCat17=catGrid;catGrid=function(b=null){let html=prevCat17(b,!b&&page==='home'&&tab==='Consoles'),st=sortState17();if(st.original)return html;return reorderCards17(html,st,'category:')};
function reorderCards17(html,st,prefix){let tpl=document.createElement('template');tpl.innerHTML=html;let parent=tpl.content.firstElementChild;if(!parent)return html;let cards=[...parent.children];if(st.field==='default'){if(st.direction==='desc')cards.reverse();for(let c of cards)parent.appendChild(c);return parent.outerHTML}let key=e=>e.dataset.act?.slice(prefix.length),value=e=>{let k=key(e);return st.field==='name'?(prefix==='manufacturer:'?brandName(k):systems.find(s=>s.id===k)?.name||k):games.filter(g=>prefix==='manufacturer:'?group156(systems.find(s=>s.id===g.system)?.brand)===k:g.system===k).length};cards.sort((a,b)=>compare17(value(a),value(b),st));for(let c of cards)parent.appendChild(c);return parent.outerHTML}
const prevModal17=renderModal;renderModal=function(){if(modal?.type==='drawer'){modal=null;return}prevModal17();for(let sel of [$('#newProfileSys14'),$('#pcSystem10')])if(sel&&!sel.querySelector('optgroup')){let value=sel.value;sel.innerHTML=platformOptions17(value)}};
const prevRender17=render;render=function(){prevRender17();if(!rootPage17())return;let main=app.querySelector(':scope > main');if(['manufacturer','category','library'].includes(page)&&main&&!app.querySelector(':scope > .tabs'))main.insertAdjacentHTML('beforebegin',tabs17());if(!app.querySelector(':scope > .bottom'))app.insertAdjacentHTML('beforeend',bottom());ensureFocus15()};
const oldAct17=act;act=function(a){let [cmd,...rest]=a.split(':'),v=rest.join(':');switch(cmd){
case'home17':case'drawer':homeJump17();return;
case'tab':if(tabs.includes(v)){homeJump17(v);return}break;
case'navSettings17':navigateRoot17('Configurações');return;
case'navLibrary17':navigateRoot17('library');return;
case'navProfiles17':navigateRoot17('profiles');return;
case'navFiles17':navigateRoot17('browser');return;
case'viewmenu':viewDialog17();return;
case'viewPick17':if(viewModes.includes(v)){viewDraft17=v;updateViewSelection17()}return;
case'viewApply17':if(viewModes.includes(viewDraft17)){prefs['view.'+viewKey()]=viewDraft17;save();modal=null;render()}return;
case'sort':sortDialog17();return;
case'sortField17':if(sortDraft17&&sortFields17().includes(v)){sortDraft17.field=v;sortDraft17.direction=['recent','plays','count'].includes(v)?'desc':'asc';delete sortDraft17.original;refreshSort17()}return;
case'sortDir17':if(sortDraft17&&['asc','desc'].includes(v)){sortDraft17.direction=v;delete sortDraft17.original;refreshSort17()}return;
case'sortApply17':if(sortDraft17){prefs['sort17.'+viewKey()]={field:sortDraft17.field,direction:sortDraft17.direction};save();modal=null;render()}return;
case'v4scope':if(v==='console'){platformDialog17('console');return}break;
case'filter':platformDialog17('filter');return;
case'filterAll17':homeJump17('Todos');return;
case'filterPlatform17':modal=null;oldAct17('category:'+v);return;
case'profileNew':oldAct17(a);{let sel=$('#newProfileSys14');if(sel){let v=sel.value;sel.innerHTML=platformOptions17(v)}}return;
}oldAct17(a)};


// V18 — identidade visual original do Forja e barra contextual sem ações.
function librarySection18(){return ['home','manufacturer','category','library'].includes(page)}
function section18(){let label=title(),n=null;if(page==='home'){label=tab;if(tab==='Todos')n=games.length;else if(tab==='Favoritos')n=games.filter(g=>g.favorite).length;else if(tab==='Histórico')n=games.filter(g=>g.last).length}else if(page==='manufacturer'){label=brandName(manufacturer);let ids=new Set(systems.filter(s=>group156(s.brand)===group156(manufacturer)).map(s=>s.id));n=games.filter(g=>ids.has(g.system)).length}else if(page==='category'){label=(category==='android'?'Android antigo':systems.find(s=>s.id===category)?.name)||'Console';n=games.filter(g=>g.system===category).length}else if(page==='library'){label='Todos os jogos';n=games.length}return label+(n===null?'':' ('+n+')')}
const installedVersion114=(()=>{try{return window.ForjaDisplay92?.installedVersion?.()||''}catch(e){return ''}})();
top=function(){let root=(page==='home'||page==='library'),canSearch=browsing17(),left=root?icon('add','add','Adicionar jogos'):icon('back','back','Voltar'),word='<button class="forja-word18" data-act="home17" aria-label="Forja — voltar ao início"><svg style="display:block;width:4.5em;height:1.125em;max-width:100%" xmlns="http://www.w3.org/2000/svg" viewBox="520 124 611 241" fill="currentColor"><g transform="translate(0 480) scale(.1 -.1)"><path d="M6304 3479 c-48 -52 -78 -59 -241 -59 -98 0 -156 -5 -173 -13 -14 -7 -38 -37 -55 -68 -16 -30 -40 -69 -52 -85 l-21 -29 -81 87 c-46 49 -94 91 -112 97 -31 11 -33 10 -115 -77 -97 -101 -115 -129 -94 -142 9 -5 22 -2 38 11 32 25 36 24 52 -8 10 -21 15 -100 18 -298 3 -211 7 -276 19 -298 8 -16 12 -31 10 -34 -3 -2 -27 5 -52 16 -53 23 -92 26 -147 10 -45 -12 -50 -36 -10 -45 15 -3 34 -8 44 -10 9 -3 34 -24 56 -48 33 -36 43 -58 59 -122 16 -70 18 -121 17 -434 l-1 -356 -26 -49 c-14 -28 -59 -96 -101 -151 -42 -55 -76 -110 -76 -122 0 -29 6 -28 48 9 63 56 91 62 262 61 85 0 169 4 187 9 44 14 87 67 108 131 9 29 33 81 51 116 19 35 32 68 29 73 -9 14 -41 11 -56 -7 -18 -22 -64 -44 -94 -44 l-25 0 0 334 c0 184 3 341 6 350 5 13 25 16 118 16 74 0 118 4 129 13 9 7 23 45 32 92 9 44 26 105 36 135 31 84 33 100 17 100 -8 0 -25 -12 -39 -26 -40 -43 -78 -56 -174 -62 -69 -3 -95 -9 -110 -23 l-21 -18 3 192 c6 333 6 338 31 387 32 62 71 100 100 100 14 0 67 -13 119 -30 117 -37 190 -40 228 -7 21 18 32 46 55 145 16 67 36 135 45 152 33 63 8 81 -41 29z"/><path d="M9971 3502 c-8 -3 -34 -20 -57 -37 -53 -41 -134 -56 -281 -52 -81 2 -105 -1 -118 -14 -9 -9 -21 -52 -29 -105 -7 -50 -23 -112 -35 -138 -40 -91 -24 -99 56 -26 30 28 61 50 69 50 12 0 14 -42 14 -262 0 -247 1 -265 21 -297 11 -18 19 -37 17 -42 -2 -4 -23 1 -47 11 -49 23 -124 26 -160 7 -34 -17 -28 -29 22 -44 57 -17 110 -74 133 -145 15 -46 18 -104 22 -413 3 -316 1 -368 -14 -423 -22 -83 -66 -132 -118 -132 -93 0 -136 136 -135 430 0 95 5 125 34 193 4 9 3 17 -3 17 -5 0 -71 -41 -147 -92 l-137 -92 4 -151 c5 -193 21 -249 94 -321 64 -65 114 -91 202 -104 76 -12 125 -4 195 31 80 41 259 234 294 317 31 73 34 147 33 844 0 490 3 723 11 755 6 27 29 84 50 128 21 45 39 86 39 92 0 16 -12 21 -29 15z"/><path d="M7105 3420 c-57 -12 -121 -41 -241 -110 -131 -76 -175 -107 -244 -175 -70 -69 -109 -133 -162 -270 -41 -105 -43 -114 -41 -207 1 -54 -2 -98 -7 -98 -5 0 -31 14 -57 30 -33 21 -59 30 -89 30 -83 0 -99 -26 -34 -55 21 -10 51 -34 65 -54 22 -33 25 -47 25 -122 0 -145 48 -417 101 -570 60 -176 264 -453 363 -494 58 -25 107 -19 183 21 161 86 368 241 439 331 66 82 154 290 200 475 35 139 43 352 20 486 -26 147 -135 419 -222 552 -61 92 -150 198 -187 221 -34 20 -49 21 -112 9z m-177 -184 c53 -28 128 -124 245 -319 150 -247 205 -491 185 -822 -15 -248 -34 -314 -125 -435 -51 -68 -105 -110 -142 -110 -47 0 -110 42 -200 133 -103 105 -183 203 -211 256 -29 58 -49 147 -61 281 -20 222 1 399 86 693 50 175 88 275 117 312 22 29 64 33 106 11z"/><path d="M7899 3328 c-92 -97 -108 -123 -90 -141 8 -8 18 -4 36 13 24 23 26 23 43 7 15 -16 18 -53 25 -300 7 -213 12 -287 23 -304 21 -34 18 -35 -38 -13 -76 29 -179 23 -186 -11 -2 -10 12 -19 44 -27 58 -16 105 -63 129 -129 15 -41 19 -103 26 -428 4 -209 5 -396 2 -415 -7 -45 -49 -121 -129 -232 -79 -110 -89 -127 -76 -140 6 -6 22 1 45 21 64 57 96 64 267 63 85 0 169 4 187 9 44 14 87 66 108 131 10 29 31 79 46 110 16 32 29 64 29 73 0 23 -28 18 -62 -10 -33 -28 -75 -42 -88 -29 -5 5 -12 139 -16 298 -6 258 -9 291 -25 307 -17 17 -16 19 26 58 62 57 87 55 114 -9 35 -82 79 -205 147 -411 113 -347 122 -361 269 -471 92 -68 118 -71 150 -21 11 18 42 66 68 107 27 41 46 79 42 85 -9 16 -42 13 -49 -4 -8 -22 -33 -18 -50 8 -8 12 -38 90 -66 172 -29 83 -65 179 -80 215 -16 36 -54 138 -85 227 -82 238 -98 271 -140 289 -19 8 -35 18 -35 22 0 4 32 35 70 70 59 54 77 78 114 155 61 126 79 211 74 335 -5 140 -33 192 -148 285 -128 103 -168 127 -211 127 -35 0 -43 -7 -130 -105 -51 -58 -96 -105 -99 -105 -4 0 -20 30 -35 66 -35 83 -91 144 -130 144 -23 0 -46 -18 -116 -92z m468 -255 c56 -29 91 -79 104 -148 13 -69 6 -189 -16 -261 -27 -90 -208 -294 -262 -294 -16 0 -16 5 0 33 8 16 13 113 17 345 5 309 6 324 25 339 25 18 81 12 132 -14z"/><path d="M10462 3399 c-15 -9 -38 -29 -52 -44 -14 -15 -59 -53 -100 -85 -122 -94 -142 -128 -56 -95 30 12 57 15 81 11 33 -7 36 -10 31 -34 -3 -15 -24 -137 -46 -272 -31 -192 -38 -253 -30 -280 15 -52 10 -52 -80 0 -61 35 -176 20 -138 -18 7 -7 18 -12 24 -12 20 0 73 -49 91 -84 10 -19 18 -66 20 -121 5 -99 -7 -182 -83 -570 -56 -287 -56 -286 -262 -528 -11 -12 -12 -21 -5 -28 6 -6 23 1 49 22 78 62 84 64 262 62 189 -2 190 -2 218 94 9 32 32 88 50 125 19 37 34 72 34 78 0 16 -36 12 -51 -6 -17 -20 -65 -45 -73 -37 -11 11 -7 54 19 208 44 262 42 255 82 272 26 10 68 14 157 12 67 -2 127 0 133 4 14 9 14 13 57 -295 25 -175 39 -245 53 -268 27 -42 182 -179 212 -187 26 -7 28 -5 130 122 29 36 54 74 55 83 1 22 -42 29 -50 8 -3 -9 -14 -16 -24 -16 -26 0 -47 61 -70 207 -12 70 -32 165 -45 212 -17 56 -25 110 -25 159 0 42 -10 119 -24 180 -14 59 -27 134 -31 167 -25 233 -192 944 -228 967 -7 5 -67 7 -135 6 -95 -1 -129 -6 -150 -19z m158 -324 c0 -81 23 -260 55 -417 13 -68 27 -159 30 -203 3 -44 8 -90 11 -103 7 -35 -31 -44 -153 -36 -99 7 -104 8 -100 28 3 12 35 197 73 413 37 215 71 390 76 387 4 -3 8 -34 8 -69z"/></g></svg></button>';return '<header class="toolbar toolbar18"><div class="toolbar-left18"><div style="position:relative;display:flex;height:100%;align-items:center">'+(root&&installedVersion114?'<span style="position:absolute;top:2px;left:50%;transform:translateX(-50%);font:7px/9px sans-serif;white-space:nowrap;pointer-events:none">v '+esc(installedVersion114)+'</span>':'')+left+'</div></div><h1 class="brand-title18">'+word+'</h1><div class="toolbar-right18">'+(canSearch?icon(searching?'close':'search',searching?'endsearch':'search',searching?'Fechar pesquisa':'Pesquisar'):'')+icon('more','more','Opções')+'</div>'+(searching?'<div class="search18"><input id="search" class="search" placeholder="Pesquisar..." value="'+esc(search)+'" autocomplete="off"></div>':'')+'</header>'};
home=function(){let content=tab==='Início'?brandGrid():tab==='Consoles'?catGrid():listGames(tab==='Favoritos'?games.filter(g=>g.favorite):tab==='Histórico'?games.filter(g=>g.last):games);return '<main>'+content+'</main>'+bottom()};
categoryScreen=function(){return '<main>'+listGames(games.filter(g=>g.system===category))+'</main>'};
function menu18(){let root=(page==='home'||page==='library'),browse=browsing17();let html='<div class="menu menu18">';if(librarySection18()){if(!root&&!sectionAdd19())html+=menuRow('Adicionar jogos','add','add');if(page==='category')html+=menuRow('Configurações do console','settings','consoleconfig');}if(browse)html+=(gameArea43()?menuRow('Visualização','grid','viewmenu'):'')+menuRow('Ordenar','sort','sort')+menuRow('Filtrar plataformas','filter','filter')+(gameArea43()?menuRow('Selecionar jogos','check','selectGames43'):'');if(!browse)html+=menuRow('Configurações gerais','settings','settings');return html+'</div>'}
const priorModal18=renderModal;
renderModal=function(){if(modal?.type==='more'){document.querySelector('.shade')?.remove();let shade=document.createElement('div');shade.className='shade';shade.innerHTML=menu18();document.body.appendChild(shade);ensureFocus15();return}priorModal18()};
const priorRender18=render;
render=function(){priorRender18();if(inGame15())return;app.querySelectorAll(':scope > .tabs').forEach(e=>e.remove());let header=app.querySelector(':scope > .toolbar');if(header){app.querySelector(':scope > .section18')?.remove();header.insertAdjacentHTML('afterend','<div class="section18" aria-label="Seção atual"><span class="section-label19">'+esc(section18())+'</span>'+(sectionAdd19()?icon('add','add','Adicionar jogos'):'')+'</div>')}ensureFocus15()};
const priorAct18=act;act=function(a){if(a==='home17'&&page==='profileEdit14'){back();return}priorAct18(a)};


// V19 — tema principal preto/dourado e adição contextual.
function sectionAdd19(){return ['manufacturer','category','library'].includes(page)||page==='home'&&tab==='Todos'}
const oldThemeRender19=render;
function applyTheme19(){let theme=prefs['global|Aparência|Tema']||'Dourado';document.documentElement.dataset.theme=theme;document.querySelector('meta[name="theme-color"]')?.setAttribute('content',theme==='Dourado'?'#111111':theme==='Claro'?'#f8f8f8':'#303030')}
render=function(){applyTheme19();oldThemeRender19();applyTheme19()};


// V20 — laboratório visual do Nintendo 64, sem ROM ou motor de emulação.
const demoId20='forja-demo-n64';
function demoGame20(){return {id:demoId20,name:'Forja — Demonstração N64',system:'n64',filename:'Menu interativo de teste',size:0,demo:true}}
// Jogos de demonstração desativados.
function isDemo20(){return false}
function demoConfirm20(){return selected?.system==='psp'?'×':'A'}
function demoBack20(){return selected?.system==='psp'?'○':'B'}
const oldCover20=gameCover;
gameCover=function(g){if(g.id===demoId20)return '<span class="thumb game-cover demo-cover20"><strong>N64</strong><span>FORJA</span><small>DEMONSTRAÇÃO</small></span>';return oldCover20(g)};
const oldLayout20=gameLayout;
gameLayout=function(){let s=system4(),k='layout:'+scopeKey4()+'|'+s,custom=V4.configs[k]||(scope4==='game'?V4.configs['layout:console:'+s+'|'+s]:null)||V4.configs['layout:global|'+s]||layouts[s];if(s!=='n64'||custom)return oldLayout20();return [['Captura',40,7,'menub'],['Menu',60,7,'menub'],['L',10,10,'shoulder'],['R',90,10,'shoulder'],['Z',10,25,'shoulder'],['Analógico 1',16,51,'pad'],['D-pad',16,82,'pad'],['C↑',83,32,''],['C←',75,46,''],['C→',91,46,''],['C↓',83,60,''],['B',77,83,''],['A',91,83,''],['Start',50,91,'menub']]};
let demoState20={selection:0,screen:'menu',held:new Map(),last:'Nenhum',stickDir:'',tick:0};
const demoChoices20=['Iniciar teste','Instruções','Créditos'];
function resetDemo20(){demoState20={selection:0,screen:'menu',held:new Map(),last:'Nenhum',stickDir:'',tick:0}}
function panel20(){let s=demoState20;return '<div class="demo-world20"><div class="demo-title20"><small>FORJA / '+(selected?.system==='psp'?'PLAYSTATION PORTABLE':'NINTENDO 64')+'</small><strong>LABORATÓRIO DE CONTROLES</strong></div><div class="demo-content20" id="demoContent20">'+demoContent20()+'</div><div class="demo-status20"><span>Último comando: <b id="demoLast20">'+esc(s.last)+'</b></span><span>Pressionados: <b id="demoHeld20">'+esc([...s.held.values()].join(' + ')||'—')+'</b></span></div><small class="demo-disclaimer20">SIMULAÇÃO • Sem ROM ou emulação</small></div>'}
function demoContent20(){let s=demoState20;if(s.screen==='test')return '<div class="demo-page20"><strong>Teste de entrada</strong><div class="demo-cross20">✛</div><p>Pressione os botões e mova o analógico.</p><small>'+demoBack20()+' — voltar ao menu</small></div>';if(s.screen==='help')return '<div class="demo-page20"><strong>Instruções</strong><p>Direcional ou analógico: navegar<br>'+demoConfirm20()+' ou Start: confirmar<br>'+demoBack20()+': voltar<br>FORJA: abrir menu do emulador</p></div>';if(s.screen==='credits')return '<div class="demo-page20"><strong>FORJA</strong><p>Demonstração original da interface.<br>Não é um jogo comercial.</p><small>'+demoBack20()+' — voltar</small></div>';return '<div class="demo-options20">'+demoChoices20.map((c,i)=>'<button class="demo-option20 '+(s.selection===i?'on20':'')+'" data-act="demoChoose20:'+i+'" '+(s.selection===i?'aria-current="true"':'')+'><span>'+(s.selection===i?'▶':'')+'</span>'+esc(c)+'</button>').join('')+'</div><small class="demo-help20">↑ ↓ navegar · '+demoConfirm20()+' confirmar · '+demoBack20()+' voltar</small>'}
function updateDemo20(content=true){if(content){let e=$('#demoContent20');if(e)e.innerHTML=demoContent20()}let l=$('#demoLast20'),h=$('#demoHeld20');if(l)l.textContent=demoState20.last;if(h)h.textContent=[...demoState20.held.values()].join(' + ')||'—'}
function demoPress20(b){let s=demoState20;s.last=b;if(s.screen==='menu'){if(b==='↑')s.selection=(s.selection+2)%3;if(b==='↓')s.selection=(s.selection+1)%3;if(b===demoConfirm20()||b==='Start')s.screen=['test','help','credits'][s.selection]}else if(b===demoBack20())s.screen='menu';updateDemo20()}
function demoPointerDir20(el,e){let r=el.getBoundingClientRect(),x=(e.clientX-r.left)/r.width-.5,y=(e.clientY-r.top)/r.height-.5;if(Math.hypot(x,y)<.12)return '';return Math.abs(x)>Math.abs(y)?(x>0?'→':'←'):(y>0?'↓':'↑')}
function bindDemo20(){if(page!=='game'||!isDemo20()||editMode)return;let z=$('#gamezone');if(!z)return;z.classList.add('demo-game20');let screen=z.querySelector('.game-screen');if(screen&&!screen.querySelector('.demo-world20'))screen.innerHTML=panel20();
z.querySelectorAll('.ctrl[data-control]').forEach(el=>{let b=el.dataset.control;if(b==='Menu'||b==='Captura')return;let down=el.onpointerdown,move=el.onpointermove,up=el.onpointerup,cancel=el.onpointercancel,lost=el.onlostpointercapture;
el.onpointerdown=e=>{if(e.button!==undefined&&e.button!==0)return;down?.call(el,e);let d=b==='D-pad'||b==='Analógico 1'?demoPointerDir20(el,e):b;demoState20.held.set(e.pointerId,d||b);if(d)demoPress20(d);else updateDemo20(false)};
el.onpointermove=e=>{move?.call(el,e);if(!demoState20.held.has(e.pointerId)||!['D-pad','Analógico 1'].includes(b))return;let d=demoPointerDir20(el,e),previous=demoState20.held.get(e.pointerId);if(d&&d!==previous){demoState20.held.set(e.pointerId,d);demoPress20(d)}else if(!d&&previous!==b){demoState20.held.set(e.pointerId,b);updateDemo20(false)}};
let release=(fn,e)=>{fn?.call(el,e);demoState20.held.delete(e.pointerId);updateDemo20(false)};el.onpointerup=e=>release(up,e);el.onpointercancel=e=>release(cancel,e);el.onlostpointercapture=e=>release(lost,e)
})}
const originalStart20=startGame;startGame=function(){if(isDemo20()){scope4='game';resetDemo20()}originalStart20()};
const priorRender20=render;render=function(){priorRender20();if(page==='game'&&isDemo20()&&!editMode){demoState20.held.clear();bindDemo20()}};
const actPrior20=act;act=function(a){if(a.startsWith('demoChoose20:')&&isDemo20()&&page==='game'){demoState20.selection=Math.max(0,Math.min(2,Number(a.split(':')[1])||0));demoPress20(demoConfirm20());return}if(a==='demoRestore20'){if(!games.some(g=>g.id===demoId20)){games.push(demoGame20());save()}selected=games.find(g=>g.id===demoId20);category='n64';scope4='game';actPrior20('play');return}if(a==='restartYes11'&&isDemo20())resetDemo20();actPrior20(a)};
// Jogos de demonstração desativados.
window.addEventListener('blur',()=>{demoState20.held.clear();updateDemo20(false)});


// V21 — hierarquia original Documents/.Forja; representação local, sem escrita no Android.
let folderPath21=[],folderNodes21=[],fileNode21=null;
function dir21(name,key,children,sub=''){return {kind:'dir',name,key,children,sub}}
function file21(name,data,sub='',ref=false){return {kind:'file',name,data,sub,ref}}
function safeName21(name){return String(name||'Jogo').replace(/[\\/:*?"<>|\u0000-\u001f]/g,'_').slice(0,100)}
function gameData21(g){let k='game:'+g.id,scope=k+'|',conf=Object.fromEntries(Object.entries(prefs).filter(([x])=>x.startsWith(scope))),config=Object.fromEntries(Object.entries(V4.configs).filter(([x])=>x===k||x.startsWith(scope)||x.startsWith('layout:'+scope))),control=Object.fromEntries(Object.entries(mappings).filter(([x])=>x.startsWith(scope))),styles=Object.fromEntries(Object.entries(V4.controlStyles).filter(([x])=>x.startsWith(scope))),names=F11.slotNames[g.id]||{},ss=slots[g.id]||{},native=F11.nativeRefs[g.id]||[];
let tr=P10.translations[k],draft=F11.trans[k],slotFiles=Object.entries(ss).filter(([i,t])=>Number(t)>0).sort(([a],[b])=>Number(a)-Number(b)).map(([i,t])=>file21((Number(i)===0?'Slot rápido':'Slot '+i)+'.json',{type:'demo-slot-metadata',gameId:g.id,slot:Number(i),name:names[i]||null,time:t},'Metadados demonstrativos · '+new Date(t).toLocaleString('pt-BR')));
let conFiles=[file21('config.json',{gameId:g.id,preferences:conf,configuration:config,mappings:control,controlStyles:styles,combos:V4.combos[k]||[]},'Configurações locais do jogo')];if(tr||draft)conFiles.push(dir21('Traducao','translation',()=>[file21('traducao.json',{translation:tr||null,review:draft||null},'Textos e rascunhos locais')]));
return [dir21('Confs','confs',()=>conFiles),dir21('Saves','saves',()=>native.map((r,i)=>file21(safeName21(r.name),r,'Referência de save nativo · '+r.size+' bytes',true)),'Referências; sem conteúdo de save nativo'),dir21('Slots','slots',()=>slotFiles,'Metadados dos slots de demonstração'),file21('jogo.json',{id:g.id,name:g.name,system:g.system,filename:g.filename||null,folder:g.folder||null,engine:g.engine||null,demo:!!g.demo},'Identificação e origem do jogo')]}
function platformTree21(s){let gs=games.filter(g=>g.system===s.id);return [dir21('- Dados dos Jogos','data',()=>gs.map(g=>dir21(safeName21(g.name)+' ['+safeName21(g.id)+']','g:'+g.id,()=>gameData21(g),'Dados separados por identificador'))),...gs.map(g=>dir21(safeName21(g.name),'source:'+g.id,()=>[file21(safeName21(g.filename||g.name),{id:g.id,path:g.folder||g.entry||g.filename||null,size:g.size||0},g.demo?'Demonstração · não é ROM':'Referência ao arquivo original',true)],g.demo?'Demonstração':'Jogo registrado · referência de origem'))]}
function globalTree21(){let all=Object.entries(P10.translations||{});return [dir21('Cache','cache',()=>[],'Reservado para dados temporários'),dir21('Traduções','translations',()=>all.map(([k,v])=>file21(safeName21(games.find(g=>'game:'+g.id===k)?.name||k)+'.json',v,'Catálogo de tradução'))),dir21('Capas','covers',()=>games.filter(g=>coverValid(g.cover)).map(g=>file21(safeName21(g.name)+'.json',{gameId:g.id,cover:g.cover},'Imagem registrada no navegador'))),dir21('Icones','icons',()=>[],'Reservado para os ícones'),dir21('Perfis','profiles',()=>Object.entries(V4.profiles||{}).map(([k,v])=>file21(safeName21(k)+'.json',v,'Perfis armazenados no navegador'))),dir21('BIOS','bios',()=>[],'Reservado para BIOS autorizadas'),file21('config.json',{preferences:prefs,globalProfiles:V4.profiles.global||{}},'Preferências do Forja')]}
function rootTree21(){let aliases={'Sony':'Sony','Celular antigo':'Celular'},groups=platformGroups17();return [dir21('- Capturas de Tela','captures',()=>[],'Reservado para capturas de jogos'),dir21('- Dados','data',globalTree21,'Recursos e preferências compartilhados'),...groups.map(([b,ss])=>dir21(aliases[b]||b,'brand:'+b,()=>ss.map(s=>dir21(s.name,'sys:'+s.id,()=>platformTree21(s),games.filter(g=>g.system===s.id).length+' jogos')))),file21('.nomedia','','Marcador de mídia previsto para o Android',true)]}
function currentFolder21(){let root=dir21('.Forja','root',rootTree21),trail=[root],node=root;for(let k of folderPath21){let n=node.children().find(c=>c.kind==='dir'&&c.key===k);if(!n)break;trail.push(n);node=n}folderPath21=trail.slice(1).map(x=>x.key);return {node,trail}}
function pathLabel21(){return 'Documents/'+currentFolder21().trail.map(x=>x.name).join('/')}
function fileView21(){let {node,trail}=currentFolder21();let q=search.toLocaleLowerCase('pt-BR');folderNodes21=node.children().filter(n=>!q||n.name.toLocaleLowerCase('pt-BR').includes(q));let mode=prefs['view.'+viewKey()]||'Grade média',cl=mode.startsWith('Grade')?'file-grid21':'file-list21',sz=mode.endsWith('grande')?'large':mode.endsWith('pequena')?'small':'medium';return '<main class="files21"><div class="file-path21"><button data-act="folderCrumb21:0">Documents/.Forja</button>'+trail.slice(1).map((n,i)=>'<span>›</span><button data-act="folderCrumb21:'+(i+1)+'">'+esc(n.name)+'</button>').join('')+'</div><div class="file-notice21">Estrutura local do protótipo · não altera pastas do Android.</div><div class="'+cl+' '+sz+'">'+folderNodes21.map((n,i)=>'<button class="file-entry21" data-act="folderOpen21:'+i+'"><span class="file-icon21">'+I(n.kind==='dir'?'folder':n.name.endsWith('.json')?'file':'folderopen')+'</span><span class="file-name21"><strong>'+esc(n.name)+'</strong>'+(cl==='file-list21'&&n.sub?'<small>'+esc(n.sub)+'</small>':'')+'</span></button>').join('')+'</div>'+(!folderNodes21.length?'<div class="empty">'+I('folder')+'<div>Pasta vazia</div><small>Nenhum registro nesta pasta.</small></div>':'')+'<div class="file-tools21">'+item('Selecionar arquivo','folder','Importar referência de jogo','pick')+item('Selecionar pasta','folderopen','Importar arquivos escolhidos por você','pickfolder')+'</div></main>'}
browser=fileView21;
const previousViewKey21=viewKey;viewKey=function(){return page==='browser'?'files:'+folderPath21.join('/'):previousViewKey21()};
const previousViewMode21=viewMode;viewMode=function(){return page==='browser'?(prefs['view.'+viewKey()]||'Grade média'):previousViewMode21()};
const previousSection21=section18;section18=function(){return page==='browser'?currentFolder21().node.name:previousSection21()};
const previousBack21=back;back=function(){if(page==='browser'&&!modal&&!searching&&folderPath21.length){folderPath21.pop();search='';render();return}previousBack21()};
const previousMenu21=menu18;menu18=function(){if(page==='browser')return '<div class="menu menu18">'+menuRow('Visualização','grid','viewmenu')+menuRow('Selecionar arquivo','folder','pick')+menuRow('Selecionar pasta','folderopen','pickfolder')+menuRow('Voltar à raiz','folder','folderCrumb21:0')+menuRow('Exportar backup','upload','backupPC')+'</div>';return previousMenu21()};
const previousAct21=act;act=function(a){let [cmd,...ps]=a.split(':'),v=ps.join(':');switch(cmd){
case'navFiles17':folderPath21=[];break;
case'folderCrumb21':folderPath21=folderPath21.slice(0,Math.max(0,Number(v)||0));modal=null;search='';render();return;
case'folderOpen21':{let n=folderNodes21[Number(v)];if(!n)return;if(n.kind==='dir'){folderPath21.push(n.key);search='';searching=false;render()}else{fileNode21=n;dlg10(n.name,note10(n.sub||'Registro local')+(n.ref?note10('Referência apenas. O conteúdo original não está disponível nesta pasta virtual.'):('<pre class="file-json21">'+esc(typeof n.data==='string'?n.data:JSON.stringify(n.data,null,2).slice(0,12000))+'</pre>')),'<button data-act="dismiss">Fechar</button>'+(!n.ref?'<button data-act="folderDownload21">Exportar</button>':''))}return}
case'folderDownload21':if(fileNode21&&!fileNode21.ref)dl10(fileNode21.name,fileNode21.data);return;
}previousAct21(a)};


// V22 — artes do pacote original e seus complementos.
const extraCommands22={'Slot seguinte':'slot_seguinte','Slot anterior':'slot_anterior','Desfazer salvamento':'desfazer_salvamento','Desfazer carregamento':'desfazer_carregamento','Alternar perfil':'alternar_perfil','Combo':'combo','Avançar quadro':'avancar_quadro','Copiar texto':'copiar_texto','Repetir diálogo':'repetir_dialogo','Gerenciar perfis':'gerenciar_perfis'};
for(let b of Object.keys(extraCommands22))if(!functions12.includes(b))functions12.push(b);
const extraPath22='17_plataformas_extras/';
const extraControls22={
'3do':['A','B','C','P','X','L','R'],
neo:['A','B','C','D','Start','Select'],ngp:['A','B','Option'],
dc:['A','B','X','Y','L','R','Start','Analógico 1'],
pce:['I','II','III','IV','V','VI','Run','Select'],
ws:['X1','X2','X3','X4','Y1','Y2','Y3','Y4','A','B','Start'],
mini:['A','B','C','Power','Shake'],
wii:['A','B','1','2','+','−','Home','C','Z','Shake','Analógico 1'],
arcade:['A','B','C','D','E','F','Coin','Service','Test','Start'],
coleco:['Fire L','Fire R','0','1','2','3','4','5','6','7','8','9','*','#'],
x68:[...new Set([...pcKeys12,'Enter','Escape','Space','Shift','Ctrl','Alt','Tab','Backspace','Home','Mouse virtual','Clique esquerdo','Clique direito'])]
};
const extraDefaults22={
'3do':[['A','B','C','P','X','L','R'],1,0],
neo:[['A','B','C','D','Start','Select'],1,0],
ngp:[['A','B','Option'],1,0],dc:[['A','B','X','Y','L','R','Start'],1,1],
pce:[['I','II','Run','Select'],1,0],mini:[['A','B','C','Power'],1,0],
wii:[['A','B','1','2','+','−','Home','C','Z'],1,1],
arcade:[['A','B','C','D','E','F','Coin','Start'],1,0],coleco:[['Fire L','Fire R'],1,0]
};
Object.assign(layouts12,extraDefaults22);
const previousButtons22=buttons;
buttons=function(){let s=system4();if(mapMode4==='functions')return previousButtons22();let x=extraControls22[s];if(!x)return previousButtons22();return [...new Set([...(s==='ws'?[]:dirs12),...x])]};
const oldFamily22=family12;
family12=function(b,s=system4()){if(s==='ws'&&/^[XY][1-4]$/.test(b)||s==='pce'&&/^(I|II|III|IV|V|VI)$/.test(b)||s==='wii'&&['1','2'].includes(b)||['neo','arcade','3do','mini','wii','md','saturn','32x','cd'].includes(s)&&/^[CDEF]$/.test(b)||s==='3do'&&b==='P')return 'round';return oldFamily22(b,s)};
const beforePackUrl22=packUrl13;
packUrl13=function(p){return beforePackUrl22(p)||(p==='14_forja/forja.png'?'/assets/forja-original.webp':'')};
function pathCandidate22(b,s){if(extraCommands22[b])return '03_comandos/'+extraCommands22[b]+'.png';if(b==='Power')return '03_comandos/power.png';if(b==='Shake')return extraPath22+'nintendo_wii/shake.png';
if(s==='pce'){let i=['I','II','III','IV','V','VI'].indexOf(b);if(i>=0)return extraPath22+'nec/acao_'+(i+1)+'.png';if(b==='Run')return extraPath22+'nec/run.png'}
if(s==='ws'&&/^[XY][1-4]$/.test(b))return extraPath22+'bandai/'+b.toLowerCase()+'.png';
if(s==='3do'&&['P','X'].includes(b))return extraPath22+'panasonic/'+b.toLowerCase()+'.png';
if(s==='neo'&&b==='D')return extraPath22+'snk/d.png';
if(s==='arcade'&&['D','E','F','Coin','Service','Test'].includes(b))return extraPath22+'arcade/'+b.toLowerCase()+'.png';
if(s==='coleco'){if(b==='Fire L'||b==='Fire R')return extraPath22+'coleco/fire_'+(b==='Fire L'?'esquerdo':'direito')+'.png';if(/^[0-9*#]$/.test(b))return '08_atari/'+rawName13(b)+'.png'}
if(s==='wii'){if(['1','2'].includes(b))return extraPath22+'nintendo_wii/acao_'+b+'.png';if(b==='+'||b==='−')return '06_nintendo/'+(b==='+'?'mais':'menos')+'.png'}
if(s==='dc'&&['A','B','X','Y','L','R','Start'].includes(b))return '10_sega/'+rawName13(b)+'.png';
if(s==='n64'&&/^C[↑↓←→]$/.test(b))return '06_nintendo/'+rawName13(b)+'.png';
if(b==='Home'&&['3ds','wii','psp'].includes(s))return (s==='psp'?'07_playstation':'06_nintendo')+'/inicio.png';
if(b==='Slot rápido')return '14_forja/salvamento_rapido.png';return ''}
const priorArtPath22=artPath13;
artPath13=function(b,s=system4(),m=visualModel11(b)){let p=pathCandidate22(b,s);if(p&&packUrl13(p))return p;let old=priorArtPath22(b,s,m);if(old&&packUrl13(old))return old;return old||p};
const previousIcon22=iconFor11;
iconFor11=function(b,model){if(['Forja','Menu','Menu do jogo'].includes(b))return mask13('14_forja/forja.png')||previousIcon22(b,model);let p=pathCandidate22(b,system4());if(p&&packUrl13(p))return mask13(p);return previousIcon22(b,model)};
const oldCatalog22=catalogGroups12;
catalogGroups12=function(){let g=oldCatalog22(),s=system4();if(extraControls22[s])g.unshift(['Plataforma atual',extraControls22[s]]);g.push(['Comandos complementares',Object.keys(extraCommands22)]);return g};
const beforeLayout22=gameLayout;
gameLayout=function(){let s=system4(),k='layout:'+scopeKey4()+'|'+s,custom=V4.configs[k]||(scope4==='game'?V4.configs['layout:console:'+s+'|'+s]:null)||V4.configs['layout:global|'+s]||layouts[s];if(s!=='ws'||custom)return beforeLayout22();return [['Captura',40,7,'menub'],['Menu',60,7,'menub'],['X1',16,22,''],['X2',24,36,''],['X3',16,50,''],['X4',8,36,''],['Y1',16,59,''],['Y2',24,72,''],['Y3',16,85,''],['Y4',8,72,''],['A',87,66,''],['B',77,82,''],['Start',50,91,'menub']]};
const prevOriginalDialog22=originalDialog13;
originalDialog13=function(){dlg10('Botões originais do Forja',note10(packStatusText13())+note10('Importe Forja_Botoes_Web_Atualizado.json para usar os 494 desenhos originais e complementares. O botão Forja original já está incluído no aplicativo.')+item('Carregar pacote de botões','folder','JSON · máscaras transparentes','importPack13')+note10('Sem o pacote importado, os demais botões ainda podem usar desenhos de referência. Funções novas dependentes de motores não são comandos executáveis nesta demonstração.'))};


// V23 — exemplos recuperáveis, N64 e PSP.
function demoPSP23(){return {id:'forja-demo-psp',name:'Forja — Demonstração PSP',system:'psp',filename:'Menu interativo de teste',size:0,demo:true}}
function ensureDemo23(s){let g=s==='psp'?demoPSP23():demoGame20(),found=games.find(x=>x.id===g.id);if(!found){games.push(g);save();return g}return found}
// Jogos de demonstração desativados.
const coverBefore23=gameCover;gameCover=function(g){if(g.id==='forja-demo-psp')return '<span class="thumb game-cover demo-cover20"><strong>PSP</strong><span>FORJA</span><small>DEMONSTRAÇÃO</small></span>';return coverBefore23(g)};
const layoutBefore23=gameLayout;gameLayout=function(){let s=system4(),k='layout:'+scopeKey4()+'|'+s,custom=V4.configs[k]||(scope4==='game'?V4.configs['layout:console:'+s+'|'+s]:null)||V4.configs['layout:global|'+s]||layouts[s];if(s!=='psp'||custom)return layoutBefore23();return [['Captura',40,7,'menub'],['Menu',60,7,'menub'],['L',10,10,'shoulder'],['R',90,10,'shoulder'],['D-pad',14,41,'pad'],['Analógico 1',14,76,'pad'],['△',84,31,''],['□',76,46,''],['○',92,46,''],['×',84,61,''],['Select',39,91,'menub'],['Start',61,91,'menub'],['Home',50,78,'menub']]};
// Jogos de demonstração desativados.
const actBefore23=act;act=function(a){if(a==='demoRestoreAll23'){ensureDemo23('n64');ensureDemo23('psp');modal=null;render();toast('Demonstrações N64 e PSP disponíveis');return}if(a==='demoRestore23:psp'){selected=ensureDemo23('psp');category='psp';scope4='game';actBefore23('play');return}actBefore23(a)};


// V24 — navegação da biblioteca, foco de espaço útil e direcional independente.
const renderBefore24=render;
function isLibrary24(){return ['home','manufacturer','category','library'].includes(page)}
function compactPage24(){return !isLibrary24()&&page!=='browser'&&!inGame15()}
function gameSession24(){return inGame15()||stack.some(s=>s.page==='game'||s.page==='editor')}
const oldTop24=top;
top=function(){if(!compactPage24())return oldTop24();return '<header class="toolbar compact-top24">'+icon('back','back','Voltar')+'<h1>'+esc(title())+'</h1>'+(page==='profileEdit14'?'':icon('more','more','Opções'))+'</header>'};
function scopeCompact24(){let main=app.querySelector(':scope > main.prefs');if(!main)return;let header=app.querySelector(':scope > .compact-top24'),bar=main.querySelector(':scope > .scopebar')||header?.querySelector('.scope24'),label=main.querySelector(':scope > .scope-label');if(bar){bar.classList.add('scope24');if(label){let t=label.textContent;bar.setAttribute('aria-label',t);for(let b of bar.querySelectorAll('button.sel'))b.title=t;label.classList.add('scope-caption24')}if(header&&innerWidth>innerHeight&&innerHeight<=600){header.insertBefore(bar,header.querySelector('[data-act="more"]'));}else if(bar.parentElement!==main)main.prepend(bar);if(label)label.hidden=false}}
function layout24(){let root=document.documentElement;root.dataset.compact24=compactPage24()?'1':'0';root.dataset.session24=gameSession24()?'1':'0';if(inGame15())return;let h=app.querySelector(':scope > .toolbar');if(!h)return;
if(compactPage24()){app.querySelector(':scope > .section18')?.remove();scopeCompact24();if(gameSession24())app.querySelector(':scope > .bottom')?.remove()}
else if(isLibrary24()){app.querySelectorAll(':scope > .tabs').forEach(e=>e.remove());let section=app.querySelector(':scope > .section18');if(page==='home'||page==='library')section?.remove();let insert=app.querySelector(':scope > .section18')||h;insert.insertAdjacentHTML('afterend',tabs17());}
ensureFocus15()}
function direction24(el,e){let r=el.getBoundingClientRect(),x=(e.clientX-r.left)/Math.max(1,r.width)-.5,y=(e.clientY-r.top)/Math.max(1,r.height)-.5;if(Math.hypot(x,y)<.095)return '';return Math.abs(x)>Math.abs(y)?(x>0?'→':'←'):(y>0?'↓':'↑')}
function setupPad24(el){if(editMode)return;let art=el.querySelector('.original-dpad13'),parts=art?[...art.querySelectorAll('.dir13')]:[];if(!parts.length){let svg=el.querySelector(':scope > svg');parts=svg?[...svg.children].filter(x=>x.tagName.toLowerCase()==='g'):[]}
if(parts.length!==4)return;let dirs=art?['↑','←','→','↓']:['↑','→','↓','←'];for(let i=0;i<parts.length;i++){parts[i].classList.add('pad-part24');parts[i].dataset.dir24=dirs[i]}
let active=new Map();function sync(){for(let p of parts)p.classList.toggle('dir-pressed24',[...active.values()].includes(p.dataset.dir24));el.classList.remove('pressed11')}
function update(e){let d=direction24(el,e);active.set(e.pointerId,d);sync()}
let down=el.onpointerdown,move=el.onpointermove,up=el.onpointerup,cancel=el.onpointercancel,lost=el.onlostpointercapture;
el.onpointerdown=e=>{if(e.button!==undefined&&e.button!==0)return;down?.call(el,e);update(e)};
el.onpointermove=e=>{move?.call(el,e);if(active.has(e.pointerId))update(e)};
let release=(fn,e)=>{fn?.call(el,e);active.delete(e.pointerId);sync()};el.onpointerup=e=>release(up,e);el.onpointercancel=e=>release(cancel,e);el.onlostpointercapture=e=>release(lost,e);el.classList.add('independent24');
}
render=function(){renderBefore24();layout24();if(inGame15()&&!editMode)for(let e of document.querySelectorAll('.ctrl[data-family12="direction"]'))setupPad24(e)};
window.addEventListener('resize',()=>{layout24()});
window.addEventListener('blur',()=>{document.querySelectorAll('.dir-pressed24').forEach(e=>e.classList.remove('dir-pressed24'))});


// V28: importação local, leitura de metadados, extração segura e tradução de arquivos.
const MAX_FILE28=128*1024*1024,MAX_TOTAL28=768*1024*1024,MAX_TEXT28=4*1024*1024;
let candidates28=[],sourceFiles28=new Map(),patchMode28=false,busy28=false;
const dec28=new TextDecoder(),enc28=new TextEncoder();
const ext28=n=>String(n).split('.').pop().toLowerCase(),base28=n=>String(n).split('/').pop(),stem28=n=>base28(n).replace(/\.[^.]+$/,'');
function path28(n){let p=String(n).replace(/\\/g,'/');if(!p||p.startsWith('/')||/^[a-z]:/i.test(p)||p.length>1024||p.split('/').some(x=>!x||x==='.'||x==='..'||/[\x00-\x1f<>:"|?*]/.test(x)))throw Error('Caminho inválido no pacote');return p}
function clean28(s){return String(s||'').replace(/\0/g,'').trim().slice(0,160)}
function leaf28(s){return safeName21(s).replace(/^\.+$/,'Jogo')||'Jogo'}
async function sha28(bytes){if(crypto.subtle)return Array.from(new Uint8Array(await crypto.subtle.digest('SHA-256',bytes)),b=>b.toString(16).padStart(2,'0')).join('');return 'crc-'+crc11(new Uint8Array(bytes)).toString(16)}
async function bytes28(f,n=MAX_TEXT28){if(f.size>n)throw Error('Arquivo acima do limite de leitura');return new Uint8Array(await f.arrayBuffer())}
async function head28(f,n=65536){return new Uint8Array(await f.slice(0,n).arrayBuffer())}
function ascii28(b,a,n){return clean28(dec28.decode(b.slice(a,a+n)))}
async function zipIndex28(f){let tail=await head28(f.slice(Math.max(0,f.size-65557)),65557),v=new DataView(tail.buffer),e=-1;for(let p=tail.length-22;p>=0;p--)if(v.getUint32(p,true)===0x06054b50&&p+22+v.getUint16(p+20,true)===tail.length){e=p;break}if(e<0)throw Error('ZIP inválido');let count=v.getUint16(e+10,true),size=v.getUint32(e+12,true),off=v.getUint32(e+16,true);if(v.getUint16(e+4,true)||v.getUint16(e+6,true)||v.getUint16(e+8,true)!==count||count===65535||count>20000||size>16*1024*1024||off+size>f.size)throw Error('ZIP64, volumes ou diretório grande não suportados');let b=new Uint8Array(await f.slice(off,off+size).arrayBuffer()),d=new DataView(b.buffer),entries=[],seen=new Set(),p=0;for(let i=0;i<count;i++){if(p+46>b.length||d.getUint32(p,true)!==0x02014b50)throw Error('Diretório ZIP truncado');let flags=d.getUint16(p+8,true),method=d.getUint16(p+10,true),crc=d.getUint32(p+16,true),len=d.getUint32(p+20,true),raw=d.getUint32(p+24,true),n=d.getUint16(p+28,true),x=d.getUint16(p+30,true),c=d.getUint16(p+32,true),pos=d.getUint32(p+42,true),attrs=d.getUint32(p+38,true);if(p+46+n+x+c>b.length)throw Error('Entrada ZIP inválida');let name=dec28.decode(b.slice(p+46,p+46+n));p+=46+n+x+c;if(name.endsWith('/'))continue;name=path28(name);if(seen.has(name.toLowerCase())||((attrs>>>16)&0xf000)===0xa000)throw Error('ZIP contém caminho duplicado ou link simbólico');seen.add(name.toLowerCase());entries.push({name:base28(name),webkitRelativePath:name,path:name,size:raw,flags,method,crc,len,pos})}return entries}
async function zipRead28(f,e,limit=MAX_FILE28){if(e.flags&1)throw Error('ZIP criptografado não suportado');if(e.size>limit||e.len>MAX_FILE28||e.pos+30>f.size)throw Error('Entrada acima do limite ou inválida');let h=new DataView(await f.slice(e.pos,e.pos+30).arrayBuffer());if(h.getUint32(0,true)!==0x04034b50||h.getUint16(8,true)!==e.method)throw Error('Cabeçalho ZIP inválido');let start=e.pos+30+h.getUint16(26,true)+h.getUint16(28,true);if(start+e.len>f.size)throw Error('ZIP truncado');let blob=f.slice(start,start+e.len),stream=blob.stream();if(e.method===8){if(typeof DecompressionStream==='undefined')throw Error('Navegador sem suporte à extração Deflate');stream=stream.pipeThrough(new DecompressionStream('deflate-raw'))}else if(e.method!==0)throw Error('Método de compactação não suportado');let r=stream.getReader(),parts=[],n=0;try{while(true){let {done,value}=await r.read();if(done)break;n+=value.length;if(n>e.size||n>limit)throw Error('Tamanho extraído excede limite');parts.push(value)}}finally{await r.cancel().catch(()=>{});r.releaseLock()}let out=new Uint8Array(n),p=0;for(let x of parts){out.set(x,p);p+=x.length}if(n!==e.size||crc11(out)!==e.crc)throw Error('Falha CRC: '+e.name);return new File([out],e.name)}
function source28(f){return {path:path28(f.webkitRelativePath||f.name),name:f.name,size:f.size,modified:f.lastModified||0,get:async()=>f}}
function entry28(f,e){return {...e,get:async(limit)=>zipRead28(f,e,limit)}}
function romSystems28(n){let x=ext28(n);return systems.filter(s=>s.ext.includes(x)&&!['zip','rar','7z','tar','jgp','bin','rom'].includes(x))}
function pspSfo28(b){if(b.length<20||b[0]!==0||ascii28(b,1,3)!=='PSF')return {};let d=new DataView(b.buffer,b.byteOffset,b.byteLength),ks=d.getUint32(8,true),ds=d.getUint32(12,true),n=d.getUint32(16,true),out={};if(n>256||20+n*16>b.length)return {};for(let i=0;i<n;i++){let p=20+i*16,k=ks+d.getUint16(p,true),v=ds+d.getUint32(p+12,true),len=d.getUint32(p+4,true);if(k>=b.length||v+len>b.length||len>65536)continue;let end=b.indexOf(0,k),key=ascii28(b,k,Math.max(0,end-k));if(['TITLE','DISC_VERSION','APP_VER','DISC_ID'].includes(key))out[key]=ascii28(b,v,len)}return out}
async function isoEntries28(f){let sector=2048,b=new Uint8Array(await f.slice(16*sector,17*sector).arrayBuffer());if(ascii28(b,1,5)!=='CD001'||b[0]!==1)return [];let d=new DataView(b.buffer),root={off:d.getUint32(158,true)*sector,size:d.getUint32(166,true)},out=[];async function walk(node,prefix,depth){if(depth>4||node.size>2*1024*1024||node.off+node.size>f.size)return;let bb=new Uint8Array(await f.slice(node.off,node.off+node.size).arrayBuffer()),v=new DataView(bb.buffer);for(let p=0;p<bb.length;){let len=bb[p];if(!len){p=(Math.floor(p/sector)+1)*sector;continue}if(len<34||p+len>bb.length)break;let n=bb[p+32];if(33+n<=len){let name=ascii28(bb,p+33,n).replace(/;\d+$/,'');if(name&&!(n===1&&bb[p+33]<2)){let off=v.getUint32(p+2,true)*sector,size=v.getUint32(p+10,true),path=prefix+name;if(bb[p+25]&2){if(/^(PSP_GAME|SYSDIR)$/i.test(name))await walk({off,size},path+'/',depth+1)}else if(off+size<=f.size)out.push({path,name,size,get:async()=>new File([f.slice(off,off+size)],name)})}}p+=len}}await walk(root,'',0);return out}
async function image28(file){if(!file||file.size>6*1024*1024)return '';let url=URL.createObjectURL(file);try{let im=new Image();im.src=url;await im.decode();if(im.naturalWidth*im.naturalHeight>16000000)return '';let k=Math.min(1,280/Math.max(im.naturalWidth,im.naturalHeight)),c=document.createElement('canvas');c.width=Math.max(1,Math.round(im.naturalWidth*k));c.height=Math.max(1,Math.round(im.naturalHeight*k));c.getContext('2d').drawImage(im,0,0,c.width,c.height);return c.toDataURL('image/png').length<400000?c.toDataURL('image/png'):c.toDataURL('image/jpeg',.8)}catch{return ''}finally{URL.revokeObjectURL(url)}}
async function metadata28(entries,c){let get=async re=>{let x=entries.find(e=>re.test(e.path));if(!x||x.size>MAX_TEXT28)return null;try{return await x.get(MAX_TEXT28)}catch{return null}},text=async re=>{let f=await get(re);return f?f.text():''};
let name='',version='',cover='',evidence=c.evidence||[],system=c.system;
let sfo=await get(/(?:^|\/)PARAM\.SFO$/i),sfoObj=sfo?pspSfo28(await bytes28(sfo)):{};
if(sfoObj.TITLE){name=sfoObj.TITLE;version=sfoObj.DISC_VERSION||sfoObj.APP_VER||'';system='psp';evidence.push('PARAM.SFO')}
if(system==='vn'){let t=await text(/(?:^|\/)options\.rpy$/i);let a=t.match(/^\s*define\s+config\.name\s*=\s*(?:_\()?\s*"((?:[^"\\]|\\.)*)"/m),b=t.match(/^\s*define\s+config\.version\s*=\s*"((?:[^"\\]|\\.)*)"/m);try{if(a)name=JSON.parse('"'+a[1]+'"');if(b)version=JSON.parse('"'+b[1]+'"')}catch{}if(name||version)evidence.push('options.rpy')}
if(system==='rpgm'){let t=await text(/(?:^|\/)data\/System\.json$/i);try{let j=JSON.parse(t);name=clean28(j.gameTitle);if(name)evidence.push('data/System.json')}catch{}let ini=await text(/(?:^|\/)Game\.ini$/i);if(!name)name=clean28(ini.match(/^\s*Title\s*=\s*(.+)$/im)?.[1]);let pkg=await text(/(?:^|\/)package\.json$/i);try{let j=JSON.parse(pkg);version=clean28(j.version);if(!name)name=clean28(j.window?.title||j.productName||j.name)}catch{}}
if(system==='j2me'){let t=await text(/(?:^|\/)META-INF\/MANIFEST\.MF$/i);t=t.replace(/\r?\n /g,'');name=clean28(t.match(/^MIDlet-Name:\s*(.+)$/im)?.[1]);version=clean28(t.match(/^MIDlet-Version:\s*(.+)$/im)?.[1]);let icon=t.match(/^MIDlet-Icon:\s*(.+)$/im)?.[1]||t.match(/^MIDlet-1:\s*[^,]+,\s*([^,]+)/im)?.[1];if(icon){let x=entries.find(e=>e.path.replace(/^\//,'')===icon.trim().replace(/^\//,''));if(x)try{cover=await image28(await x.get(6*1024*1024))}catch{}}if(name)evidence.push('Manifesto JAR')}
let roms=entries.filter(e=>romSystems28(e.name).some(s=>s.id===system));if(!name&&roms.length===1&&!isPC10(system)){let f=await roms[0].get(MAX_FILE28),b=await head28(f,0x10200),ext=ext28(f.name);if(['n64','v64','z64'].includes(ext)&&b.length>=64){let magic=Array.from(b.slice(0,4)).join(',');if(magic==='55,128,64,18')for(let i=0;i+1<b.length;i+=2)[b[i],b[i+1]]=[b[i+1],b[i]];else if(magic==='64,18,55,128')for(let i=0;i+3<b.length;i+=4)[b[i],b[i+1],b[i+2],b[i+3]]=[b[i+3],b[i+2],b[i+1],b[i]];if(b[0]===0x80&&b[1]===0x37&&b[2]===0x12&&b[3]===0x40){system='n64';name=ascii28(b,32,20);version=String(b[63]);evidence.push('Cabeçalho N64')}}
else if(['gb','gbc','dmg'].includes(ext)&&b.length>0x14c&&b[0x104]===0xce&&b[0x105]===0xed){name=ascii28(b,0x134,(b[0x143]&0x80)?11:16);version=String(b[0x14c]);evidence.push('Cabeçalho Game Boy')}
else if(ext==='gba'&&b.length>0xbc&&b[0xb2]===0x96){name=ascii28(b,0xa0,12);version=String(b[0xbc]);evidence.push('Cabeçalho GBA')}
else if(ext==='nds'&&b.length>=0x160){name=ascii28(b,0,12);version=String(b[0x1e]);let d=new DataView(b.buffer),off=d.getUint32(0x68,true);if(off&&off+0x840<=f.size){let banner=new Uint8Array(await f.slice(off,off+0x840).arrayBuffer()),bv=new DataView(banner.buffer),title=new TextDecoder('utf-16le').decode(banner.slice(0x340,0x440)).replace(/\0.*$/s,'').split('\n')[0].trim();if(title)name=title;let canvas=document.createElement('canvas');canvas.width=canvas.height=32;let ctx=canvas.getContext('2d'),im=ctx.createImageData(32,32);for(let y=0;y<32;y++)for(let x=0;x<32;x++){let pos=0x20+((y>>3)*4+(x>>3))*32+(y%8)*4+((x%8)>>1),idx=(banner[pos]>>((x%2)*4))&15,v=bv.getUint16(0x220+idx*2,true),p=(y*32+x)*4;im.data.set([(v&31)*255/31,((v>>5)&31)*255/31,((v>>10)&31)*255/31,idx?255:0],p)}ctx.putImageData(im,0,0);cover=canvas.toDataURL('image/png')}evidence.push('Cabeçalho e banner NDS')}
else if(['sfc','smc'].includes(ext)){let off=[0x7fc0,0xffc0,0x81c0,0x101c0].find(p=>p+32<=b.length&&((b[p+28]|b[p+29]<<8)^(b[p+30]|b[p+31]<<8))===65535);if(off!==undefined){name=ascii28(b,off,21);version=String(b[off+27]);evidence.push('Cabeçalho SNES')}}
else if(ext==='pbp'&&b.length>=40&&b[0]===0&&ascii28(b,1,3)==='PBP'){let d=new DataView(b.buffer),a=d.getUint32(8,true),z=d.getUint32(12,true),end=d.getUint32(16,true);if(a<z&&z-a<MAX_TEXT28&&end<=f.size){let o=pspSfo28(new Uint8Array(await f.slice(a,z).arrayBuffer()));name=o.TITLE||'';version=o.DISC_VERSION||o.APP_VER||'';if(z<end)cover=await image28(new File([f.slice(z,end)],'ICON0.PNG',{type:'image/png'}));evidence.push('PARAM.SFO do PBP')}}
}
if(!cover){let x=entries.find(e=>/(?:^|\/)(?:icon0|cover|capa|icon|gameicon|game_icon)\.(?:png|jpe?g|webp)$/i.test(e.path));if(x&&x.size<6*1024*1024)try{cover=await image28(await x.get(6*1024*1024))}catch{}}
return {...c,system,name:clean28(name)||c.name,version:clean28(version),cover:coverValid(cover)?cover:'',evidence,metadataOrigin:name?'Metadados internos':'Nome do arquivo/pasta (alternativo)'}}
async function candidate28(entries,name,archive='',target=null,rawFile=null){let info=identify10(entries.map(x=>({name:x.name,webkitRelativePath:x.path,size:x.size})),false),sys=info.system,extra=entries;
if(archive&&ext28(archive)==='jar')sys='j2me';
if(rawFile&&ext28(rawFile.name)==='iso'){try{let iso=await isoEntries28(rawFile);if(iso.some(x=>/PSP_GAME\/PARAM\.SFO$/i.test(x.path))){sys='psp';extra=iso}}catch{}}
let possible=[...new Set(entries.flatMap(e=>romSystems28(e.name).map(s=>s.id)))];if(!sys||sys==='html5'&&possible.length===1)sys=possible.length===1?possible[0]:target&&possible.includes(target)?target:'';
if(!sys&&target&&systems.some(s=>s.id===target)&&archive&&target==='arcade')sys=target;
let key=await sha28(enc28.encode(JSON.stringify(entries.map(e=>[e.path,e.size,e.crc??null,e.modified||0])))),sourceKey=await sha28(enc28.encode(archive||entries[0]?.path||name)),cached=games.find(g=>g.importKey28===key&&(!sys||g.system===sys)),base={...info,system:sys,name,archive,entry:info.entry||entries.find(e=>romSystems28(e.name).length)?.path||entries[0]?.path||'',size:entries.reduce((n,x)=>n+x.size,0),evidence:[...info.evidence],count:entries.length},c;if(cached)c={...base,system:cached.system,name:cached.name,version:cached.version,cover:cached.cover,engine:cached.engine,metadataOrigin:'Registro existente · sem nova leitura de metadados'};else try{c=await metadata28(extra,base)}catch(e){c={...base,metadataOrigin:'Nome do arquivo (alternativo)',warning:'Metadados não lidos: '+e.message}}return {...c,entries,possible,original:archive||name,archiveType:archive?ext28(archive):'',rawFile,key,sourceKey}}
function showImport28(){dlg10('Reconhecimento de jogos',note10('Somente os arquivos selecionados foram examinados. Confirme a plataforma e as informações antes de adicionar.')+candidates28.map((c,i)=>'<section class="import-card28"><strong>'+esc(c.original)+'</strong>'+field10('impName28_'+i,'Nome',c.name)+field10('impVersion28_'+i,'Versão',c.version||'')+'<label class="v4input">Plataforma<select class="field" id="impSys28_'+i+'"><option value="">Selecione...</option>'+platformOptions17(c.system)+'</select></label>'+note10(c.metadataOrigin+' · '+c.count+' arquivo(s) · '+(c.entry||'Sem arquivo inicial'))+(c.cover?'<img class="import-cover28" src="'+esc(c.cover)+'" alt="Capa encontrada">':'')+note10(c.warning||c.evidence.join('; ')||'Plataforma não confirmada')+(c.possible.length>1?note10('Extensão ambígua: escolha a plataforma.'):'' )+'</section>').join('')+'<label class="v4input">Organização<select class="field" id="impMode28"><option value="reference">Manter origem / registrar referência</option><option value="copy">Copiar ou extrair para a pasta Forja</option><option value="download">Extrair e baixar ROM individual (ZIP)</option></select></label>'+note10('A cópia real exige suporte à escolha de pasta com escrita. A origem não será apagada.'),'<button data-act="dismiss">Cancelar</button><button data-act="importConfirm28">Adicionar</button>')}
async function scan28(files,folder=false){if(busy28)return;busy28=true;let target=category||importTarget;try{candidates28=[];toast('Reconhecendo arquivos selecionados…');let fs=Array.from(files);if(fs.length>20000)throw Error('Selecione até 20 mil arquivos por vez');if(folder){let all=fs.map(source28),roots=new Set();for(let e of all){let p=e.path,m=p.match(/^(.*?)(?:\/(?:game\/options\.rpy|game\/script\.rpyc?|game\/[^/]+\.rpa|renpy\/__init__\.py|(?:www\/)?js\/(?:rpg_core|rmmz_core)\.js|Game\.ini|Game\.rvproj2?|Game\.rxproj|RPG_RT\.ldb))$/i);if(m)roots.add(m[1])}let sorted=[...roots].sort((a,b)=>a.length-b.length).filter((p,i,a)=>!a.slice(0,i).some(r=>p.startsWith(r+'/'))),used=new Set();for(let root of sorted.slice(0,100)){let entries=all.filter(e=>e.path.startsWith(root+'/'));entries.forEach(e=>used.add(e.path));candidates28.push(await candidate28(entries,base28(root),'',target))}fs=fs.filter(f=>!used.has(f.webkitRelativePath||f.name))}
for(let f of fs){if(candidates28.length>=100)break;let ext=ext28(f.name);if(['zip','jar'].includes(ext)){try{let es=(await zipIndex28(f)).map(e=>entry28(f,e));if(!es.length)throw Error('Pacote vazio');let c=await candidate28(es,stem28(f.name),f.name,target,f);if(ext==='jar'){c.entries=[source28(f)];c.entry=f.name;c.size=f.size}candidates28.push(c)}catch(err){candidates28.push({name:stem28(f.name),original:f.name,system:'',entries:[],count:0,warning:String(err.message),evidence:[],possible:[],metadataOrigin:'Não reconhecido',key:'',archive:f.name})}}
else if(['rar','7z','tar','jgp'].includes(ext)){candidates28.push({name:stem28(f.name),original:f.name,system:'',entries:[],count:0,warning:'Formato ainda não inspecionado. Extraia externamente para reconhecer o conteúdo.',evidence:[],possible:[],metadataOrigin:'Nome do arquivo',archive:f.name,key:''})}
else if(romSystems28(f.name).length||['bin','rom','iso','chd','cue'].includes(ext)||isPC10(target)&&!folder){let c=await candidate28([source28(f)],stem28(f.name),'',target,f);candidates28.push(c)}}
if(!candidates28.length){toast('Nenhum jogo reconhecido. Selecione uma pasta de jogo ou ROM.');return}showImport28()}catch(e){toast(e.message||'Falha ao reconhecer jogos')}finally{busy28=false}}
async function uniqueDir28(parent,name){for(let i=0;i<1000;i++){let n=leaf28(name)+(i?' ('+i+')':'');try{await parent.getDirectoryHandle(n);continue}catch(e){if(e.name!=='NotFoundError')throw e}try{await parent.getFileHandle(n);continue}catch(e){if(e.name!=='NotFoundError')throw e}return {name:n,handle:await parent.getDirectoryHandle(n,{create:true})}}throw Error('Não foi possível criar pasta exclusiva')}
async function writeEntry28(root,entry,path=entry.path){let parts=path28(path).split('/'),name=parts.pop(),d=root;for(let p of parts)d=await d.getDirectoryHandle(p,{create:true});let h=await d.getFileHandle(name,{create:true}),w=await h.createWritable();try{let f=await entry.get(MAX_FILE28);await w.write(f);await w.close()}catch(e){await w.abort?.().catch(()=>{});throw e}}
async function copyGame28(root,c){let sys=systems.find(s=>s.id===c.system);if(!sys)throw Error('Plataforma inválida');let brand=sys.brand==='Celular antigo'?'Celular':sys.brand,bd=await root.getDirectoryHandle(brand,{create:true}),sd=await bd.getDirectoryHandle(sys.name,{create:true}),{name,handle}=await uniqueDir28(sd,c.name);try{let es=c.entries,first=es[0]?.path.split('/')[0],strip=es.length>1&&es.every(e=>e.path.startsWith(first+'/'));for(let e of es)await writeEntry28(handle,e,strip?e.path.slice(first.length+1):e.path);try{let data=await sd.getDirectoryHandle('- Dados dos Jogos',{create:true}),gid='import28-'+c.key.slice(0,40)+'-'+c.system,gd=await data.getDirectoryHandle(safeName21(c.name)+' ['+safeName21(gid)+']',{create:true});await gd.getDirectoryHandle('Capas',{create:true})}catch(e){console.warn('Pasta de dados Capas:',e)}return root.name+'/'+brand+'/'+sys.name+'/'+name}catch(e){try{await sd.removeEntry(name,{recursive:true})}catch{}throw e}}
async function confirmImport28(){if(busy28)return;let valid=[];for(let [i,c] of candidates28.entries()){let system=$('#impSys28_'+i)?.value,name=$('#impName28_'+i)?.value.trim();if(!name||!system||!c.entries.length)continue;valid.push({...c,name,system,version:$('#impVersion28_'+i).value.trim()})}if(!valid.length){toast('Nenhum jogo reconhecido e confirmado');return}let mode=$('#impMode28').value,root=null;busy28=true;try{if(mode==='download'){if(valid.length!==1||valid[0].archiveType!=='zip')throw Error('Selecione um ZIP com uma ROM individual.');let c=valid[0],matches=c.entries.filter(e=>romSystems28(e.name).some(s=>s.id===c.system));if(matches.length!==1)throw Error('O ZIP não contém exatamente uma ROM identificada. Use extração para pasta.');let f=await matches[0].get(MAX_FILE28);download11(f,matches[0].name);toast('ROM extraída e baixada; pacote original preservado');modal=null;render();return}if(mode==='copy'){if(!window.showDirectoryPicker){toast('Este navegador não permite escrever em pastas. Escolha manter a origem.');return}if(valid.some(c=>c.entries.some(e=>e.size>MAX_FILE28||e.flags&1||e.method!==undefined&&![0,8].includes(e.method))||c.size>MAX_TOTAL28))throw Error('Limite de extração: 128 MB por entrada, 768 MB por jogo, sem criptografia');let h=await window.showDirectoryPicker({mode:'readwrite'});root=h.name==='.Forja'?h:await h.getDirectoryHandle('.Forja',{create:true})}let added=0,existing=0;for(let c of valid){let id='import28-'+c.key.slice(0,40)+'-'+c.system,old=games.find(g=>g.id===id||g.importKey28===c.key&&g.system===c.system);if(old){sourceFiles28.set(old.id,c.entries);if(!root||old.storage28==='copied'){existing++;continue}let copied=await copyGame28(root,c);old.folder=copied;old.storage28='copied';save();added++;continue}let path=root?await copyGame28(root,c):'';let g={id,name:c.name,system:c.system,engine:c.engine||'',version:c.version,filename:c.entry||c.original,folder:path||c.original,archive:c.archive||'',size:c.size,fileCount:c.count,evidence:c.evidence,metadataOrigin:c.metadataOrigin,importKey28:c.key,sourceKey28:c.sourceKey,storage28:path?'copied':'reference',...(c.cover?{cover:c.cover}:{})};games.push(g);sourceFiles28.set(id,c.entries);save();added++}modal=null;render();toast(added+' adicionados · '+existing+' já registrados')}catch(e){if(e.name!=='AbortError')toast(e.message||'Falha na importação. Originais preservados.')}finally{busy28=false}}
importFiles=function(files){let fs=Array.from(files);return scan28(fs,fs.some(f=>f.webkitRelativePath))};
const pcChangeBefore28=$('#pcFile10').onchange;
$('#pcFile10').onchange=function(e){if(e.target.dataset.kind==='archive'){let fs=Array.from(e.target.files);e.target.value='';return scan28(fs)}return pcChangeBefore28.call(this,e)};


// V28 — catálogos extraídos dos arquivos, traduções reversíveis e ZIP de arquivos modificados.
const trSupported28=()=>['vn','rpgm'].includes(selected?.system);
const oldTokens28=tokens11;
tokens11=function(t){return oldTokens28(t)+'|'+(String(t).match(/\\(?:[A-Za-z]+\[[^\]\r\n]*\]|[A-Za-z]+|[.!|^><{}$])|%(?:\d+\$)?[0-9.]*[sdif]|%\d+|\$\{[^}]+\}/g)||[]).sort().join('|')};
function extractRpy28(text){let lines=text.split(/(\r?\n)/),rows=[];let inside=false;for(let i=0;i<lines.length;i+=2){let l=lines[i];if(/^\s*label\s+[A-Za-z_][\w.]*\s*(?:\([^)]*\))?\s*:/.test(l))inside=true;if(/^\S/.test(l)&&!/^(?:label\s|#)/.test(l))inside=false;if(!inside)continue;let m=l.match(/^(\s+(?:(?!return\b|jump\b|call\b|scene\b|show\b|hide\b|play\b|queue\b|stop\b|voice\b|pause\b|with\b|image\b|define\b|default\b|screen\b|text\b|textbutton\b|python\b|extend\b)[A-Za-z_][\w.]*\s+)?)(\"(?:[^\"\\]|\\.)*\")(\s*(?:#.*)?)$/);if(!m)continue;try{let v=JSON.parse(m[2]);if(v.trim())rows.push({text:v,locator:[i],prefix:m[1],suffix:m[3]})}catch{}}return rows}
function extractRpg28(text){let obj=JSON.parse(text),rows=[];function walk(x,p,depth=0){if(depth>32||rows.length>10000||!x||typeof x!=='object')return;if(Array.isArray(x)){for(let i=0;i<x.length;i++)walk(x[i],[...p,i],depth+1);return}if(Number.isInteger(x.code)&&Array.isArray(x.parameters)){let z=x.parameters;if([401,405].includes(x.code)&&typeof z[0]==='string'&&z[0].trim())rows.push({text:z[0],locator:[...p,'parameters',0]});if(x.code===102&&Array.isArray(z[0]))for(let i=0;i<z[0].length;i++)if(typeof z[0][i]==='string'&&z[0][i].trim())rows.push({text:z[0][i],locator:[...p,'parameters',0,i]});if(x.code===402&&typeof z[1]==='string'&&z[1].trim())rows.push({text:z[1],locator:[...p,'parameters',1]});return}for(let k of ['events','pages','list'])if(Object.prototype.hasOwnProperty.call(x,k))walk(x[k],[...p,k],depth+1)}walk(obj,[]);return rows}
function translationType28(p,sys){return sys==='vn'&&/\.rpy$/i.test(p)?'rpy':sys==='rpgm'&&/(?:^|\/)(?:Map\d+|CommonEvents|Troops)\.json$/i.test(p)?'rpgjson':''}
async function translationEntries28(files){let fs=Array.from(files),out=[];for(let f of fs){if(ext28(f.name)==='zip'){for(let e of await zipIndex28(f))out.push(entry28(f,e))}else out.push(source28(f))}return out}
async function extractTranslation28(es){if(!trSupported28())throw Error('Selecione um jogo VN ou RPG Maker');let gameId=selected.id,ctx='game:'+gameId,t=P10.translations[ctx]??={source:[],translated:[],language:'pt-BR'},s=F11.trans[ctx]??={drafts:{},history:[],enabled:false,paused:false,report:[],outbox:[]},files=[],entries=[],sys=selected.system;let sorted=es.filter(e=>translationType28(e.path,sys)).sort((a,b)=>a.path.localeCompare(b.path));if(!sorted.length)throw Error('Não há scripts RPY legíveis ou arquivos de eventos MV/MZ suportados');if(sorted.length>500)throw Error('Selecione até 500 arquivos de texto');let bytesTotal=0;for(let e of sorted){bytesTotal+=e.size;if(bytesTotal>32*1024*1024)throw Error('Limite de 32 MB de scripts por catálogo');let f=await e.get(MAX_TEXT28),b=await bytes28(f),txt=dec28.decode(b),type=translationType28(e.path,sys),rows=type==='rpy'?extractRpy28(txt):extractRpg28(txt),hash=await sha28(b);if(!rows.length)continue;let fileId=(await sha28(enc28.encode(e.path))).slice(0,24);files.push({id:fileId,path:e.path,hash,type});for(let r of rows){let id=fileId+':'+r.locator.join('.');entries.push({id,text:r.text,fileId,locator:r.locator});if(entries.length>10000)throw Error('Limite de 10 mil textos por catálogo')}}if(!entries.length)throw Error('Nenhum diálogo reconhecido nos arquivos legíveis');if(JSON.stringify(entries).length>1700000)throw Error('Catálogo muito grande para armazenamento local. Selecione menos scripts.');
let previous=new Map((t.source||[]).map(e=>[e.id,e.text])),valid=new Map(entries.map(e=>[e.id,e.text]));if(t.translated?.length){s.history.unshift({time:Date.now(),entries:safe11(t.translated)});s.history=s.history.slice(0,4)}t.translated=(t.translated||[]).filter(e=>valid.get(e.id)===previous.get(e.id)&&valid.has(e.id));s.drafts=Object.fromEntries(Object.entries(s.drafts||{}).filter(([id])=>valid.has(id)&&valid.get(id)===previous.get(id)));t.source=entries;t.files28=files;t.language='pt-BR';s.enabled=false;s.report=[];sourceFiles28.set(gameId,es);save();render();dlg10('Diálogos extraídos',note10(entries.length+' textos em '+files.length+' arquivos. A tradução anterior foi preservada onde o original não mudou.')+note10('Somente diálogos literais RPY e eventos JSON MV/MZ são extraídos. RPA/RPYC, RGSS e expressões dinâmicas não são decodificados.'),'<button data-act="dismiss">Fechar</button><button data-act="translationAI11">Exportar para IA</button>')}
function multiZip28(files){let chunks=[],central=[],off=0,cdLen=0;for(let f of files){let name=enc28.encode(path28(f.path)),data=f.data instanceof Uint8Array?f.data:enc28.encode(f.data),crc=crc11(data),h=new Uint8Array(30+name.length),v=new DataView(h.buffer),cd=new Uint8Array(46+name.length),d=new DataView(cd.buffer);v.setUint32(0,0x04034b50,true);v.setUint16(4,20,true);v.setUint16(6,0x800,true);v.setUint32(14,crc,true);v.setUint32(18,data.length,true);v.setUint32(22,data.length,true);v.setUint16(26,name.length,true);h.set(name,30);d.setUint32(0,0x02014b50,true);d.setUint16(4,20,true);d.setUint16(6,20,true);d.setUint16(8,0x800,true);d.setUint32(16,crc,true);d.setUint32(20,data.length,true);d.setUint32(24,data.length,true);d.setUint16(28,name.length,true);d.setUint32(42,off,true);cd.set(name,46);chunks.push(h,data);central.push(cd);off+=h.length+data.length;cdLen+=cd.length}let end=new Uint8Array(22),d=new DataView(end.buffer);d.setUint32(0,0x06054b50,true);d.setUint16(8,files.length,true);d.setUint16(10,files.length,true);d.setUint32(12,cdLen,true);d.setUint32(16,off,true);return new Blob([...chunks,...central,end],{type:'application/zip'})}
async function patchTranslation28(es){let gameName=selected?.name||'Jogo',t=data10('translations'),s=state11(),approved=new Map((t.translated||[]).map(e=>[e.id,e.text])),result=[],n=0;if(!t.files28?.length||!approved.size)throw Error('Extraia os diálogos e salve uma revisão válida primeiro');for(let meta of t.files28){let e=es.find(e=>e.path===meta.path);if(!e)throw Error('Arquivo original ausente: '+meta.path);let b=await bytes28(await e.get(MAX_TEXT28));if(await sha28(b)!==meta.hash)throw Error('Arquivo original modificado: '+meta.path+'. Extraia novamente.');let txt=dec28.decode(b),rows=t.source.filter(r=>r.fileId===meta.id),changes=rows.filter(r=>approved.has(r.id)&&approved.get(r.id)!==r.text&&tokens11(approved.get(r.id))===tokens11(r.text));if(!changes.length)continue;if(meta.type==='rpy'){let lines=txt.split(/(\r?\n)/),current=new Map(extractRpy28(txt).map(r=>[r.locator[0],r]));for(let r of changes){let old=current.get(r.locator[0]);if(!old||old.text!==r.text)throw Error('Diálogo original divergente');lines[r.locator[0]]=old.prefix+JSON.stringify(approved.get(r.id))+old.suffix;n++}txt=lines.join('')}else{let obj=JSON.parse(txt),verified=new Map(extractRpg28(txt).map(r=>[r.locator.join('.'),r.text]));for(let r of changes){let loc=r.locator;if(!Array.isArray(loc)||verified.get(loc.join('.'))!==r.text)throw Error('Localização do evento inválida');let p=loc.slice(0,-1).reduce((o,k)=>o[k],obj),k=loc[loc.length-1];if(p[k]!==r.text)throw Error('Evento original divergente');p[k]=approved.get(r.id);n++}txt=JSON.stringify(obj,null,2)}result.push({path:meta.path,data:txt})}if(!result.length)throw Error('Nenhum texto modificado e validado');result.push({path:'_FORJA_TRADUCAO_LEIA.txt',data:'Cópia de arquivos traduzidos. Originais não alterados. Verifique a compatibilidade no motor antes de instalar. Preserve um backup. '+n+' textos.'});download11(multiZip28(result),'Forja-Traducao-'+leaf28(gameName)+'.zip');toast(n+' textos em cópias traduzidas. Originais preservados.')}
function translationPicker28(patch){if(!trSupported28()){toast('Selecione um jogo de VN ou RPG Maker');return}scope4='game';patchMode28=patch;dlg10(patch?'Gerar arquivos traduzidos':'Extrair diálogos do jogo',note10(patch?'Selecione novamente os mesmos arquivos originais, com os mesmos caminhos. O Forja verificará a integridade e gerará um ZIP separado.':'Selecione a pasta do jogo, scripts RPY, eventos JSON MV/MZ ou ZIP com os arquivos legíveis.')+item('Selecionar arquivos / ZIP','folder','','trFiles28')+item('Selecionar pasta do jogo','folderopen','','trFolder28')+(sourceFiles28.has(selected.id)?item('Usar arquivos selecionados nesta sessão','check','','trSession28'):''))}
async function translationInput28(es){if(busy28)return;busy28=true;try{if(patchMode28)await patchTranslation28(es);else await extractTranslation28(es)}catch(e){toast(e.message||'Falha na tradução')}finally{busy28=false}}
for(let id of ['trFiles28','trFolder28'])$('#'+id).onchange=async e=>{let fs=Array.from(e.target.files);e.target.value='';if(fs.length)try{await translationInput28(await translationEntries28(fs))}catch(err){toast(err.message)}};
const beforeTrPage28=translationPage10;
translationPage10=function(){let h=beforeTrPage28();return h.replace('</main>',group('Arquivos do jogo',item('Extrair diálogos dos arquivos','folder','RPY legível e eventos MV/MZ','extractTr28')+item('Gerar cópias de arquivos traduzidos','save','ZIP separado; sem substituir originais','patchTr28')+note10('Ren’Py compilado/RPA e RPG Maker clássico precisam de integração dos motores. A tradução offline ainda não está instalada.'))+'</main>')};
const beforeExport28=exportTr11;
exportTr11=function(mode,destination){let t=data10('translations'),entries=mode==='translated'?t.translated:t.source;if(!entries.length){toast('Nenhum texto disponível');return}let name=(mode==='translated'?'forja-traducao':'forja-traduzir')+'-'+leaf28(selected?.name||'jogo'),json=JSON.stringify({language:'pt-BR',entries:entries.map(e=>({id:e.id,text:e.text}))},null,2);if(destination==='local'){let s=state11();s.outbox.unshift({name:name+'.zip',time:Date.now(),json});s.outbox=s.outbox.slice(0,3);save();toast('Salvo nos arquivos do Forja (virtual)');return}let blob=zip11(name+'.json',json);if(destination==='folder'&&window.showSaveFilePicker){window.showSaveFilePicker({suggestedName:name+'.zip',types:[{description:'ZIP',accept:{'application/zip':['.zip']}}]}).then(async h=>{let w=await h.createWritable();await w.write(blob);await w.close();toast('Arquivo salvo')}).catch(e=>{if(e.name!=='AbortError')toast('Não foi possível salvar. Use Baixar ZIP.')})}else{download11(blob,name+'.zip');if(destination==='folder')toast('Navegador sem escolha de pasta; ZIP baixado')}};
const oldGlobal28=globalTree21;
globalTree21=function(){let list=oldGlobal28(),tr=list.find(x=>x.key==='translations'),prior=tr.children;tr.children=()=>[...prior(),...Object.entries(F11.trans).flatMap(([k,s])=>{let g=games.find(g=>'game:'+g.id===k);return (s.outbox||[]).map((o,i)=>({...file21((g?leaf28(g.name)+' - ':'')+o.name,o.json,'ZIP de tradução · armazenamento virtual'),zip28:o}))})];return list};
const oldMenu28=menu18;
menu18=function(){let h=oldMenu28();if(['home','category','manufacturer','library'].includes(page))h=h.replace('<div class="menu menu18">','<div class="menu menu18">'+menuRow('Atualizar biblioteca','restart','manualScan28'));return h};
const oldAct28=act;
act=function(a){let [cmd,...ps]=a.split(':'),v=ps.join(':');switch(cmd){
case'manualScan28':dlg10('Atualizar biblioteca',note10('A varredura só acontece quando você escolhe arquivos ou pastas. Os jogos já cadastrados permanecem na biblioteca.')+item('Selecionar pasta para varredura','folder','','pickfolder')+item('Selecionar jogos ou pacotes','folderopen','','pick'));return;
case'archivePC':importTarget=category;file10('archive','.zip,.rar,.7z,.tar,.jgp,.jar');return;
case'importConfirm28':confirmImport28();return;
case'translationAI11':if(trSupported28()){scope4='game';let t=data10('translations');dlg10('Tradução por IA externa',item('Extrair diálogos dos arquivos','folder','VN e RPG Maker MV/MZ','extractTr28')+item('Selecionar textos originais','folder','TXT, JSON, RPY','textSourcePC')+item('Exportar textos em ZIP','upload',t.source.length+' entradas','exportChoice11:source')+item('Copiar comando','key','','translationPrompt')+item('Importar tradução ZIP ou JSON','download','','translationZipPick11')+item('Exportar revisão em ZIP','save','','exportChoice11:translated')+item('Gerar cópias traduzidas do jogo','save','','patchTr28'));return}break;
case'translationPrompt':{let t='Traduza apenas text para PT-BR. Preserve IDs, estrutura JSON, variáveis, tags e códigos. Devolva o JSON completo.';if(navigator.clipboard?.writeText)navigator.clipboard.writeText(t).then(()=>toast('Comando copiado')).catch(()=>dlg10('Copiar comando','<textarea class="field" readonly rows="5">'+esc(t)+'</textarea>'));else dlg10('Copiar comando','<textarea class="field" readonly rows="5">'+esc(t)+'</textarea>');return}
case'extractTr28':translationPicker28(false);return;
case'patchTr28':translationPicker28(true);return;
case'trFiles28':$('#trFiles28').click();return;
case'trFolder28':$('#trFolder28').click();return;
case'trSession28':if(selected&&sourceFiles28.has(selected.id))translationInput28(sourceFiles28.get(selected.id));return;
case'commitDraftYes11':{let t=data10('translations'),s=state11(),{good,bad}=validateDraft11(),old=new Map(t.translated.map(e=>[e.id,e]));for(let e of good)old.set(e.id,e);history11();t.translated=t.source.map(e=>old.get(e.id)).filter(e=>e&&typeof e.text==='string');let keep=new Set(bad.map(e=>e.id));s.drafts=Object.fromEntries(Object.entries(s.drafts).filter(([id])=>keep.has(id)));save();modal=null;render();toast('Revisão salva; entradas rejeitadas preservadas');return}
case'folderDownload21':if(fileNode21?.zip28){let o=fileNode21.zip28;download11(zip11(o.name.replace(/\.zip$/i,'.json'),o.json),o.name);return}break;
}oldAct28(a)};

// Tradução local opcional: somente modelos já disponíveis no navegador.
let offlineRun28=false;
function offlineDialog28(){dlg10('Tradução offline',note10('Utiliza somente um tradutor instalado e disponível no próprio navegador. Não baixa modelos automaticamente nem envia textos a uma IA externa. Se o navegador não oferecer esse recurso, use a tradução por IA externa.')+'<label class="v4input">Idioma original<select id="offlineLang28" class="field"><option value="en">Inglês</option><option value="ja">Japonês</option><option value="es">Espanhol</option><option value="fr">Francês</option><option value="de">Alemão</option><option value="ko">Coreano</option><option value="zh">Chinês</option><option value="pt">Português</option></select></label>'+item('Gerenciar referências de modelos','chip','','modelsOld28'),'<button data-act="dismiss">Cancelar</button><button data-act="offlineRun28">Traduzir até 100 textos</button>')}
async function offlineTranslate28(){if(offlineRun28||busy28)return;if(!trSupported28()){toast('Selecione um jogo de VN ou RPG Maker');return}let lang=$('#offlineLang28')?.value||'en';if(lang==='pt'){toast('O idioma original já é português. Nenhum texto alterado.');return}scope4='game';let t=data10('translations'),s=state11(),gameId=selected.id,api=globalThis.Translator;if(!api?.availability||!api?.create){toast('Tradutor offline indisponível neste navegador');return}if(!t.source.length){toast('Extraia os textos originais primeiro');return}offlineRun28=true;busy28=true;let translator;try{let options={sourceLanguage:lang,targetLanguage:'pt'};if(await api.availability(options)!=='available'){toast('Modelo offline ainda indisponível. Nenhum download automático realizado.');return}translator=await api.create(options);let existing=new Set(t.translated.map(e=>e.id)),pending=t.source.filter(e=>!existing.has(e.id)&&!Object.prototype.hasOwnProperty.call(s.drafts,e.id)).slice(0,100),good=0,bad=[];for(let e of pending){let text=await translator.translate(e.text);if(typeof text==='string'&&text.trim()&&tokens11(text)===tokens11(e.text)){s.drafts[e.id]=text;good++}else bad.push({id:e.id,reason:'Variáveis ou códigos divergentes na tradução offline'})}s.report=[...s.report,...bad].slice(-10000);save();if(selected?.id===gameId){modal=null;render();toast(good+' rascunhos criados · '+bad.length+' rejeitados. Revise antes de aplicar.')}}catch(e){toast(e.message||'Tradutor offline indisponível')}finally{translator?.destroy?.();offlineRun28=false;busy28=false}}
const actBeforeOffline28=act;act=function(a){if(a==='offline11'){offlineDialog28();return}if(a==='modelsOld28'){actBeforeOffline28('offline11');return}if(a==='offlineRun28'){offlineTranslate28();return}actBeforeOffline28(a)};


// V29 — revisão de integração. O protótipo continua sem motores nativos.
const assetVersion29='6f61874b16889ffa681f05d19c741bed87c0e0fc41b52cddd39b5aa240c8cc47';
async function loadAssets29(){try{let r=await fetch('/assets/forja-buttons.json?v='+assetVersion29);if(!r.ok)throw Error('Pacote não disponível');let p=validatePack13(await r.json());if(Object.keys(p.paths).length!==494)throw Error('Pacote incompleto');original13=p;packStatus13='Pacote integrado · 494 desenhos';if(!modal&&!editMode)render()}catch(e){try{let p=await readPack13();if(p)original13=validatePack13(p)}catch{}packStatus13=original13?'Pacote local':'Pacote integrado indisponível; desenhos de reserva';if(!modal&&!editMode)render()}}
const packStatusBefore29=packStatusText13;
packStatusText13=function(){return original13?Object.keys(original13.paths).length+' desenhos Forja disponíveis':packStatus13};
const colors29=settingsData['Aparência dos controles'][0][1].find(x=>x[0]==='Estilo de botões');if(colors29)colors29[4]=['Branco','Dourado'];
for(let k of Object.keys(prefs))if(k.endsWith('|Aparência dos controles|Estilo de botões')&&prefs[k]==='Grafite')prefs[k]='Branco';
for(let group of Object.values(V4.profiles))for(let p of Object.values(group||{}))if(p?.appearance?.['Estilo de botões']==='Grafite')p.appearance['Estilo de botões']='Branco';
const artPrior29=artPath13;
artPath13=function(b,s=system4(),m=visualModel11(b)){let common={'Captura':'14_forja/captura_de_tela.png','Captura de tela':'14_forja/captura_de_tela.png','Teclado':'13_vn_rpgm/teclado.png','Menu':'14_forja/forja.png','Forja':'14_forja/forja.png','Ocultar':'14_forja/ocultar.png','Mostrar':'14_forja/mostrar.png','Salvar estado':'03_comandos/salvar.png','Carregar estado':'03_comandos/carregar.png','Configurações':'14_forja/configuracoes.png'};let p=common[b];if(p&&packUrl13(p))return p;return artPrior29(b,s,m)};
function scopeChain29(){let s=system4(),keys=[scopeKey4()];if(scope4==='game'&&selected)keys.push('console:'+s);keys.push('global');return [...new Set(keys)]}
const previousStyles29=styles4;
styles4=function(){let s=system4(),keys=scopeChain29(),own=keys[0]+'|'+s,local=V4.controlStyles[own];if(local)return local;if(Array.isArray(V4.configs['layout:'+own]))return editMode?(V4.controlStyles[own]={}):{};let inherited={};for(let k of keys.slice(1)){let id=k+'|'+s,st=V4.controlStyles[id];if(st||Array.isArray(V4.configs['layout:'+id])){inherited=st||{};break}}
if(editMode&&layoutTx14){V4.controlStyles[own]=clone14(inherited);return V4.controlStyles[own]}return inherited};
const layoutPrior29=gameLayout;
gameLayout=function(){let s=system4(),keys=scopeChain29(),custom=keys.some(k=>Array.isArray(V4.configs['layout:'+k+'|'+s]))||Array.isArray(layouts[s]);let a;
if(!custom&&['vn','rpgm'].includes(s))a=[['Captura',40,7,'menub'],['Menu',60,7,'menub'],['Teclado',15,7,'menub'],['Ocultar',85,7,'menub'],['D-pad',15,76,'pad'],['Enter',88,74,''],['Escape',76,85,''],['Space',50,91,'menub']];
else if(!custom&&s==='x68')a=[['Captura',40,7,'menub'],['Menu',60,7,'menub'],['Teclado',15,7,'menub'],['D-pad',15,76,'pad'],['Enter',88,74,''],['Escape',76,85,'']];
else a=layoutPrior29();
if(!Array.isArray(a))a=[];let seen=new Set(),out=[];for(let x of a){if(!Array.isArray(x)||typeof x[0]!=='string')continue;let b=x[0]==='Forja'?'Menu':x[0];if(seen.has(b))continue;seen.add(b);out.push([b,Math.max(0,Math.min(100,Number(x[1])||0)),Math.max(0,Math.min(100,Number(x[2])||0)),x[3]||''])}if(!seen.has('Menu'))out.push(['Menu',60,7,'menub']);return out};
const renderGamePrior29=renderGame;
renderGame=function(){let h=renderGamePrior29();if(hideOverlay&&!editMode)h=h.replace(/<div class="game-hint">[\s\S]*?<\/div>/,'');return h};
const currentStart29=startGame;
startGame=function(){if(selected?.system==='android'||(!selected&&category==='android')){dlg10('Android antigo',note10('A execução de aplicativos Android depende da integração nativa. Nesta versão web, a categoria serve para organizar os arquivos.'));return}if(selected){scope4='game';chosenConsole4=null}currentStart29()};
const oldMapValue29=mapValue11;
mapKey=function(b){return scopeKey4()+'|'+mappingTitle+'|'+b};
function localMap29(b,player=mappingTitle){for(let k of scopeChain29()){let val=mappings[k+'|'+player+'|'+b];if(val!==undefined)return {value:val,source:k==='global'?'Geral':k.startsWith('console:')?'Console':'Jogo'}}return {value:[],source:''}}
mapValue11=function(b){let u=F11.universal,by=u?.byPlayer?.[mappingTitle],v=by&&Object.prototype.hasOwnProperty.call(by,b)?by[b]:mappingTitle==='Jogador 1'?u?.values?.[b]:undefined;if(u?.active&&v!==undefined)return {value:v,source:'Universal'};return localMap29(b)};
const legacyUniversal29=!!prefs['global|Controles|Mapeamento universal'];
if(legacyUniversal29){let byPlayer={};for(let [k,v] of Object.entries(mappings)){if(!k.startsWith('universal|'))continue;let [,p,...b]=k.split('|');(byPlayer[p]??={})[b.join('|')]=v}if(Object.keys(byPlayer).length){F11.universal??={active:true,values:{}};F11.universal.byPlayer={...byPlayer,...F11.universal.byPlayer}}prefs['global|Controles|Mapeamento universal']=false}
for(let [g,rows] of settingsData['Controles']){let ix=rows.findIndex(r=>r[0]==='Mapeamento universal');if(ix>=0)rows.splice(ix,1)}
for(let [g,rows] of settingsData['Aparência dos controles'])for(let r of rows)if(r[0]==='Botões originais do Forja'){r[2]='Pacote integrado · 494 desenhos; pacote local opcional'}
const catalogPrior29=catalogGroups12;
catalogGroups12=function(){let seen=new Set();return catalogPrior29().map(([g,a])=>[g,a.filter(b=>!seen.has(b)&&(seen.add(b),true))]).filter(([,a])=>a.length)};
const oldAct29=act;
act=function(a){if(a==='translationPC'){if(!selected){toast('Escolha um jogo para acessar sua tradução');return}scope4='game';chosenConsole4=null}
if(a==='universalSave11'){let byPlayer={};for(let player of ['Jogador 1','Jogador 2','Jogador 3','Jogador 4']){let vals={};for(let b of buttons()){let v=localMap29(b,player).value;if(Array.isArray(v)?v.length:v)vals[b]=safe11(v)}byPlayer[player]=vals}F11.universal={active:true,values:byPlayer['Jogador 1'],byPlayer};save();modal=null;render();toast('Perfil universal ativado');return}
if(a==='gameConfigDelete'&&selected){dlg10('Excluir configuração individual?',note10('Somente preferências, controles e combos próprios deste jogo serão removidos. Biblioteca, capas, saves e traduções permanecem.'),'<button data-act="dismiss">Cancelar</button><button data-act="gameConfigDeleteYes29">Excluir</button>');return}
if(a==='gameConfigDeleteYes29'&&selected){let k='game:'+selected.id;for(let x of Object.keys(V4.configs))if(x===k||x.startsWith('layout:'+k+'|')||x.startsWith(k+'|'))delete V4.configs[x];for(let x of Object.keys(prefs))if(x.startsWith(k+'|'))delete prefs[x];for(let x of Object.keys(mappings))if(x.startsWith(k+'|'))delete mappings[x];for(let x of Object.keys(V4.controlStyles))if(x.startsWith(k+'|'))delete V4.controlStyles[x];delete V4.combos[k];delete V4.activeProfiles[k];chosenConsole4=selected.system;scope4='console';modal=null;save();render();toast('Configuração removida. Dados do jogo preservados.');return}
oldAct29(a)};
const priorKeyRender32=render;render=function(){let field=keyPanel32&&keyTarget32?.id,priorPage=keyPage32,priorModal=modal;if(keyPanel32&&(keyPage32!==page||modal?.type==='gamemenu'))closeKey32();priorKeyRender32();if(keyPanel32&&keyTarget32&&!editable32(keyTarget32)){let replacement=field&&document.getElementById(field);if(priorPage===page&&priorModal===modal&&editable32(replacement)){rememberKeyTarget32(replacement);useKeyMode32(replacement)}else closeKey32()}if(keyPanel32&&focusMode15)ensureFocus15();};
const priorKeyModal32=renderModal;renderModal=function(){if(keyPanel32&&modal?.type==='gamemenu')closeKey32();priorKeyModal32()};
window.visualViewport?.addEventListener('resize',()=>{adapt15();keyBounds32()});
// V36 — pacote de identidade visual, sem alterar os desenhos originais.
// Identidade do aplicativo: somente a logo própria do Forja.
function logoMarkup36(name,cls=''){if(name!=='Forja')return '';return '<img class="'+cls+' theme-logo37" src="/assets/logos/forja_logo.svg" alt="Forja" draggable="false">'}
// Cabeçalho apenas com o nome; a logo do aplicativo continua no ícone.

// V38 — biblioteca, ações separadas e capas por proporção.
const shapes38=[['1x1','Quadrado','1:1'],['3x4','Retrato','3:4'],['4x3','Paisagem','4:3']];
const coverSlots38=[['capa','Capa geral',''],...shapes38];
const coverName38=(shape,ext='png')=>shape+'.'+ext;
function shape38(){let v=prefs['cover.shape.'+viewKey()];return shapes38.some(x=>x[0]===v)?v:'3x4'}
let coverRecords38={},coverUrls38={},coverFolderHandles38={},viewDraft38=null;
async function coverDB38(key,write=false,value){let db=await db13();try{return await new Promise((res,rej)=>{let tx=db.transaction('pack',write?'readwrite':'readonly'),st=tx.objectStore('pack'),r=write?st.put(value,key):st.get(key);tx.oncomplete=()=>res(r.result);tx.onerror=()=>rej(tx.error);tx.onabort=()=>rej(tx.error||Error('Armazenamento cancelado'))})}finally{db.close()}}
function coverKey38(id,shape){return id+'|'+shape}
function refreshCoverUrls38(){for(let url of Object.values(coverUrls38))URL.revokeObjectURL(url);coverUrls38={};for(let [k,r] of Object.entries(coverRecords38))if(r?.blob instanceof Blob)coverUrls38[k]=URL.createObjectURL(r.blob)}
async function initCovers38(){try{coverRecords38=await coverDB38('covers38')||{};coverFolderHandles38=await coverDB38('coverFolders38')||{};refreshCoverUrls38();if(!modal&&!inGame15()&&(Object.keys(coverRecords38).length||Object.keys(coverFolderHandles38).length))render()}catch(e){console.warn('Capas:',e)}}
function size106(g){
  const unit=n=>!Number.isFinite(n)||n<0?'Tamanho desconhecido':n>=1073741824?(n/1073741824).toFixed(2)+' GB':n>=1048576?(n/1048576).toFixed(1)+' MB':n>=1024?Math.round(n/1024)+' KB':n+' B';
  const archiveSize=g.extractedRoot61&&Number.isSafeInteger(g.extractedGameBytes108)?unit(g.extractedGameBytes108)+' do jogo':unit(g.unpackedSize60)+(['nes','snes','n64','gb','gbc','gba','ps1',...(typeof classic158==='undefined'?[]:classic158)].includes(g.system)?' da ROM':' descompactado (estimativa)');
  return (g.archiveMember60?unit(g.size)+' (pacote) · '+archiveSize:unit(g.size))+
    (g.region106?' · '+esc(g.region106):'')+(g.revision106!=null?' · Revisão '+esc(g.revision106):'');
}
const external106=new Map(),nativeOriginal38=new Map();
function originalKey38(g){return JSON.stringify([g.id,g.sha106||'',g.sourceUri53||''])}
function coverIdentities38(g){
  const ids=[g.id,...(Array.isArray(g.aliases106)?g.aliases106:[])].filter(id=>typeof id==='string'&&id);
  return [...new Set(ids)];
}
function coverRecordKey38(g,shape){
  const current=coverKey38(g.id,shape);
  if(Object.prototype.hasOwnProperty.call(coverRecords38,current))return current;
  let found='',value,foundValue=false;
  for(const id of coverIdentities38(g).slice(1)){
    const key=coverKey38(id,shape);
    if(!Object.prototype.hasOwnProperty.call(coverRecords38,key))continue;
    if(foundValue&&value!==coverRecords38[key])return '';
    found=key;value=coverRecords38[key];foundValue=true;
  }
  return foundValue?found:'';
}
function exactCover38(g,shape){const key=coverRecordKey38(g,shape);return key?coverRecords38[key]:undefined}
function externalRecord38(g){
  if(external106.has(g.id))return external106.get(g.id);
  let found,foundValue=false;
  for(const id of coverIdentities38(g).slice(1))if(external106.has(id)){
    const value=external106.get(id);
    if(foundValue&&value!==found)return null;
    found=value;foundValue=true;
  }
  return foundValue?found:undefined;
}
function coverFolderKey38(g){
  if(Object.prototype.hasOwnProperty.call(coverFolderHandles38,g.id))return g.id;
  let found='',value,foundValue=false;
  for(const id of coverIdentities38(g).slice(1))if(Object.prototype.hasOwnProperty.call(coverFolderHandles38,id)){
    const handle=coverFolderHandles38[id];
    if(foundValue&&value!==handle)return '';
    found=id;value=handle;foundValue=true;
  }
  return foundValue?found:'';
}
function customCover38(g,shape){
  const key=coverRecordKey38(g,shape)||coverKey38(g.id,shape),record=exactCover38(g,shape),local=coverUrls38[key]||'',external=externalRecord38(g);
  if(external?.[shape])return external[shape];
  return record?.external108===true&&externalRecord38(g)?'':local;
}
// A decoded game-source preview is only a cache. A verified cover from
// the game's external Capas folder takes precedence after refresh.
function originalPreview126(g){return externalRecord38(g)?.original||nativeOriginal38.get(originalKey38(g))||''}
function coverSrc38(g,shape){return customCover38(g,shape)||customCover38(g,'capa')||(coverValid(g.cover)?g.cover:originalPreview126(g))}
function bestCover38(g){return coverSrc38(g,shape38())}
function frameKey116(g,shape){return 'cover.frame.'+(g.sha106||g.id)+'|'+shape}
function frameStyle116(v){
  if(!Array.isArray(v)||v.length!==3||!v.every(Number.isFinite))return '';
  const [z,x,y]=v;
  return 'transform:scale('+Math.max(1,Math.min(3,z/100))+');transform-origin:'+x+'% '+y+'%;object-position:'+x+'% '+y+'%';
}
function frame116(g){
  const shape=shape38();
  return frameStyle116(prefs[frameKey116(g,customCover38(g,shape)?shape:'capa')]);
}
function facts156(g){
  if(!g.catalogue156)return '';
  const m=metadata156(g);
  const facts=[m.year,m.genres[0],m.players?players156(m.players):''].filter(Boolean);
  return facts.length?'<small class="facts156">'+esc(facts.join(' · '))+'</small>':'';
}
const oldCover38=gameCover;gameCover=function(g){let u=bestCover38(g);return u?'<span class="thumb game-cover" style="overflow:hidden"><img style="'+frame116(g)+'" src="'+esc(u)+'" alt="" loading="lazy" decoding="async" draggable="false"></span>':oldCover38(g)};
listGames=function(gs){let filtered=gs.filter(g=>match156(g,search));sortGames17(filtered);if(!filtered.length)return '<div class="empty">'+I(tab==='Favoritos'?'star':tab==='Histórico'?'history':'game')+'<div>Nenhum jogo encontrado</div><small>Toque em + para adicionar jogos.</small></div>';return '<div class="game-collection '+viewClass()+' cover-shape38-'+shape38()+'">'+filtered.map(g=>'<div class="romrow game-row38"><button class="game-open38" data-act="continue38:'+esc(g.id)+'" aria-label="Continuar '+esc(g.name)+'">'+gameCover(g)+'<span class="info"><strong>'+esc(g.name)+'</strong><small>'+esc(platform156(systems.find(s=>s.id===g.system))||'Sem categoria')+' · '+(g.version?'Versão '+esc(g.version)+' · ':'')+size106(g)+'</small>'+facts156(g)+'</span></button>'+(g.favorite?'<span class="game-star">'+I('star')+'</span>':'')+'<button class="game-more38" data-act="game:'+esc(g.id)+'" aria-label="Opções de '+esc(g.name)+'">'+I('more')+'</button></div>').join('')+'</div>'};
function viewChoices38(){let group=(title,options,key)=>'<section class="view-group38"><h3>'+title+'</h3><div class="view-buttons38" style="--count38:'+options.length+'">'+options.map(([v,label,mini])=>'<button data-act="viewSelect38:'+key+'|'+v+'" aria-pressed="'+(viewDraft38[key]===v)+'" class="'+(viewDraft38[key]===v?'active38':'')+'">'+(mini||'')+'<span>'+label+'</span></button>').join('')+'</div></section>';return '<div class="view-config38">'+group('Visualização',[['Lista','Lista',I('menu')],['Grade','Grade',I('grid')]],'mode')+group('Tamanho',[['pequena','Pequena'],['média','Média'],['grande','Grande']],'size')+group('Capa',shapes38.map(([id,label,ratio])=>[id,label+' ('+ratio+')','<i class="ratio-preview38 ratio-'+(id==='capa'?'1x1':id)+'"></i>']),'shape')+'</div>'}
viewDialog17=function(){let [mode,size]=viewMode().split(' ');if(page==='browser'&&!prefs['view.'+viewKey()]){mode='Grade';size='média'}viewDraft38={key:viewKey(),mode,size,shape:shape38()};dlg10('Visualização',viewChoices38(),'<button data-act="dismiss">Cancelar</button>'+(page==='browser'?'':'<button data-act="viewAll106">Aplicar a todos os jogos</button>')+'<button data-act="viewApply38">Aplicar</button>')};
function updateView38(k,v){if(!viewDraft38)return;let valid={mode:['Lista','Grade'],size:['pequena','média','grande'],shape:shapes38.map(x=>x[0])};if(!valid[k]?.includes(v))return;viewDraft38[k]=v;document.querySelectorAll('[data-act^="viewSelect38:"]').forEach(e=>{let [a,b]=e.dataset.act.slice(13).split('|'),on=viewDraft38[a]===b;e.classList.toggle('active38',on);e.setAttribute('aria-pressed',String(on))})}
function coverExt38(file){let ext=String(file.name||'').split('.').pop().toLowerCase();return ['jpg','jpeg','png','webp'].includes(ext)?ext:''}
async function validateCover38(file){let ext=coverExt38(file);if(!ext||file.size>20*1024*1024)throw Error('Use JPG, JPEG, PNG ou WebP de até 20 MB.');let b=new Uint8Array(await file.slice(0,16).arrayBuffer()),jpg=b[0]===255&&b[1]===216&&b[2]===255,png=[137,80,78,71,13,10,26,10].every((n,i)=>b[i]===n),webp=String.fromCharCode(...b.slice(0,4))==='RIFF'&&String.fromCharCode(...b.slice(8,12))==='WEBP';if(!(ext==='png'?png:ext==='webp'?webp:jpg))throw Error('Formato de imagem não corresponde à extensão.');let url=URL.createObjectURL(file);try{let img=new Image();await new Promise((res,rej)=>{img.onload=res;img.onerror=()=>rej(Error('Imagem inválida'));img.src=url});if(!img.naturalWidth||!img.naturalHeight||img.naturalWidth*img.naturalHeight>50000000)throw Error('Dimensão de imagem inválida ou muito grande.');return {blob:new Blob([file],{type:png?'image/png':webp?'image/webp':'image/jpeg'}),ext,width:img.naturalWidth,height:img.naturalHeight}}finally{URL.revokeObjectURL(url)}}
function coverRows38(g){return '<section class="cover-edit38"><h3>Capas</h3>'+'<button class="cover-sync38" data-act="singleArt109">Gerenciar capas e alternativas</button>' +coverSlots38.map(([id,label,ratio])=>{let u=customCover38(g,id),r=exactCover38(g,id);return '<div class="cover-edit-row38"><div class="cover-preview38 ratio-'+(id==='capa'?'1x1':id)+'">'+(u?'<img src="'+esc(u)+'" alt="">':I('screen'))+'</div><span><strong>'+label+(ratio?' ('+ratio+')':'')+'</strong><small>'+esc(coverName38(id,window.writeExternal106?'png':r?.ext||'png'))+'</small></span><button data-act="pickCover38:'+id+'" aria-label="Adicionar capa '+(ratio||'geral')+'">'+I('add')+'</button>'+(customCover38(g,id)?'<button data-act="removeCover38:'+id+'" aria-label="Remover capa '+(ratio||'geral')+'">'+I('trash')+'</button>':'')+'</div>'}).join('')+'<button class="cover-sync38" data-act="syncCovers38">'+I('folder')+' Sincronizar pasta Capas</button><small class="cover-note38">JPG, JPEG, PNG ou WebP. Use os nomes indicados. A capa geral se adapta aos três formatos. Cada capa específica tem prioridade.</small></section>'}
function updateCoverEditor38(g){let section=document.querySelector('.cover-edit38');if(section&&editGame10===g.id){section.outerHTML=coverRows38(g);ensureFocus15()}else if(!modal&&!inGame15())render()}
const prevImportForm38=importForm10;importForm10=function(c,editing=false){prevImportForm38(c,editing);if(editing&&selected){let a=document.querySelector('.dialog .dialog-actions');a?.insertAdjacentHTML('beforebegin',form156(selected)+coverRows38(selected));showTags156();
const form=$('.fields156');if(form){
  $('#pcSystem10').addEventListener('change',updatePlayers156);
  $('#adjustPlayers156')?.addEventListener('click',e=>{updatePlayers156();e.currentTarget.remove()});
  form.addEventListener('input',showTags156);$('#addGenre156').onchange=e=>{
  const input=$('#genres156');input.value=names156(input.value+';'+e.target.value).join('; ');e.target.value='';showTags156()
};$('.dialog').classList.add('edit156')}ensureFocus15()}};
async function storeCovers38(next){await coverDB38('covers38',true,next);coverRecords38=next;refreshCoverUrls38()}
async function writeCoverFolder38(g,shape,record){if(window.writeExternal106)return window.writeExternal106(g,shape,record);let h=coverFolderHandles38[coverFolderKey38(g)];if(!h)return false;try{if(h.queryPermission&&await h.queryPermission({mode:'readwrite'})!=='granted')return false;let f=await h.getFileHandle(coverName38(shape,record.ext),{create:true}),w=await f.createWritable();try{await w.write(record.blob);await w.close()}catch(e){await w.abort().catch(()=>{});throw e}return true}catch(e){console.warn('Pasta Capas:',e);return false}}
function readyForCover150(g){return window.ForjaFolders&&window.hasVault150?.(g.id)}
function chooseCover38(shape){let g=games.find(x=>x.id===editGame10);if(!g||!coverSlots38.some(x=>x[0]===shape))return;let inp=document.createElement('input');inp.type='file';inp.accept='.jpg,.jpeg,.png,.webp,image/jpeg,image/png,image/webp';inp.hidden=true;document.body.append(inp);inp.addEventListener('change',async()=>{let f=inp.files?.[0];inp.remove();if(!f)return;try{let r=await validateCover38(f);if(!await writeCoverFolder38(g,shape,r)){
  if(g.sha106&&!readyForCover150(g)&&!customCover38(g,shape)){
    await storeCovers38({...coverRecords38,[coverKey38(g.id,shape)]:r});updateCoverEditor38(g);
    toast('Capa salva na biblioteca. Será copiada ao abrir o jogo.');return;
  }
  toast('Não foi possível gravar na .Forja; a capa anterior foi mantida.');return;
}let next={...coverRecords38};for(const id of coverIdentities38(g))delete next[coverKey38(id,shape)];await storeCovers38(next);if(window.refreshExternal108)window.refreshExternal108(g);updateCoverEditor38(g);toast('Capa salva na pasta Capas')}catch(e){toast(e.message||'Falha ao salvar capa')}});inp.addEventListener('cancel',()=>inp.remove());inp.click()}
async function removeCover38(shape){let g=games.find(x=>x.id===editGame10);if(!g||!coverSlots38.some(x=>x[0]===shape))return;try{if(g.sha106&&window.archiveExternal108&&!(!readyForCover150(g)&&exactCover38(g,shape)?.blob)){
  const ok=await window.archiveExternal108(g,shape);
  if(!ok){toast('Não foi possível arquivar a capa na pasta. Nenhuma remoção local aplicada.');return;}
}
let next={...coverRecords38};for(const id of coverIdentities38(g))delete next[coverKey38(id,shape)];await storeCovers38(next);
for(const id of coverIdentities38(g)){const external={...external106.get(id)};delete external[shape];external106.set(id,external)}
if(g.sha106&&window.refreshExternal108)window.refreshExternal108(g);
updateCoverEditor38(g);toast('Capa personalizada removida; imagens arquivadas preservadas')}catch(e){toast(e.message||'Não foi possível remover')}}
function coverFileShape38(name){if(/^capa\.(png|jpe?g|webp)$/i.test(name))return "capa";let m=/^(?:capa_)?(1x1|3x4|4x3)\.(png|jpe?g|webp)$/i.exec(name);return m?m[1].toLowerCase():''}
async function importCoverFiles38(g,files){let by={},count=0,duplicates=0,next={...coverRecords38};for(let f of files){let sh=coverFileShape38(f.name);if(!sh)continue;let old=by[sh];if(old){duplicates++;if(f.lastModified<=old.lastModified)continue}by[sh]=f}let failed=0;for(let [sh,f] of Object.entries(by)){let r=await validateCover38(f);if(!await writeCoverFolder38(g,sh,r)){failed++;continue;}for(const id of coverIdentities38(g))delete next[coverKey38(id,sh)];count++}if(count){await storeCovers38(next);if(window.refreshExternal108)window.refreshExternal108(g)}updateCoverEditor38(g);toast(count+' capa(s) salvas na .Forja'+(failed?' · '+failed+' não gravadas':'')+(duplicates?' · duplicadas: usada a mais recente':''))}
async function chooseCoverFolder38(){let g=games.find(x=>x.id===editGame10);if(!g)return;if(window.showDirectoryPicker){try{let root=await window.showDirectoryPicker({mode:'readwrite'}),h=root.name.toLowerCase()==='capas'?root:await root.getDirectoryHandle('Capas',{create:true});coverFolderHandles38={...coverFolderHandles38,[g.id]:h};try{await coverDB38('coverFolders38',true,coverFolderHandles38)}catch{}let fs=[];for await(let e of h.values())if(e.kind==='file'&&coverFileShape38(e.name))fs.push(await e.getFile());await importCoverFiles38(g,fs);return}catch(e){if(e.name==='AbortError')return;toast(e.message||'Não foi possível acessar a pasta');return}}let inp=document.createElement('input');inp.type='file';inp.multiple=true;inp.accept='.jpg,.jpeg,.png,.webp';inp.hidden=true;document.body.append(inp);inp.addEventListener('change',async()=>{let fs=[...inp.files];inp.remove();try{await importCoverFiles38(g,fs)}catch(e){toast(e.message)}});inp.addEventListener('cancel',()=>inp.remove());inp.click()}
const oldGameData38=gameData21;gameData21=function(g){let nodes=oldGameData38(g),children=()=>coverSlots38.flatMap(([sh])=>{let r=exactCover38(g,sh),u=customCover38(g,sh);return u?[{kind:'file',name:coverName38(sh,r?.ext||'jpg'),data:r||null,sub:'Capa '+sh,image38:u,game38:g.id,shape38:sh}]:[]});nodes.splice(3,0,dir21('Capas','covers',children,'Imagens do jogo por proporção'));return nodes};
const prevSlotList38=slotList;slotList=function(){if(gameSession24())return prevSlotList38();let ss=slots[slotKey11()]||{},names=slotMeta11(),n=slotCount4();return '<main><div class="slotinfo">'+esc(selected?.name||'Jogo')+'<small>Carregar estado · demonstração</small></div><div class="slotgrid4 load-only38">'+Array.from({length:n+1},(_,i)=>'<button class="slot4" '+(ss[i]?'data-act="loadFromLibrary38:'+i+'"':'disabled')+'><span class="slotpic">'+I('screen')+'</span><strong>'+esc(names[i]||(i===0?'Slot rápido':'Slot '+i))+'</strong><small>'+esc(ss[i]?new Date(ss[i]).toLocaleString('pt-BR'):'Vazio')+'</small></button>').join('')+'</div></main>'};
function resumeDemo38(g){let state=g?.demoResume38;if(isDemo20()&&state&&['menu','test','help','credits'].includes(state.screen)){demoState20.screen=state.screen;demoState20.selection=Math.max(0,Math.min(2,Number(state.selection)||0));demoState20.last=String(state.last||'Nenhum');updateDemo20()}}
const prevDemoPress38=demoPress20;demoPress20=function(b){prevDemoPress38(b);if(selected&&isDemo20()){selected.demoResume38={screen:demoState20.screen,selection:demoState20.selection,last:demoState20.last};save()}};
const prevAct38=act;act=function(a){let [cmd,...rest]=a.split(':'),v=rest.join(':');if(cmd==='continue38'){let g=games.find(x=>x.id===v);if(!g)return;selected=g;selectedCore=defaultCore(systems.find(s=>s.id===g.system)||{id:g.system,cores:[]});scope4='game';modal=null;prevAct38('play');if(page==='game')resumeDemo38(g);return}if(cmd==='resumeSelected38'&&selected){act('continue38:'+selected.id);return}if(cmd==='viewSelect38'){let [k,val]=v.split('|');updateView38(k,val);return}if(cmd==='viewAll106'&&viewDraft38&&page!=='browser'){
  for(const key of Object.keys(prefs))if(/^(view|cover\.shape)\.(home:|console:|manufacturer:|games$|all$|manufacturer$|consoles$|category$|home$)/.test(key))delete prefs[key];
  prefs['view.default106']=viewDraft38.mode+' '+viewDraft38.size;
  prefs['cover.shape.default106']=viewDraft38.shape;
  viewDraft38=null;save();modal=null;render();return;
}if(cmd==='viewApply38'){if(viewDraft38){prefs['view.'+viewDraft38.key]=viewDraft38.mode+' '+viewDraft38.size;prefs['cover.shape.'+viewDraft38.key]=viewDraft38.shape;viewDraft38=null;save();modal=null;render()}return}if(cmd==='pickCover38'){chooseCover38(v);return}if(cmd==='removeCover38'){removeCover38(v);return}if(cmd==='syncCovers38'){chooseCoverFolder38();return}if(cmd==='loadFromLibrary38'){let i=Number(v);if(slots[slotKey11()]?.[i]){modal=null;prevAct38('play');if(page==='game'){performSlot4('Carregar',i);resumeDemo38(selected)}}return}if(!gameSession24()&&(cmd==='saveSlot'||cmd==='quickSave31'||cmd==='v4slot'&&v.startsWith('Salvar|')||cmd==='slotOverwrite11')){toast('Abra o jogo para salvar o estado');return}if(cmd==='folderOpen21'){let n=folderNodes21[Number(v)];if(n?.image38){fileNode21=n;dlg10(n.name,'<div class="cover-file38"><img src="'+esc(n.image38)+'" alt="Capa"></div>','<button data-act="dismiss">Fechar</button><button data-act="downloadCover38">Exportar</button>');return}}if(cmd==='downloadCover38'&&fileNode21?.image38){let n=fileNode21,g=games.find(x=>x.id===n.game38),r=g&&exactCover38(g,n.shape38);if(r)download11(r.blob,n.name);else fetch(n.image38).then(r=>r.blob()).then(b=>download11(b,n.name));return}prevAct38(a)};
// V39 — layout N64 compacto e proporcional, separado dos layouts personalizados.
function n64Geometry39(w,h){let landscape=w>=h,short=Math.min(w,h),step=short*.108,cx=landscape?w*.82:w*.79,cy=landscape?h*.40:h*.655;let a=(b,x,y,cl='')=>[b,x,y,cl],c=(b,dx,dy)=>a(b,(cx+dx*step)/w*100,(cy+dy*step)/h*100);
return landscape?[a('Captura',43,8,'menub'),a('Menu',57,8,'menub'),a('L',10,10,'shoulder'),a('R',90,10,'shoulder'),a('Z',10,28,'shoulder'),a('Analógico 1',22,80,'pad'),a('D-pad',12,49,'pad'),c('C↑',0,-1),c('C←',-1,0),c('C→',1,0),c('C↓',0,1),a('B',76,76),a('A',89,82),a('Start',50,89,'menub')]:[a('Captura',35,6,'menub'),a('Menu',65,6,'menub'),a('L',13,48,'shoulder'),a('R',87,48,'shoulder'),a('Z',38,48,'shoulder'),a('Analógico 1',21,86,'pad'),a('D-pad',17,66,'pad'),c('C↑',0,-1),c('C←',-1,0),c('C→',1,0),c('C↓',0,1),a('B',68,86),a('A',88,86),a('Start',50,95,'menub')]}
function n64Size39(b){if(b==='D-pad')return [72,72];if(b==='Analógico 1')return [78,78];if(/^C[↑↓←→]$/.test(b))return [32,32];if(b==='A')return [45,45];if(b==='B')return [40,40];if(b==='Z')return [40,40];if(b==='Menu')return [70,30];if(['L','R','Start','Captura'].includes(b))return [58,25];return null}
function n64Default39(){return system4()==='n64'&&!scopeChain29().some(k=>Array.isArray(V4.configs['layout:'+k+'|n64']))&&!Array.isArray(layouts.n64)}
function n64Fit39(entries,w,h,scale,pulse){let pad=Math.min(5,w*.025,h*.025),gap=Math.min(5,w*.012,h*.012),out=entries.map(e=>({...e,cx:e.x*w/100,cy:e.y*h/100})),f=1;for(let e of out){let hw=e.bw*e.size*scale*pulse/2,hh=e.bh*e.size*scale*pulse/2;f=Math.min(f,(e.cx-pad)/hw,(w-e.cx-pad)/hw,(e.cy-pad)/hh,(h-e.cy-pad)/hh)}for(let i=0;i<out.length;i++)for(let j=i+1;j<out.length;j++){let a=out[i],b=out[j],dx=Math.abs(a.cx-b.cx),dy=Math.abs(a.cy-b.cy),hw=(a.bw*a.size+b.bw*b.size)*scale*pulse/2,hh=(a.bh*a.size+b.bh*b.size)*scale*pulse/2;f=Math.min(f,Math.max((dx-gap)/hw,(dy-gap)/hh))}return out.map(e=>({...e,fit:Math.max(.01,Math.min(1,f))}))}
const priorLayout39=gameLayout;
gameLayout=function(){if(!n64Default39())return priorLayout39();let z=$('#gamezone'),r=z?.getBoundingClientRect(),w=r?.width||innerWidth,h=r?.height||innerHeight;return n64Geometry39(w,h)};
const priorFit39=fitControls33;
fitControls33=function(z,w,h,scale){let isDefault=n64Default39(),compact=system4()==='n64'&&(isDefault||!!styles4()._compact39||!!layoutTx14?.compact39);if(!compact)return priorFit39(z,w,h,scale);let style=getComputedStyle(document.documentElement),safe=n=>Math.max(0,parseFloat(style.getPropertyValue('--safe-'+n+'33'))||0),left=safe('left'),right=safe('right'),top=safe('top'),bottom=safe('bottom'),aw=Math.max(1,w-left-right),ah=Math.max(1,h-top-bottom);scale=controlScale33(aw,ah,tv15());z.style.setProperty('--device-scale15',String(scale));let layout=isDefault?n64Geometry39(aw,ah):gameLayout(),byName=new Map(layout.map(e=>[e[0],e])),entries=[];for(let ctrl of z.querySelectorAll('.ctrl[data-control]')){let name=ctrl.dataset.control,entry=byName.get(name);if(!entry)continue;let dims=n64Size39(name);if(dims){ctrl.style.setProperty('--width12',dims[0]+'px');ctrl.style.setProperty('--height12',dims[1]+'px')}entries.push({ctrl,x:entry[1],y:entry[2],size:Number(ctrl.style.getPropertyValue('--size11'))||1,bw:parseFloat(ctrl.style.getPropertyValue('--width12'))||54,bh:parseFloat(ctrl.style.getPropertyValue('--height12'))||54})}let pulse=1.07,rects=isDefault?n64Fit39(entries,aw,ah,scale,pulse):controlRects33(entries,aw,ah,scale,true,pulse);for(let e of rects){e.ctrl.style.setProperty('--fit33',String(e.fit));e.ctrl.style.left=(left+e.cx)/w*100+'%';e.ctrl.style.top=(top+e.cy)/h*100+'%'}};
const priorAct39=act;act=function(a){let compact=a==='editor'&&n64Default39();priorAct39(a);if(compact&&layoutTx14){layoutTx14.compact39=true;refreshControls33()}};
const priorLeave39=leaveLayout14;leaveLayout14=function(commit){if(commit&&layoutTx14?.compact39)styles4()._compact39=true;priorLeave39(commit)};
// V40 — modelos de fábrica por sistema, com geometria em unidades da área útil.
const pads40={
nes:{face:[['B','A']],misc:['Select','Start']},
snes:{diamond:['X','Y','A','B'],left:['L'],right:['R'],misc:['Select','Start']},
gb:{face:[['B','A']],misc:['Select','Start']},gbc:{face:[['B','A']],misc:['Select','Start']},
gba:{face:[['B','A']],left:['L'],right:['R'],misc:['Select','Start']},
nds:{diamond:['X','Y','A','B'],left:['L'],right:['R'],misc:['Select','Start'],extra:['Touch','Microfone','Alternar telas','Alternar disposição']},
'3ds':{diamond:['X','Y','A','B'],left:['L','ZL'],right:['R','ZR'],sticks:2,misc:['Select','Start','Home'],extra:['Touch','Microfone','Alternar telas','Alternar disposição']},
gc:{diamond:['Y','B','X','A'],left:['L'],right:['R','Z'],sticks:2,misc:['Start']},
wii:{face:[['A','B'],['1','2']],left:['C'],right:['Z'],sticks:1,misc:['−','Home','+'],extra:['Shake']},
mini:{face:[['B','A','C']],misc:['Power'],extra:['Shake']},
ps1:{diamond:['△','□','○','×'],left:['L1','L2','L3'],right:['R1','R2','R3'],sticks:2,misc:['Select','Start','Analog']},
ps2:{diamond:['△','□','○','×'],left:['L1','L2','L3'],right:['R1','R2','R3'],sticks:2,misc:['Select','Start']},
psp:{diamond:['△','□','○','×'],left:['L'],right:['R'],sticks:1,misc:['Select','Home','Start']},
sg1000:{face:[['1','2']],misc:['Pausa']},intv:{face:[['B','A']],left:['Teclado']},pcecd:{face:[['II','I']],misc:['Select','Run']},
ms:{face:[['1','2']],misc:['Pausa']},gg:{face:[['1','2']],misc:['Start']},
md:{face:[['X','Y','Z'],['A','B','C']],misc:['Mode','Start']},
'32x':{face:[['X','Y','Z'],['A','B','C']],misc:['Mode','Start']},
cd:{face:[['X','Y','Z'],['A','B','C']],misc:['Mode','Start']},
saturn:{face:[['X','Y','Z'],['A','B','C']],left:['L'],right:['R'],misc:['Start']},
dc:{diamond:['Y','X','B','A'],left:['L'],right:['R'],sticks:1,misc:['Start']},
'2600':{face:[['Fire']],noPad:true,sticks:1,misc:['Select','Reset'],extra:['Dificuldade A','Dificuldade B','Cor','Preto e branco']},
'7800':{face:[['Fire 1','Fire 2']],misc:['Select','Reset','Pausa'],extra:['Dificuldade A','Dificuldade B']},
atari:{face:[['Fire']],noPad:true,sticks:1,misc:['Start','Select','Option','Reset']},
lynx:{face:[['B','A']],misc:['Option 1','Pausa','Option 2']},
neo:{face:[['A','B','C','D']],misc:['Select','Start']},
ngp:{face:[['B','A']],misc:['Option']},
pce:{face:[['II','I']],misc:['Select','Run']},
'3do':{face:[['A','B','C']],left:['L'],right:['R'],misc:['P','X']},
arcade:{face:[['A','B','C'],['D','E','F']],misc:['Coin','Start'],extra:['Service','Test']},
coleco:{keypad:true,left:['Fire L'],right:['Fire R']},
j2me:{keypad:true,left:['Seleção esquerda'],right:['Seleção direita'],misc:['Atender','OK','Encerrar']},
ws:{wonder:true,face:[['B','A']],misc:['Start']},
vn:{face:[['Escape','Enter']],misc:['Space'],extra:['Teclado','Ocultar']},
rpgm:{face:[['Escape','Enter']],misc:['Space'],extra:['Teclado','Ocultar']},
x68:{face:[['Escape','Enter']],misc:['Space'],extra:['Teclado','Ocultar']},
construct:{face:[['Escape','Enter']],misc:['Space'],extra:['Teclado','Ocultar']},
tyrano:{face:[['Escape','Enter']],misc:['Space'],extra:['Teclado','Ocultar']},
twine:{face:[['Escape','Enter']],misc:['Space'],extra:['Teclado','Ocultar']},
html5:{face:[['Escape','Enter']],misc:['Space'],extra:['Teclado','Ocultar']},
electron:{face:[['Escape','Enter']],misc:['Space'],extra:['Teclado','Ocultar']},
flash:{face:[['Escape','Enter']],misc:['Space'],extra:['Teclado','Ocultar']}
};
function compactDefault40(sys=system4()){return !!pads40[sys]&&!scopeChain29().some(k=>Array.isArray(V4.configs['layout:'+k+'|'+sys]))&&!Array.isArray(layouts[sys])}
function padSize40(b,sys){if(b==='D-pad')return [70,70];if(/Analógico|C-Stick/.test(b))return [72,72];if(b==='Menu')return [68,28];if(b==='Captura')return [55,25];if((sys==='j2me'||sys==='coleco')&&/^[0-9*#]$/.test(b))return [32,27];if(sys==='ws'&&/^[XY][1-4]$/.test(b))return [29,29];let d=pads40[sys]||{},f=family12(b,sys);if(d.left?.includes(b)||d.right?.includes(b))return ['square','round'].includes(f)?[36,36]:[50,23];if(d.misc?.includes(b)||d.extra?.includes(b))return ['square','round'].includes(f)?[32,32]:[48,22];if(['round','square','cbutton','arrow'].includes(f))return [42,42];return [44,25]}
function padGeometry40(sys,w,h){let d=pads40[sys];if(!d)return [];let unit=Math.min(w,h)/360,W=w/unit,H=h/unit,land=W>=H,mid=W/2,out=[],seen=new Set();const add=(b,x,y,cl='')=>{if(seen.has(b))return;seen.add(b);out.push([b,100*x/W,100*y/H,cl])};
add('Captura',mid-40,23,'menub');add('Menu',mid+40,23,'menub');
let shoulderY=land?26:Math.max(66,H-(Math.max(d.left?.length||0,d.right?.length||0)>2?352:304));for(let [list,x] of [[d.left||[],35],[d.right||[],W-35]])list.forEach((b,i)=>add(b,x,shoulderY+i*31,'shoulder'));
let centerY=land?190:H-194;
if(d.wonder){for(let [prefix,y] of [['X',land?119:H-245],['Y',land?242:H-124]]){let x=61;[[1,0,-32],[2,32,0],[3,0,32],[4,-32,0]].forEach(([n,dx,dy])=>add(prefix+n,x+dx,y+dy))}}
else if(!d.noPad)add('D-pad',57,d.sticks?centerY-15:centerY,'pad');
if(d.sticks)add('Analógico 1',d.noPad?66:86,land?281:H-106,'pad');
if(d.sticks>1)add('Analógico 2',W-86,land?281:H-106,'pad');
let fx=W-(d.keypad?76:d.face?.some(row=>row.length>=4)?108:85),fy=d.sticks>1?(land?152:H-211):centerY;
if(d.keypad){let keys=['1','2','3','4','5','6','7','8','9','*','0','#'];keys.forEach((b,i)=>add(b,fx+(i%3-1)*37,(land?118:H-246)+Math.floor(i/3)*35))}
else if(d.diamond){let step=47;[[0,-step],[-step,0],[step,0],[0,step]].forEach(([dx,dy],i)=>add(d.diamond[i],fx+dx,fy+dy))}
else (d.face||[]).forEach((row,j)=>{let step=row.length>=4?50:48;row.forEach((b,i)=>add(b,fx+(i-(row.length-1)/2)*step,fy+(j-((d.face?.length||1)-1)/2)*51))});
let misc=d.misc||[],cols=Math.min(misc.length,land?4:3);misc.forEach((b,i)=>{let row=Math.floor(i/cols),n=Math.min(cols,misc.length-row*cols),x=mid+(i%cols-(n-1)/2)*56;add(b,x,H-23-row*32,'menub')});
let extra=d.extra||[],ec=Math.min(extra.length,land?4:2);extra.forEach((b,i)=>{let row=Math.floor(i/ec),n=Math.min(ec,extra.length-row*ec),x=mid+(i%ec-(n-1)/2)*57,y=land?63+row*32:Math.max(58,H-309)+row*33;add(b,x,y,'menub')});return out}
const beforeLayout40=gameLayout;gameLayout=function(){let sys=system4();if(!compactDefault40(sys))return beforeLayout40();let z=$('#gamezone'),r=z?.getBoundingClientRect(),w=r?.width||innerWidth,h=r?.height||innerHeight;return padGeometry40(sys,w,h)};
const beforeCurrent40=currentLayout4;currentLayout4=function(){let sys=system4(),isDefault=compactDefault40(sys),key=scopeKey4()+'|'+sys;let arr=beforeCurrent40();if(isDefault&&editMode){V4.controlStyles[key]??={};V4.controlStyles[key]._compact40=true}return arr};
const beforeFit40=fitControls33;fitControls33=function(z,w,h,scale){let sys=system4(),isDefault=compactDefault40(sys),compact=!!pads40[sys]&&(isDefault||!!styles4()._compact40);if(!compact)return beforeFit40(z,w,h,scale);let st=getComputedStyle(document.documentElement),safe=n=>Math.max(0,parseFloat(st.getPropertyValue('--safe-'+n+'33'))||0),left=safe('left'),right=safe('right'),top=safe('top'),bottom=safe('bottom'),aw=Math.max(1,w-left-right),ah=Math.max(1,h-top-bottom);scale=controlScale33(aw,ah,tv15());z.style.setProperty('--device-scale15',String(scale));let a=isDefault?padGeometry40(sys,aw,ah):gameLayout(),by=new Map(a.map(e=>[e[0],e])),entries=[];for(let ctrl of z.querySelectorAll('.ctrl[data-control]')){let b=ctrl.dataset.control,e=by.get(b);if(!e)continue;let [bw,bh]=padSize40(b,sys);ctrl.style.setProperty('--width12',bw+'px');ctrl.style.setProperty('--height12',bh+'px');entries.push({ctrl,b,x:e[1],y:e[2],size:Number(ctrl.style.getPropertyValue('--size11'))||1,bw,bh})}let pulse=1.07;for(let e of (isDefault?n64Fit39(entries,aw,ah,scale,pulse):controlRects33(entries,aw,ah,scale,true,pulse))){e.ctrl.style.setProperty('--fit33',String(e.fit));e.ctrl.style.left=(left+e.cx)/w*100+'%';e.ctrl.style.top=(top+e.cy)/h*100+'%'}};
const beforeButtons40=buttons;buttons=function(){let sys=system4(),d=pads40[sys],old=beforeButtons40();if(mapMode4==='functions'||!d)return old;let extra=padGeometry40(sys,640,360).map(e=>e[0]).filter(b=>!['Menu','Captura','D-pad'].includes(b));return [...new Set([...old,...extra])]};
// V41: fonte única de layouts de fábrica, aplicação final em pixels e seleção explícita.
function oldGeneric41(s,l){let a=[['Menu',50,7,'menub'],['Captura',35,7,'menub'],['D-pad',17,l[2]?70:77,'pad']];if(l[2])a.push(['Analógico 1',17,39,'pad']);if(l[2]>1)a.push(['Analógico 2',57,74,'pad']);let sysButtons=l[0],face=[],should=[],misc=[];for(let b of sysButtons){let f=family12(b,s);if(f==='shoulder'||b==='Z'&&s==='n64')should.push(b);else if(['round','square','cbutton','t9'].includes(f))face.push(b);else misc.push(b)}should.forEach((b,i)=>{let right=/^R/.test(b),n=should.slice(0,i).filter(x=>/^R/.test(x)===right).length;a.push([b,right?88:12,11+n*11,'shoulder'])});let cols=face.length>8?3:face.length>4?3:2;face.forEach((b,i)=>a.push([b,cols===3?65+(i%3)*13:76+(i%2)*13,Math.min(90,Math.max(32,89-Math.ceil(face.length/cols)*12)+Math.floor(i/cols)*12),'']));misc.forEach((b,i)=>a.push([b,38+(i%3)*13,92-Math.floor(i/3)*12,'menub']));return a}
const legacySpecific41={"n64":[["Captura",40,7,"menub"],["Menu",60,7,"menub"],["L",10,10,"shoulder"],["R",90,10,"shoulder"],["Z",10,25,"shoulder"],["Analógico 1",16,51,"pad"],["D-pad",16,82,"pad"],["C↑",83,32,""],["C←",75,46,""],["C→",91,46,""],["C↓",83,60,""],["B",77,83,""],["A",91,83,""],["Start",50,91,"menub"]],"ws":[["Captura",40,7,"menub"],["Menu",60,7,"menub"],["X1",16,22,""],["X2",24,36,""],["X3",16,50,""],["X4",8,36,""],["Y1",16,59,""],["Y2",24,72,""],["Y3",16,85,""],["Y4",8,72,""],["A",87,66,""],["B",77,82,""],["Start",50,91,"menub"]],"psp":[["Captura",40,7,"menub"],["Menu",60,7,"menub"],["L",10,10,"shoulder"],["R",90,10,"shoulder"],["D-pad",14,41,"pad"],["Analógico 1",14,76,"pad"],["△",84,31,""],["□",76,46,""],["○",92,46,""],["×",84,61,""],["Select",39,91,"menub"],["Start",61,91,"menub"],["Home",50,78,"menub"]]};
function factoryGeometry41(sys,w,h){return sys==='n64'?n64Geometry39(w,h):padGeometry40(sys,w,h)}
function factorySize41(sys,b){return sys==='n64'?(n64Size39(b)||padSize40(b,sys)):padSize40(b,sys)}
function supportsFactory41(sys){return sys==='n64'||!!pads40[sys]}
function layoutPref41(sys=system4(),k=scopeKey4()){return 'layout.factory41.'+k+'|'+sys}
function savedLayout41(sys=system4()){for(let k of scopeChain29()){let a=V4.configs['layout:'+k+'|'+sys];if(Array.isArray(a))return {a,k,styles:V4.controlStyles[k+'|'+sys]||{}}}return Array.isArray(layouts[sys])?{a:layouts[sys],k:'legacy',styles:{}}:null}
function sameLayout41(a,b){if(!Array.isArray(a)||!Array.isArray(b)||a.length!==b.length)return false;return a.every(x=>{let y=b.find(z=>z[0]===x[0]);return y&&Math.abs(Number(x[1])-Number(y[1]))<.06&&Math.abs(Number(x[2])-Number(y[2]))<.06})}
function oldFactory41(sys,saved){if(!saved)return true;let st=saved.styles||{};if(Object.keys(st).some(k=>/^\d+$/.test(k)&&Object.keys(st[k]||{}).length))return false;if(legacySpecific41[sys]&&sameLayout41(saved.a,legacySpecific41[sys]))return true;if(layouts12[sys]&&sameLayout41(saved.a,oldGeneric41(sys,layouts12[sys])))return true;return false}
function activeNamed41(sys){return scopeChain29().some(k=>{let n=V4.activeProfiles?.[k],p=n&&V4.profiles?.[k]?.[n];return p&&(!p.system||p.system===sys)})}
function factoryActive41(sys=system4()){if(!supportsFactory41(sys))return false;if(editMode&&layoutTx14&&(layoutTx14.profile||layoutTx14.working41))return false;for(let k of scopeChain29()){let pref=prefs[layoutPref41(sys,k)];if(pref==='factory')return true;if(pref==='saved')return !savedLayout41(sys);let name=V4.activeProfiles?.[k],p=name&&V4.profiles?.[k]?.[name];if(p&&(!p.system||p.system===sys))return false}if(selected?.system===sys&&(selected.demo||isDemo20()))return true;return oldFactory41(sys,savedLayout41(sys))}
function currentFactoryGeometry41(sys){let z=$('#gamezone'),r=z?.getBoundingClientRect();return factoryGeometry41(sys,Math.max(1,r?.width||innerWidth),Math.max(1,r?.height||innerHeight))}
const layoutPrevious41=gameLayout;gameLayout=function(){let sys=system4();if(factoryActive41(sys))return currentFactoryGeometry41(sys);return layoutPrevious41()};
const stylePrevious41=styles4;styles4=function(){if(factoryActive41()&&!editMode)return {};return stylePrevious41()};
const currentPrevious41=currentLayout4;currentLayout4=function(){let sys=system4();if(editMode&&layoutTx14&&!layoutTx14.working41&&!layoutTx14.profile&&factoryActive41(sys)){let a=currentFactoryGeometry41(sys);V4.configs[layoutTx14.key]=a.map(x=>[...x]);V4.controlStyles[layoutTx14.key.slice(7)]={_compact41:true};layoutTx14.working41=true;return V4.configs[layoutTx14.key]}return currentPrevious41()};
const fitPrevious41=fitControls33;fitControls33=function(z,w,h,scale){let sys=system4(),isDefault=factoryActive41(sys),customCompact=!!stylePrevious41()._compact41;if(!isDefault&&!customCompact){z.querySelectorAll('[data-fit41]').forEach(e=>{delete e.dataset.fit41;e.style.removeProperty('width');e.style.removeProperty('height')});return fitPrevious41(z,w,h,scale)}let st=getComputedStyle(document.documentElement),safe=n=>Math.max(0,parseFloat(st.getPropertyValue('--safe-'+n+'33'))||0),left=safe('left'),right=safe('right'),top=safe('top'),bottom=safe('bottom'),aw=Math.max(1,w-left-right),ah=Math.max(1,h-top-bottom);scale=controlScale33(aw,ah,tv15());let a=isDefault?factoryGeometry41(sys,aw,ah):gameLayout(),by=new Map(a.map(e=>[e[0],e])),entries=[];for(let ctrl of z.querySelectorAll('.ctrl[data-control]')){let b=ctrl.dataset.control,e=by.get(b);if(!e)continue;let [bw,bh]=factorySize41(sys,b),ix=a.findIndex(x=>x[0]===b),configured=isDefault?null:stylePrevious41()[ix]?.size,size=Math.max(.4,Math.min(isDefault?1.25:2,Number(configured??prefValue4('Tamanho dos botões (%)',100,'Aparência dos controles'))/100||1));entries.push({ctrl,b,x:e[1],y:e[2],size,bw,bh})}let pulse=1.07,rects=isDefault?n64Fit39(entries,aw,ah,scale,pulse):controlRects33(entries,aw,ah,scale,true,pulse);for(let e of rects){let c=e.ctrl;c.dataset.fit41='1';c.style.setProperty('width',Math.max(1,e.bw*e.size*scale*e.fit)+'px','important');c.style.setProperty('height',Math.max(1,e.bh*e.size*scale*e.fit)+'px','important');c.style.left=(left+e.cx)/w*100+'%';c.style.top=(top+e.cy)/h*100+'%'}z.dataset.layoutSource41=isDefault?'factory':'custom';z.dataset.layoutVersion41='41'};
const renderPrevious41=render;render=function(){renderPrevious41();let z=$('#gamezone');if(z){refreshControls33();if(isDemo20()&&page==='game'){let hint=z.querySelector('.game-hint');if(hint)hint.textContent='Demonstração · layout '+(factoryActive41()?'padrão v41':'personalizado')}}};
settingsData['Controles'][0][1].splice(1,0,['Modelo de controles','game','Padrão atualizado ou layout salvo','layoutSource41']);
const actPrevious41=act;act=function(a){let sys=system4();if(a==='layoutSource41'){if(!supportsFactory41(sys)){toast('Sem modelo de controles para esta plataforma');return}let has=!!savedLayout41(sys);dlg10('Modelo de controles',note10('Atual: '+(factoryActive41(sys)?'Padrão atualizado':'Personalizado')+'. Os seus layouts salvos são preservados.')+item('Usar padrão atualizado','check','','layoutUseFactory41')+(has?item('Usar layout salvo','game','','layoutUseSaved41'):''),'<button data-act="dismiss">Cancelar</button>');return}if(a==='layoutUseFactory41'||a==='layoutUseSaved41'){prefs[layoutPref41(sys)]=a==='layoutUseFactory41'?'factory':'saved';save();modal=null;render();toast(a==='layoutUseFactory41'?'Modelo padrão aplicado':'Layout salvo aplicado');return}if(a==='editorResetYes13'&&editMode&&layoutTx14&&supportsFactory41(sys)){selectedButton13='';V4.configs[layoutTx14.key]=currentFactoryGeometry41(sys);V4.controlStyles[layoutTx14.key.slice(7)]={_compact41:true};layoutTx14.working41=true;modal=null;render();return}if(a.startsWith('profileApply:')){let key=layoutPref41(sys);actPrevious41(a);if(activeNamed41(sys)){prefs[key]='saved';save();render()}return}actPrevious41(a)};
const leavePrevious41=leaveLayout14;leaveLayout14=function(commit){if(commit&&layoutTx14&&!layoutTx14.profile){prefs[layoutPref41(layoutTx14.sys)]='saved'}leavePrevious41(commit)};
// V43 — seleção múltipla restrita às listas de jogos, sem apagar arquivos.
// BEGIN local removal preferences
function rememberRemovedGames(ids){
  for(const g of games)if(ids.has(g.id)&&g.sourceUri53&&!g.archiveMember60&&['vn','rpgm'].includes(g.system))
    prefs['skipAuto.'+g.id]=true;
}
// END local removal preferences
let selection43=null;
function gameArea43(){return page==='category'||page==='library'||page==='home'&&['Todos','Favoritos','Histórico'].includes(tab)}
function gameContext43(){return gameArea43()?page==='category'?'console:'+category:page==='library'?'library':'home:'+tab:null}
function visibleGames43(){if(!gameArea43())return [];let gs=page==='category'?games.filter(g=>g.system===category):page==='home'&&tab==='Favoritos'?games.filter(g=>g.favorite):page==='home'&&tab==='Histórico'?games.filter(g=>g.last):games;return gs.filter(g=>match156(g,search))}
function selectionActive43(){return !!selection43&&selection43.context===gameContext43()}
function pruneSelection43(){if(!selectionActive43())return;let ids=new Set(visibleGames43().map(g=>g.id));for(let id of selection43.ids)if(!ids.has(id))selection43.ids.delete(id)}
function allSelected43(){let a=visibleGames43();return a.length>0&&a.every(g=>selection43.ids.has(g.id))}
const beforeList43=listGames;listGames=function(gs){if(!selectionActive43())return beforeList43(gs);let filtered=gs.filter(g=>match156(g,search));sortGames17(filtered);if(!filtered.length)return beforeList43(gs);return '<div class="game-collection select-collection43 '+viewClass()+' cover-shape38-'+shape38()+'">'+filtered.map(g=>{let checked=selection43.ids.has(g.id);return '<div class="romrow game-row38 select-row43'+(checked?' selected43':'')+'"><button class="game-open38 select-open43" data-act="toggleGame43:'+esc(g.id)+'" aria-pressed="'+checked+'" aria-label="'+esc((checked?'Desmarcar ':'Selecionar ')+g.name)+'">'+gameCover(g)+'<span class="info"><strong>'+esc(g.name)+'</strong><small>'+esc(systems.find(s=>s.id===g.system)?.name||'Sem categoria')+'</small></span><span class="select-check43" aria-hidden="true">'+(checked?I('check'):'')+'</span></button></div>'}).join('')+'</div>'};
const beforeTop43=top;top=function(){if(!selectionActive43())return beforeTop43();let n=selection43.ids.size,total=visibleGames43().length;return '<header class="toolbar select-toolbar43"><div class="toolbar-left18">'+icon('close','cancelSelection43','Cancelar seleção')+'</div><h1 aria-live="polite">'+n+' / '+total+' selecionados</h1><div class="toolbar-right18">'+icon('check','toggleAll43',allSelected43()?'Desmarcar todos':'Selecionar todos')+'</div>'+(searching?'<div class="search18"><input id="search" class="search" placeholder="Pesquisar..." value="'+esc(search)+'" autocomplete="off"></div>':'')+'</header>'};
const beforeRender43=render;render=function(){if(selection43&&!selectionActive43())selection43=null;if(selectionActive43())pruneSelection43();beforeRender43();app.classList.toggle('selecting43',selectionActive43());if(!selectionActive43())return;app.querySelectorAll(':scope > .bottom,:scope > .tabs,:scope > .section18').forEach(e=>e.remove());let footer=document.createElement('nav');footer.className='selection-footer43';footer.setAttribute('aria-label','Ações da seleção');footer.innerHTML='<button data-act="cancelSelection43">'+I('close')+'<span>Cancelar</span></button><button data-act="confirmRemove43" '+(selection43.ids.size?'':'disabled')+'>'+I('trash')+'<span>Remover da lista ('+selection43.ids.size+')</span></button>';app.appendChild(footer);ensureFocus15()};
const beforeBack43=back;back=function(){if(selectionActive43()&&!modal){selection43=null;render();return}beforeBack43()};
const beforeAct43=act;act=function(a){let [cmd,...parts]=a.split(':'),v=parts.join(':');if(cmd==='selectGames43'||cmd==='removeRoms'){if(!gameArea43()){modal=null;render();return}if(!visibleGames43().length){modal=null;render();toast('Nenhum jogo para selecionar');return}selection43={context:gameContext43(),ids:new Set()};modal=null;render();return}if(cmd==='cancelSelection43'){selection43=null;modal=null;render();return}if(cmd==='toggleGame43'||cmd==='toggleAll43'){if(!selectionActive43())return;let visible=visibleGames43();if(cmd==='toggleGame43'&&visible.some(g=>g.id===v)){if(selection43.ids.has(v))selection43.ids.delete(v);else selection43.ids.add(v)}if(cmd==='toggleAll43'){if(allSelected43())selection43.ids.clear();else for(let g of visible)selection43.ids.add(g.id)}render();return}if(cmd==='confirmRemove43'){if(!selectionActive43())return;pruneSelection43();let n=selection43.ids.size;if(!n)return;dlg10(n===1?'Remover jogo da lista?':'Remover '+n+' jogos da lista?',note10('Os arquivos, configurações e salvamentos serão preservados. Use a busca manual para adicionar os jogos novamente.'),'<button data-act="dismiss">Cancelar</button><button data-act="removeSelected43">Remover</button>');return}if(cmd==='removeSelected43'){if(!selectionActive43())return;pruneSelection43();let ids=new Set(selection43.ids),n=ids.size;if(!n){modal=null;render();return}rememberRemovedGames(ids);games=games.filter(g=>!ids.has(g.id));if(selected&&ids.has(selected.id)){selected=null;selectedCore=null}selection43=null;modal=null;save();render();toast(n===1?'Jogo removido da lista':n+' jogos removidos da lista');return}if(cmd==='export'||cmd==='import'){modal=null;render();return}if(selectionActive43()&&!['dismiss','back','endsearch','search'].includes(cmd)){selection43=null}beforeAct43(a)};
// V44 — configurações reais, escopo correto e catálogo nativo separado.
const globalPages44=new Set(['Aparência','Galeria de jogos','Biblioteca e importação','Gerenciar arquivos','Gerenciar dados de jogos','Ajuda','Sobre']);
const globalFields44=new Set(['Configurações|Modo TV']);
const globalPref44=(p,t)=>globalPages44.has(p)||globalFields44.has(p+'|'+t);
const keyBefore44=prefKey;prefKey=function(t){return globalPref44(page,t)?'global|'+page+'|'+t:keyBefore44(t)};
const valueBefore44=prefValue4;prefValue4=function(t,f,p=page){return globalPref44(p,t)?(prefs['global|'+p+'|'+t]??f):valueBefore44(t,f,p)};
const beforeScope44=scopedBar4;scopedBar4=function(){return globalPages44.has(page)?'':beforeScope44()};
const nativePrefs44={},removedPrefs44=[];
function keep44(p,names,drop=[]){let keep=new Set(names),omit=new Set(drop),old=settingsData[p]||[],next=[],later=[];for(let [g,rows] of old){let a=[],b=[];for(let r of rows){if(keep.has(r[0]))a.push(r);else if(omit.has(r[0]))removedPrefs44.push([p,r[0]]);else b.push(r)}if(a.length)next.push([g,a]);if(b.length)later.push([g,b])}settingsData[p]=next;if(later.length)nativePrefs44[p]=later;else delete nativePrefs44[p]}
keep44('Aparência',['Tema','Tamanho dos ícones','Animações da interface','Cor de destaque','Navegação por controle físico'],['Colunas da biblioteca','Sons da interface','Fundo por jogo','Mostrar tempo de jogo','Seguir tema do sistema']);
settingsData['Aparência'][0][1].find(r=>r[0]==='Tamanho dos ícones')[2]='Ícones dos menus e atalhos';settingsData['Aparência'][0][1].find(r=>r[0]==='Tamanho dos ícones')[4]=['Médio','Pequeno','Grande'];
settingsData['Aparência'][0][1].find(r=>r[0]==='Animações da interface')[2]='Transições dos menus, sem afetar a pulsação dos controles';
settingsData['Galeria de jogos']=[['Visualização padrão',[C('Jogos','game',['Lista média','Lista pequena','Lista grande','Grade média','Grade pequena','Grade grande']),C('Proporção padrão da capa','screen',['Retrato (3:4)','Quadrado (1:1)','Paisagem (4:3)'])]],['Preferências',[['Restaurar visualizações individuais','restart','Voltar aos padrões acima sem modificar jogos','resetViews44']]]];
const priorView44=viewMode;viewMode=function(){if(prefs['view.'+viewKey()]||page==='browser')return priorView44();if(prefs['view.default106'])return prefs['view.default106'];return prefValue4('Jogos','Lista média','Galeria de jogos')};
const priorShape44=shape38;shape38=function(){if(prefs['cover.shape.'+viewKey()])return priorShape44();if(page!=='browser'&&prefs['cover.shape.default106'])return prefs['cover.shape.default106'];let v=prefValue4('Proporção padrão da capa','Retrato (3:4)','Galeria de jogos');return v.startsWith('Quadrado')?'1x1':v.startsWith('Paisagem')?'4x3':'3x4'};
keep44('Biblioteca e importação',[],['Detectar motor automaticamente','Verificar arquivos necessários','Memorizar ordenação','Pesquisar subpastas','Ler informações de arquivos ZIP','Pasta padrão dos jogos','Backup geral','Restaurar backup']);
settingsData['Biblioteca e importação'].unshift(['Biblioteca',[['Atualizar biblioteca','restart','Conferir jogos cadastrados, capas e dados','manualScan28']]]);
keep44('Gerenciar arquivos',[],['Aviso de extração','Ignorar arquivo compactado com um item','Extrair para nova pasta']);
settingsData['Gerenciar arquivos']=[['Arquivos',[['Abrir gerenciador de arquivos','folder','','navFiles17']]]];
keep44('Gerenciar dados de jogos',[],['Exportar dados de jogos','Importar dados de jogos','Limpar arquivos temporários','Limpar cache ao sair','Limite de cache por plataforma']);
settingsData['Gerenciar dados de jogos']=[['Dados e configurações',[['Backup geral','upload','Biblioteca, preferências e metadados','backupPC'],['Restaurar backup','download','Importar backup com confirmação','restorePC']]]];
keep44('Controles',['Editar layout','Modelo de controles','Perfis de controle','Combos','Analógicos','Aparência dos controles','Funções do emulador','Ocultar botões','Perfil universal','Restaurar mapeamento herdado','Jogador 1','Jogador 2','Jogador 3','Jogador 4','Vínculo multiplayer'],['Tela sensível ao toque','DualShock','Ativar L3 e R3','Modo D-pad','Associação de mapeamento','L1 + R1 abre menu','Desativar analógico para digital','Limite analógico para digital','Gestos','Sensor']);
keep44('Aparência dos controles',['Catálogo de botões','Estilo de botões','Opacidade dos botões (%)','Tamanho dos botões (%)','Pulsar ao toque','Intensidade da pulsação (%)','Modelo de joystick','Modelo de direcional'],['Botões originais do Forja','Estilo de analógico','Espaçamento (%)','Ocultar círculo do analógico','Orientação do layout']);
keep44('Analógicos',['Calibrar analógico'],['Analógico direito personalizado']);
keep44('Controles de PC',['Sem controles ativos por padrão','Modo do teclado','Tamanho do teclado','Testar teclado Forja'],['Ocultar controles com toque']);
keep44('Vídeo',['Orientação da tela','Modo de escala'],['Resolução renderizada','Filtro de vídeo padrão']);
let scale44=settingsData['Vídeo'][0][1].find(r=>r[0]==='Modo de escala');scale44[4]=['Proporcional','Tela cheia'];
settingsData['Vídeo'][0][1].push(C('Proporção da imagem','screen',['Automática','4:3','16:9']));
keep44('Desempenho',[],['Frameskip automático','Renderizar quadros duplicados','Temporização de CPU de baixa latência']);
keep44('Áudio',[],['Modo exclusivo','Volume do canal 1','Volume do canal 2','Volume da interface','Volume de reverberação','Volume de prévia','Mixagem de áudio']);
keep44('Salvamentos',['Quantidade de slots','Confirmar substituição de slot','Gerenciador de estados','Saves nativos'],['Backups de slots','Intervalo de snapshots (s; 0 = desativado)']);
keep44('Sistema',[],['PNG para capturas de tela','Modo de economia de RAM','Funções experimentais','Fechar após inatividade (min; 0 = nunca)','Ativar cheats','Gravação']);
keep44('Gravação',[],['Reiniciar gravação ao salvar/carregar']);
keep44('Rede e multiplayer',[],['Compartilhar arquivos de jogos']);
keep44('Conquistas',[]);
keep44('Ferramentas avançadas',[],['Cache de shaders','Compactação ISO/CSO','Plugins','Verificar integridade']);
keep44('Configurações do núcleo',['Desempenho','Controles','Salvamentos','Sistema','Configurações de vídeo','Configurações de áudio'],['Frameskip','Otimização de loop','Modo de emulação']);
keep44('Configurações do jogo',['Configuração individual','Desempenho','Controles','Vídeo','Áudio','Salvamentos','Cheats'],['Exportar estado salvo','Importar estado salvo','Desfazer alteração','Verificar DIP switches']);
keep44('Recursos do jogo',['RTP / Fontes / Saves','Verificar arquivos'],['Aplicar patch (referência)']);
keep44('Cartões de memória',[],['Selecionar cartão de memória','Exportar memória','Importar memória']);
const engineBefore44=engineRows10;engineRows10=function(){let all=engineBefore44(),active=[],pending=[];for(let [g,rows] of all){let a=rows.filter(r=>['enginechoose','verifyPC','resourcesPC','pluginsPC','page'].includes(r[3])),b=rows.filter(r=>!a.includes(r)&&r[3]!=='demo');if(a.length)active.push([g,a]);if(b.length)pending.push([g,b])}nativePrefs44['Motor e compatibilidade']=pending;return active};
settingsData['Configurações']=[
['Aplicativo',[P('Aparência','grid'),P('Galeria de jogos','library'),T('Modo TV','phone')]],
['Emulação',[P('Controles','game'),P('Vídeo','screen'),P('Salvamentos','save'),P('Desempenho','flash','Desempenho','Depende do motor'),P('Áudio','audio','Áudio','Depende do motor'),P('Sistema','chip','Sistema','Depende do motor')]],
['Biblioteca e dados',[P('Biblioteca e importação','folder'),P('Gerenciar arquivos','folder'),P('Gerenciar dados de jogos','save')]],
['Outros',[['Recursos previstos para o APK','chip','Rede, conquistas e ferramentas nativas','nativeCatalog44'],['Redefinir configurações','restart','Restaurar preferências','reset'],P('Ajuda','info'),P('Sobre','info')]]];
function pendingHtml44(p){let groups=nativePrefs44[p]||[];return groups.map(([g,rows])=>group(g,rows.map(r=>'<div class="native-pref44"><strong>'+esc(r[0])+'</strong><small>'+esc(r[2]||'Requer implementação e suporte do motor nativo')+'</small></div>').join(''))).join('')}
const beforeSettings44=settings;
const oldAdapt44=adapt15;adapt15=function(){oldAdapt44();let root=document.documentElement;root.dataset.animations44=prefValue4('Animações da interface',true,'Aparência')?'on':'off';let size=prefValue4('Tamanho dos ícones','Médio','Aparência');root.dataset.menuIcons44=['Pequeno','Médio','Grande'].includes(size)?size:'Médio';let color=prefValue4('Cor de destaque','Padrão','Aparência'),palette={Azul:'#51aaff',Dourado:'#d4af37',Verde:'#64b58a',Vermelho:'#e06e69'};if(palette[color])root.style.setProperty('--forja18',palette[color]);else root.style.removeProperty('--forja18')};
const beforeOrientation44=orientation15;orientation15=function(){let v=prefValue4('Orientação da tela',prefValue4('Orientação do layout','Automática','Aparência dos controles'),'Vídeo');return v==='Retrato'?'portrait':v==='Paisagem'?'landscape':portraitSystems15.has(system4())?'portrait':'landscape'};
const beforeAct44=act;act=function(a){let [cmd,...parts]=a.split(':'),v=parts.join(':');if(cmd==='nativePrefs44'){let p=v;if(pendingHtml44(p))dlg10(p+' — previsto para o APK',note10('Lista de referência. As opções serão habilitadas somente quando houver suporte real do motor.')+pendingHtml44(p));return}if(cmd==='nativeCatalog44'){dlg10('Recursos previstos para o APK',note10('Não são recursos ativos nesta versão.')+['Rede e multiplayer','Conquistas','Ferramentas avançadas','Gravação'].map(p=>item(p,'chip','','nativePrefs44:'+p,I('chev'))).join(''));return}if(cmd==='resetViews44'){dlg10('Restaurar visualizações?',note10('Remove apenas as preferências individuais de visualização, mantendo os padrões definidos na Galeria de jogos.'),'<button data-act="dismiss">Cancelar</button><button data-act="resetViewsYes44">Restaurar</button>');return}if(cmd==='resetViewsYes44'){for(let k of Object.keys(prefs))if(k.startsWith('view.')||k.startsWith('cover.shape.'))delete prefs[k];save();modal=null;render();toast('Visualizações restauradas');return}beforeAct44(a)};
// V45 — opções nativas nas seções definitivas; sem catálogo futuro separado.
delete settingsData['Conquistas'];delete settingsData['Gravação'];delete nativePrefs44['Conquistas'];delete nativePrefs44['Gravação'];
settingsData['Configurações']=settingsData['Configurações'].map(([g,rows])=>[g,rows.filter(r=>!['Recursos previstos para o APK','Ajuda','Sobre'].includes(r[0])).map(r=>r[2]==='Depende do motor'?[r[0],r[1],'',...r.slice(3)]:r)]);
settingsData['Configurações'].find(g=>g[0]==='Emulação')[1].push(P('Rede e multiplayer','globe'),P('Ferramentas avançadas','settings'));
globalPages44.delete('Ajuda');globalPages44.delete('Sobre');
function nativeRows45(p){let groups=nativePrefs44[p]||[],seen=new Set((settingsData[p]||[]).flatMap(g=>g[1].map(r=>r[0])));return groups.map(([g,rows])=>[g,rows.filter(r=>{if(seen.has(r[0])||['Conquistas','Gravação'].includes(r[0]))return false;seen.add(r[0]);return true})]).filter(g=>g[1].length)}
function nativeRow45(p,r){let [t,i,sub,type,val,min,max]=r,key=scopeKey4()+'|'+p+'|'+t,def=type==='choice'?val?.[0]:val,v=prefValue4(t,def,p),tail='';if(type==='toggle')tail='<span class="toggle '+(v?'on':'')+'"></span>';else if(type==='choice')tail='<small class="native-value45">'+esc(v??'')+'</small>'+I('chev');else if(type==='range')return '<div class="range native-row45" aria-disabled="true"><label>'+esc(t)+'<span>'+esc(v)+'</span></label><input type="range" min="'+min+'" max="'+max+'" value="'+esc(v)+'" disabled></div>';else if(type==='text')tail='<small class="native-value45">'+esc(prefs[key]||'')+'</small>'+I('chev');else tail=I('chev');return '<button class="pref native-row45" disabled>'+I(i)+'<span class="info"><strong>'+esc(t)+'</strong>'+(sub?'<small>'+esc(sub)+'</small>':'')+'</span>'+tail+'</button>'}
settings=function(){let html=beforeSettings44();if(!settingsData[page])return html;let groups=nativeRows45(page);if(!groups.length)return html;let pending=groups.map(([g,rows])=>group(g,rows.map(r=>nativeRow45(page,r)).join(''))).join('');const active=html.includes('class="pref"')||html.includes('class="range"');
  const message=note10('Estes ajustes dependem do suporte do motor. Os valores exibidos são apenas para consulta.');
  const group156=active?'<details class="pending156"><summary>Opções indisponíveis neste menu</summary>'+message+pending+'</details>':'<section class="pending156">'+message+pending+'</section>';
  return html.replace('</main>',group156+'</main>')};
function settingsArea45(){return !!settingsData[page]||['gameconfig','mapping','combos','cheatlist','diagnosticsPC','resourcesPC','pluginsPC','translationPC'].includes(page)}
const priorTop45=top;top=function(){let h=priorTop45();return settingsArea45()?h.replace(/<button\b[^>]*data-act="more"[^>]*>[\s\S]*?<\/button>/g,''):h};
const priorModal45=renderModal;renderModal=function(){if(modal?.type==='more'&&settingsArea45()){modal=null;document.querySelector('.shade')?.remove();return}priorModal45()};
function isDemoRecord45(g){return !!g&&(g.demo===true||['forja-demo-n64','forja-demo-psp','forja-demo-vn-comparison'].includes(g.id)||/^demo-[a-z0-9]+-\d+$/.test(String(g.id||'')))}
function removeDemoRecords45(){let ids=new Set(games.filter(isDemoRecord45).map(g=>g.id));if(!ids.size)return false;games=games.filter(g=>!ids.has(g.id));if(selected&&ids.has(selected.id)){selected=null;selectedCore=null}return true}
const priorRender45=render;render=function(){if(removeDemoRecords45())save();priorRender45()};
const priorAct45=act;act=function(a){let cmd=a.split(':')[0],v=a.slice(cmd.length+1);if(cmd==='adddemo'||cmd.startsWith('demoRestore')||cmd==='demoChoose20'||cmd==='nativeCatalog44'||cmd==='nativePrefs44'||cmd==='page'&&['Ajuda','Sobre','Conquistas','Gravação'].includes(v)||cmd==='more'&&settingsArea45()){modal=null;render();return}priorAct45(a)};
if(removeDemoRecords45())save();
// BEGIN pulse109
function pulseLevel109(values){
  const prefix='global|Aparência dos controles|';
  if(values[prefix+'Pulsar ao toque']===false)return 0;
  const n=Number(values[prefix+'Intensidade da pulsação (%)']??7);
  return [7,5,10,15,0].reduce((a,b)=>Math.abs(n-b)<Math.abs(n-a)?b:a);
}
// END pulse109
const pulseLabels109=[[0,'Desativado'],[5,'Suave'],[7,'Padrão'],[10,'Forte'],[15,'Muito forte']];
const pulseRows109=settingsData['Aparência dos controles'][0][1];
for(const [,rows] of settingsData['Aparência dos controles']){
  for(let i=rows.length-1;i>=0;i--)if(['Pulsar ao toque','Intensidade da pulsação (%)'].includes(rows[i][0]))rows.splice(i,1);
}
pulseRows109.push(['Pulsar ao toque','game','Intensidade geral para todos os jogos','pulse109']);
const beforePulse109=act;
act=function(a){
  if(a==='pulse109'){
    dlg10('Pulsar ao toque',note10('Vale para todos os jogos a partir da próxima abertura. A área de toque permanece igual.')+
      pulseLabels109.map(([n,label])=>item(label+(n?' (+'+n+'%)':''),'game',pulseLevel109(prefs)===n?'Selecionado':'','pulse109:'+n)).join(''));
    return;
  }
  if(a.startsWith('pulse109:')){
    const level=Number(a.split(':')[1]);
    if(!pulseLabels109.some(([n])=>level===n))return;
    if(window.ForjaFolders&&!window.ForjaFolders.setPulse109(level)){toast('Não foi possível salvar a intensidade.');return}
    prefs['global|Aparência dos controles|Pulsar ao toque']=level!==0;
    prefs['global|Aparência dos controles|Intensidade da pulsação (%)']=level;
    save();modal=null;render();return;
  }
  return beforePulse109(a);
};
if(window.ForjaFolders?.setPulse109)window.ForjaFolders.setPulse109(pulseLevel109(prefs));
// V50 — associação dos quatro controles, sem dependência de motor.
function multiplayerDialog50(){let pads=connectedPads50(),links=padLinks50(pads),cfg=prefs['physical.players50']||{};let rows=Array.from({length:4},(_,i)=>{let n=i+1,p=pads.find(p=>links.get(p.index)===n),v=cfg[n]&&cfg[n]!=='off'&&p?padId50(p):cfg[n]||'',options='<option value="">Automático</option><option value="off" '+(v==='off'?'selected':'')+'>Desativado</option>'+pads.map(p=>'<option value="'+esc(padId50(p))+'" '+(v===padId50(p)?'selected':'')+'>'+esc('Controle '+(p.index+1)+' · '+(p.id||'Gamepad'))+'</option>').join('');if(v&&v!=='off'&&!pads.some(p=>padId50(p)===v))options+='<option selected value="'+esc(v)+'">Controle desconectado</option>';return '<label class="v4input pad-player50">Jogador '+n+'<select id="padPlayer50_'+n+'">'+options+'</select><small>'+esc(p?'Conectado: '+(p.id||'Gamepad'):v==='off'?'Desativado':'Aguardando controle')+'</small></label>'}).join('');dlg10('Vínculo multiplayer',note10('Conecte até quatro controles Bluetooth/USB. O jogador 1 navega pela interface. Se o Android alterar o identificador após reconectar, selecione novamente o controle.')+rows+item('Atualizar controles','restart',pads.length+' detectado(s)','padRefresh50')+item('Mapear funções do emulador','game','Menu Forja: botão Guide/Home (se reconhecido) ou comando personalizado','padFunctions50'),'<button data-act="dismiss">Cancelar</button><button data-act="padApply50">Aplicar</button>')}
const priorAct50=act;act=function(a){if(['mapping:Multiplayer','mapping:Vínculo multiplayer','padRefresh50'].includes(a)){multiplayerDialog50();return}if(a==='padApply50'){let cfg={},used=new Set();for(let n=1;n<=4;n++){let v=$('#padPlayer50_'+n)?.value||'';if(v&&v!=='off'&&used.has(v)){toast('Cada controle deve pertencer a apenas um jogador');return}if(v&&v!=='off')used.add(v);if(v)cfg[n]=v}prefs['physical.players50']=cfg;save();modal=null;render();toast('Vínculos dos jogadores salvos');return}if(a==='padFunctions50'){modal=null;priorAct50('functionbind');return}priorAct50(a)};
// BEGIN persistent identity 117
  function persistentValid106(value,system){
    return typeof value==='string'&&value.length>=8&&
      (value.length<=8192&&value.startsWith('saf53:'+system+':content://')||
       value.length<=256&&/^forja-[A-Za-z0-9-]+$/.test(value));
  }
  function newPersistent106(){return 'forja-'+(globalThis.crypto?.randomUUID?.()||Date.now().toString(36)+Math.random().toString(36).slice(2)+Math.random().toString(36).slice(2))}
  function ensurePersistent106(g){
    if(!g||g.demo||!['vn','rpgm'].includes(g.system)||!g.sourceUri53)return '';
    if(persistentValid106(g.persistentId106,g.system))return g.persistentId106;
    // Do not invent a competing identity when the native vault could not be read.
    if(g.bindingUnavailable121)return '';
    g.persistentId106=newPersistent106();
    if(typeof games!=='undefined'&&games.includes(g)&&typeof save==='function')save();
    return g.persistentId106;
  }
  // Generic field/subfolder names are never accepted as a game title (1.1.8).
  function validTitle118(value){
    if(typeof value!=='string')return false;
    const v=value.trim().toLowerCase();
    return v.length>0&&v.length<=256&&!['version','game','windows','pc','ren\'py','renpy'].includes(v);
  }
// END persistent identity 117
// Android: the original file manager browses a real authorized SAF tree.
if(typeof window.ForjaFolders!=='undefined'){
  const nativeFolders51=new Map(),nativeRequests51=new Map();
  let nativeSerial51=0,nativeEpoch51=0,nativeFolderError51='';
  function requestNative51(key){
    if(nativeFolders51.has(key))return;
    nativeFolders51.set(key,{loading:true,entries:[]});
    const request=String(++nativeSerial51);
    nativeRequests51.set(request,{key,epoch:nativeEpoch51});
    try{window.ForjaFolders.list(key,request)}catch(e){nativeRequests51.delete(request);nativeFolders51.set(key,{error:'Não foi possível acessar a pasta.',entries:[]})}
  }
  function childrenNative51(key){
    requestNative51(key);
    const data=nativeFolders51.get(key);
    return (data.entries||[]).slice().sort((a,b)=>Number(b.dir)-Number(a.dir)||a.name.localeCompare(b.name,'pt-BR',{numeric:true,sensitivity:'base'})).map(r=>r.dir?dir21(r.name,r.key,()=>childrenNative51(r.key),'Pasta'):Object.assign(file21(r.name,null,r.size==null?'Arquivo':Number(r.size).toLocaleString('pt-BR')+' bytes',true),{native51:r}));
  }
  function resetNative51(){nativeEpoch51++;nativeRequests51.clear();nativeFolders51.clear();folderPath21=[];search='';}
  window.ForjaNativeFolderResult=function(request,data){
    const pending=nativeRequests51.get(request);nativeRequests51.delete(request);
    if(!pending||pending.epoch!==nativeEpoch51)return;
    nativeFolders51.set(pending.key,data||{entries:[],error:'Resposta indisponível.'});
    if(page==='browser')render();
  };
  window.ForjaNativeFolderChanged=function(error){
    if(error&&page!=='browser')toast(error);
    nativeFolderError51=error||'';
    if(!error){if(scanRequest53||scanPending108)stopScan107();cursor106=0;for(const g of games){delete g.libraryData109;delete g.backup109;}previousSave59();libraryDirtyCovers109.clear();clearPreviews151();external106.clear();nativeOriginal38.clear();ready106.clear();syncQueue108.clear();if(backupTransfer90)abortBackupTransfer90();extractQueue82=[];scanGroups87=[];scanRetry87=[];scanOnly87=null;resetNative51();generalRequest67='';generalPending67=null;generalVersions76=[];generalAuto78=null;backupAutoWrite78({enabled:false});coverRequest66='';coverExpected66=null;restoreRequest58='';restoreGame58=null;restoreConfig58=null;gameVersions77=[];scanRequest53='';scanCandidates53=[];scanUpdates54=[];autoTarget57='';autoLast57.clear();autoGlobal57=0;scheduleAuto57();sourceRequest56='';sourcePending56.clear();sourceStatus56.clear();sourceLast56=0;sourceOffset56=0;setTimeout(refreshSources56,500);}
    if(page==='browser')render();
  };
  currentFolder21=function(){
    requestNative51('');
    const root=dir21(nativeFolders51.get('')?.name||'.Forja','root',()=>childrenNative51('')),trail=[root];
    let node=root;
    for(const key of folderPath21){
      const child=node.children().find(n=>n.kind==='dir'&&n.key===key);
      if(!child)break;
      node=child;trail.push(node);
    }
    folderPath21=trail.slice(1).map(n=>n.key);
    return {node,trail};
  };
  browser=function(){
    return '<main class="prefs">'+group('Arquivos',fileActions121()+item('Gerenciador de capas','folder','Buscar, importar e ajustar','covers116'))+(outside106().length?item('Organizar jogos fora da .Forja','folder',String(outside106().length),'organize106'):'')+(nativeFolderError51?note10(nativeFolderError51):'')+'</main>';
  };
  let nativeWriting52=false;
  window.ForjaNativeFolderWrite=function(token,message,error){
    nativeWriting52=false;
    nativeFolderError51=error||'';
    if(!error){nativeFolders51.delete(token);if(page==='browser')render();if(message)toast(message)}
    else if(page==='browser'){render();toast(error)}
  };
  function nativeWriteReady52(){
    if(nativeWriting52){toast('Operação em andamento.');return false}
    if(!nativeFolders51.get('')?.writable){toast('Autorize a pasta com permissão de escrita.');return false}
    return true
  }
  const nativeMenu51=menu18;
  menu18=function(){
    if(page==='browser')return '<div class="menu menu18">'+menuRow('Autorizar arquivos, mídia e cartão SD','lock','authorize121')+menuRow('Escanear pasta Forja','folder','scanForja121')+menuRow('Escanear geral','search','scanGeneral121')+menuRow('Escolher manualmente','folderopen','chooseGame121')+menuRow('Busca automática na pasta Forja · '+(prefs.automaticDiscovery57===true?'Ativada':'Desativada'),'search','autoDiscovery111')+'</div>';
    return nativeMenu51();
  };
  // Explicit local library scan: keep original documents, preserve existing records.
  let scanRequest53='',scanCandidates53=[],scanPartial53=false,scanUpdates54=[],autoTarget57='';
  let scanGroups87=[],scanRetry87=[],scanOnly87=null,scanMode121='';
  let libraryScanAfter109=false;
  let scanTimer107=null;
  let scanMinimized108=false,scanPending108=null,scanDone108=0,scanTotal108=0,scanAdded108=0;
  let scanChunkRequest108='',scanChunks108=[];
  function backgroundScan108(){return !!scanRequest53&&!autoTarget57&&!scanOnly87&&['forja','general','library109'].includes(scanMode121)}
  function scanPercent108(){return scanTotal108>0&&scanDone108<scanTotal108?Math.floor(100*scanDone108/scanTotal108):null}
  function scanBadgeText108(){if(scanPending108?.report)return 'Biblioteca atualizada';if(scanMode121==='library109'&&libraryRefresh109)return 'Atualizando '+libraryRefresh109.done+'/'+libraryRefresh109.list.length;const percent=scanPercent108();return scanPending108?'Busca concluída':percent===null?'Escaneando…':percent+'% · análise'}
  function scanBadge108(){
    return (backgroundScan108()||scanPending108)?'<span id="scanBadge108" data-act="scanOpen108" title="Consultar escaneamento" style="display:block;color:var(--accent);font-size:10px;line-height:1.2">'+esc(scanBadgeText108())+'</span>':'';
  }
  const scanBottom108=bottom;
  bottom=function(){return scanBottom108().replace('Arquivos</button>','Arquivos'+scanBadge108()+'</button>')};
  function refreshScanBadge108(){
    const badge=document.getElementById('scanBadge108');
    if(badge)badge.textContent=scanBadgeText108();
  }
  function minimizeScan108(){
    if(!backgroundScan108()||!modal?.scan106)return;
    scanMinimized108=true;modal=null;render();
  }
  function openScan108(){
    if(scanPending108&&!scanRequest53){
      const pending=scanPending108;scanPending108=null;
      if(pending.report){modal=null;render();showLibraryReport151(pending.report);return;}
      scanRequest53=pending.request;scanMode121=pending.mode;scanAdded108=pending.added;
      scanMinimized108=false;modal=null;
      window.ForjaNativeScanResult(pending.request,pending.data);return;
    }
    if(!backgroundScan108())return;
    scanMinimized108=false;
    if(scanMode121==='library109'){libraryDialog151();return;}
    progress106(scanMode121==='general'?'Escaneando armazenamento…':'Escaneando pasta Forja…');
    paintScan108();
  }
  function clearScanTimer107(){if(scanTimer107!==null){clearTimeout(scanTimer107);scanTimer107=null}}
  function stopScan107(message){
    clearScanTimer107();libraryScanAfter109=false;refreshing109=null;if(libraryRefresh109?.done||libraryRefresh109?.updated)previousSave59();libraryRefresh109=null;
    scanRequest53='';scanMode121='';autoTarget57='';scanOnly87=null;
    scanMinimized108=false;scanPending108=null;scanDone108=scanTotal108=scanAdded108=0;
    scanChunkRequest108='';scanChunks108=[];
    try{window.ForjaFolders.cancel106()}catch(e){}
    if(modal?.scan106){modal=null;render()}
    else if(!modal&&!document.hidden)render();
    if(message)toast(message);
  }
  function armScan107(request){
    clearScanTimer107();
    scanTimer107=setTimeout(()=>{
      scanTimer107=null;
      if(scanRequest53===request)stopScan107('A leitura não respondeu. Tente novamente ou escolha a pasta manualmente.');
    },90000);
  }
  function paintScan108(phase){
    const label=document.getElementById('scanPhase107'),bar=document.getElementById('scanBar108'),percent=scanPercent108();
    if(label)label.textContent=backgroundScan108()?(percent===null?'Descobrindo ou conferindo arquivos…':'Identificação local: '+scanDone108+' / '+scanTotal108+' ('+percent+'%)')+(scanAdded108?' · '+scanAdded108+' novos':''):String(phase||'Lendo arquivos...');
    if(bar){if(percent===null)bar.removeAttribute('value');else bar.value=percent;}
    refreshScanBadge108();
  }
  window.ForjaScanProgress107=function(request,phase,waiting,done,total){
    if(request!==scanRequest53)return;
    if(waiting)clearScanTimer107();else armScan107(request);
    if(scanMode121==='library109'){paintLibrary109(phase);return;}
    scanTotal108=Number.isSafeInteger(total)&&total>0?total:0;
    scanDone108=Number.isSafeInteger(done)?Math.max(0,Math.min(done,scanTotal108)):0;
    paintScan108(phase);
  };
  window.ForjaScanBatch108=function(request,groups){
    if(request!==scanRequest53||!backgroundScan108()||!Array.isArray(groups)||layoutTx14)return;
    const candidates=groups.filter(g=>g&&/^[a-f0-9]{64}$/.test(g.sha106||'')&&!g.incomplete106).flatMap(scanCandidate53);
    const {added}=planNativeLibrary54(games,candidates,true);
    if(!added.length)return;
    for(const g of added){delete prefs['skipAuto.'+g.id];games.push(g);}
    scanAdded108+=added.length;save();
    // No modal replacement or rerender inside a live game/editor.
    if(!modal&&!document.hidden&&['home','category','library'].includes(page))render();
    paintScan108();
  };
  const autoLast57=new Map();
  let autoGlobal57=0,autoTimer57=null;


  function duplicateEqual109(a,b){return JSON.stringify(a)===JSON.stringify(b)}
  function duplicateOwn109(object,key){return Object.prototype.hasOwnProperty.call(object,key)}
  function duplicatePrimary109(list){
    const exact=list.filter(g=>persistentValid106(g.persistentId106,g.system)&&g.id===g.persistentId106);
    if(exact.length===1)return exact[0];
    if(exact.length>1)return null;
    let candidates=list;
    const inside=candidates.filter(g=>g.inside106===true);
    if(inside.length===1)return inside[0];
    if(inside.length>1)candidates=inside;
    const canonical=candidates.filter(g=>typeof g.sourceUri53==='string'&&g.id==='saf53:'+g.system+':'+g.sourceUri53);
    if(canonical.length===1)return canonical[0];
    if(canonical.length>1)candidates=canonical;
    const sourced=candidates.filter(g=>typeof g.sourceUri53==='string'&&g.sourceUri53);
    if(sourced.length===1)return sourced[0];
    if(sourced.length>1)candidates=sourced;
    const entered=candidates.filter(g=>typeof g.entryUri53==='string'&&g.entryUri53);
    return entered.length===1?entered[0]:null;
  }
  function mergeDuplicateGame109(primary,dup){
    if(primary.system!==dup.system||!primary.sha106||primary.sha106!==dup.sha106||primary.persistentId106!==dup.persistentId106)
      throw Error('Conteúdo, versão ou identidade divergente');
    for(const g of [primary,dup])if(g.aliases106!=null&&!Array.isArray(g.aliases106))throw Error('Aliases inválidos');
    const next={...primary},location=new Set(['id','sourceUri53','entryUri53','filename','entry','folder','extractedUri64','extractedRoot61','extractedEntry61','extractedStorage82','archive','archiveMember60','inside106','region106','revision106','size','fileCount','evidence','unpackedSize60','archiveModified64','extractedBytes61','extractedGameBytes108','extractedSourceSize64','extractedSourceModified64','originalRemoved83']);
    const identity=new Set(['id','system','persistentId106','sha106','aliases106','name','nameEdited']);
    const keys=new Set([...Object.keys(primary),...Object.keys(dup)]);
    for(const key of keys){
      if(identity.has(key)||location.has(key))continue;
      if(key==='libraryData109'){if(!duplicateOwn109(primary,key)&&duplicateOwn109(dup,key))next[key]=dup[key];continue}
      if(!duplicateOwn109(primary,key)&&duplicateOwn109(dup,key)){next[key]=dup[key];continue}
      if(duplicateOwn109(primary,key)&&duplicateOwn109(dup,key)&&!duplicateEqual109(primary[key],dup[key]))throw Error('Dados do jogo conflitam: '+key);
    }
    const custom=g=>g.nameEdited===true||typeof g.name==='string'&&!!g.name&&g.name!==g.filename;
    const primaryCustom=custom(primary),dupCustom=custom(dup);
    if(primaryCustom&&dupCustom&&primary.name!==dup.name)throw Error('Nomes personalizados conflitam');
    if(!primaryCustom&&dupCustom){next.name=dup.name;next.nameEdited=true}
    else if(primaryCustom){next.name=primary.name;next.nameEdited=true}
    else{if(primary.name===undefined&&dup.name!==undefined)next.name=dup.name;if(dup.nameEdited===true)next.nameEdited=true}
    return next;
  }
  function mergeDuplicateRecords109(records,from,to,label){
    const next={...records};
    if(!duplicateOwn109(records,from))return next;
    if(duplicateOwn109(records,to)&&!duplicateEqual109(records[from],records[to]))throw Error(label+' conflitantes');
    next[to]=records[from];
    return next;
  }
  function mergeDuplicateNative109(records,from,game){
    const next={...records};
    for(const [key,value] of Object.entries(records)){
      let parsed;try{parsed=JSON.parse(key)}catch{continue}
      if(!Array.isArray(parsed)||parsed[0]!==from)continue;
      const target=JSON.stringify([game.id,game.sha106||parsed[1]||'',game.sourceUri53||parsed[2]||'']);
      if(duplicateOwn109(next,target)&&!duplicateEqual109(next[target],value))throw Error('Capas nativas conflitantes');
      next[target]=value;
    }
    return next;
  }
  function planDuplicateReconciliation109(data,auxiliary={}){
    if(!data||!Array.isArray(data.games)||data.games.length>4096||!auxiliary||typeof auxiliary!=='object')throw Error('Reconciliação inválida');
    const games=data.games,conflicts=[],remaps=[],seen=new Set(),removed=new Set(),replacements=new Map();
    const conflict=(list,reason)=>{
      const ids=list.map(g=>g&&g.id).filter(id=>typeof id==='string'),key=JSON.stringify([ids,reason]);
      if(seen.has(key))return;seen.add(key);conflicts.push({ids,reason});
    };
    const valid=g=>!!(g&&typeof g.id==='string'&&g.id&&persistentValid106(g.persistentId106,g.system));
    const identity=g=>valid(g)?'p:'+g.system+':'+g.persistentId106:'l:'+(g&&g.id);
    const legacyKey=g=>JSON.stringify([g.system,g.sha106||'',g.entryUri53||'',g.sourceUri53||'',g.entryUri53||g.sourceUri53?'':'id:'+g.id]);
    for(const g of games)if(!g||typeof g!=='object'||typeof g.id!=='string'||!g.id)conflict([g],'Registro de biblioteca inválido');
    const byId=new Map(),byHash=new Map(),byPersistent=new Map(),byPersistentId=new Map(),byLegacy=new Map(),blockedLegacy=new Set();
    for(const g of games){
      if(!g||typeof g!=='object')continue;
      if(!byId.has(g.id))byId.set(g.id,[]);byId.get(g.id).push(g);
      if(g.system&&g.sha106){const key=g.system+':'+g.sha106;if(!byHash.has(key))byHash.set(key,[]);byHash.get(key).push(g)}
      if(valid(g)){
        const key=g.system+'|'+g.persistentId106;if(!byPersistent.has(key))byPersistent.set(key,[]);byPersistent.get(key).push(g);
        if(!byPersistentId.has(g.persistentId106))byPersistentId.set(g.persistentId106,[]);byPersistentId.get(g.persistentId106).push(g);
        blockedLegacy.add(legacyKey(g));
      }
    }
    for(const list of byId.values())if(list.length>1)conflict(list,'IDs duplicados');
    for(const list of byHash.values()){
      if(list.length<2)continue;
      const persistent=list.filter(valid),different=persistent.length?new Set(list.map(identity)).size>1:new Set(list.map(legacyKey)).size>1;
      if(different)conflict(list,'Mesmo conteúdo com identidades diferentes');
    }
    for(const list of byPersistentId.values())if(new Set(list.map(g=>g.system)).size>1)conflict(list,'PersistentId em sistemas diferentes');
    for(const g of games){
      if(!g||typeof g!=='object'||valid(g)||g.demo||!g.sha106)continue;
      const key=legacyKey(g);
      if(blockedLegacy.has(key)){conflict(games.filter(x=>x&&legacyKey(x)===key),'Identidade legada ambígua');continue}
      if(!byLegacy.has(key))byLegacy.set(key,[]);byLegacy.get(key).push(g);
    }
    let work={prefs:data.prefs,slots:data.slots,mappings:data.mappings,layouts:data.layouts,enabled:data.enabled,v4:data.v4,v10:data.v10,v11:data.v11};
    let nextCovers=auxiliary.coverRecords38||{},nextFolders=auxiliary.coverFolderHandles38||{},nextExternal=auxiliary.external106||{},nextNative=auxiliary.nativeOriginal38||{};
    let merged=0;
    for(const list of [...byPersistent.values(),...byLegacy.values()]){
      if(list.length<2)continue;
      if(list.some(g=>!g||g.demo)){conflict(list,'Registro duplicado inválido');continue}
      if(new Set(list.map(g=>g.id)).size!==list.length){conflict(list,'IDs duplicados');continue}
      const primary=duplicatePrimary109(list);
      if(!primary){conflict(list,'Primária ambígua; registros preservados');continue}
      const dups=list.filter(g=>g!==primary);
      try{
        let groupWork=work,groupCovers=nextCovers,groupFolders=nextFolders,groupExternal=nextExternal,groupNative=nextNative,mergedPrimary={...primary};
        const groupRemaps=[];
        for(const dup of dups){
          mergedPrimary=mergeDuplicateGame109(mergedPrimary,dup);
          const from=dup.id,to=mergedPrimary.id;
          const planned=planIdentityRemap109(groupWork,from,to,dup.sha106,mergedPrimary.sha106,true);
          const covers=planIdentityRecords109(groupCovers,from,to,true,'Capas');
          const folders=planIdentityRecords109(groupFolders,from,to,true,'Vínculos de pastas de capas');
          const external=mergeDuplicateRecords109(groupExternal,from,to,'Capas externas');
          const native=mergeDuplicateNative109(groupNative,from,mergedPrimary);
          const aliases=[...new Set([...(Array.isArray(mergedPrimary.aliases106)?mergedPrimary.aliases106:[]),...(Array.isArray(dup.aliases106)?dup.aliases106:[]),dup.id,dup.sourceUri53,dup.entryUri53])].filter(x=>typeof x==='string'&&x);
          mergedPrimary.aliases106=aliases;
          groupWork=planned;groupCovers=covers;groupFolders=folders;groupExternal=external;groupNative=native;groupRemaps.push({from,to});
        }
        work=groupWork;nextCovers=groupCovers;nextFolders=groupFolders;nextExternal=groupExternal;nextNative=groupNative;
        replacements.set(primary,mergedPrimary);for(const dup of dups)removed.add(dup);remaps.push(...groupRemaps);merged+=dups.length;
      }catch(error){conflict(list,error.message||'Falha na migração; registros preservados')}
    }
    const nextGames=games.filter(g=>!removed.has(g)).map(g=>replacements.get(g)||g);
    return {data:{...data,...work,games:nextGames},coverRecords38:nextCovers,coverFolderHandles38:nextFolders,external106:nextExternal,nativeOriginal38:nextNative,merged,conflicts,remaps};
  }
  // BEGIN native library reconciliation
  function uniqueImports109(records,candidates){
    const ids=new Set(),entries=new Set(),accepted=[];
    const all=records.concat(candidates);
    for(let i=0;i<all.length;i++){
      const g=all[i];
      const entry=JSON.stringify([g.system,g.entryUri53,['nes','snes','n64','gb','gbc','gba','ps1',...(typeof classic158==='undefined'?[]:classic158)].includes(g.system)?g.archiveMember60:null]);
      if(i>=records.length){
        if(ids.has(g.id)||entries.has(entry))continue;
        accepted.push(g);
      }
      ids.add(g.id);entries.add(entry);
    }
    return accepted;
  }
  function planNativeLibrary54(records,candidates,partial){
    const byId=new Map(),byEntry=new Map(),byContent=new Map(),byPersistent=new Map();
    const entryKey=g=>JSON.stringify([g.system,g.entryUri53,['nes','snes','n64','gb','gbc','gba','ps1',...(typeof classic158==='undefined'?[]:classic158)].includes(g.system)?g.archiveMember60:null]);
    for(const g of records){
      if(!byId.has(g.id))byId.set(g.id,g);if(g.sha106)byContent.set(g.system+':'+g.sha106,g);
      if(g.entryUri53&&!byEntry.has(entryKey(g)))byEntry.set(entryKey(g),g);
      if(persistentValid106(g.persistentId106,g.system)&&!byPersistent.has(g.persistentId106))byPersistent.set(g.persistentId106,g);
    }
    const added=[],updates=[],seen=new Set();
    const fields=['bindingUnavailable121','sha106','region106','revision106','inside106','engine','filename','entry','folder','sourceUri53','entryUri53','size','fileCount','evidence','archive','archiveMember60','unpackedSize60','archiveModified64'];
    for(const g of [...candidates].sort((a,b)=>Number(!!b.inside106)-Number(!!a.inside106))){
      const key=g.sha106?g.system+':'+g.sha106:entryKey(g);
      if(!g.entryUri53||seen.has(key))continue;
      seen.add(key);
      const persistent=persistentValid106(g.persistentId106,g.system)?g.persistentId106:'',pc=['vn','rpgm'].includes(g.system);
      const persistentOld=persistent?byPersistent.get(persistent):null,idOld=byId.get(g.id),entryOld=byEntry.get(entryKey(g)),contentOld=byContent.get(key);
      const old=persistentOld||idOld||entryOld||contentOld;
      if(!old){
        if(pc&&!persistent)g.persistentId106=ensurePersistent106(g);
        added.push(g);continue;
      }
      if(partial&&!g.sha106||!old.sourceUri53)continue;
      const samePersistent=!!(persistent&&persistentValid106(old.persistentId106,old.system)&&old.persistentId106===persistent),sameContent=!!(old.sha106&&g.sha106&&old.sha106===g.sha106),sameLocation=!!((idOld&&idOld===old)||(entryOld&&entryOld===old));
      if(persistentOld&&((idOld&&idOld!==persistentOld)||(entryOld&&entryOld!==persistentOld)||(contentOld&&contentOld!==persistentOld&&contentOld.persistentId106&&contentOld.persistentId106!==persistent)))continue;
      if(pc&&persistent&&old.persistentId106&&old.persistentId106!==persistent){
        if(sameContent&&!sameLocation)added.push(g);
        continue;
      }
      if(old.sha106&&g.sha106&&old.sha106!==g.sha106&&(!pc||!samePersistent))continue;
      if(pc&&sameContent&&!samePersistent&&!sameLocation){
        if(!persistent)g.persistentId106=ensurePersistent106(g);
        added.push(g);continue;
      }
      if(old.inside106&&!g.inside106&&old.id!==g.id)continue;
      const patch={};
      if(old.originalRemoved83&&g.archiveMember60)patch.originalRemoved83=false;
      if(old.id!==g.id&&(sameContent||samePersistent)){
        patch.id=g.id;
        if(old.archiveMember60&&!g.archiveMember60)for(const k of ['extractedRoot61','extractedEntry61','extractedUri64','extractedStorage82','extractedBytes61','extractedGameBytes108','extractedSourceSize64','extractedSourceModified64','archive','archiveMember60','unpackedSize60','archiveModified64'])patch[k]=undefined;
      }else if(pc&&old.sourceUri53!==g.sourceUri53&&!samePersistent)continue;
      if(pc&&old.persistentId106!==persistent&&(!old.persistentId106||samePersistent)){
        const identity=old.persistentId106||persistent||(sameContent?newPersistent106():'');
        if(identity)patch.persistentId106=identity;
      }
      for(const f of fields){
        if(g[f]===undefined&&f.endsWith('106'))continue;
        if(f==='engine'&&(old.engineEdited||old.system==='vn'&&['Ren’Py 7','Ren’Py 8'].includes(old.engine)))continue;
        if(JSON.stringify(old[f])!==JSON.stringify(g[f]))patch[f]=g[f];
      }
      if(g.originalPlayers156&&g.originalPlayers156!==old.originalPlayers156)patch.originalPlayers156=g.originalPlayers156;
      if(!old.catalogue156&&!old.catalogueEdited156&&g.catalogue156)patch.catalogue156=g.catalogue156;
      if(!old.nameEdited&&g.name&&(['Metadados internos','Catálogo ROM'].includes(g.metadataOrigin)||g.metadataOrigin?.startsWith('Nome do arquivo')&&old.metadataOrigin?.startsWith('Nome do arquivo'))&&!(old.metadataOrigin==='Catálogo ROM'&&g.metadataOrigin!=='Catálogo ROM')){
        if(g.name!==old.name)patch.name=g.name;
        if(old.metadataOrigin!==g.metadataOrigin)patch.metadataOrigin=g.metadataOrigin;
      }
      if(!old.versionEdited&&g.version&&g.version!==old.version)patch.version=g.version;
      if(Object.keys(patch).length)updates.push({record:old,patch});
    }
    return {added,updates};
  }
  // END native library reconciliation

  // Metadata-only preview. Actual RPYC/RPA signatures and script contents are
  // validated natively before launching; never select scripts from renpy/common.
  function vnIndex53(files){
    const rows=files.map(f=>({f,p:String(f.path).toLowerCase()}));
    const has=re=>rows.some(x=>re.test(x.p));
    const engine=has(/^renpy\/(?:__init__\.pyc?|bootstrap\.py)$/)&&has(/^[^/]+\.(?:exe|sh|py)$/);
    for(const prefix of ['game/','']){
      const content=rows.filter(x=>x.p.startsWith(prefix)&&!x.p.slice(prefix.length).includes('/')).map(x=>({...x,n:x.p.slice(prefix.length)}));
      const scripts=content.filter(x=>/\.rpyc?$/.test(x.n)),archive=content.find(x=>/\.rpa$/.test(x.n));
      const options=scripts.some(x=>/^options\.rpyc?$/.test(x.n)),screen=scripts.some(x=>/^(screens|gui)\.rpyc?$/.test(x.n));
      const entry=scripts.find(x=>/^script\.rpyc?$/.test(x.n));
      const other=scripts.find(x=>! /^(options|screens|gui)\.rpyc?$/.test(x.n));
      const distinct=new Set(scripts.map(x=>x.n.replace(/\.rpyc?$/,''))).size;
      if(options&&screen&&(other||archive)||entry&&distinct>=3&&(options||screen)||engine&&(archive||other&&distinct>=2))
        return (entry||other||archive).f;
    }
    return null;
  }
  function pcEvidence53(files,system){
    const paths=files.map(f=>String(f.path).toLowerCase());
    const has=re=>paths.some(p=>re.test(p));
    if(system==='vn')return !!vnIndex53(files);
    if(system==='rpgm'){
      const modern=has(/^(www\/)?index\.html$/)&&has(/^(www\/)?js\/r(?:pg|mmz)_core\.js$/)&&has(/^(www\/)?data\/system\.json$/);
      const legacy=has(/^game\.ini$/)&&has(/^game\.exe$/)&&has(/^data\/.*\.(rxdata|rvdata2?|ldb)$|^game\.(rgssad|rgss2a|rgss3a)$/);
      return modern||legacy||(has(/^rpg_rt\.exe$/)&&has(/^rpg_rt\.ldb$/)&&has(/^rpg_rt\.lmt$/));
    }
    return true;
  }
  // BEGIN native ZIP recognition
  function archiveCandidate60(group,sys){
    const files=group.files||[];
    if(!group.archive||!group.uri||!files.length||files.length>12000)return [];
    const ext=f=>String(f.name).split('.').pop().toLowerCase();
    const pc=['vn','rpgm','construct','tyrano','twine','html5','electron'];
    let entry,engine='',evidence=[];
    if(pc.includes(sys.id)){
      let normalized=files;
      // Remove a common enclosing directory only when root-level evidence is absent.
      if(!pcEvidence53(normalized,sys.id)){
        const first=String(files[0].path).split('/')[0];
        if(!files.every(f=>f.path.startsWith(first+'/')))return [];
        normalized=files.map(f=>({...f,path:f.path.slice(first.length+1),originalPath:f.path}));
      }
      if(!pcEvidence53(normalized,sys.id))return [];
      if(sys.id==='vn'){
        const found=vnIndex53(normalized);if(!found)return [];
        entry={...found,path:found.originalPath||found.path};engine='Ren’Py (automático)';evidence=['Arquivos-base Ren’Py; validação do conteúdo ao abrir'];
      }else{
        const info=identify10(normalized.map(f=>({name:f.name,webkitRelativePath:f.path,size:Number(f.size)||0})),false);
        if(info.system!==sys.id)return [];
        const found=normalized.find(f=>f.path===info.entry);
        if(!found)return [];
        entry={...found,path:found.originalPath||found.path};engine=info.engine;evidence=info.evidence;
      }
    }else{
      let matches=files.filter(f=>sys.ext.includes(ext(f))&&!['zip','rar','7z','tar','gz','xapk','apks'].includes(ext(f)));
      if(['ps1','cd','pcecd','x68'].includes(sys.id)&&matches.some(f=>ext(f)==='m3u'))matches=matches.filter(f=>ext(f)==='m3u');
    if(matches.some(f=>['cue','gdi'].includes(ext(f))))matches=matches.filter(f=>['cue','gdi'].includes(ext(f)));
      if(['nes','snes','n64','gb','gbc','gba','ps1',...(typeof classic158==='undefined'?[]:classic158)].includes(sys.id)&&matches.length>1){
        return matches.map(f=>{
          const [record]=archiveCandidate60({...group,files:[f]},sys);
          return {...record,id:record.id+'\n'+f.path,entry:f.path,name:f.path.replace(/\.[^.]+$/,''),fileCount:1,
            unpackedSize60:Number.isSafeInteger(f.size)&&f.size>=0?f.size:null};
        });
      }
      // Do not guess which game to register when a ZIP has multiple ROMs.
      if(matches.length!==1)return [];
      entry=matches[0];
    }
    return [{id:'saf53:'+sys.id+':'+group.uri,name:group.name.replace(/\.(zip|rar|7z)$/i,''),system:sys.id,engine,filename:group.name,entry:entry.path,folder:group.name,sourceUri53:group.uri,entryUri53:group.uri,size:Number(group.archiveSize)||0,fileCount:files.length,evidence:[...evidence,'Índice do compactado; conteúdo não extraído'],storage28:'reference',archive:group.name,archiveMember60:entry.path,archiveModified64:Number(group.archiveModified)||0,unpackedSize60:['nes','snes','n64','gb','gbc','gba','ps1',...(typeof classic158==='undefined'?[]:classic158)].includes(sys.id)?(Number.isSafeInteger(entry.size)&&entry.size>=0?entry.size:null):(files.every(f=>Number.isSafeInteger(f.size)&&f.size>=0)?files.reduce((n,f)=>n+f.size,0):null)}];
  }
  // END native ZIP recognition
  function scanCandidate53(group){
    const sys=systems.find(s=>s.id===group.system),files=Array.isArray(group.files)?group.files:[];
    if(!sys||!files.length||!group.uri)return [];
    if(group.archive)return archiveCandidate60(group,sys);
    const ext=f=>String(f.name).split('.').pop().toLowerCase();
    const pc=['vn','rpgm','construct','tyrano','twine','html5','electron'];
    const build=(entry,name,uri,engine='',evidence=[])=>({...(group.catalogue156?{catalogue156:group.catalogue156,originalPlayers156:group.catalogue156.players}:{}),id:'saf53:'+sys.id+':'+uri,name,system:sys.id,engine,filename:entry.name,entry:entry.path,folder:group.name,sourceUri53:uri,entryUri53:entry.uri,sha106:group.sha106,inside106:group.inside106,region106:group.region106,revision106:group.revision106,persistentId106:group.persistentId106||'',bindingUnavailable121:!!group.bindingUnavailable121,
      size:group.bytes106??(group.incomplete106||group.nativeValidated121&&group.dir?null:group.dir&&uri===group.uri?files.reduce((n,f)=>n+(Number(f.size)||0),0):Number(entry.size)||0),fileCount:group.count106??(group.nativeValidated121&&group.dir?null:group.dir&&uri===group.uri?files.length:1),evidence,storage28:'reference'});
    if(sys.id==='j2me'&&group.nativeValidated121){
      if(!group.headerVerified113||!files[0]?.uri)return [];
      return [{...build(files[0],group.nativeTitle122||group.name,group.uri,group.midletProfile158||'MIDP'),version:group.nativeVersion122||''}];
    }
    if(group.nativeValidated121===true&&['vn','rpgm'].includes(sys.id)){
      if(!group.dir||!files[0]?.uri)return [];
      const record=build(files[0],validTitle118(group.nativeTitle122)?group.nativeTitle122:group.name,group.uri,group.nativeEngine121||'', ['Validador original do Forja']);
      record.version=group.nativeVersion122||'';
      record.metadataOrigin=validTitle118(group.nativeTitle122)?'Metadados internos':'Nome do arquivo/pasta (alternativo)';
      return [record];
    }
    if(pc.includes(sys.id)){
      if(!group.dir && ['vn','rpgm'].includes(sys.id))return [];
      if(!pcEvidence53(files,sys.id))return [];
      if(sys.id==='vn'){
        const entry=vnIndex53(files);if(!entry)return [];
        return [build(entry,group.name,group.uri,'Ren’Py (automático)',['Arquivos-base Ren’Py; validação do conteúdo ao abrir'])];
      }
      const info=identify10(files.map(f=>({name:f.name,webkitRelativePath:f.path,size:Number(f.size)||0})),false);
      if(info.system!==sys.id)return [];
      const entry=files.find(f=>f.path===info.entry)||files.find(f=>/index\.html$|game\.exe$|rpg_rt\.exe$/i.test(f.path))||files[0];
      return [build(entry,group.dir?group.name:entry.name.replace(/\.[^.]+$/,''),group.uri,info.engine,info.evidence)];
    }
    if(group.incomplete106&&['nes','snes','n64','gb','gbc','gba','ps1',...(typeof classic158==='undefined'?[]:classic158),'psp'].includes(sys.id)&&!(group.nativeValidated121&&group.headerVerified113))return [];
    let matches=files.filter(f=>sys.ext.includes(ext(f))&&!['zip','rar','7z','tar','gz','xapk','apks'].includes(ext(f)));
    // A CUE/GDI descriptor takes precedence over its disc tracks.
    if(['ps1','cd','pcecd','x68'].includes(sys.id)&&matches.some(f=>ext(f)==='m3u'))matches=matches.filter(f=>ext(f)==='m3u');
    if(matches.some(f=>['cue','gdi'].includes(ext(f))))matches=matches.filter(f=>['cue','gdi'].includes(ext(f)));
    if(['nes','snes','n64','gb','gbc','gba','ps1',...(typeof classic158==='undefined'?[]:classic158),'psp'].includes(sys.id))return matches.filter(f=>f.uri).map(f=>({
      ...build(f,validTitle118(group.nativeTitle122)?group.nativeTitle122:f.name.replace(/\.[^.]+$/,''),f.uri,sys.id==='psp'?'PPSSPP':sys.id==='nes'?'FCEUmm':sys.id==='snes'?'Snes9x':sys.id==='n64'?'Mupen64Plus-Next':sys.id==='ps1'?'PCSX-ReARMed':sys.id==='gba'?'beetle-gba':sys.cores?.[0]&&sys.id!=='gb'&&sys.id!=='gbc'?sys.cores[0]:'gambatte'),version:group.nativeVersion122||'',metadataOrigin:group.catalog108?'Catálogo ROM':validTitle118(group.nativeTitle122)?'Metadados internos':'Nome do arquivo (alternativo)'}));
    if(group.dir&&matches.length===1)return [build(matches[0],group.name,group.uri)];
    return matches.map(f=>build(f,f.name.replace(/\.[^.]+$/,''),f.uri));
  }
  window.ForjaScanFinalChunk108=function(request,groups){
    if(request!==scanRequest53||!Array.isArray(groups))return;
    if(scanChunkRequest108!==request){scanChunkRequest108=request;scanChunks108=[];}
    scanChunks108.push(...groups);
    armScan107(request);
  };
  window.ForjaNativeScanResult=function(request,data){
    if(request!==scanRequest53)return;
    clearScanTimer107();
    data=data||{error:'Resposta indisponível.'};
    if(scanChunkRequest108===request){
      data={...data,groups:scanChunks108.concat(data.groups||[])};
      scanChunkRequest108='';scanChunks108=[];
    }
    if(scanMode121==='library109'){libraryMetadata109(data);return;}
    // A minimized scan must not replace a different dialog or interrupt a game.
    // Keep its result available from Arquivos until the user opens it.
    if(backgroundScan108()&&(scanMinimized108||document.hidden||modal&&!modal.scan106)){
      scanPending108={request,data,mode:scanMode121,added:scanAdded108};
      scanRequest53='';scanMode121='';scanMinimized108=false;
      scanDone108=scanTotal108=scanAdded108=0;
      refreshScanBadge108();
      if(!data.error&&!data.cancelled&&!layoutTx14){
        const verified=(data.groups||[]).filter(g=>g?.nativeValidated121&&!g.incomplete106&&/^[a-f0-9]{64}$/.test(g.sha106||'')).flatMap(scanCandidate53);
        const plan=planNativeLibrary54(games,verified,true);
        // A moved game needs full preference reconciliation. Defer that to review.
        const changed=plan.updates.filter(u=>!u.patch.id&&u.record.id!==editGame10);
        for(const u of changed)Object.assign(u.record,u.patch);
        if(changed.length)save();
        const identities=new Map(verified.map(g=>[g.id,g.sha106]));
        for(const g of games)if(g.sha106&&identities.get(g.id)===g.sha106&&!ready106.has(g.id))sync106(g,false);
      }
      // Results are retained for review, not an active storage operation.
      return;
    }
    const addedDuringScan108=scanAdded108;
    scanMinimized108=false;scanPending108=null;scanDone108=scanTotal108=scanAdded108=0;
    scanRequest53='';
    const mode=scanMode121;scanMode121='';
    if(mode==='single109'){
      const target=refreshing109;refreshing109=null;
      if(modal?.scan106)modal=null;
      const found=(data.groups||[]).flatMap(scanCandidate53);
      const fresh=found.length===1?found[0]:null;
      const samePersistent=!!(target.persistentId106&&fresh?.persistentId106===target.persistentId106);
      if(!games.includes(target)||!fresh||!fresh.sha106||!samePersistent&&(fresh.id!==target.id||target.sha106&&fresh.sha106!==target.sha106)){
        render();toast(data.error||'Arquivo diferente ou indisponível. Dados anteriores preservados.');return;
      }
      const update=planNativeLibrary54([target],[fresh],false).updates[0];
      if(update){
        if(update.patch.id&&!alias106(target,update.patch.id,update.patch)){render();toast('Conflito de dados preservado; identidade não alterada.');return}
        Object.assign(target,update.patch);save();sync106(target,false)
      }
      nativeOriginal38.delete(originalKey38(target));
      render();toast(update?'Metadados atualizados.':'Metadados já conferidos.');return;
    }
    const automatic=autoTarget57;autoTarget57='';
    if(automatic){
      // No dialogs, extraction, or changes to an existing title during automatic discovery.
      if(data.error||data.cancelled)return;
      if(document.hidden||modal||!autoPage57()){autoGlobal57=0;autoLast57.clear();return}
      const candidates=[];
      for(const group of data.groups||[]){
        if(!group.nativeValidated121||group.archive)continue;
        if(automatic!=='all'&&group.system!==automatic)continue;
        if(autoConsoles111.includes(group.system)){
          if(!group.sha106&&!group.headerVerified113)continue;
        }else if(!['vn','rpgm'].includes(group.system)||group.incomplete106)continue;
        candidates.push(...scanCandidate53(group));
      }
      const {added}=planNativeLibrary54(games,candidates,true);
      const visible=added.filter(g=>!prefs['skipAuto.'+g.id]);
      if(visible.length){
        games.push(...visible);save();
        for(const g of visible)if(g.sha106)sync106(g,false);
        render();toast(visible.length+' jogo(s) adicionado(s) da pasta Forja.');
      }
      return;
    }
    if(data.cancelled){libraryScanAfter109=false;modal=null;render();return;}
    if(modal?.scan106)modal=null;
    const retrying=scanOnly87;scanOnly87=null;
    if(data.error){libraryScanAfter109=false;modal=null;render();toast(data.error);return}
    scanPartial53=!!data.partial||(!!retrying&&scanPartial53);
    if(!retrying){scanGroups87=[];scanRetry87=[]}
    else scanRetry87=scanRetry87.filter(r=>r.uri!==retrying.uri||r.system!==retrying.system);
    const groupKey108=g=>JSON.stringify([g.system,g.uri]);
    const groupMap108=new Map(scanGroups87.map(g=>[groupKey108(g),g]));
    for(const group of data.groups||[]){
      const key=groupKey108(group),previous=groupMap108.get(key);
      if(previous?.sha106&&!group.sha106)continue;
      groupMap108.set(key,group);
    }
    scanGroups87=[...groupMap108.values()];
    for(const r of data.retry87||[])if(!scanRetry87.some(old=>old.uri===r.uri&&old.system===r.system))scanRetry87.push(r);
    const candidates=[];let zipUnrecognized=0;
    for(const group of scanGroups87){
      const found=scanCandidate53(group);
      if(group.archive&&!found.length)zipUnrecognized++;
      for(const g of found)candidates.push(g);
    }
    const existing108=new Map(games.map(g=>[g.id,g]));
    const conflicts=candidates.filter(g=>g.sha106&&existing108.get(g.id)?.sha106&&existing108.get(g.id).sha106!==g.sha106);
    if(conflicts.length)setTimeout(()=>toast('Conteúdo alterado. Mantenha versões diferentes em pastas separadas. Os dados anteriores foram preservados.'),900);
    const plan=planNativeLibrary54(games,candidates,scanPartial53);
    const updating108=new Set(plan.updates.map(x=>x.record.id));
    // Avoid requeueing unchanged, already synchronized games after every scan.
    for(const g of candidates)if(g.sha106&&existing108.get(g.id)?.sha106===g.sha106&&!updating108.has(g.id)&&!ready106.has(g.id))sync106(g,false);
    scanCandidates53=plan.added;scanUpdates54=plan.updates;
    const n=scanCandidates53.length,u=scanUpdates54.length;
    if(mode==='manual'||mode==='general'||mode==='forja'&&!scanCandidates53.some(g=>g.archiveMember60)&&!scanRetry87.length){
      if(n||u){act('nativeScanImport53');if(scanPartial53)toast('Busca parcial. Alguns locais não puderam ser lidos.');}
      else{modal=null;render();toast(addedDuringScan108?addedDuringScan108+' jogo(s) adicionado(s) durante a busca'+(scanPartial53?' parcial.':'.'):scanPartial53?'Nenhum jogo novo nesta busca parcial.':'Nenhum jogo novo encontrado.');}
      const notices=[];
      const incomplete=scanGroups87.filter(g=>g.incomplete106&&g.headerVerified113).length;
      if(incomplete)notices.push(incomplete+' ROM(s) com identificação pendente. O conteúdo será conferido ao abrir.');
      if(scanGroups87.some(g=>g.bindingUnavailable121))notices.push('Jogos encontrados, mas alguns vínculos de saves estão indisponíveis. Confira a pasta .Forja e escaneie novamente.');
      if(data.otherArchives)notices.push(data.otherArchives+' compactado(s) sem leitura. Extraia os jogos ou autorize a pasta do Forja e coloque ZIP, 7z ou RAR na pasta do console.');
      if(data.invalidRoms)notices.push(data.invalidRoms+' ROM(s) com cabeçalho ou tamanho inválido.');
      if(notices.length)setTimeout(()=>toast(notices.join(' ')),1200);
      if(libraryScanAfter109){libraryScanAfter109=false;setTimeout(()=>startLibrary109(),300);}
      return;
    }
    dlg10('Jogos encontrados',note10(n+' novo(s) jogo(s) reconhecido(s) · '+u+' registro(s) para atualizar. Os arquivos originais permanecem no local.')+(scanPartial53?note10('A busca atingiu um limite de segurança. Apenas dados verificados serão atualizados. Escaneie por console.'):'' )+((data.zipInspected||data.zipSkipped||data.otherArchives)?note10((data.zipInspected||0)+' compactado(s) inspecionado(s); '+zipUnrecognized+' sem jogo único reconhecido; '+(data.zipSkipped||0)+' não inspecionado(s) por erro ou limite; '+(data.otherArchives||0)+' pacote(s) de outro formato. Nenhum pacote foi extraído.'):'' )+scanCandidates53.slice(0,100).map(g=>note10(g.name+' · '+(systems.find(s=>s.id===g.system)?.name||g.system)+(g.archiveMember60?' · Compactado (referência)':''))).join('')+(n>100?note10('Mais '+(n-100)+' jogos reconhecidos.'):'')+(u?note10('Nomes personalizados, favoritos, histórico, capas e configurações serão preservados.'):'')+(scanRetry87.length?note10('Compactados não inspecionados: tente novamente com senha se necessário (confira a senha, os volumes e a variante do formato).')+scanRetry87.map((r,i)=>item(r.name,'lock','','nativeScanPassword87:'+i)).join(''):'') , (libraryScanAfter109?'<button data-act="libraryScanContinue109">Conferir cadastrados</button>':'<button data-act="dismiss">Fechar</button>')+((n||u)?'<button data-act="nativeScanImport53">'+(u?'Sincronizar':'Adicionar '+n)+'</button>'+(scanCandidates53.some(extractable82)?'<button data-act="nativeScanExtract82">Adicionar e extrair compactados</button>':''):''));
  };
  let refreshing109=null;
  function startNativeScan53(mode='forja',refreshLibrary=false){
    // A user request takes priority. Ignore a late result from the automatic check.
    if(autoTarget57)stopScan107();
    if(scanPending108&&!scanRequest53){
      openScan108();
      // A completed, minimized search may have been waiting for reconciliation.
      // A new explicit scan must still read the device again.
      if(modal||scanRequest53)return;
    }
    if(window.ForjaFolders.pcSaveImportBusy109?.()||scanRequest53||extractRequest61||copyRequest62||storageRequest89||generalBusy78||generalRequest67){toast('Aguarde a operação atual.');return}
    const aliases={'Sony':'Sony','Celular antigo':'Celular'};
    const config=systems.map(s=>({id:s.id,brand:aliases[s.brand]||s.brand,folder:s.id==='html5'?'HTML5 - JavaScript':safeName21(s.name),ext:s.ext}));
    if(!config.length)return;
    libraryScanAfter109=refreshLibrary;
    scanCandidates53=[];scanUpdates54=[];scanGroups87=[];scanRetry87=[];scanOnly87=null;
    autoTarget57='';scanRequest53=String(++nativeSerial51);
    scanMode121=mode;scanMinimized108=false;scanPending108=null;scanDone108=scanTotal108=scanAdded108=0;scanChunkRequest108='';scanChunks108=[];modal=null;render();
    try{
      armScan107(scanRequest53);
      if(mode==='single109'){
        refreshing109=selected;
        progress106('Atualizando metadados');
        (window.ForjaFolders.refreshGamePersistent117?window.ForjaFolders.refreshGamePersistent117(refreshing109.system,refreshing109.sourceUri53,scanRequest53,ensurePersistent106(refreshing109)):window.ForjaFolders.refreshGame109(refreshing109.system,refreshing109.sourceUri53,scanRequest53));
      }else if(mode==='manual'){progress106('Escolher jogo');window.ForjaFolders.chooseGame121(JSON.stringify(config),scanRequest53,page==='category'?category||'':'');}
      else if(mode==='general'){progress106('Escaneando armazenamento…');window.ForjaFolders.scanGeneral121(JSON.stringify(config),scanRequest53);}
      else{progress106('Escaneando pasta Forja…');window.ForjaFolders.scanGames(JSON.stringify(config),scanRequest53);}
    }catch(e){stopScan107('Não foi possível escanear.')}
  }
  // BEGIN explicit library refresh 109
  let libraryRefresh109=null,externalBackupRequest109="";
  const libraryDirtyCovers109=new Set();
  const librarySupported109=g=>g&&!g.demo&&g.sourceUri53&&['j2me','vn','rpgm','nes','snes','n64','gb','gbc','gba','ps1',...(typeof classic158==='undefined'?[]:classic158),'psp'].includes(g.system);
  // BEGIN external backup visibility
  function normalizeBackup109(data,sha){
    if(!data||!['empty','indexed','verified','unavailable'].includes(data.status))return null;
    const count=k=>Number.isSafeInteger(data[k])&&data[k]>=0?data[k]:0;
    const path=typeof data.path==='string'&&data.path.length<=8192?data.path:'';
    const location=typeof data.location==='string'&&data.location.length<=8192?data.location:'';
    const quick=Array.isArray(data.quick)?data.quick.filter(q=>q&&/^RenPy[78]$/.test(q.engine)&&/^(?:[a-f0-9]{64}\.data|RenPy[78] - Slot rápido \[[a-f0-9]{16}\]\.(?:save|data))$/.test(q.file)).slice(0,8).map(q=>({engine:q.engine,file:q.file})):[];
    return {sha,status:data.status,path,...(data.direct159===true?{direct159:true,partial:data.partial===true}:{}),...(location?{location}:{}),checked:Number.isSafeInteger(data.checked)?data.checked:0,saves:count('saves'),slots:count('slots'),translations:count('translations'),configs:count('configs'),controlGroups:count('controlGroups'),conflicts:count('conflicts'),quick};
  }
  function backupLines109(g){
    const b=g?.backup109;
    if(!b||b.sha!==(g.sha106||''))return [];
    if(b.direct159){
      const info=[b.partial?'Leitura parcial dos dados do jogo':'Dados ativos na .Forja'];
      if(b.location||b.path)info.push('Pasta: '+(b.location||b.path));
      info.push('Arquivos de save encontrados: '+b.saves+' · Slots: '+b.slots);
      if(b.checked)info.push('Conferência: '+new Date(b.checked).toLocaleString('pt-BR'));
      return info;
    }
    if(b.status==='unavailable')return ['Cópia externa não confirmada. Não limpe os dados do aplicativo antes de confirmar.'];
    const lines=[b.status==='verified'?'Cópia externa conferida':b.status==='indexed'?'Índice externo localizado (integridade completa não conferida)':'Ainda não há cópia externa registrada'];
    if(b.location||b.path)lines.push('Pasta: '+(b.location||b.path));
    if(b.status!=='empty'){
      lines.push('Arquivos copiados: Saves '+b.saves+' · Slots '+b.slots+' · Traduções '+b.translations+' · Confs '+b.configs+' · Grupos de controles '+b.controlGroups);
      if(b.conflicts)lines.push('Conflitos de restauração pendentes: '+b.conflicts);
      for(const item of b.quick||[])lines.push('Slot rápido '+item.engine+': Slots/'+item.file);
    }
    if(b.checked)lines.push('Conferência: '+new Date(b.checked).toLocaleString('pt-BR'));
    return lines;
  }
  // END external backup visibility
  window.ForjaExternalBackup109=(id,sha,data)=>{
    const g=games.find(x=>x.id===id&&(x.sha106||'')===sha);
    const backup=normalizeBackup109(data,sha);
    if(!g||!backup)return;
    g.backup109=backup;previousSave59();
    if(!backup.direct159&&!data.live&&backup.status==='verified'&&(backup.slots||backup.saves))toast('Cópia externa de saves confirmada.');
  };
  window.ForjaBackupConfirmed109=(request,id,sha,data)=>{
    if(request!==externalBackupRequest109)return;
    externalBackupRequest109='';
    const g=games.find(x=>x.id===id&&(x.sha106||'')===sha),backup=normalizeBackup109(data,sha);
    if(!g||!backup){toast('Não foi possível conferir os dados na .Forja.');return;}
    g.backup109=backup;previousSave59();
    dlg10(backup.direct159?'Dados do jogo':'Cópia externa',backupLines109(g).map(note10).join(''),'<button data-act="dismiss">Fechar</button>');
  };
  window.libraryDataSummary109=g=>{
    const backup=backupLines109(g).map(note10).join('');
    const data=g?.libraryData109;
    if(!data||data.sha!==g.sha106)return backup;
    const origin=({verified:'Identidade conferida',changed:'Conteúdo diferente do registro; dados anteriores preservados',archive:'Compactado registrado; use o escaneamento para conferir o pacote',unknown:'Origem não confirmada; confira a pasta e as permissões'})[data.origin];
    const status=origin?note10('Origem: '+origin):'';
    if(data.error)return backup+status+note10('Dados externos não puderam ser conferidos.');
    return backup+status+note10('Arquivos de save para conferir: '+data.candidates+' · Capas na pasta: '+data.coverFiles)+
      (Number.isSafeInteger(data.activeSaves)&&Number.isSafeInteger(data.activeSlots)?note10('Dados ativos localizados: '+data.activeSaves+' arquivo(s) de save · '+data.activeSlots+' arquivo(s) de slot/continuidade'):'')+
      (Number.isSafeInteger(data.checked)?note10('Última conferência: '+new Date(data.checked).toLocaleString('pt-BR')):'')+
      (data.foreign||data.invalid?note10(data.foreign+' de outra ROM · '+data.invalid+' cabeçalho(s) inválido(s).'):'')+
      (data.partial?note10('Leitura parcial. Confira as permissões.'):'')+
      (data.candidates?note10(['nes','snes','n64','gb','gbc','gba','ps1',...(typeof classic158==='undefined'?[]:classic158)].includes(g.system)?'Abra Salvar & Carregar → Importar para validar e escolher um estado.':g.archiveMember60?'Cadastre uma pasta descompactada para importar saves nativos.':/2000|2003/.test(g.engine||'')?'Este motor ainda não está integrado.':'Use Importar saves em Gerenciamento para selecionar um arquivo confiável e um slot vazio.'):'');
  };
  function paintLibrary109(phase){
    const b=libraryRefresh109,label=document.getElementById('scanPhase107'),bar=document.getElementById('scanBar108');
    if(!b)return;
    refreshScanBadge108();
    if(label)label.textContent=b.done+' / '+b.list.length+(b.target?' · '+b.target.name:'')+(phase?' · '+phase:'');
    if(bar){bar.max=Math.max(1,b.list.length);bar.value=b.done;}
  }
  function libraryDialog151(){
    const b=libraryRefresh109;
    if(!b)return;
    dlg10('Atualizando biblioteca','<div class="notice" id="scanPhase107"></div><progress id="scanBar108" aria-label="Jogos conferidos" style="width:100%;accent-color:var(--accent)"></progress>','<button data-act="scanMinimize108">Minimizar</button><button data-act="stop106">Cancelar</button>');
    if(modal)modal.scan106=true;
    paintLibrary109(b.stage==='data'?'Conferindo capas e saves…':'Conferindo origem…');
  }
  function showLibraryReport151(report){
    dlg10('Biblioteca atualizada',report,'<button data-act="dismiss">Fechar</button>');
  }
  function startLibrary109(){
    if(autoTarget57)stopScan107();
    if(scanRequest53||scanPending108||backupBusy78()||batch109||gameSession24()){toast('Conclua a operação atual.');return;}
    const list=games.filter(librarySupported109);
    if(!list.length){toast('Nenhum jogo cadastrado para atualizar.');return;}
    libraryRefresh109={list,done:0,updated:0,inspected:0,unverified:0,errors:0,partial:0,saves:0,activeSaves:0,activeSlots:0,foreign:0,invalid:0,covers:0,target:null,stage:''};
    scanMode121='library109';scanRequest53=String(++nativeSerial51);
    scanMinimized108=false;modal=null;render();libraryDialog151();
    // Ignore a thumbnail requested before this refresh; re-read visible originals on completion.
    pendingCover=null;nativeOriginal38.clear();
    libraryNext109();
  }
  let duplicateConflicts109=[];
  window.ForjaDuplicateConflicts109=()=>duplicateConflicts109.map(c=>({ids:[...c.ids],reason:c.reason}));
  function finishLibrary109(){
    const b=libraryRefresh109;if(!b)return;
    clearScanTimer107();libraryRefresh109=null;scanRequest53='';scanMode121='';
    if(b.done||b.updated)previousSave59();
    if(modal?.scan106)modal=null;
    const merged=reconcileLibrary109();
    const summary=b.done+' jogo(s) · '+b.updated+' metadados atualizados · '+b.inspected+' pastas de dados conferidas'+(merged?' · '+merged+' duplicata(s) reconciliada(s)':'')+(duplicateConflicts109.length?' · '+duplicateConflicts109.length+' conflito(s) preservado(s)':'');
    const report=note10(summary)+note10(b.covers+' arquivo(s) de capa · '+b.saves+' arquivo(s) de save para conferir')+
      note10('Dados ativos localizados: '+b.activeSaves+' arquivo(s) de save · '+b.activeSlots+' arquivo(s) de slot/continuidade')+
      (b.unverified||b.errors||b.partial?note10('Origem não confirmada ou compactada: '+b.unverified+' · Dados indisponíveis: '+b.errors+' · Leitura parcial: '+b.partial):'')+
      (b.foreign||b.invalid?note10('Estados de outra ROM: '+b.foreign+' · Cabeçalhos inválidos: '+b.invalid):'')+
      note10('Nenhum save foi carregado ou substituído.');
    if(scanMinimized108||document.hidden||modal){
      scanPending108={report};refreshScanBadge108();
      if(!document.hidden&&!modal&&!gameSession24()){render();toast(summary);}
    }else showLibraryReport151(report);
    scanMinimized108=false;
    scheduleSync108();
  }
  function reconcileLibrary109(){
    const previousSelected=selected;
    let plan;
    try{
      plan=planDuplicateReconciliation109({games,prefs,slots,mappings,layouts,enabled,v4:V4,v10:P10,v11:F11},{
        coverRecords38,coverFolderHandles38,external106:Object.fromEntries(external106),nativeOriginal38:Object.fromEntries(nativeOriginal38)
      });
    }catch(error){
      duplicateConflicts109=[{ids:[],reason:'Reconciliação não aplicada: '+(error.message||error)}];return 0;
    }
    duplicateConflicts109=plan.conflicts||[];
    if(!plan.merged)return 0;
    const data={games:plan.data.games,prefs:plan.data.prefs,slots:plan.data.slots,mappings:plan.data.mappings,layouts:plan.data.layouts,enabled:plan.data.enabled,v4:plan.data.v4,v10:plan.data.v10,v11:plan.data.v11};
    let encoded;
    try{encoded=JSON.stringify(data)}catch(error){
      duplicateConflicts109.push({ids:plan.remaps.flatMap(r=>[r.from,r.to]),reason:'Dados serializáveis preservados; reconciliação não aplicada'});return 0;
    }
    let previous;
    try{
      previous=localStorage.getItem(libraryKey);
      localStorage.setItem(libraryKey,encoded);
      if(localStorage.getItem(libraryKey)!==encoded)throw Error('Biblioteca não confirmada');
    }catch(error){
      try{if(previous===null||previous===undefined)localStorage.removeItem(libraryKey);else localStorage.setItem(libraryKey,previous)}catch(_){}
      duplicateConflicts109.push({ids:plan.remaps.flatMap(r=>[r.from,r.to]),reason:'Falha de persistência; registros preservados'});return 0;
    }
    savedSections=sectionSnapshot(data);
    games=plan.data.games;prefs=plan.data.prefs;slots=plan.data.slots;mappings=plan.data.mappings;layouts=plan.data.layouts;enabled=plan.data.enabled;
    identityReplace109(V4,plan.data.v4||{});identityReplace109(P10,plan.data.v10||{});identityReplace109(F11,plan.data.v11||{});
    coverRecords38=plan.coverRecords38||{};coverFolderHandles38=plan.coverFolderHandles38||{};
    external106.clear();for(const [key,value] of Object.entries(plan.external106||{}))external106.set(key,value);
    nativeOriginal38.clear();for(const [key,value] of Object.entries(plan.nativeOriginal38||{}))nativeOriginal38.set(key,value);
    const selectedRemap=previousSelected&&plan.remaps.find(r=>r.from===previousSelected.id||r.to===previousSelected.id);
    for(const r of plan.remaps){
      if(ready106.has(r.from)){ready106.delete(r.from);ready106.add(r.to)}
      if(libraryDirtyCovers109.has(r.from)){libraryDirtyCovers109.delete(r.from);libraryDirtyCovers109.add(r.to)}
      if(syncQueue108.has(r.from)){const value=syncQueue108.get(r.from);syncQueue108.delete(r.from);if(!syncQueue108.has(r.to))syncQueue108.set(r.to,value)}
      for(const map of [localPending59,localLast59])if(map.has(r.from)){const value=map.get(r.from);map.delete(r.from);if(!map.has(r.to))map.set(r.to,value)}
      if(editGame10===r.from)editGame10=r.to;
    }
    if(selectedRemap)selected=games.find(g=>g.id===selectedRemap.to)||null;
    refreshCoverUrls38();
    coverDB38('covers38',true,coverRecords38).catch(()=>toast('Cópia de capa pendente; alias preservado.'));
    coverDB38('coverFolders38',true,coverFolderHandles38).catch(()=>{});
    return plan.merged;
  }
  function libraryNext109(){
    const b=libraryRefresh109;if(!b)return;
    if(b.done>=b.list.length){finishLibrary109();return;}
    b.target=b.list[b.done];b.stage='metadata';b.origin='unknown';scanRequest53=String(++nativeSerial51);
    paintLibrary109('Conferindo origem…');armScan107(scanRequest53);
    if(!games.includes(b.target)||b.target.archiveMember60||b.target.originalRemoved83){
      if(b.target.archiveMember60)b.origin='archive';b.unverified++;libraryInspect109();return;
    }
    try{(window.ForjaFolders.refreshGamePersistent117?window.ForjaFolders.refreshGamePersistent117(b.target.system,b.target.sourceUri53,scanRequest53,ensurePersistent106(b.target)):window.ForjaFolders.refreshGame109(b.target.system,b.target.sourceUri53,scanRequest53))}
    catch(e){b.unverified++;libraryInspect109()}
  }
  function libraryMetadata109(data){
    const b=libraryRefresh109;if(!b||b.stage!=='metadata')return;
    const g=b.target,found=(data.groups||[]).flatMap(scanCandidate53);
    const fresh=found.length===1?found[0]:null;
    const samePersistent=!!(g.persistentId106&&fresh?.persistentId106===g.persistentId106);
    if(data.error||!games.includes(g)||!fresh||!fresh.sha106||!samePersistent&&(fresh.id!==g.id||g.sha106&&fresh.sha106!==g.sha106)){
      if(fresh?.id===g.id&&fresh.sha106&&g.sha106&&fresh.sha106!==g.sha106)b.origin='changed';
      b.unverified++;
    }else{
      b.origin='verified';
      const update=planNativeLibrary54([g],[fresh],false).updates[0];
      if(update){
        if(update.patch.id&&!alias106(g,update.patch.id,update.patch)){b.unverified++;toast('Conflito de dados preservado; identidade não alterada.');libraryInspect109();return}
        Object.assign(g,update.patch);b.updated++;
      }
    }
    libraryInspect109();
  }
  function libraryInspect109(){
    const b=libraryRefresh109;if(!b)return;
    const g=b.target;b.stage='data';scanRequest53=String(++nativeSerial51);
    paintLibrary109('Conferindo capas e saves…');armScan107(scanRequest53);
    if(!games.includes(g)||!g.sha106){window.ForjaLibraryData109(scanRequest53,{error:true});return;}
    // Do not decode thousands of thumbnails simultaneously on a small device.
    const include=Object.keys(external106.get(g.id)||{}).length>0||g===selected;
    try{window.ForjaFolders.inspectLibraryData109(JSON.stringify(payload106(g)),include,scanRequest53)}
    catch(e){window.ForjaLibraryData109(scanRequest53,{error:true})}
  }
  window.ForjaLibraryData109=(request,data)=>{
    const b=libraryRefresh109;
    if(!b||b.stage!=='data'||request!==scanRequest53)return;
    clearScanTimer107();
    const g=b.target;
    if(!games.includes(g)||!data||data.error){b.errors++;if(games.includes(g))g.libraryData109={sha:g.sha106,error:true,origin:b.origin,checked:Date.now()};}
    else{
      const count=k=>Number.isSafeInteger(data[k])&&data[k]>=0?data[k]:0;
      const info={sha:g.sha106,origin:b.origin,checked:Date.now(),candidates:count('candidates'),foreign:count('foreign'),invalid:count('invalid'),coverFiles:count('coverFiles'),activeSaves:count('activeSaves'),activeSlots:count('activeSlots'),partial:!!data.partial};
      g.libraryData109=info;const backup=normalizeBackup109(data.backup,g.sha106||'');if(backup)g.backup109=backup;b.inspected++;b.saves+=info.candidates;b.activeSaves+=info.activeSaves;b.activeSlots+=info.activeSlots;b.foreign+=info.foreign;b.invalid+=info.invalid;b.covers+=info.coverFiles;if(info.partial)b.partial++;
      if(data.covers&&typeof data.covers==='object'&&!Array.isArray(data.covers)){
        external106.set(g.id,data.covers);libraryDirtyCovers109.delete(g.id);
      }else if(!info.partial){
        external106.set(g.id,{});if(info.coverFiles)libraryDirtyCovers109.add(g.id);else libraryDirtyCovers109.delete(g.id);
      }
    }
    b.done++;if(b.done%32===0)previousSave59();b.target=null;b.stage='next';
    setTimeout(()=>{if(libraryRefresh109===b)libraryNext109()},0);
  };
  // END explicit library refresh 109
  // BEGIN automatic category discovery
  function autoDue57(last,global,now){
    return (!last||now-last>=300000)&&(!global||now-global>=60000);
  }
  // END automatic category discovery
  // BEGIN global discovery rotation
  function nextDiscovery65(platforms,last,offset,global,now){
    if(!platforms.length||global&&now-global<60000)return null;
    for(let i=0;i<platforms.length;i++){
      const at=(offset+i)%platforms.length,sys=platforms[at],previous=last.get(sys.id);
      if(!previous||now-previous>=300000)return {sys,next:(at+1)%platforms.length};
    }
    return null;
  }
  // END global discovery rotation
  const autoConsoles111=['j2me','nes','snes','n64','gb','gbc','gba','ps1',...(typeof classic158==='undefined'?[]:classic158),...(window.ForjaFolders?.pspAvailable146?.()?['psp']:[])];
  function autoPage57(){
    return ['home','library'].includes(page)||page==='category'&&(['vn','rpgm'].includes(category)||autoConsoles111.includes(category));
  }
  function autoCategory57(){
    if(rootMigrationBusy109)return;
    autoTimer57=null;
    if(prefs['automaticDiscovery57']!==true||!autoPage57()||modal||document.hidden||scanRequest53||scanPending108||sourceRequest56||nativeWriting52||nativeDataRequest55||extractRequest61||copyRequest62||recoverRequest65||storageRequest89||generalBusy78||generalRequest67)return;
    const now=Date.now();
    const consoleId=page==='category'?category:'';
    const targets=systems.filter(s=>(consoleId?s.id===consoleId:['vn','rpgm',...autoConsoles111].includes(s.id))&&autoDue57(autoLast57.get(s.id),consoleId?0:autoGlobal57,now));
    if(!targets.length)return;
    const config=targets.map(s=>({id:s.id,brand:s.brand,folder:safeName21(s.name),ext:s.ext,automatic:true}));
    for(const s of targets)autoLast57.set(s.id,now);
    if(!consoleId)autoGlobal57=now;
    autoTarget57=consoleId||'all';
    scanRequest53=String(++nativeSerial51);
    try{armScan107(scanRequest53);window.ForjaFolders.scanGames(JSON.stringify(config),scanRequest53)}catch(e){stopScan107()}
  }
  function scheduleAuto57(){
    if(rootMigrationBusy109)return;
    if(prefs['automaticDiscovery57']!==true||autoTimer57!==null||document.hidden||modal||!autoPage57())return;
    autoTimer57=setTimeout(autoCategory57,1800);
  }
  // Load visible thumbnails one at a time. Custom covers in IndexedDB always win.
  // BEGIN art109
  const indexes109=new Map();
  function artKey109(name){
    return name.normalize('NFD').replace(/[\u0300-\u036f]/g,'').toLowerCase()
      .replace(/\s*[\[(].*$/,'').replace(/^the\s+|,\s*the(?=\s*-|$)/g,'').replace(/[^a-z0-9]/g,'');
  }
  function index109(text){
    const byName=new Map();
    text.trimEnd().split('\n').forEach((name,index)=>{
      const key=artKey109(name);
      if(!byName.has(key))byName.set(key,[]);
      byName.get(key).push({name,index});
    });
    return byName;
  }
  function match109(g,map){
    const original=String(g.archiveMember60||g.filename||'').split(/[\\/]/).pop().replace(/\.[^.]+$/,'');
    const area=original.match(/\((USA|Japan|Europe|World|Brazil|Germany|France|Spain|Australia|Canada|Italy|Korea)(?:\)|,)/i)?.[1]||
      (g.region106==='PAL'?'Europe':'USA');
    for(const text of [original,g.name||'']){
      let key=artKey109(text);
      if(g.system==='n64')key=({goldeneye:'goldeneye007',zelda2:'legendofzeldamajorasmask',zeldamajorasmask:'legendofzeldamajorasmask',majorasmask:'legendofzeldamajorasmask'})[key]||key;
      if(!key)continue;
      const rows=map.get(key);
      if(!rows)continue;
      const score=n=>n.toLowerCase()===original.toLowerCase()?0:
        n.toLowerCase().includes('('+area.toLowerCase())?1:n.includes('(World')?2:n.includes('(USA')?3:4;
      return rows.reduce((a,b)=>score(b.name)<score(a.name)||score(b.name)===score(a.name)&&b.name.length<a.name.length?b:a).index;
    }
    return -1;
  }
  // END art109
  const console109=g=>g&&!g.demo&&['nes','snes','n64','gb','gbc','gba','ps1',...(typeof classic158==='undefined'?[]:classic158)].includes(g.system);
  let batch109=null;
  function options109(){
    const active=prefs.onlineArt109===true;
    dlg10('Capas dos consoles',note10('NES, SNES, N64, GB, GBC e GBA · Uma imagem com o nome da ROM na mesma pasta tem prioridade sobre a busca online. Capas personalizadas são preservadas.')+
      note10('Online, o GitHub recebe o pedido da imagem pelo título público do catálogo Libretro. Nenhum arquivo do jogo é enviado. Pode consumir dados móveis.')+
      item('Buscar ao exibir','globe',active?'Ativado · toque para desativar':'Desativado · toque para ativar','toggleArt109')+
      item('Atualizar metadados da pasta Forja','folder','Reexaminar jogos e preservar edições manuais','scanForja121')+
      (batch109?item('Cancelar busca','close',batch109.done+' de '+batch109.list.length,'stopArt109'):
        item('Buscar capas ausentes','search','Consultar online uma vez para toda a biblioteca','batchArt109')));
  }
  async function requestArt109(g,node,mode){
    if(rootMigrationBusy109)return;
    const request=String(++nativeSerial51),key=originalKey38(g);
    pendingCover={key,id:g.id,request,node,mode};
    let index=-1;
    try{
      if(!indexes109.has(g.system)){
        const response=await fetch('/covers-'+g.system+'.txt');
        if(!response.ok)throw Error();
        indexes109.set(g.system,index109(await response.text()));
      }
      index=match109(g,indexes109.get(g.system));
    }catch(e){ /* A capa local independe do catálogo. */ }
    if(pendingCover?.request!==request)return;
    try{
      window.ForjaFolders.previewConsole109(g.system,g.archiveMember60?'':g.sourceUri53||'',index,
        mode==='single'||mode==='batch'&&!!batch109||prefs.onlineArt109===true,mode==='single',request);
    }catch(e){window.ForjaCoverPreview(request,'',true)}
  }
  function batchNext109(){
    const b=batch109;
    if(!b||pendingCover||document.hidden)return;
    while(b.done<b.list.length){
      const g=b.list[b.done++];
      if(!games.includes(g)||coverValid(g.cover)||customCover38(g,'capa')||customCover38(g,shape38())||nativeOriginal38.get(originalKey38(g))||external106.get(g.id)?.original)continue;
      requestArt109(g,null,'batch');return;
    }
    batch109=null;
    if(!modal)render();
    toast('Capas encontradas: '+b.ok+' · Sem imagem: '+b.miss+' · Falhas: '+b.failed);
  }
  // Only decoded, disposable previews live here. Never use them as game
  // data, as editable artwork, or to decide whether to sync the vault.
  let previewDb151,previewEpoch151=0;
  const warm151=new Map();
  function previews151(mode,work){
    if(typeof indexedDB==='undefined')return;
    if(!previewDb151)previewDb151=new Promise((resolve,reject)=>{
      const request=indexedDB.open('forja-thumbnails-151',1);
      request.onupgradeneeded=()=>request.result.createObjectStore('images').createIndex('time','time');
      request.onsuccess=()=>resolve(request.result);
      request.onerror=()=>reject(request.error);
    });
    previewDb151.then(db=>work(db.transaction('images',mode).objectStore('images'))).catch(()=>{previewDb151=null});
  }
  function clearPreviews151(){
    previewEpoch151++;warm151.clear();
    previews151('readwrite',store=>store.clear());
  }
  function thumbnail151(url){
    return typeof url==='string'&&url.length<=132000&&/^data:image\/webp;base64,[A-Za-z0-9+/=]+$/.test(url);
  }
  function remember151(key,url){
    warm151.set(key,url);
    if(warm151.size>40)warm151.delete(warm151.keys().next().value);
  }
  function previewVisible151(node,g){
    if(!g.sha106)return;
    const key=originalKey38(g)+'|'+shape38(),epoch=previewEpoch151;
    const current=bestCover38(g);
    if(current){
      if(warm151.get(key)===current||!thumbnail151(current))return;
      remember151(key,current);
      previews151('readwrite',store=>{
        store.put({url:current,time:Date.now()},key);
        const count=store.count();
        count.onsuccess=()=>{
          let excess=count.result-128;
          if(excess<=0)return;
          const oldest=store.index('time').openKeyCursor();
          oldest.onsuccess=()=>{
            const c=oldest.result;
            if(c&&excess>0){store.delete(c.primaryKey);if(--excess)c.continue();}
          };
        };
      });
      return;
    }
    if(external106.has(g.id)||libraryDirtyCovers109.has(g.id))return;
    if(warm151.has(key)){showPreview(node,warm151.get(key));return;}
    previews151('readonly',store=>{
      const request=store.get(key);
      request.onsuccess=()=>{
        const url=request.result?.url;
        if(epoch!==previewEpoch151||!node.isConnected||external106.has(g.id)||bestCover38(g)||
           key!==originalKey38(g)+'|'+shape38()||!thumbnail151(url))return;
        remember151(key,url);showPreview(node,url);
      };
    });
  }
  const visibleCovers=new Map();
  let pendingCover=null;
  function showPreview(node,url){
    const thumb=node?.querySelector('.thumb');
    if(!url||!thumb?.querySelector('.cover-fallback'))return;
    const image=new Image();image.alt='';image.decoding='async';image.draggable=false;
    image.onload=()=>{if(node.isConnected&&thumb.querySelector('.cover-fallback')){if(node.previewGame){image.style.cssText=frame116(node.previewGame);thumb.style.overflow='hidden'}thumb.textContent='';thumb.appendChild(image)}};
    image.src=url;
  }
  function nextCover(){
    if(pendingCover||document.hidden)return;
    if(batch109){batchNext109();return}
    if(modal)return;
    for(const [node,g] of visibleCovers){
      visibleCovers.delete(node);
      if(!node.isConnected)continue;
      if(libraryDirtyCovers109.has(g.id)){sync106(g,true,true);continue;}
      if(coverValid(g.cover)||customCover38(g,'capa')||customCover38(g,shape38()))continue;
      const key=originalKey38(g);
      const restored=originalPreview126(g);
      if(restored||nativeOriginal38.has(key)){showPreview(node,restored);continue}
      const request=String(++nativeSerial51);
      if(!console109(g)&&(!['vn','rpgm'].includes(g.system)||g.archiveMember60&&!g.extractedRoot61))continue;
      if(console109(g)){requestArt109(g,node,'visible');return}
      pendingCover={key,id:g.id,request,node};
      try{
        if(g.archiveMember60)window.ForjaFolders.previewExtracted112(JSON.stringify(payload106(g)),request);
        else window.ForjaFolders.previewLocalCover(g.system,g.sourceUri53,request);
        return;
      }
      catch(e){pendingCover=null}
    }
  }
  window.ForjaCoverPreview=function(request,url,error=false){
    if(!pendingCover||pendingCover.request!==request)return;
    const {id,key,node,mode}=pendingCover;pendingCover=null;
    if(typeof url!=='string'||!/^data:image\/webp;base64,[A-Za-z0-9+/=]+$/.test(url)||url.length>132000)url='';
    const g=games.find(x=>x.id===id&&originalKey38(x)===key);
    if(g){
      if(url||mode!=='single'&&!error)nativeOriginal38.set(key,url);
      if(url&&g.sha106&&!rootMigrationBusy109){
        try{window.ForjaFolders.rememberCover111?.(JSON.stringify(payload106(g)),url)}catch(e){}
      }
      if(mode==='single')toast(url?'Capa encontrada.':error?'Falha ao consultar o catálogo.':'Sem capa correspondente. Confira o título ou escolha uma imagem.');
      if(mode==='batch'&&batch109)batch109[url?'ok':error?'failed':'miss']++;
      if(nativeOriginal38.size>24)nativeOriginal38.delete(nativeOriginal38.keys().next().value);
      showPreview(node,originalPreview126(g));
      if(node?.isConnected)previewVisible151(node,g);
      if(editGame10===id&&document.querySelector('.cover-edit38'))updateCoverEditor38(g);
    }
    nextCover();
  };
  const localObserver=typeof window.ForjaFolders.previewLocalCover==='function'&&typeof IntersectionObserver==='function'?
    new IntersectionObserver(entries=>{
      for(const {target,isIntersecting} of entries){
        if(isIntersecting&&target.isConnected){
          const g=target.previewGame;
          previewVisible151(target,g);
          if(g.sha106&&!external106.has(g.id)&&!g.bindingUnavailable121)sync106(g,false,true);
          visibleCovers.set(target,g);
        }
        else visibleCovers.delete(target);
      }
      nextCover();
    }):null;
  let coverObserverRows116=[];
  function observeCovers(){
    if(!localObserver)return;
    if(modal||document.hidden){coverObserverRows116=[];localObserver.disconnect();visibleCovers.clear();return}
    const rows=[...document.querySelectorAll('.game-open38[data-act^="continue38:"]')];
    const unchanged=rows.length===coverObserverRows116.length&&rows.every((node,index)=>node===coverObserverRows116[index]);
    if(unchanged)return;
    coverObserverRows116=rows;localObserver.disconnect();visibleCovers.clear();
    if(!rows.length)return;
    const byId=new Map(games.map(g=>[g.id,g]));
    for(const node of rows){
      const g=byId.get(node.dataset.act.slice('continue38:'.length));
      if(!g?.sourceUri53)continue;
      const lookup=g.sha106&&!external106.has(g.id)&&librarySupported109(g);
      const local=console109(g)||(['vn','rpgm'].includes(g.system)&&(!g.archiveMember60||g.extractedRoot61));
      if(!lookup&&!libraryDirtyCovers109.has(g.id)&&!thumbnail151(bestCover38(g))&&(!local||coverValid(g.cover)||customCover38(g,'capa')||customCover38(g,shape38())))continue;
      node.previewGame=g;localObserver.observe(node);
    }
  }
  if(localObserver)document.addEventListener('visibilitychange',()=>{if(!document.hidden){nativeOriginal38.clear();observeCovers();batchNext109()}});
  const beforeRenderNative57=render;
  // BEGIN manager116
  function protected116(g){
    return !!(bestCover38(g)||coverSlots38.some(([s])=>exactCover38(g,s)||customCover38(g,s)));
  }
  function folderMatch116(g,map){
    for(const title of [String(g.archiveMember60||g.filename||'').split(/[\\/]/).pop().replace(/\.[^.]+$/,''),g.name]){
      const key=artKey109(title||'');
      if(!key)continue;
      const rows=map.get(key)||[];
      const exact=rows.filter(r=>r.name.toLowerCase()===title.toLowerCase());
      if(exact.length===1)return exact[0].index;
      if(rows.length===1)return rows[0].index;
    }
    return -1;
  }
  // END manager116
  const replies116=new Map();
  window.ForjaImages116=(id,value)=>replies116.get(id)?.(value);
  function call116(start,timeout=25000){
    const id=String(++nativeSerial51);
    return new Promise(resolve=>{
      const finish=value=>{clearTimeout(timer);replies116.delete(id);resolve({id,value})};
      const timer=setTimeout(()=>finish(''),timeout);
      replies116.set(id,finish);
      try{start(id)}catch(e){finish('')}
    });
  }
  async function catalog116(source){
    if(!indexes109.has(source)){
      const r=await fetch('/covers-'+source+'.txt');
      if(!r.ok)throw Error('Catálogo indisponível');
      indexes109.set(source,index109((await r.text()).replace(/\t[^\n]*/g,'')));
    }
    return indexes109.get(source);
  }
  function manage116(target){
    if(document.getElementById('covers116'))return;
    const box=document.createElement('section');
    box.id='covers116';
    box.innerHTML='<style>#covers116{position:fixed;inset:0;z-index:2147483646;background:#121212;color:#eee;display:flex;flex-direction:column;padding:12px;font-size:14px}#covers116 header,#covers116 article{display:flex;align-items:center;gap:10px;border-bottom:1px solid #333;padding:7px 0}#covers116 button{color:#e0c17e;padding:10px;background:#242424;border-radius:7px;margin:2px;min-height:42px}#covers116 button:disabled{opacity:.5}#covers116 input{accent-color:#deb869}#covers116 input:not([type=checkbox]){width:100%;padding:9px;color:white;background:#222}#covers116 article button{flex:1;text-align:left;overflow-wrap:anywhere}#covers116 img{width:54px;height:68px;object-fit:contain}#covers116 small{display:block;color:#bbb;margin:5px 0;overflow-wrap:anywhere}#covers116 .body116{overflow:auto;flex:1;overscroll-behavior:contain}#covers116 label{display:block;padding:6px}</style><header><button id="return116">‹ Voltar</button><strong>Gerenciador de capas</strong></header><div class="body116"></div>';
    document.body.appendChild(box);
    const body=box.lastElementChild,btn=(a,t)=>'<button data-do="'+a+'">'+esc(t)+'</button>';
    let game=target,missing=true,query='',pageNo=0,rows=[],mode='list',generation=0,busy=false,dirty=false,notice='',stop=false;
    let listPage=0,options=[],term='',batch=false;
    function close(){
      if(busy){stop=true;return true}
      if(mode==='options'||mode==='adjust'){options=[];batch=false;mode='list';pageNo=listPage;paint();return true}
      generation++;box.remove();window.closeCovers116=null;
      if(dirty){if(target)updateCoverEditor38(target);else render()}
      return true;
    }
    window.closeCovers116=close;
    box.querySelector('#return116').onclick=close;
    function paint(){
      const seq=++generation;
      let html='<small role="status">'+esc(notice)+'</small>';
      if(mode==='list'){
        html+=btn('folder','Importar pasta')+btn('captures','Usar captura');
        if(!game||console109(game))html+=btn('online',game?'Capas online':'Buscar ausentes online');
        html+='<small>Imagens pelo nome do jogo ou do arquivo. Online via Libretro e, para PS1, xlenore. Só a imagem solicitada é consultada.</small>';
        if(game){
          html+='<h3>'+esc(game.name)+'</h3><small>A escolha individual substitui a capa geral. As proporções específicas têm prioridade.</small>';
          for(const [shape,label] of coverSlots38)if(customCover38(game,shape)||(shape==='capa'&&coverSrc38(game,shape)))html+=btn('adjust-'+shape,'Ajustar · '+label);
          if(!target)html+=btn('all','Voltar à biblioteca');
          body.innerHTML=html;return;
        }
        html+=btn('filter',missing?'Sem capa ✓':'Todos os jogos')+'<input placeholder="Buscar jogo" value="'+esc(query)+'">'+btn('find','Filtrar');
        rows=games.filter(g=>!g.demo&&(!missing||!protected116(g))&&g.name.toLowerCase().includes(query.toLowerCase())).map(g=>({g,url:bestCover38(g)}));
      }else{
        if(batch)html+='<small>Revise antes de aplicar. Capas existentes serão preservadas.</small>'+btn('select','Marcar página')+btn('apply','Aplicar marcadas ('+options.filter(r=>r.checked).length+')');
        else html+='<input placeholder="Título, região ou edição" value="'+esc(term)+'">'+btn('search','Pesquisar')+'<small>Toque na imagem desejada para confirmar a troca.</small>';
        rows=batch?options:options.filter(r=>r.name.toLowerCase().includes(term.toLowerCase())||artKey109(term)&&artKey109(r.name).includes(artKey109(term)));
      }
      const size=12;
      pageNo=Math.min(pageNo,Math.max(0,Math.ceil(rows.length/size)-1));
      const start=pageNo*size,visible=rows.slice(start,start+size);
      html+='<small>'+rows.length+' resultados · Página '+(pageNo+1)+'</small>';
      visible.forEach((r,i)=>{
        html+='<article><img alt="" '+(r.url?'src="'+esc(r.url)+'"':'')+'>'+btn('row-'+(start+i),r.g.name+' · '+r.g.system)+(batch&&mode==='options'?'<input type="checkbox" aria-label="Aplicar" data-i="'+(start+i)+'" '+(r.checked?'checked':'')+'>':'')+'</article>';
        if(r.name)html+='<small>'+esc(r.name)+' · '+esc(r.label)+'</small>';
      });
      body.innerHTML=html+(pageNo?btn('prev','Anterior'):'')+(start+size<rows.length?btn('next','Próxima'):'');
      if(mode==='options')loadPage(visible,seq);
    }
    async function picture(r){
      const {value}=await call116(id=>window.ForjaFolders.image116(id,r.source,r.index));
      if(!value&&r.fallback){
        const alt=r.fallback;r.fallback=null;Object.assign(r,alt);return picture(r);
      }
      return value;
    }
    async function loadPage(visible,seq){
      const imgs=body.querySelectorAll('img');
      for(let i=0;i<visible.length;i++){
        const r=visible[i],url=r.url||await picture(r);
        if(seq!==generation)return;
        if(url){r.url=url;imgs[i].src=url}
        else imgs[i].alt='Falhou';
        imgs[i].parentElement.nextElementSibling.textContent=r.name+' · '+r.label;
      }
    }
    async function find(source){
      const seq=++generation;
      body.innerHTML='Lendo catálogo…';
      options=[];batch=!game;notice='';
      const online=source==='online';
      let local,token;
      if(!online){
        const res=await call116(id=>window.ForjaFolders.listImages116(id,source==='captures'),180000);
        if(generation!==seq)return;
        if(!Array.isArray(res.value)){notice='Seleção cancelada ou pasta indisponível.';paint();return}
        token=res.id;
        local=index109(res.value.map(n=>n.replace(/[\r\n]/g,' ').replace(/\.[^.]+$/,'')).join('\n'));
        if(!res.value.length){notice='Nenhuma imagem encontrada.';paint();return}
        if(res.value.length===4096)notice='Exibindo as primeiras 4096 imagens.';
      }
      const sources=new Map();
      for(const g of game?[game]:games){
        if(g.demo||(!game&&protected116(g))||(online&&!console109(g)))continue;
        let first;
        for(const src of online?(g.system==='ps1'?['ps1','ps1-alt']:[g.system]):[token]){
          if(!sources.has(src))sources.set(src,local||await catalog116(src));
          if(seq!==generation)return;
          const map=sources.get(src),idx=online?match109(g,map):folderMatch116(g,map);
          if(!map.names116){map.names116=[];for(const group of map.values())for(const item of group)map.names116[item.index]=item.name}
          const label=online?(src==='ps1-alt'?'xlenore':'Libretro'):'Local';
          if(game){
            for(const group of map.values())for(const item of group)options.push({...item,g,source:src,label,rank:item.index===idx?0:artKey109(item.name)===artKey109(g.name)?1:2});
          }else if(idx>=0){
            const row={g,source:src,label,index:idx,name:sources.get(src).names116[idx]};
            if(first)first.fallback=row;else{first=row;options.push(row)}
          }
        }
      }
      if(game)options.sort((a,b)=>a.rank-b.rank||a.index-b.index);
      if(!options.length){notice='Nenhuma correspondência. Escolha um jogo em Todos para procurar manualmente.';paint();return}
      mode='options';listPage=pageNo;pageNo=0;term='';paint();
    }
    async function apply(items){
      if(!items.length)return;
      busy=true;stop=false;generation++;
      let saved=0,local=0,skip=0;
      for(const r of items){
        if(stop)break;
        body.textContent='Salvando '+(saved+skip+1)+' de '+items.length+'… Voltar interrompe o lote.';
        try{
          const g=r.g,url=r.url||await picture(r);
          if(!url||!games.includes(g)||batch&&protected116(g))throw Error();
          const bytes=Uint8Array.from(atob(url.split(',')[1]),c=>c.charCodeAt(0));
          const rec=await validateCover38(new File([bytes],'capa.webp',{type:'image/webp'}));
          rec.onlyMissing116=batch;
          const written=await writeCoverFolder38(g,'capa',rec);
          if(!written)throw Error();
          const next={...coverRecords38};
          for(const id of coverIdentities38(g))delete next[coverKey38(id,'capa')];
          await storeCovers38(next);
          external106.set(g.id,{...external106.get(g.id),capa:url});
          r.checked=false;saved++;dirty=true;
        }catch(e){skip++}
      }
      busy=false;notice=saved+' salvas na .Forja · '+skip+' protegidas ou com falha'+(stop?' · Interrompido':'');
      options=[];mode='list';pageNo=listPage;paint();
    }
    function adjust(shape){
      generation++;mode='adjust';listPage=pageNo;
      const key=frameKey116(game,shape),values=prefs[key]||[100,50,50];
      body.innerHTML='<div style="overflow:hidden;width:180px;margin:auto;aspect-ratio:'+(shape==='capa'?shape38():shape).replace('x','/')+'"><img style="width:100%;height:100%" src="'+esc(coverSrc38(game,shape))+'"></div>'+
        ['Zoom','Horizontal','Vertical'].map((t,i)=>'<label>'+t+'<input type="range" min="'+(i?0:100)+'" max="'+(i?100:300)+'" value="'+Number(values[i])+'"></label>').join('')+btn('reset','Restaurar')+btn('save','Salvar ajuste');
      const sliders=[...body.querySelectorAll('input')],read=()=>sliders.map(e=>+e.value);
      const preview=()=>body.querySelector('img').style.cssText='width:100%;height:100%;'+frameStyle116(read());
      sliders.forEach(e=>e.oninput=preview);preview();
      body.querySelector('[data-do=reset]').onclick=()=>{sliders.forEach((e,i)=>e.value=i?50:100);preview()};
      body.querySelector('[data-do=save]').onclick=()=>{prefs[key]=read();save();dirty=true;close()};
    }
    body.onchange=e=>{
      if(e.target.dataset.i!=null){
        rows[+e.target.dataset.i].checked=e.target.checked;
        body.querySelector('[data-do=apply]').textContent='Aplicar marcadas ('+options.filter(r=>r.checked).length+')';
      }
    };
    body.onclick=async e=>{
      const action=e.target.closest('button')?.dataset.do||(e.target.matches('article img')?e.target.parentElement.querySelector('button').dataset.do:'');
      if(!action||busy||action==='reset'||action==='save')return;
      const offset=body.scrollTop;
      if(['folder','captures','online'].includes(action)){
        try{await find(action)}catch(err){notice='Falha ao consultar imagens.';paint()}return;
      }
      if(action.startsWith('adjust-'))return adjust(action.slice(7));
      if(action==='apply')return apply(options.filter(r=>r.checked));
      if(action.startsWith('row-')){
        const r=rows[+action.slice(4)];
        if(mode==='list'){game=r.g;listPage=pageNo;notice=''}
        else if(batch){const input=e.target.closest('article').querySelector('input');input.click();return}
        else if(r.url){
          if(confirm('Usar '+r.name+' como capa geral de '+game.name+'?'))await apply([r]);
          return;
        }else return;
      }
      if(action==='select')rows.slice(pageNo*12,pageNo*12+12).forEach(r=>r.checked=true);
      if(action==='filter'){missing=!missing;pageNo=0}
      if(action==='find'){query=body.querySelector('input').value;pageNo=0}
      if(action==='search'){term=body.querySelector('input').value;pageNo=0}
      if(action==='all'){game=null;pageNo=listPage}
      if(action==='prev'||action==='next'){
        for(const r of rows.slice(pageNo*12,pageNo*12+12))if(r.source)delete r.url;
        pageNo+=action==='prev'?-1:1;
      }
      paint();body.scrollTop=action==='select'?offset:0;
    };
    paint();
  }

  render=function(){beforeRenderNative57();scheduleAuto57();observeCovers()};
  // BEGIN native source check
  function sourceBatch56(records,offset,max=32){
    const eligible=records.filter(g=>!g.demo&&!g.originalRemoved83&&typeof g.entryUri53==='string'&&g.entryUri53.length>0&&g.entryUri53.length<=2048&&typeof g.id==='string'&&g.id.length<=4096);
    if(!eligible.length)return {items:[],next:0};
    const start=offset%eligible.length,end=Math.min(start+max,eligible.length);
    return {items:eligible.slice(start,end).map(g=>({id:g.id,uri:g.entryUri53})),next:end%eligible.length};
  }
  // END native source check
  let sourceOffset56=0,sourceLast56=0,sourceRequest56='',sourcePending56=new Map();
  const sourceStatus56=new Map();
  function refreshSources56(){
    if(rootMigrationBusy109)return;
    if(document.hidden||sourceRequest56||scanRequest53||nativeWriting52||nativeDataRequest55||extractRequest61||copyRequest62||storageRequest89||generalBusy78||generalRequest67||Date.now()-sourceLast56<300000)return;
    const batch=sourceBatch56(games,sourceOffset56);
    if(!batch.items.length){sourceLast56=Date.now();return}
    sourceOffset56=batch.next;sourceLast56=Date.now();
    sourceRequest56=String(++nativeSerial51);
    sourcePending56=new Map(batch.items.map(g=>[g.id,g.uri]));
    try{window.ForjaFolders.checkSources(JSON.stringify(batch.items),sourceRequest56)}catch(e){sourceRequest56='';sourcePending56.clear()}
  }
  window.ForjaNativeSourcesResult=function(request,result){
    if(request!==sourceRequest56)return;
    sourceRequest56='';
    for(const row of result.rows||[]){
      const uri=sourcePending56.get(row.id);
      if(uri&&games.some(g=>g.id===row.id&&g.entryUri53===uri))sourceStatus56.set(row.id,{uri,status:row.status,size:row.size,modified:row.modified,checked:Date.now()});
    }
    sourcePending56.clear();scheduleAuto57();
  };
  window.ForjaNativeResume56=function(){refreshSources56();scheduleAuto57();refresh106()};
  setInterval(()=>{if(!document.hidden&&!modal&&['home','library','category'].includes(page))scheduleAuto57()},60000);
  document.addEventListener('visibilitychange',()=>{if(!document.hidden)window.ForjaNativeResume56()});
  setTimeout(refreshSources56,1500);
  // BEGIN native per-game export
  function nativeGamePayload55(g,sys,conf){
    if(!g||g.demo||!g.id||!sys||sys.id!==g.system)return null;
    return {format:'forja-game-config',version:1,gameId:g.id,system:sys.id,brand:sys.brand==='Celular antigo'?'Celular':sys.brand,console:sys.id==='html5'?'HTML5 - JavaScript':safeName21(sys.name),name:g.name,configuration:conf,...(g.bindingUnavailable121&&['vn','rpgm'].includes(g.system)?{bindingUnavailable121:true}:{})};
  }
  // END native per-game export
  // BEGIN individual restore validation
  function validateRestore58(data,g){
    const plain=o=>!!o&&typeof o==='object'&&!Array.isArray(o);
    if(!g||!plain(data)||data.format!=='forja-game-config'||data.version!==1||data.gameId!==g.id||data.system!==g.system||!plain(data.configuration))return null;
    const c=data.configuration,k='game:'+g.id,scope=k+'|';
    if(c.gameId!==g.id)return null;
    let count=0;
    function safe(v,depth=0){
      if(++count>50000||depth>24)return false;
      if(v===null||typeof v==='string'||typeof v==='boolean'||typeof v==='number'&&Number.isFinite(v))return true;
      if(typeof v!=='object')return false;
      return Object.entries(v).every(([key,val])=>!['__proto__','constructor','prototype'].includes(key)&&safe(val,depth+1));
    }
    if(!safe(c))return null;
    const buckets=['preferences','configuration','mappings','controlStyles'];
    for(const b of buckets){
      if(!plain(c[b]))return null;
      if(!Object.keys(c[b]).every(key=>key.startsWith(scope)||b==='configuration'&&(key===k||key.startsWith('layout:'+scope))))return null;
    }
    if(!Array.isArray(c.combos))return null;
    return c;
  }
  // END individual restore validation
  const writes106=new Map(),ready106=new Set();
  window.hasVault150=id=>ready106.has(id);
  const syncQueue108=new Map();
  let syncActive108=null,syncTimer108=null;
  function scheduleSync108(){
    if(rootMigrationBusy109)return;
    if(syncTimer108!==null||syncActive108||!syncQueue108.size)return;
    syncTimer108=setTimeout(()=>{syncTimer108=null;pumpSync108()},Array.from(syncQueue108.values()).some(job=>job.visible)?0:syncQueue108.size>1?80:250);
  }
  function pumpSync108(){
    if(rootMigrationBusy109)return;
    if(syncActive108||!syncQueue108.size||document.hidden||scanRequest53||gameSession24())return;
    const preferred=selected&&syncQueue108.has(selected.id)?selected.id:
      Array.from(syncQueue108).find(([,job])=>job.visible)?.[0]||syncQueue108.keys().next().value;
    const queued=syncQueue108.get(preferred);syncQueue108.delete(preferred);
    const g=games.find(x=>x.id===preferred&&x.sha106===queued.sha);
    if(!g){scheduleSync108();return;}
    syncActive108={id:g.id,sha:g.sha106,refresh:queued.refresh};
    try{window.ForjaFolders.sync106(JSON.stringify(payload106(g)),queued.refresh)}
    catch(e){syncActive108=null;scheduleSync108()}
  }
  function finishSync108(id,sha){
    if(syncActive108?.id===id&&syncActive108.sha===sha){syncActive108=null;scheduleSync108();}
  }
  window.ForjaSyncFailed108=(id,sha)=>{finishSync108(id,sha);if(typeof libraryDirtyCovers109!=='undefined'&&games.some(g=>g.id===id&&g.sha106===sha)&&libraryDirtyCovers109.delete(id)&&!modal&&!document.hidden&&!scanRequest53&&!gameSession24())render();};
  function details106(g){
    const library106={};
    for(const k of ['name','version','nameEdited','versionEdited','engine','engineEdited','metadataOrigin','favorite','last','playCount'])if(g[k]!=null)library106[k]=g[k];
    return {sha106:g.sha106,library106};
  }
  function payload106(g){
    return {...nativeGamePayload55(g,systems.find(s=>s.id===g.system),null),catalogue156:g.catalogue156,sha106:g.sha106,uri:g.sourceUri53,root:g.extractedRoot61||'',member:g.archiveMember60||'',...( ['vn','rpgm'].includes(g.system)?{persistentId106:ensurePersistent106(g)}:{})};
  }
  window.metadataPayload156=payload106;
  function sync106(g,refresh,visible=false){
    if(rootMigrationBusy109)return;
    if(!g?.sha106||g.demo||g.bindingUnavailable121||!window.ForjaFolders.sync106)return;
    if(syncActive108?.id===g.id&&syncActive108.sha===g.sha106&&(!syncActive108.refresh||refresh))return;
    const previous=syncQueue108.get(g.id);
    if(visible&&!previous?.visible&&syncTimer108!==null){clearTimeout(syncTimer108);syncTimer108=null;}
    syncQueue108.set(g.id,{sha:g.sha106,visible:visible||previous?.visible,refresh:!!refresh&&(!previous||previous.sha!==g.sha106||previous.refresh)});
    scheduleSync108();
  }
  let cursor106=0;
  function refresh106(){
    if(rootMigrationBusy109)return;
    if(document.hidden||scanRequest53||!games.length)return;
    for(let i=0;i<Math.min(2,games.length);i++){
      const g=games[(cursor106++)%games.length];
      sync106(g,ready106.has(g.id));
    }
    scheduleSync108();
  }
  document.addEventListener('visibilitychange',()=>{if(!document.hidden)scheduleSync108()});
  setTimeout(refresh106,800);
  setInterval(()=>{if(!modal&&!layoutTx14)refresh106()},20000);
  window.ForjaHash106=(id,sha)=>{
    const g=games.find(x=>x.id===id);
    if(!g||g.sha106===sha||!/^[a-f0-9]{64}$/.test(sha))return;
    if(!alias106(g,id,{sha106:sha})){toast('Conflito de dados preservado; hash não alterado.');return}
    ready106.delete(id);previousSave59();sync106(g,false);
  };
  window.ForjaStorage106=()=>toast('Dados não conferidos. Confira a .Forja e as permissões; limpar dados pode apagar saves e configurações.');
  window.writeExternal106=async (g,shape,record)=>{
    if(!g.sha106||!window.ForjaFolders.writeCover106)return false;
    const id=String(++nativeSerial51),reader=new FileReader();
    return new Promise(resolve=>{
      reader.onerror=()=>resolve(false);
      reader.onload=()=>{
        const timer=setTimeout(()=>{writes106.delete(id);resolve(false)},45000);
        writes106.set(id,ok=>{clearTimeout(timer);resolve(ok)});
        try{window.ForjaFolders.writeCover106(JSON.stringify({...payload106(g),onlyMissing116:record.onlyMissing116===true,onlyMissingShape147:record.onlyMissingShape147===true}),shape,String(reader.result).split(',')[1],id)}
        catch(e){writes106.delete(id);resolve(false)}
      };
      reader.readAsDataURL(record.blob);
    });
  };
  window.refreshExternal108=g=>sync106(g,ready106.has(g.id));
  window.archiveExternal108=(g,shape)=>{
    if(!g.sha106||!window.ForjaFolders.archiveCover108)return Promise.resolve(false);
    const id=String(++nativeSerial51);
    return new Promise(resolve=>{
      writes106.set(id,resolve);
      try{window.ForjaFolders.archiveCover108(JSON.stringify(payload106(g)),shape,id)}
      catch(e){writes106.delete(id);resolve(false)}
    });
  };
  window.ForjaCover106=(id,ok)=>{writes106.get(id)?.(ok);writes106.delete(id)};
  function inherit106(from,to,c){
    const k='game:'+to;
    for(const [dest,src] of [[prefs,c.preferences],[V4.configs,c.configuration],[mappings,c.mappings],[V4.controlStyles,c.controlStyles]])
      for(const [old,value] of Object.entries(src)){
        const name=old.replace('game:'+from,()=>k);
        if(!Object.prototype.hasOwnProperty.call(dest,name))dest[name]=value;
      }
    if(!V4.combos[k])V4.combos[k]=c.combos;
  }
  function identityReplace109(target,value){
    for(const key of Object.keys(target))delete target[key];
    Object.assign(target,value);
  }
  function alias106(g,id,patch={}){
    if(!g||!games.includes(g)||typeof id!=='string'||!id||!patch||typeof patch!=='object'||Array.isArray(patch))return false;
    const from=g.id;
    const nextHash=typeof patch.sha106==='string'&&/^[a-f0-9]{64}$/.test(patch.sha106)?patch.sha106:g.sha106;
    if(from===id&&nextHash===g.sha106)return true;
    if(games.some(x=>x!==g&&x.id===id))return false;
    const aliases=[...new Set([...(Array.isArray(g.aliases106)?g.aliases106:[]),...(Array.isArray(patch.aliases106)?patch.aliases106:[]),...(from===id?[]:[from])])].filter(x=>typeof x==='string'&&x).slice(-32);
    if(from!==id&&!aliases.includes(from))aliases.push(from);
    const nextGame={...g,...patch,id};
    if(from!==id||aliases.length>0)nextGame.aliases106=aliases;
    let planned,covers,folders,external,originalCopies=new Map();
    try{
      planned=planIdentityRemap109({prefs,slots,mappings,layouts,enabled,v4:V4,v10:P10,v11:F11},from,id,g.sha106,nextHash);
      covers=planIdentityRecords109(coverRecords38,from,id,true,'Capas');
      folders=planIdentityRecords109(coverFolderHandles38,from,id,true,'Vínculos de pastas de capas');
      external=new Map(external106);
      if(external.has(from)){
        if(external.has(id)&&JSON.stringify(external.get(id))!==JSON.stringify(external.get(from)))throw Error('Capas conflitantes');
        external.set(id,external.get(from));
      }
      if(g.sha106===nextGame.sha106&&g.sourceUri53===nextGame.sourceUri53)for(const [key,value] of nativeOriginal38){
        try{
          const parsed=JSON.parse(key);
          if(parsed[0]!==from)continue;
          const nextKey=originalKey38(nextGame);
          if(nativeOriginal38.has(nextKey)&&nativeOriginal38.get(nextKey)!==value)throw Error('Capas conflitantes');
          originalCopies.set(nextKey,value);
        }catch(error){if(error instanceof SyntaxError)continue;throw error}
      }
    }catch(e){return false}
    const data={games:games.map(x=>x===g?nextGame:x),prefs:planned.prefs,slots:planned.slots,mappings:planned.mappings,layouts:planned.layouts,enabled:planned.enabled,v4:planned.v4,v10:planned.v10,v11:planned.v11};
    let encoded;
    try{encoded=JSON.stringify(data)}catch(e){return false}
    const previous=localStorage.getItem(libraryKey);
    try{
      localStorage.setItem(libraryKey,encoded);
      if(localStorage.getItem(libraryKey)!==encoded)throw Error('Biblioteca não confirmada');
    }catch(e){
      try{if(previous===null)localStorage.removeItem(libraryKey);else localStorage.setItem(libraryKey,previous)}catch(_){}
      return false;
    }
    savedSections=sectionSnapshot(data);
    prefs=planned.prefs;slots=planned.slots;mappings=planned.mappings;layouts=planned.layouts;enabled=planned.enabled;
    identityReplace109(V4,planned.v4);identityReplace109(P10,planned.v10);identityReplace109(F11,planned.v11);
    Object.assign(g,patch);g.id=id;if(from!==id||aliases.length>0)g.aliases106=aliases;
    external106.clear();for(const [key,value] of external)external106.set(key,value);
    for(const [key,value] of originalCopies)nativeOriginal38.set(key,value);
    if(ready106.has(from))ready106.add(id);
    if(libraryDirtyCovers109.delete(from))libraryDirtyCovers109.add(id);
    if(syncQueue108.has(from)){syncQueue108.delete(from);syncQueue108.set(id,{sha:g.sha106||'',refresh:true})}
    localPending59.delete(from);localPending59.delete(id);localLast59.delete(from);localLast59.delete(id);
    if(editGame10===from)editGame10=id;
    coverRecords38=covers;coverFolderHandles38=folders;refreshCoverUrls38();
    storeCovers38(covers).catch(()=>toast('Cópia de capa pendente; alias preservado.'));
    coverDB38('coverFolders38',true,folders).catch(()=>{});
    return true;
  }
  const migratingCovers147=new Set();
  async function migrateCovers147(g,covers){
    if(migratingCovers147.has(g.id)||!g.sha106)return;
    migratingCovers147.add(g.id);
    try{
      const remove=new Map();
      for(const [sh] of coverSlots38){
        const k=coverRecordKey38(g,sh),r=k&&coverRecords38[k];
        if(!r||!(r.blob instanceof Blob))continue;
        if(covers[sh]){
          if(r.external108===true)remove.set(k,r);
        }else if(r.external108!==true&&await window.writeExternal106(g,sh,{...r,onlyMissingShape147:true})){
          remove.set(k,r);
        }
      }
      if(remove.size){
        const latest={...coverRecords38};
        for(const [k,r] of remove)if(latest[k]===r)delete latest[k];
        await storeCovers38(latest);sync106(g,true);
      }
    }catch(e){console.warn('Migração de capas preservada:',e)}
    finally{migratingCovers147.delete(g.id)}
  }
  window.ForjaSync106=(id,sha,covers,saved,refresh,bound=true,fields=null)=>{
    finishSync108(id,sha);
    const g=games.find(x=>x.id===id&&x.sha106===sha);
    if(!g)return;
    const restored156=!refresh&&fields&&accept156(g,fields);
    if(restored156)previousSave59();
    if(!refresh&&g.pending156)write156(g);
    const dirty=libraryDirtyCovers109.delete(id);
    const changed=restored156||dirty||!external106.has(id)&&!Object.keys(covers).length&&warm151.has(originalKey38(g)+'|'+shape38())||JSON.stringify(covers)!==JSON.stringify(external106.get(id)||{});
    external106.set(id,covers);
    if(bound)void migrateCovers147(g,covers);
    if(!bound){
      ready106.delete(id);
      if(changed&&!modal&&!document.hidden&&!layoutTx14)render();
      return;
    }
    if(!refresh&&!ready106.has(id)){
      saved=saved&&typeof saved==='object'?saved:{};
      const c=validateRestore58(saved,{id:saved.gameId,system:g.system});
      if(Object.keys(saved).length&&(!c||saved.sha106!==sha)){
        toast('Configuração externa incompatível; cópia preservada.');return;
      }
      ready106.add(id);
      if(c&&saved.sha106===sha&&typeof saved.gameId==='string'){
        inherit106(saved.gameId,id,c);
        const meta=saved.library106||{};
        for(const key of ['name','version','engine']){
          if(!g[key+'Edited']&&meta[key+'Edited']===true&&typeof meta[key]==='string'&&meta[key].length<=256){
            g[key]=meta[key];g[key+'Edited']=true;
          }
        }
        if(g.favorite==null&&typeof meta.favorite==='boolean')g.favorite=meta.favorite;
        for(const key of ['last','playCount'])if(Number.isSafeInteger(meta[key])&&meta[key]>(g[key]||0))g[key]=meta[key];
        previousSave59();
      }
      const config=gameData21(g)[0].children().find(n=>n.name==='config.json')?.data;
      const json=localSnapshot59(g,systems.find(s=>s.id===g.system),config,'');
      if(json){localPending59.set(id,json);flushLocal59()}
    }
    if(changed&&editGame10===id&&document.querySelector('.cover-edit38'))updateCoverEditor38(g);
    else if((changed||!refresh)&&!modal&&!document.hidden&&!layoutTx14)render();
  };
  function progress106(label){
    dlg10(label,'<div class="notice" id="scanPhase107">Preparando leitura...</div>'+(backgroundScan108()?'<progress id="scanBar108" max="100" aria-label="Progresso da etapa de identificação" style="width:100%;accent-color:var(--accent)"></progress>':''),(backgroundScan108()?'<button data-act="scanMinimize108">Minimizar</button>':'')+'<button data-act="stop106">Cancelar</button>');
    if(modal)modal.scan106=true;
  }
  const scanBack107=back;back=function(){if(modal?.scan106){if(backgroundScan108())minimizeScan108();else stopScan107();return}scanBack107()};
  function outside106(){return games.filter(g=>g.inside106===false&&g.sha106&&!g.demo)}
  let choices106=[];
  function organize106(a){
    if(a==='scanMinimize108'){minimizeScan108();return true}
    if(a==='scanOpen108'){openScan108();return true}
    if(a==='dismiss'&&modal?.scan106&&backgroundScan108()){minimizeScan108();return true}
    if(a==='stop106'||a==='dismiss'&&modal?.scan106){stopScan107();return true}
    if(a==='organize106'){
      choices106=outside106();
      dlg10('Organizar jogos',choices106.map((g,i)=>{
        const d=payload106(g);
        return '<label class="pref"><input type="checkbox" data-game106="'+i+'"><span>'+esc(g.name)+'<small style="display:block;overflow-wrap:anywhere">'+esc(d.uri)+' → .Forja/'+esc(d.brand)+'/'+esc(d.console)+'</small></span></label>';
      }).join(''),'<button data-act="all106">Selecionar todos</button><button data-act="dismiss">Cancelar</button><button data-act="copy106">Copiar</button><button data-act="move106">Mover</button>');
      return true;
    }
    if(a==='all106'){document.querySelectorAll('[data-game106]').forEach(e=>e.checked=true);return true}
    if(a!=='move106'&&a!=='copy106')return false;
    const items=[...document.querySelectorAll('[data-game106]:checked')].map(e=>payload106(choices106[Number(e.dataset.game106)]));
    if(!items.length||scanRequest53){toast('Selecione os jogos e aguarde o fim da busca.');return true}
    if(scanPending108){openScan108();return true;}
    const catalog=systems.map(s=>({id:s.id,brand:s.brand==='Celular antigo'?'Celular':s.brand,folder:s.id==='html5'?'HTML5 - JavaScript':safeName21(s.name),ext:s.ext}));
    scanMode121='manual';scanRequest53=String(++nativeSerial51);modal=null;render();
    window.ForjaFolders.organize106(JSON.stringify({items,catalog}),scanRequest53,a==='move106');
    return true;
  }

  // BEGIN local snapshot scheduling
  function localSnapshot59(g,sys,config,last){
    const data=nativeGamePayload55(g,sys,config);
    if(!data||!validateRestore58(data,g))return null;
    if(g.sha106)Object.assign(data,details106(g));
    const json=JSON.stringify(data);
    if(json.length>512*1024||json===last)return null;
    return json;
  }
  // END local snapshot scheduling
  let localTimer59=null,localRequest59='',localInFlight59=null;
  const localPending59=new Map(),localLast59=new Map();
  function flushLocal59(){
    if(rootMigrationBusy109)return;
    if(localRequest59||!localPending59.size)return;
    const [id,json]=localPending59.entries().next().value;
    localPending59.delete(id);
    localRequest59=String(++nativeSerial51);localInFlight59={id,json};
    try{window.ForjaFolders.saveLocalGameData(json,localRequest59)}catch(e){localRequest59='';localInFlight59=null;}
  }
  window.ForjaNativeLocalSaved59=function(request,ok){
    if(request!==localRequest59)return;
    const done=localInFlight59;localRequest59='';localInFlight59=null;
    if(ok&&done)localLast59.set(done.id,done.json);
    else if(done)toast('Não foi possível guardar a cópia automática.');
    flushLocal59();
  };
  const previousSave59=save;
  save=function(){
    previousSave59();
    if(layoutTx14||!selected||selected.demo||!games.includes(selected))return;
    const g=selected,sys=systems.find(s=>s.id===g.system);
    // Never publish defaults before the external per-game snapshot has been read.
    if(g.sha106&&!ready106.has(g.id)){sync106(g,false);return;}
    const config=gameData21(g)[0].children().find(n=>n.name==='config.json')?.data;
    const json=localSnapshot59(g,sys,config,localPending59.get(g.id)||localInFlight59?.id===g.id&&localInFlight59.json||localLast59.get(g.id));
    if(!json)return;
    localPending59.set(g.id,json);
    if(localTimer59!==null)clearTimeout(localTimer59);
    localTimer59=setTimeout(()=>{localTimer59=null;flushLocal59()},500);
  };
  document.addEventListener('visibilitychange',()=>{if(document.hidden)flushLocal59()});
  let restoreRequest58='',restoreGame58=null,restoreConfig58=null,gameVersions77=[];
  // BEGIN individual version selection
  function gameVersionsList77(rows){
    if(!Array.isArray(rows))return [];
    const names=new Map(),duplicates=new Set();
    for(const row of rows){
      const n=row?.filename;
      if(typeof n!=='string'||!/^config-[0-9]{13}-[0-9a-fA-F-]{36}\.json$/.test(n))continue;
      if(names.has(n))duplicates.add(n);
      names.set(n,row);
    }
    return [...names.values()].filter(row=>!duplicates.has(row.filename)&&Number.isFinite(row.size)&&row.size>=0&&row.size<=512*1024).sort((a,b)=>b.filename.localeCompare(a.filename)).slice(0,50);
  }
  // END individual version selection
  window.ForjaNativeGameVersions77=function(request,result){
    if(request!==restoreRequest58)return;
    restoreRequest58='';
    const g=restoreGame58;
    if(result.error||!g||selected!==g||!games.includes(g)||document.hidden||modal||layoutTx14){restoreGame58=null;gameVersions77=[];toast(result.error||'Restauração indisponível.');return}
    gameVersions77=gameVersionsList77(result.versions);
    if(!gameVersions77.length){restoreGame58=null;toast('Nenhuma versão acessível.');return}
    dlg10('Versões da configuração',note10(g.name)+gameVersions77.map((v,i)=>item(new Date(Number(v.filename.slice(7,20))).toLocaleString('pt-BR'),'history',v.filename,'nativeGameVersion77:'+i)).join(''),'<button data-act="dismiss">Cancelar</button>');
  };
  window.ForjaNativeRestoreResult=function(request,result){
    if(request!==restoreRequest58)return;
    restoreRequest58='';
    const g=restoreGame58;
    if(result.error){restoreGame58=null;toast(result.error);return}
    const config=validateRestore58(result.data,g);
    if(!config||selected!==g||!games.includes(g)||document.hidden||modal||layoutTx14){restoreGame58=null;toast('Restauração indisponível ou arquivo inválido.');return}
    restoreConfig58=config;
    dlg10('Restaurar configuração do jogo',note10(g.name)+note10('Cópia: '+result.filename)+note10('Aplicar as configurações, mapeamentos, estilos e combos desta cópia? As outras configurações da biblioteca permanecem intactas. A configuração atual deste jogo pode ser exportada antes de continuar.'),'<button data-act="dismiss">Cancelar</button><button data-act="nativeRestoreApply58">Restaurar</button>');
  };

  let nativeDataRequest55='',nativeDataPending55=null;
  window.ForjaNativeGameDataResult=function(request,result){
    if(request!==nativeDataRequest55)return;
    nativeDataRequest55='';
    if(result.error){toast(result.error);return}
    nativeFolders51.clear();nativeRequests51.clear();nativeEpoch51++;
    if(page==='browser')render();
    toast('Configuração salva nos dados do jogo.');
  };
  // BEGIN extract result binding
  function bindExtract61(g,expected,result){
    if(!g||g.id!==expected.id||g.sourceUri53!==expected.uri||g.archiveMember60!==expected.member||result.member!==expected.member||typeof result.root!=='string'||!/^game-[0-9a-f-]{36}$/.test(result.root)||!Number.isSafeInteger(result.bytes)||result.bytes<0||!Number.isSafeInteger(result.files)||result.files<1||result.files>12000)return false;
    if(['vn','rpgm'].includes(g.system)){
      if(result.catalogue156&&!g.catalogueEdited156&&!g.catalogue156)accept156(g,result.catalogue156);
      if(!g.nameEdited&&validTitle118(result.nativeTitle122)&&(g.name===g.folder||g.name===String(g.filename||'').replace(/\.(zip|rar|7z)$/i,'')||g.metadataOrigin==='Metadados internos')){
        g.name=result.nativeTitle122;g.metadataOrigin='Metadados internos';
      }
      if(!g.versionEdited&&typeof result.nativeVersion122==='string'&&result.nativeVersion122.length<=256&&result.nativeVersion122.trim()&&(!g.version||g.metadataOrigin==='Metadados internos'))g.version=result.nativeVersion122;
      if(g.system==='vn'&&typeof result.nativeRenpy123==='string'&&/^[678]\.\d+\.\d+(?:\.\d+)?$/.test(result.nativeRenpy123))g.detectedRenpy123=result.nativeRenpy123;
    }
    if(/^[a-f0-9]{64}$/.test(result.sha106||'')){
      g.sha106=result.sha106;
      if(result.catalogue156?.players)g.originalPlayers156=result.catalogue156.players;
      if(['nes','snes','n64','gb','gbc','gba','ps1',...(typeof classic158==='undefined'?[]:classic158)].includes(g.system)){
        g.region106=result.region106;g.revision106=result.revision106;
        if(result.catalogue156&&!g.catalogueEdited156&&!g.catalogue156)accept156(g,result.catalogue156);
        if(!g.nameEdited&&validTitle118(result.nativeTitle122)&&(result.catalog108||g.metadataOrigin!=='Catálogo ROM')){g.name=result.nativeTitle122;g.metadataOrigin=result.catalog108?'Catálogo ROM':'Metadados internos'}
        if(!g.versionEdited&&result.catalog108&&typeof result.nativeVersion122==='string'&&result.nativeVersion122.trim()&&result.nativeVersion122.length<=256)g.version=result.nativeVersion122;
      }
    }
    g.extractedRoot61=result.root;g.extractedStorage82=result.storage82==='sd'?'sd':'internal';g.extractedEntry61=result.member;g.extractedBytes61=result.bytes;g.extractedGameBytes108=Number.isSafeInteger(result.gameBytes108)&&result.gameBytes108>=0?result.gameBytes108:undefined;g.extractedUri64=expected.uri;g.extractedSourceSize64=Number(result.archiveSize)||0;g.extractedSourceModified64=Number(result.archiveModified)||0;return true;
  }
  // END extract result binding
  let extractRequest61='',extractExpected61=null,extractProgress63=null,extractQueue82=[];
  // BEGIN extraction queue
  function extractable82(g){return !!g&&!g.demo&&typeof g.sourceUri53==='string'&&!!g.sourceUri53&&!!g.archiveMember60&&!g.extractedRoot61&&!g.originalRemoved83&&/\.(zip|rar|7z)$/i.test(g.archive||g.filename||'')}
  function extractionQueue82(records){return [...new Set(records.filter(extractable82).map(g=>g.id))]}
  // END extraction queue
  function startExtraction82(g,destination,automatic=false,secret=''){
    if(extractRequest61||copyRequest62||scanRequest53||recoverRequest65||generalBusy78||generalRequest67||!extractable82(g)||sourceVersion65(g,sourceStatus56.get(g.id))==='changed')return false;
    const data=nativeGamePayload55(g,systems.find(s=>s.id===g.system),null);if(!data)return false;
    extractExpected61={id:g.id,uri:g.sourceUri53,member:g.archiveMember60};
    extractRequest61=String(++nativeSerial51);extractProgress63=null;
    if(!automatic||!modal)showExtraction63();
    try{window.ForjaFolders.extractGameProtected87(JSON.stringify({...data,uri:g.sourceUri53,member:g.archiveMember60,archiveSize:g.size,archiveModified:g.archiveModified64,destination82:destination}),extractRequest61,secret);return true}
    catch(e){extractRequest61='';extractExpected61=null;extractQueue82=[];if(document.getElementById('extractProgress63')){modal=null;render()}toast('Não foi possível extrair.');return false}
  }
  function nextExtraction82(){
    if(rootMigrationBusy109)return;
    if(!extractQueue82.length||document.hidden||modal||storageRequest89||extractRequest61||copyRequest62||scanRequest53||recoverRequest65||generalBusy78||generalRequest67||!['home','category','library'].includes(page))return;
    while(extractQueue82.length){const id=extractQueue82.shift(),g=games.find(x=>x.id===id);if(startExtraction82(g,'internal',true))return}
  }
  setInterval(nextExtraction82,1500);
  // BEGIN extraction progress
  function progressValue63(done,total){
    return Number.isFinite(done)&&Number.isFinite(total)&&total>0?Math.max(0,Math.min(100,Math.floor(done/total*100))):null;
  }
  // END extraction progress
  window.ForjaNativeExtractProgress63=function(request,phase,done,total){
    if(request!==extractRequest61)return;
    extractProgress63={phase,percent:progressValue63(done,total)};
    const node=document.getElementById('extractProgress63');
    if(node)node.textContent=(phase==='copy'?'Preparando compactado':'Extraindo arquivos')+(extractProgress63.percent===null?'…':' · '+extractProgress63.percent+'%');
  };
  function showExtraction63(){
    if(!extractRequest61)return;
    dlg10('Extração em andamento','<div class="notice" id="extractProgress63">Preparando extração…</div>','<button data-act="nativeExtractCancel63">Cancelar extração</button><button data-act="dismiss">Ocultar</button>');
    if(extractProgress63)window.ForjaNativeExtractProgress63(extractRequest61,extractProgress63.phase,extractProgress63.percent||0,extractProgress63.percent===null?0:100);
  }
  window.ForjaNativeExtractResult61=function(request,result){
    if(request!==extractRequest61)return;
    extractRequest61='';extractProgress63=null;
    const expected=extractExpected61;extractExpected61=null;
    if(document.getElementById('extractProgress63')){modal=null;render();}
    if(result.error&&result.cancelled){extractQueue82=[];toast(result.error);return}
    if(result.cancelled){extractQueue82=[];toast('Extração cancelada. compactado original preservado.');return}
    if(result.changed){extractQueue82=[];toast('O compactado original mudou. Atualize a biblioteca antes de extrair.');return}
    if(result.error){extractQueue82=[];toast(result.error);return}
    if(result.publicPath85){
      const g=games.find(x=>x.id===expected?.id);
      if(g&&g.sourceUri53===expected.uri&&g.archiveMember60===expected.member){g.lastPublicExtraction88={path:result.publicPath85,bytes:result.bytes,files:result.files,date:Date.now()};save()}
      dlg10('Extração pública concluída',note10(result.publicPath85)+note10(result.files+' arquivo(s) verificado(s). O compactado original foi preservado. A pasta é independente do aplicativo.'));return
    }
    const g=games.find(x=>x.id===expected?.id);
    if(expected&&bindExtract61(g,expected,result)){sync106(g,false);save();if(!modal)render();toast(result.storage82==='sd'?'Compactado extraído na pasta privada do cartão SD.':'Compactado extraído para o armazenamento privado do Forja.')}
    else toast('Extração concluída, mas o registro do jogo mudou.');
  };
  // BEGIN scoped configuration reset
  function resetScope68(key,state){
    if(typeof key!=='string'||!(key==='global'||/^console:[^|]+$/.test(key)||key.startsWith('game:')&&key.length>5))return false;
    const prefix=key+'|';
    for(const [bucket,config] of [[state.preferences,false],[state.configuration,true],[state.mappings,false],[state.styles,false]]){
      if(!bucket||typeof bucket!=='object')continue;
      for(const k of Object.keys(bucket))if(k.startsWith(prefix)||config&&(k===key||k.startsWith('layout:'+prefix)))delete bucket[k];
    }
    if(state.combos)delete state.combos[key];
    if(state.activeProfiles)delete state.activeProfiles[key];
    return true;
  }
  // END scoped configuration reset
  let resetExpected68=null;
  function resetDialog68(key,label,individual=false){
    if(layoutTx14){toast('Finalize a edição do layout antes de redefinir.');return}
    resetExpected68={key,individual,id:individual?selected?.id:null};
    dlg10(individual?'Excluir configuração individual?':'Redefinir configurações',note10(label)+note10('Somente as preferências, mapeamentos, layouts, estilos e combos deste nível serão redefinidos. Jogos, capas, perfis salvos, backups e dados dos demais níveis serão preservados.'),'<button data-act="dismiss">Cancelar</button><button data-act="nativeResetScope68">Redefinir</button>');
  }
  // BEGIN general backup validation
  function validateGeneral67(data,platforms){
    const plain=o=>!!o&&typeof o==='object'&&!Array.isArray(o);
    if(!plain(data)||!Array.isArray(data.games)||data.games.length>20000||!plain(data.prefs))return false;
    let count=0;
    function safe(v,depth=0){
      if(++count>150000||depth>32)return false;
      if(v===null||typeof v==='string'||typeof v==='boolean'||typeof v==='number'&&Number.isFinite(v))return true;
      if(typeof v!=='object')return false;
      return Object.entries(v).every(([k,x])=>!['__proto__','constructor','prototype'].includes(k)&&safe(x,depth+1));
    }
    if(!safe(data))return false;
    const ids=new Set(),allowed=new Set(platforms);
    for(const g of data.games){
      if(!plain(g)||typeof g.id!=='string'||!g.id||g.id.length>4096||ids.has(g.id)||typeof g.name!=='string'||!g.name.trim()||g.name.length>1024||!allowed.has(g.system))return false;
      ids.add(g.id);
      if(g.favorite!==undefined&&typeof g.favorite!=='boolean')return false;
      if(g.last!==undefined&&(!Number.isFinite(g.last)||g.last<0))return false;
      if(g.playCount!==undefined&&(!Number.isSafeInteger(g.playCount)||g.playCount<0))return false;
    }
    for(const k of ['slots','mappings','layouts','enabled','v4','pc10','f11'])if(data[k]!==undefined&&!plain(data[k]))return false;
    if(data.v4)for(const k of ['profiles','configs','combos','backups','lastLoad','meta','cheats','controlStyles'])if(data.v4[k]!==undefined&&!plain(data.v4[k]))return false;
    return true;
  }
  // END general backup validation
  let generalRequest67='',generalPending67=null,generalVersions76=[],generalBusy78=false,generalAuto78=null,autoTry78=0;
  const GENERAL_BACKUP_LIMIT78=32*1024*1024;
  const BACKUP_BLOCK90=64*1024;
  let backupTransfer90=null;
  // BEGIN backup version selection
  function backupVersions76(rows,limit=32*1024*1024){if(!Array.isArray(rows))return [];const seen=new Set();return rows.filter(row=>{const n=row?.filename;if(typeof n!=='string'||!/^backup-[0-9]{13}-[0-9a-f-]{36}\.json$/.test(n)||seen.has(n)||!Number.isFinite(row.size)||row.size<0||row.size>limit)return false;seen.add(n);return true}).sort((a,b)=>b.filename.localeCompare(a.filename)).slice(0,50)}
  // END backup version selection
  window.ForjaNativeBackupVersions76=function(request,result){
    if(request!==generalRequest67)return;generalRequest67='';
    if(result.error){toast(result.error);return}
    if(document.hidden||page!=='Gerenciar dados de jogos'||modal)return;
    generalVersions76=backupVersions76(result.versions);
    if(!generalVersions76.length){toast('Nenhuma versão acessível.');return}
    dlg10('Versões do backup',note10('Até 50 cópias recentes. Os arquivos originais não serão alterados.')+generalVersions76.map((v,i)=>item(new Date(Number(v.filename.slice(7,20))).toLocaleString('pt-BR'),'history',v.filename,'nativeGeneralVersion76:'+i)).join(''),'<button data-act="dismiss">Cancelar</button>');
  };
  // BEGIN portable backup manifest
  function backupCoverPlan78(data,rows){
    if(!Array.isArray(rows)||rows.length>60000)return null;
    const ids=new Set(data.games.map(g=>g.id)),seen=new Set(),out=[];
    for(const row of rows){
      if(!row||typeof row.id!=='string'||!ids.has(row.id)||!['capa','1x1','3x4','4x3'].includes(row.shape)||!['jpg','jpeg','png','webp'].includes(row.ext)||typeof row.base64!=='string'||!row.base64.length||row.base64.length%4!==0||!/^[A-Za-z0-9+/]+={0,2}$/.test(row.base64))return null;
      const k=row.id+'|'+row.shape;if(seen.has(k))return null;seen.add(k);out.push(row);
    }
    return out;
  }
  function automaticBackupDue78(enabled,last,now){return enabled===true&&Number.isFinite(now)&&now>=0&&(!Number.isFinite(last)||last<=0||now-last>=86400000)}
  // END portable backup manifest
  function backupBusy78(){return externalBackupRequest109||window.ForjaFolders.pcSaveImportBusy109?.()||storageRequest89||generalBusy78||generalRequest67||layoutTx14||extractRequest61||copyRequest62||recoverRequest65||coverRequest66||scanRequest53||localRequest59||localPending59.size||restoreRequest58||nativeDataRequest55||nativeWriting52}
  function backupAutoSettings78(){try{return JSON.parse(localStorage.getItem('forja-backup-auto78')||'{}')||{}}catch{return {}}}
  function backupAutoWrite78(value){try{localStorage.setItem('forja-backup-auto78',JSON.stringify(value))}catch{}}
  async function backupDigest78(data,covers){
    if(!crypto.subtle)throw Error('Verificação de integridade indisponível.');
    return Array.from(new Uint8Array(await crypto.subtle.digest('SHA-256',new TextEncoder().encode(JSON.stringify({data,covers})))),b=>b.toString(16).padStart(2,'0')).join('');
  }
  function backupBase6478(blob){return new Promise((resolve,reject)=>{const r=new FileReader();r.onerror=()=>reject(Error('Não foi possível ler uma capa.'));r.onload=()=>resolve(String(r.result).split(',')[1]||'');r.readAsDataURL(blob)})}
  async function buildBackup78(){
    save();
    const data=JSON.parse(localStorage.getItem('forja-visual-v1')||'{}');
    if(!validateGeneral67(data,systems.map(x=>x.id)))throw Error('Dados locais inválidos.');
    const records=await coverDB38('covers38')||{},covers=[];
    let budget=new TextEncoder().encode(JSON.stringify(data)).length;
    for(const g of data.games)for(const shape of ['capa','1x1','3x4','4x3']){
      const r=records[g.id+'|'+shape];if(!r)continue;
      if(!(r.blob instanceof Blob)||!['jpg','jpeg','png','webp'].includes(r.ext))throw Error('Capa registrada inválida.');
      budget+=Math.ceil(r.blob.size/3)*4+g.id.length*4+100;
      if(budget>GENERAL_BACKUP_LIMIT78)throw Error('Backup completo excede 32 MiB; nenhuma cópia foi criada.');
      covers.push({id:g.id,shape,ext:r.ext,base64:await backupBase6478(r.blob)});
    }
    if(!backupCoverPlan78(data,covers))throw Error('Capas inválidas.');
    const integrity=await backupDigest78(data,covers),json=JSON.stringify({format:'forja-backup',version:2,data,covers,integrity});
    if(new TextEncoder().encode(json).length>GENERAL_BACKUP_LIMIT78)throw Error('Backup completo excede 32 MiB.');
    return {blob:new Blob([json],{type:'application/json'}),integrity};
  }
  function abortBackupTransfer90(message){
    const state=backupTransfer90;backupTransfer90=null;
    if(state){clearTimeout(state.timer);try{window.ForjaFolders.cancelBackup90(state.request)}catch{}}
    generalRequest67='';generalAuto78=null;
    if(message&&state?.mode!=='auto')toast(message);
  }
  function armBackupTransfer90(state){
    clearTimeout(state.timer);
    state.timer=setTimeout(()=>{if(backupTransfer90===state)abortBackupTransfer90('Transferência do backup interrompida.')},120000);
  }
  function startBackupUpload90(blob,mode){
    const request=generalRequest67;
    backupTransfer90={request,blob,mode,offset:0,epoch:nativeEpoch51};
    armBackupTransfer90(backupTransfer90);
    window.ForjaFolders.beginBackup90(request,blob.size,mode==='file'?'file':'folder');
  }
  function startBackupRead90(filename){
    const request=generalRequest67;
    backupTransfer90={request,mode:'read',offset:0,epoch:nativeEpoch51,parts:[],filename};
    armBackupTransfer90(backupTransfer90);
    window.ForjaFolders.beginBackupRead90(filename,request);
  }
  window.ForjaBackupChunk90=async function(request,result){
    const state=backupTransfer90;
    if(!state||request!==state.request||request!==generalRequest67)return;
    if(state.epoch!==nativeEpoch51||result.error){abortBackupTransfer90(result.error||'A pasta autorizada mudou.');return}
    armBackupTransfer90(state);
    try{
      if(state.mode==='read'){
        if(result.length!==undefined){
          if(!Number.isSafeInteger(result.length)||result.length<=0||result.length>GENERAL_BACKUP_LIMIT78||result.filename!==state.filename)throw Error('Backup inválido.');
          state.length=result.length;window.ForjaFolders.readBackupBlock90(request,0);return
        }
        if(typeof result.block!=='string'||result.block.length>4*Math.ceil(BACKUP_BLOCK90/3))throw Error('Bloco inválido.');
        const bytes=Uint8Array.from(atob(result.block),c=>c.charCodeAt(0));
        if(!bytes.length||bytes.length>BACKUP_BLOCK90||result.offset!==state.offset+bytes.length||result.offset>state.length||!!result.done!==(result.offset===state.length))throw Error('Backup incompleto.');
        state.parts.push(bytes);state.offset=result.offset;
        if(!result.done){window.ForjaFolders.readBackupBlock90(request,state.offset);return}
        clearTimeout(state.timer);
        const blob=new Blob(state.parts);state.parts=[];
        const data=JSON.parse(await blob.text());
        if(backupTransfer90!==state||request!==generalRequest67||state.epoch!==nativeEpoch51)return;
        backupTransfer90=null;generalRequest67='';await prepareRestore78(data,state.filename);return
      }
      if(!Number.isSafeInteger(result.offset)||result.offset!==state.offset||result.offset>state.blob.size)throw Error('Bloco de backup inválido.');
      if(state.offset===state.blob.size){
        clearTimeout(state.timer);backupTransfer90=null;
        window.ForjaFolders.finishBackup90(request);return
      }
      const bytes=new Uint8Array(await state.blob.slice(state.offset,state.offset+BACKUP_BLOCK90).arrayBuffer());
      if(backupTransfer90!==state||request!==generalRequest67||state.epoch!==nativeEpoch51)return;
      let binary='';for(let i=0;i<bytes.length;i+=8192)binary+=String.fromCharCode(...bytes.subarray(i,i+8192));
      const offset=state.offset;state.offset+=bytes.length;
      window.ForjaFolders.appendBackup90(request,offset,btoa(binary));
    }catch(e){if(backupTransfer90===state)abortBackupTransfer90(e.message||'Backup inválido.');else if(generalRequest67===request){generalRequest67='';generalAuto78=null;toast(e.message||'Backup inválido.')}}
  };
  async function generalBackup67(mode='folder'){
    if(backupBusy78())return;
    generalBusy78=true;const epoch=nativeEpoch51;
    try{
      const b=await buildBackup78();
      if(epoch!==nativeEpoch51)throw Error('A pasta autorizada mudou.');
      if(mode==='auto'){
        const cfg=backupAutoSettings78();if(!cfg.enabled)return;
        if(cfg.hash===b.integrity){backupAutoWrite78({...cfg,last:Date.now()});return}
        generalAuto78=b.integrity;
      }
      generalRequest67=String(++nativeSerial51);
      startBackupUpload90(b.blob,mode);
    }catch(e){if(backupTransfer90)abortBackupTransfer90(mode==='auto'?'':e.message);else{generalRequest67='';generalAuto78=null;if(mode!=='auto')toast(e.message||'Não foi possível criar backup.')}}
    finally{generalBusy78=false}
  }
  window.ForjaNativeBackupExport79=function(request,result){
    if(request!==generalRequest67)return;generalRequest67='';
    if(result.cancelled)return;
    toast(result.error||'Backup exportado e verificado.');
  };
  window.ForjaNativeGeneralBackup67=function(request,result){
    if(request!==generalRequest67)return;
    generalRequest67='';const hash=generalAuto78;generalAuto78=null;
    if(result.error){if(!hash)toast(result.error);return}
    if(hash){const cfg=backupAutoSettings78();if(cfg.enabled)backupAutoWrite78({...cfg,last:Date.now(),hash})}
    nativeFolders51.clear();nativeRequests51.clear();nativeEpoch51++;
    if(!hash)toast('Backup salvo e verificado em .Forja/- Dados/Backups.');
  };
  async function inspectBackup78(b){
    if(b?.format!=='forja-backup'||![1,2].includes(b.version)||!validateGeneral67(b.data,systems.map(x=>x.id)))throw Error('Backup inválido.');
    if(b.version===1)return {data:b.data,covers:null};
    const rows=backupCoverPlan78(b.data,b.covers);
    if(!rows||typeof b.integrity!=='string'||!/^[0-9a-f]{64}$/.test(b.integrity)||await backupDigest78(b.data,rows)!==b.integrity)throw Error('Falha de integridade do backup.');
    const covers={};let total=0;
    for(const row of rows){
      const raw=atob(row.base64);total+=raw.length;if(total>GENERAL_BACKUP_LIMIT78)throw Error('Capas acima do limite.');
      const bytes=Uint8Array.from(raw,c=>c.charCodeAt(0));
      const file=new File([bytes],'capa.'+row.ext);
      covers[row.id+'|'+row.shape]=await validateCover38(file);
    }
    return {data:b.data,covers};
  }
  async function prepareRestore78(b,filename){
    if(backupBusy78())return;
    generalBusy78=true;const epoch=nativeEpoch51;generalPending67=null;
    try{
      const plan=await inspectBackup78(b);
      if(epoch!==nativeEpoch51||document.hidden||page!=='Gerenciar dados de jogos'||modal)return;
      generalPending67=plan;
      dlg10('Restaurar backup',note10('Cópia: '+filename)+note10(plan.data.games.length+' jogo(s) · '+(plan.covers?Object.keys(plan.covers).length+' capa(s) verificadas':'backup sem capas adicionais')+'. Substitui biblioteca e preferências; capas não presentes na cópia serão preservadas. Não inclui ROMs, permissões Android nem saves reais.'),'<button data-act="dismiss">Cancelar</button><button data-act="nativeGeneralApply67">Restaurar</button>');
    }catch(e){toast(e.message||'Backup inválido. Nenhum dado alterado.')}
    finally{generalBusy78=false}
  }
  window.ForjaNativeGeneralRead67=function(request,result){
    if(request!==generalRequest67)return;generalRequest67='';
    if(result.error){toast(result.error);return}
    prepareRestore78(result.backup,result.filename);
  };
  function pickBackup78(){
    const inp=document.createElement('input');inp.type='file';inp.accept='.json,application/json';inp.hidden=true;document.body.append(inp);
    inp.addEventListener('change',async()=>{const f=inp.files?.[0];inp.remove();if(!f)return;try{if(f.size>GENERAL_BACKUP_LIMIT78)throw Error('Backup acima de 32 MiB.');await prepareRestore78(JSON.parse(await f.text()),f.name)}catch(e){toast(e.message||'Backup inválido.')}});
    inp.addEventListener('cancel',()=>inp.remove());inp.click();
  }
  async function applyBackup78(plan){
    if(!plan||backupBusy78())return;
    generalBusy78=true;
    try{
      if(!validateGeneral67(plan.data,systems.map(x=>x.id)))throw Error('Backup inválido.');
      const target=JSON.stringify(plan.data);
      if(plan.covers)await stageRestore80(target,plan.covers);
      localStorage.setItem('forja-visual-v1',target);
      generalPending67=null;restoreData10=null;location.reload();return;
    }catch(e){
      try{await recoverRestore80()}catch{toast('Restauração interrompida. Reinicie o Forja para tentar recuperar os dados.');return}
      toast('Não foi possível restaurar. Confira o espaço disponível.');
      generalBusy78=false;
    }
  }
  function autoBackupTick78(){
    if(rootMigrationBusy109)return;
    const cfg=backupAutoSettings78(),now=Date.now();
    if(!automaticBackupDue78(cfg.enabled,cfg.last,now)||now-autoTry78<600000||document.hidden||modal||!['home','library','category','Gerenciar dados de jogos'].includes(page)||backupBusy78())return;
    autoTry78=now;generalBackup67('auto');
  }
  setInterval(autoBackupTick78,60000);
  // BEGIN native cover selection
  function coverImportPlan66(g,expected,covers){
    if(!g||g.id!==expected.id||g.system!==expected.system||!Array.isArray(covers)||covers.length>4)return [];
    const seen=new Set(),out=[];
    for(const c of covers){
      if(!['capa','1x1','3x4','4x3'].includes(c?.shape)||seen.has(c.shape)||!['png','jpg'].includes(c.ext)||!Number.isInteger(c.width)||!Number.isInteger(c.height)||c.width<1||c.height<1||Math.max(c.width,c.height)>768||typeof c.base64!=='string'||c.base64.length>131072||!c.base64.length)continue;
      seen.add(c.shape);out.push(c);
    }
    return out;
  }
  // END native cover selection
  let coverRequest66='',coverExpected66=null;
  window.ForjaNativeCovers66=async function(request,result){
    if(request!==coverRequest66)return;
    const expected=coverExpected66;
    try{
      if(result.error){toast(result.error);return}
      const g=games.find(x=>x.id===expected?.id);
      if(!g||editGame10!==g.id||!document.querySelector('.cover-edit38'))return;
      const plan=coverImportPlan66(g,expected,result.covers);
      const patch={};let count=0;
      for(const c of plan){
        try{
          const bytes=Uint8Array.from(atob(c.base64),x=>x.charCodeAt(0));
          if(bytes.length>96*1024)continue;
          const file=new File([bytes],'capa_'+c.shape+'.'+c.ext,{type:c.ext==='png'?'image/png':'image/jpeg'});
          const record=await validateCover38(file);
          patch[coverKey38(g.id,c.shape)]=record;count++;
        }catch(e){}
      }
      if(request!==coverRequest66||editGame10!==g.id||!games.includes(g)||!document.querySelector('.cover-edit38'))return;
      if(count){await storeCovers38({...coverRecords38,...patch});updateCoverEditor38(g);}
      toast(count?count+' capa(s) sincronizada(s)'+(result.duplicates?' · duplicadas: escolhida a mais recente':'')+(result.skipped?' · '+result.skipped+' ignorada(s)':''):'Nenhuma capa válida encontrada na pasta.');
    }catch(e){toast('Não foi possível sincronizar as capas.')}
    finally{if(request===coverRequest66){coverRequest66='';coverExpected66=null;}}
  };
  // BEGIN archive source version
  function archiveVersion64(g){
    if(!g.extractedRoot61)return 'none';
    if(g.extractedUri64&&g.extractedUri64!==g.sourceUri53||g.extractedEntry61!==g.archiveMember60)return 'changed';
    const oldSize=g.extractedSourceSize64,newSize=g.size,oldDate=g.extractedSourceModified64,newDate=g.archiveModified64;
    if(oldSize>0&&newSize>0&&oldSize!==newSize||oldDate>0&&newDate>0&&oldDate!==newDate)return 'changed';
    return oldSize>0&&newSize>0&&oldDate>0&&newDate>0?'same':'unknown';
  }
  // END archive source version
  // BEGIN live archive metadata
  function sourceVersion65(g,entry){
    if(!g.archiveMember60||!entry||entry.uri!==g.entryUri53||entry.status!=='available')return 'unknown';
    if(g.size>0&&entry.size>0&&g.size!==entry.size||g.archiveModified64>0&&entry.modified>0&&g.archiveModified64!==entry.modified)return 'changed';
    return g.size>0&&entry.size>0&&g.archiveModified64>0&&entry.modified>0?'same':'unknown';
  }
  function canRecover65(g,result){
    return !!g&&!g.extractedRoot61&&g.archiveMember60===result.member&&g.size>0&&g.archiveModified64>0&&g.size===result.archiveSize&&g.archiveModified64===result.archiveModified;
  }
  // END live archive metadata
  let recoverRequest65='',recoverExpected65=null;
  window.ForjaNativeRecover65=function(request,result){
    if(request!==recoverRequest65)return;
    recoverRequest65='';const expected=recoverExpected65;recoverExpected65=null;
    if(result.error){toast(result.error);return}
    const g=games.find(x=>x.id===expected?.id);
    if(expected&&result.copy&&canRecover65(g,result.copy)&&bindExtract61(g,expected,result.copy)){save();toast('Cópia privada recuperada.');if(selected===g&&!modal)act('locatePC');}
    else toast('O registro mudou. Nenhuma cópia foi vinculada.');
  };
  // BEGIN extracted copy lifecycle
  function copyResult62(g,expected,result){
    if(!g||g.id!==expected.id||g.extractedRoot61!==expected.root||(g.extractedUri64||g.sourceUri53)!==expected.uri||g.extractedEntry61!==expected.member)return false;
    if(result.status==='missing'||result.status==='removed'){
      delete g.extractedRoot61;delete g.extractedStorage82;delete g.extractedEntry61;delete g.extractedBytes61;delete g.extractedGameBytes108;delete g.extractedUri64;delete g.extractedSourceSize64;delete g.extractedSourceModified64;return true;
    }
    return false;
  }
  // END extracted copy lifecycle
  let copyRequest62='',copyExpected62=null;
  const copyStatuses62=new Map();
  // BEGIN original deletion guard
  function canRemoveOriginal83(g,verified,records){
    return !!g&&!!g.extractedRoot61&&!g.originalRemoved83&&!!g.sourceUri53&&g.extractedUri64===g.sourceUri53&&verified?.root===g.extractedRoot61&&verified.status==='available'&&verified.deletable83===true&&!records.some(r=>r!==g&&r.sourceUri53===g.sourceUri53);
  }
  // END original deletion guard
  let originalExpected83=null,publicExpected84=null;
  // BEGIN public export guard
  function canExport84(g,v){return !!g?.extractedRoot61&&v?.root===g.extractedRoot61&&v.status==='available'&&v.owned===true}
  // END public export guard
  window.ForjaPublicProgress84=function(request,done,total){
    if(request!==copyRequest62||!publicExpected84)return;
    const el=document.getElementById('publicProgress84');if(el)el.textContent='Copiando e verificando… '+(total>0?Math.min(100,Math.floor(done/total*100))+'%':'');
  };
  window.ForjaPublicExportResult84=function(request,result){
    if(request!==copyRequest62||!publicExpected84)return;
    copyRequest62='';publicExpected84=null;
    if(document.getElementById('publicProgress84')){modal=null;render()}
    if(result.error){toast(result.error);return}
    nativeFolders51.clear();nativeRequests51.clear();nativeEpoch51++;
    dlg10('Exportação concluída',note10(result.path)+note10(result.files+' arquivo(s) verificado(s). A cópia original e o compactado foram preservados.'));
  };
  // BEGIN public copy listing
  function publicCopies95(rows){
    if(!Array.isArray(rows))return [];
    return rows.filter(r=>r&&typeof r.name==='string'&&/^(Extracao|Exportacao)-[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}(\.partial)?$/.test(r.name))
      .slice(0,200).map(r=>({name:r.name,partial:r.name.endsWith('.partial'),owned:r.owned===true&&!r.name.endsWith('.partial'),modified:Number.isFinite(r.modified)?r.modified:0}))
      .sort((a,b)=>b.modified-a.modified||a.name.localeCompare(b.name));
  }
  // END public copy listing
  let publicListExpected95=null,publicManaged96=null,publicVerified96=null;
  function managePublic96(g,name,remove=false,hash=''){
    if(!g||copyRequest62||extractRequest61||scanRequest53||recoverRequest65||generalBusy78||generalRequest67)return;
    if(!publicCopies95([{name}]).length||name.endsWith('.partial'))return;
    const data=nativeGamePayload55(g,systems.find(s=>s.id===g.system),null);if(!data)return;
    publicManaged96={id:g.id,name,remove};copyRequest62=String(++nativeSerial51);
    modal=null;render();toast(remove?'Verificando antes de remover…':'Verificando cópia pública…');
    try{window.ForjaFolders.managePublicCopy96(JSON.stringify({...data,name,delete:remove,confirmedHash:hash}),copyRequest62)}catch{publicManaged96=null;copyRequest62='';toast('Operação indisponível.')}
  }
  window.ForjaPublicManaged96=function(request,result){
    if(request!==copyRequest62||!publicManaged96)return;
    const e=publicManaged96;publicManaged96=null;copyRequest62='';
    if(result.error){toast(result.error);return}
    if(result.removed){const g=games.find(x=>x.id===e.id);if(g?.lastPublicExtraction88?.path?.endsWith('/'+e.name)){delete g.lastPublicExtraction88;save()}nativeFolders51.clear();nativeEpoch51++;toast('Cópia pública removida.');return}
    if(selected?.id!==e.id)return;
    publicVerified96=result.verified&&/^[0-9a-f]{64}$/.test(result.hash)?{id:e.id,name:e.name,hash:result.hash}:null;
    dlg10('Verificação da cópia pública',note10(e.name)+note10(result.verified?'Conteúdo verificado: '+result.files+' arquivo(s).':'Conteúdo alterado ou incompleto. A remoção pelo Forja foi bloqueada.'),'<button data-act="dismiss">Fechar</button>'+(publicVerified96?'<button data-act="nativePublicRemove96">Remover cópia</button>':''));
  };
  window.ForjaPublicCopies95=function(request,result){
    if(request!==copyRequest62||!publicListExpected95)return;
    const id=publicListExpected95;publicListExpected95=null;copyRequest62='';
    if(selected?.id!==id)return;
    if(result.error){toast(result.error);return}
    const rows=publicCopies95(result.rows);
    dlg10('Cópias públicas',note10('Pastas registradas podem ser verificadas. Cópias antigas ou incompletas sem registro não podem ser removidas pelo Forja.')+
      (result.partial?note10('Listagem parcial; consulte também o gerenciador de arquivos.'):'')+
      (rows.length?rows.map(r=>r.owned?item(r.name,'info','Verificar conteúdo','nativePublicVerify96:'+r.name):note10((r.partial?'Incompleta · ':'Sem registro · ')+r.name+(r.modified>0?' · '+new Date(r.modified).toLocaleString('pt-BR'):''))).join(''):note10('Nenhuma pasta identificada.')));
  };
  function confirmOriginal83(both){
    const g=selected,v=copyStatuses62.get(g?.id);
    if(copyRequest62||extractRequest61||scanRequest53||recoverRequest65||generalRequest67||generalBusy78||!canRemoveOriginal83(g,v,games)){toast('Verifique a cópia e a origem antes de excluir.');return}
    originalExpected83={id:g.id,root:g.extractedRoot61,uri:g.sourceUri53,both};
    dlg10(both?'Apagar ambos':'Apagar compactado original',note10(g.filename||g.name)+note10(both?'Exclusão permanente do compactado e da cópia extraída. O cadastro e as configurações permanecerão.':'Exclusão permanente do compactado original. A cópia privada permanecerá, mas pode ser apagada ao desinstalar o Forja. Faça uma cópia externa antes se precisar preservar o jogo.')+note10('O Forja verificará novamente o conteúdo antes de excluir.'),'<button data-act="dismiss">Cancelar</button><button data-act="nativeOriginalConfirm83">Confirmar exclusão</button>');
  }
  window.ForjaNativeOriginalRemoved83=function(request,result){
    if(request!==copyRequest62)return;
    copyRequest62='';const expected=originalExpected83;originalExpected83=null;
    const g=games.find(r=>r.id===expected?.id);
    if(g&&g.extractedRoot61===expected.root&&g.sourceUri53===expected.uri&&result.originalRemoved){
      g.originalRemoved83=true;sourceStatus56.delete(g.id);
      if(result.copyRemoved)copyResult62(g,{id:g.id,root:g.extractedRoot61,uri:g.extractedUri64,member:g.extractedEntry61},{status:'removed'});
      copyStatuses62.delete(g.id);save();if(!modal)render();
    }
    toast(result.error||(result.copyRemoved?'Compactado e extração excluídos.':'Compactado excluído; cópia extraída preservada.'));
  };
  function manageCopy62(g,remove){
    if(!g?.extractedRoot61||copyRequest62||extractRequest61)return;
    copyExpected62={id:g.id,root:g.extractedRoot61,uri:g.extractedUri64||g.sourceUri53,member:g.extractedEntry61};
    copyRequest62=String(++nativeSerial51);
    try{window.ForjaFolders.manageExtractedCopy(JSON.stringify({gameId:g.id,system:g.system,root:g.extractedRoot61,uri:g.extractedUri64||g.sourceUri53,member:g.extractedEntry61,storage82:g.extractedStorage82,delete:remove}),copyRequest62)}catch(e){copyRequest62='';copyExpected62=null;toast('Não foi possível consultar a cópia.')}
  }
  window.ForjaNativeCopyResult62=function(request,result){
    if(request!==copyRequest62)return;
    copyRequest62='';const expected=copyExpected62;copyExpected62=null;
    if(result.error){toast(result.error);return}
    const g=games.find(x=>x.id===expected?.id);
    if(!g||g.extractedRoot61!==expected.root||(g.extractedUri64||g.sourceUri53)!==expected.uri||g.extractedEntry61!==expected.member)return;
    if(copyResult62(g,expected,result)){copyStatuses62.delete(g.id);save();toast(result.status==='removed'?'Cópia privada removida.':'Cópia ausente; registro liberado para nova extração.')}
    else{copyStatuses62.set(g.id,{...result,root:expected.root});toast(result.status==='available'?'Cópia localizada.':'Cópia incompleta ou alterada.')}
    if(selected===g&&!document.hidden&&!modal&&page==='gameOptions')act('locatePC');
  };
    // BEGIN virtual input math
  function virtualVector70(x,y,dead=.12){
    x=Number.isFinite(x)?x:0;y=Number.isFinite(y)?y:0;
    const radius=Math.hypot(x,y);
    if(radius<=dead)return [0,0];
    const factor=(Math.min(1,radius)-dead)/(1-dead)/radius;
    return [x*factor,y*factor];
  }
  function virtualDirections70(x,y){
    if(Math.hypot(x,y)<.19)return [];
    return [Math.abs(x)>=.35?(x<0?'←':'→'):null,Math.abs(y)>=.35?(y<0?'↑':'↓'):null].filter(Boolean);
  }
  function virtualDelta70(old,next){
    return {release:old.filter(b=>!next.includes(b)),press:next.filter(b=>!old.includes(b))};
  }
  // END virtual input math
  const virtualHeld70=new Map();
  function virtualEmit70(entry,b,pressed){
    sendInput34({source:'touch',id:entry.id,player:1,command:b,pressed});
  }
  function virtualUpdate70(entry,e){
    const r=entry.el.getBoundingClientRect();
    if(!r.width||!r.height)return;
    const x=(e.clientX-entry.cx)/(r.width/2),y=(e.clientY-entry.cy)/(r.height/2);
    if(entry.analog){
      const axes=virtualVector70(x,y);
      if(!entry.axes||axes.some((v,i)=>Math.abs(v-entry.axes[i])>=.015)||(axes.every(v=>v===0)&&entry.axes.some(v=>v!==0))){
        entry.axes=axes;sendInput34({source:'touch',type:'axes',id:entry.id,player:1,command:entry.command,axes});
      }
    }else if(entry.direction){
      const next=virtualDirections70(x,y),delta=virtualDelta70(entry.held,next);
      for(const b of delta.release)virtualEmit70(entry,b,false);
      for(const b of delta.press)virtualEmit70(entry,b,true);
      entry.held=next;
    }
  }
  function virtualRelease70(id){
    const entry=virtualHeld70.get(id);if(!entry)return;
    virtualHeld70.delete(id);
    for(const b of entry.held)virtualEmit70(entry,b,false);
    if(entry.analog)sendInput34({source:'touch',type:'axes',id:entry.id,player:1,command:entry.command,axes:[0,0]});
  }
  function virtualClear70(){for(const id of [...virtualHeld70.keys()])virtualRelease70(id)}
  document.addEventListener('pointerdown',e=>{
    if(!activeGame34()||document.hidden||e.button!==0||virtualHeld70.has(e.pointerId))return;
    const el=e.target.closest?.('#gamezone .ctrl[data-control]');
    if(!el||el.hasAttribute('data-act'))return;
    const command=el.dataset.control;
    if(!command||['Menu','Forja','Captura','Ocultar','Teclado'].includes(command))return;
    const r=el.getBoundingClientRect();
    const entry={el,id:e.pointerId,command,cx:r.left+r.width/2,cy:r.top+r.height/2,analog:/Analógico|Joystick|Cursor/.test(command),direction:command==='D-pad',held:[],axes:null};
    virtualHeld70.set(e.pointerId,entry);
    if(entry.analog||entry.direction)virtualUpdate70(entry,e);
    else{entry.held=[command];virtualEmit70(entry,command,true)}
  },true);
  document.addEventListener('pointermove',e=>{
    const entry=virtualHeld70.get(e.pointerId);if(!entry)return;
    if(!activeGame34()||!entry.el.isConnected){virtualRelease70(e.pointerId);return}
    if(entry.analog||entry.direction)virtualUpdate70(entry,e);
  },true);
  for(const type of ['pointerup','pointercancel','lostpointercapture'])document.addEventListener(type,e=>virtualRelease70(e.pointerId),true);
  window.addEventListener('blur',virtualClear70);
  document.addEventListener('visibilitychange',()=>{if(document.hidden){virtualClear70();readPad15()}});
  // BEGIN combo and keyboard validation
  function comboSpec71(c,allowed){
    if(!c||typeof c.target!=='string'||!allowed.includes(c.target)||!Array.isArray(c.inputs)||c.inputs.length<2||c.inputs.length>6||!['Simultâneo','Sequencial (ordem estrita)','Misto'].includes(c.mode)||c.inputs.some(x=>!allowed.includes(x)||x===c.target))return null;
    const inputs=[...c.inputs],joins=c.mode==='Misto'?c.joins:inputs.slice(1).map(()=>c.mode==='Simultâneo');
    if(!Array.isArray(joins)||joins.length!==inputs.length-1||joins.some(x=>typeof x!=='boolean'))return null;
    const stages=[[inputs[0]]];
    for(let i=1;i<inputs.length;i++){if(joins[i-1]){const last=stages[stages.length-1];if(!last.includes(inputs[i]))last.push(inputs[i]);}else stages.push([inputs[i]])}
    return {target:c.target,mode:c.mode,inputs,joins:[...joins],stages,delay:Math.max(20,Math.min(1000,Number.isFinite(Number(c.delay))?Number(c.delay):80))};
  }
  function keyboardMatches71(binding,code,key){
    return (Array.isArray(binding)?binding:[binding]).some(v=>typeof v==='string'&&(v===code||v.toLowerCase()===String(key).toLowerCase())&&!/^button /i.test(v));
  }
  function comboFor71(b,chain,buckets,allowed){
    for(const k of chain){
      const found=(Array.isArray(buckets[k])?buckets[k]:[]).find(c=>c?.target===b);
      if(found)return comboSpec71(found,allowed);
    }
    return null;
  }
  // END combo and keyboard validation
  function commands71(){
    const old=mapMode4;mapMode4='buttons';
    try{return [...new Set([...buttons(),...gameLayout().map(x=>x[0])])].filter(b=>!['Menu','Forja','Captura','Ocultar','Teclado','D-pad','D-pad 2'].includes(b)&&!/Analógico|Joystick|Cursor|C-Stick/.test(b))}
    finally{mapMode4=old}
  }
  const rawInput71=sendInput34,comboActive71=new Map(),keyboardHeld71=new Map();
  function comboRelease71(key){
    const job=comboActive71.get(key);if(!job)return;
    comboActive71.delete(key);for(const t of job.timers)clearTimeout(t);
    for(const b of job.held)rawInput71({...job.event,source:'combo',id:key,command:b,pressed:false});
  }
  function comboClear71(){for(const key of [...comboActive71.keys()])comboRelease71(key)}
  sendInput34=function(event){
    if(event?.source==='gamepad'&&event.type==='cancel-device'){
      for(const [key,job] of comboActive71)if(job.event.source===event.source&&job.event.id===event.id&&job.event.player===event.player)comboRelease71(key);
      return;
    }
    if(!event||typeof event.command!=='string'||typeof event.pressed!=='boolean'||event.source==='combo'){rawInput71(event);return}
    const key=JSON.stringify([event.source,event.id,event.player||1,event.command]);
    if(!event.pressed){
      if(comboActive71.has(key)){const job=comboActive71.get(key);job.released=true;if(job.simultaneous||job.finished)comboRelease71(key);return}
      rawInput71(event);return
    }
    if(comboActive71.has(key))return;
    if(!activeGame34()||document.hidden||!scopeChain29().some(k=>V4.combos[k]?.length)){rawInput71(event);return}
    const spec=comboFor71(event.command,scopeChain29(),V4.combos,commands71());
    if(!spec){rawInput71(event);return}
    const job={event,held:new Set(),timers:[],simultaneous:spec.mode==='Simultâneo',released:false,finished:false};comboActive71.set(key,job);
    const press=b=>{if(comboActive71.get(key)!==job)return;job.held.add(b);rawInput71({...event,source:'combo',id:key,command:b,pressed:true})};
    const release=b=>{if(job.held.delete(b))rawInput71({...event,source:'combo',id:key,command:b,pressed:false})};
    if(job.simultaneous)for(const b of spec.stages[0])press(b);
    else {
      spec.stages.forEach((stage,i)=>{
        const start=i*(spec.delay+50);
        job.timers.push(setTimeout(()=>{if(activeGame34()&&!document.hidden){for(const b of stage)press(b)}else comboRelease71(key)},start));
        job.timers.push(setTimeout(()=>{if(comboActive71.get(key)!==job)return;for(const b of stage)release(b);if(i===spec.stages.length-1){job.finished=true;if(job.released)comboRelease71(key)}},start+50));
      });
    }
  };
  function keyboardClear71(){for(const [id,cmds] of keyboardHeld71){for(const b of cmds)sendInput34({source:'keyboard',id,player:1,command:b,pressed:false})}keyboardHeld71.clear()}
  window.ForjaPhysicalKey71=function(e,pressed){
    const id=e.code||e.key;if(!id)return false;
    if(!pressed&&keyboardHeld71.has(id)){
      const cmds=keyboardHeld71.get(id);keyboardHeld71.delete(id);
      for(const b of cmds)sendInput34({source:'keyboard',id,player:1,command:b,pressed:false});return true
    }
    if(!pressed||!activeGame34()||document.hidden||editable32(e.target)||e.ctrlKey||e.altKey||e.metaKey)return false;
    if(keyboardHeld71.has(id))return true;
    let cmds=commands71().filter(b=>keyboardMatches71(buttonBinding50(b,'Jogador 1').value,id,e.key));
    if(!cmds.length&&isPC10(system4())){
      const name={ArrowUp:'↑',ArrowDown:'↓',ArrowLeft:'←',ArrowRight:'→',' ':'Space',Control:'Ctrl'}[e.key]||String(e.key).toUpperCase();
      const exact=commands71().find(b=>b===name||b===e.key);
      if(exact&&!buttonBinding50(exact,'Jogador 1').source)cmds=[exact];
    }
    if(!cmds.length)return false;
    keyboardHeld71.set(id,cmds);
    for(const b of cmds)sendInput34({source:'keyboard',id,player:1,command:b,pressed:true});return true
  };
  window.addEventListener('blur',()=>{keyboardClear71();comboClear71()});
  document.addEventListener('visibilitychange',()=>{if(document.hidden){keyboardClear71();comboClear71()}});
  function comboLabel72(c){
    return (c.inputs||[]).map((b,i)=>(i?(c.mode==='Simultâneo'||c.mode==='Misto'&&c.joins?.[i-1]?' + ':' → '):'')+b).join('');
  }
  function comboEditor72(c,i,profile){
    c=c||{target:'',mode:'Simultâneo',inputs:[],delay:80};
    const opts=['',...commands71()],modes=['Simultâneo','Sequencial (ordem estrita)','Misto'];
    const links=Array.from({length:6},(_,j)=>{
      const relation=j?'<label class="v4input combo-link72">Ligação com o comando anterior'+select10('join72_'+j,['Depois','Junto'],c.joins?.[j-1]?'Junto':'Depois')+'</label>':'';
      return relation+'<label class="v4input">Comando '+(j+1)+select10('input72_'+j,opts,c.inputs[j]||'')+'</label>';
    }).join('');
    dlg10('Configurar combo','<label class="v4input">Ativador'+select10('target72',opts,c.target)+'</label><label class="v4input">Modo'+select10('mode72',modes,c.mode)+'</label>'+links+field10('delay72','Intervalo entre etapas (ms)',c.delay??80,'number')+note10('No modo misto, Junto une o comando ao anterior. Depois inicia uma nova etapa. Use de dois a seis comandos.'),'<button data-act="'+(profile?'profileCombos14':'dismiss')+'">'+(profile?'Voltar':'Cancelar')+'</button>'+(profile&&i>=0?'<button data-act="profileComboDelete14:'+i+'">Excluir</button>':'')+'<button data-act="comboCommit72:'+(profile?'p':'s')+'|'+i+'">Salvar</button>');
    const sync=()=>document.querySelectorAll('.combo-link72').forEach(el=>el.hidden=$('#mode72')?.value!=='Misto');
    $('#mode72').onchange=sync;sync();
  }
  comboForm4=function(c,i){comboEditor72(c,i,false)};
  profileComboForm14=function(i){comboEditor72(profileDraft14.data.combos[i],i,true)};
  const beforeVirtualRender70=render;
  render=function(){virtualClear70();keyboardClear71();comboClear71();clearMouse73();beforeVirtualRender70()};
  const beforeVirtualModal70=renderModal;
  renderModal=function(){if(modal){virtualClear70();keyboardClear71();comboClear71();clearMouse73()}beforeVirtualModal70()};
  settingsData['Gerenciar dados de jogos'].push(['Armazenamento',[['Pasta .Forja','folder','Escolher ou criar a pasta padrão','chooseRoot109'],['Espaço disponível','folder','Memória interna e cartão SD','nativeStorage89'],['Limpar arquivos temporários','trash','Somente arquivos do Forja com mais de 24 horas','nativeStorage89']]]);
  let storageRequest89='',storageCleaning89=false;
  function storageSize89(value){if(!Number.isFinite(value)||value<0)return 'Indisponível';return value>=1073741824?(value/1073741824).toFixed(2)+' GiB':(value/1048576).toFixed(1)+' MiB'}
  function storageStart89(remove=false){
    if(storageRequest89||extractRequest61||copyRequest62||scanRequest53||recoverRequest65||generalBusy78||generalRequest67||nativeWriting52||nativeDataRequest55){toast('Conclua a operação atual.');return}
    storageRequest89=String(++nativeSerial51);storageCleaning89=remove;
    dlg10(remove?'Limpando temporários':'Consultando armazenamento',note10('Verificando arquivos temporários do Forja…'),'<button data-act="dismiss">Ocultar</button>');
    try{window.ForjaFolders.storageMaintenance89(storageRequest89,remove)}catch(e){storageRequest89='';storageCleaning89=false;modal=null;render();toast('Não foi possível consultar o armazenamento.')}
  }
  window.ForjaStorageResult89=function(request,result){
    if(request!==storageRequest89)return;
    storageRequest89='';const cleaned=storageCleaning89;storageCleaning89=false;
    if(result.error){modal=null;render();toast(result.error);return}
    const rows=(result.volumes||[]).map(v=>note10(v.name+': '+storageSize89(v.free)+' livres de '+storageSize89(v.total))).join('');
    dlg10('Armazenamento',rows+note10(cleaned?'Removidos: '+result.removed+' · '+storageSize89(result.removedBytes):'Temporários antigos: '+result.temporaryCount+' · '+storageSize89(result.temporaryBytes))+(result.partial||result.errors?note10('Parte dos arquivos não pôde ser verificada ou removida.'):'')+note10('Jogos, extrações concluídas, capas, configurações e backups não são apagados.'),'<button data-act="dismiss">Fechar</button>'+(!cleaned&&result.temporaryCount>0?'<button data-act="nativeStorageClean89">Limpar temporários</button>':''));
  };
  const nativeAct51=act;
  act=function(a){
    if(a==='importPcSaves109'){
      const g=selected;if(!g?.sha106||g.archiveMember60||!['vn','rpgm'].includes(g.system)||backupBusy78()||gameSession24()){toast('Conclua as operações e selecione um jogo local.');return}
      try{window.ForjaFolders.importPcSaves109(JSON.stringify({...payload106(g),engine:g.system==='vn'?vnPayload102(g,preferredVnEngine(g,prefs)).engine:g.engine}))}catch(e){toast('Importação de saves indisponível.')}return
    }
    if(a==='manualScan28'){if(backgroundScan108()){openScan108();return}startNativeScan53('forja',true);return}
    if(a==='libraryScanContinue109'){libraryScanAfter109=false;modal=null;render();startLibrary109();return}
    if(a==='covers116'){manage116(null);return}
    if(a==='singleArt109'){const g=games.find(x=>x.id===editGame10);if(g)manage116(g);return}
    if(organize106(a))return;
    if(a==='chooseRoot109'){
      dlg10('Pasta .Forja',note10('A partir de agora, somente .Forja é usada como biblioteca de dados. Selecione Documents no armazenamento interno ou cartão SD, ou a própria .Forja.')+
        note10('Uma pasta Forja antiga não será apagada, renomeada ou mesclada automaticamente.')+
        item('Selecionar .Forja','folder','Escolher ou criar','hiddenRoot109'));
      return;
    }
    if(a==='confirmExternalBackup109'){
      const g=selected;
      if(!g||!librarySupported109(g)||backupBusy78()||scanPending108||batch109||gameSession24()){
        toast('Aguarde a operação atual.');return;
      }
      if(!g.sha106&&!['vn','rpgm'].includes(g.system)){toast('Atualize os metadados do jogo primeiro.');return}
      externalBackupRequest109=String(++nativeSerial51);
      try{
        window.ForjaFolders.confirmExternalBackup109(JSON.stringify(payload106(g)),externalBackupRequest109);
        toast('Conferindo os dados do jogo…');
      }catch(e){externalBackupRequest109='';toast('Não foi possível conferir os dados na .Forja.')}
      return;
    }
    if(a==='refreshGame109'){startNativeScan53('single109');return}
    if(['authorize121','hiddenRoot109'].includes(a)){
      if(backupBusy78()||scanPending108||batch109){toast('Conclua a operação de arquivos antes de trocar a pasta.');return}
      const aliases={'Sony':'Sony','Celular antigo':'Celular'};
      const groups=platformGroups17().map(([name,ss])=>({name:aliases[name]||name,consoles:ss.map(s=>s.id==='html5'?'HTML5 - JavaScript':safeName21(s.name))}));
      modal=null;render();
      if(a==='authorize121')window.ForjaFolders.authorize121(JSON.stringify(groups));
      else window.ForjaFolders.chooseRoot109(false,JSON.stringify(groups));
      return;
    }
    if(a==='autoDiscovery111'){
      prefs.automaticDiscovery57=prefs.automaticDiscovery57!==true;
      if(!prefs.automaticDiscovery57&&autoTarget57)stopScan107();
      autoGlobal57=0;autoLast57.clear();
      save();modal=null;render();
      toast(prefs.automaticDiscovery57?'Busca automática ativada para VN e RPG Maker e ao entrar na categoria de um console compatível.':'Busca automática desativada.');
      return;
    }
    if(a==='scanForja121'||a==='scanGeneral121'||a==='chooseGame121'){
      startNativeScan53(a==='scanForja121'?'forja':a==='scanGeneral121'?'general':'manual');return;
    }
    if(a==='nativeStorage89'){storageStart89();return}
    if(a==='nativeStorageClean89'){dlg10('Limpar temporários',note10('Excluir somente arquivos temporários do Forja com mais de 24 horas? Nenhum jogo, extração finalizada ou backup será removido.'),'<button data-act="dismiss">Cancelar</button><button data-act="nativeStorageConfirm89">Limpar</button>');return}
    if(a==='nativeStorageConfirm89'){storageStart89(true);return}
    if(a==='dismiss'){resetExpected68=null;scanOnly87=null;}
    if(a.startsWith('comboCommit72:')){
      const [type,index]=a.slice('comboCommit72:'.length).split('|'),i=Number(index),profile=type==='p',mode=$('#mode72')?.value;
      if(!['p','s'].includes(type)||!Number.isInteger(i)||i< -1||profile&&!profileDraft14)return;
      const rows=Array.from({length:6},(_,j)=>({value:$('#input72_'+j)?.value||'',join:$('#join72_'+j)?.value==='Junto'}));
      const active=rows.filter(x=>x.value);
      if(rows.slice(0,active.length).some(x=>!x.value)){toast('Preencha os comandos na ordem, sem espaços vazios.');return}
      const spec=comboSpec71({target:$('#target72')?.value,mode,inputs:active.map(x=>x.value),joins:active.slice(1).map(x=>x.join),delay:$('#delay72')?.value??80},commands71());
      if(!spec){toast('Escolha comandos compatíveis e diferentes do ativador.');return}
      const list=profile?profileDraft14.data.combos:(V4.combos[scopeKey4()]??=[]);
      if(i>=list.length||list.some((c,j)=>j!==i&&c.target===spec.target)){toast('Este ativador já possui um combo neste nível.');return}
      const record={target:spec.target,mode:spec.mode,inputs:spec.inputs,joins:spec.joins,delay:spec.delay};
      if(i<0)list.push(record);else list[i]=record;
      if(profile){profileDraft14.dirty=true;profileCombos14()}else{save();modal=null;render();toast('Combo salvo.')}return
    }
    if(a.startsWith('comboSave:')||a.startsWith('profileComboSave14:'))return;
    if(a==='reset'){
      resetDialog68(scopeKey4(),scopeLabel4());return
    }
    if(a==='gameConfigDelete'&&selected){
      resetDialog68('game:'+selected.id,'Jogo: '+selected.name,true);return
    }
    if(a==='nativeResetScope68'){
      const expected=resetExpected68;resetExpected68=null;
      if(!expected||layoutTx14||restoreRequest58||generalRequest67||expected.individual&&selected?.id!==expected.id||!expected.individual&&scopeKey4()!==expected.key){toast('Redefinição indisponível.');return}
      const state={preferences:prefs,configuration:V4.configs,mappings,styles:V4.controlStyles,combos:V4.combos,activeProfiles:V4.activeProfiles};
      if(!resetScope68(expected.key,state))return;
      if(expected.individual){chosenConsole4=selected.system;scope4='console';}
      save();modal=null;render();toast('Configurações deste nível redefinidas.');return
    }
    if(a==='resetconfirm'||a==='gameConfigDeleteYes29')return;
    if(generalBusy78)return;
    if(a==='backupPC'){
      dlg10('Backup geral',note10('Biblioteca, configurações e capas · até 32 MiB.')+item('Backup automático','save',backupAutoSettings78().enabled?'Ativado':'Desativado','backupAutoToggle78'),'<button data-act="dismiss">Cancelar</button><button data-act="nativeGeneralSave67">Salvar no Forja</button><button data-act="nativeGeneralExport67">Exportar arquivo</button>');return
    }
    if(a==='backupAutoToggle78'){const cfg=backupAutoSettings78();if(cfg.enabled){backupAutoWrite78({enabled:false});modal=null;render();toast('Backup automático desativado.');return}dlg10('Backup automático',note10('Criar uma cópia na pasta .Forja autorizada, no máximo uma vez ao dia enquanto o aplicativo estiver aberto, somente quando os dados mudarem. Nenhuma cópia anterior será apagada.'),'<button data-act="dismiss">Cancelar</button><button data-act="backupAutoEnable78">Ativar</button>');return}
    if(a==='backupAutoEnable78'){backupAutoWrite78({enabled:true});autoTry78=0;modal=null;render();toast('Backup automático ativado.');return}
    if(a==='nativeGeneralExport67'){modal=null;render();generalBackup67('file');return}
    if(a==='nativeGeneralSave67'){modal=null;render();generalBackup67();return}
    if(a==='restorePC'){
      dlg10('Restaurar backup',note10('Escolha a origem do backup.'),'<button data-act="dismiss">Cancelar</button><button data-act="nativeGeneralRead67">Pasta Forja</button><button data-act="nativeGeneralPick67">Escolher arquivo</button>');return
    }
    if(a==='nativeGeneralPick67'){modal=null;render();pickBackup78();return}
    if(a==='nativeGeneralRead67'){
      if(generalRequest67)return;
      generalPending67=null;generalVersions76=[];generalRequest67=String(++nativeSerial51);modal=null;render();
      try{window.ForjaFolders.listGeneralBackups76(generalRequest67)}catch(e){generalRequest67='';toast('Não foi possível acessar o backup.')}return
    }
    if(a.startsWith('nativeGeneralVersion76:')){
      if(generalRequest67||page!=='Gerenciar dados de jogos')return;
      const i=Number(a.slice('nativeGeneralVersion76:'.length)),v=Number.isInteger(i)?generalVersions76[i]:null;
      if(!v)return;
      generalVersions76=[];generalPending67=null;generalRequest67=String(++nativeSerial51);modal=null;render();
      try{startBackupRead90(v.filename)}catch(e){abortBackupTransfer90('Não foi possível acessar a versão.')}return
    }
    if(a==='nativeGeneralApply67'||a==='restoreConfirmPC'){
      const plan=a==='nativeGeneralApply67'?generalPending67:{data:restoreData10,covers:null};
      if(!plan||backupBusy78()){toast('Finalize as operações em andamento antes de restaurar.');return}
      applyBackup78(plan);return
    }
    if(a==='syncCovers38'){
      const g=games.find(x=>x.id===editGame10),sys=systems.find(s=>s.id===g?.system),data=nativeGamePayload55(g,sys,null);
      if(!data){nativeAct51(a);return}
      if(coverRequest66){toast('Sincronização de capas em andamento.');return}
      if(g.sha106&&window.ForjaFolders.sync106){
        libraryDirtyCovers109.add(g.id);sync106(g,ready106.has(g.id));
        toast('Conferindo a pasta Capas…');return;
      }
      coverRequest66=String(++nativeSerial51);coverExpected66={id:g.id,system:g.system};
      try{window.ForjaFolders.readGameCovers(JSON.stringify(data),coverRequest66);toast('Buscando capas na pasta individual…')}catch(e){coverRequest66='';coverExpected66=null;toast('Não foi possível acessar a pasta Capas.')}return
    }
    if(coverRequest66&&(a.startsWith('pickCover38:')||a.startsWith('removeCover38:'))){toast('Aguarde a sincronização das capas.');return}
    if(a==='nativeRecover65'){
      const g=selected;
      if(!g?.archiveMember60||g.extractedRoot61||recoverRequest65||extractRequest61||copyRequest62||scanRequest53)return;
      dlg10('Recuperar cópia extraída',note10('Localizar uma cópia privada já existente, sem extrair novamente nem modificar o compactado original.'),'<button data-act="dismiss">Cancelar</button><button data-act="nativeRecoverConfirm65">Recuperar</button>');return
    }
    if(a==='nativeRecoverConfirm65'){
      const g=selected;
      if(!g?.archiveMember60||g.extractedRoot61||recoverRequest65||extractRequest61||copyRequest62||scanRequest53)return;
      recoverExpected65={id:g.id,uri:g.sourceUri53,member:g.archiveMember60};recoverRequest65=String(++nativeSerial51);modal=null;render();
      try{window.ForjaFolders.recoverExtractedCopy(JSON.stringify({gameId:g.id,system:g.system,uri:g.sourceUri53,member:g.archiveMember60,archiveSize:g.size,archiveModified:g.archiveModified64}),recoverRequest65)}catch(e){recoverRequest65='';recoverExpected65=null;toast('Não foi possível recuperar a cópia.')}return
    }
    if(a==='nativePublicExport84'){
      const g=selected,v=copyStatuses62.get(g?.id);
      if(copyRequest62||extractRequest61||scanRequest53||recoverRequest65||generalBusy78||generalRequest67||!canExport84(g,v)){toast('Verifique a cópia antes de exportar.');return}
      publicExpected84={id:g.id,root:g.extractedRoot61};
      dlg10('Exportar arquivos extraídos',note10('Salvar uma cópia independente na pasta pública .Forja autorizada. Os arquivos existentes e a extração privada serão preservados. É necessário espaço para uma segunda cópia.'),'<button data-act="dismiss">Cancelar</button><button data-act="nativePublicConfirm84">Exportar</button>');return
    }
    if(a==='nativePublicConfirm84'){
      const g=selected,v=copyStatuses62.get(g?.id),e=publicExpected84;
      if(!e||g?.id!==e.id||g.extractedRoot61!==e.root||!canExport84(g,v)||copyRequest62||extractRequest61||scanRequest53||recoverRequest65||generalBusy78||generalRequest67)return;
      const data=nativeGamePayload55(g,systems.find(s=>s.id===g.system),null);if(!data)return;
      copyRequest62=String(++nativeSerial51);
      dlg10('Exportando arquivos','<div class="notice" id="publicProgress84">Preparando cópia…</div>','<button data-act="nativePublicCancel84">Cancelar</button><button data-act="dismiss">Ocultar</button>');
      try{window.ForjaFolders.exportExtracted84(JSON.stringify({...data,root:e.root,uri:g.extractedUri64||g.sourceUri53,member:g.extractedEntry61}),copyRequest62)}catch{copyRequest62='';publicExpected84=null;modal=null;render();toast('Não foi possível exportar.')}return
    }
    if(a==='nativePublicCancel84'){if(copyRequest62&&publicExpected84)window.ForjaFolders.cancelPublicExport84(copyRequest62);return}
    if(a==='nativeOriginalOnly83'||a==='nativeOriginalBoth83'){confirmOriginal83(a==='nativeOriginalBoth83');return}
    if(a==='nativeOriginalConfirm83'){
      const g=selected,e=originalExpected83,v=copyStatuses62.get(g?.id);
      if(!e||g?.id!==e.id||g.extractedRoot61!==e.root||g.sourceUri53!==e.uri||!canRemoveOriginal83(g,v,games)||copyRequest62||extractRequest61||scanRequest53||recoverRequest65||generalRequest67||generalBusy78)return;
      const data=nativeGamePayload55(g,systems.find(s=>s.id===g.system),null);if(!data)return;
      copyRequest62=String(++nativeSerial51);modal=null;render();toast('Verificando conteúdo antes de excluir…');
      try{window.ForjaFolders.removeOriginal83(JSON.stringify({...data,root:e.root,uri:e.uri,member:g.extractedEntry61,both:e.both}),copyRequest62)}catch{copyRequest62='';originalExpected83=null;toast('Não foi possível solicitar exclusão.')}return
    }
    if(a.startsWith('nativePublicVerify96:')){publicVerified96=null;managePublic96(selected,a.slice('nativePublicVerify96:'.length));return}
    if(a==='nativePublicRemove96'){
      const e=publicVerified96;if(!e||selected?.id!==e.id)return;
      dlg10('Remover cópia pública?',note10(e.name)+note10('Exclusão permanente apenas desta pasta. O compactado original e a cópia privada não serão apagados. Confirme que não precisa conservar esta cópia.'),'<button data-act="dismiss">Cancelar</button><button data-act="nativePublicRemoveConfirm96">Remover</button>');return
    }
    if(a==='nativePublicRemoveConfirm96'){
      const e=publicVerified96;publicVerified96=null;if(e&&selected?.id===e.id)managePublic96(selected,e.name,true,e.hash);return
    }
    if(a==='nativePublicList95'){publicVerified96=null;
      const g=selected;
      if(!g||copyRequest62||extractRequest61||scanRequest53||recoverRequest65||generalBusy78||generalRequest67){toast('Aguarde a operação atual.');return}
      const data=nativeGamePayload55(g,systems.find(s=>s.id===g.system),null);if(!data)return;
      publicListExpected95=g.id;copyRequest62=String(++nativeSerial51);
      try{window.ForjaFolders.listPublicCopies95(JSON.stringify(data),copyRequest62)}catch{publicListExpected95=null;copyRequest62='';toast('Não foi possível consultar as cópias públicas.')}
      return
    }
    if(a==='nativeCopyCheck62'){modal=null;render();manageCopy62(selected,false);return}
    if(a==='nativeCopyRemove62'){
      const g=selected;
      if(!g?.extractedRoot61||!copyStatuses62.get(g.id)?.owned){toast('Verifique a cópia antes de remover.');return}
      dlg10('Remover cópia extraída',note10(g.originalRemoved83?'ATENÇÃO: o compactado original já foi excluído. Esta cópia pode ser a única cópia do jogo. A exclusão é permanente.':'Remover somente os arquivos extraídos no armazenamento privado? O compactado original, favoritos e configurações serão preservados.'),'<button data-act="dismiss">Cancelar</button><button data-act="nativeCopyRemoveConfirm62">Remover cópia</button>');return
    }
    if(a==='nativeCopyRemoveConfirm62'){modal=null;render();manageCopy62(selected,true);return}
    if(a==='nativeExtractCancel63'){
      extractQueue82=[];if(extractRequest61){window.ForjaFolders.cancelExtraction(extractRequest61);toast('Cancelamento solicitado.');}return
    }
    if(a==='nativeExtract61'){
      if(extractRequest61){showExtraction63();return}
      if(copyRequest62||scanRequest53){toast('Aguarde a operação atual.');return}
      const g=selected;
      if(!g?.archiveMember60||!g.sourceUri53)return;
      if(g.extractedRoot61){toast('Este jogo já possui uma cópia extraída registrada.');return}
      if(recoverRequest65||sourceVersion65(g,sourceStatus56.get(g.id))==='changed'){toast('Aguarde a recuperação ou atualize a biblioteca.');return}
      dlg10('Extrair compactado',note10('Escolha o destino. O compactado original será preservado. As pastas privadas podem ser apagadas na desinstalação; a pasta pública .Forja permanece independente. A extração pública exige espaço interno para o compactado temporário.')+note10('Se o arquivo for protegido, informe a senha. Não será salva. RAR5 criptografado e cabeçalhos RAR4 criptografados ainda não são suportados.')+'<input class="input" id="extractPassword87" type="password" maxlength="256" autocomplete="off" placeholder="Senha (opcional)">','<button data-act="dismiss">Cancelar</button><button data-act="nativeExtractConfirm61">Memória interna</button><button data-act="nativeExtractSD82">Cartão SD</button><button data-act="nativeExtractPublic85">Pasta .Forja</button>');return
    }
    if(a==='nativeExtractConfirm61'||a==='nativeExtractSD82'||a==='nativeExtractPublic85'){
      const input=document.getElementById('extractPassword87'),secret=input?.value||'';if(input)input.value='';
      startExtraction82(selected,a==='nativeExtractPublic85'?'public':a==='nativeExtractSD82'?'sd':'internal',false,secret);return
    }
    if(a==='locatePC'&&selected?.entryUri53){
      const g=selected,entry=sourceStatus56.get(g.id),status=entry?.uri===g.entryUri53?entry.status:'unknown';
      const msg=g.originalRemoved83?'Compactado original excluído pelo usuário.':status==='available'?'Origem acessível na última verificação.':status==='unavailable'?'Origem não localizada na última verificação. O registro foi preservado.':'Origem ainda não confirmada. Confira a pasta autorizada.';
      const copy=copyStatuses62.get(g.id),verified=copy?.root===g.extractedRoot61?copy:null;
      const liveVersion=sourceVersion65(g,entry),liveInfo=liveVersion==='changed'?note10('A origem foi alterada desde a última importação. Atualize a biblioteca.'):'';
      const recoverInfo=g.archiveMember60&&!g.extractedRoot61&&!g.originalRemoved83?item('Recuperar cópia extraída','restart','','nativeRecover65'):'';
      const version=archiveVersion64(g),versionInfo=version==='changed'?note10('O compactado registrado mudou desde a extração. A cópia antiga foi preservada; verifique e remova a cópia antes de extrair novamente.'):version==='unknown'?note10('Versão da cópia não confirmada pelos metadados disponíveis.'):'';
      const running=extractRequest61?item('Extração em andamento','info','','nativeExtract61'):'';
      const copyInfo=g.extractedRoot61?note10('Cópia privada ('+(g.extractedStorage82==='sd'?'cartão SD':'memória interna')+'): '+(verified?(verified.status==='available'?'Localizada':'Incompleta ou alterada')+' · '+(verified.bytes/1048576).toFixed(1)+' MiB · '+verified.files+' arquivo(s)':'Aguardando verificação')+'.')+item('Verificar cópia','info','','nativeCopyCheck62')+(verified?.owned?item('Remover cópia extraída','trash','','nativeCopyRemove62'):'')+(canExport84(g,verified)?item('Exportar arquivos extraídos','upload','','nativePublicExport84'):'')+(canRemoveOriginal83(g,verified,games)?item('Apagar compactado original','trash','','nativeOriginalOnly83')+item('Apagar ambos','trash','','nativeOriginalBoth83'):''):'';
      dlg10('Pasta do jogo',note10(g.folder||g.filename||'Pasta registrada')+(g.archiveMember60?note10('Entrada no compactado: '+g.archiveMember60+(g.extractedRoot61?' · cópia privada registrada.':' · ainda não extraído.')):'')+note10(msg)+liveInfo+versionInfo+copyInfo+(g.lastPublicExtraction88?.path?note10('Última extração pública (local registrado, sem verificação atual): '+g.lastPublicExtraction88.path):'')+((g.archiveMember60||g.lastPublicExtraction88)?item('Consultar cópias públicas','info','','nativePublicList95'):'')+recoverInfo+running,'<button data-act="dismiss">Fechar</button><button data-act="nativeCheckNow56">Verificar</button>'+(g.archiveMember60&&!g.extractedRoot61&&!g.originalRemoved83?'<button data-act="nativeExtract61">Extrair compactado</button>':''));return
    }
    if(a==='nativeCheckNow56'){
      const g=selected;
      if(!g?.entryUri53||sourceRequest56){toast('Verificação indisponível ou em andamento.');return}
      sourceRequest56=String(++nativeSerial51);sourcePending56=new Map([[g.id,g.entryUri53]]);
      const request=sourceRequest56;
      try{window.ForjaFolders.checkSources(JSON.stringify([{id:g.id,uri:g.entryUri53}]),request);toast('Verificando origem. Abra Localizar pasta novamente para consultar o resultado.')}catch(e){sourceRequest56='';sourcePending56.clear();toast('Não foi possível verificar.')}return
    }
    if(a==='nativeRestore58'){
      dlg10('Restaurar configuração',note10('Escolha a origem da cópia.'),'<button data-act="dismiss">Cancelar</button><button data-act="nativeRestoreLocal59">Automática local</button><button data-act="nativeRestoreExport58">Exportada</button>');return
    }
    if(a==='nativeRestoreExport58'||a==='nativeRestoreLocal59'){
      if(restoreRequest58||nativeDataRequest55)return;
      const g=selected,sys=systems.find(s=>s.id===g?.system),data=nativeGamePayload55(g,sys,null);
      if(!data){toast('Selecione um jogo real.');return}
      restoreGame58=g;restoreConfig58=null;gameVersions77=[];restoreRequest58=String(++nativeSerial51);
      modal=null;render();
      try{if(a==='nativeRestoreLocal59')window.ForjaFolders.readLocalGameData(JSON.stringify(data),restoreRequest58);else window.ForjaFolders.listGameVersions77(JSON.stringify(data),restoreRequest58)}catch(e){restoreRequest58='';restoreGame58=null;toast('Não foi possível ler a cópia.')}return
    }
    if(a.startsWith('nativeGameVersion77:')){
      const g=restoreGame58,i=Number(a.slice('nativeGameVersion77:'.length)),v=Number.isInteger(i)?gameVersions77[i]:null;
      if(restoreRequest58||nativeDataRequest55||!v||!g||selected!==g||!games.includes(g)||layoutTx14)return;
      const data=nativeGamePayload55(g,systems.find(s=>s.id===g.system),null);
      if(!data)return;
      gameVersions77=[];restoreConfig58=null;restoreRequest58=String(++nativeSerial51);modal=null;render();
      try{window.ForjaFolders.readSelectedGameVersion77(JSON.stringify(data),v.filename,restoreRequest58)}catch(e){restoreRequest58='';restoreGame58=null;toast('Não foi possível ler a versão.')}return
    }
    if(a==='nativeRestoreApply58'){
      const g=restoreGame58,c=restoreConfig58;
      if(!g||!c||selected!==g||!games.includes(g)||layoutTx14)return;
      const k='game:'+g.id;
      resetScope68(k,{preferences:prefs,configuration:V4.configs,mappings,styles:V4.controlStyles,combos:V4.combos,activeProfiles:V4.activeProfiles});
      for(const [dest,src] of [[prefs,c.preferences],[V4.configs,c.configuration],[mappings,c.mappings],[V4.controlStyles,c.controlStyles]])Object.assign(dest,src);
      V4.combos[k]=c.combos;
      restoreGame58=null;restoreConfig58=null;save();modal=null;render();toast('Configuração do jogo restaurada.');return
    }
    if(a==='exportGamePC'){
      if(nativeDataRequest55){toast('Exportação em andamento.');return}
      const g=selected,sys=systems.find(s=>s.id===g?.system);
      if(!g||g.demo||!sys){toast('Selecione um jogo real.');return}
      const confs=gameData21(g).find(n=>n.key==='confs')||gameData21(g)[0];
      const config=confs.children().find(n=>n.name==='config.json')?.data;
      nativeDataPending55=nativeGamePayload55(g,sys,config);
      dlg10('Exportar configuração do jogo',note10('Salvar uma nova cópia na pasta de dados individuais do jogo em .Forja. Nenhum arquivo anterior será substituído.'),'<button data-act="dismiss">Cancelar</button><button data-act="nativeRestore58">Restaurar cópia</button><button data-act="nativeDataConfirm55">Salvar no Forja</button>');return
    }
    if(a==='nativeDataConfirm55'){
      if(!nativeDataPending55||nativeDataRequest55)return;
      const payload=JSON.stringify(nativeDataPending55);nativeDataPending55=null;
      nativeDataRequest55=String(++nativeSerial51);modal=null;render();
      try{window.ForjaFolders.exportGameData(payload,nativeDataRequest55)}catch(e){nativeDataRequest55='';toast('Não foi possível exportar a configuração.')}return
    }
    if(a.startsWith('nativeScanPassword87:')){
      const row=scanRetry87[Number(a.split(':')[1])];if(!row||scanRequest53||extractRequest61||copyRequest62)return;
      scanOnly87=row;
      dlg10('Inspecionar compactado',note10(row.name)+note10('Informe a senha para tentar reconhecer este arquivo. A senha não será salva.')+'<input class="input" id="scanPassword87" type="password" maxlength="256" autocomplete="off" placeholder="Senha">','<button data-act="nativeScanPasswordCancel87">Cancelar</button><button data-act="nativeScanPasswordConfirm87">Inspecionar</button>');return
    }
    if(a==='nativeScanPasswordCancel87'){scanOnly87=null;modal=null;render();return}
    if(a==='nativeScanPasswordConfirm87'){
      const row=scanOnly87,sys=systems.find(x=>x.id===row?.system),input=document.getElementById('scanPassword87');
      if(!sys||!input||scanRequest53||extractRequest61||copyRequest62||storageRequest89||generalBusy78||generalRequest67)return;
      const secret=input.value;input.value='';
      const config=[{id:sys.id,brand:sys.brand==='Celular antigo'?'Celular':sys.brand,folder:sys.id==='html5'?'HTML5 - JavaScript':safeName21(sys.name),onlyUri87:row.uri}];
      autoTarget57='';scanRequest53=String(++nativeSerial51);modal=null;render();
      try{armScan107(scanRequest53);progress106('Inspecionando compactado…');window.ForjaFolders.scanGamesProtected87(JSON.stringify(config),scanRequest53,secret)}catch(e){stopScan107('Não foi possível inspecionar.')}return
    }
    if(a==='nativeScanExtractConfirm82'){extractQueue82=extractionQueue82(scanCandidates53);act('nativeScanImport53');nextExtraction82();return}
    if(a==='nativeScanImport53'||a==='nativeScanExtract82'){
      if(a==='nativeScanExtract82'){dlg10('Adicionar e extrair compactados',note10('Extrair automaticamente os novos compactados reconhecidos, um por vez, na memória interna? Os compactados serão preservados. A fila pausa ao sair da biblioteca e para ao cancelar ou em caso de falha.'),'<button data-act="dismiss">Cancelar</button><button data-act="nativeScanExtractConfirm82">Adicionar e extrair</button>');return}
      let n=0,u=0,conflicts=0;
      for(const g of uniqueImports109(games,scanCandidates53)){delete prefs['skipAuto.'+g.id];games.push(g);n++}
      const current109=new Set(games),blocked=new Set();
      for(const {record,patch} of scanUpdates54)if(current109.has(record)){
        if(patch.id&&!alias106(record,patch.id,patch)){blocked.add(record);conflicts++;continue}
        Object.assign(record,patch);u++;
      }
      for(const g of [...scanCandidates53,...scanUpdates54.map(x=>x.record)])if(!blocked.has(g))sync106(g,false);
      scanCandidates53=[];scanUpdates54=[];save();modal=null;render();toast(n+' adicionado(s) · '+u+' atualizado(s)'+(conflicts?' · '+conflicts+' conflito(s) preservado(s)':''));if(libraryScanAfter109){libraryScanAfter109=false;setTimeout(()=>startLibrary109(),300);}return
    }
    if(a==='pickfolder'&&page!=='browser'){
      dlg10('Escanear pasta',note10('Buscar jogos nas pastas de consoles da .Forja autorizada no gerenciador de arquivos. A busca manual inspeciona até 64 arquivos ZIP, RAR ou 7z, conforme o espaço e os limites de leitura disponíveis. A extração é oferecida após a confirmação; nenhum original será modificado.'),'<button data-act="dismiss">Cancelar</button><button data-act="nativeScanConfirm53">Escanear</button>');return
    }
    if(a==='nativeScanConfirm53'){startNativeScan53();return}
    if(page==='browser'&&a==='nativeNew52'){
      if(!nativeWriteReady52())return;
      dlg10('Nova pasta','<input class="input" id="nativeFolderName52" type="text" maxlength="120" placeholder="Nome da pasta">','<button data-act="dismiss">Cancelar</button><button data-act="nativeCreate52">Criar</button>');return
    }
    if(page==='browser'&&a==='nativeCreate52'){
      if(!nativeWriteReady52())return;
      const name=document.getElementById('nativeFolderName52')?.value.trim()||'';
      if(!name||name==='.'||name==='..'||/[\\/:*?"<>|\u0000-\u001f]/.test(name)){toast('Nome inválido.');return}
      const key=folderPath21[folderPath21.length-1]||'';
      modal=null;nativeWriting52=true;render();
      try{window.ForjaFolders.createFolder(key,name)}catch(e){window.ForjaNativeFolderWrite(key,'','Não foi possível criar a pasta.')}return
    }
    if(page==='browser'&&a==='nativeInit52'){
      if(!nativeWriteReady52())return;
      if(nativeFolders51.get('')?.name?.toLowerCase()!=='.forja'){toast('Selecione a pasta .Forja primeiro.');return}
      dlg10('Preparar estrutura do Forja',note10('Criar as pastas dos fabricantes, consoles, dados e capturas que ainda não existem? Nenhum arquivo será apagado ou substituído.'),'<button data-act="dismiss">Cancelar</button><button data-act="nativeInitConfirm52">Criar</button>');return
    }
    if(page==='browser'&&a==='nativeInitConfirm52'){
      if(!nativeWriteReady52())return;
      const aliases={'Sony':'Sony','Celular antigo':'Celular'};
      const groups=platformGroups17().map(([name,ss])=>({name:aliases[name]||name,consoles:ss.map(s=>s.id==='html5'?'HTML5 - JavaScript':safeName21(s.name))}));
      modal=null;nativeWriting52=true;render();
      try{window.ForjaFolders.initialize(JSON.stringify(groups))}catch(e){window.ForjaNativeFolderWrite('','','Não foi possível preparar a estrutura.')}return
    }
    if(page==='browser'&&a==='pickfolder'){modal=null;nativeFolderError51='';render();window.ForjaFolders.choose();return}
    if(page==='browser'&&a==='nativeRefresh51'){modal=null;const key=folderPath21[folderPath21.length-1]||'';nativeFolders51.delete(key);nativeFolderError51='';render();return}
    if(page==='browser'&&a.startsWith('folderOpen21:')){
      const n=folderNodes21[Number(a.split(':')[1])];
      if(n?.native51){
        const r=n.native51;let body=note10('Arquivo real do dispositivo')+note10('Tipo: '+(r.mime||'Desconhecido'))+note10('Tamanho: '+(r.size==null?'Não informado':Number(r.size).toLocaleString('pt-BR')+' bytes'))+(r.modified?note10('Modificação: '+new Date(r.modified).toLocaleString('pt-BR')):'');
        dlg10(n.name,body,'<button data-act="dismiss">Fechar</button>');return;
      }
    }
    nativeAct51(a);
  };
}
// BEGIN VN native launch request
function vnPayload102(g,engine,includePersistent=true){
  if(!g||g.demo||g.system!=='vn'||typeof g.sourceUri53!=='string'||!g.sourceUri53||g.id!=='saf53:vn:'+g.sourceUri53)return {error:'Escolha o jogo manualmente ou escaneie o armazenamento.'};
  const choice=engine==='Ren’Py 7'?'7':engine==='Ren’Py 8'?'8':'auto';
  const data={gameId:g.id,system:'vn',uri:g.sourceUri53,engine:choice,...(includePersistent&&g.system==='vn'?{persistentId106:ensurePersistent106(g)}:{})};
  if(g.archiveMember60||g.extractedRoot61){
    if(!g.extractedRoot61)return {extract:true,error:'Extraia o compactado na memória interna ou no cartão SD antes de jogar.'};
    if(!g.archiveMember60||g.extractedEntry61!==g.archiveMember60||g.extractedUri64!==g.sourceUri53||
       !Number.isSafeInteger(g.extractedSourceSize64)||g.extractedSourceSize64<0||
       !Number.isSafeInteger(g.extractedSourceModified64)||g.extractedSourceModified64<0||
       (g.size>0&&g.extractedSourceSize64>0&&g.size!==g.extractedSourceSize64)||
       (g.archiveModified64>0&&g.extractedSourceModified64>0&&g.archiveModified64!==g.extractedSourceModified64))
       return {error:'A cópia registrada não corresponde ao jogo. Verifique a extração.'};
    return {...data,root:g.extractedRoot61,member:g.extractedEntry61,archiveSize:g.extractedSourceSize64,archiveModified:g.extractedSourceModified64};
  }
  return data;
}
// END VN native launch request
// BEGIN RPG Maker native launch request
function rpgPayload113(g){
  if(!g||g.demo||g.system!=='rpgm'||typeof g.sourceUri53!=='string'||!g.sourceUri53||g.id!=='saf53:rpgm:'+g.sourceUri53)return {error:'Localize o jogo RPG Maker na pasta .Forja.'};
  // Apply the same verified extraction contract as VN, retaining RPG identity.
  const source={...g,system:'vn',id:'saf53:vn:'+g.sourceUri53,persistentId106:''};
  const payload=vnPayload102(source,'',false);
  if(payload.error)return payload;
  return {...payload,system:'rpgm',gameId:g.id,persistentId106:ensurePersistent106(g),name:String(g.name||'RPG Maker').slice(0,256)};
}
// END RPG Maker native launch request
// BEGIN VN launcher control defaults
function keyboardPreference117(store,chain){
  for(const scope of chain){
    const key=scope+'|Controles de PC|',mode=store[key+'Modo do teclado'];
    if(mode==='Teclado do aparelho')return 'android';
    if(mode==='Teclado Forja automático')return 'auto';
    if(mode==='Teclado Forja manual')return 'manual';
    if(store[key+'Usar teclado Forja sempre']===false)return 'android';
    if(store[key+'Abrir teclado automaticamente']!==undefined)return store[key+'Abrir teclado automaticamente']?'auto':'manual';
    if(store[key+'Usar teclado Forja sempre']===true)return 'manual';
  }
  return 'manual';
}
function gamePortrait(g,prefs){
  const key='|Vídeo|Orientação da tela';
  return (prefs['game:'+g.id+key]??prefs['console:'+g.system+key]??prefs['global'+key])==='Retrato';
}
function vnControlDefaults104(g,prefs,configs,styles,layouts,system='vn'){
  const chain=['game:'+g.id,'console:'+system,'global'],get=(page,name,fallback)=>{
    for(const scope of chain){const v=prefs[scope+'|'+page+'|'+name];if(v!==undefined)return v}return fallback;
  };
  const out={'controls.color':get('Aparência dos controles','Estilo de botões','Branco')==='Dourado'?'gold':'white',
    'keyboard.mode':keyboardPreference117(prefs,chain),
    'keyboard.size':get('Controles de PC','Tamanho do teclado','Pequeno')==='Médio'?'medium':'small',
    'joystick.model':String(Math.max(1,Math.min(5,Math.round(Number(get('Aparência dos controles','Modelo de joystick','1'))||1))))};
  const directionalModel=get('Aparência dos controles','Modelo de direcional','');
  if(directionalModel!=='')out['cursor.model']=String(Math.max(1,Math.min(5,Math.round(Number(directionalModel)||1))));
  const aliases={'Forja':'forja','Menu':'forja','Captura':'capture','Captura de tela':'capture','↑':'up','↓':'down','←':'left','→':'right','OK':'ok','Enter':'ok','Escape':'back','Voltar':'back','Space':'advance','Avançar':'advance','Analógico 1':'stick','Joystick':'stick','Cursor':'stick','Ocultar':'hide','Teclado':'keyboard','Configurações':'settings','Salvar estado':'slots','Salvar rápido':'quick_save','Carregar rápido':'quick_load','Sair':'quit','Mostrar':'controls_show','Mostrar / ocultar controles':'controls_show','Ocultar controles':'controls_hide'};
  if(system==='ps1')Object.assign(aliases,{'×':'a','○':'b','□':'x','△':'y',Start:'start',Select:'select',L1:'l',R1:'r',L2:'l2',R2:'r2',L3:'l3',R3:'r3'});
  if(system==='n64')Object.assign(aliases,{A:'a',B:'b',Start:'start',Z:'z',L:'l',R:'r','C↑':'cu','C↓':'cd','C←':'cl','C→':'cr'});
  if(system==='nes'||system==='snes'||system==='gb'||system==='gbc'||system==='gba')Object.assign(aliases,{A:'a',B:'b',Start:'start',Select:'select'},system==='snes'?{X:'x',Y:'y',L:'l',R:'r'}:system==='gba'?{L:'l',R:'r'}:{});
  if(system==='rpgm')Object.assign(aliases,{'Z':'advance','X':'menu','Shift':'dash','Page Up':'pageup','Page Down':'pagedown','Q':'pageup','W':'pagedown'});
  let layout=null,appearance={};
  for(const scope of chain){
    if(prefs['layout.factory41.'+scope+'|'+system]==='factory')break;
    const k=scope+'|'+system,saved=configs['layout:'+k];
    if(Array.isArray(saved)){layout=saved;appearance=styles[k]||{};break}
  }
  if(!layout&&!chain.some(k=>prefs['layout.factory41.'+k+'|'+system]==='factory')&&Array.isArray(layouts[system]))layout=layouts[system];
  if(layout){
    const analog=layout.some(e=>Array.isArray(e)&&aliases[e[0]]==='stick');
    const digital=layout.some(e=>Array.isArray(e)&&['D-pad','↑','↓','←','→'].includes(e[0]));
    if(analog!==digital)out.joystick=String(analog);if((analog||digital)&&['nes','snes','n64','gb','gbc','gba','ps1',...(typeof classic158==='undefined'?[]:classic158)].includes(system)){out.joystick=String(analog);out['joystick.dual']=String(analog&&digital);}
    const assigned=new Set();
    const showToggle=layout.some(e=>Array.isArray(e)&&aliases[e[0]]==="controls_show");
    for(let i=0;i<Math.min(layout.length,128);i++){
      const e=layout[i];let id=Array.isArray(e)?aliases[e[0]]:null;
      if(id==="controls_hide"){if(showToggle)continue;id="controls_show";}
      if(!id||assigned.has(id)||!Number.isFinite(Number(e[1]))||!Number.isFinite(Number(e[2])))continue;
      assigned.add(id);
      if(id==="controls_show")out["button.v1.controls_show"]="default";
      const base='layout.v1.'+id+'.',st=appearance[i]||{};
      out[base+'x']=String(Math.max(0,Math.min(100,Number(e[1])))/100);
      out[base+'y']=String(Math.max(0,Math.min(100,Number(e[2])))/100);
      for(const [key,min,max] of [['size',40,200],['opacity',10,100]])if(st[key]!=null&&Number.isFinite(Number(st[key])))out[base+key]=String(Math.round(Math.max(min,Math.min(max,Number(st[key])))));
    }
  }
  return out;
}
// END VN launcher control defaults
// BEGIN VN launcher mapping projection
function vnMappings105(g,mappings,combos,universal,system='vn'){
  const chain=['game:'+g.id,'console:'+system,'global'];
  const keys=[96,97,99,100,102,103,104,105,109,108,106,107,19,20,21,22,110];
  const actions={'Enter':'confirm','OK':'confirm','Escape':'cancel','Voltar':'cancel','Space':'advance','Avançar':'advance','↑':'up','↓':'down','←':'left','→':'right'};
  const tools={'Menu do jogo':'forja.menu','Captura de tela':'forja.capture','Salvar rápido':'forja.quick_save','Carregar rápido':'forja.quick_load','Ocultar controles':'forja.controls_show','Mostrar':'forja.controls_show','Mostrar / ocultar controles':'forja.controls_show'};
  if(system==='ps1')Object.assign(actions,{'×':'a','○':'b','□':'x','△':'y',Start:'start',Select:'select',L1:'l',R1:'r',L2:'l2',R2:'r2',L3:'l3',R3:'r3'});
  if(system==='n64')Object.assign(actions,{A:'a',B:'b',Start:'start',Z:'z',L:'l',R:'r','C↑':'cu','C↓':'cd','C←':'cl','C→':'cr'});
  if(system==='nes'||system==='snes'||system==='gb'||system==='gbc'||system==='gba')Object.assign(actions,{A:'a',B:'b',Start:'start',Select:'select'},system==='snes'?{X:'x',Y:'y',L:'l',R:'r'}:system==='gba'?{L:'l',R:'r'}:{});
  if(system==='rpgm')Object.assign(actions,{'Z':'advance','X':'menu','Shift':'dash','Page Up':'pageup','Page Down':'pagedown','Q':'pageup','W':'pagedown'});
  if(['nes','snes','n64','gb','gbc','gba','ps1',...(typeof classic158==='undefined'?[]:classic158)].includes(system))for(const name of ['Enter','OK','Escape','Voltar','Space','Avançar'])delete actions[name];
  const out={},selected=new Map();
  function binding(name,player){
    if(player==='Jogador 1'&&universal?.active){
      const group=universal.byPlayer?.[player]||universal.values||{};
      if(Object.prototype.hasOwnProperty.call(group,name))return group[name];
    }
    for(const k of chain){const value=mappings[k+'|'+player+'|'+name];if(value!==undefined)return value}
    return undefined;
  }
  function command(name){
    for(const k of chain){
      const c=(Array.isArray(combos[k])?combos[k]:[]).find(x=>x?.target===name);
      if(!c)continue;
      if(!['Simultâneo','Sequencial (ordem estrita)','Misto'].includes(c.mode)||!Array.isArray(c.inputs)||c.inputs.length<2||c.inputs.length>6||c.inputs.some(x=>!actions[x]))return '';
      const joins=c.mode==='Misto'?c.joins:c.inputs.slice(1).map(()=>c.mode==='Simultâneo');
      if(!Array.isArray(joins)||joins.length!==c.inputs.length-1||joins.some(x=>typeof x!=='boolean'))return '';
      const stages=[[actions[c.inputs[0]]]];
      for(let i=1;i<c.inputs.length;i++){const action=actions[c.inputs[i]];if(joins[i-1]){if(!stages[stages.length-1].includes(action))stages[stages.length-1].push(action)}else stages.push([action])}
      if(c.mode==='Simultâneo')return stages[0].join(',');
      const gap=Math.max(60,Math.min(1000,Math.round(Number(c.delay)||80)));
      return 'seq.v1:'+stages.map(group=>'100/'+gap+'/'+group.join(',')).join(';');
    }
    return actions[name];
  }
  for(const [name,action] of [...Object.entries(actions),...Object.entries(tools)]){
    const v=binding(name,tools[name]?'Funções do emulador':'Jogador 1');
    if(v===undefined)continue;
    for(const raw of Array.isArray(v)?v:[v]){
      const match=/^button (\d{1,2})$/i.exec(String(raw));
      if(!match||Number(match[1])>=keys.length)continue;
      const index=Number(match[1]),val=tools[name]||command(name);
      // Conflicts and unsupported groups are explicit unbindings, never partial combos.
      if(selected.has(index)&&selected.get(index)!==val)selected.set(index,'');
      else selected.set(index,val);
    }
  }
  const defaults={0:'Enter',1:'Escape',12:'↑',13:'↓',14:'←',15:'→'};
  if(system==='ps1')Object.assign(defaults,{0:'×',1:'○',2:'□',3:'△',4:'L1',5:'R1',6:'L2',7:'R2',8:'Select',9:'Start',10:'L3',11:'R3'});
  if(system==='n64')Object.assign(defaults,{0:'A',1:'B',2:'C↓',3:'C↑',4:'L',5:'R',6:'Z',9:'Start',10:'C←',11:'C→'});
  if(['nes','snes','gb','gbc','gba'].includes(system))Object.assign(defaults,{0:'A',1:'B',8:'Select',9:'Start'},system==='snes'?{2:'X',3:'Y',4:'L',5:'R'}:system==='gba'?{4:'L',5:'R'}:{});
  for(const [index,name] of Object.entries(defaults)){
    if(selected.has(Number(index)))continue;
    if(binding(name,'Jogador 1')!==undefined)selected.set(Number(index),'');
  }
  for(const [index,value] of selected)out['pad.v1.standard:key:'+keys[index]]=value;
  const touch={'Enter':'ok','OK':'ok','Escape':'back','Voltar':'back','Space':'advance','Avançar':'advance','↑':'up','↓':'down','←':'left','→':'right'};
  if(system==='ps1')Object.assign(touch,{'×':'a','○':'b','□':'x','△':'y',Start:'start',Select:'select',L1:'l',R1:'r',L2:'l2',R2:'r2',L3:'l3',R3:'r3'});
  if(system==='n64')Object.assign(touch,{A:'a',B:'b',Start:'start',Z:'z',L:'l',R:'r','C↑':'cu','C↓':'cd','C←':'cl','C→':'cr'});
  if(system==='nes'||system==='snes'||system==='gb'||system==='gbc'||system==='gba')Object.assign(touch,{A:'a',B:'b',Start:'start',Select:'select'},system==='snes'?{X:'x',Y:'y',L:'l',R:'r'}:system==='gba'?{L:'l',R:'r'}:{});
  if(system==='rpgm')Object.assign(touch,{'Z':'advance','X':'menu','Shift':'dash','Page Up':'pageup','Page Down':'pagedown','Q':'pageup','W':'pagedown'});
  for(const [name,id] of Object.entries(touch)){
    const value=command(name);
    if(actions[name]&&value!==actions[name])out['button.v1.'+id]=value||'off';
  }
  return out;
}
// END VN launcher mapping projection
// BEGIN VN return control edits
function vnReturnEdits107(id,edits,prefs,configs,styles,layouts,factory,system='vn'){
  const scope='game:'+id,k=scope+'|'+system,chain=[scope,'console:'+system,'global'];
  let changed=false;
  const set=(key,value)=>{if(prefs[key]!==value){prefs[key]=value;changed=true}};
  if(edits['controls.color']==='gold'||edits['controls.color']==='white')set(scope+'|Aparência dos controles|Estilo de botões',edits['controls.color']==='gold'?'Dourado':'Branco');
  if(['android','manual','auto'].includes(edits['keyboard.mode'])){
    set(scope+'|Controles de PC|Modo do teclado',({android:'Teclado do aparelho',auto:'Teclado Forja automático',manual:'Teclado Forja manual'})[edits['keyboard.mode']]);
  }
  if(['small','medium'].includes(edits['keyboard.size']))set(scope+'|Controles de PC|Tamanho do teclado',edits['keyboard.size']==='medium'?'Médio':'Pequeno');
  if(/^[1-5]$/.test(String(edits['joystick.model'])))set(scope+'|Aparência dos controles|Modelo de joystick',String(edits['joystick.model']));
  const directionalKey=scope+'|Aparência dos controles|Modelo de direcional',directionalModel=String(edits['cursor.model']);
  if(/^[0-5]$/.test(directionalModel)){
    if(directionalModel==='0'){
      if(prefs[directionalKey]!==undefined){delete prefs[directionalKey];changed=true}
    }else set(directionalKey,directionalModel);
  }
  const fields=Object.keys(edits).filter(x=>/^layout\.v1\.[a-z_]+\.(x|y|size|opacity)$/.test(x));
  if(!fields.length)return changed;
  let source=null,sourceStyle={};
  for(const s of chain){
    if(prefs['layout.factory41.'+s+'|'+system]==='factory'){source=factory;break}
    if(Array.isArray(configs['layout:'+s+'|'+system])){source=configs['layout:'+s+'|'+system];sourceStyle=styles[s+'|'+system]||{};break}
  }
  source=source||layouts[system]||factory;
  if(!Array.isArray(source))return changed;
  const next=source.map(x=>[...x]),nextStyles=JSON.parse(JSON.stringify(sourceStyle));
  const aliases={forja:['Menu','Forja'],capture:['Captura','Captura de tela'],ok:['Enter','OK'],back:['Escape','Voltar'],advance:['Space','Avançar'],hide:['Ocultar'],keyboard:['Teclado'],settings:['Configurações'],slots:['Salvar estado'],quick_save:['Salvar rápido'],quick_load:['Carregar rápido'],quit:['Sair'],controls_show:['Mostrar / ocultar controles','Mostrar','Ocultar controles'],controls_hide:['Ocultar controles'],stick:['Analógico 1','Joystick','Cursor'],up:['↑'],down:['↓'],left:['←'],right:['→']};
  if(system==='rpgm')Object.assign(aliases,{advance:['Space','Avançar','Z'],menu:['X'],dash:['Shift'],pageup:['Page Up','Q'],pagedown:['Page Down','W']});
  let layoutChanged=false;
  for(const field of fields){
    const [, , id2,property]=field.split('.'),names=aliases[id2]||[],ix=next.findIndex(x=>names.includes(x[0])),n=Number(edits[field]);
    if(ix<0||!Number.isFinite(n))continue;
    if(property==='x'||property==='y'){
      if(n<0||n>1)continue;
      next[ix][property==='x'?1:2]=n*100;
    }else{
      if(n<(property==='size'?40:10)||n>(property==='size'?200:100))continue;
      (nextStyles[ix]??={})[property]=n;
    }
    layoutChanged=true;
  }
  if(layoutChanged){configs['layout:'+k]=next;styles[k]=nextStyles;prefs['layout.factory41.'+k]='saved';changed=true}
  return changed;
}
// END VN return control edits
// BEGIN VN performance projection
function vnPerformance108(g,prefs){
  const chain=['game:'+g.id,'console:vn','global'];
  function get(name,fallback){for(const scope of chain){const v=prefs[scope+'|Desempenho|'+name];if(v!==undefined)return v}return fallback}
  const preset=get('Predefinição','Padrão');
  if(preset==='Leve')return {fps:20,cache:64,predict:2};
  if(preset==='Alta')return {fps:60,cache:256,predict:32};
  if(preset==='Personalizado'){
    const frame=get('Limite de quadros','Automático'),eco=get('Memória econômica',true)===true;
    return {fps:frame==='30 FPS'?30:frame==='60 FPS'?60:0,cache:eco?64:0,predict:eco?2:-1};
  }
  return {fps:0,cache:0,predict:-1};
}
// END VN performance projection
// BEGIN VN persisted runtime performance
function vnRuntimePerformance112(g,prefs){
  const base=vnPerformance108(g,prefs),general=vnPerformance108({id:''},prefs),key='vn.performance112.'+g.id;
  const valid=(value)=>value&&[0,15,20,30,60].includes(value.fps)&&[0,64,128,160,256].includes(value.cache)&&[-1,0,2,8,16,32].includes(value.predict);
  const global=prefs['vn.performance112.general'],own=prefs[key],equal=(a,b)=>JSON.stringify(a)===JSON.stringify(b);
  let resolved=base;
  if(global&&equal(global.base,general)&&equal(base,general)&&valid(global.value))resolved=global.value;
  if(g.id&&own&&equal(own.base,base)&&valid(own.value))resolved=own.value;
  // Transition preference survives changes to the FPS/cache preset.
  const effects=g.id&&valid(own?.value)?own.value:valid(global?.value)?global.value:null;
  const transition=effects&&typeof effects.reduceTransitions==='boolean'?{reduceTransitions:effects.reduceTransitions}:{};
  if(resolved===base&&!['game:'+g.id,'console:vn','global'].some(scope=>prefs[scope+'|Desempenho|Predefinição']!==undefined))return {...base,...transition,automatic:true};
  return {...resolved,...transition};
}
function vnSaveRuntimePerformance112(g,edits,prefs){
  let changed=false;
  for(const scope of ['general','game']){
    const value=edits['performance.'+scope];
    if(!value||![0,15,20,30,60].includes(value.fps)||![0,64,128,160,256].includes(value.cache)||![-1,0,2,8,16,32].includes(value.predict))continue;
    const key='vn.performance112.'+(scope==='general'?'general':g.id);
    prefs[key]={base:vnPerformance108(scope==='general'?{id:''}:g,prefs),value:{fps:value.fps,cache:value.cache,predict:value.predict,reduceTransitions:value.reduceTransitions===true}};
    changed=true;
  }
  return changed;
}
// END VN persisted runtime performance
// BEGIN VN runtime metadata 109
function vnMetadata109(g,sha,title,version){
  if(!g||g.system!=='vn'||g.demo||g.sha106!==sha||!/^[a-f0-9]{64}$/.test(sha))return false;
  const valid=s=>validTitle118(s)&&!/[\u0000-\u001f\u007f-\u009f]/.test(s);
  let changed=false;
  if(!g.nameEdited&&valid(title)&&(g.name!==title.trim()||g.metadataOrigin!=='Metadados internos')){
    g.name=title.trim();g.metadataOrigin='Metadados internos';changed=true;
  }
  if(!g.versionEdited&&valid(version)&&g.version!==version.trim()){g.version=version.trim();changed=true;}
  return changed;
}
// END VN runtime metadata 109
if(window.ForjaFolders){
  window.ForjaVnMetadata109=(id,sha,title,version)=>{
    const g=games.find(x=>x.id===id);
    if(vnMetadata109(g,sha,title,version)){
      save();window.refreshExternal108?.(g);
      if(!modal&&!document.hidden)render();
    }
  };
  let vnPending102=null,vnSequence102=0;
  window.ForjaVnControlEdits107=function(id,edits){
    const g=games.find(x=>x.id===id&&x.system==='vn'&&!x.demo);
    if(!g||!edits||typeof edits!=='object')return;
    const factory=[['Captura',40,7,'menub'],['Menu',60,7,'menub'],['Teclado',15,7,'menub'],['Ocultar',85,7,'menub'],['D-pad',15,76,'pad'],['Enter',88,74,''],['Escape',76,85,''],['Space',50,91,'menub']];
    const performanceChanged=vnSaveRuntimePerformance112(g,edits,prefs);
    if(vnReturnEdits107(id,edits,prefs,V4.configs,V4.controlStyles,layouts,factory)||performanceChanged){save();render()}
  };
  window.ForjaRpgControlEdits107=function(id,edits){
    const g=games.find(x=>x.id===id&&x.system==='rpgm'&&!x.demo);
    if(!g||!edits||typeof edits!=='object')return;
    const factory=[['Captura',40,7,'menub'],['Menu',60,7,'menub'],['Teclado',15,7,'menub'],['Ocultar',85,7,'menub'],['D-pad',15,76,'pad'],['Enter',88,74,''],['Escape',76,85,''],['Space',50,91,'menub']];
    if(vnReturnEdits107(id,edits,prefs,V4.configs,V4.controlStyles,layouts,factory,'rpgm')){save();render()}
  };
  const beforeVnStart102=startGame,beforeVnAct102=act;
  function cancelVn102(){
    if(!vnPending102)return;
    const request=vnPending102.request;vnPending102=null;
    try{window.ForjaFolders.cancelVn102(request)}catch(e){}
  }
  window.ForjaVnResult102=function(request,result){
    if(!vnPending102||vnPending102.request!==request)return;
    const pending=vnPending102;vnPending102=null;
    if(modal?.type==='gameLoading'&&modal.request===request)modal=null;
    if(result?.launched===true){
      const g=games.find(x=>x.id===pending.id&&x.sourceUri53===pending.uri);
      if(g){g.last=Date.now();g.playCount=(Number(g.playCount)||0)+1;save()}
      render();
    }else{render();toast(result?.message||'Não foi possível abrir o motor VN.')}
  };
  function launchVn130(entry){
    const g=selected;
    if(!g||g.system!=='vn'||g.demo)return beforeVnStart102();
    if(vnPending102)return;
    const data=vnPayload102(g,preferredVnEngine(g,prefs));
    if(data.error){dlg10('Visual Novel',note10(data.error),data.extract?'<button data-act="dismiss">Cancelar</button><button data-act="nativeExtract61">Extrair compactado</button>':undefined);return}
    let available=false;
    try{available=window.ForjaFolders.vnRuntimeAvailable102()}catch(e){}
    if(!available){dlg10('Visual Novel',note10('O motor Ren’Py não está disponível nesta compilação.'));return}
    const controlPref=(name,fallback)=>prefs['game:'+g.id+'|Controles de PC|'+name]??prefs['console:vn|Controles de PC|'+name]??prefs['global|Controles de PC|'+name]??fallback;
    data.entry130=entry==='slots'||entry==='restart'?entry:'continue';
    data.showControls=!controlPref('Sem controles ativos por padrão',true);
    data.keyboardMode=keyboardPreference117(prefs,['game:'+g.id,'console:vn','global']);
    data.controlDefaults={...vnControlDefaults104(g,prefs,V4.configs,V4.controlStyles,layouts),...vnMappings105(g,mappings,V4.combos,F11.universal)};
    data.portrait=gamePortrait(g,prefs);
    data.performance=vnRuntimePerformance112(g,prefs);
    data.performanceGeneral=vnRuntimePerformance112({id:''},prefs);
    data.universal112=F11.universal?.active===true;
    const request=String(Date.now())+String(++vnSequence102);
    vnPending102={request,id:g.id,uri:g.sourceUri53};
    modal={type:'gameLoading',request};render();
    {Object.assign(data,{name:g.name,brand:'PC',console:'Visual Novel'});if(g.sha106)data.sha106=g.sha106}
    try{window.ForjaFolders.launchVn102(JSON.stringify(data),request)}
    catch(e){window.ForjaVnResult102(request,{launched:false,message:'Falha ao solicitar o motor VN.'})}
  }
  startGame=function(){return launchVn130('continue')};
  act=function(a){
    if(selected?.system==='vn'&&!selected.demo&&(a==='loadSlot'||a==='restartPc130'))
      return launchVn130(a==='loadSlot'?'slots':'restart');
    if(vnPending102&&(a==='dismiss'||a==='back'))cancelVn102();
    return beforeVnAct102(a);
  };
}
// BEGIN RPG Maker Android bridge
function rpgPerformance116(g,prefs){
  const scopes=['game:'+g.id,'console:rpgm','global'];
  const get=name=>{for(const scope of scopes){const v=prefs[scope+'|Desempenho|'+name];if(v!==undefined)return v}};
  const preset=get('Predefinição');
  if(!['Leve','Padrão','Alta','Personalizado'].includes(preset))return {fps:-1,classic:-1};
  if(preset==='Leve')return {fps:20,classic:0};
  if(preset==='Alta')return {fps:60,classic:4};
  if(preset==='Padrão')return {fps:0,classic:3};
  const limit=get('Limite de quadros'),skip=get('Frameskip'),eco=get('Memória econômica');
  return {fps:limit==='30 FPS'?30:limit==='60 FPS'?60:0,classic:5,skip:typeof skip==='string'&&skip!=='Desativado',smooth:eco===false,solid:false};
}
if(window.ForjaFolders){
  let rpgPending113=null,rpgSeq113=0;
  const oldStart113=startGame,oldAct113=act;
  window.ForjaRpgResult113=function(request,result){
    if(!rpgPending113||rpgPending113.request!==request)return;
    const pending=rpgPending113;rpgPending113=null;
    if(modal?.type==='gameLoading'&&modal.request===request)modal=null;
    if(result?.launched===true){
      const g=games.find(x=>x.id===pending.id&&x.sourceUri53===pending.uri);
      if(g){g.last=Date.now();g.playCount=(Number(g.playCount)||0)+1;save()}
      render();
    }else{render();toast(result?.message||'Não foi possível abrir o motor RPG Maker.')}
  };
  function launchRpg130(entry){
    const g=selected;
    if(!g||g.system!=='rpgm'||g.demo)return oldStart113();
    if(rpgPending113)return;
    const data=rpgPayload113(g);
    if(data.error){dlg10('RPG Maker',note10(data.error),data.extract?'<button data-act="dismiss">Cancelar</button><button data-act="nativeExtract61">Extrair compactado</button>':undefined);return}
    let available=false;try{available=window.ForjaFolders.rpgRuntimeAvailable113()}catch(e){}
    if(!available){dlg10('RPG Maker',note10('Os motores RPG Maker não estão disponíveis nesta compilação.'));return}
    const pref=(name,fallback)=>prefs['game:'+g.id+'|Controles de PC|'+name]??prefs['console:rpgm|Controles de PC|'+name]??prefs['global|Controles de PC|'+name]??fallback;
    data.entry130=entry==='slots'||entry==='restart'?entry:'continue';
    data.showControls=!pref('Sem controles ativos por padrão',true);
    data.controlDefaults={...vnControlDefaults104(g,prefs,V4.configs,V4.controlStyles,layouts,'rpgm'),...vnMappings105(g,mappings,V4.combos,F11.universal,'rpgm')};
    data.universal112=F11.universal?.active===true;
    data.portrait=gamePortrait(g,prefs);
    data.performance=rpgPerformance116(g,prefs);
    const request=String(Date.now())+String(++rpgSeq113);
    rpgPending113={request,id:g.id,uri:g.sourceUri53};
    modal={type:'gameLoading',request};render();
    {Object.assign(data,{name:g.name,brand:'PC',console:'RPG Maker',catalogue156:g.catalogue156});if(g.sha106)data.sha106=g.sha106}
    try{window.ForjaFolders.launchRpg113(JSON.stringify(data),request)}
    catch(e){window.ForjaRpgResult113(request,{launched:false,message:'Falha ao solicitar RPG Maker.'})}
  }
  startGame=function(){return launchRpg130('continue')};
  act=function(a){
    if(selected?.system==='rpgm'&&!selected.demo&&(a==='loadSlot'||a==='restartPc130'))
      return launchRpg130(a==='loadSlot'?'slots':'restart');
    if(rpgPending113&&(a==='dismiss'||a==='back')){
      const pending=rpgPending113;rpgPending113=null;
      try{window.ForjaFolders.cancelRpg113(pending.request)}catch(e){}
    }
    return oldAct113.apply(this,arguments);
  };
}
// END RPG Maker Android bridge
// BEGIN cartridge launch
function retroCartridge128(g){return !!(g&&!g.demo&&(['nes','snes','n64','gb','gbc','gba','ps1',...(typeof classic158==='undefined'?[]:classic158)].includes(g.system)||g.system==='psp'&&window.ForjaFolders?.pspAvailable146?.()))}
function retroRestartAction128(g){return window.ForjaFolders&&retroCartridge128(g)?'restartRetro128':window.ForjaFolders&&g&&!g.demo&&['vn','rpgm'].includes(g.system)?'restartPc130':'play'}
function cartridge105(g,prefs,configs,styles,layouts,mappings,combos,universal){
  const system=g.system,base='saf53:'+system+':'+g.sourceUri53;
  if(!g.sourceUri53||g.id!==base&&(!g.archiveMember60||g.id!==base+'\n'+g.archiveMember60))
    return {error:'Localize a ROM pela biblioteca do Forja.'};
  const payload=vnPayload102({...g,system:'vn',id:'saf53:vn:'+g.sourceUri53},'',false);
  if(payload.error)return payload;
  const controls={...vnControlDefaults104(g,prefs,configs,styles,layouts,system),...vnMappings105(g,mappings,combos,universal,system)};
  const preset=['game:'+g.id,'console:'+system,'global'].map(k=>prefs[k+'|Desempenho|Predefinição']).find(v=>v!==undefined);
  return {...payload,system,filename:g.filename,gameId:g.id,controls,universal:!!universal?.active,preset:preset==='Leve'?0:preset==='Alta'?2:1};
}
if(window.ForjaFolders){
  let pending=null,serial=0;
  const previous=startGame,previousAct=act;
  const cartridge=retroCartridge128;
  window.ForjaRetroResult105=function(request,ok,message,title){
    if(!pending||pending.request!==request)return;
    const g=games.find(x=>x.id===pending.id);
    pending=null;
    if(modal?.type==='gameLoading'&&modal.request===request)modal=null;
    if(ok&&g){
      g.last=Date.now();g.playCount=(Number(g.playCount)||0)+1;
      if(validTitle118(title)&&!g.nameEdited&&(g.metadataOrigin==='Nome do arquivo (alternativo)'||g.name===String(g.filename).replace(/\.[^.]+$/,''))){
        g.name=title;g.metadataOrigin='Metadados internos';
      }
      save();
    }
    render();if(!ok)toast(message);
  };
  function launch(g,slots,restart128=false){
    if(pending)return;
    if(g.system==='n64'&&window.ForjaFolders.n64Available106&&!window.ForjaFolders.n64Available106()){
      dlg10('Nintendo 64',note10('Este aparelho precisa do núcleo N64 para sua arquitetura e OpenGL ES 3.0.'));return;
    }
    const data=cartridge105(g,prefs,V4.configs,V4.controlStyles,layouts,mappings,V4.combos,F11.universal);
    if(data.error){dlg10(g.system.toUpperCase(),note10(data.error),data.extract?'<button data-act="dismiss">Cancelar</button><button data-act="nativeExtract61">Extrair compactado</button>':undefined);return}
    const request=String(Date.now())+String(++serial);
    pending={request,id:g.id};modal={type:'gameLoading',request};render();
    try{window.ForjaFolders.launchRetro105(JSON.stringify({...data,catalogue156:g.catalogue156,sha106:g.sha106||undefined,name:g.name,slots,restart128:restart128&&!slots,brand:systems.find(s=>s.id===g.system).brand,console:safeName21(systems.find(s=>s.id===g.system).name)}),request)}
    catch(e){window.ForjaRetroResult105(request,false,'Motor indisponível nesta instalação.')}
  }
  startGame=function(){
    if(cartridge(selected)||selected?.system==='j2me'&&!selected.demo)return launch(selected,false);
    if(selected&&!selected.demo&&!['vn','rpgm','android'].includes(selected.system)){
      dlg10('Console',note10('Este console ainda não possui motor integrado.'));return;
    }
    return previous.apply(this,arguments);
  };
  act=function(a){
    if(a==='choosePsBios115'&&selected?.system==='ps1')return window.ForjaFolders.choosePsBios115(selected.id);
    if(a==='restartRetro128'){
      if(!pending&&cartridge(selected)){
        const action='restartRetroYes128:'+selected.id;
        show('confirm',{title:'Reiniciar '+selected.name+'?',message:'A partida será iniciada novamente. A continuidade anterior será arquivada; os saves nativos e slots serão mantidos.',action});
      }
      return;
    }
    if(a.startsWith('restartRetroYes128:')){
      // A confirmation belongs to the actual selected game. A stale callback
      // or a direct invocation without its dialog cannot trigger a restart.
      if(!pending&&cartridge(selected)&&modal?.type==='confirm'&&modal.action===a&&
        a==='restartRetroYes128:'+selected.id&&games.some(g=>g.id===selected.id))return launch(selected,false,true);
      return;
    }
    if(cartridge(selected)&&a==='loadSlot')return launch(selected,true);
    if(pending&&(a==='back'||a==='dismiss')){
      window.ForjaFolders.cancelRetro105(pending.request);pending=null;
    }
    return previousAct.apply(this,arguments);
  };
}
// END cartridge launch

for(const key of Object.keys(prefs)){
  if(key.endsWith('|Controles de PC|Usar teclado Forja sempre')||key.endsWith('|Controles de PC|Abrir teclado automaticamente')){
    const scope=key.split('|Controles de PC|')[0],target=scope+'|Controles de PC|Modo do teclado';
    if(prefs[target]===undefined)prefs[target]=({android:'Teclado do aparelho',auto:'Teclado Forja automático',manual:'Teclado Forja manual'})[keyboardPreference117(prefs,[scope])];
  }
}
const settings117=settings;
settings=function(){
  let html=settings117();
  if(page==='Controles'&&(scope4==='global'||isPC10())&&!html.includes('page:Controles de PC')){
    const mode=prefValue4('Modo do teclado','Teclado Forja manual','Controles de PC');
    const entry=group('Entrada de PC',item('Ativar teclado','key',mode,'page:Controles de PC',I('chev')));
    html=html.replace('<div class="group-title">',entry+'<div class="group-title">');
  }
  return html;
};
function translationRequest(g,action,prefs){
  if(!g||g.demo||!['vn','rpgm'].includes(g.system)||!g.sourceUri53||g.id!=='saf53:'+g.system+':'+g.sourceUri53)
    return {error:'Escolha um jogo da biblioteca'};
  const data=action==='extract'?(g.system==='vn'?vnPayload102(g,preferredVnEngine(g,prefs)):rpgPayload113(g)):
    {gameId:g.id,system:g.system,uri:g.sourceUri53,persistentId106:ensurePersistent106(g)};
  if(data.error)return data;
  // The catalog can outlive a temporary workspace, but external persistence
  // must retain the same native identity and the canonical platform folder.
  return {...data,name:String(g.name||g.filename||'Jogo').slice(0,256),brand:'PC',console:g.system==='vn'?'Visual Novel':'RPG Maker',...(g.sha106?{sha106:g.sha106}:{})};
}
if(window.ForjaFolders&&typeof window.ForjaFolders.translation117==='function'){
  translationPage10=function(){
    const valid=selected&&['vn','rpgm'].includes(selected.system)&&!selected.demo;
    return '<main class="prefs">'+group('Central de tradução',valid?item('Preparar textos do jogo','folder','Catálogo protegido por IDs','tr117:extract')+item('Exportar ZIP para IA','upload','Salvar no Forja ou escolher pasta','tr117:export')+item('Exportar textos pendentes','upload','Somente textos ainda sem tradução','tr117:missing')+item('Copiar comando para IA','key','','tr117:prompt')+item('Importar tradução','download','ZIP completo ou parcial','tr117:import')+item('Gerenciar tradução','settings','Progresso e edição manual','tr117:manage')+item('Ativar/desativar tradução','check','Preserva o original e a tradução','tr117:toggle')+item('Tradução offline','chip','Modelos locais','tr117:offline'):note10('Escolha um jogo VN ou RPG Maker da biblioteca.'))+'</main>';
  };
  const act117=act;
  act=function(a){
    if(typeof a==='string'&&a.startsWith('tr117:')){
      const payload=translationRequest(selected,a.slice(6),prefs);
      if(!payload||payload.error){toast(payload?.error||'Escolha um jogo da biblioteca');return}
      try{window.ForjaFolders.translation117(JSON.stringify(payload),a.slice(6))}catch(e){toast('Ferramenta indisponível')}
      return;
    }
    return act117.apply(this,arguments);
  };
}
// Preparation is cancellable with Android Back, without an intermediate dialog.
const renderBeforeLoading=renderModal;
renderModal=function(){
  document.querySelector('#game-loading')?.remove();
  if(modal?.type!=='gameLoading')return renderBeforeLoading();
  document.querySelector('.shade')?.remove();
  const loading=document.createElement('div');
  loading.id='game-loading';loading.setAttribute('role','status');
  loading.style.cssText='position:fixed;inset:0;z-index:2147483646;display:flex;flex-direction:column;align-items:center;justify-content:center;gap:16px;background:#191919;color:#d7b66d';
  loading.innerHTML='<img src="assets/logos/forja-wordmark.svg" alt="Forja" style="width:min(48vw,220px)"><div>Carregando jogo…</div><progress style="accent-color:#d7b66d"></progress>';
  document.body.appendChild(loading);
};
const rootAct109=act,rootBack109=back;
act=function(a){if(!rootMigrationBusy109)return rootAct109.apply(this,arguments)};
back=function(){if(!rootMigrationBusy109)return rootBack109.apply(this,arguments)};
const theme156=document.createElement("link");theme156.rel="stylesheet";theme156.href="/library156.css";document.head.appendChild(theme156);
// Group rendered controls only. Setting names, action IDs and stored indices
// remain owned by the existing per-scope settings and profile implementations.
function organize156(container,groups,rows,anchor){
  for(const [heading,belongs] of groups){
    const section=rows.filter(el=>belongs(el.dataset.act||'',el.querySelector('strong')?.textContent||''));
    if(!section.length)continue;
    const title=document.createElement('h3');title.className='group-title';title.textContent=heading;
    container.insertBefore(title,anchor);
    for(const el of section){container.insertBefore(el,anchor);rows.splice(rows.indexOf(el),1)}
  }
}
function organizeSettings156(main){
  if(!main||main.dataset.arranged)return;
  main.dataset.arranged='true';
  const caption=main.querySelector('.scope-label');
  if(caption){
    const label=scope4==='global'?'Geral · padrão para todos os jogos':scopeLabel4()+(scope4==='game'?' · padrão do console se não definido':' · padrão geral se não definido');
    caption.textContent=label;
    caption.title=label;
    app.querySelector('.scope24')?.setAttribute('aria-label',label);
  }
  if(!['Configurações','Controles','Configurações do jogo','Configurações do núcleo'].includes(page))return;
  const children=[...main.children],rows=children.filter(el=>el.matches('.pref'));
  if(!rows.length)return;
  const heading=t=>(a,name)=>t.test(name);
  const settings=[
    ['Interface',heading(/Aparência|Galeria|Modo TV|Idioma|Nome do jogador/)],
    ['Emulação',heading(/Desempenho|Vídeo|Áudio|Sistema|Motor|Salvamento|Velocidade/)],
    ['Controles',heading(/Controles|Perfil|Layout|Mapeamento|Combos/)],
    ['Biblioteca e dados',heading(/Biblioteca|dados|arquivos|pastas|Tradução|Backup/i)],
    ['Recursos avançados',heading(/Rede|Ferramentas|Plugin|Diagnóstico|Cheats/)],
    ['Personalização',heading(/individual|Herdar|padrão/)],
    ['Outras opções',()=>true]];
  const controls=[
    ['Layout e aparência',heading(/layout|aparência|modelo|ocultar/i)],
    ['Perfis',heading(/perfil|perfis|padrão/i)],
    ['Comandos e mapeamento',heading(/analógico|combo|mapear|controle físico|funções/i)],
    ['Outras ferramentas',()=>true]];
  // Leave custom groups (e.g. keyboard settings, raw switches and notes) intact.
  const movable=children.filter(el=>el.matches('.group-title')&&el.nextElementSibling?.matches('.pref'));
  if(!movable.length)return;
  const stop=children.find(el=>el.classList.contains('pending156'))||null;
  for(const el of movable)el.remove();
  organize156(main,page==='Controles'?controls:settings,rows,stop);
}
const render156=render;
render=function(){
  const result=render156.apply(this,arguments);
  if(!inGame15()){
    const main=app.querySelector(':scope > main');
    if(main){
      main.dataset.view=page;
      if(main.matches('.prefs'))organizeSettings156(main);
    }
    if(searching&&librarySection18()){
      const field=$('#search');
      if(field&&!$('#filters156')){
        field.placeholder=gameArea43()?'Nome, gênero, estúdio ou #tag':'Plataforma ou #tag';
        field.insertAdjacentHTML('afterend','<button id="filters156" data-act="filters156" aria-label="Filtrar por tags">'+I('filter')+'</button>');
      }
    }
  }
  return result;
};
const modal156=renderModal;
renderModal=function(){
  modal156();
  const dlg=$('.dialog');
  if(!dlg||!modal)return;
  dlg.setAttribute('role','dialog');dlg.setAttribute('aria-modal','true');
  if(modal.type!=='game'||!selected||dlg.dataset.grouped)return;
  dlg.dataset.grouped='true';
  const foot=dlg.querySelector('.dialog-actions');
  const tags=tags156(metadata156(selected));
  if(tags.length)dlg.querySelector('h2')?.insertAdjacentHTML('afterend','<div class="tags156">'+tags.map(t=>'<span>#'+esc(t)+'</span>').join('')+'</div>');
  organize156(dlg,[
    ['Jogar',a=>['resumeSelected38','play','loadSlot','restartSelected128','restart128'].includes(a)||a.toLowerCase().includes('restart')],
    ['Personalizar',a=>['editPC','favorite','page:Configurações do jogo','gameOptions'].includes(a)],
    ['Informações',a=>['details','refreshGame109'].includes(a)],
    ['Arquivos e dados',a=>a!=='removegame'],
    ['Biblioteca',()=>true]
  ],[...dlg.querySelectorAll(':scope > .pref')],foot);
};
const action156=act;
act=function(a){
  if(rootMigrationBusy109)return;
  if(a==='viewmenu'&&librarySection18()&&!gameArea43())return;
  if(a==='filters156'){filter156();return}
  if(a==='apply156'||a==='clear156'){
    if(!gameArea43())homeJump17('Todos');
    searching=true;
    search=a==='clear156'?'':[...document.querySelectorAll('.fields156 select:not(#combine156)')].map(n=>n.value).filter(Boolean).map(v=>'#'+v).join($('#combine156').value);
    modal=null;render();return;
  }
  if(a==='pcImportSave'&&$('#year156')){
    for(const key of ['developers','genres']){
      const v=$('#'+key+'156').value.split(/[;\n]/).map(s=>s.trim()).filter(Boolean);
      if(v.length>24||v.some(s=>s.length>64)){toast('Use até 24 nomes por campo, com até 64 caracteres cada.');return}
      if(v.some(s=>/[#|]/.test(s))){toast('Reserve # e | para a pesquisa por tags.');return}
    }
  }
  return action156.apply(this,arguments);
};
loadAssets29();
initCovers38();
render();
}catch(e){console.error('Forja initialization:',e);const n=document.querySelector('#startup-status');if(n)n.textContent='Falha ao iniciar: '+e.message;else{const x=document.createElement('div');x.style.padding='16px';x.textContent='Falha ao iniciar: '+e.message;document.body.appendChild(x)}}
})();

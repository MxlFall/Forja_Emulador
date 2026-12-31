// Run from the repository root. Serve only local APK assets to a disposable
// browser context. The harness is injected in memory, never packaged.
const {chromium}=require('playwright-core'),fs=require("fs"),path=require("path");
(async()=>{
const br=await chromium.launch({executablePath:process.env.CHROMIUM||'/usr/bin/chromium',args:['--no-sandbox','--disable-dev-shm-usage']});
try{
let page=await br.newPage({viewport:{width:390,height:810},isMobile:true,hasTouch:true})
const errors=[];page.on('pageerror',e=>errors.push(e.message));page.on('console',m=>{if(m.type()=='error')console.log(m.text().slice(0,160))});
await page.route('**/*',async r=>{const file=path.join('app/src/main/assets',decodeURIComponent(new URL(r.request().url()).pathname));
if(!fs.existsSync(file))return r.abort();
if(file.endsWith('forja-start.js'))return r.fulfill({contentType:'application/javascript',body:fs.readFileSync(process.env.TEST_LAUNCHER||file,'utf8').replace(/loadAssets29\(\);\s*initCovers38\(\);/,`window.run156=(command)=>eval(command);loadAssets29();\ninitCovers38();`)})
return r.fulfill({path:file})});
await page.goto('http://localhost/index.html');
let run=s=>page.evaluate(s=>window.run156(s),s);
let snap=async(n)=>{await page.waitForTimeout(140);await page.screenshot({path:path.resolve(process.argv[2]||'/tmp/forja-')+n+'.png'}); console.log(n,(await page.locator("body").innerText()).replace(/\n/g,' ').slice(0,138))};
await snap('home');await run(`games.splice(0,games.length,...['psp','ps1','n64','vn','rpgm'].map((system,i)=>({system,id:'g'+i,name:['Teste portátil','Corrida','Aventura','Uma história','O castelo'][i],filename:'Jogo.iso',size:2048,version:'1.0'})));selected=games[0];tab='Consoles';render()`);await snap('consoles');
const assert=require("node:assert/strict");
const click=a=>page.locator('[data-act="'+a+'"]').first().click({timeout:7500});
const grid=async count=>{
  await page.waitForSelector('.dark156');
  const result=await page.evaluate(async()=>{
    const root=document.querySelector('.dark156');
    await Promise.all([...root.querySelectorAll("img")].map(el=>el.decode()));
    return [getComputedStyle(root).gridTemplateColumns.split(' ').length,...[...root.querySelectorAll('.face156')].map(el=>{
      const rect=el.getBoundingClientRect(),style=getComputedStyle(el);
      if(el.tagName==='IMG'&&(el.naturalWidth!==640||el.naturalHeight!==360||style.filter!=='none'||style.objectFit!=='contain'))return false;
      return Math.abs(rect.height-rect.width*9/16)<1&&style.borderRadius==='12px'&&el.nextElementSibling.getBoundingClientRect().top>=rect.bottom-1&&el.scrollWidth<=el.clientWidth+1&&el.scrollHeight<=el.clientHeight+1;
    })];
  });
  assert.deepEqual(result,[2,...Array(count).fill(true)]);
};
await run("homeJump17('Início')");
for(const name of await run("[...Object.keys(artwork156),'Mattel']")){
  await grid(14);await click("manufacturer:"+name);
  await grid(await run("systems.filter(s=>group156(s.brand)===manufacturer).length"));
  if(name==='Celular'){
    await snap('celular');
    await click('category:android');assert.equal(await run("category"),'android');
  }
  await run("homeJump17('Início')");
}
await run("homeJump17('Consoles');games.pop();render()");await grid(4);
await run("homeJump17('Início');act('search')");
await page.fill('#search','Celular');await grid(1);
await run("homeJump17('Início');games.push({id:'g4',system:'rpgm',name:'O castelo',filename:'Game.exe'});render()");
await grid(14);
await page.locator('[data-act="manufacturer:Sharp"]').scrollIntoViewIfNeeded();
await snap('last');
await run("games[0].originalPlayers156=2");
await click('manufacturer:Sony');await click('category:psp');await click('game:g0');await click('editPC');
assert.equal(await page.locator('#players156 option').count(),3);
await page.click('#adjustPlayers156');
assert.equal(await page.locator('#players156 option').count(),17);
await page.selectOption('#year156','2009');await page.selectOption('#players156','2');
await page.fill('#developers156','Estúdio A; Studio B');await page.fill('#genres156','Ação; RPG');
await page.locator('#genres156').scrollIntoViewIfNeeded();await snap('edit');
await click("pcImportSave");
assert.equal(await run("games[0].catalogue156.year"),2009);
await snap("game");
await run("homeJump17('Início');act('search')");
await page.fill('#search','#Ação');
assert.deepEqual(await run("visibleGames43().map(g=>g.id)"),['g0']);
await run("homeJump17('Todos');act('search')");
await page.fill('#search','#acao #2009');
assert.deepEqual(await run("visibleGames43().map(g=>g.id)"),['g0']);
await click("filters156");await page.selectOption("#systemFilter156","PlayStation");
await click("apply156");assert.deepEqual(await run("visibleGames43().map(g=>g.id)"),['g1']);
for(const mode of ['Lista pequena','Grade grande']){
  await run("homeJump17('Todos');prefs['view.default106']='"+mode+"';prefs['cover.shape.default106']='1x1';prefs['view.home:Início']='Lista média';prefs['view.home:Consoles']='Grade pequena';save()");
  await page.reload();await page.waitForFunction(()=>typeof run156==='function');
  await run("homeJump17('Início')");await grid(14);
  assert.equal(await run("games[0].catalogue156.developers[1]"),"Studio B");
  assert.equal(await run("menu18().includes('viewmenu')"),false);
  await run("homeJump17('Todos')");assert.equal(await run("viewMode()"),mode);
}
for(const [width,height] of [[320,570],[854,390],[640,320],[1024,768],[390,810]]){
  await page.setViewportSize({width,height});
  await run("homeJump17('Todos');act('navProfiles17')");
  if(width===390||width===640)await snap('profiles'+width);
  for(const theme of ['Claro','Preto','Cinza','Escuro','Dourado']){
    await run("prefs['global|Aparência|Tema']='"+theme+"';homeJump17('Início')");await grid(14);
    if(theme==='Dourado')await snap('home'+width);
    await run("homeJump17('Consoles')");await grid(5);
    await run("act('navSettings17')");
    assert.equal(await page.evaluate(()=>document.querySelector('main').scrollWidth<=document.querySelector('main').clientWidth+1),true);
    if(theme==='Claro')await snap('settings'+width);
    if(theme==='Dourado'&&width===390)await snap('final-settings');
  }
  await run("homeJump17('Todos');act('game:g0');act('editPC')");
  await page.locator('#year156').scrollIntoViewIfNeeded();await snap('edit'+width);
  assert.equal(await page.evaluate(()=>document.querySelector('.dialog').scrollWidth<=document.querySelector('.dialog').clientWidth+1),true);
  await click('dismiss');
}
for(const [width,height] of [[360,740],[740,360]]){
  await page.setViewportSize({width,height});
  const settings=await run("Object.keys(settingsData)");
  await run("modal=null;selected=games[0];category='psp';scope4='game'");
  for(const p of settings){
    await run("page="+JSON.stringify(p)+";render()");
    const missing=await page.locator('main').count();
    assert.ok(missing>0,p);
    await snap(p.replace(/[^A-Za-z0-9_-]/g,'_')+width);
    assert.equal(await page.locator('.native-row45:not([disabled]):not([aria-disabled=true])').count(),0);
  }
  console.log("Checked settings",width,settings.length);
  await run("page='gameOptions';selected={...games[0],system:'intv'};modal=null;render()");
  await click('firmware');
  await snap('firmware'+width);
  assert.equal(await page.locator('[data-act="pickFirmware160"]').count(),1);
  await run("window.ForjaFolders={chooseFirmware160:()=>window.picked160=true}");
  await click('pickFirmware160');
  assert.equal(await run("window.picked160"),true);
  await run("delete window.ForjaFolders;window.picked160=false;modal=null");
}
assert.deepEqual(errors,[]);console.log("PASS Dark Legacy, 14 manufacturers, 46 platforms, navigation, tags, settings, themes, restart and orientation");
}finally{await br.close()}
})()

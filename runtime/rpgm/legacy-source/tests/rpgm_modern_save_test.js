const vm=require("vm"),fs=require("fs"),assert=require("assert");
const patch=fs.readFileSync("app/src/main/assets/forja-modern-save.js","utf8");
function environment(manager){
    const data=new Map();
    class Storage {
        constructor(){this.original=new Map();}
        getItem(k){return this.original.has(k)?this.original.get(k):null;}
        setItem(k,v){this.original.set(k,v);}
        removeItem(k){this.original.delete(k);}
        key(n){return Array.from(this.original.keys())[n]||null;}
        clear(){this.original.clear();}
        get length(){return this.original.size;}
    }
    const window={localStorage:new Storage(),ForjaSaves:{
        read:k=>JSON.stringify([data.has(k)?data.get(k):null]),
        write:(k,v)=>data.set(k,v),remove:k=>data.delete(k),keys:()=>JSON.stringify(Array.from(data.keys()))
    }};
    const context={window,Storage,StorageManager:manager,console,Promise};
    vm.runInNewContext(patch,context);
    return {window,data};
}
(async()=>{
    const mv=environment({webStorageKey:n=>"RPG File"+n});
    const storage=mv.window.localStorage;
    assert.strictEqual(storage.getItem("RPG File1"),null);
    storage.setItem("literal","undefined");assert.strictEqual(storage.getItem("literal"),"undefined");storage.removeItem("literal");
    storage.setItem("empty","");assert.strictEqual(storage.getItem("empty"),"");storage.removeItem("empty");
    storage.setItem("RPG File1","save");storage.setItem("RPG File1bak","backup");
    assert.equal(storage.getItem("RPG File1"),"save");
    assert.equal(storage.length,2);
    storage.removeItem("RPG File1bak");assert.equal(storage.getItem("RPG File1bak"),null);
    assert.equal(storage.key(0),"RPG File1");
    storage.clear();assert.equal(mv.data.size,0);
    const mz={forageKey:name=>"rmmzsave.1."+name};
    const m=environment(mz);
    assert.strictEqual(await mz.loadFromForage("file1"),null);
    await mz.saveToForage("file1","compressed");
    assert.equal(await mz.loadFromForage("file1"),"compressed");
    assert.equal(mz.forageExists("file1"),true);
    assert.equal(mz._forageKeysUpdated,true);
    assert.equal(m.data.get("rmmzsave.1.file1"),"compressed");
    await mz.removeForage("file1");assert.equal(mz.forageExists("file1"),false);
    assert.equal(await mz.loadFromForage("file1"),null);
    console.log("MV localStorage and MZ forage save bridge tests passed.");
})().catch(e=>{console.error(e);process.exit(1)});

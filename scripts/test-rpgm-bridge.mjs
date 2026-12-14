import fs from 'node:fs';
import vm from 'node:vm';
import assert from 'node:assert/strict';
const source=fs.readFileSync('app/src/main/assets/forja-start.js','utf8');
new vm.Script(source);
const start=source.indexOf('// BEGIN RPG Maker Android bridge');
const end=source.indexOf('// END RPG Maker Android bridge',start);
const init=source.lastIndexOf('loadAssets29();\ninitCovers38();\nrender();');
assert.ok(start>0&&end>start&&init>end,'RPG bridge must install before launcher initialization');
assert.ok(source.trimEnd().endsWith('})();'),'No RPG code may escape launcher closure');
const payloadStart=source.indexOf('function vnPayload102(');
const payloadEnd=source.indexOf('// END RPG Maker native launch request',payloadStart);
assert.ok(payloadStart>0&&payloadEnd>payloadStart);
const calls=[];
const ctx=vm.createContext({calls,window:{ForjaFolders:{
  rpgRuntimeAvailable113:()=>true,
  launchRpg113:(json,request)=>calls.push(['launch',JSON.parse(json),request]),
  cancelRpg113:request=>calls.push(['cancel',request])
}}});
const setup=String.raw
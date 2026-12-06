const assert=require('node:assert/strict');
const fs=require('node:fs');const vm=require('node:vm');
function fixture(){let listener;let buttons=[];const timers=[];let clicks=0;
 const port={postMessage(){},onMessage:{addListener(fn){listener=fn;}}};
 const document={getElementById(){return null;},addEventListener(){},querySelectorAll(){return buttons;}};
 vm.runInNewContext(fs.readFileSync('overrides/may_gecko/content.js','utf8'),{browser:{runtime:{connectNative(){return port;}}},document,setTimeout(fn){timers.push(fn);}});
 return {send:message=>listener(message),set:label=>buttons=[{querySelector(){return {textContent:label};},click(){clicks++;}}],timers,get clicks(){return clicks;}};
}
{const f=fixture();f.set('VTV1 HD');f.send({op:'channel',title:'VTV1 (1080p) [Geo-blocked]'});assert.equal(f.clicks,1);}
{const f=fixture();f.send({op:'channel',title:'VTV1'});f.send({op:'cancel-channel'});f.set('VTV1');while(f.timers.length)f.timers.shift()();assert.equal(f.clicks,0);}
{const f=fixture();f.send({op:'channel',title:'VTV1'});f.set('VTV2');f.send({op:'channel',title:'VTV2'});while(f.timers.length)f.timers.shift()();assert.equal(f.clicks,1);}
{const f=fixture();f.send({op:'channel',title:'missing'});let n=0;while(f.timers.length){f.timers.shift()();n++;assert.ok(n<61);}assert.equal(n,59);assert.equal(f.clicks,0);}
{const f=fixture();f.set('VTV1');f.send({op:'channel',title:'x'.repeat(301)});f.send({op:'eval',query:'VTV1'});assert.equal(f.clicks,0);assert.equal(f.timers.length,0);}
console.log('car channel controls: 5 cases passed');

const assert=require('node:assert/strict'),fs=require('node:fs'),vm=require('node:vm');
const sent=[],commands=[];let native,tick,clock=10000;const clickListeners=[];const click=event=>clickListeners.forEach(fn=>fn(event));const messageListeners=[];const listener=event=>messageListeners.forEach(fn=>fn(event));
const frame={id:'tube-frame-1',src:'https://www.youtube-nocookie.com/embed/aqz-KE-bpKQ?enablejsapi=1',contentWindow:{postMessage(raw,origin){commands.push([JSON.parse(raw),origin]);}}};
const document={getElementById(id){if(id==='tube-title')return {textContent:'QA Tube'};if(id==='tube-watch')return {classList:{contains(){return true;}}};return null;},addEventListener(name,fn){if(name==='click')clickListeners.push(fn);},querySelector(){return frame;}};
vm.runInNewContext(fs.readFileSync('overrides/may_gecko/content.js','utf8'),{Date:{now:()=>clock},document,location:{pathname:'/tube'},URL,MutationObserver:class{observe(){}},setInterval(fn){tick=fn;},window:{addEventListener(name,fn){messageListeners.push(fn);}},browser:{runtime:{connectNative(){return {postMessage(message){sent.push(message);},onMessage:{addListener(fn){native=fn;}}};}}}});
listener({source:{},origin:'https://www.youtube-nocookie.com',data:JSON.stringify({event:'infoDelivery',info:{playerState:1,currentTime:20}})});assert.equal(sent.filter(x=>x.position===20).length,0);
listener({source:frame.contentWindow,origin:'https://evil.example',data:JSON.stringify({event:'infoDelivery',info:{playerState:1,currentTime:20}})});assert.equal(sent.filter(x=>x.position===20).length,0);
listener({source:frame.contentWindow,origin:'https://www.youtube-nocookie.com',data:JSON.stringify({event:'infoDelivery',info:{playerState:1,currentTime:20}})});assert.equal(sent.at(-1).id,'aqz-KE-bpKQ');assert.equal(sent.at(-1).position,20);assert.equal(sent.at(-1).playing,true);
native({op:'tube-control',action:'pause',position:20});assert.equal(commands.at(-1)[0].func,'pauseVideo');
native({op:'tube-control',action:'play',position:30});assert.equal(commands.at(-2)[0].func,'seekTo');assert.equal(commands.at(-1)[0].func,'playVideo');
assert.equal(commands.at(-1)[1],'https://www.youtube-nocookie.com');console.log('car Tube: trusted sender, playing/time and official pause/seek/play passed');

listener({source:frame.contentWindow,origin:'https://www.youtube-nocookie.com',data:JSON.stringify({event:'infoDelivery',info:{playerState:2,currentTime:30}})});assert.equal(sent.at(-1).playing,false,'explicit paused state overrides stale webpage playing class');

let intercepted=false;const microphone={target:{closest(selector){return selector==='#tube-voice';}},preventDefault(){intercepted=true;},stopImmediatePropagation(){}};
click(microphone);assert.equal(intercepted,false,'phone microphone keeps its own handler');
native({op:'car-controls',enabled:true});click(microphone);assert.equal(intercepted,true);assert.equal(sent.at(-1).op,'voice-search');

// Fullscreen is a reversible car-only layout; phone chrome must stay untouched.
const classes=new Set(),styles=[];
document.documentElement={appendChild(style){styles.push(style);},classList:{toggle(name,on){if(on)classes.add(name);else classes.delete(name);}}};
document.createElement=()=>({});
native({op:'car-fullscreen',enabled:true});
assert.ok(classes.has('may-car-fullscreen'));
assert.match(styles.at(-1).textContent,/width:100vw/);
assert.match(styles.at(-1).textContent,/object-fit:contain/);
native({op:'car-fullscreen',enabled:false});
assert.equal(classes.size,0);
native({op:'car-controls',enabled:false});
native({op:'car-fullscreen',enabled:true});
assert.equal(classes.size,0,'phone page is not expanded by car messages');

native({op:'pause-page'});assert.equal(commands.at(-1)[0].func,'pauseVideo','switching tabs must explicitly pause the iframe');

const originalLookup=document.getElementById;const input={};let submitted=0;
document.getElementById=id=>id==='tube-query'?input:id==='tube-search'?{requestSubmit(){submitted++;}}:originalLookup(id);
native({op:'open-tube',id:'aqz-KE-bpKQ',position:8});assert.equal(submitted,1);
commands.length=0;tick();assert.ok(commands.some(([c])=>c.func==='playVideo'),'selected handoff starts the player');
listener({source:frame.contentWindow,origin:'https://www.youtube-nocookie.com',data:JSON.stringify({event:'infoDelivery',info:{playerState:1,currentTime:8}})});
listener({source:frame.contentWindow,origin:'https://www.youtube-nocookie.com',data:JSON.stringify({event:'infoDelivery',info:{playerState:2,currentTime:9}})});
commands.length=0;tick();assert.equal(commands.some(([c])=>c.func==='playVideo'),false,'handoff must not restart a later user pause');

const event=(state,time)=>({source:frame.contentWindow,origin:'https://www.youtube-nocookie.com',data:JSON.stringify({event:'infoDelivery',info:{playerState:state,currentTime:time}})});
listener(event(1,10));const beforeFlood=sent.length;
for(let i=0;i<1000;i++)listener(event(1,10+i/10000));
assert.equal(sent.length,beforeFlood,'position flood must not flood the native bridge');
clock+=1000;listener(event(1,11));assert.equal(sent.length,beforeFlood+1,'position refreshes after one second');
listener(event(2,11));assert.equal(sent.at(-1).playing,false,'pause bypasses position throttle immediately');

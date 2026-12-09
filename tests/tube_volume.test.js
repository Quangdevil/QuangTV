const assert=require('node:assert/strict'),fs=require('node:fs'),vm=require('node:vm');
const saved=new Map([['quangtube.volume.v1','35']]);
function page(){
 const messages=[],events={},listeners={},nodes={};let time=1000;
 for(const id of ['tube-volume','tube-volume-value','tube-mute'])nodes[id]={id,value:'70',setAttribute(){}};
 const frame={id:'frame-1',src:'https://www.youtube-nocookie.com/embed/aqz-KE-bpKQ',contentWindow:{postMessage(raw){messages.push(JSON.parse(raw));}}};
 vm.runInNewContext(fs.readFileSync('overrides/may_gecko/content.js','utf8'),{Date:{now:()=>time},localStorage:{getItem:k=>saved.get(k)??null,setItem:(k,v)=>saved.set(k,v)},URL,location:{pathname:'/tube'},MutationObserver:class{observe(){}},setInterval(){},window:{addEventListener(n,f){(listeners[n]??=[]).push(f);}},document:{getElementById:id=>nodes[id]||null,querySelector:()=>frame,addEventListener(n,f){(events[n]??=[]).push(f);}},browser:{runtime:{connectNative:()=>({postMessage(){},onMessage:{addListener(){}}})}}});
 return {nodes,messages,input(v){nodes['tube-volume'].value=String(v);for(const f of events.input)f({target:nodes['tube-volume'],stopImmediatePropagation(){}});},info(v,origin='https://www.youtube-nocookie.com'){time+=1000;for(const f of listeners.message)f({source:frame.contentWindow,origin,data:{event:'infoDelivery',info:{volume:v}}});}};
}
let p=page();assert.equal(p.nodes['tube-volume'].value,'35');p.info(70);assert.equal(p.messages.find(x=>x.func==='setVolume').args[0],35);
p.input(82);p.info(70);assert.equal(p.nodes['tube-volume'].value,'82');assert.equal(p.messages.filter(x=>x.func==='setVolume').at(-1).args[0],82);
p=page();assert.equal(p.nodes['tube-volume'].value,'82','saved volume survives new page');p.input(0);assert.equal(p.messages.at(-1).func,'mute');assert.equal(saved.get('quangtube.volume.v1'),'0');
const count=p.messages.length;p.info(70,'https://evil.example');assert.equal(p.messages.length,count,'untrusted messages cannot change volume');
console.log('Tube volume: persisted choice, stale iframe state, mute and trusted origin passed');

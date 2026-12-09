const assert=require('node:assert/strict'),fs=require('node:fs'),vm=require('node:vm');
const policy=fs.readFileSync('overrides/may_gecko/ad_policy.js','utf8');
const context={URL};vm.createContext(context);vm.runInContext(policy+';globalThis.policy=MayAds',context);
for(const host of ['exoclick.com','exosrv.com','juicyads.me','trafficjunky.com','adsterra.com','onclickalgo.com','realsrvcdn.com','clickadu.com','crxck.com','doubleclick.net']){assert(context.policy.blocked('https://a.'+host+'/script.js'));}
for(const host of ['youtube.com','i.ytimg.com','may-viet-web-proxy.daquang.workers.dev','notdoubleclick.net'])assert(!context.policy.blocked('https://'+host+'/'));
assert(context.policy.marked('layout adcontainer bottom'));assert(!context.policy.marked('download shadow loading'));
let removed=0;const node=(mark,video=false,dialog=false)=>({getAttribute:a=>a==='class'?mark:null,matches:selector=>dialog&&selector.includes('dialog'),querySelector:selector=>video&&selector.includes('video')?{}:null,remove(){removed++;}});
const ads=node('adbanner'),player=node('popup',true),normal=node('media-layout'),dialog=node('popup',false,true);
vm.runInNewContext(policy+'\n'+fs.readFileSync('overrides/may_gecko/clean_page.js','utf8'),{URL,location:{hostname:'example.org',href:'https://example.org/'},MutationObserver:class{observe(){}},setTimeout(){},document:{documentElement:{},querySelectorAll:()=>[ads,player,normal,dialog]}});
assert.equal(removed,1,'remove ad slot but keep player ancestors and normal content');
console.log('Mây policy: Cloudflare hosts, hostname boundaries, cosmetic slots and player protection passed');

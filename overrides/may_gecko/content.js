// Typed car controls and now-playing title; no eval or arbitrary URL execution.
const port=browser.runtime.connectNative('mayControl');
let channelRequest=0;
const report=()=>{const title=document.getElementById('channel-title')?.textContent?.trim();if(title)port.postMessage({op:'now',title:title.slice(0,300)});};
document.addEventListener('playing',report,true);
const titleNode=document.getElementById('channel-title');if(titleNode)new MutationObserver(report).observe(titleNode,{childList:true,subtree:true,characterData:true});
port.onMessage.addListener(message=>{
 if(message?.op==='cancel-channel'){channelRequest++;return;}
 if(message?.op==='channel'&&typeof message.title==='string'&&message.title.length<=300){
   const normalize=text=>text.toLowerCase().replace(/\s*\(.*?\)|\s*\[(.*?)\]/g,'').replace(/\b(?:hd|sd|fhd|4k)\b/g,'').replace(/[^\p{L}\p{N}]/gu,'');
   const wanted=normalize(message.title),request=++channelRequest;let tries=0;
   const select=()=>{if(request!==channelRequest)return;const button=[...document.querySelectorAll('.channel-choice')].find(b=>normalize(b.querySelector('.channel-name')?.textContent||'')===wanted);if(button){button.click();return;}if(++tries<60)setTimeout(select,200);};select();return;
 }
 if(message?.op!=='search' ||typeof message.query!=='string'||message.query.length>2000)return;
 const input=document.getElementById('tube-query'),form=document.getElementById('tube-search');
 if(input&&form){input.value=message.query;input.dispatchEvent(new Event('input',{bubbles:true}));form.requestSubmit();}
});

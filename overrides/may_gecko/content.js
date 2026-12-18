// Typed car controls and now-playing title; no eval or arbitrary URL execution.
const port=browser.runtime.connectNative('mayControl');
let channelRequest=0,resumeTube=null,carControls=false;
const report=()=>{const title=document.getElementById('channel-title')?.textContent?.trim();if(title)port.postMessage({op:'now',title:title.slice(0,300)});};
document.addEventListener('playing',report,true);
const titleNode=document.getElementById('channel-title');if(titleNode)new MutationObserver(report).observe(titleNode,{childList:true,subtree:true,characterData:true});
port.onMessage.addListener(message=>{
 if(message?.op==='car-controls'){carControls=message.enabled===true;const mic=document.getElementById('tube-voice');if(carControls&&mic&&mic.style){mic.textContent='Nói';mic.style.minHeight='64px';mic.style.minWidth='112px';mic.style.fontSize='20px';mic.setAttribute('aria-label','Tìm bằng giọng nói');}return;}
 if(message?.op==='car-fullscreen'){if(carControls)setCarFullscreen(message.enabled===true);return;}
 if(message?.op==='pause-page'){tubeCommand('pauseVideo');document.querySelectorAll?.('video,audio').forEach(media=>media.pause());return;}
 if(message?.op==='cancel-channel'){channelRequest++;return;}
 if(message?.op==='channel'&&typeof message.title==='string'&&message.title.length<=300){
   const normalize=text=>text.toLowerCase().replace(/\s*\(.*?\)|\s*\[(.*?)\]/g,'').replace(/\b(?:hd|sd|fhd|4k)\b/g,'').replace(/[^\p{L}\p{N}]/gu,'');
   const wanted=normalize(message.title),request=++channelRequest;let tries=0;
   const select=()=>{if(request!==channelRequest)return;const button=[...document.querySelectorAll('.channel-choice')].find(b=>normalize(b.querySelector('.channel-name')?.textContent||'')===wanted);if(button){button.click();return;}if(++tries<60)setTimeout(select,200);};select();return;
 }
 if(message?.op==='open-tube'&&/^[A-Za-z0-9_-]{11}$/.test(message.id)&&Number.isFinite(message.position)&&message.position>=0&&message.position<=604800){const input=document.getElementById('tube-query'),form=document.getElementById('tube-search');if(input&&form){resumeTube={id:message.id,position:message.position,attempts:8};input.value='https://www.youtube.com/watch?v='+message.id;form.requestSubmit();}return;}
 if(message?.op==='tube-control'){if(Number.isFinite(message.position)&&message.position>=0&&message.position<=604800&&(message.action==='play'||message.action==='seek'))tubeCommand('seekTo',[message.position,true]);if(message.action==='play')tubeCommand('playVideo');else if(message.action==='pause')tubeCommand('pauseVideo');return;}
 if(message?.op!=='search' ||typeof message.query!=='string'||message.query.length>2000)return;
 const input=document.getElementById('tube-query'),form=document.getElementById('tube-search');
 if(input&&form){input.value=message.query;input.dispatchEvent(new Event('input',{bubbles:true}));form.requestSubmit();}
});
// Official iframe API transport. Only the visible Mây Tube page can report state.
function tubeFrame(){
 const frame=document.querySelector('#tube-player iframe');if(!frame)return null;
 try{const u=new URL(frame.src);if(!/^https:\/\/www\.youtube(?:-nocookie)?\.com$/.test(u.origin))return null;const id=u.pathname.match(/^\/embed\/([A-Za-z0-9_-]{11})$/)?.[1];return id?{frame,id,origin:u.origin}:null;}catch{return null;}
}
function tubeCommand(func,args=[]){const f=tubeFrame();if(f)f.frame.contentWindow.postMessage(JSON.stringify({event:'command',func,args,id:f.frame.id,channel:'widget'}),f.origin);}
if(typeof location!=='undefined'&&location.pathname.startsWith('/tube')){
 let current='',seconds=0,duration=0,state=-1,lastReportKey='',lastReportAt=0;
 const report=()=>{const f=tubeFrame();if(!f)return;if(current!==f.id){current=f.id;seconds=0;duration=0;state=-1;}
 const active=state>=0?(state===1||state===3):document.getElementById('tube-watch')?.classList.contains('is-playing');
 if(state<0&&!active)return;
 if(resumeTube&&resumeTube.id===f.id&&state===1){const seek=resumeTube.position;resumeTube=null;tubeCommand('seekTo',[seek,true]);}
 const title=(document.getElementById('tube-title')?.textContent||'QuangTube').trim().slice(0,300),key=JSON.stringify([f.id,title,state,!!active]),now=Date.now();
 if(key===lastReportKey&&now-lastReportAt<1000)return;lastReportKey=key;lastReportAt=now;
 port.postMessage({op:'tube',id:f.id,title,playing:!!active,position:seconds,duration});};
 window.addEventListener('message',event=>{const f=tubeFrame();if(!f||event.source!==f.frame.contentWindow||event.origin!==f.origin)return;
 let data;try{data=typeof event.data==='string'?JSON.parse(event.data):event.data;}catch{return;}
 if(data?.event==='infoDelivery'){if(current!==f.id){current=f.id;seconds=0;duration=0;state=-1;}if(Number.isFinite(data.info?.duration))duration=Math.max(0,data.info.duration);if(Number.isFinite(data.info?.currentTime))seconds=Math.max(0,data.info.currentTime);if(Number.isInteger(data.info?.playerState))state=data.info.playerState;}
 else if(data?.event==='onStateChange'&&Number.isInteger(data.info))state=data.info;else return;report();
 });
 const listen=()=>{const f=tubeFrame();if(!f)return;if(resumeTube&&resumeTube.id===f.id&&state!==1&&resumeTube.attempts-->0)tubeCommand('playVideo');f.frame.contentWindow.postMessage(JSON.stringify({event:'listening',id:f.frame.id,channel:'widget'}),f.origin);tubeCommand('addEventListener',['onStateChange']);report();};
 const watch=document.getElementById('tube-watch');if(watch)new MutationObserver(report).observe(watch,{attributes:true,attributeFilter:['class']});
 const host=document.getElementById('tube-player');if(host)new MutationObserver(listen).observe(host,{childList:true});setInterval(listen,1000);listen();
}

// Delegate the car microphone button to Android Auto's input UI.
document.addEventListener('click',event=>{if(carControls&&event.target?.closest?.('#tube-voice')){event.preventDefault();event.stopImmediatePropagation();port.postMessage({op:'voice-search'});}},true);

// Keep the user's volume authoritative: iframe state can lag behind range input.
if(typeof location!=='undefined'&&location.pathname.startsWith('/tube')){
 const key='quangtube.volume.v1';let desired=70;
 try{const saved=localStorage.getItem(key);if(saved!==null&&Number.isFinite(Number(saved)))desired=Math.max(0,Math.min(100,Number(saved)));}catch{}
 let lastNonzero=desired||70,lastFrame='',lastSent=0;
 const paint=()=>{const slider=document.getElementById('tube-volume'),value=document.getElementById('tube-volume-value'),mute=document.getElementById('tube-mute');if(slider)slider.value=String(desired);if(value)value.value=desired+'%';if(mute){mute.textContent=desired?'🔊':'🔇';mute.setAttribute('aria-label',desired?'Tắt tiếng YouTube':'Bật tiếng YouTube');}};
 const apply=()=>{tubeCommand('setVolume',[desired]);tubeCommand(desired?'unMute':'mute');lastSent=Date.now();paint();};
 const change=value=>{const n=Number(value);if(!Number.isFinite(n))return;desired=Math.max(0,Math.min(100,n));if(desired)lastNonzero=desired;try{localStorage.setItem(key,String(desired));}catch{}apply();};
 for(const name of ['input','change'])document.addEventListener(name,event=>{if(event.target?.id==='tube-volume'){event.stopImmediatePropagation();change(event.target.value);}},true);
 document.addEventListener('click',event=>{if(event.target?.closest?.('#tube-mute')){event.preventDefault();event.stopImmediatePropagation();change(desired?0:lastNonzero);}},true);
 window.addEventListener('message',event=>{const f=tubeFrame();if(!f||event.source!==f.frame.contentWindow||event.origin!==f.origin)return;let data;try{data=typeof event.data==='string'?JSON.parse(event.data):event.data;}catch{return;}if(data?.event!=='infoDelivery')return;
  const info=data.info||{},actual=info.muted===true?0:info.volume;
  // A new iframe or an old onReady default must not reset the saved choice.
  if(lastFrame!==f.frame.id||(Number.isFinite(actual)&&Math.abs(actual-desired)>0.5&&Date.now()-lastSent>500)){lastFrame=f.frame.id;apply();}else paint();
 });paint();
}

// Expand the player itself, not just the native browser chrome. Reversible on exit.
function setCarFullscreen(enabled){
 const key='may-car-fullscreen-style';let style=document.getElementById(key);
 if(!style){style=document.createElement('style');style.id=key;style.textContent=`
 html.may-car-fullscreen,html.may-car-fullscreen body{overflow:hidden!important;background:#000!important;}
 html.may-car-fullscreen body *{visibility:hidden!important;}
 html.may-car-fullscreen #tube-player,html.may-car-fullscreen #tube-player *,html.may-car-fullscreen video{visibility:visible!important;}
 html.may-car-fullscreen #tube-player,html.may-car-fullscreen video{position:fixed!important;inset:0!important;width:100vw!important;height:100vh!important;max-width:none!important;max-height:none!important;margin:0!important;z-index:2147483640!important;background:#000!important;object-fit:contain!important;aspect-ratio:auto!important;}
 html.may-car-fullscreen #tube-player iframe{position:absolute!important;inset:0!important;width:100%!important;height:100%!important;border:0!important;}
 `;document.documentElement.appendChild(style);}
 document.documentElement.classList.toggle('may-car-fullscreen',enabled);
}

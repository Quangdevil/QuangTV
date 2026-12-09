// Remove ad slots, not the site's main player, menus or access checks.
(()=>{
 const youtube=/(?:^|\.)(?:youtube\.com|youtube-nocookie\.com)$/.test(location.hostname);
 function clean(root){
  if(youtube){root.querySelectorAll?.('ytd-ad-slot-renderer,ytd-display-ad-renderer,ytd-in-feed-ad-layout-renderer,#player-ads,.ytp-ad-overlay-container').forEach(node=>node.remove());return;}
  const nodes=[];if(root.matches?.('script,iframe,div,aside,section'))nodes.push(root);root.querySelectorAll?.('script,iframe,div,aside,section').forEach(node=>nodes.push(node));
  for(const node of nodes){
   const mark=['id','class','data-ad','aria-label'].map(a=>node.getAttribute(a)||'').join(' ');
   // Keep navigation, login/verification and consent controls intact.
   if(node.matches('dialog,[role="dialog"],[role="menu"],nav')||node.querySelector('form,input[type="password"],input[type="search"],[data-sitekey]')||/(?:^|[\s_-])(?:login|auth|verify|verification|consent|cookie|agegate|agecheck)(?:$|[\s_-])/i.test(mark))continue;
   let bad=MayAds.marked(mark);for(const a of ['src','href','data-src']){const raw=node.getAttribute(a);if(raw)try{if(MayAds.blocked(new URL(raw,location.href).href))bad=true;}catch{}}
   if(bad&&!node.matches('video,audio,#tube-player')&&!node.querySelector('video,audio,#tube-player'))node.remove();
  }
 }
 let timer=null;const pending=new Set();
 new MutationObserver(records=>{for(const record of records)for(const node of record.addedNodes)if(node.nodeType===1&&pending.size<100)pending.add(node);if(timer===null)timer=setTimeout(()=>{timer=null;for(const node of pending)if(node.isConnected)clean(node);pending.clear();},100);}).observe(document.documentElement,{childList:true,subtree:true});
 clean(document);
})();

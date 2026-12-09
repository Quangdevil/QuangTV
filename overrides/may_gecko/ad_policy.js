// Advertising host and element policy shared with Mây's Cloudflare cleaner.
const MayAds=(()=>{
 const hosts=new Set(["adform.net", "adnium.com", "adnxs.com", "adsco.re", "adsrvr.org", "adsterra.com", "adsystem.com", "advertising.com", "clickadu.com", "criteo.com", "criteo.net", "crxck.com", "doubleclick.net", "ero-advertising.com", "exdynsrv.com", "exoclick.com", "exoclick.net", "exosrv.com", "googleadservices.com", "googlesyndication.com", "hilltopads.net", "juicyads.com", "juicyads.me", "moatads.com", "onclicka.com", "onclickalgo.com", "onclkds.com", "openx.net", "outbrain.com", "popads.net", "popcash.net", "propellerads.com", "pubmatic.com", "realsrv.com", "realsrvcdn.com", "rubiconproject.com", "scorecardresearch.com", "syndication.exoclick.com", "taboola.com", "trafficjunky.com", "trafficjunky.net", "trafficstars.com", "tsyndicate.com"]);
 const marked=text=>/(?:^|[\s_-])(?:ads?|advert(?:isement|ising)?|adbanner|adslot|adcontainer|sponsored|popunder|popup)(?:$|[\s_-])/i.test(text);
 const blocked=raw=>{try{let host=new URL(raw).hostname;while(host){if(hosts.has(host))return true;const dot=host.indexOf('.');if(dot<0)break;host=host.slice(dot+1);}}catch{}return false;};
 return {blocked,marked};
})();

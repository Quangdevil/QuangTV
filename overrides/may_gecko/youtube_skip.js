// Use only YouTube's visible, enabled skip button. Never seek or mute content.
(()=>{
 const selectors=['.ytp-ad-skip-button','.ytp-ad-skip-button-modern','.ytp-skip-ad-button','button[aria-label="Skip Ads"]','button[aria-label="Skip Ad"]','button[aria-label="Bỏ qua quảng cáo"]'];
 const skip=()=>{if(document.hidden)return;for(const selector of selectors){for(const button of document.querySelectorAll(selector)){if(button.disabled||button.getAttribute('aria-disabled')==='true')continue;const rect=button.getBoundingClientRect(),style=getComputedStyle(button);if(rect.width>0&&rect.height>0&&style.visibility!=='hidden'&&style.display!=='none'){button.click();return;}}}};
 setInterval(skip,800);
})();

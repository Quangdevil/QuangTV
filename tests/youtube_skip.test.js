const assert=require('node:assert/strict'),fs=require('node:fs'),vm=require('node:vm');
let tick,clicked=0;const hidden={disabled:false,getAttribute:()=>null,getBoundingClientRect:()=>({width:0,height:0}),click(){throw Error('hidden button clicked');}};
const enabled={...hidden,getBoundingClientRect:()=>({width:80,height:40}),click(){clicked++;}};
const disabled={...enabled,disabled:true,click(){throw Error('disabled button clicked');}};
const document={hidden:false,querySelectorAll:()=>[disabled,hidden,enabled]};
vm.runInNewContext(fs.readFileSync('overrides/may_gecko/youtube_skip.js','utf8'),{document,setInterval:f=>tick=f,getComputedStyle:()=>({visibility:'visible',display:'block'})});
tick();assert.equal(clicked,1);document.hidden=true;tick();assert.equal(clicked,1);console.log('YouTube skip: enabled visible buttons only, hidden page idle passed');

'use strict'
const {readFileSync}=require('node:fs')
const source=readFileSync('trail.cjs','utf8')
const html=readFileSync('index.html','utf8')
function assert(x,msg){if(!x)throw Error(msg)}
const dom={},document={getElementById(id){
 if(!dom[id])dom[id]={replaceChildren(){},append(){},reset(){}}
 return dom[id]
},createElement:()=>({append(){}}),createTextNode:x=>x}
const ledger=Function('document','localStorage',html.split('<script>')[1].split('</script>')[0]+';return {metrics,guideId}')(document,{getItem(){return null}})
const m=ledger.metrics({rows:[{status:'opened',actual:5},{status:'prior',expected:2},{status:'pending'}],total:8,budget:30})
assert(m.left===6&&m.earned===5&&m.remain===23,'ledger')
assert(ledger.guideId('https://youtu.be/a1234567890?t=50')==='a1234567890','guide')
const files={},events=[],errors=[]
const frame=x=>Array.from({length:288},(_,i)=>i%2?x:0)
const step={points:[[.2,.3],[.2,.3]],kind:'Move',videoTime:3,t:1,ms:80,reference:frame(80)}
files.r=JSON.stringify({steps:[step,{...step,reference:frame(220),kind:'Prompt',t:4,videoTime:4,result:frame(80),resultTime:5},{...step,t:6,videoTime:5}]})
const fs={readFileSync:k=>files[k],existsSync:k=>k in files,writeFileSync:(k,v)=>files[k]=v,renameSync:(k,v)=>{files[v]=files[k];delete files[k]},unlinkSync:k=>delete files[k],mkdirSync(){},openSync:k=>files[k]=1,closeSync(){}}
const modules={'node:fs':fs,'node:path':{resolve:k=>k,join:(a,b)=>b},'node:child_process':{spawnSync:(a,b,c)=>{
 const q=JSON.parse(c.input)
 const out=x=>({status:0,stdout:JSON.stringify(x)})
 if(q.op==='observe')return out({start:true,frame:q.step.reference})
 if(q.op==='send')events.push(q.step.videoTime)
 return out(q.op!=='result')
}},'node:crypto':{createHash:()=>({update:()=>({digest:()=>123})})}}
let clock=0
const run=(...flags)=>Function('require','process','console','__dirname','Date','Atomics','SharedArrayBuffer',source)(k=>modules[k],{argv:['node','x','r','--run',...flags],env:{}},{log(){},error:x=>errors.push(x)},'.',{now:()=>clock+=100},{wait(){}},ArrayBuffer)
run()
assert(JSON.parse(files['progress.json']).inFlight===2,'Failed pickup should pause')
run()
assert(events.length===2,'No blind retry')
run('--resolve=done')
run()
assert(events.join(',')==='3,4,5'&&JSON.parse(files['progress.json']).state==='finished','Resume without duplicates')
assert(JSON.parse(files['review.json']).pickups[0].state==='check reward','Pickup must be reviewed')
console.log('Ledger, links, strict pause, no blind retry, resume and review passed')
function trialCase(flags){
 delete files['progress.json']
 events.length=0
 files.r=JSON.stringify({steps:[80,150,80,150].map((x,i)=>({...step,reference:frame(x),t:i*3,videoTime:i*3}))})
 run('--trial',...flags)
 const log=JSON.parse(files['progress.json'])
 assert(events.join(',')==='0,3,6'&&log.completed===3&&log.state==='paused','Trial must pause at three')
 run('--trial',...flags)
 assert(events.join(',')==='0,3,6,9','Trial must resume from fourth action')
 return log.early||0
}
assert(trialCase([])===2,'Adaptive pacing by default')
assert(trialCase(['--baseline'])===0,'Baseline keeps waits')
delete files['progress.json']
events.length=0
files.r=JSON.stringify({steps:[{...step,kind:'Prompt'}]})
run('--trial')
assert(events.length===0&&errors.at(-1).includes('Strict mode'),'Missing result must block trial')
console.log('Trial pause, resume, adaptive default, baseline and strict preflight passed')

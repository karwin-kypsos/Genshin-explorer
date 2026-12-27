'use strict'
const check=(ok,msg)=>{if(!ok)throw Error(msg)}
function plan(start,goal,moves,base){
 const queue=[[start,[]]], seen=new Set([start.join(',')])
 for(let i=0;i<queue.length;i++){
  const [state,path]=queue[i]
  if(state.every((v,j)=>v===goal[j]))return path
  for(let k=0;k<moves.length;k++){
   const next=state.map((v,j)=>(v+moves[k].delta[j])%base)
   const key=next.join(',')
   if(!seen.has(key)){
    check(seen.size<65536,'Puzzle too large')
    seen.add(key)
    queue.push([next,path.concat(k)])
   }
  }
 }
 throw Error('No solution for these move rules')
}
const same=(a,b)=>JSON.stringify(a)===JSON.stringify(b)
function validatePuzzle(p){
 const n=p.cells.length,b=p.base
 check(Number.isInteger(b)&&b>=2&&b<=4&&n>0&&b**n<=65536,'Invalid board size')
 const valid=a=>a.length===n&&a.every(x=>Number.isInteger(x)&&x>=0&&x<b)
 check(valid(p.goal)&&p.moves.length>0&&p.moves.length<=32,'Invalid rules')
 const point=a=>a.length===2&&a.every(v=>Number.isFinite(v)&&v>.01&&v<.99)
 for(const c of p.cells){
  check(point(c.xy)&&c.levels.length===b&&c.levels.every(x=>Number.isInteger(x)&&x>=0&&x<=255),'Invalid cell')
  for(let i=0;i<b;i++)for(let j=0;j<i;j++)check(Math.abs(c.levels[i]-c.levels[j])>30,'Levels too similar')
 }
 for(const m of p.moves)check(point(m.tap)&&(valid(m.delta||[])||(p.learn===true&&m.delta===undefined)),'Invalid move')
}
function classify(values,cells){
 check(values.length===cells.length,'Invalid screen data')
 return values.map((x,i)=>{
  const k=cells[i].levels.findIndex(y=>Math.abs(y-x)<=15)
  check(k>=0,'Uncertain board reading')
  return k
 })
}
function solve(p,read,tap){
 validatePuzzle(p)
 let state=read()
 let probes=0
 const learned=[]
 for(const move of p.moves){
  if(same(state,p.goal))return probes
  if(move.delta){learned.push(move);continue}
  const before=state.slice()
  tap(move,before)
  probes++
  state=read()
  const delta=state.map((v,j)=>(v-before[j]+p.base)%p.base)
  check(delta.some(Boolean),'No observed effect. Check calibration.')
  learned.push({...move,delta})
 }
 const path=plan(state,p.goal,learned,p.base)
 check(path.length<=40,'Solution over 40 moves')
 for(const k of path){
  const move=learned[k]
  const expected=state.map((v,j)=>(v+move.delta[j])%p.base)
  tap(move,state)
  state=read()
  check(same(expected,state),'Puzzle moved differently from prediction')
 }
 check(same(state,p.goal),'Goal unconfirmed')
 return path.length+probes
}
function waitScene(observe,delay,allowResult,limit=10){
 let previous=''
 for(let i=0;i<limit;i++){
  const {start,end}=observe()
  check(!(start&&end),'Ambiguous scene')
  const now=start?'ready':allowResult&&end?'finished':''
  if(now&&now===previous)return now
  previous=now
  if(i+1<limit)delay(600)
 }
 throw Error('No stable matching view. Check location.')
}
function test(){
 const p={base:2,cells:[0,1,2].map(i=>({xy:[.2+i*.2,.5],levels:[30,180]})),
 goal:[1,1,1],moves:[[1,1,0],[0,1,1],[0,1,0]].map(delta=>({tap:[.4,.6],delta}))}
 for(let x=0;x<8;x++){
  let state=[x&1,(x>>1)&1,(x>>2)&1]
  solve(p,()=>classify(state.map(v=>30+150*v),p.cells),m=>{state=state.map((v,j)=>v^m.delta[j])})
  check(same(state,p.goal),'Toggle test failed')
 }
 check(plan([3],[1],[{delta:[1]}],4).length===2,'Rotation test failed')
 for(const f of [()=>plan([0],[1],[{delta:[0]}],2),()=>classify([30,95,180],p.cells),
 ()=>solve(p,()=>[0,0,0],()=>{})]){
  let failed=false
  try{f()}catch{failed=true}
  check(failed,'Expected a stop')
 }
 for(const b of [2,3,4]){
  const puzzle={base:b,learn:true,cells:[0,1].map(i=>({xy:[.3+i*.3,.5],levels:[20,80,140,200].slice(0,b)})),
   goal:[0,0],moves:[{tap:[.2,.2]},{tap:[.6,.2]}]}
  for(let x=0;x<b*b;x++){
   let state=[x%b,Math.floor(x/b)]
   solve(puzzle,()=>state.slice(),m=>{
    state=[(state[0]+(m.tap[0]<.4?1:0))%b,(state[1]+1)%b]
   })
   check(same(state,puzzle.goal),'Rule learning failed')
  }
 }
 let samples=[{start:true},{},{start:true},{start:true}]
 check(waitScene(()=>samples.shift(),()=>{},false)==='ready'&&!samples.length,'Unstable start')
 check(waitScene(()=>({end:true}),()=>{},true)==='finished','Result recognition')
 for(const sample of [{},{start:true,end:true},{end:true}]){
  let stopped=false
  try{waitScene(()=>sample,()=>{},false,2)}catch{stopped=true}
  check(stopped,'Uncertain action continued')
 }
 return '41 puzzle cases and 5 scene checks passed'
}
const fs=require('node:fs'),path=require('node:path')
const {spawnSync}=require('node:child_process')
const py=String.raw`
import sys,json,subprocess,math
from PIL import ImageStat
import play
q=json.load(sys.stdin)
s=q['step']
if q['op']=='validate':
    play.actions({'steps':q['actions']})
    print('true')
    sys.exit()
im=play.capture()
if not math.isclose(im.width/im.height,q['aspect'],rel_tol=.02):
    raise ValueError('Wrong display aspect')
def sample(cell):
    x,y=[int(v*n) for v,n in zip(cell['xy'],im.size)]
    return round(ImageStat.Stat(im.crop((x-3,y-3,x+4,y+4)).convert('L')).median[0])
if q['op']=='observe':
    start=play.matches(im,s,q['aspect'])
    end=bool(s.get('mode')) and play.matches(im,{'reference':s['result']},q['aspect'])
    print(json.dumps(dict(start=start,end=end,frame=play.signature(im))))
    sys.exit()
if q['op']=='result':
    print(json.dumps(play.matches(im,{'reference':s['result']},q['aspect'])))
    sys.exit()
if not play.matches(im,s,q['aspect']):
    raise ValueError('Scene mismatch')
if q['op']=='read':
    print(json.dumps([sample(c) for c in q['cells']]))
    sys.exit()
if q['op']=='move':
    for cell,v in zip(q['cells'],q['state']):
        if abs(sample(cell)-cell['levels'][v])>15:
            raise ValueError('Board changed before tap')
    points=[q['tap']]*2
    ms=80
else:
    if q['op']!='send': raise ValueError('Unexpected operation')
    points=s['points']
    ms=s['ms']
args=[str(int(v*n)) for pt in points for v,n in zip(pt,im.size)]
subprocess.run(['adb','shell','input','swipe',*args,str(ms)],check=True,timeout=15,stdout=subprocess.DEVNULL)
print('true')
`
function routeAudit(actions){
 return actions.map((s,i)=>{
  const last=actions[i-1]
  const gap=last?s.t-(last.resultTime??(last.t+last.ms/1000)):0
  const before=last?.result??last?.reference
  const change=before?diff(before,s.reference):0
  const boundary=s.transfer==='teleport'?'declared teleport':gap>=15?'time gap':change>=48?'scene change':''
  return {action:i+1,seconds:s.videoTime??s.t,gap:Math.round(gap*100)/100,change:Math.round(change),boundary}
 })
}
function diff(a,b){
 check(a?.length===288&&b?.length===288,'Use Export with frames')
 return a.reduce((sum,x,i)=>sum+Math.abs(x-b[i]),0)/288
}
function review(actions,log,audit){
 const tried=new Set(log.attempts)
 const pickups=[]
 const seen=new Set()
 for(const [i,s] of actions.entries()){
  if(s.kind!=='Prompt'||seen.has(s.videoTime))continue
  seen.add(s.videoTime)
  const state=tried.has(s.videoTime)?'check reward':log.inFlight===i+1?'uncertain input':i<log.completed?'check skipped prompt':'pending'
  pickups.push({action:i+1,seconds:s.videoTime,state})
 }
 return {routeID:log.routeID,state:log.state,completed:log.completed,total:actions.length,
  idleMsTrimmed:log.trimmedMs||0,earlyTransitions:log.early||0,next:audit[log.completed]||null,reason:log.reason||'',boundaries:audit.filter(x=>x.boundary),pickups}
}
function monitor(log,frame,n,move){
 if(!move){delete log.motion;return}
 const old=log.motion
 const repeats=old&&n===old.n+1&&diff(old.frame,frame)<2?old.repeats+1:0
 check(repeats<2,'Two movements produced almost no visible change. Check for an obstacle.')
 log.motion={frame,n,repeats}
}
function observeUntilReady(observe,delay,allowResult,loading){
 for(let attempt=0;;attempt++){
  try{return waitScene(observe,delay,allowResult)}
  catch(error){
   if(attempt>=(loading?2:1)||error.message!=='No stable matching view. Check location.')throw error
   delay(1000)
  }
 }
}
function checkRoutes(){
 const frame=Array(288).fill(50),other=frame.map(x=>x+60)
 const steps=[{t:0,ms:50,reference:frame},{t:19,ms:50,reference:frame},{t:20,ms:50,reference:other,kind:'Prompt',videoTime:12},{t:21,ms:50,reference:frame,transfer:'teleport'}]
 const a=routeAudit(steps)
 check(same(a.map(x=>x.boundary),['','time gap','scene change','declared teleport']),'Incorrect boundary')
 const state={attempts:[12],completed:3}
 check(review(steps,state,a).pickups[0].state==='check reward','False reward')
 let count=0
 check(observeUntilReady(()=>({start:++count>10}),()=>{},false,false)==='ready'&&count===12,'Transient mismatch')
 count=0
 try{observeUntilReady(()=>{count++;return {}},()=>{},false,true)}catch{}
 check(count===30,'Loading retry limit')
 monitor(state,frame,1,true);monitor(state,frame,2,true)
 let paused=false
 try{monitor(state,frame,3,true)}catch{paused=true}
 check(paused,'Stall not detected')
 monitor(state,other,3,true)
 check(state.motion.repeats===0,'Motion not recovered')
 return '6 route checks passed'
}
function pace(previous,next,gap,observe,delay){
 if(!previous||gap<1500||!['Move','Gesture',undefined].includes(next.kind)||previous.kind==='Prompt'||previous.transfer||previous.mode||next.mode||next.transfer||diff(previous.reference,next.reference)<28){
  delay(gap);return false
 }
 const end=Date.now()+gap
 delay(500)
 let matches=0
 while(Date.now()<end){
  const sample=observe()
  matches=sample.start&&!sample.end?matches+1:0
  if(matches===2)return Date.now()<end
  delay(Math.max(0,Math.min(400,end-Date.now())))
 }
 return false
}
function testPace(){
 const a={reference:Array(288).fill(20)},b={reference:Array(288).fill(70)}
 let probes=0
 const ready=()=>{probes++;return {start:true}}
 check(pace(a,b,5000,ready,()=>{})&&probes===2,'Early advance')
 for(const previous of [{...a,kind:'Prompt'},{...a,mode:'combat'},b]){
  let waited=0
  check(!pace(previous,b,5000,ready,ms=>waited+=ms)&&waited===5000&&probes===2,'Protected interval')
 }
 return '4 pacing checks passed'
}
function main(){
 const [file,...flags]=process.argv.slice(2)
 if(file==='--test'){console.log(test(),checkRoutes(),testPace());return}
 check(file,'Pass a route JSON file')
 const trial=flags.includes('--trial')
 const adaptive=!flags.includes('--baseline')
 for(const flag of flags)check(['--run','--trial','--baseline','--strict','--adaptive','--resolve=done','--resolve=retry'].includes(flag),'Unknown option '+flag)
 check(!(flags.includes('--adaptive')&&!adaptive),'Choose either adaptive or baseline pacing')
 const raw=fs.readFileSync(file,'utf8'),route=JSON.parse(raw)
 const actions=route.steps.filter(s=>s.points)
 const boards=route.boards||{}
 const recognize=new Set(route.recognizeCompleted||[])
 for(const n of recognize)check(Number.isInteger(n)&&actions[n-1]?.mode,'Only result-checked actions can be skipped')
 const folder=path.resolve(file)+'.trail'
 fs.mkdirSync(folder,{recursive:true})
 const journal=path.join(folder,'progress.json')
 const lock=path.join(folder,'running')
 const pause=path.join(folder,'pause')
 const call=(op,step={},other={})=>{
  const r=spawnSync(process.env.TRAIL_PYTHON||'python',['-c',py],{
   cwd:__dirname,input:JSON.stringify({op,step,aspect:route.aspect,...other}),
   timeout:60000,encoding:'utf8',maxBuffer:16*1024*1024})
  check(r.status===0,r.stderr||String(r.error||'Phone check failed'))
  return JSON.parse(r.stdout)
 }
 const audit=routeAudit(actions)
 if(flags.includes('--run'))call('validate',{}, {actions})
 if(flags.includes('--run'))for(const s of actions){
  if(s.kind==='Prompt')check(s.result&&diff(s.reference,s.result)>=25,'Strict mode requires a distinct result frame on every pickup. Missing at '+s.videoTime+'s')
 }
 for(const [k,p] of Object.entries(boards)){
  validatePuzzle(p)
  check(actions[Number(k)-1]?.mode==='puzzle','Board needs a puzzle gesture at action '+k)
 }
 const digest=require('node:crypto').createHash('sha256').update(raw).digest('hex')
 let log={digest,routeID:route.routeID,completed:0,sent:0,attempts:[],inFlight:null,state:'ready'}
 const load=()=>{
  if(fs.existsSync(journal))log=JSON.parse(fs.readFileSync(journal,'utf8'))
  check(log.digest===digest,'Route changed. Use the original file or a new filename.')
 }
 const save=()=>{
  const tmp=journal+'.tmp'
  fs.writeFileSync(tmp,JSON.stringify(log,null,2),{flush:true})
  fs.renameSync(tmp,journal)
  fs.writeFileSync(path.join(folder,'review.json'),JSON.stringify(review(actions,log,audit),null,2))
 }
 if(!flags.includes('--run')){
  load()
  console.log(JSON.stringify(review(actions,log,audit),null,2))
  return
 }
 fs.closeSync(fs.openSync(lock,'wx'))
 try{
  load()
  if(log.inFlight!==null&&(!recognize.has(log.inFlight)||flags.includes('--resolve=done'))){
   const decision=flags.find(x=>x.startsWith('--resolve='))
   check(['--resolve=done','--resolve=retry'].includes(decision),'Inspect action '+log.inFlight+' in game before resolving')
   if(decision==='--resolve=done')log.completed++
   log.inFlight=null
   save()
  }
  const safe=()=>check(!fs.existsSync(pause),'Paused by request')
  const delay=ms=>{
   const until=Date.now()+ms
   while(Date.now()<until){safe();Atomics.wait(new Int32Array(new SharedArrayBuffer(4)),0,0,Math.min(200,until-Date.now()))}
  }
  const send=(op,s,extra)=>{
   safe()
   log.inFlight=log.completed+1
   save()
   call(op,s,extra)
   log.sent++
   if(s.kind==='Prompt')log.attempts.push(s.videoTime)
   save()
  }
  const stopAt=trial?Math.min(actions.length,log.completed+3):actions.length
  if(trial){
   for(const s of actions.slice(log.completed,stopAt)){
    check(!s.mode&&!s.transfer&&['Move','Prompt'].includes(s.kind)&&s.ms<=2000,'Trial supports only moves and pickups up to 2 seconds')
   }
  }
  log.state='running';delete log.reason;save()
  console.log('Starting in 5 seconds. Pause with',pause)
  delay(5000)
  let prior=null
  while(log.completed<stopAt){
   const n=log.completed+1,s=actions[n-1],p=boards[n]
   if(prior!==null){
    const gap=Math.max(0,(s.t-prior)*1000)
    const gapStart=Date.now()
    if(adaptive&&!audit[n-1].boundary){
     if(pace(actions[n-2],s,gap,()=>{safe();return call('observe',s)},delay)){
      log.early=(log.early||0)+1
      log.trimmedMs=(log.trimmedMs||0)+Math.max(0,Math.round(gap-(Date.now()-gapStart)))
     }
    }else delay(gap)
   }
   safe()
   let frame
   const outcome=observeUntilReady(()=>{
    safe()
    const sample=call('observe',s)
    frame=sample.frame
    return sample
   },delay,recognize.has(n),Boolean(audit[n-1].boundary))
   monitor(log,frame,n,s.kind==='Move'&&outcome==='ready')
   if(outcome==='finished'){
    log.recognized=log.recognized||[]
    log.recognized.push(n)
   }else if(log.inFlight!==null){
    const decision=flags.find(x=>x.startsWith('--resolve='))
    check(decision==='--resolve=retry','Uncertain prior input. Verify before retrying.')
    log.inFlight=null;save()
   }
   if(outcome==='finished'){
    console.log('Result already visible for action',n)
   }else if(p){
    const read=()=>{
     const sample=()=>classify(call('read',s,{cells:p.cells}),p.cells)
     const first=sample();delay(250)
     check(same(first,sample()),'Unstable board')
     return first
    }
    solve(p,read,(m,state)=>{
     send('move',s,{cells:p.cells,state,tap:m.tap})
     delay(900)
    })
   }else{
    let done=false
    for(let j=0;j<(s.mode==='combat'?6:1);j++){
     send('send',s,{})
     if(!s.mode){
      if(s.kind==='Prompt'){
       check(s.result,'No pickup result reference. Check the reward before continuing.')
       let stable=0
       for(let k=0;k<6&&stable<2;k++){
        delay(400)
        stable=call('result',s)?stable+1:0
       }
       check(stable===2,'Pickup outcome unclear. Verify in game.')
      }
      done=true;break
     }
     for(let i=0;i<4;i++){
      delay(450)
      if(call('result',s)){delay(250);if(call('result',s)){done=true;break}}
     }
     if(done)break
    }
    check(done,'Expected result missing')
   }
   prior=s.resultTime??(s.t+s.ms/1000)
   log.completed=n;log.inFlight=null;save()
   console.log('Completed',n,'of',actions.length)
  }
  if(log.completed<actions.length){
   log.state='paused'
   log.reason='Trial complete. Verify location and rewards before continuing.'
   console.log(log.reason)
  }else log.state='finished'
  save()
 }catch(e){
  if(log.digest===digest&&log.state==='running'){log.state='paused';log.reason=e.message;save()}
  throw e
 }finally{fs.unlinkSync(lock)}
}
try{main()}catch(e){console.error(e.message);process.exitCode=1}
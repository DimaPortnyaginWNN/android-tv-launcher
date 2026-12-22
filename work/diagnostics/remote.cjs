'use strict';
const http=require('node:http'), fs=require('node:fs'), crypto=require('node:crypto');
const random=()=>crypto.randomBytes(16).toString('hex');
module.exports=function(port=38642,current=()=>({code:0}),apply=()=>{}){
 const studio=require('./studio.cjs')(current,apply);
 const host='127.0.0.1:'+port, html=fs.readFileSync(__dirname+'/remote.html');
 let mobile=false, capable=false, pipe=null;
 function drop(){
  const p=pipe;pipe=null;if(!p)return;
  clearTimeout(p.timer);p.input?.destroy();p.output?.end()
 }
 function pump(){
  const p=pipe;if(!p.input||!p.output)return;
  clearTimeout(p.timer);p.output.writeHead(200,{'Content-Type':'application/octet-stream'});
  p.input.pipe(p.output);
 }
 let mirror='',answer='',screen=false;let tv='',pin='',token='',seen=0,attempt=0,until=0,state={},film='',size=0,queue=[],poll,web,part,lastWeb=0;
 function send(r,o={},code=200){if(!r||r.destroyed||r.writableEnded)return;r.writeHead(code,{'Content-Type':'application/json'});r.end(JSON.stringify(o))}
 function wait(r,fn){let t=setTimeout(fn,1100);r.once('close',()=>clearTimeout(t))}
 function cancel(){drop();mirror=answer='';if(part){send(part.r,{},410);part=null}film='';size=0}
 function reset(){studio.reset();cancel();send(web,{},401);send(poll,{cmd:'disconnect'});web=poll=null;queue=[];token=tv=pin='';state={};attempt=0}
 function deliver(){if(poll){send(poll,{paired:!!token,studio:studio.enabled(),...queue.shift()});poll=null}}
 function update(){if(web){send(web,{state,screen,capable,ownFile:!!film,sourceFile:film,mirror,answer,online:Date.now()-seen<5000,part:part&&{id:part.id,start:part.start,len:part.len,film}});web=null}}
 async function client(req,r,phone=false){
  r.setHeader('Cache-Control','no-store');if(['/','/devices','/studio'].includes(req.url)&&req.method==='GET'&&!phone&&req.headers.host===host){
   r.writeHead(200,{'Content-Type':'text/html;charset=utf-8','Content-Security-Policy':"default-src 'none'; script-src 'unsafe-inline'; style-src 'unsafe-inline'; img-src blob: data:; connect-src 'self'; frame-ancestors http://127.0.0.1:8765 http://localhost:8765 http://127.0.0.1:8766; base-uri 'none'"});
   return r.end(html.toString().replace('</body>','').replace('</html>','')+fs.readFileSync(__dirname+'/studio.html','utf8')+'</html>')
  }
  r.setHeader('X-Frame-Options','DENY');r.setHeader('Content-Security-Policy',"default-src 'none'; script-src 'unsafe-inline'; style-src 'unsafe-inline'; connect-src 'self'; frame-ancestors 'none'; base-uri 'none'");
  if(!phone&&req.headers.host!==host)return send(r,{},403);
  if(req.method==='GET'&&req.url==='/remote'){r.writeHead(200,{'Content-Type':'text/html;charset=utf-8'});return r.end(html)}
  if(req.method!=='POST'||(!phone&&req.headers.origin!=='http://'+host))return send(r,{},403);
  try{
   if(!phone&&req.url.startsWith('/studio/')){
    if(mobile||!token||req.headers.authorization!=='Bearer '+token)return send(r,{},401);
    if(queue.length>25||Date.now()-seen>5000)return send(r,{},409);
    lastWeb=Date.now();
    const active=token;
    await studio.client(req,r,send,item=>{if(token===active){queue.push(item);deliver()}});return
   }
   const max=req.url==='/part'?1048576:req.url==='/cmd'?98304:1024;
   if(!(Number(req.headers['content-length'])<=max))return send(r,{},413);
   let chunks=[];for await(const b of req)chunks.push(b);
   const body=Buffer.concat(chunks),o=req.url==='/part'?{}:JSON.parse(body);
   if(req.url==='/pair'){
    if(!tv||Date.now()-seen>5000||Date.now()>until||token||attempt>=6)return send(r,{},409);
    if(o.pin!==pin){attempt++;return send(r,{},403)}
    mobile=phone;token=random();lastWeb=Date.now();deliver();console.log('Remote paired');return send(r,{token});
   }
   if(mobile!==phone||!token||req.headers.authorization!=='Bearer '+token)return send(r,{},401);
   lastWeb=Date.now();
   if(req.url==='/next'){update();web=r;if(part)update();else wait(r,()=>{if(web===r)update()});return}
   if(req.url==='/part'){
    if(!part||req.headers['x-id']!==part.id||body.length!==part.len)return send(r,{},410);
    const out=part.r;part=null;out.writeHead(200,{'Content-Length':body.length,'Content-Type':'application/octet-stream'});out.end(body);return send(r);
   }
   if(req.url!=='/cmd'||queue.length>30||Date.now()-seen>5000)return send(r,{},409);
   const cmd=o.cmd;
   if(cmd==='disconnect'){reset();return send(r)}
   if(cmd==='mirror'){
    if(!screen||state.mode==='away'||typeof o.sdp!=='string'||!o.sdp.startsWith('v=0')||o.sdp.length>65536)return send(r,{},409);
    cancel();mirror=random();queue=[{cmd,key:mirror,sdp:o.sdp}];send(r,{key:mirror});deliver();return
   }
   if(cmd==='pixel'){
    if(!phone||!capable||state.mode==='away')return send(r,{},409);
    cancel();const p=pipe={key:random()};
    p.timer=setTimeout(()=>{if(pipe===p)drop()},15000);
    queue=[{cmd,key:p.key}];send(r,{key:p.key});deliver();return
   }
   if(cmd==='movie'||cmd==='package'){
    if(cmd==='package'&&(!capable||o.size>268435456||state.mode==='away'))return send(r,{},409);
    if(!Number.isSafeInteger(o.size)||o.size<=0)return send(r,{},400);
    cancel();film=random();size=o.size;queue=[{cmd,film,size}];send(r,{film});
   }else{
    if(!['left','right','up','down','ok','back','home','menu','louder','quieter','toggle','stop','seek'].includes(cmd))return send(r,{},400);
    if(cmd==='stop'||cmd==='home'||((mirror||pipe)&&cmd==='back'))cancel();
    queue.push({cmd,pos:Math.max(0,Math.min(1,Number(o.pos)||0))});send(r);
   }
   deliver()
  }catch{send(r,{},400)}
 }
 const server=http.createServer((req,r)=>client(req,r));
 server.listen(port,'127.0.0.1',()=>console.log('http://'+host+'/'));
 server.on('error',e=>{console.error(e.code);process.exit(1)});
 setInterval(()=>{if(tv&&(Date.now()-seen>18000||(!token&&Date.now()>until)||(token&&Date.now()-lastWeb>(mobile?180000:30000))))reset()},2000).unref();
 return function(req,r){
  if(req.url.startsWith('/phone/')){
   if(req.method!=='POST'||req.headers.origin)return send(r,{},403);
   if(req.url.startsWith('/phone/stream?')){
    const p=pipe;
    if(!mobile||!token||req.headers.authorization!=='Bearer '+token||!p||p.input||req.url!=='/phone/stream?key='+p.key)return send(r,{},403);
    p.input=req;
    const finish=()=>{if(pipe===p)drop()};
    req.on('error',finish);req.on('end',()=>{send(r);finish()});r.on('close',finish);pump();return
   }
   if(!['/phone/pair','/phone/next','/phone/part','/phone/cmd'].includes(req.url))return send(r,{},404);
   req.url=req.url.slice(6);return client(req,r,true)
  }
  const q=new URLSearchParams(req.url.split('?')[1]),id=q.get('id');const u={pathname:req.url.split('?')[0]};
  if(!/^[a-f0-9]{32}$/.test(id||''))return send(r,{},400);
  if(u.pathname==='/remote/poll'){
   if(id!==tv){
    if(!/^\d{6}$/.test(q.get('pin')||''))return send(r,{cmd:'disconnect'});
    reset();tv=id;pin=q.get('pin');until=Date.now()+120000;
   }
   if(studio.enabled())studio.receive(q);if(q.get('mode')==='mirror')answer='';capable=q.get('pixel')==='1';screen=q.get('screen')==='1';seen=Date.now();state={mode:q.get('mode'),time:+q.get('time'),duration:+q.get('duration'),volume:+q.get('volume')};
   deliver();poll=r;if(queue.length)deliver();else wait(r,()=>{if(poll===r)deliver()});return
  }
  if(id!==tv)return send(r,{},403);
  if(token&&!mobile&&['/remote/art','/remote/frame'].includes(u.pathname))return studio.tv(req,r,q);
  if(u.pathname==='/remote/pixel'){
   const p=pipe;
   if(!mobile||!token||!p||p.output||q.get('key')!==p.key)return send(r,{},403);
   p.output=r;r.on('close',()=>{if(pipe===p)drop()});pump();return
  }
  if(u.pathname==='/remote/answer'){
   const k=q.get('key'),n=+req.headers['content-length'];
   if(!token||!mirror||k!==mirror||req.method!=='POST'||!(n>0&&n<=65536))return send(r,{},403);
   let buf=[];req.on('data',b=>buf.push(b));req.on('error',()=>r.destroy());
   req.on('end',()=>{
    let sdp=Buffer.concat(buf).toString('utf8');
    if(k!==mirror||!sdp.startsWith('v=0'))return send(r,{},409);
    answer=sdp;send(r);update();console.log('Mirror answer received');
   });return
  }
  if(u.pathname==='/remote/bye'){reset();return send(r)}
  const start=Number(q.get('start')),len=Number(q.get('len'));
  if(u.pathname!=='/remote/data'||!token||!film||film!==q.get('film')||!Number.isSafeInteger(start)||start<0||!Number.isInteger(len)||len<1||len>1048576||start+len>size)return send(r,{},403);
  if(part)send(part.r,{},410);
  part={r,start,len,id:random()};update();
  let t=setTimeout(()=>{if(part?.r===r){part=null;send(r,{},504)}},12000);
  r.once('close',()=>{clearTimeout(t);if(part?.r===r)part=null});
 };
};


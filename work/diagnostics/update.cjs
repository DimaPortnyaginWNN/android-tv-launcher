'use strict';
const fs=require("node:fs"),path=require("node:path"),http=require("node:http"),https=require("node:https"),crypto=require("node:crypto");
const base=__dirname, root=path.resolve(base,'../..');
const read=f=>fs.readFileSync(path.join(base,f));
const test=process.argv.includes('--test'),first=process.argv.includes('--first')||test;
const local=JSON.parse(read('local.json'));
const host=test?'127.0.0.1':local.pc,device=test?host:local.projector,port=test?38645:38643,download=test?38646:8080;
let release=JSON.parse(read('release.json'));
let apk=fs.readFileSync(path.join(root,'outputs',release.name));
const hash=b=>crypto.createHash('sha256').update(b).digest('hex');
if(hash(apk)!==release.sha256)throw Error('Incorrect build');
const key='Bearer '+read('token').toString('ascii').trim();
const listeners=[];
const remote=process.argv.includes('--remote')?require('./remote.cjs')(38642,()=>release,(info,bytes)=>{release=info;apk=bytes}):null;
const handle=secure=>(req,res)=>{
 if(!remote)res.setHeader('Connection','close');res.setHeader('Cache-Control','no-store');res.setHeader('X-Content-Type-Options','nosniff');
 function refuse(){res.writeHead(404);res.end();}
 if(secure&&remote&&req.socket.remoteAddress.startsWith(host.slice(0,host.lastIndexOf('.')+1))&&req.url.startsWith('/phone/'))return remote(req,res);
 if(req.socket.remoteAddress!==device||(!['GET','HEAD'].includes(req.method)&&!(secure&&req.method==='POST'&&(req.url==='/report'||(remote&&(req.url.startsWith('/remote/answer?')||req.url.startsWith('/remote/frame?')))))))return refuse();
 if(secure&&req.headers.authorization!==key)return refuse();
 if(secure&&req.url==='/report'&&req.method==='POST'){
  const n=Number(req.headers['content-length']);
  if(req.headers['content-type']!=='application/json'||!(n>0&&n<=1048576))return refuse();
  const items=[];req.on('data',b=>items.push(b));req.on('error',()=>res.destroy());
  req.on('end',()=>{
   try{
    const o=JSON.parse(Buffer.concat(items));
    if(o.schema!==1||!Array.isArray(o.favorites)||o.favorites.length>4000||!o.favorites.every(x=>typeof x.id==='string'&&typeof x.name==='string'&&typeof x.available==='boolean'))return refuse();
    const filename=(o.apps?'report-':'favorites-')+Date.now()+'.json';
    if(!test)fs.writeFileSync(path.join(base,filename),JSON.stringify(o,null,2),{flag:'wx'});
    console.log('Favorites received',o.favorites.length,filename);res.writeHead(201);res.end();
   }catch{refuse()}
  });return;
 }
 if(secure&&remote&&req.url.startsWith('/remote/'))return remote(req,res);
 if(secure&&req.url==='/version'){console.log(new Date().toISOString(),'Version check',release.name);res.writeHead(200,{'Content-Type':'application/json'});res.end(JSON.stringify(release));return;}
 if(secure?req.url!='/apk':!['/','/tv.apk'].includes(req.url))return refuse();
 res.writeHead(200,{'Content-Type':'application/vnd.android.package-archive','Content-Length':apk.length,'Content-Disposition':'attachment; filename="'+release.name+'"'});
 if(req.method==='GET')res.on('finish',()=>console.log(new Date().toISOString(),secure?'OTA':'Initial',release.name,apk.length));
 res.end(apk);
};
if(process.argv.includes('--offline')){
 const run=(secure,url,ip=device,authorization=key)=>{
  let code=0,body;
  handle(secure)({socket:{remoteAddress:ip},url,method:'GET',headers:{authorization}},{setHeader(){},writeHead(c){code=c},on(){},end(data){body=data}});
  return [code,body];
 };
 if(hash(run(true,'/apk')[1])!==release.sha256||hash(run(false,'/')[1])!==release.sha256||run(true,'/apk',device,'bad')[0]!==404||run(false,'/','127.0.0.1')[0]!==404||run(false,'/../pass')[0]!==404)throw Error('offline test');
 console.log('Offline checks OK');process.exit(0);
}
const tls=https.createServer({pfx:read('receiver.p12'),passphrase:read('pass').toString().trim(),minVersion:'TLSv1.2'},handle(true));
listeners.push(tls);if(first)listeners.push(http.createServer(handle(false)));
function close(){for(const s of listeners){s.close();s.closeAllConnections();}}
const deadline=remote?null:setTimeout(close,test?12000:1800000);
for(const [i,s] of listeners.entries()){
 s.maxConnections=remote?24:6;s.requestTimeout=remote?0:15000;s.headersTimeout=12000;s.setTimeout(30000);
 s.on('error',e=>{console.error(e.code);clearTimeout(deadline);close();if(remote)process.exit(1);process.exitCode=1;});
 s.listen(i?download:port,host,()=>console.log('Ready',host,s.address().port,release.name));
}
if(test){
 const cert=new crypto.X509Certificate(read('receiver.cer'));
 const call=(secure,route,auth)=>new Promise((resolve,reject)=>{
  const opts={hostname:host,port:secure?port:download,path:route,headers:{Authorization:auth},agent:false,ca:cert.toString(),checkServerIdentity:(_,peer)=>require('node:tls').checkServerIdentity(local.pc,peer)};
  (secure?https:http).get(opts,r=>{let b=[];r.on('data',v=>b.push(v));r.on('end',()=>resolve([r.statusCode,Buffer.concat(b)]));}).on('error',reject);
 });
 setTimeout(async()=>{
  try{
   const report=(auth,favorites)=>new Promise((resolve,reject)=>{
    const payload=JSON.stringify({schema:1,favorites});
    const q=https.request({hostname:host,port,path:'/report',method:'POST',ca:cert.toString(),checkServerIdentity:(_,peer)=>require('node:tls').checkServerIdentity(local.pc,peer),headers:{Authorization:auth,'Content-Type':'application/json','Content-Length':Buffer.byteLength(payload)}},r=>{r.resume();resolve(r.statusCode)});
    q.on('error',reject);q.end(payload)
   });
   if(await report('bad',[])!==404||await report(key,[{}])!==404||await report(key,[{id:'one',name:'One',available:true},{id:'two',name:'Two',available:false}])!==201)throw Error('favorites test');
   const data=await call(true,'/version',key),v=JSON.parse(data[1]);
   if(v.code!==release.code||hash((await call(true,'/apk',key))[1])!==v.sha256||hash((await call(false,'/',''))[1])!==v.sha256)throw Error('package mismatch');
   if((await call(true,'/apk','bad'))[0]!==404||(await call(false,'/version',''))[0]!==404||(await call(false,'/../pass',''))[0]!==404)throw Error('route check');
   console.log('OK: pinned TLS, access checks, initial and OTA SHA-256 verified');
  }finally{clearTimeout(deadline);close();}
 },300);
}



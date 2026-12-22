'use strict';
const fs=require('node:fs'),path=require('node:path'),crypto=require('node:crypto'),exec=require('node:util').promisify(require('node:child_process').execFile);
const tools=process.env.ANDROID_BUILD_TOOLS||path.resolve(__dirname,'../sdk/android-15'),out=path.resolve(__dirname,'../../outputs');
const hash=b=>crypto.createHash('sha256').update(b).digest('hex');
const fingerprint='b708fc46d29ec49214bf0b1054b23481ba0bcb9e268539cdd7108066a5cd4560';
async function verify(file){
 const options={windowsHide:true,timeout:30000,maxBuffer:2e6};
 const cert=await exec('java.exe',['-XX:-UsePerfData','-jar',path.join(tools,'lib/apksigner.jar'),'verify','--print-certs',file],options);
 if(!cert.stdout.includes('Signer #1 certificate SHA-256 digest: '+fingerprint)||cert.stdout.includes('Signer #2'))throw Error('signature');
 const {stdout}=await exec(path.join(tools,'aapt2.exe'),['dump','badging',file],options);
 const hit=stdout.match(/^package: name='tv\.gugelgpt\.home' versionCode='(\d+)' versionName='([\d.]+)'/m);
 if(!hit)throw Error('package');
 return {code:Number(hit[1]),version:hit[2]};
}
module.exports=function studio(current,apply){
 let processing=false,generation=0;
 let art=null,frame=null,state=null,requested=0,stamp=0,publishing=false;
 return {
 reset(){generation++;requested=0;frame=art=state=null;stamp=0},
 enabled(){return Date.now()-requested<8500},
 receive(q){const s=q.get('studio');if(!s)return;try{state=JSON.parse(Buffer.from(s,'base64url'))}catch{}},
 tv(req,r,q){
  if(req.method==='GET'&&art&&q.get('key')===art.key&&req.url.startsWith('/remote/art?')){
   r.writeHead(200,{'Content-Length':art.bytes.length});r.end(art.bytes);return
  }
  if(req.method==='POST'&&req.url.startsWith('/remote/frame?')&&this.enabled()&&+req.headers['content-length']<=524288){
   const parts=[];req.on('data',b=>parts.push(b));req.on('error',()=>r.destroy());req.on('end',()=>{if(this.enabled()){frame=Buffer.concat(parts);stamp=Date.now()}r.end()});return
  }
  r.writeHead(403);r.end()
 },
 async client(req,r,send,push){
  const route=req.url;
  if(/^\/studio\/wall[012]$/.test(route)){
   req.resume();r.writeHead(200,{'Content-Type':'image/png'});return fs.createReadStream(path.resolve(__dirname,'../tv/assets/bg'+route.slice(-1)+'.png')).pipe(r)
  }
  if(route==='/studio/status'){req.resume();requested=Date.now();return send(r,{state,stamp,release:current()})}
  if(route==='/studio/image'&&frame){req.resume();r.writeHead(200,{'Content-Type':'image/jpeg'});return r.end(frame)}
  const n=+req.headers['content-length'];
  if(!(n>0&&n<=(route==='/studio/publish'?67108864:route==='/studio/art'?6291456:8192)))return send(r,{},413);
  const chunks=[];for await(const b of req)chunks.push(b);
  const bytes=Buffer.concat(chunks);
  if(route==='/studio/publish'){
   if(publishing)return send(r,{},409);publishing=true;
   const tmp=path.join(__dirname,'build-'+crypto.randomUUID()+'.apk');
   try{
    fs.writeFileSync(tmp,bytes,{flag:'wx'});
    const info=await verify(tmp);
    if(info.code<=current().code)return send(r,{},409);
    const sha256=hash(bytes),name='GugelGPT-TV-'+info.version+'-'+sha256.slice(0,10)+'.apk';
    const meta={name,code:info.code,sha256};
    fs.copyFileSync(tmp,path.join(out,name),fs.constants.COPYFILE_EXCL);
    fs.writeFileSync(tmp+'.json',JSON.stringify(meta));fs.renameSync(tmp+'.json',path.join(__dirname,'release.json'));
    apply(meta,bytes);return send(r,meta)
   }catch{return send(r,{},422)}finally{publishing=false;if(fs.existsSync(tmp))fs.unlinkSync(tmp)}
  }
  if(!state)return send(r,{},409);
  if(route==='/studio/art'){
   const pkg=req.headers['x-package']||'';
   if((pkg&&!state.pins.some(x=>x[0]===pkg))||state.busy||state.dirty)return send(r,{},409);
   if(processing)return send(r,{},409);
   const id=generation;
   let payload=bytes,depth=false;
   if(!pkg&&req.headers['x-depth']==='1'&&state.canvas?.autoDepth!==undefined){
    processing=true;
    try{
     if(bytes.length+331780>6291456)return send(r,{},413);
     const map=await require('./depth/infer.cjs')(bytes);
     if(map.length!==331776)throw Error('map');
     payload=Buffer.concat([bytes,map,Buffer.from('GD14')]);depth=true
    }catch(e){console.warn('Depth calculation failed:',e.name)}
    finally{processing=false}
   }
   if(id!==generation||!state||state.busy||state.dirty||r.destroyed)return send(r,{},409);
   art={key:crypto.randomBytes(16).toString('hex'),bytes:payload};push({cmd:'studio',op:'art',key:art.key,pkg});return send(r,{depth})
  }
  if(route!=='/studio/control')return send(r,{},404);
  const {op,index,value,pkg}=JSON.parse(bytes);
  if(op==='canvas'&&state.canvas){push({...JSON.parse(bytes),cmd:'studio'});return send(r)}
  if(!['frame','style','move','undo','save','resetIcon','update'].includes(op))return send(r,{},400);
  push({cmd:'studio',op,index,value,pkg});send(r)
 }
 }
};
module.exports.verify=verify;

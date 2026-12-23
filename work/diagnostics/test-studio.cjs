const assert=require('node:assert/strict'),http=require('node:http'),fs=require('node:fs');
const api=require('./remote.cjs')(18851,()=>({code:9999})),host='http://127.0.0.1:18851',id='abcd'.repeat(8);
const tv=http.createServer(api);
tv.listen(18852,'127.0.0.1',async()=>{
try{
 let token='';
 const pc=(route,o,headers={})=>fetch(host+'/'+route,{method:'POST',headers:{Origin:host,Authorization:'Bearer '+token,...headers},body:Buffer.isBuffer(o)?o:JSON.stringify(o||{})});
 const send=(path,o)=>fetch('http://127.0.0.1:18852/remote/'+path.replace('?','?id='+id+'&'),o);
 const state={canvas:{autoDepth:false},v:[0,1,0,0,0,0,0,0,0,0,2],ready:true,pins:[['demo','Demo',false]]};
 const poll=async()=>await (await send('poll?mode=home&studio='+Buffer.from(JSON.stringify(state)).toString('base64url'))).json();
 const page=await (await fetch(host+'/devices')).text();
 assert(page.includes('id="studio"'));new Function([...page.matchAll(/<script>([\s\S]*?)<\/script>/g)].map(x=>x[1]).join('\n'));
 assert.equal((await pc('studio/status')).status,401);
 await send('poll?pin=378210');
 token=(await (await pc('pair',{pin:'378210'})).json()).token;assert(token);
 await pc('studio/status');assert((await poll()).studio);
 assert.deepEqual((await (await pc('studio/status')).json()).state,state);
 for(const op of ['canvas','style','move','undo','save','update','resetIcon','frame']){
 assert((await pc('studio/control',{op,index:0,value:1,pkg:'demo'})).ok);assert.equal((await poll()).op,op)}
 assert.equal((await pc('studio/control',{op:'bad'})).status,400);
 const buf=Buffer.from('test-image');
 assert((await send('frame?',{method:'POST',body:buf})).ok);
 assert.deepEqual(Buffer.from(await (await pc('studio/image')).arrayBuffer()),buf);
 assert.equal((await pc('studio/art',buf,{'X-Package':'unknown'})).status,409);
 assert((await pc('studio/art',buf,{'X-Package':'demo'})).ok);
 const key=(await poll()).key;assert(key);assert.equal(await (await send('art?key='+key)).text(),buf.toString());
 const img=require('./depth/node_modules/pngjs').PNG.sync.read(fs.readFileSync(__dirname+'/../tv/assets/bg0.png'));
 const photo=require('./depth/node_modules/jpeg-js').encode(img,94).data;
 await poll();
 const response=await pc('studio/art',photo,{'X-Depth':'1'});
 assert.equal((await response.json()).depth,true);
 const key2=(await poll()).key;assert(key2);
 const payload=Buffer.from(await (await send('art?key='+key2)).arrayBuffer());
 assert(payload.subarray(0,photo.length).equals(photo));
 assert.equal(payload.subarray(-4).toString(),'GD14');
 assert.equal(payload.length,photo.length+331780);
 assert(payload.subarray(photo.length,-4).equals(fs.readFileSync(__dirname+'/../tv/assets/bg0.depth')));
 console.log('Depth map and original JPEG verified');
 assert.equal((await pc('studio/publish',buf)).status,422);
 assert.equal((await pc('studio/publish',fs.readFileSync(__dirname+'/../../outputs/GugelGPT-TV-1.1.1.apk'))).status,409);
 console.log('OK: editor, PIN, commands, preview, icons, invalid and stale APK');process.exit(0)
}catch(e){console.error(e);process.exit(1)}
});

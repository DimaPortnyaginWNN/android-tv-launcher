'use strict';
// Depth Anything V2 Small, ONNX export by fabio-sim (v2.0.0).
const {Worker,isMainThread,parentPort,workerData}=require('node:worker_threads');
const fs=require('node:fs');
async function estimate(bytes){
 const {data:rgb,width,height}=require('jpeg-js').decode(bytes,{maxResolutionInMP:2,maxMemoryUsageInMB:96});
 if(width!==1536||height!==864)throw Error('size');
 const ort=require('onnxruntime-web');ort.env.wasm.numThreads=1;
 const model=fs.readFileSync(__dirname+'/dynamic.onnx');
 if(require('node:crypto').createHash('sha256').update(model).digest('hex')!=='46c4e8eeda3a27f34701831b6a2ec7753d7b38779b215acb5633424703deed8f')throw Error('model');
 const session=await ort.InferenceSession.create(model,{executionProviders:['wasm']});
 const w=560,h=322,n=w*h,input=new Float32Array(3*n);
 for(let y=0;y<h;y++)for(let x=0;x<w;x++){
  const center=(Math.floor((y+.5)*height/h)*width+Math.floor((x+.5)*width/w))*4;
  for(let k=0;k<3;k++){
   let sum=0;for(let j=-1;j<=1;j++)for(let i=-1;i<=1;i++)sum+=rgb[center+4*(j*width+i)+k];
   input[k*n+y*w+x]=(sum/2295-[.485,.456,.406][k])/[.229,.224,.225][k]
  }
 }
 const {depth}=await session.run({image:new ort.Tensor('float32',input,[1,3,h,w])});
 const data=depth.data;if(data.length!==n)throw Error('shape');
 const sorted=data.slice().sort(),low=sorted[Math.floor(n*.02)],high=sorted[Math.floor(n*.98)];
 if(!(high>low))throw Error('flat');
 const norm=v=>Math.max(0,Math.min(255,Math.round((v-low)*255/(high-low))));
 // Otsu split constrained to avoid covering most of the photograph.
 const hist=new Uint32Array(256);let sum=0;
 for(const v of data){const b=norm(v);hist[b]++;sum+=b}
 let best=-1,split=128,count=0,partial=0;
 for(let i=0;i<255;i++){
  count+=hist[i];partial+=i*hist[i];
  if(count<n*.59||count>n*.91)continue;
  const score=count*(n-count)*(partial/count-(sum-partial)/(n-count))**2;
  if(score>best){best=score;split=i}
 }
 const out=Buffer.alloc(768*432);
 for(let y=0;y<432;y++)for(let x=0;x<768;x++){
  const u=Math.max(0,Math.min(w-1.001,(x+.5)*w/768-.5)),v=Math.max(0,Math.min(h-1.001,(y+.5)*h/432-.5));
  const i=Math.floor(v)*w+Math.floor(u),dx=u%1,dy=v%1;
  const z=norm((1-dy)*((1-dx)*data[i]+dx*data[i+1])+dy*((1-dx)*data[i+w]+dx*data[i+w+1]));
  out[y*768+x]=Math.round(z<=split?127*z/Math.max(1,split):128+127*(z-split)/(255-split))
 }
 return out
}
if(!isMainThread)estimate(Buffer.from(workerData)).then(b=>parentPort.postMessage(b));
module.exports=bytes=>new Promise((resolve,reject)=>{
 const worker=new Worker(__filename,{workerData:bytes});
 const timer=setTimeout(()=>{worker.terminate();reject(Error('timeout'))},75000);
 worker.once('message',map=>{clearTimeout(timer);resolve(Buffer.from(map));worker.terminate()});
 worker.once('error',e=>{clearTimeout(timer);reject(e)});
 worker.once('exit',()=>{clearTimeout(timer);reject(Error('stopped'))})
})

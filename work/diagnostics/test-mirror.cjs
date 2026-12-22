const http=require('node:http'),fs=require('node:fs'),path=require('node:path'),{spawn}=require('node:child_process');
const remote=require('./remote.cjs')(18766),host='127.0.0.1';
const read=f=>fs.readFileSync(path.join(__dirname,f),'utf8');
let chrome;
const finish=(msg,code=1)=>{console.log(msg);if(chrome)chrome.kill();process.exit(code)};
const end='?id='+'a'.repeat(32);
const html=read('../tv/assets/mirror.html').replace('default-src',"connect-src 'self'; default-src").replace('</script>',`
let mode='home',id='${end}',live=false;
const TV={playing(){mode='mirror';live=true},failed(){fetch('/fail-webRTC')},ended(){mode='home'},answer(sdp){fetch('/remote/answer'+id+'&key='+key,{method:'POST',body:sdp})}};
let key;
async function tvloop(){
 while(true){
 const d=await (await fetch('/remote/poll'+id+'&screen=1&mode='+mode+'&pin=467491')).json();
 if(d.cmd==='mirror'){key=d.key;mode='connecting';await receive(d.sdp)}
 if(d.cmd==='stop'){pc.close();fetch('/pass');return}
 }
}
tvloop();
setInterval(async()=>{
 if(!live||!pc)return;
 let v=0,a=0;
 (await pc.getStats()).forEach(x=>{if(x.type==='inbound-rtp'){if(x.kind==='audio')a=x.totalAudioEnergy;else v=x.framesDecoded}});
 if(a>0&&v>5&&video.videoWidth>0&&video.currentTime>0.1){live=false;fetch('/stats?audio='+a+'&frames='+v);}
},300)
</script>`);
const sender=read('remote.html').replace('navigator.mediaDevices.getDisplayMedia({','makeStream({').replace('</script>',`
function makeStream(){
 const canvas=document.createElement('canvas'),c=canvas.getContext('2d');
 setInterval(()=>{c.fillStyle=Math.random()>.5?'red':'blue';c.fillRect(0,0,300,150)},50);
 let st=canvas.captureStream(20),ctx=new AudioContext(),dest=ctx.createMediaStreamDestination(),osc=ctx.createOscillator();
 osc.connect(dest);osc.start();st.addTrack(dest.stream.getAudioTracks()[0]);return st;
}
setTimeout(()=>{$('pin').value='467491';$('pair').requestSubmit()},1600);
const auto=setInterval(()=>{if(token&&!$('share').disabled){clearInterval(auto);startCast()}},200);
setInterval(async()=>{if(cast&&cast.live&&(await(await fetch('/check')).text())==='ok'){closeCast()}},300)
</script><iframe src="/tv" width="360" height="240"></iframe>`);
let good=false;
http.createServer((q,r)=>{
 if(q.url!='/next')console.log(q.url.split('&')[0].slice(0,40));if(q.url.startsWith('/remote/'))return remote(q,r);
 if(q.url.startsWith('/stats?')){console.log(q.url);good=true;return r.end()}
 if(q.url==='/check')return r.end(good?'ok':'');
 if(q.url.startsWith('/fail'))finish(q.url);
 if(q.url==='/pass'&&good)finish('PASS: Chrome WebRTC audio, video, stop',0);
 if(q.url==='/'||q.url==='/tv'){r.writeHead(200,{'Content-Type':'text/html;charset=utf-8'});return r.end(q.url==='/'?sender:html)}
 const req=http.request({hostname:host,port:18766,path:q.url,method:q.method,headers:{...q.headers,host:host+':18766',origin:'http://'+host+':18766'}},resp=>{r.writeHead(resp.statusCode,resp.headers);resp.pipe(r)});q.pipe(req)
}).listen(18767,host,()=>{
 chrome=spawn('C:/Program Files/Google/Chrome/Application/chrome.exe',['--headless','--no-first-run','--disable-background-networking','--mute-audio','--autoplay-policy=no-user-gesture-required','--user-data-dir='+fs.mkdtempSync(path.join(require('os').tmpdir(),'gugel-tv-')),'http://127.0.0.1:18767/'],{windowsHide:true,stdio:['ignore','ignore','pipe']});
 chrome.stderr.on('data',d=>console.log(d.toString().slice(0,150)));chrome.on('exit',c=>console.log('chrome exit',c));setTimeout(()=>finish('timeout'),16000)
})

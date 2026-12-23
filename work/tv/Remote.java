package tv.gugelgpt.home;
import android.app.*;
import android.graphics.Color;
import android.media.*;
import android.os.*;
import android.view.*;
import android.widget.*;
import java.util.*;
import java.io.*;
import java.security.SecureRandom;
import javax.net.ssl.HttpsURLConnection;
import org.json.JSONObject;

final class Remote {
 final Home a;
 final Handler ui=new Handler(Looper.getMainLooper());
 volatile String session="",status="&mode=home",pin;
 volatile boolean paired;
 Pixel pixel; Mirror mirror; boolean active,ready;
 String mode="home";
 AlertDialog prompt;
 Dialog cinema;
 MediaPlayer player;
 Source source;
 final Studio studio; volatile boolean designing;
 Remote(Home home){a=home;studio=new Studio(home,this);}
 void show(){if(Pairing.host(a).isEmpty()){Pairing.prompt(a);return;}
  if(paired){
   new AlertDialog.Builder(a).setTitle("Пульт подключён").setMessage("Чтобы сменить устройство, отключи текущий пульт и снова открой «Пульт».").setPositiveButton("Отключить",(d,i)->end()).setNegativeButton("Назад",null).show();return;
  }
  end();
  String id=UUID.randomUUID().toString().replace("-","");
  pin=String.format(Locale.US,"%06d",new SecureRandom().nextInt(1000000));
  session=id;
  prompt=new AlertDialog.Builder(a).setTitle("Пульт • Телефон или ПК").setMessage("Соединяемся с ПК…\nОткройте на ПК http://127.0.0.1:38642").setNegativeButton("Отмена",(d,i)->end()).create();
  prompt.setOnCancelListener(d->end());prompt.show();
  ui.post(tick);
  new Thread(()->loop(id),"TV remote").start();
 }
 void loop(String id){
  long last=SystemClock.elapsedRealtime(),start=last;
  boolean shown=false;
  while(id.equals(session)){
   try{
    if(!paired&&SystemClock.elapsedRealtime()-start>120000)break;
    ByteArrayOutputStream buf=new ByteArrayOutputStream();
    Update.load(a,"remote/poll?id="+id+(paired?"":"&pin="+pin)+status+"&screen=1&pixel=1",buf,98304);
    JSONObject data=new JSONObject(buf.toString("UTF-8"));
    last=SystemClock.elapsedRealtime();
    boolean first=!shown;shown=true;
    ui.post(()->{
     if(!id.equals(session))return;
     if(first&&prompt!=null)prompt.setMessage("Введите код на телефоне или ПК. Devices может видеть главный экран и менять оформление.\n\n"+pin.substring(0,3)+"  "+pin.substring(3)+"\n\nhttp://127.0.0.1:38642   •   2 минуты");
     if(!paired&&data.optBoolean("paired")){
      paired=true;if(prompt!=null)prompt.dismiss();prompt=null;
      a.desk.invalidate();a.msg("Пульт подключён");
     }
     designing=data.optBoolean("studio");String cmd=data.optString("cmd","");
     if(cmd.equals("disconnect"))end();
     else if(paired&&!cmd.isEmpty())try{command(cmd,data);}catch(Exception e){fail();}
    });
   }catch(Exception e){
    if(SystemClock.elapsedRealtime()-last>14000)break;
    SystemClock.sleep(900);
   }
  }
  ui.post(()->{if(session.equals(id)){end();a.msg("Связь с ПК прервана. Запусти GugelGPT Remote на компьютере.");}});
 }
 final Runnable tick=new Runnable(){
  public void run(){
   if(session.isEmpty())return;
   try{
    int time=ready?player.getCurrentPosition():0,duration=ready?player.getDuration():0;
    int vol=a.audio.getStreamVolume(3)*100/Math.max(1,a.audio.getStreamMaxVolume(3));
    status="&mode="+(active?mode:"away")+"&time="+time+"&duration="+duration+"&volume="+vol+(paired&&designing?studio.status():"");
   }catch(Exception ignored){}
   ui.postDelayed(this,450);
  }
 };
 void pause(){studio.rollback();active=false;if(pixel!=null||mirror!=null||player!=null)stop("home");}
 void end(){
  studio.reset();designing=false;String id=session;session="";paired=false;ui.removeCallbacks(tick);
  if(prompt!=null)prompt.dismiss();prompt=null;stop("home");a.desk.invalidate();
  if(!id.isEmpty())new Thread(()->{try{Update.load(a,"remote/bye?id="+id,new ByteArrayOutputStream(),256);}catch(Exception ignored){}}).start();
 }
 void command(String cmd,JSONObject o)throws Exception{
  boolean frame=cmd.equals("studio")&&o.optString("op").equals("frame");
  if(active&&!frame&&a.desk.interact()&&Arrays.asList("up","down","left","right","ok","menu","home","back").contains(cmd))return;
  if(cmd.equals("louder")||cmd.equals("quieter")){a.audio.adjustStreamVolume(3,cmd.equals("louder")?1:-1,AudioManager.FLAG_SHOW_UI);return;}
  if(cmd.equals("studio")){try{studio.action(o);}catch(Exception ex){studio.note("Ошибка команды Devices");}return;}
  if(!active)return;
  if(cmd.equals("package")){stop("home");Transfer.receive(this,o.getString("film"),o.getLong("size"));return;}
  if(cmd.equals("pixel")){stop("connecting");pixel=new Pixel(this,o.getString("key"));pixel.open();return;}
  if(cmd.equals("mirror")){
   stop("connecting");
   try{mirror=new Mirror(this,o.getString("key"));mirror.open(o.getString("sdp"));}catch(Exception e){stop("mirrorError");a.msg("Не удалось запустить WebView");}
   return;
  }
  if((pixel!=null||mirror!=null)&&cmd.equals("back")){stop("home");return;}
  if(cmd.equals("movie")){play(o.getString("film"),o.getLong("size"));return;}
  if(cmd.equals("home")||cmd.equals("stop")){
   stop("home");
   if(cmd.equals("home")){
    Home.Desk d=a.desk;
    if(d.sources||d.preview)d.cancelPhoto();
    if(d.library)d.leaveGrid();
    if(d.panel)d.panel(false);
    if(d.styling)d.finishStyle(false);
    d.drawer.setOpen(false);if(d.menu.expanded)d.toggleMenu();d.select(1,0);d.invalidate();
   }return;
  }
  if(player!=null){
   if(cmd.equals("back"))stop("home");
   else if(ready){
    if(cmd.equals("toggle")||cmd.equals("ok")){
     if(player.isPlaying()){player.pause();mode="paused";}else{player.start();mode="playing";}
    }else if(cmd.equals("seek")||cmd.equals("left")||cmd.equals("right")){
     int duration=player.getDuration(),pos=cmd.equals("seek")?(int)(duration*o.optDouble("pos")):player.getCurrentPosition()+(cmd.equals("left")?-10000:10000);
     player.seekTo(Math.min(duration-1,Math.max(0,pos)),MediaPlayer.SEEK_CLOSEST_SYNC);
    }
   }return;
  }
  if(!a.hasWindowFocus())return;
  if(cmd.equals("menu")||cmd.equals("up")&&!a.desk.drawer.open&&a.desk.homeVisible()&&!a.desk.menu.expanded&&a.desk.col-a.desk.first<a.desk.layout.cols()){a.desk.toggleMenu();return;}
  if(cmd.equals("back")){a.onBackPressed();return;}
  int k=Arrays.asList("up","down","left","right","ok").indexOf(cmd);
  if(k<0)return;
  long t=SystemClock.uptimeMillis();
  a.dispatchKeyEvent(new KeyEvent(t,t,0,19+k,0));
  a.dispatchKeyEvent(new KeyEvent(t,t,1,19+k,0));
 }
 void fail(){stop("error");a.msg("Не удалось воспроизвести. Проверь связь и формат видео.");}
 void stop(String next){
  mode=next;ready=false;if(pixel!=null){Pixel p=pixel;pixel=null;p.close();}if(mirror!=null){Mirror oldMirror=mirror;mirror=null;oldMirror.close();}
  if(source!=null)source.close();source=null;
  MediaPlayer old=player;player=null;
  Dialog d=cinema;cinema=null;if(d!=null)d.dismiss();
  if(old!=null)new Thread(()->{try{old.release();}catch(Exception ignored){}}).start();
 }
 void play(String film,long size){
  stop("loading");
  cinema=new Dialog(a,android.R.style.Theme_Material_NoActionBar_Fullscreen);
  FrameLayout frame=new FrameLayout(a);frame.setBackgroundColor(Color.BLACK);
  SurfaceView screen=new SurfaceView(a);frame.addView(screen);
  ProgressBar spinner=new ProgressBar(a);frame.addView(spinner,new FrameLayout.LayoutParams(-2,-2,Gravity.CENTER));
  cinema.setContentView(frame);cinema.getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
  cinema.setOnCancelListener(d->stop("home"));
  cinema.setOnKeyListener((d,k,e)->{
   String cmd=k==21?"left":k==22?"right":k==23||k==66||k==85?"toggle":k==86?"stop":null;
   if(cmd==null)return false;if(e.getAction()==0&&e.getRepeatCount()==0)try{command(cmd,null);}catch(Exception ignored){}return true;
  });
  MediaPlayer mp=player=new MediaPlayer();
  Source src=source=new Source(session,film,size);
  mp.setOnErrorListener((m,w,x)->{if(player==m)fail();return true;});
  mp.setOnCompletionListener(m->{if(player==m)stop("done");});
  mp.setOnVideoSizeChangedListener((m,w,h)->{
   if(m!=player||w<=0||h<=0)return;
   frame.post(()->{if(player!=m)return;float scale=Math.min(frame.getWidth()/(float)w,frame.getHeight()/(float)h);
    if(scale>0)screen.setLayoutParams(new FrameLayout.LayoutParams(Math.round(w*scale),Math.round(h*scale),Gravity.CENTER));});
  });
  mp.setOnPreparedListener(m->{if(m==player){spinner.setVisibility(View.GONE);ready=true;m.start();mode="playing";}});
  screen.getHolder().addCallback(new SurfaceHolder.Callback(){
   boolean started;
   public void surfaceCreated(SurfaceHolder holder){
    if(player!=mp||started)return;started=true;
    try{mp.setDisplay(holder);mp.setDataSource(src);mp.prepareAsync();}catch(Exception ex){fail();}
   }
   public void surfaceChanged(SurfaceHolder h,int f,int w,int v){}
   public void surfaceDestroyed(SurfaceHolder h){if(mp==player)stop("home");}
  });
  cinema.show();cinema.getWindow().getDecorView().setSystemUiVisibility(5894);
 }
 final class Source extends MediaDataSource {
  final long length;
  final String url;
  final byte[] block=new byte[1048576];
  long base=-1;int valid;
  volatile boolean closed;
  volatile HttpsURLConnection pending;
  Source(String id,String film,long size){length=size;url="remote/data?id="+id+"&film="+film;}
  public long getSize(){return length;}
  public void close(){closed=true;HttpsURLConnection c=pending;if(c!=null)new Thread(c::disconnect).start();}
  public synchronized int readAt(long pos,byte[] dst,int off,int n)throws IOException{
   if(closed||pos>=length||pos<0)return -1;
   if(n==0)return 0;
   if(base<0||pos<base||pos>=base+valid){
    valid=0;int len=(int)Math.min(block.length,length-pos);
    try{
     HttpsURLConnection c=pending=Update.connect(a,url+"&start="+pos+"&len="+len);
     if(closed){c.disconnect();return -1;}
     try(DataInputStream in=new DataInputStream(c.getInputStream())){in.readFully(block,0,len);}
     base=pos;valid=len;
    }catch(Exception e){throw new IOException(e);}finally{pending=null;}
   }
   int i=(int)(pos-base),take=Math.min(n,valid-i);
   System.arraycopy(block,i,dst,off,take);return take;
  }
 }
}


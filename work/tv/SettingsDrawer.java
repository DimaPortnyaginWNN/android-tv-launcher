package tv.gugelgpt.home;

import android.animation.ValueAnimator;
import android.graphics.*;
import android.media.AudioManager;
import android.provider.Settings;
import android.view.animation.PathInterpolator;

final class SettingsDrawer {
 private static final String[] TITLES={"Wi-Fi","Bluetooth","Звук","Подключение пульта","Обновления","Диагностика","Настройки Android"};
 private static final String[] ICONS={"wifi","bt","volume",null,null,null,"gear"};
 private static final float LEFT=948, TOP=24, WIDTH=564, HEIGHT=816;
 private final Home home;
 private final Home.Desk desk;
 private final Paint line=new Paint(Paint.ANTI_ALIAS_FLAG);
 private final Path path=new Path();
 private final PathInterpolator ease=new PathInterpolator(.2f,0,0,1);
 private final String version;
 private ValueAnimator slide,focus;
 private float shown,center;
 private int index;
 boolean open;

 SettingsDrawer(Home a,Home.Desk d){
  home=a;desk=d;
  String v="";
  try{v=a.getPackageManager().getPackageInfo(a.getPackageName(),0).versionName;}catch(Exception ignored){}
  version=v;
  line.setStyle(Paint.Style.STROKE);line.setStrokeCap(Paint.Cap.ROUND);line.setStrokeJoin(Paint.Join.ROUND);
 }
 void setOpen(boolean value){
  if(open==value)return;
  open=value;
  if(slide!=null)slide.cancel();
  if(value){
   if(focus!=null)focus.cancel();
   index=0;center=HomeMenu.center(index);
   Update.probe(home);
  }
  slide=ValueAnimator.ofFloat(shown,value?1:0);
  slide.setDuration(value?320:230);slide.setInterpolator(ease);
  slide.addUpdateListener(v->{shown=(Float)v.getAnimatedValue();desk.invalidate();});
  slide.start();
 }
 void move(int dx,int dy){
  if(dx!=0){
   if(index==2){
    try{home.audio.adjustStreamVolume(AudioManager.STREAM_MUSIC,dx,0);}
    catch(Exception e){home.msg("Используй кнопки громкости");}
    desk.invalidate();
   }else if(dx<0)setOpen(false);
   return;
  }
  int next=HomeMenu.step(index,dy);
  if(next==index)return;
  index=next;
  if(focus!=null)focus.cancel();
  focus=ValueAnimator.ofFloat(center,HomeMenu.center(index));focus.setDuration(155);focus.setInterpolator(ease);
  focus.addUpdateListener(v->{center=(Float)v.getAnimatedValue();desk.invalidate();});focus.start();
 }
 void activate(){
  switch(index){
   case 0:home.setting(Settings.ACTION_WIFI_SETTINGS);break;
   case 1:home.setting(Settings.ACTION_BLUETOOTH_SETTINGS);break;
   case 2:home.setting(Settings.ACTION_SOUND_SETTINGS);break;
   case 3:setOpen(false);home.remote.show();break;
   case 4:Update.check(home);break;
   case 5:Diagnostics.show(home);break;
   case 6:home.setting(Settings.ACTION_SETTINGS);break;
  }
 }
 void touch(float x,float y){
  x-=LEFT+(1-shown)*(WIDTH+24);y-=TOP;
  if(x<0||x>WIDTH||y<0||y>HEIGHT||y<110&&x<116){setOpen(false);return;}
  int hit=HomeMenu.hit(y);
  if(hit<0)return;
  if(focus!=null)focus.cancel();index=hit;center=HomeMenu.center(hit);desk.invalidate();
  if(index==2&&x>=300){
   int max=home.audio.getStreamMaxVolume(3);
   try{home.audio.setStreamVolume(3,Math.max(0,Math.min(max,Math.round((x-310)/128*max))),0);}
   catch(Exception e){home.msg("Используй кнопки громкости");}
  }else activate();
 }
 private void icon(Canvas c,int i,float y,int color){
  if(ICONS[i]!=null){desk.ico(c,ICONS[i],66,y,33,color);return;}
  c.save();c.translate(66,y);line.setColor(color);line.setStrokeWidth(3);
  if(i==3){
   c.drawRoundRect(-9,-16,9,16,6,6,line);c.drawCircle(0,-7,3,line);c.drawLine(-2,6,2,6,line);
  }else if(i==4){
   c.drawLine(0,-14,0,6,line);c.drawLine(-7,-1,0,6,line);c.drawLine(0,6,7,-1,line);
   c.drawLine(-12,13,12,13,line);
  }else{
   path.rewind();path.moveTo(-15,0);path.lineTo(-8,0);path.lineTo(-3,-12);
   path.lineTo(3,12);path.lineTo(8,0);path.lineTo(15,0);c.drawPath(path,line);
  }
  c.restore();
 }
 void draw(Canvas c,int[] a){
  if(shown<=0)return;
  c.save();
  desk.rect(c,-2000,-2000,6000,6000,0,Math.round(135*shown)<<24);
  c.translate(LEFT+(1-shown)*(WIDTH+24),TOP);
  desk.rect(c,0,0,WIDTH,HEIGHT,44,(a[3]&0xffffff)|0xef000000);
  line.setStrokeWidth(3);line.setColor(a[0]);
  c.drawLine(76,68,51,68,line);c.drawLine(51,68,61,58,line);c.drawLine(51,68,61,78,line);
  desk.text(c,"Настройки",106,67,39,a[2],2,false);
  desk.ico(c,"avatar",WIDTH-64,68,56,0);
  desk.rect(c,24,128,516,234,30,(a[1]&0xffffff)|0xb0000000);
  desk.rect(c,24,382,516,234,30,(a[1]&0xffffff)|0xb0000000);
  desk.rect(c,24,636,516,78,30,(a[1]&0xffffff)|0xb0000000);
  desk.rect(c,24,center-39,516,78,30,a[0]);
  for(int i=0;i<TITLES.length;i++){
   float y=HomeMenu.center(i);boolean active=Math.abs(center-y)<38;
   int fg=active?a[3]:a[2],tint=active?a[3]:a[0];
   icon(c,i,y,tint);desk.text(c,TITLES[i],105,y,27,fg,active?2:1,false);
   if(i==2){
    float volume=home.audio.getStreamVolume(3)/(float)Math.max(1,home.audio.getStreamMaxVolume(3));
    desk.rect(c,310,y-4,128,8,4,(fg&0xffffff)|0x44000000);
    desk.rect(c,310,y-4,128*volume,8,4,fg);desk.rect(c,304+128*volume,y-10,12,20,6,fg);
    desk.text(c,Math.round(volume*100)+"%",485,y,21,fg,2,true);
   }else{
    if(i==4&&Update.available)desk.text(c,"Есть новая",413,y,20,tint,2,true);
    if(i==3&&home.remote.paired)desk.text(c,"На связи",420,y,20,tint,2,true);
    line.setColor(tint);line.setStrokeWidth(3);c.drawLine(497,y-7,504,y,line);c.drawLine(504,y,497,y+7,line);
   }
  }
  desk.text(c,index==2?"←  →   Громкость     OK   Настройки звука":"GugelGPT TV   /   "+version,WIDTH/2,764,21,a[0],1,true);
  c.restore();
 }
}

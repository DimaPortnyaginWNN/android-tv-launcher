package tv.gugelgpt.home;

import android.graphics.*;
import android.text.TextPaint;
import android.text.TextUtils;
import android.util.LruCache;
import java.util.*;

final class Favorites {
 final Paint pen=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);
 final Path path=new Path();
 final TextPaint label=new TextPaint(Paint.ANTI_ALIAS_FLAG);
 final LruCache<String,Bitmap> images=new LruCache<>(32);
 final Map<String,String> titles=new HashMap<>();
 final RectF target=new RectF(-28,-28,28,28);
 Favorites(){
  pen.setStrokeCap(Paint.Cap.ROUND);pen.setStrokeJoin(Paint.Join.ROUND);
  label.setTypeface(Typeface.create("sans-serif-medium",0));label.setTextAlign(Paint.Align.CENTER);label.setTextSize(23);
 }
 void clear(){images.evictAll();titles.clear();}
 static int blend(int a,int b,float f){
  return Color.rgb((int)(Color.red(a)*(1-f)+Color.red(b)*f),(int)(Color.green(a)*(1-f)+Color.green(b)*f),(int)(Color.blue(a)*(1-f)+Color.blue(b)*f));
 }
 void fill(int color){pen.setStyle(Paint.Style.FILL);pen.setColor(color);}
 void line(int color,float w){pen.setStyle(Paint.Style.STROKE);pen.setStrokeWidth(w);pen.setColor(color);}
 void polygon(Canvas c,float... xy){
  path.rewind();path.moveTo(xy[0],xy[1]);for(int i=2;i<xy.length;i+=2)path.lineTo(xy[i],xy[i+1]);path.close();c.drawPath(path,pen);
 }
 void draw(Home.Desk d,Canvas c,Home.App app,int[] a,float focus){
  float f=Math.max(0,Math.min(1,focus));
  int bg=blend(a[1],a[0],f),fg=blend(a[0],a[3],f),txt=blend(a[2],a[3],f);
  fill(bg);c.drawRoundRect(-108,-61,108,61,26,26,pen);
  line(blend(bg,txt,.13f),1.4f);c.drawRoundRect(-107,-60,107,60,25,25,pen);
  String id=app.pkg;
  c.save();c.translate(0,-15-f*1.5f);c.scale(1+f*.08f,1+f*.08f);
  int k=d.brand(app);
  fill(fg);
  if(k==0||id.contains("smarttube")){
   c.drawRoundRect(-32,-22,32,22,12,12,pen);fill(bg);polygon(c,-7,-12,13,0,-7,12);
  }else if(k==1||id.contains("kinopoisk")){
   line(fg,7);c.drawLine(-20,-23,-20,23,pen);
   for(int i=-2;i<=2;i++)c.drawLine(-19,0,23-3*i*i,i*12,pen);
  }else if(k==2){
   c.drawRect(-18,-26,-6,26,pen);c.drawRect(6,-26,18,26,pen);
   fill(blend(fg,txt,.65f));polygon(c,-18,-26,-6,-26,18,26,6,26);
  }else if(k==3||id.contains("rutube")){
   line(fg,9);path.rewind();path.moveTo(-17,21);path.lineTo(-17,-18);path.lineTo(3,-18);path.cubicTo(22,-18,22,5,3,5);path.lineTo(-17,5);c.drawPath(path,pen);c.drawLine(1,5,19,21,pen);
   fill(fg);c.drawCircle(23,-22,5,pen);
  }else if(id.equals(Home.FILES))d.ico(c,"folder",0,0,60,fg);
  else if(id.equals("com.android.tv.settings")||id.equals("com.android.settings"))d.ico(c,"gear",0,0,58,fg);
  else if(id.contains("chrome")){
   c.drawCircle(0,0,27,pen);fill(bg);c.drawCircle(0,0,14,pen);fill(fg);c.drawCircle(0,0,10,pen);
   line(bg,3);for(int i=0;i<3;i++){c.drawLine(0,-12,27,-12,pen);c.rotate(120);}
  }else if(id.equals("com.termux")){
   line(fg,4);c.drawRoundRect(-30,-22,30,22,7,7,pen);c.drawLine(-18,-9,-8,0,pen);c.drawLine(-8,0,-18,9,pen);c.drawLine(-1,9,15,9,pen);
  }else if(id.equals("com.android.vending")){
   polygon(c,-19,-27,27,0,-19,27);line(bg,3);c.drawLine(-20,-25,16,10,pen);c.drawLine(-20,25,16,-10,pen);
  }else if(id.startsWith("su.happ")){
   polygon(c,-20,-22,-9,-22,-9,-5,9,-5,9,-22,20,-22,20,22,9,22,9,5,-9,5,-9,22,-20,22);
   line(bg,4);c.drawLine(-15,26,15,-26,pen);
  }else if(id.equals("com.bozee.usbdisplay")||id.contains("airscreen")){
   line(fg,4);c.drawRoundRect(-27,-22,27,13,6,6,pen);
   fill(bg);c.drawRect(-32,-7,5,20,pen);line(fg,4);c.drawRoundRect(-29,-4,-1,22,4,4,pen);
   c.drawLine(9,21,21,21,pen);c.drawLine(14,14,14,20,pen);
  }else if(id.equals("com.android.rockchip.camera2")){
   line(fg,5);polygon(c,-26,-16,26,-16,26,5,15,17,-15,17,-26,5);
   for(int i=-2;i<=2;i++)c.drawPoint(i*8,-2,pen);
  }else{
   Bitmap icon=images.get(id);
   if(icon==null){
    icon=Bitmap.createBitmap(112,112,Bitmap.Config.ARGB_8888);
    d.appIcon(new Canvas(icon),app,56,56,108);
    int[] pix=new int[112*112];icon.getPixels(pix,0,112,0,0,112,112);
    int lo=255,hi=0;
    for(int v:pix)if(Color.alpha(v)>128){int y=(Color.red(v)*3+Color.green(v)*6+Color.blue(v))/10;lo=Math.min(lo,y);hi=Math.max(hi,y);}
    for(int i=0;i<pix.length;i++){
     int v=pix[i],y=(Color.red(v)*3+Color.green(v)*6+Color.blue(v))/10;
     int alpha=hi-lo<32?255:Math.max(58,Math.min(255,58+(y-lo)*197/(hi-lo)));
     pix[i]=(Color.alpha(v)*alpha/255<<24)|0xffffff;
    }
    icon.setPixels(pix,0,112,0,0,112,112);images.put(id,icon);
   }
   pen.setColorFilter(new PorterDuffColorFilter(fg,PorterDuff.Mode.SRC_IN));
   c.drawBitmap(icon,null,target,pen);pen.setColorFilter(null);
  }
  c.restore();
  String name=titles.get(id);
  if(name==null){
   name=app.title.replace('\n',' ').trim();
   if(id.equals("com.android.vending"))name="Google Play";
   if(id.equals("com.android.rockchip.camera2"))name="HDMI";
   if(id.equals("com.cptp.console"))name="Коррекция";
   name=TextUtils.ellipsize(name,label,190,TextUtils.TruncateAt.END).toString();titles.put(id,name);
  }
  label.setColor(txt);c.drawText(name,0,29-(label.ascent()+label.descent())/2,label);
 }
}

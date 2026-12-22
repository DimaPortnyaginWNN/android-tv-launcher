package tv.gugelgpt.home;

import android.graphics.*;
import android.graphics.drawable.Drawable;
import android.util.LruCache;
import java.util.HashSet;

final class TvTiles {
 final Path mask=new Path();
 final RectF area=new RectF(-108,-61,108,61);
 final LruCache<String,Bitmap> banners=new LruCache<>(12);
 final HashSet<String> missing=new HashSet<>();
 TvTiles(){mask.addRoundRect(area,12,12,Path.Direction.CW);}
 void clear(){banners.evictAll();missing.clear();}
 static String asset(String id){
  switch(id){
   case "com.android.vending":return "playtv";
   case "com.android.chrome":return "chrometv";
   case "com.bozee.usbdisplay":return "quicktv";
   case Home.FILES:return "filestv";
   default:return null;
  }
 }
 Bitmap banner(Home.Desk d,Home.App app){
  Bitmap found=banners.get(app.pkg);
  if(found!=null||missing.contains(app.pkg)||app.info==null)return found;
  try{
   Drawable src=app.info.activityInfo.loadBanner(d.getContext().getPackageManager());
   if(src!=null&&src.getIntrinsicHeight()>0){
    float aspect=src.getIntrinsicWidth()/(float)src.getIntrinsicHeight();
    if(aspect>1.55f&&aspect<2.05f){
     Bitmap image=Bitmap.createBitmap(432,244,Bitmap.Config.ARGB_8888);
     Rect prior=new Rect(src.getBounds());
     try{src.setBounds(0,0,432,244);src.draw(new Canvas(image));}finally{src.setBounds(prior);}
     banners.put(app.pkg,image);return image;
    }
   }
  }catch(RuntimeException ignored){}
  missing.add(app.pkg);return null;
 }
 void draw(Home.Desk d,Canvas c,Home.App app,int[] a){
  String key=asset(app.pkg);
  int k=d.brand(app);
  if(k<4)key=d.brands[k];
  Bitmap b=key==null?banner(d,app):d.bitmaps.get(key);
  if(b==null){d.card(c,app,a);return;}
  c.save();c.clipPath(mask);
  if(k<4)d.rect(c,-108,-61,216,122,0,b.getPixel(b.getWidth()/2,10));
  else if(key==null)d.rect(c,-108,-61,216,122,0,a[1]);
  d.p.setAlpha(255);c.drawBitmap(b,null,area,d.p);c.restore();
 }
}

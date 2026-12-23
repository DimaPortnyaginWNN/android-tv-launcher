package tv.gugelgpt.home;
import android.content.*;
import android.graphics.*;
import android.util.AtomicFile;import android.util.LruCache;import android.util.Base64;
import java.util.*;
import java.io.*;
import org.json.*;
import javax.net.ssl.HttpsURLConnection;

final class Studio {
 final Home a;
 final CanvasDesign design;
 final Remote r;
 int[] before;
 int background;
 boolean auto,loading,sending;
 ArrayList<String> original;
 String result="";
 int revision;
 long generation;
 final LruCache<String,Bitmap> icons=new LruCache<>(12);
 Studio(Home home,Remote remote){a=home;r=remote;design=new CanvasDesign(a);}
 boolean available(){return r.active&&r.player==null&&r.mirror==null&&r.pixel==null&&a.desk.homeVisible()&&a.hasWindowFocus();}
 void note(String s){result=s;revision++;}
 void begin()throws Exception{
  if(before!=null)return;design.begin();
  Home.Desk d=a.desk;before=d.layout.v.clone();background=d.bg;auto=d.auto;original=new ArrayList<>(a.slots);
 }
 void rollback(){
  if(before==null)return;
  Home.Desk d=a.desk;design.restore();d.layout.v=before;before=null;
  a.slots.clear();a.slots.addAll(original);d.theme(background,auto);d.fixFocus();note("Изменения отменены");
 }
 void reset(){generation++;loading=false;rollback();result="";}
 void commit(){
  Home.Desk d=a.desk;
  SharedPreferences.Editor ed=a.prefs.edit();
  for(int i=0;i<d.layout.v.length;i++)ed.putInt(i==10?"favoriteStyle":"design"+i,d.layout.v[i]);
  ed.putString("canvas13",design.config.toString()).putBoolean("auto",d.auto).putInt("bg",d.bg).putString("pinned4",android.text.TextUtils.join(",",a.slots)).apply();
  d.prev=d.bg;d.before=d.auto;before=null;note("Сохранено на проекторе");
 }
 String status()throws Exception{
  Home.Desk d=a.desk;
  JSONObject state=new JSONObject().put("v",new JSONArray(d.layout.v)).put("bg",d.bg).put("auto",d.auto)
   .put("canvas",design.state()).put("dirty",before!=null).put("ready",available()).put("rev",revision).put("busy",loading)
   .put("message",result).put("photo",d.bitmaps.containsKey("bg3")).put("menu",d.menu.expanded)
   .put("version",a.getPackageManager().getPackageInfo(a.getPackageName(),0).versionName);
  JSONArray list=new JSONArray();
  for(String id:a.slots){
   Home.App app=a.apps.get(id);
   list.put(new JSONArray().put(id).put(app==null?id:app.title).put(a.prefs.getBoolean("custom:"+id,false)));
   if(list.length()>=40)break;
  }
  state.put("pins",list);
  return "&studio="+Base64.encodeToString(state.toString().getBytes("UTF-8"),Base64.NO_WRAP|Base64.URL_SAFE);
 }
 File iconFile(String id){return new File(a.getFilesDir(),"tile-"+id+".png");}
 boolean draw(Canvas c,Home.App app){
  if(app==null||!a.prefs.getBoolean("custom:"+app.pkg,false))return false;
  Bitmap b=icons.get(app.pkg);
  if(b==null){b=BitmapFactory.decodeFile(iconFile(app.pkg).getPath());if(b==null)return false;icons.put(app.pkg,b);}
  Path mask=new Path();RectF area=new RectF(-108,-61,108,61);
  mask.addRoundRect(area,18,18,Path.Direction.CW);c.save();c.clipPath(mask);a.desk.rect(c,-108,-61,216,122,0,a.desk.palette()[1]);c.drawBitmap(b,null,area,new Paint(7));c.restore();return true;
 }
 void frame(){
  if(sending||!available()||a.desk.getWidth()==0)return;
  sending=true;String id=r.session;
  Bitmap b=Bitmap.createBitmap(768,432,Bitmap.Config.ARGB_8888);
  Canvas c=new Canvas(b);c.scale(768f/a.desk.getWidth(),432f/a.desk.getHeight());
  try{a.desk.draw(c);}catch(RuntimeException e){sending=false;b.recycle();return;}
  new Thread(()->{
   try{
    ByteArrayOutputStream data=new ByteArrayOutputStream();b.compress(Bitmap.CompressFormat.JPEG,82,data);
    HttpsURLConnection con=Update.connect(a,"remote/frame?id="+id);
    try{con.setRequestMethod("POST");con.setDoOutput(true);con.setFixedLengthStreamingMode(data.size());
     try(OutputStream out=con.getOutputStream()){data.writeTo(out);}con.getResponseCode();
    }finally{con.disconnect();}
   }catch(Exception ignored){}finally{b.recycle();r.ui.post(()->sending=false);}
  },"Launcher preview").start();
 }
 void image(JSONObject o)throws Exception{
  final String pkg=o.optString("pkg",""),key=o.getString("key"),session=r.session;
  if(!pkg.isEmpty()&&!a.slots.contains(pkg)||!key.matches("[a-f0-9]{32}"))return;
  if(before!=null){note("Сначала сохрани или отмени стиль");return;}
  loading=true;long gen=++generation;note("Загружаю изображение…");
  new Thread(()->{
   try{
    ByteArrayOutputStream buf=new ByteArrayOutputStream();
    Update.load(a,"remote/art?id="+session+"&key="+key,buf,6291456);
    byte[] bytes=buf.toByteArray();BitmapFactory.Options opts=new BitmapFactory.Options();opts.inJustDecodeBounds=true;
    BitmapFactory.decodeByteArray(bytes,0,bytes.length,opts);
    if(opts.outWidth!=(pkg.isEmpty()?1536:648)||opts.outHeight!=(pkg.isEmpty()?864:366))throw new IOException();
    Bitmap image=BitmapFactory.decodeByteArray(bytes,0,bytes.length);if(image==null)throw new IOException();
    final DepthMap map=pkg.isEmpty()?DepthMap.read(bytes):null;
    int[] palette=pkg.isEmpty()?a.derive(image):null;
    if(!session.equals(r.session))return;
    AtomicFile file=pkg.isEmpty()?a.desk.savedFile:new AtomicFile(iconFile(pkg));
    FileOutputStream out=file.startWrite();try{out.write(bytes);file.finishWrite(out);}catch(Exception e){file.failWrite(out);throw e;}
    r.ui.post(()->{
     if(gen!=generation)return;loading=false;Home.Desk d=a.desk;
     if(pkg.isEmpty()){
      design.clearPhoto();design.maps[3]=map;d.bitmaps.put("bg3",image);d.colors[3]=palette;d.photoName="Devices";d.theme(3,d.auto);d.prev=3;
      a.prefs.edit().putString("photo","Devices").putInt("bg",3).apply();
     }else{icons.put(pkg,image);a.prefs.edit().putBoolean("custom:"+pkg,true).apply();}
     d.invalidate();note(map==null?"Изображение сохранено":"Обои с картой глубины сохранены");
    });
   }catch(Exception e){r.ui.post(()->{if(gen==generation){loading=false;note("Ошибка загрузки изображения");}});}
  },"Devices artwork").start();
 }
 void action(JSONObject o)throws Exception{
  String op=o.optString("op");Home.Desk d=a.desk;
  if(op.equals("frame")){frame();return;}
  if(op.equals("undo")){rollback();return;}
  if(!available()||loading){note("Открой главный экран и дождись загрузки");return;}
  if(op.equals("save")){if(before!=null)commit();return;}
  if(op.equals("art")){image(o);return;}
  if(op.equals("update")){Update.check(a);return;}
  if(op.equals("resetIcon")){
   String pkg=o.getString("pkg");if(!a.slots.contains(pkg))return;
   a.prefs.edit().remove("custom:"+pkg).apply();icons.remove(pkg);note("Стандартная плитка");d.invalidate();return;
  }
  if(op.equals("canvas")){
   begin();design.change(o,d.bg);if(!d.menu.expanded&&design.get("quick")!=1&&d.row==2)d.select(1,d.menu.clamp(d.menu.lastFavorite,a.slots.size()));
  }else if(op.equals("style")){
   int i=o.getInt("index"),v=o.getInt("value");
   if(i<0||i>12||v<0||i==11&&(v>3||v==3&&!d.bitmaps.containsKey("bg3")))return;
   begin();
   if(i==2){design.config.remove("x");design.config.remove("y");}
   if(i<11)d.layout.set(i,v);
   else if(i==11)d.theme(v,d.auto);else d.theme(d.bg,v==1);
  }else if(op.equals("move")){
   int i=a.slots.indexOf(o.getString("pkg")),j=o.getInt("value");
   if(i<0||j<0||j>=a.slots.size())return;
   begin();Collections.swap(a.slots,i,j);d.select(1,j);
  }else return;
  d.fixFocus();note("Предпросмотр на проекторе");
 }
}

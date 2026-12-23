package tv.gugelgpt.home;
import android.graphics.*;
import org.json.*;
import java.util.*;

final class CanvasDesign {
 final Home a;
 final RectF clock=new RectF();
 JSONObject config,backup;
 final DepthMap[] maps=new DepthMap[4];
 final Path[] masks=new Path[4];
 CanvasDesign(Home home){
  a=home;
  for(int i=0;i<3;i++)try(java.io.DataInputStream in=new java.io.DataInputStream(a.getAssets().open("bg"+i+".depth"))){
   byte[] raw=new byte[DepthMap.N];in.readFully(raw);maps[i]=new DepthMap(raw);
  }catch(Exception ignored){}
  try{config=new JSONObject(a.prefs.getString("canvas13","{}"));}catch(Exception e){config=new JSONObject();}
 }
 void begin()throws Exception{backup=new JSONObject(config.toString());}
 void restore(){if(backup!=null){config=backup;backup=null;Arrays.fill(masks,null);}}
 int get(String k){return config.optInt(k,k.equals("heading")?1:0);}
 boolean show(String k){return get(k)==0;}
 void clearPhoto(){maps[3]=null;config.remove("amount3");config.remove("mask3");masks[3]=null;a.prefs.edit().putString("canvas13",config.toString()).apply();}
 void position(float x,float y,float w,float h){
  if(config.has("x")){x=get("x");y=get("y");}
  x=Math.max(16+w/2,Math.min(1520-w/2,x));y=Math.max(12+h/2,Math.min(852-h/2,y));
  clock.set(x-w/2,y-h/2,x+w/2,y+h/2);
 }
 void change(JSONObject o,int bg)throws Exception{
  String k=o.getString("field");int n=o.optInt("value",0);
  if(k.equals("position")){
   config.put("x",Math.min(1536,Math.max(0,o.getInt("x"))));config.put("y",Math.min(864,Math.max(0,o.getInt("y"))));
  }else if(k.equals("anchor")){config.remove("x");config.remove("y");}
  else if(k.equals("amount")){
   config.put("amount"+bg,Math.max(0,Math.min(100,n)));
  }else if(k.equals("brush")){
   if(o.getInt("bg")!=bg)return;
   String key="mask"+bg;JSONArray paths=config.optJSONArray(key);if(paths==null)paths=new JSONArray();
   if(n==0)paths=new JSONArray();
   else if(n<0){if(paths.length()>0)paths.remove(paths.length()-1);}
   else{
    JSONArray pts=o.getJSONArray("pts");if(pts.length()<2||pts.length()>480||pts.length()%2!=0||paths.length()>=100)return;
    for(int i=0;i<pts.length();i++)if(pts.getInt(i)<0||pts.getInt(i)>(i%2==0?1536:864))return;
    paths.put(new JSONArray().put(Math.min(240,n)).put(pts));
   }
   config.put(key,paths);masks[bg]=null;
  }else if(Arrays.asList("brand","favorites","heading","labels","depth","quick").contains(k))
   config.put(k,Math.max(0,Math.min(k.equals("quick")?2:1,n)));
 }
 void clip(Canvas c,int bg){
  if(!show("depth"))return;
  JSONArray lines=config.optJSONArray("mask"+bg);if(lines==null||lines.length()==0)return;
  if(masks[bg]==null){
   Path mask=new Path();Paint pen=new Paint();pen.setStyle(Paint.Style.STROKE);pen.setStrokeJoin(Paint.Join.ROUND);pen.setStrokeCap(Paint.Cap.ROUND);
   for(int i=0;i<lines.length();i++){
    JSONArray line=lines.optJSONArray(i),pts=line.optJSONArray(1);float w=line.optInt(0);
    Path stroke=new Path(),shape=new Path();stroke.moveTo(pts.optInt(0),pts.optInt(1));
    if(pts.length()==2)shape.addCircle(pts.optInt(0),pts.optInt(1),w/2,Path.Direction.CW);
    else{for(int j=2;j<pts.length();j+=2)stroke.lineTo(pts.optInt(j),pts.optInt(j+1));pen.setStrokeWidth(w);pen.getFillPath(stroke,shape);}
    mask.op(shape,Path.Op.UNION);
   }
   masks[bg]=mask;
  }
  c.clipOutPath(masks[bg]);
 }
 JSONArray box(RectF b){return new JSONArray().put(Math.round(b.left)).put(Math.round(b.top)).put(Math.round(b.width())).put(Math.round(b.height()));}
 JSONObject state()throws Exception{
  Home.Desk d=a.desk;JSONObject info=new JSONObject();
  for(String k:new String[]{"brand","favorites","heading","labels","quick","depth"})info.put(k,get(k));
  JSONArray lines=config.optJSONArray("mask"+d.bg);info.put("strokes",lines==null?0:lines.length());
  info.put("autoDepth",d.bg<4&&maps[d.bg]!=null).put("amount",config.optInt("amount"+d.bg,50));
  info.put("clock",box(clock));JSONArray cards=new JSONArray();
  for(int i=d.first;i<Math.min(d.first+d.layout.capacity(),Math.min(a.slots.size(),40));i++)cards.put(box(d.bounds(1,i)).put(i));
  return info.put("cards",cards);
 }
}

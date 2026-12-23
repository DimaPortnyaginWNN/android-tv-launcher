package tv.gugelgpt.home;
import android.app.*;
import android.content.*;
import android.content.pm.*;
import android.graphics.*;
import android.graphics.drawable.*;
import android.media.AudioManager;
import android.net.Uri;
import android.os.*;
import android.provider.Settings;
import android.view.*;
import android.view.inputmethod.EditorInfo;
import android.widget.*;
import android.animation.*;
import android.text.*;
import java.util.*;
import java.io.*;
import java.text.SimpleDateFormat;

public class Home extends Activity {
 SharedPreferences prefs;
 AudioManager audio;
 Desk desk;
 static final String FILES="@local";ArrayList<String> slots=new ArrayList<>();
 String[] labels={"YouTube","Кинопоиск","Netflix","RUTUBE","Файлы"};
 String[][] candidates={{"com.google.android.youtube.tv","com.google.android.youtube","com.teamsmart.videomanager.tv"},{"ru.kinopoisk.tv","ru.kinopoisk"},{"com.netflix.ninja","com.netflix.mediaclient"},{"rtb.mobile.android","ru.rutube.app","ru.rutube.app.tv","ru.rutube.app.androidtv"},{"com.android.documentsui","com.google.android.documentsui","com.rk.RKExplorer","com.android.rockchip"}};
 class App {
  int category; String pkg,title; Intent start; ResolveInfo info;
  App(){pkg=FILES;title="Файлы";category=3;}
  App(ResolveInfo r){info=r;pkg=r.activityInfo.packageName;title=r.loadLabel(getPackageManager()).toString();category=Theme.group(pkg+" "+title,r.activityInfo.applicationInfo.category);start=Intent.makeMainActivity(new ComponentName(pkg,r.activityInfo.name));}
 }
 Map<String,App> apps=new LinkedHashMap<>();
 void scan(){
  apps.clear();
  for(String cat:new String[]{Intent.CATEGORY_LEANBACK_LAUNCHER,Intent.CATEGORY_LAUNCHER}){
   Intent i=new Intent(Intent.ACTION_MAIN).addCategory(cat);
   for(ResolveInfo r:getPackageManager().queryIntentActivities(i,0)){
    String p=r.activityInfo.packageName;
    if(!getPackageName().equals(p)&&!apps.containsKey(p))apps.put(p,new App(r));
   }
  }
  apps.put(FILES,new App());
  slots.clear();
  String saved=prefs.getString("pinned4",null);
  if(saved==null){
   for(int i=0;i<5;i++){
    String key=prefs.getString("slot"+i,null);
    if(key==null&&i==4)key=FILES;
    if(key==null)for(String pkg:candidates[i])if(apps.containsKey(pkg)){key=pkg;break;}
    if(key!=null&&!slots.contains(key))slots.add(key);
   }
   for(String id:new String[]{FILES,"com.bozee.usbdisplay","com.android.chrome","com.ionitech.airscreen","com.android.vending","su.happ.proxyutility","com.termux"}){
    if((slots.size()<7||id.equals(FILES))&&apps.containsKey(id)&&!slots.contains(id))slots.add(id);
   }
   persist();
  }else for(String k:saved.split(","))if(!k.isEmpty()&&!slots.contains(k))slots.add(k);
  if(desk!=null){desk.favorites.clear();desk.tvTiles.clear();desk.badges.evictAll();desk.appIcons.clear();desk.fixFocus();}
 }
 void persist(){prefs.edit().putString("pinned4",TextUtils.join(",",slots)).apply();}
 void openApp(App a){
  if(a==null){msg("Приложение недоступно. Удерживай OK для замены.");return;}
  if(FILES.equals(a.pkg))startActivityForResult(new Intent(this,FilesTV.class),484);else launch(a.start);
 }
 void open(int i){if(i==slots.size())desk.showGrid(i);else if(i==slots.size()+1)desk.chooseEdit();else if(i>=0&&i<slots.size())openApp(apps.get(slots.get(i)));}
 void immersive(){getWindow().getDecorView().setSystemUiVisibility(5894);}
 @Override public void onCreate(Bundle b){
  super.onCreate(b);prefs=getSharedPreferences("options",0);audio=(AudioManager)getSystemService(AUDIO_SERVICE);
  Pairing.migrate(this);remote=new Remote(this);immersive();desk=new Desk();setContentView(desk);desk.requestFocus();
 }
 @Override public void onWindowFocusChanged(boolean f){super.onWindowFocusChanged(f);if(f)immersive();
  if(desk!=null){if(f)desk.interact();else desk.stopIdle();}
 }
 @Override protected void onNewIntent(Intent intent){
  super.onNewIntent(intent);
  if(desk!=null)desk.interact();
 }
 boolean wakeTouch;
 @Override public boolean dispatchTouchEvent(MotionEvent e){
  if(desk!=null){
   boolean woke=desk.interact();
   if(e.getActionMasked()==MotionEvent.ACTION_DOWN)wakeTouch=woke;
   else if(woke)wakeTouch=true;
   if(wakeTouch)return true;
  }
  return super.dispatchTouchEvent(e);
 }
 @Override public boolean dispatchGenericMotionEvent(MotionEvent e){
  if(desk!=null&&(e.getActionMasked()==MotionEvent.ACTION_HOVER_MOVE||e.getActionMasked()==MotionEvent.ACTION_SCROLL))desk.interact();
  return super.dispatchGenericMotionEvent(e);
 }
 @Override public void onResume(){super.onResume();remote.active=true;desk.interact();if(!desk.styling&&!desk.fromStyle)scan();if(desk.library)desk.buildGrid(false);desk.invalidate();desk.removeCallbacks(desk.tick);desk.tick.run();}
 Remote remote;
 @Override public void onDestroy(){if(remote!=null)remote.end();super.onDestroy();}
 @Override public void onPause(){desk.stopIdle();remote.pause();desk.removeCallbacks(desk.tick);super.onPause();}
 @Override public boolean dispatchKeyEvent(KeyEvent e){
  int k=e.getKeyCode();
  if(desk!=null){
   boolean woke=desk.interact();
   if(k!=KeyEvent.KEYCODE_VOLUME_UP&&k!=KeyEvent.KEYCODE_VOLUME_DOWN&&k!=KeyEvent.KEYCODE_VOLUME_MUTE&&k!=KeyEvent.KEYCODE_POWER
     &&desk.idle.consume(k,e.getAction()==KeyEvent.ACTION_UP,e.getRepeatCount()>0,woke))return true;
  }
  if(desk!=null&&desk.homeVisible()&&(k==KeyEvent.KEYCODE_MENU||k==KeyEvent.KEYCODE_M||k==KeyEvent.KEYCODE_F1)){
   if(e.getAction()==KeyEvent.ACTION_DOWN&&e.getRepeatCount()==0)desk.toggleMenu();
   return true;
  }
  return super.dispatchKeyEvent(e);
 }
 @Override public void onBackPressed(){if(desk.interact())return;if(desk.drawer.open)desk.drawer.setOpen(false);else if(desk.styling)desk.styleBack();else if(desk.sources||desk.preview)desk.cancelPhoto();else if(desk.library)desk.leaveGrid();else if(desk.panel)desk.panel(false);else if(desk.menu.expanded)desk.toggleMenu();else if(!isHome())finish();else desk.select(1,0);}
 boolean isHome(){ResolveInfo r=getPackageManager().resolveActivity(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME),0);return r!=null&&getPackageName().equals(r.activityInfo.packageName);}
 void msg(String s){Toast.makeText(this,s,Toast.LENGTH_SHORT).show();}
 void launch(Intent i){try{startActivity(i);}catch(Exception e){msg("Не удалось открыть. Проверь приложение в настройках.");}}
 void setting(String action){try{startActivity(new Intent(action));}catch(Exception e){launch(new Intent(Settings.ACTION_SETTINGS));}}
 void searchApps(){
  ArrayList<App> all=new ArrayList<>(apps.values());all.sort((a,b)->a.title.compareToIgnoreCase(b.title));
  if(all.isEmpty()){msg("Прошивка не предоставила список приложений");return;}
  ArrayList<App> items=new ArrayList<>(all);
  LinearLayout layout=new LinearLayout(this);layout.setOrientation(LinearLayout.VERTICAL);
  int pad=(int)(16*getResources().getDisplayMetrics().density);layout.setPadding(pad,pad/2,pad,pad/2);
  EditText field=new EditText(this);field.setSingleLine();field.setHint("Поиск по названию");field.setImeOptions(EditorInfo.IME_ACTION_DONE);
  layout.addView(field);
  ListView list=new ListView(this);layout.addView(list,new LinearLayout.LayoutParams(-1,0,1));
  BaseAdapter adapter=new BaseAdapter(){
   public int getCount(){return items.size();}
   public Object getItem(int i){return items.get(i);}
   public long getItemId(int i){return i;}
   public View getView(int i,View v,ViewGroup parent){
    App app=items.get(i);TextView t=v==null?new TextView(Home.this):(TextView)v;
    t.setText(app.title);t.setTextColor(Color.WHITE);t.setTextSize(18);t.setPadding(pad,pad/2,pad,pad/2);t.setGravity(Gravity.CENTER_VERTICAL);t.setCompoundDrawablePadding(pad);
    try{Drawable icon=app.info.loadIcon(getPackageManager());icon.setBounds(0,0,pad*2,pad*2);t.setCompoundDrawables(icon,null,null,null);}catch(Exception ignored){t.setCompoundDrawables(null,null,null,null);}
    return t;
   }
  };
  list.setAdapter(adapter);list.setSelector(new ColorDrawable(0x665f92cf));list.setChoiceMode(ListView.CHOICE_MODE_SINGLE);
  AlertDialog.Builder builder=new AlertDialog.Builder(this,android.R.style.Theme_Material_Dialog_Alert).setTitle("Поиск").setView(layout).setNegativeButton("Назад",null);
  AlertDialog dlg=builder.create();
  list.setOnItemClickListener((v,row,i,id)->{
   App app=items.get(i);dlg.dismiss();
   openApp(app);
  });
  field.addTextChangedListener(new TextWatcher(){
   public void onTextChanged(CharSequence s,int a,int b,int c){items.clear();for(App app:all)if(app.title.toLowerCase().contains(s.toString().toLowerCase()))items.add(app);adapter.notifyDataSetChanged();}
   public void beforeTextChanged(CharSequence s,int a,int b,int c){}public void afterTextChanged(Editable e){}
  });
  dlg.show();Display di=getWindowManager().getDefaultDisplay();dlg.getWindow().setLayout((int)(di.getWidth()*.58),(int)(di.getHeight()*.85));dlg.getWindow().setBackgroundDrawable(new ColorDrawable(desk.palette()[3]));
  field.requestFocus();
 }
 static final int GET_PHOTO=480;
 int requestedSource;
 void browse(int source){
  requestedSource=source;
  Uri loc=null;
  if(Build.VERSION.SDK_INT>=26){
   String root=source==1?"primary:Download":"primary:";
   if(source==2&&Build.VERSION.SDK_INT>=29){
    for(android.os.storage.StorageVolume volume:getSystemService(android.os.storage.StorageManager.class).getStorageVolumes()){
     if(!volume.isPrimary()&&volume.getUuid()!=null&&"mounted".equals(volume.getState())){root=volume.getUuid()+":";break;}
    }
   }
   if(source>0)loc=android.provider.DocumentsContract.buildDocumentUri("com.android.externalstorage.documents",root);
  }
  for(String action:new String[]{Intent.ACTION_OPEN_DOCUMENT,Intent.ACTION_GET_CONTENT,Intent.ACTION_PICK}){
   Intent i=new Intent(action);
   if(action.equals(Intent.ACTION_PICK))i.setDataAndType(android.provider.MediaStore.Images.Media.EXTERNAL_CONTENT_URI,"image/*");
   else i.setType("image/*").addCategory(Intent.CATEGORY_OPENABLE);
   if(loc!=null)i.putExtra(android.provider.DocumentsContract.EXTRA_INITIAL_URI,loc);
   try{startActivityForResult(i,GET_PHOTO);return;}catch(RuntimeException ignored){}
  }
  localPhotos();
 }
 void localPhotos(){
  if(Build.VERSION.SDK_INT>32){msg("Установи файловый менеджер с выбором фотографий");return;}
  if(checkSelfPermission(android.Manifest.permission.READ_EXTERNAL_STORAGE)!=PackageManager.PERMISSION_GRANTED){
   new AlertDialog.Builder(this).setTitle("Открыть фотографии").setMessage("Системный выбор файла недоступен. Разрешить просмотр фотографий для выбора обоев?").setPositiveButton("Продолжить",(d,i)->requestPermissions(new String[]{android.Manifest.permission.READ_EXTERNAL_STORAGE},481)).setNegativeButton("Отмена",null).show();return;
  }
  new Thread(()->{
   ArrayList<String> names=new ArrayList<>();ArrayList<Uri> uris=new ArrayList<>();
   Uri images=android.provider.MediaStore.Images.Media.EXTERNAL_CONTENT_URI;
   boolean modern=Build.VERSION.SDK_INT>=29;
   String[] cols=modern?new String[]{"_id","_display_name","volume_name","relative_path"}:new String[]{"_id","_display_name"};
   try(android.database.Cursor cr=getContentResolver().query(images,cols,null,null,"date_added DESC")){
    if(cr!=null)while(cr.moveToNext()&&names.size()<500){
     String volume=modern?cr.getString(2):"external";
     if(modern&&requestedSource==2&&"external_primary".equals(volume))continue;
     if(modern&&requestedSource==3&&!"external_primary".equals(volume))continue;
     if(modern&&requestedSource==1&&!String.valueOf(cr.getString(3)).startsWith("Download"))continue;
     names.add(cr.getString(1));uris.add(ContentUris.withAppendedId(android.provider.MediaStore.Images.Media.getContentUri(volume),cr.getLong(0)));
    }
   }catch(Exception ignored){}
   runOnUiThread(()->{
    if(isDestroyed()||isFinishing())return;
    if(names.isEmpty()){msg("Фотографии не найдены. Проверь «Недавние» или выбери файл.");return;}
    new AlertDialog.Builder(Home.this).setTitle("Фото на устройстве").setItems(names.toArray(new String[0]),(d,i)->loadPhoto(uris.get(i))).setNegativeButton("Назад",null).show();
   });
  }).start();
 }
 @Override public void onRequestPermissionsResult(int code,String[] perms,int[] result){
  super.onRequestPermissionsResult(code,perms,result);
  if(code==481&&result.length>0&&result[0]==PackageManager.PERMISSION_GRANTED)localPhotos();
 }
 @Override protected void onActivityResult(int request,int result,Intent data){
  super.onActivityResult(request,result,data);if(request==785&&result==RESULT_OK&&data!=null){Pairing.accept(this,data);return;}
  if(request==484&&result==RESULT_OK&&data!=null&&data.getData()!=null){desk.leaveGrid();desk.panel(true);desk.sources();loadPhoto(data.getData());return;}
  if(request==GET_PHOTO&&result==RESULT_OK&&data!=null&&data.getData()!=null)loadPhoto(data.getData());
 }
 Bitmap readPhoto(Uri uri)throws Exception{
  Bitmap source;
  if(Build.VERSION.SDK_INT>=28){
   source=ImageDecoder.decodeBitmap(ImageDecoder.createSource(getContentResolver(),uri),(decoder,info,src)->{
    int w=info.getSize().getWidth(),h=info.getSize().getHeight();float factor=Math.min(1f,2304f/Math.max(w,h));
    decoder.setAllocator(ImageDecoder.ALLOCATOR_SOFTWARE);decoder.setTargetSize(Math.max(1,Math.round(w*factor)),Math.max(1,Math.round(h*factor)));
   });
  }else{
   BitmapFactory.Options opts=new BitmapFactory.Options();opts.inJustDecodeBounds=true;
   try(InputStream s=getContentResolver().openInputStream(uri)){BitmapFactory.decodeStream(s,null,opts);}
   opts.inJustDecodeBounds=false;opts.inSampleSize=1;while(Math.max(opts.outWidth,opts.outHeight)/opts.inSampleSize>2304)opts.inSampleSize*=2;
   try(InputStream s=getContentResolver().openInputStream(uri)){source=BitmapFactory.decodeStream(s,null,opts);}
  }
  if(source==null)throw new IOException();
  Bitmap dest=Bitmap.createBitmap(1536,864,Bitmap.Config.ARGB_8888);
  Canvas out=new Canvas(dest);out.drawColor(0xff171324);
  float zoom=Math.max(1536f/source.getWidth(),864f/source.getHeight());
  float x=source.getWidth()*zoom/2,y=source.getHeight()*zoom/2;
  out.drawBitmap(source,null,new RectF(768-x,432-y,768+x,432+y),new Paint(3));
  source.recycle();return dest;
 }
 int[] derive(Bitmap b){
  Bitmap tiny=Bitmap.createScaledBitmap(b,64,36,true);int[] px=new int[64*36];tiny.getPixels(px,0,64,0,0,64,36);tiny.recycle();return Theme.derive(px);
 }
 void loadPhoto(Uri uri){
  if(desk.busy)return;desk.busy=true;desk.invalidate();
  new Thread(()->{
   try{
    Bitmap b=readPhoto(uri);int[] pal=derive(b);String label=null;
    try(android.database.Cursor cr=getContentResolver().query(uri,new String[]{"_display_name"},null,null,null)){if(cr!=null&&cr.moveToFirst())label=cr.getString(0);}catch(Exception ignored){}
    String title=label==null?"Моё фото":label;
    runOnUiThread(()->{if(isDestroyed())return;desk.busy=false;if(desk.sources)desk.previewPhoto(b,title,pal);desk.invalidate();});
   }catch(Exception|OutOfMemoryError ex){runOnUiThread(()->{desk.busy=false;desk.invalidate();msg("Не удалось прочитать файл. Попробуй другое фото.");});}
  }).start();
 }
 class Desk extends View {
  boolean library;
  int filter=0,at=0,pageBase=0,tab=0,assignSlot=-1;
  String[] cats={"Все","Видео","Музыка","Инструменты"};
  int[] tabX={80,210,364,533},tabW={116,140,155,215};
  ArrayList<App> shown=new ArrayList<>();
  float entry=1,travel=1;
  ValueAnimator enter,glide;RectF lastRing;
  void animateEntry(){
   if(enter!=null)enter.cancel();entry=0;enter=ValueAnimator.ofFloat(0,1);enter.setDuration(240);
   enter.setInterpolator(new android.view.animation.DecelerateInterpolator());
   enter.addUpdateListener(v->{entry=(Float)v.getAnimatedValue();invalidate();});enter.start();
  }
  void buildGrid(boolean reset){
   shown.clear();for(App app:apps.values())if(filter==0||app.category==filter)shown.add(app);
   shown.sort((a,b)->{int a1=brand(a),b1=brand(b);return a1==b1?a.title.compareToIgnoreCase(b.title):Integer.compare(a1,b1);});
   if(reset)at=shown.isEmpty()?-1:0;
   else at=Math.min(at,shown.size()-1);
   pageBase=Math.max(at,0)/10*10;travel=1;lastRing=null;invalidate();
  }
  int brand(App a){for(int i=0;i<4;i++)if(Arrays.asList(candidates[i]).contains(a.pkg))return i;return 4;}
  void showGrid(int slot){
   remote.studio.rollback();
   library=true;assignSlot=slot;tab=filter=0;buildGrid(true);animateEntry();
  }
  void leaveGrid(){library=false;assignSlot=-1;invalidate();}
  final Layout layout=new Layout();
  boolean styling,moving,grab,fromStyle;
  int option,marked,startingFirst;
  int[] prior;
  ArrayList<String> original;
  final SimpleDateFormat ampm=new SimpleDateFormat("h:mm a",Locale.US);
  void startStyle(){
   remote.studio.rollback();
   if(sheet!=null)sheet.cancel();slide=0;
   if(shift!=null)shift.cancel();progress=1;styling=true;option=0;moving=grab=false;fromStyle=false;
   original=new ArrayList<>(slots);prior=layout.v.clone();startingFirst=first;first=0;fixFocus();animateEntry();
  }
  void finishStyle(boolean apply){
   if(apply){
    SharedPreferences.Editor ed=prefs.edit();for(int i=0;i<layout.v.length;i++)ed.putInt(i==10?"favoriteStyle":"design"+i,layout.v[i]);
    ed.putString("pinned4",TextUtils.join(",",slots)).apply();first=0;
   }else{layout.v=prior;slots.clear();slots.addAll(original);first=startingFirst;}
   moving=grab=styling=fromStyle=false;fixFocus();
  }
  void styleBack(){
   if(moving){moving=grab=false;first=0;fixFocus();return;}
   finishStyle(false);
  }
  void styleChange(int dx,int dy){
   if(moving){
    int step=dx!=0?dx:dy*layout.cols();
    int next=Math.min(slots.size()-1,Math.max(0,marked+step));
    if(next>=0&&next!=marked){if(grab){String id=slots.remove(marked);slots.add(next,id);}marked=next;
     first=layout.origin(first,marked,slots.size()+2);fromFirst=first;}
   }else if(dy!=0)option=(option+dy+15)%15;
   else if(option>0&&option<=11){layout.change(option-1,dx);if(option==3){remote.studio.design.config.remove("x");remote.studio.design.config.remove("y");}first=0;fromFirst=0;}
   invalidate();
  }
  void styleAction(){
   if(moving){grab=!grab;invalidate();return;}
   switch(option){
    case 0:fromStyle=true;styling=false;panel(true);return;
    case 12:if(!slots.isEmpty()){marked=first=0;moving=true;grab=false;}else msg("Сначала добавь приложение");break;
    case 13:layout.v=Layout.DEFAULT.clone();first=0;break;
    case 14:finishStyle(true);msg("Стиль сохранён");return;
    default:styleChange(1,0);
   }
   invalidate();
  }
  void styleTap(float x,float y){
   if(moving){if(x>920){styleBack();return;}
    float tx=(x-48)/.54f,ty=(y-172)/.54f;
    for(int i=first;i<Math.min(first+layout.capacity(),slots.size());i++)if(bounds(1,i).contains(tx,ty)){
     if(grab&&i!=marked){String id=slots.remove(marked);slots.add(i,id);}marked=i;grab=!grab;invalidate();return;
    }return;
   }
   if(x<919){if(y<140)styleBack();return;}
   if(y<695){option=Math.max(0,Math.min(12,(int)((y-47)/50)));if(option>0&&option<=11)styleChange(x<1260?-1:1,0);else styleAction();}
   else if(y>=707){option=x<1165?13:14;styleAction();}
  }
  void frameStyle(Canvas c,int[] a){
   rect(c,-2500,-2500,6500,6500,0,a[3]);
   text(c,"‹   Стиль",50,86,46,a[2],2,false);
   text(c,"GugelGPT TV",675,86,26,a[0],2,false);
   rect(c,44,168,837,475,29,a[1]);
   c.save();c.translate(48,172);c.scale(.54f,.54f);
   Path clip=new Path();clip.addRoundRect(new RectF(0,0,1536,864),46,46,Path.Direction.CW);c.clipPath(clip);
   if(fade<1&&old!=bg)pic(c,"bg"+old,0,0,1536,864,0,255);
   pic(c,"bg"+bg,0,0,1536,864,0,old==bg?255:(int)(fade*255));
   shade(c);
  }
  void drawEditor(Canvas c,int[] a){
   c.restore();
   String head=moving?(grab?"Перемещай плитку стрелками":"Выбери плитку стрелками"):option==0?"Обои сохраняются отдельно":"Предпросмотр";
   text(c,head,50,697,31,a[2],2,false);
   text(c,moving?(grab?"OK — положить    •    Назад — к настройкам":"OK — взять    •    Назад — к настройкам"):"↑ ↓   Выбор     •     ← →   Изменить     •     Назад   Отмена",50,756,24,a[0],1,false);
   c.save();c.translate((1-entry)*32,0);rect(c,920,26,580,792,40,a[1]);
   for(int i=0;i<13;i++){
    int y=48+50*i;boolean sel=i==option&&!moving;
    int fg=sel?a[3]:a[2],accent=sel?a[3]:a[0];
    if(sel)rect(c,936,y,548,50,25,a[0]);
    String left=i==0?"Обои и цвет":i==12?"Переставить плитки":Layout.LABEL[i-1];
    text(c,left,960,y+25,23,fg,2,false);
    if(i==0||i==12)text(c,"›",1444,y+24,33,accent,2,true);
    else{
     String value=Layout.VALUES[i-1][layout.v[i-1]];
     text(c,"‹",1246,y+24,28,accent,2,true);text(c,value,1346,y+25,22,accent,2,true);text(c,"›",1444,y+24,28,accent,2,true);
    }
   }
   rect(c,947,720,192,66,33,a[3]);text(c,"Сбросить",1043,753,23,a[2],2,true);
   rect(c,1165,720,301,66,33,a[0]);text(c,"Сохранить",1315,753,25,a[3],2,true);
   if(option>=13)stroke(c,new RectF(option==13?941:1159,714,option==13?1145:1472,792),39,a[2]);c.restore();
  }
  final HomeMenu menu=new HomeMenu();
  final IdleTimer idle=new IdleTimer();
  float idleAmount;
  ValueAnimator idleFade;
  final Runnable idleTask=new Runnable(){
   public void run(){
    if(!remote.active||!Home.this.hasWindowFocus())return;
    boolean eligible=homeVisible()&&!drawer.open&&remote.player==null&&remote.pixel==null&&remote.mirror==null
      &&remote.studio.before==null&&!remote.studio.loading;
    long left=idle.remaining(SystemClock.uptimeMillis(),eligible);
    if(left>0)postDelayed(this,left);
    else fadeIdle(1);
   }
  };
  void fadeIdle(float target){
   if(idleFade!=null)idleFade.cancel();
   idleFade=ValueAnimator.ofFloat(idleAmount,target);
   idleFade.setDuration(target==1?900:220);
   idleFade.addUpdateListener(v->{idleAmount=(Float)v.getAnimatedValue();invalidate();});
   idleFade.start();
  }
  boolean interact(){
   removeCallbacks(idleTask);
   boolean woke=idle.reset(SystemClock.uptimeMillis());
   if(woke)fadeIdle(0);
   if(remote.active&&Home.this.hasWindowFocus())postDelayed(idleTask,IdleTimer.DELAY);
   return woke;
  }
  void stopIdle(){
   removeCallbacks(idleTask);
   idle.reset(SystemClock.uptimeMillis());
   if(idleFade!=null)idleFade.cancel();
   idleAmount=0;invalidate();
  }
  float dimControls(){return homeVisible()&&!drawer.open?idleAmount:0;}

  ValueAnimator controls;
  float panelAmount;
  boolean homeVisible(){return !styling&&!library&&!sources&&!panel&&!preview&&slide==0;}
  float level(){return homeVisible()?panelAmount:1;}
  int quickMode(){return homeVisible()?remote.studio.design.get("quick"):0;}
  float railTop(){return layout.top()+HomeMenu.shift(quickMode()==1?1:level());}
  int itemCount(){return homeVisible()?menu.count(slots.size()):slots.size()+2;}
  final SettingsDrawer drawer=new SettingsDrawer(Home.this,this);
  void toggleMenu(){
   if(drawer.open){drawer.setOpen(false);return;}
   if(!homeVisible())return;
   if(controls!=null)controls.cancel();
   if(shift!=null)shift.cancel();
   int favorite=menu.toggle(row,col,slots.size());
   row=menu.expanded?2:1;col=menu.expanded?0:favorite;fixFocus();
   if(menu.expanded)Update.probe(Home.this);

   controls=ValueAnimator.ofFloat(panelAmount,menu.expanded?1:0);
   controls.setDuration(270);controls.setInterpolator(new android.view.animation.DecelerateInterpolator());
   controls.addUpdateListener(v->{panelAmount=(Float)v.getAnimatedValue();invalidate();});controls.start();
  }
  void layer(Canvas c,float top,float bottom,float opacity){
   if(opacity>=1)c.save();else c.saveLayerAlpha(0,top,1536,bottom,Math.round(255*opacity));
  }
  final LinearGradient quietShade=new LinearGradient(0,0,0,864,new int[]{0x55101428,0x00101428,0x00101428,0xb0101428},new float[]{0,.29f,.52f,1},Shader.TileMode.CLAMP);
  void shade(Canvas c){shade(c,level());}
  void shade(Canvas c,float t){
   if(t<1){p.setShader(quietShade);p.setAlpha(Math.round(255*(1-t)));c.drawRect(0,0,1536,864,p);}
   if(t>0){p.setAlpha(Math.round(255*t));p.setShader(hgrad);c.drawRect(0,0,1536,864,p);p.setShader(vgrad);c.drawRect(0,0,1536,864,p);}
   p.setShader(null);p.setAlpha(255);
  }
  final Typeface pixelFace=new Typeface.Builder(getAssets(),"GoogleSansFlex.ttf")
    .setFontVariationSettings("'wght' 950, 'ROND' 100, 'wdth' 105, 'opsz' 64").build();
  final ClockSample[] samples={new ClockSample(),new ClockSample()};
  final class ClockSample {
   final int[] pixels=new int[ClockColors.W*ClockColors.H];
   final int[] tones=new int[10],previous=new int[10],animated=new int[10];
   int generation=-1,amount=-1;
   float left,top,width,height,dateWidth,zoom;
   ClockColors colors;
   boolean ready;
   int[] resolve(Bitmap image,boolean quiet,float x,float y,float w,float h,float dw,float bottom,DepthMap depth,int level){
    float scale=Math.min(getWidth()/1536f,getHeight()/864f);
    float cover=Math.max(getWidth()/1536f,getHeight()/864f)*1.004f/scale;
    boolean changed=generation!=image.getGenerationId()||cover!=zoom;
    if(changed){
     if(ready)System.arraycopy(tones,0,previous,0,tones.length);
     zoom=cover;generation=image.getGenerationId();
     Bitmap small=Bitmap.createBitmap(ClockColors.W,ClockColors.H,Bitmap.Config.ARGB_8888);
     Canvas thumb=new Canvas(small);
     thumb.scale(1/12f,1/12f);
     thumb.drawBitmap(image,null,new RectF(0,0,1536,864),new Paint(3));
     small.getPixels(pixels,0,ClockColors.W,0,0,ClockColors.W,ClockColors.H);
     colors=new ClockColors(pixels);
     shade(thumb,quiet?0:1);
     if(!quiet&&bg>=3)thumb.drawColor(0x33100e21);
     small.getPixels(pixels,0,ClockColors.W,0,0,ClockColors.W,ClockColors.H);
     small.recycle();
    }
    int effective=depth==null?0:level;
    if(changed||left!=x||top!=y||width!=w||height!=h||dateWidth!=dw||amount!=effective){
     left=x;top=y;width=w;height=h;dateWidth=dw;amount=effective;
     int[] picked=colors.pick(pixels,depth==null?null:depth.map,effective,
      768+(x-768)/cover,432+(y-432)/cover,w/cover,h/cover,dw/cover,432+(bottom-432)/cover);
     System.arraycopy(picked,0,tones,0,tones.length);
     if(!ready||fade>=1||old==bg)System.arraycopy(tones,0,previous,0,tones.length);
     ready=true;
    }
    if(fade>=1||old==bg)return tones;
    for(int i=0;i<9;i++)animated[i]=ClockColors.mix(previous[i],tones[i],fade); animated[9]=tones[9];
    return animated;
   }
  }
  void drawClock(Canvas c,int[] a,boolean quiet){
   Date now=new Date();int[] v=layout.v;boolean pixel=v[0]>=5,stack=v[0]==5;
   int alignment=quiet?2:v[2];
   float size=quiet?new float[]{98,146,176}[v[1]]:layout.clockSize();
   if(pixel)size=quiet?new float[]{118,166,224}[v[1]]:Math.min(size*(stack?.78f:1.12f),stack?145:190);
   String day=date.format(now),label=Character.toUpperCase(day.charAt(0))+day.substring(1);
   String digits=(v[3]==0?time:ampm).format(now);
   String[] parts=digits.split(":");
   String hh=parts[0],mm=parts[1].substring(0,2);
   if(pixel&&v[3]==1)label=digits.substring(digits.length()-2)+"  ·  "+label;
   p.setTextAlign(Paint.Align.CENTER);p.setTextSize(30);p.setTypeface(normal);
   float dw=v[4]==0?p.measureText(label):0;
   Typeface face=pixel?pixelFace:v[0]==0?thin:v[0]==1?Typeface.DEFAULT_BOLD:Typeface.MONOSPACE;
   p.setTypeface(face);p.setTextSize(size);
   float cell=size*.65f, tw=v[0]==4?0:v[0]==3?size:stack?2*cell:p.measureText(digits);
   float h=stack?size*1.52f:v[0]==4?0:size,w=Math.max(tw,dw)+12,total=h+(v[4]==0?48:0);
   CanvasDesign design=remote.studio.design;
   float x=alignment==0?80+w/2:alignment==1?768:1456-w/2;
   float y=quiet?36+total/2:layout.clockCenter();
   if(!quiet&&design.config.has("x")){x=design.get("x");y=design.get("y");}
   design.position(x,y,w,total);
   x=design.clock.centerX();float cy=design.clock.top+h/2;
   DepthMap depth=bg<4&&design.show("depth")?design.maps[bg]:null;
   int level=design.config.optInt("amount"+bg,50);
   Bitmap wall=bitmaps.get("bg"+bg);
   int[] adaptive=auto&&wall!=null?samples[quiet?0:1].resolve(wall,quiet,x-tw/2,design.clock.top,tw,h,dw,design.clock.bottom,depth,level):null;
   if(depth!=null&&level>0)c.saveLayer(0,0,1536,864,null);else c.save();
   if(bg<4)design.clip(c,bg);p.setShadowLayer(7,0,2,adaptive!=null&&ClockColors.light(adaptive[0])<.18f?0x44ffffff:0x77000000);
   if(v[0]==3){
    float radius=size/2;rect(c,x-radius,cy-radius,size,size,radius,a[3]&0xe0ffffff);
    c.save();c.translate(x,cy);p.setColor(a[0]);
    for(int i=0;i<12;i++){c.drawCircle(0,-radius*.83f,i%3==0?radius*.046f:radius*.023f,p);c.rotate(30);}
    Calendar cal=Calendar.getInstance();int min=cal.get(Calendar.MINUTE);
    for(int k=0;k<2;k++){
     c.save();c.rotate(k==0?cal.get(Calendar.HOUR)*30+min*.5f:min*6);
     float thick=radius*(k==0?.058f:.037f),len=radius*(k==0?.5f:.73f);
     rect(c,-thick,-len,2*thick,len+thick,thick,k==0?a[2]:a[0]);c.restore();
    }c.restore();
   }else if(pixel){
    float[] hsv=new float[3];Color.colorToHSV(a[0],hsv);
    float hue=hsv[0];Rect ink=new Rect();p.getTextBounds("0",0,1,ink);
    float base=cy-ink.exactCenterY();
    int offset=adaptive==null?0:5;
    if(adaptive!=null)p.setShadowLayer(size*.052f,0,size*.018f,adaptive[9]);
    int[] shades=adaptive!=null?adaptive:new int[]{a[2],a[0],Color.HSVToColor(new float[]{(hue+45)%360,.37f,1}),Color.HSVToColor(new float[]{(hue+320)%360,.42f,1})};
    if(stack){
     for(int j=0;j<2;j++){String line=j==0?hh:mm;
      for(int i=0;i<line.length();i++){
       p.setColor(shades[offset+j*2+i]);c.drawText(line.substring(i,i+1),x+(i-(line.length()-1)*.5f)*cell,base+(j-.5f)*size*.756f,p);
      }
     }
    }else{
     float left=x-tw/2;p.setTextAlign(Paint.Align.LEFT);
     for(int i=0;i<digits.length();i++){String s=digits.substring(i,i+1);p.setColor(adaptive!=null&&digits.charAt(i)==':'?adaptive[5]:shades[offset+(adaptive!=null&&i>digits.indexOf(':')?i-1:i)%4]);c.drawText(s,left,base,p);left+=p.measureText(s);}
    }
   }else if(v[0]!=4){
    p.setColor(adaptive==null?a[2]:adaptive[0]);c.drawText(digits,x,cy-(p.descent()+p.ascent())/2,p);
   }
   if(pixel&&adaptive!=null)p.setShadowLayer(7,0,2,ClockColors.light(adaptive[4])<.18f?0x44ffffff:0x77000000);
   if(v[4]==0&&dimControls()<1){
    int color=adaptive==null?a[2]:adaptive[4];
    text(c,label,x,design.clock.bottom-23,30,(color&0xffffff)|(Math.round(Color.alpha(color)*(1-dimControls()))<<24),1,true);
   }
   p.clearShadowLayer();
   if(depth!=null&&level>0)depth.apply(c,level,Math.max(getWidth()/1536f,getHeight()/864f)*1.004f,Math.min(getWidth()/1536f,getHeight()/864f));
   c.restore();
  }

  int first=0;float fromFirst=0;
  float offset(){return fromFirst+(first-fromFirst)*progress;}
  void fixFocus(){
   if(row==2&&homeVisible()&&!menu.expanded&&quickMode()!=1){row=1;col=menu.clamp(menu.lastFavorite,slots.size());}
   if(row==1)col=Math.min(col,itemCount()-1);first=layout.firstVisible(first,itemCount());
   if(row==1)first=pinOffset(first,col);fromFirst=first;oldCol=col;oldRow=row;progress=1;invalidate();
  }
  int pinOffset(int origin,int index){return layout.origin(origin,index,itemCount());}
  void chooseEdit(){
   if(slots.isEmpty()){showGrid(0);return;}
   String[] names=new String[slots.size()];
   for(int i=0;i<names.length;i++){App a=apps.get(slots.get(i));names[i]=a==null?slots.get(i):a.title;}
   new AlertDialog.Builder(Home.this).setTitle("Изменить плитку").setItems(names,(d,i)->{select(1,i);edit(i);}).setNegativeButton("Назад",null).show();
  }
  void edit(int i){
   remote.studio.rollback();
   if(i>=slots.size()){open(i);return;}
   App a=apps.get(slots.get(i));
   new AlertDialog.Builder(Home.this).setTitle(a==null?slots.get(i):a.title).setItems(new String[]{"Заменить приложение","Передвинуть влево","Передвинуть вправо","В начало ряда","Убрать из избранного"},(d,k)->{
    if(k==0){showGrid(i);return;}
    int to=k==1?Math.max(0,i-1):k==2?Math.min(slots.size()-1,i+1):k==3?0:i;
    String id=slots.remove(i);if(k!=4)slots.add(to,id);else msg("Убрано только из избранного");
    persist();select(1,to);fixFocus();
   }).setNegativeButton("Назад",null).show();
  }
  void favorite(App app){putApp(app,slots.size());}
  void putApp(App app,int i){
   int existing=slots.indexOf(app.pkg);
   if(i>=slots.size()){
    if(existing>=0)i=existing;else{i=slots.size();slots.add(app.pkg);}
   }else if(existing>=0)Collections.swap(slots,i,existing);else slots.set(i,app.pkg);
   persist();leaveGrid();select(1,i);fixFocus();msg("В избранном: "+app.title);
  }
  android.util.LruCache<String,Bitmap> badges=new android.util.LruCache<>(22);
  final Favorites favorites=new Favorites();final TvTiles tvTiles=new TvTiles();
  void card(Canvas c,App app,int[] a){
   if(app==null){rect(c,-108,-61,216,122,26,a[1]);text(c,"Недоступно",0,0,22,a[2],2,true);return;}
   int k=brand(app);
   if(k<4){pic(c,brands[k],-108,-61,216,122,0,255);return;}
   if(FILES.equals(app.pkg)){rect(c,-108,-61,216,122,26,a[4]);ico(c,"folder",-53,0,55,a[5]);text(c,"Файлы",28,0,27,a[5],2,true);return;}
   Bitmap cached=badges.get(app.pkg);
   if(cached==null){
    cached=Bitmap.createBitmap(432,244,Bitmap.Config.ARGB_8888);Canvas out=new Canvas(cached);out.scale(2,2);
    Bitmap symbol=Bitmap.createBitmap(112,112,Bitmap.Config.ARGB_8888);
    appIcon(new Canvas(symbol),app,56,56,108);
    int[] pixels=new int[112*112];symbol.getPixels(pixels,0,112,0,0,112,112);
    int[] tones=Theme.derive(pixels);float[] hsv=new float[3];Color.colorToHSV(tones[0],hsv);
    float h=hsv[0];boolean night=app.pkg.equals("com.termux")||app.pkg.equals("com.bozee.usbdisplay")||app.pkg.startsWith("su.happ");
    int left=Theme.color(h,night?.56f:.09f,night?.30f:1f),right=Theme.color(h+15,night?.75f:.33f,night?.53f:.97f);
    if(app.pkg.equals("com.termux")){left=0xff121622;right=0xff25314b;}
    if(app.pkg.equals("com.bozee.usbdisplay")){left=0xff075b9c;right=0xff0085aa;}
    Paint paint=new Paint(7);paint.setShader(new LinearGradient(0,0,216,122,left,right,Shader.TileMode.CLAMP));out.drawRoundRect(0,0,216,122,26,26,paint);paint.setShader(null);
    String label=app.title.replaceAll("\\s+"," ").trim();
    if(label.isEmpty())label=app.pkg;
    paint.setTypeface(Typeface.create("sans-serif",Typeface.BOLD));paint.setTextSize(27);paint.setColor(night?Color.WHITE:0xff151828);paint.setLetterSpacing(-.035f);
    while(paint.measureText(label)>123&&paint.getTextSize()>18)paint.setTextSize(paint.getTextSize()-1);
    String line1=label,line2="";if(paint.measureText(label)>123){
     int cut=paint.breakText(label,true,123,null);int space=label.lastIndexOf(' ',cut);if(space>1)cut=space;
     line1=label.substring(0,cut);line2=label.substring(cut).trim();
     if(paint.measureText(line2)>123)line2=line2.substring(0,paint.breakText(line2,true,104,null))+"…";
    }
    float start=(216-64-Math.max(paint.measureText(line1),paint.measureText(line2)))/2;
    out.drawBitmap(symbol,null,new RectF(start,34,start+54,88),new Paint(7));symbol.recycle();
    float base=61-(paint.ascent()+paint.descent())/2;
    out.drawText(line1,start+64,line2.isEmpty()?base:base-11,paint);if(!line2.isEmpty())out.drawText(line2,start+64,base+11,paint);
    badges.put(app.pkg,cached);
   }
   p.setAlpha(255);c.drawBitmap(cached,null,new RectF(-108,-61,108,61),p);
  }
  void gridClick(){
   if(at<0){filter=tab;buildGrid(true);animateEntry();return;}
   if(at>=shown.size())return;
   App a=shown.get(at);if(assignSlot>=0)putApp(a,assignSlot);else openApp(a);
  }
  RectF gridRect(int i){
   if(i<0)return new RectF(tabX[tab]-6,262,tabX[tab]+tabW[tab]+6,332);
   int pos=i%10,x=80+(pos%5)*280,y=380+(pos/5)*181;
   return new RectF(x-8,y-8,x+264,y+153);
  }
  void gridMove(int dx,int dy){
   RectF prevRect=gridRect(at);int start=pageBase;
   if(at<0&&dx!=0)tab=(tab+dx+4)%4;
   else {int next=Theme.move(at,dx,dy,shown.size());if(at>=0&&next<0)tab=filter;at=next;}
   pageBase=Math.max(0,at)/10*10;if(start!=pageBase)animateEntry();
   if(glide!=null)glide.cancel();lastRing=prevRect;travel=0;glide=ValueAnimator.ofFloat(0,1);glide.setDuration(165);
   glide.setInterpolator(new android.view.animation.DecelerateInterpolator());glide.addUpdateListener(v->{travel=(Float)v.getAnimatedValue();invalidate();});glide.start();
  }
  void gridTouch(float x,float y){
   if(y<240&&x<180){leaveGrid();return;}
   if(y>250&&y<350){for(int i=0;i<4;i++)if(x>=tabX[i]&&x<tabX[i]+tabW[i]){tab=i;at=-1;gridClick();return;}}
   if(y>745){if(x>1210&&pageBase+10<shown.size())at=pageBase+10;else if(x>980&&pageBase>=10)at=pageBase-10;else return;pageBase=at/10*10;animateEntry();return;}
   for(int i=pageBase;i<Math.min(shown.size(),pageBase+10);i++)if(gridRect(i).contains(x,y)){at=i;gridClick();return;}
  }
  void appIcon(Canvas c,App app,int x,int y,int size){
   try{Drawable d=appIcons.get(app.pkg);if(d==null){d=app.info.loadIcon(getPackageManager());if(appIcons.size()>60)appIcons.clear();appIcons.put(app.pkg,d);}
    if(d!=null){d.setBounds(x-size/2,y-size/2,x+size/2,y+size/2);d.draw(c);return;}
   }catch(RuntimeException ignored){}
   text(c,"•",x,y,40,Color.WHITE,2,true);
  }
  void heading(Canvas c,String title,int[] a){
   rect(c,80,158,64,64,32,a[1]);text(c,"←",112,188,37,a[2],2,true);text(c,title,168,190,50,a[2],2,false);
  }
  void drawGrid(Canvas c,int[] a){
   c.save();c.translate(0,(1-entry)*26);heading(c,assignSlot<0?"Все приложения":"Выбери приложение для плитки "+(assignSlot+1),a);
   for(int i=0;i<4;i++){rect(c,tabX[i],268,tabW[i],58,29,i==filter?a[0]:a[1]);text(c,cats[i],tabX[i]+tabW[i]/2,297,23,i==filter?a[3]:a[2],2,true);}
   if(shown.isEmpty())text(c,"В этой категории пока нет приложений",768,530,32,a[2],1,true);
   for(int i=pageBase;i<Math.min(shown.size(),pageBase+10);i++){
    App app=shown.get(i);RectF r=gridRect(i);int x=(int)r.left+8,y=(int)r.top+8,k=brand(app);
    c.save();c.translate(x+128,y+72);c.scale(256f/216,145f/122);card(c,app,a);c.restore();
   }
   RectF r=gridRect(at);if(lastRing!=null&&travel<1)r=new RectF(lastRing.left+(r.left-lastRing.left)*travel,lastRing.top+(r.top-lastRing.top)*travel,lastRing.right+(r.right-lastRing.right)*travel,lastRing.bottom+(r.bottom-lastRing.bottom)*travel);
   stroke(c,r,36,a[0]);rect(c,80,780,56,38,12,a[1]);text(c,"OK",108,799,19,a[2],2,true);
   text(c,assignSlot<0?"Открыть":"Выбрать",152,799,22,a[2],1,false);
   if(assignSlot<0)text(c,"Удерживай OK, чтобы добавить в избранное",324,799,22,a[2],1,false);
   if(shown.size()>10)text(c,"‹    "+(1+pageBase/10)+" / "+((shown.size()+9)/10)+"    ›",1285,799,26,a[0],2,true);
   text(c,"Всего: "+shown.size(),1400,799,21,a[2],1,true);c.restore();
  }
  boolean sources,preview,busy;int src=0,action=2;
  String[] sourcesText={"Недавние","Загрузки","USB-накопитель","Память устройства","Медиатека"};
  String photoName=prefs.getString("photo","Моё фото"),tempName;
  android.util.AtomicFile savedFile=new android.util.AtomicFile(new File(getFilesDir(),"wall.jpg"));
  void restorePhoto(){
   try{
    byte[] wall=savedFile.readFully();remote.studio.design.maps[3]=DepthMap.read(wall);
    Bitmap b=BitmapFactory.decodeByteArray(wall,0,wall.length);if(b!=null){bitmaps.put("bg3",b);colors[3]=derive(b);}}catch(Exception ignored){}
   if(bg<0||bg>3||bg==3&&!bitmaps.containsKey("bg3"))bg=old=prev=0;
   from=colors[auto?bg:0];
  }
  void sources(){
   sources=true;preview=false;src=bitmaps.containsKey("bg3")?5:0;animateEntry();
  }
  void previewPhoto(Bitmap b,String title,int[] pal){
   bitmaps.put("bg4",b);colors[4]=pal;tempName=title;sources=false;preview=true;action=2;
   theme(4,auto);animateEntry();
  }
  void applyPhoto(){
   if(busy)return;
   Bitmap bitmap=bitmaps.get("bg4");if(bitmap==null)return;
   busy=true;invalidate();
   new Thread(()->{
    FileOutputStream out=null;
    try{
     out=savedFile.startWrite();if(!bitmap.compress(Bitmap.CompressFormat.JPEG,93,out))throw new IOException();savedFile.finishWrite(out);
     runOnUiThread(()->{
      if(isDestroyed())return;busy=false;photoName=tempName;prefs.edit().putString("photo",photoName).apply();
      remote.studio.design.clearPhoto();bitmaps.put("bg3",bitmap);bitmaps.remove("bg4");colors[3]=colors[4];
      if(blend!=null)blend.cancel();old=bg=3;fade=1;preview=false;slide=0;save();invalidate();
     });
    }catch(Exception e){if(out!=null)savedFile.failWrite(out);runOnUiThread(()->{busy=false;invalidate();msg("Не удалось сохранить обои. Проверь свободное место.");});}
   }).start();
  }
  void cancelPhoto(){
   if(busy)return;
   if(preview){theme(prev,before);sources();}
   else if(sources){sources=false;choice=5;invalidate();}
  }
  void photoClick(){
   if(busy)return;
   if(preview){if(action==0)theme(bg,!auto);else if(action==1)cancelPhoto();else applyPhoto();}
   else if(src==5){if(bitmaps.containsKey("bg3"))previewPhoto(bitmaps.get("bg3"),photoName,colors[3]);else browse(0);}
   else if(src==4){requestedSource=0;localPhotos();}else browse(src);
  }
  void photoMove(int dx,int dy){
   if(busy)return;
   if(preview)action=(action+dx+3)%3;
   else if(dx>0)src=5;else if(dx<0)src=0;else if(src<5)src=(src+dy+5)%5;
   invalidate();
  }
  void drawSources(Canvas c,int[] a){
   c.save();c.translate(0,(1-entry)*26);heading(c,"Свои обои",a);
   rect(c,80,283,366,502,36,a[3]);text(c,"Где искать",108,332,26,a[2],2,false);
   for(int i=0;i<5;i++){
    int y=375+i*79;if(src==i)rect(c,96,y,334,70,35,a[1]);
    ico(c,i==0||i==4?"wall":"folder",133,y+35,31,a[0]);text(c,sourcesText[i],168,y+35,24,a[2],2,false);
   }
   RectF r=new RectF(490,283,1456,785);Path mask=new Path();mask.addRoundRect(r,36,36,Path.Direction.CW);
   boolean saved=bitmaps.containsKey("bg3");
   c.save();c.clipPath(mask);pic(c,saved?"bg3":"bg"+prev,490,260,966,544,0,255);
   rect(c,490,683,966,102,0,a[3]);text(c,saved?shortName(photoName):"Фото с устройства",522,734,29,a[2],2,false);
   rect(c,1179,702,250,64,32,a[0]);text(c,busy?"Загрузка…":saved?"Предпросмотр":"Выбрать файл",1304,734,23,a[3],2,true);
   c.restore();if(src==5)stroke(c,r,36,a[0]);c.restore();
  }
  void drawPreview(Canvas c,int[] a){
   c.save();c.translate(80,707+(1-entry)*130);rect(c,0,0,1376,112,38,a[3]);text(c,shortName(tempName),36,55,28,a[2],2,false);
   rect(c,338,23,324,66,33,a[1]);text(c,"Цвета из обоев",362,56,24,a[2],2,false);
   rect(c,576,39,64,34,17,auto?a[0]:0xff868292);rect(c,auto?610:581,44,24,24,12,auto?a[3]:Color.WHITE);
   for(int j=0;j<3;j++)rect(c,688+j*39,38,36,36,18,a[j==1?4:j]);
   rect(c,862,23,224,66,33,a[1]);text(c,"Другое фото",974,56,24,a[2],2,true);
   rect(c,1104,23,244,66,33,a[0]);text(c,busy?"Сохранение…":"✓  Применить",1226,56,25,a[3],2,true);
   stroke(c,new RectF(action==0?332:action==1?856:1098,17,action==0?668:action==1?1092:1354,95),39,a[2]);c.restore();
  }

  Paint p=new Paint(7);HashMap<String,Bitmap> bitmaps=new HashMap<>();
  int row=1,col=0,bg=prefs.getInt("bg",0),old=bg,prev=bg,choice=bg;
  boolean auto=prefs.getBoolean("auto",true),before=auto,panel=false;
  float slide=0,fade=1,progress=1;int oldRow=1,oldCol=0;
  ValueAnimator sheet,shift,blend;
  String[] names={"Сумерки","Горное озеро","Пески"};
  String[] icons={"grid","search","wall","gear"},quick={"Все приложения","Поиск","Стиль","Настройки"};
  String[] brands={"yt","kp","nf","rt"};
  final int[] widths={300,180,180,238};
  int[][] colors={{0xffddc6ff,0xff332e48,0xffece0ff,0xff19152b,0xffc5daff,0xff273964},{0xff9becd3,0xff183d39,0xffd5f9ef,0xff092523,0xffbce7f2,0xff113f4b},{0xffffbe93,0xff50332b,0xffffeadd,0xff2e1b18,0xffffd99c,0xff583318},new int[6],new int[6]};
  int[] from=colors[0];
  int[] palette(){int[] goal=colors[auto?bg:0];if(fade>=1)return goal;int[] a=new int[6];for(int i=0;i<6;i++)a[i]=(Integer)new ArgbEvaluator().evaluate(fade,from[i],goal[i]);return a;}
  Runnable tick=new Runnable(){public void run(){invalidate();postDelayed(this,60100-System.currentTimeMillis()%60000);}};
  Desk(){super(Home.this);for(int i=0;i<layout.v.length;i++)layout.set(i,prefs.getInt(i==10?"favoriteStyle":"design"+i,layout.v[i]));setFocusable(true);setFocusableInTouchMode(true);setClickable(true);
   for(String n:"bg0 bg1 bg2 avatar search wifi gear bt volume wall folder star kp nf rt yt playtv chrometv quicktv filestv".split(" ")){
    try(InputStream s=getAssets().open(n+".png")){bitmaps.put(n,BitmapFactory.decodeStream(s));}catch(Exception ignored){}
   }
   try(InputStream av=Pairing.read(Home.this,"avatar")){bitmaps.put("avatar",BitmapFactory.decodeStream(av));}catch(Exception ignored){}
   restorePhoto();
  }
  void rect(Canvas c,float x,float y,float w,float h,float r,int color){
   p.setColor(color);c.drawRoundRect(x,y,x+w,y+h,r,r,p);
  }
  void stroke(Canvas c,RectF r,float radius,int color){p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(5);p.setColor(color);c.drawRoundRect(r,radius,radius,p);p.setStyle(Paint.Style.FILL);}
  void text(Canvas c,String s,float x,float y,float size,int color,int weight,boolean center){
   p.setColor(color);p.setTypeface(weight==0?thin:weight==1?normal:medium);p.setTextSize(size);p.setTextAlign(center?Paint.Align.CENTER:Paint.Align.LEFT);
   c.drawText(s,x,y-(p.descent()+p.ascent())/2,p);
  }
  Typeface thin=Typeface.create("sans-serif-light",0),normal=Typeface.create("sans-serif",0),medium=Typeface.create("sans-serif-medium",0);
  void pic(Canvas c,String key,float x,float y,float w,float h,int tint,int alpha){
   Bitmap b=bitmaps.get(key);if(b==null)return;p.setAlpha(alpha);if(tint!=0)p.setColorFilter(new PorterDuffColorFilter(tint,PorterDuff.Mode.SRC_IN));
   c.drawBitmap(b,null,new RectF(x,y,x+w,y+h),p);p.setColorFilter(null);p.setAlpha(255);
  }
  void ico(Canvas c,String key,float x,float y,float s,int color){pic(c,key,x-s/2,y-s/2,s,s,color,255);}
  RectF bounds(int r,int i){

   if(r==1){
    int cols=layout.cols();float x=layout.left()+(layout.rows()==1?i-offset():i%cols)*(layout.width()+layout.gap());
    float y=railTop()+(layout.rows()==1?0:i/cols-offset()/cols)*layout.pitch();
    return new RectF(x,y,x+layout.width(),y+layout.height());
   }
   boolean labels=remote.studio.design.show("labels");
   float left=labels?292:576;
   for(int a=0;a<i;a++)left+=(labels?widths[a]:78)+18;
   return new RectF(left,738,left+(labels?widths[i]:78),810);
  }
  int nearestQuick(float x){
   int best=0;
   for(int i=1;i<4;i++)if(Math.abs(bounds(2,i).centerX()-x)<Math.abs(bounds(2,best).centerX()-x))best=i;
   return best;

  }
  String shortName(String s){p.setTypeface(medium);p.setTextSize(21);int m=p.breakText(s,true,178,null);return m<s.length()?s.substring(0,m)+"…":s;}
  LinearGradient vgrad=new LinearGradient(0,0,0,864,new int[]{0x520d0b20,0x000d0b20,0x140d0b20,0xbd0d0b20,0xfa0d0b20},new float[]{0,.27f,.46f,.7f,1},Shader.TileMode.CLAMP);
  LinearGradient hgrad=new LinearGradient(0,0,960,0,0x73101028,0x00101028,Shader.TileMode.CLAMP);
  SimpleDateFormat time=new SimpleDateFormat("HH:mm",Locale.US),date=new SimpleDateFormat("EEEE, d MMMM",new Locale("ru"));
  @Override protected void onDraw(Canvas c){
   super.onDraw(c);c.drawColor(0xff0d0b20);c.save();
   float scale=Math.min(getWidth()/1536f,getHeight()/864f);
   float cover=Math.max(getWidth()/1536f,getHeight()/864f)*1.004f;
   c.translate((getWidth()-1536*cover)/2,(getHeight()-864*cover)/2);c.scale(cover,cover);
   int[] a=palette();int white=Color.WHITE;
   if(fade<1&&old!=bg)pic(c,"bg"+old,0,0,1536,864,0,255);
   pic(c,"bg"+bg,0,0,1536,864,0,old==bg?255:(int)(fade*255));
   shade(c);
   c.restore();c.save();c.translate((getWidth()-1536*scale)/2,(getHeight()-864*scale)/2);c.scale(scale,scale);
   if(styling)frameStyle(c,a);
   if(library||sources)rect(c,-2000,-2000,6000,6000,0,0xb8100e21);
   float t=level();if(bg>=3&&!library&&!sources)rect(c,-2000,-2000,6000,6000,0,(Math.round(t*51)<<24)|0x100e21);
   CanvasDesign design=remote.studio.design;float hidden=dimControls();
   if(hidden<1&&design.show("brand")){
    if(hidden>0)c.saveLayerAlpha(0,0,500,140,Math.round((1-hidden)*255));
    p.setShadowLayer(7,0,2,0xaa000000);ico(c,"star",102,78,46,a[0]);text(c,"GugelGPT TV",136,78,35,white,2,false);p.clearShadowLayer();
    if(hidden>0)c.restore();
   }

   if(library||sources){if(library)drawGrid(c,a);else drawSources(c,a);c.restore();return;}
   if(t<1){layer(c,0,864,1-t);drawClock(c,a,true);c.restore();}
   if(t>0){layer(c,0,864,t);drawClock(c,a,false);c.restore();}
   if(hidden>=1){c.restore();return;}
   if(hidden>0)c.saveLayerAlpha(0,0,1536,864,Math.round((1-hidden)*255));
   if(slide<1||preview){
    if(design.show("favorites"))text(c,"Избранное",80,railTop()-45,30,white,2,false);
    int end=itemCount();
    if(!preview&&menu.expanded)text(c,(first>0?"‹   ":"")+(moving?marked+1:row==1?col+1:first+1)+" / "+end+(first+layout.capacity()<end?"   ›":""),1386,railTop()-45,22,a[2],2,true);
    float railLeft=layout.left(),railRight=railLeft+layout.cols()*layout.width()+(layout.cols()-1)*layout.gap();
    c.save();c.clipRect(railLeft-12,railTop()-13,railRight+12,railTop()+layout.height()+(layout.rows()-1)*layout.pitch()+12);
    for(int i=Math.max(0,(int)offset()-layout.cols());i<Math.min(end,(int)offset()+layout.capacity()+layout.cols());i++){
     RectF b=bounds(1,i);float x=b.centerX(),y=b.centerY();float f=styling?(moving&&marked==i?1:0):row==1&&col==i?progress:oldRow==1&&oldCol==i?1-progress:0;
     if(b.right<58||b.left>1479||b.bottom<railTop()-15||b.top>railTop()+layout.height()+(layout.rows()-1)*layout.pitch()+15)continue;
     c.save();c.translate(x,y-2*f);float factor=b.width()/216f*(1+.035f*f);c.scale(factor,factor);
     if(i<slots.size()){App pinned=apps.get(slots.get(i));if(remote.studio.draw(c,pinned)){}else if(layout.v[10]==2&&pinned!=null)tvTiles.draw(this,c,pinned,a);else if(layout.v[10]==0&&pinned!=null)favorites.draw(this,c,pinned,a,f);else card(c,pinned,a);}
     else{rect(c,-108,-61,216,122,layout.v[10]==2?12:26,a[1]);boolean add=i==slots.size();if(add)text(c,"+",0,-16,48,a[0],1,true);else ico(c,"gear",0,-14,40,a[0]);text(c,add?"Добавить":"Изменить",0,28,22,a[2],2,true);}
     c.restore();
    }
    c.restore();
    if(styling&&moving){RectF mark=bounds(1,marked);mark.inset(-9,-9);stroke(c,mark,layout.v[10]==2?20:32,grab?Color.WHITE:a[0]);}
    if(preview){drawPreview(c,a);c.restore();return;}
    float qa=quickMode()==1?1:quickMode()==2&&row!=2?0:t;
    if(qa>0){layer(c,658,864,qa);c.translate(0,48*(1-qa));
     if(design.show("heading"))text(c,"Быстрый доступ",768,699,24,a[2],2,true);
     for(int i=0;i<4;i++){
      RectF b=bounds(2,i);boolean labels=design.show("labels");
      rect(c,b.left,b.top,b.width(),72,36,a[1]);
      float x=labels?b.left+41:b.centerX();
      if(i==0){for(int j=-1;j<2;j++)for(int k=-1;k<2;k++)rect(c,x-3+j*9,771+k*9,6,6,2,a[0]);}
      else ico(c,icons[i],x,774,31,a[0]);
      if(labels)text(c,quick[i],b.left+70,774,25,a[2],2,false);
      if(i==3&&Update.available){
       rect(c,x+6,752,18,18,9,a[1]);rect(c,x+9,755,12,12,6,0xffff987f);
      }
     }

    c.restore();}if(styling){drawEditor(c,a);c.restore();return;}
    RectF b=bounds(row,col),o=bounds(oldRow,oldCol);b.inset(row==1?-10:-6,row==1?-10:-6);o.inset(oldRow==1?-10:-6,oldRow==1?-10:-6);
    b.offset(0,row==1?-3:0);o.offset(0,oldRow==1?-3:0);
    if(row==2){layer(c,0,864,qa);c.translate(0,48*(1-qa));}
    stroke(c,new RectF(o.left+(b.left-o.left)*progress,o.top+(b.top-o.top)*progress,o.right+(b.right-o.right)*progress,o.bottom+(b.bottom-o.bottom)*progress),row==1?(layout.v[10]==2?20:32):40,a[0]);
    if(row==2)c.restore();

   }
   if(hidden>0)c.restore();
   if(slide>0)drawSheet(c,a);drawer.draw(c,a);c.restore();
  }
  Map<String,Drawable> appIcons=new HashMap<>();
 void drawSheet(Canvas c,int[] a){
   c.save();c.translate(56,435+(1-slide)*460);
   rect(c,0,0,1424,390,40,a[3]);text(c,"Обои и цвет",40,55,36,a[2],2,false);
   rect(c,490,25,326,60,30,a[1]);text(c,"Цвета из обоев",512,55,24,a[2],2,false);
   rect(c,729,38,64,34,17,auto?a[0]:0xff868292);rect(c,auto?763:734,43,24,24,12,auto?a[3]:Color.WHITE);
   for(int i=0;i<3;i++)rect(c,836+i*35,39,32,32,16,a[i==1?4:i]);
   rect(c,969,24,222,62,31,a[1]);text(c,"+  Свои обои",1080,55,24,a[2],2,true);
   if(choice==5)stroke(c,new RectF(963,18,1197,92),37,a[0]);
   rect(c,1214,24,170,62,31,a[0]);text(c,"Готово",1299,55,25,a[3],2,true);
   if(choice==3)stroke(c,new RectF(484,19,822,91),36,a[0]);if(choice==4)stroke(c,new RectF(1208,18,1390,92),37,a[2]);
   for(int i=0;i<3;i++){
    int x=40+i*456;RectF r=new RectF(x,111,x+432,352);Path path=new Path();path.addRoundRect(r,24,24,Path.Direction.CW);
    c.save();c.clipPath(path);pic(c,"bg"+i,x,111,432,241,0,255);c.restore();
    float w=i==1?214:i==0?156:129;
    rect(c,x+16,287,w,48,24,i==bg?a[0]:a[3]);text(c,names[i],x+16+w/2,311,23,i==bg?a[3]:a[2],2,true);
    if(choice==i){r.inset(-5,-5);stroke(c,r,29,a[0]);}
   }c.restore();
  }
  void panel(boolean show){
   if(show){prev=bg;before=auto;choice=bg==3?5:bg;}else theme(prev,before);
   if(!show&&fromStyle){if(sheet!=null)sheet.cancel();slide=0;panel=false;fromStyle=false;styling=true;entry=1;invalidate();return;}
   panel=show;if(sheet!=null)sheet.cancel();sheet=ValueAnimator.ofFloat(slide,show?1:0);sheet.setDuration(330);sheet.setInterpolator(new android.view.animation.DecelerateInterpolator());sheet.addUpdateListener(v->{slide=(Float)v.getAnimatedValue();invalidate();});sheet.start();
  }
  void save(){prefs.edit().putInt("bg",bg).putBoolean("auto",auto).apply();prev=bg;before=auto;panel(false);}
  void theme(int id,boolean adapt){
   if(bg==id&&auto==adapt)return;
   if(blend!=null)blend.cancel();from=palette();old=bg;bg=id;auto=adapt;fade=0;blend=ValueAnimator.ofFloat(0,1);blend.setDuration(old==bg?270:450);blend.addUpdateListener(v->{fade=(Float)v.getAnimatedValue();invalidate();});blend.start();
  }
  void select(int r,int i){
   if(r==1)menu.lastFavorite=i;if(row==r&&col==i)return;float origin=offset();if(shift!=null)shift.cancel();fromFirst=origin;if(r==1)first=pinOffset(first,i);oldRow=row;oldCol=col;row=r;col=i;progress=0;
   shift=ValueAnimator.ofFloat(0,1);shift.setDuration(180);shift.setInterpolator(new android.view.animation.DecelerateInterpolator());shift.addUpdateListener(v->{progress=(Float)v.getAnimatedValue();invalidate();});shift.start();
  }
  void activate(){
   if(drawer.open){drawer.activate();return;}
   if(styling){styleAction();return;}
   if(library){gridClick();return;}if(sources||preview){photoClick();return;}if(panel){if(choice==5){sources();return;}if(choice==3){theme(bg,!auto);}else save();return;}
   if(row==1){if(menu.expanded&&col<slots.size())toggleMenu();open(col);return;}
   switch(col){
    case 0:showGrid(-1);break;
    case 1:searchApps();break;
    case 2:startStyle();break;
    case 3:drawer.setOpen(true);break;
   }

  }
  boolean held;
  boolean ok(int k){return k==23||k==66||k==160||k==96;}
  @Override public boolean onKeyDown(int k,KeyEvent e){
   if(ok(k)){if(e.getRepeatCount()==0){held=false;e.startTracking();}return true;}
   if(k<19||k>22)return super.onKeyDown(k,e);
   int dx=k==21?-1:k==22?1:0,dy=k==19?-1:k==20?1:0;
   if(drawer.open){drawer.move(dx,dy);return true;}
   if(styling){styleChange(dx,dy);return true;}
   if(library){gridMove(dx,dy);return true;}
   if(sources||preview){photoMove(dx,dy);return true;}
   if(panel){
    if(dy<0)choice=choice<3?5:choice;
    else if(dy>0){choice=bg<3?bg:0;theme(choice,auto);}
    else if(choice>=3){int[] order={3,5,4};choice=order[((choice==3?0:choice==5?1:2)+dx+3)%3];}
    else{choice=(choice+dx+3)%3;theme(choice,auto);}
    invalidate();return true;
   }
   if(dx!=0){select(row,row==1?Math.max(0,Math.min(itemCount()-1,col+dx)):HomeMenu.quickStep(col,dx));}

   else{
    int cols=layout.cols(),last=itemCount()-1;
    if(row==1){
     int local=col-first,which=local/cols;
     if(layout.rows()==2&&dy>0&&which==0&&first+cols<=last)select(1,Math.min(last,col+cols));
     else if(layout.rows()==2&&dy<0&&which==1)select(1,col-cols);
     else if(dy>0&&(menu.expanded||quickMode()==1))select(2,nearestQuick(bounds(1,col).centerX()));
     else if(!menu.expanded&&dy<0&&e.getRepeatCount()>=3)toggleMenu();
    }else if(row==2&&dy<0){
     int line=(layout.rows()==2&&first+cols<=last)?cols:0;

     int local=Math.round((bounds(row,col).centerX()-layout.left()-layout.width()/2)/(layout.width()+layout.gap()));
     select(1,Math.min(last,first+line+Math.max(0,Math.min(cols-1,local))));
    }
   }
   return true;
  }
  @Override public boolean onKeyLongPress(int k,KeyEvent e){if(styling)return false;if(ok(k)&&library&&at>=0&&at<shown.size()){held=true;if(assignSlot<0)favorite(shown.get(at));else gridClick();return true;}if(ok(k)&&!panel&&!library&&row==1){held=true;edit(col);return true;}return false;}
  @Override public boolean onKeyUp(int k,KeyEvent e){if(ok(k)){if(!held&&!e.isCanceled()){if(e.getEventTime()-e.getDownTime()<550||!onKeyLongPress(k,e))activate();}return true;}return super.onKeyUp(k,e);}
  float touchX;long touchTime;
  @Override public boolean onTouchEvent(MotionEvent event){
   if(event.getAction()==MotionEvent.ACTION_DOWN){touchX=event.getX();touchTime=event.getEventTime();}
   if(event.getAction()==MotionEvent.ACTION_UP){
    float scale=Math.min(getWidth()/1536f,getHeight()/864f),x=(event.getX()-getWidth()/2f)/scale+768,y=(event.getY()-getHeight()/2f)/scale+432;
    if(drawer.open){drawer.touch(x,y);return true;}
    if(styling){styleTap(x,y);return true;}
    if(homeVisible()&&y<135&&x<460){toggleMenu();return true;}
    if(!library&&!sources&&!panel&&!preview&&y>railTop()-16&&y<675+HomeMenu.shift(level())&&Math.abs(touchX-event.getX())>70*scale){select(1,touchX>event.getX()?Math.min(itemCount()-1,first+layout.capacity()):Math.max(0,first-1));return true;}
    if(library){gridTouch(x,y);return true;}
    if(preview){if(y>707){if(x>1180)action=2;else if(x>930)action=1;else if(x>=400&&x<750)action=0;else return true;photoClick();}return true;}
    if(sources){if(x<200&&y<230)cancelPhoto();else if(y>280){if(x>=490)src=5;else if(y>=375&&y<770)src=(int)((y-375)/79);else return true;photoClick();}return true;}
    if(panel){
     if(y<435)panel(false);else if(y<536){if(x>1260)save();else if(x>=1015)sources();else if(x>=540&&x<900){choice=3;theme(bg,!auto);}}
     else if(x>=96&&x<=1440){choice=Math.min(2,(int)((x-96)/456));theme(choice,auto);invalidate();}
    }else for(int r=1;r<=(quickMode()==1||menu.expanded&&(quickMode()!=2||row==2)?2:1);r++)for(int i=r==1?first:0;i<(r==1?Math.min(first+layout.capacity(),itemCount()):4);i++)if(bounds(r,i).contains(x,y)){
     select(r,i);if(r==1&&event.getEventTime()-touchTime>550)edit(i);else activate();return true;
    }

   }return true;
  }
 }
}


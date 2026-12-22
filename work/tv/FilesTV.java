package tv.gugelgpt.home;
import android.app.*;
import android.content.*;
import android.graphics.*;
import android.graphics.drawable.*;
import android.os.*;
import android.os.storage.*;
import android.provider.Settings;
import android.view.*;
import android.widget.*;
import android.net.Uri;
import java.io.*;
import java.util.*;

public class FilesTV extends Activity {
 ListView list;TextView title,sub,hint;
 File dir,root,copy;
 ArrayList<File> rows=new ArrayList<>();
 ArrayList<String> names=new ArrayList<>();
 int generation; boolean copying;
 float scale;
 int px(float n){return Math.round(n*scale);}
 TextView label(String t,int size,int color){
  TextView v=new TextView(this);v.setText(t);v.setTextColor(color);v.setTextSize(0,px(size));v.setSingleLine();v.setEllipsize(android.text.TextUtils.TruncateAt.END);v.setGravity(Gravity.CENTER_VERTICAL);return v;
 }
 static GradientDrawable bg(int color,float radius){GradientDrawable d=new GradientDrawable();d.setColor(color);d.setCornerRadius(radius);return d;}
 void say(String t){Toast.makeText(this,t,Toast.LENGTH_LONG).show();}
 public void onCreate(Bundle b){
  super.onCreate(b);scale=Math.min(getResources().getDisplayMetrics().widthPixels/1536f,getResources().getDisplayMetrics().heightPixels/864f);
  LinearLayout page=new LinearLayout(this);page.setOrientation(1);page.setPadding(px(80),px(43),px(80),px(32));page.setBackground(new GradientDrawable(GradientDrawable.Orientation.TL_BR,new int[]{0xff33284f,0xff121021,0xff151524}));
  title=label("Файлы",46,Color.WHITE);title.setTypeface(Typeface.DEFAULT_BOLD);page.addView(title,-1,px(68));title.setOnClickListener(v->onBackPressed());
  sub=label("",23,0xffd5c7f7);page.addView(sub,-1,px(61));
  list=new ListView(this);list.setCacheColorHint(Color.TRANSPARENT);list.setDivider(new ColorDrawable(Color.TRANSPARENT));list.setDividerHeight(px(7));list.setSelector(new ColorDrawable(Color.TRANSPARENT));
  page.addView(list,new LinearLayout.LayoutParams(-1,0,1));hint=label("",22,0xffe6dcfc);page.addView(hint,-1,px(63));setContentView(page);
  list.setOnItemClickListener((p,v,i,id)->click(i));list.setOnItemLongClickListener((p,v,i,id)->{actions(i);return true;});
  list.setOnKeyListener((v,k,e)->{if(k==KeyEvent.KEYCODE_MENU||k==KeyEvent.KEYCODE_DPAD_RIGHT){if(e.getAction()==0&&e.getRepeatCount()==0)actions(list.getSelectedItemPosition());return true;}return false;});
 }
 public void onWindowFocusChanged(boolean f){super.onWindowFocusChanged(f);if(f)getWindow().getDecorView().setSystemUiVisibility(5894);}
 public void onResume(){super.onResume();refresh();}
 void entry(String s,File f){names.add(s);rows.add(f);}
 boolean full(){return Build.VERSION.SDK_INT<30||Environment.isExternalStorageManager();}
 void refresh(){
  int g=++generation;File current=dir;
  if(current==null){
   rows.clear();names.clear();title.setText("Файлы");sub.setText("Хранилище   /   GugelGPT TV");
   entry("Загрузки",Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS));
   entry("Память проектора",Environment.getExternalStorageDirectory());
   if(Build.VERSION.SDK_INT>=30)for(StorageVolume v:getSystemService(StorageManager.class).getStorageVolumes()){
    if(!v.isPrimary()&&v.getDirectory()!=null&&v.getState().startsWith("mounted"))entry("USB   ·   "+v.getDescription(this),v.getDirectory());
   }
   entry("Обновление GugelGPT TV",null);
   if(!full())entry("Разрешить доступ к файлам",null);
   showList(0);return;
  }
  title.setText("‹   "+current.getName());sub.setText("Читаю папку…");
  int position=Math.max(0,list.getSelectedItemPosition());list.setAdapter(null);
  new Thread(()->{
   File[] found=current.listFiles();if(found!=null)Arrays.sort(found,(a,b)->a.isDirectory()!=b.isDirectory()?(a.isDirectory()?-1:1):a.getName().compareToIgnoreCase(b.getName()));
   runOnUiThread(()->{
    if(g!=generation||isDestroyed())return;rows.clear();names.clear();
    entry("..    Назад",null);
    if(copy!=null)entry("Вставить копию   ·   "+copy.getName(),null);
    if(found!=null)for(File f:found)if(!f.isHidden())entry(f.getName(),f);
    if(!full())entry("Разрешить доступ к файлам",null);
    sub.setText(current.getPath()+"   ·   "+(found==null?"Нет доступа":found.length+" объектов")+"   ·   Свободно "+size(current.getUsableSpace()));
    showList(position);
   });
  }).start();
 }
 String size(long b){return android.text.format.Formatter.formatShortFileSize(this,b);}
 void showList(int pos){
  hint.setText(copying?"Копирование…":"OK   Открыть       →   Действия       Назад   Выше"+(copy==null?"":"       Выбрано: "+copy.getName()));
  list.setAdapter(new BaseAdapter(){
   public int getCount(){return rows.size();} public Object getItem(int i){return rows.get(i);} public long getItemId(int i){return i;}
   public View getView(int i,View unused,ViewGroup p){
    File f=rows.get(i);boolean folder=f!=null&&f.isDirectory();
    LinearLayout l=new LinearLayout(FilesTV.this);l.setGravity(Gravity.CENTER_VERTICAL);l.setPadding(px(24),0,px(26),0);l.setLayoutParams(new AbsListView.LayoutParams(-1,px(83)));
    StateListDrawable back=new StateListDrawable();back.addState(new int[]{android.R.attr.state_selected},bg(0xff65518b,px(24)));back.addState(new int[]{android.R.attr.state_pressed},bg(0xff675792,px(24)));back.addState(new int[]{},bg(0xff302943,px(24)));l.setBackground(back);
    String type=f==null?"•":folder?"DIR":Share.ext(f).toUpperCase(Locale.ROOT);
    TextView badge=label(type,18,0xff21162e);badge.setGravity(Gravity.CENTER);badge.setTypeface(Typeface.DEFAULT_BOLD);badge.setBackground(bg(folder?0xffccbcff:0xff9eead9,px(14)));l.addView(badge,px(85),px(47));
    TextView name=label(names.get(i),26,Color.WHITE);name.setPadding(px(22),0,px(14),0);l.addView(name,new LinearLayout.LayoutParams(0,-1,1));
    l.addView(label(f==null||folder?"›":size(f.length()),22,0xffece4ff));return l;
   }
  });list.requestFocus();list.setSelection(Math.min(pos,rows.size()-1));
 }
 void permission(){
  if(Build.VERSION.SDK_INT>=30){
   try{startActivity(new Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION,Uri.parse("package:"+getPackageName())));return;}catch(Exception ignored){}
   try{startActivity(new Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION));return;}catch(Exception ignored){}
  }
  if(Build.VERSION.SDK_INT<=32)requestPermissions(new String[]{android.Manifest.permission.READ_EXTERNAL_STORAGE},44);
  else say("Управление файлами недоступно в этой прошивке");
 }
 public void onRequestPermissionsResult(int code,String[] p,int[] grants){super.onRequestPermissionsResult(code,p,grants);refresh();}
 void click(int i){
  if(i<0||i>=rows.size())return;
  File f=rows.get(i);
  if(f==null){
   if(names.get(i).startsWith("Разрешить"))permission();
   else if(dir==null)Update.check(this);
   else if(i==0)onBackPressed();else paste();return;
  }
  if(f.isDirectory()){if(dir==null)root=f;dir=f;list.setSelection(0);refresh();return;}
  if(Share.ext(f).equals("apk")){Update.install(this,f);return;}
  if(Share.type(f).startsWith("image/")){actions(i);return;}
  Share.open(this,f);
 }
 void actions(int i){
  if(i<0||i>=rows.size())return;File f=rows.get(i);
  if(f==null||f.isDirectory()){click(i);return;}
  boolean image=Share.type(f).startsWith("image/");
  new AlertDialog.Builder(this).setTitle(f.getName()).setItems(image?new String[]{"Открыть","Копировать","Сделать обоями"}:new String[]{"Открыть","Копировать"},(d,k)->{
   if(k==0){if(image)Share.open(this,f);else click(i);}
   else if(k==1){copy=f;refresh();say("Открой папку назначения и нажми «Вставить копию»");}
   else{setResult(RESULT_OK,new Intent().setData(Share.uri(f)));finish();}
  }).show();
 }
 void paste(){
  if(copying||copy==null||dir==null)return;
  File source=copy,output=new File(dir,copy.getName());
  if(output.exists()){say("Файл с таким именем уже есть");return;}
  copying=true;hint.setText("Копирование…");
  new Thread(()->{
   boolean success=false,created=false;
   try(InputStream in=new FileInputStream(source)){
    created=output.createNewFile();if(!created)throw new IOException();
    try(OutputStream out=new FileOutputStream(output)){byte[] buf=new byte[65536];int n;while((n=in.read(buf))!=-1)out.write(buf,0,n);}success=true;
   }catch(IOException|SecurityException ignored){if(created)output.delete();}
   boolean ok=success;runOnUiThread(()->{copying=false;if(ok)copy=null;if(!isDestroyed()){say(ok?"Копия сохранена":"Не получилось скопировать. Проверь доступ и свободное место");refresh();}});
  }).start();
 }
 public void onBackPressed(){if(dir==null){finish();return;}dir=dir.equals(root)?null:dir.getParentFile();refresh();}
}

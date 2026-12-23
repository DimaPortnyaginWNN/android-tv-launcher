package tv.gugelgpt.home;
import android.app.*;
import android.content.*;
import android.content.pm.*;
import android.net.Uri;
import android.os.Build;
import android.provider.Settings;
import android.widget.Toast;
import java.io.*;
import java.net.*;
import java.security.*;
import java.util.Arrays;
import javax.net.ssl.*;
import org.json.JSONObject;

final class Update {
 static boolean busy,available,probing;
 static long nextProbe;
 static void probe(Home a){
  if(probing||busy||android.os.SystemClock.elapsedRealtime()<nextProbe)return;
  probing=true;
  new Thread(()->{
   JSONObject cloudInfo=manifest(a,true),localInfo=manifest(a,false);
   int newest=Math.max(cloudInfo==null?0:cloudInfo.optInt("code"),localInfo==null?0:localInfo.optInt("code"));
   a.runOnUiThread(()->{
    probing=false;
    nextProbe=android.os.SystemClock.elapsedRealtime()+(newest==0?300000L:21600000L);
    if(newest==0||busy)return;
    try{available=newest>a.getPackageManager().getPackageInfo(a.getPackageName(),0).versionCode;}catch(Exception ignored){}
    if(!a.isDestroyed())a.desk.invalidate();
   });
  },"Release badge").start();
 }
 static void message(Activity a,String msg){Toast.makeText(a,msg,Toast.LENGTH_LONG).show();}
 static void install(Activity a,File f){
  if(!a.getPackageManager().canRequestPackageInstalls()){
   new AlertDialog.Builder(a).setTitle("Разрешение на установку").setMessage("Разреши установку из GugelGPT TV, затем вернись и выбери файл или обновление ещё раз.").setNegativeButton("Назад",null).setPositiveButton("Настройки",(d,w)->{
    try{a.startActivity(new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,Uri.parse("package:"+a.getPackageName())));}
    catch(Exception e){try{a.startActivity(new Intent(Settings.ACTION_SECURITY_SETTINGS));}catch(Exception t){message(a,"Открой настройки безопасности проектора");}}
   }).show();return;
  }
  Share.open(a,f);
 }
 static SSLSocketFactory factory;
 static synchronized HttpsURLConnection connect(Activity a,String path)throws Exception{
  if(factory==null){
  KeyStore keys=KeyStore.getInstance(KeyStore.getDefaultType());keys.load(null,null);
  try(InputStream s=Pairing.read(a,"receiver.cer")){keys.setCertificateEntry("pc",java.security.cert.CertificateFactory.getInstance("X.509").generateCertificate(s));}
  TrustManagerFactory tm=TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm());tm.init(keys);
  SSLContext tls=SSLContext.getInstance("TLS");tls.init(null,tm.getTrustManagers(),null);
  factory=tls.getSocketFactory();}
  HttpsURLConnection c=(HttpsURLConnection)new URL("https://"+Pairing.host(a)+":38643/"+path).openConnection(Proxy.NO_PROXY);
  c.setSSLSocketFactory(factory);c.setInstanceFollowRedirects(false);c.setConnectTimeout(5000);c.setReadTimeout(20000);c.setUseCaches(false);
  try(BufferedReader r=new BufferedReader(new InputStreamReader(Pairing.read(a,"pair.key"),"US-ASCII"))){c.setRequestProperty("Authorization","Bearer "+r.readLine());}
  return c;
 }
 static void load(Activity a,String name,OutputStream out,long limit)throws Exception{
  HttpsURLConnection c=connect(a,name);
  try{
   if(c.getResponseCode()!=200)throw new IOException();
   try(InputStream in=c.getInputStream()){byte[] bytes=new byte[32768];int n;long size=0;while((n=in.read(bytes))!=-1){size+=n;if(size>limit)throw new IOException();out.write(bytes,0,n);}}
  }finally{c.disconnect();}
 }
 static String sha(File f)throws Exception{
  MessageDigest md=MessageDigest.getInstance("SHA-256");try(InputStream in=new FileInputStream(f)){byte[] b=new byte[65536];int n;while((n=in.read(b))!=-1)md.update(b,0,n);}
  StringBuilder s=new StringBuilder();for(byte b:md.digest())s.append(String.format(java.util.Locale.US,"%02x",b&255));return s.toString();
 }
 static final String RELEASE="https://github.com/DimaPortnyaginWNN/android-tv-launcher/releases/latest/download/";
 static void cloud(String file,OutputStream out,long limit)throws Exception{
  URL url=new URL(RELEASE+file);
  for(int redirects=0;redirects<6;redirects++){
   String host=url.getHost();
   if(!"https".equals(url.getProtocol())||!("github.com".equals(host)||host.endsWith(".githubusercontent.com")))throw new SecurityException();
   HttpsURLConnection c=(HttpsURLConnection)url.openConnection();
   c.setConnectTimeout(6500);c.setReadTimeout(20000);c.setUseCaches(false);c.setInstanceFollowRedirects(false);
   try{
    int code=c.getResponseCode();
    if(code==302||code==301||code==303||code==307||code==308){url=new URL(url,c.getHeaderField("Location"));continue;}
    if(code!=200)throw new IOException();
    try(InputStream in=c.getInputStream()){
     byte[] b=new byte[32768];long count=0;int n;
     while((n=in.read(b))!=-1){count+=n;if(count>limit)throw new IOException();out.write(b,0,n);}
    }return;
   }finally{c.disconnect();}
  }
  throw new IOException();
 }
 static JSONObject manifest(Activity a,boolean online){
  try{
   ByteArrayOutputStream buf=new ByteArrayOutputStream();
   if(online)cloud("release.json",buf,4096);
   else{if(Pairing.host(a).isEmpty())return null;load(a,"version",buf,4096);}
   JSONObject o=new JSONObject(buf.toString("UTF-8"));
   if(o.getInt("code")<1||!o.getString("sha256").matches("[a-f0-9]{64}")||!o.getString("name").matches("[A-Za-z0-9_.-]+[.]apk"))return null;
   return o;
  }catch(Exception e){return null;}
 }

 static void check(Activity a){
  if(busy){message(a,"Идёт проверка обновления");return;}
  busy=true;message(a,"Проверяю GitHub и локальный сервер…");
  new Thread(()->{
   try{
    PackageManager pm=a.getPackageManager();PackageInfo local=pm.getPackageInfo(a.getPackageName(),PackageManager.GET_SIGNATURES);
    JSONObject online=manifest(a,true),lan=manifest(a,false);
    boolean useCloud=online!=null&&(lan==null||online.getInt("code")>=lan.getInt("code"));
    JSONObject info=useCloud?online:lan;if(info==null)throw new IOException();
    int version=info.getInt("code");
    a.runOnUiThread(()->{available=version>local.versionCode;if(a instanceof Home&&!a.isDestroyed())((Home)a).desk.invalidate();});
    if(version<=local.versionCode){a.runOnUiThread(()->{busy=false;if(!a.isDestroyed())message(a,"Уже установлена актуальная версия "+local.versionName);});return;}
    a.runOnUiThread(()->{if(!a.isDestroyed())message(a,"Загружаю обновление по Wi-Fi…");});
    File apk=new File(a.getCacheDir(),"update.apk"),temp=new File(a.getCacheDir(),"incoming.apk");
    try(OutputStream out=new FileOutputStream(temp)){if(useCloud)cloud(info.getString("name"),out,64L*1024*1024);else load(a,"apk",out,64L*1024*1024);}
    if(!sha(temp).equals(info.getString("sha256")))throw new SecurityException();
    PackageInfo next=pm.getPackageArchiveInfo(temp.getAbsolutePath(),PackageManager.GET_SIGNATURES);
    if(next==null||!local.packageName.equals(next.packageName)||next.versionCode!=version||next.signatures==null||next.signatures.length==0||!Arrays.equals(local.signatures,next.signatures))throw new SecurityException();
    if(!temp.renameTo(apk))throw new IOException();
    a.runOnUiThread(()->{busy=false;if(!a.isDestroyed()&&!a.isFinishing())new AlertDialog.Builder(a).setTitle("GugelGPT TV   /   "+next.versionName).setMessage("Подпись и файл проверены. Установить обновление?").setNegativeButton("Позже",null).setPositiveButton("Установить",(d,w)->install(a,apk)).show();});
   }catch(Exception e){a.runOnUiThread(()->{busy=false;if(!a.isDestroyed())message(a,e instanceof SecurityException?"Проверка обновления не пройдена. Установка отменена.":"Не удалось получить обновление. Проверь интернет или сервер на ПК.");});}
  },"WiFi-update").start();
 }
}


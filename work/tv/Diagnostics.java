package tv.gugelgpt.home;

import android.app.Activity;
import android.app.ActivityManager;
import android.app.AlertDialog;
import android.content.*;
import android.content.pm.*;
import android.os.*;
import android.view.Gravity;
import android.widget.*;
import java.io.*;
import java.util.*;
import java.net.*;
import java.security.KeyStore;
import java.security.cert.CertificateFactory;
import javax.net.ssl.*;
import org.json.*;

final class Diagnostics {
 
 static final int PORT=38643;
 static boolean busy;
 static long size(String path){
  if(path==null)return 0;
  try{return new File(path).length();}catch(SecurityException ex){return 0;}
 }
 static String compact(String s){
  if(s==null)return "";
  return s.substring(0,Math.min(s.length(),120)).replaceAll("[\\p{Cntrl}\\p{Cf}]"," ");
 }
 static JSONObject collect(Activity a)throws Exception {
  PackageManager pm=a.getPackageManager();
  ActivityManager.MemoryInfo mem=new ActivityManager.MemoryInfo();
  ((ActivityManager)a.getSystemService(Context.ACTIVITY_SERVICE)).getMemoryInfo(mem);
  StatFs disk=new StatFs(a.getFilesDir().getAbsolutePath());
  JSONObject report=new JSONObject().put("schema",1).put("sdk",Build.VERSION.SDK_INT)
   .put("android",Build.VERSION.RELEASE).put("board",compact(Build.BOARD)).put("model",compact(Build.MODEL))
   .put("device",compact(Build.DEVICE)).put("buildType",Build.TYPE).put("securityPatch",Build.VERSION.SECURITY_PATCH)
   .put("launcher",pm.getPackageInfo(a.getPackageName(),0).versionName)
   .put("diskTotal",disk.getTotalBytes()).put("diskAvailable",disk.getAvailableBytes())
   .put("ramTotal",mem.totalMem).put("ramAvailable",mem.availMem).put("lowMemory",mem.lowMemory)
   .put("uptimeSeconds",SystemClock.elapsedRealtime()/1000);
  ResolveInfo home=pm.resolveActivity(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME),PackageManager.MATCH_DEFAULT_ONLY);
  if(home!=null&&home.activityInfo!=null)report.put("home",home.activityInfo.packageName);
  Set<String> visible=new HashSet<>();
  for(String cat:new String[]{Intent.CATEGORY_LAUNCHER,Intent.CATEGORY_LEANBACK_LAUNCHER})
   for(ResolveInfo ri:pm.queryIntentActivities(new Intent(Intent.ACTION_MAIN).addCategory(cat),0))
    if(ri.activityInfo!=null)visible.add(ri.activityInfo.packageName);
  JSONArray list=new JSONArray();
  List<PackageInfo> packages=pm.getInstalledPackages(PackageManager.GET_PERMISSIONS|PackageManager.MATCH_DISABLED_COMPONENTS);
  for(PackageInfo pack:packages){
   ApplicationInfo app=pack.applicationInfo;if(app==null)continue;
   String name=pack.packageName;
   try{name=compact(app.loadLabel(pm).toString());}catch(RuntimeException ignored){}
   long bytes=size(app.sourceDir);
   if(app.splitSourceDirs!=null)for(String path:app.splitSourceDirs)bytes+=size(path);
   boolean boot=pack.requestedPermissions!=null&&Arrays.asList(pack.requestedPermissions).contains("android.permission.RECEIVE_BOOT_COMPLETED");
   list.put(new JSONObject().put("id",pack.packageName).put("name",name).put("version",compact(pack.versionName))
    .put("system",(app.flags&ApplicationInfo.FLAG_SYSTEM)!=0).put("systemUpdate",(app.flags&ApplicationInfo.FLAG_UPDATED_SYSTEM_APP)!=0)
    .put("enabled",app.enabled).put("inMenu",visible.contains(pack.packageName)).put("requestsBoot",boot).put("apkBytes",bytes));
  }
  return report.put("apps",list);
 }
 static String mib(long n){return String.format(Locale.US,"%.1f",n/1073741824.0)+" ГБ";}
 static JSONArray favorites(Home home){
  JSONArray items=new JSONArray();
  for(String id:home.slots){
   Home.App app=home.apps.get(id);
   items.put(new JSONObject(new java.util.HashMap<String,Object>(){{
    put("id",id);put("name",app==null?id:app.title);put("available",app!=null);
   }}));
  }
  return items;
 }
 static void show(Home a){if(Pairing.host(a).isEmpty()){Pairing.prompt(a);return;}
  if(busy){Toast.makeText(a,"Идёт отправка отчёта",Toast.LENGTH_SHORT).show();return;}
  AlertDialog d=new AlertDialog.Builder(a,android.R.style.Theme_Material_Dialog_Alert)
    .setTitle("Диагностика  •  GugelGPT TV")
    .setMessage("Отправить на свой ПК "+Pairing.host(a)+" по Wi-Fi?\n\nВерсия Android, память, объём хранилища и список приложений с их версиями и размером APK, избранное по порядку. Можно отправить только избранное. Без личных файлов и аккаунтов.\n\nОднократная отправка. Настройки не изменятся.")
    .setNeutralButton("Весь отчёт",null).setPositiveButton("Только избранное",null).setNegativeButton("Закрыть",null).create();
  d.show();d.getWindow().setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(0xff262137));
  Button button=d.getButton(AlertDialog.BUTTON_POSITIVE);button.requestFocus();
  Button full=d.getButton(AlertDialog.BUTTON_NEUTRAL);
  android.view.View.OnClickListener action=v->{
   boolean only=v==button;JSONArray pinned=favorites(a);
   if(busy)return;busy=true;button.setEnabled(false);full.setEnabled(false);d.setMessage("Собираю сведения о системе…");
   new Thread(()->{
    String summary="",state;boolean sent=false;
    try{
     JSONObject obj=only?new JSONObject().put("schema",1).put("launcher",a.getPackageManager().getPackageInfo(a.getPackageName(),0).versionName):collect(a);
     obj.put("favorites",pinned);
     summary=only?"В избранном: "+pinned.length()+"\n\n":"Приложений: "+obj.getJSONArray("apps").length()+"\nСвободно на диске: "+mib(obj.getLong("diskAvailable"))+"\nДоступно ОЗУ: "+mib(obj.getLong("ramAvailable"))+"\n\n";
     final String line=summary;
     a.runOnUiThread(()->{if(d.isShowing())d.setMessage(line+"Отправляю на компьютер…");});
     send(a,obj.toString().getBytes("UTF-8"));state="Отчёт получен на компьютере.";sent=true;
    }catch(Exception err){
     state=summary.isEmpty()?"Не получилось собрать отчёт.":"Нет подтверждения от ПК. Проверь Wi-Fi и запусти приём на компьютере.";
     state+="\n"+err.getClass().getSimpleName();
    }
    final String result=summary+state;final boolean ok=sent;
    a.runOnUiThread(()->{busy=false;if(!d.isShowing()||a.isDestroyed())return;d.setMessage(result);
     if(ok){full.setVisibility(android.view.View.GONE);button.setVisibility(android.view.View.GONE);d.getButton(AlertDialog.BUTTON_NEGATIVE).requestFocus();}
     else{full.setEnabled(true);button.setEnabled(true);button.requestFocus();}
    });
   },"TV-Report").start();
  };button.setOnClickListener(action);full.setOnClickListener(action);
 }
 static void send(Activity a,byte[] body)throws Exception {
  KeyStore store=KeyStore.getInstance(KeyStore.getDefaultType());store.load(null,null);
  try(InputStream s=Pairing.read(a,"receiver.cer")){
   store.setCertificateEntry("pc",CertificateFactory.getInstance("X.509").generateCertificate(s));
  }
  TrustManagerFactory tm=TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm());tm.init(store);
  SSLContext tls=SSLContext.getInstance("TLS");tls.init(null,tm.getTrustManagers(),null);
  String token;try(BufferedReader r=new BufferedReader(new InputStreamReader(Pairing.read(a,"pair.key"),"US-ASCII"))){token=r.readLine();}
  HttpsURLConnection con=(HttpsURLConnection)new URL("https://"+Pairing.host(a)+":"+PORT+"/report").openConnection(Proxy.NO_PROXY);
  try{
   con.setSSLSocketFactory(tls.getSocketFactory());con.setInstanceFollowRedirects(false);
   con.setConnectTimeout(7000);con.setReadTimeout(12000);con.setUseCaches(false);
   con.setRequestMethod("POST");con.setDoOutput(true);con.setFixedLengthStreamingMode(body.length);
   con.setRequestProperty("Content-Type","application/json");con.setRequestProperty("Authorization","Bearer "+token);
   try(OutputStream out=con.getOutputStream()){out.write(body);}
   int status=con.getResponseCode();if(status!=201)throw new IOException("HTTP "+status);
  }finally{con.disconnect();}
 }
}

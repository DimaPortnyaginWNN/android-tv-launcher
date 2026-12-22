package tv.gugelgpt.home;
import android.app.*;
import android.content.pm.*;
import java.io.*;

final class Transfer {
 static boolean busy;
 static void receive(Remote r,String film,long size){
  Home a=r.a;
  if(busy||size<1||size>268435456L||!film.matches("[a-f0-9]{32}"))return;
  if(a.getCacheDir().getUsableSpace()<size+32768000){a.msg("Недостаточно места для APK");r.mode="error";return;}
  busy=true;r.mode="receiving";a.msg("Принимаю APK по Wi-Fi…");
  String id=r.session;
  new Thread(()->{
   File tmp=new File(a.getCacheDir(),"wifi-temp.apk");
   try{
    try(FileOutputStream out=new FileOutputStream(tmp)){
     for(long p=0;p<size;){
      if(!id.equals(r.session))throw new IOException();
      long len=Math.min(size-p,1048576);
      Update.load(a,"remote/data?id="+id+"&film="+film+"&start="+p+"&len="+len,out,len);
      p+=len;if(tmp.length()!=p)throw new IOException();
     }
    }
    PackageManager pm=a.getPackageManager();
    PackageInfo info=pm.getPackageArchiveInfo(tmp.getAbsolutePath(),PackageManager.GET_SIGNING_CERTIFICATES);
    if(info==null||info.signingInfo==null||info.applicationInfo==null||a.getPackageName().equals(info.packageName))throw new IOException();
    File full=new File(a.getCacheDir(),"wifi-"+Update.sha(tmp)+".apk");
    if(!tmp.renameTo(full))throw new IOException();
    info.applicationInfo.sourceDir=info.applicationInfo.publicSourceDir=full.getPath();
    String label=info.applicationInfo.loadLabel(pm).toString().replaceAll("[\\p{Cntrl}\\p{Cf}]"," ");
    String title=label.substring(0,Math.min(label.length(),70));
    a.runOnUiThread(()->{
     busy=false;if(!id.equals(r.session)||a.isDestroyed())return;r.mode="received";
     new AlertDialog.Builder(a).setTitle("APK получен").setMessage(title+"\n"+info.packageName+"\nВерсия "+info.versionName+"\n\nУстанавливай только приложения из доверенных источников.").setNegativeButton("Отмена",null).setPositiveButton("Установить",(d,w)->Update.install(a,full)).show();
    });
   }catch(Exception e){
    a.runOnUiThread(()->{busy=false;if(id.equals(r.session)){r.mode="packageError";a.msg("Не удалось принять APK. Выбери один подписанный APK. Лаунчер обновляется через «Обновить».");}});
   }
  },"Receive APK").start();
 }
}

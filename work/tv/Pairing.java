package tv.gugelgpt.home;
import android.app.*;
import android.content.*;
import android.util.Base64;
import java.io.*;
import org.json.JSONObject;

final class Pairing {
 static SharedPreferences p(Context c){return c.getSharedPreferences("receiver",0);}
 static String host(Context c){return p(c).getString("host","");}
 static InputStream read(Context c,String name)throws Exception{
  String raw=p(c).getString(name,null);
  if(raw==null)throw new IOException("Pairing required");
  return new ByteArrayInputStream(Base64.decode(raw,Base64.DEFAULT));
 }
 static String bytes(InputStream stream)throws Exception{
  try(InputStream s=stream;ByteArrayOutputStream buf=new ByteArrayOutputStream()){
   byte[] b=new byte[4096];int n;while((n=s.read(b))!=-1){if(buf.size()+n>1048576)throw new IOException();buf.write(b,0,n);}
   return Base64.encodeToString(buf.toByteArray(),Base64.NO_WRAP);
  }
 }
 static void migrate(Context c){
  if(!host(c).isEmpty())return;
  try{
   String pc=new String(Base64.decode(bytes(c.getAssets().open("local-host")),0),"UTF-8").trim();
   p(c).edit().putString("host",pc).putString("pair.key",bytes(c.getAssets().open("pair.key")))
    .putString("receiver.cer",bytes(c.getAssets().open("receiver.cer"))).putString("avatar",bytes(c.getAssets().open("avatar.png"))).commit();
  }catch(Exception ignored){}
 }
 static void prompt(Home a){
  new AlertDialog.Builder(a).setTitle("Подключить компьютер").setMessage("Выбери файл tv-pair.json, созданный на твоём компьютере. Подключай только свой сервер.")
   .setPositiveButton("Выбрать файл",(d,i)->{try{a.startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT).setType("*/*").addCategory(Intent.CATEGORY_OPENABLE),785);}catch(Exception e){a.msg("Установи системный файловый менеджер");}})
   .setNegativeButton("Назад",null).show();
 }
 static void accept(Home a,Intent data){
  try{
   JSONObject o=new JSONObject(new String(Base64.decode(bytes(a.getContentResolver().openInputStream(data.getData())),0),"UTF-8"));
   String pc=o.getString("host"),cert=o.getString("cert"),token=o.getString("token");
   if(!pc.matches("(10[.]|192[.]168[.]|172[.](1[6-9]|2[0-9]|3[01])[.])[0-9.]+")||!android.util.Patterns.IP_ADDRESS.matcher(pc).matches()||!token.matches("[a-f0-9]{64}"))throw new IOException();
   java.security.cert.CertificateFactory.getInstance("X.509").generateCertificate(new ByteArrayInputStream(Base64.decode(cert,0)));
   new AlertDialog.Builder(a).setTitle("Доверять ПК "+pc+"?").setMessage("После ввода PIN компьютер сможет управлять лаунчером и видеть его главный экран.").setNegativeButton("Отмена",null).setPositiveButton("Подключить",(d,i)->{
    p(a).edit().putString("host",pc).putString("pair.key",Base64.encodeToString(token.getBytes(),Base64.NO_WRAP)).putString("receiver.cer",cert).apply();
    Update.factory=null;a.remote.show();
   }).show();
  }catch(Exception e){a.msg("Проверь файл tv-pair.json");}
 }
}

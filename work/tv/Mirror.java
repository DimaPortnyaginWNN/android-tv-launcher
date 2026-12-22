package tv.gugelgpt.home;
import android.app.*;
import android.view.*;
import android.webkit.*;
import java.io.*;
import javax.net.ssl.HttpsURLConnection;
import org.json.JSONObject;

final class Mirror {
 final Remote remote;
 final String path;
 WebView web;
 Dialog dialog;
 Mirror(Remote r,String key){
  remote=r;path="remote/answer?id="+r.session+"&key="+key;
 }
 boolean current(){return remote.mirror==this;}
 void open(String offer)throws Exception{
  Home a=remote.a;
  ByteArrayOutputStream buf=new ByteArrayOutputStream();
  try(InputStream in=a.getAssets().open("mirror.html")){
   byte[] b=new byte[4096];int n;while((n=in.read(b))!=-1)buf.write(b,0,n);
  }
  dialog=new Dialog(a,android.R.style.Theme_Material_NoActionBar_Fullscreen);
  web=new WebView(a);
  web.setBackgroundColor(0xff090810);
  WebSettings s=web.getSettings();
  s.setAllowFileAccess(false);s.setAllowContentAccess(false);s.setBlockNetworkLoads(true);
  s.setJavaScriptEnabled(true);s.setMediaPlaybackRequiresUserGesture(false);
  web.setWebViewClient(new WebViewClient(){
   boolean started;
   public boolean shouldOverrideUrlLoading(WebView w,WebResourceRequest req){return true;}
   public void onPageFinished(WebView w,String url){
    if(current()&&!started){started=true;w.evaluateJavascript("receive("+JSONObject.quote(offer)+")",null);}
   }
   public boolean onRenderProcessGone(WebView view,RenderProcessGoneDetail detail){failed();return true;}
  });
  web.addJavascriptInterface(this,"TV");
  dialog.setContentView(web);
  dialog.getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
  dialog.setOnCancelListener(d->{if(current())remote.stop("home");});
  dialog.show();dialog.getWindow().getDecorView().setSystemUiVisibility(5894);
  web.loadDataWithBaseURL("https://mirror.invalid/",buf.toString("UTF-8"),"text/html","UTF-8",null);
  remote.ui.postDelayed(()->{if(current()&&remote.mode.equals("connecting"))failed();},25000);
 }
 @JavascriptInterface public void answer(String sdp){
  if(sdp==null||sdp.length()>65536||!sdp.startsWith("v=0")){failed();return;}
  new Thread(()->{
   try{
    HttpsURLConnection c=Update.connect(remote.a,path);
    try{
     byte[] bytes=sdp.getBytes("UTF-8");
     c.setDoOutput(true);c.setRequestMethod("POST");c.setFixedLengthStreamingMode(bytes.length);
     c.setRequestProperty("Content-Type","application/sdp");
     try(OutputStream out=c.getOutputStream()){out.write(bytes);}
     if(c.getResponseCode()!=200)failed();
    }finally{c.disconnect();}
   }catch(Exception e){failed();}
  },"Mirror answer").start();
 }
 @JavascriptInterface public void playing(){remote.ui.post(()->{if(current())remote.mode="mirror";});}
 @JavascriptInterface public void ended(){remote.ui.post(()->{if(current())remote.stop("home");});}
 @JavascriptInterface public void failed(){remote.ui.post(()->{if(current()){remote.stop("mirrorError");remote.a.msg("Связь с экраном прервана. Попробуй ещё раз.");}});}
 void close(){
  if(dialog!=null)dialog.dismiss();
  if(web!=null){if(web.getParent() instanceof ViewGroup)((ViewGroup)web.getParent()).removeView(web);web.destroy();}
 }
}

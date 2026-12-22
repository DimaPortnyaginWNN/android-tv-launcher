package tv.gugelgpt.home;
import android.app.*;
import android.graphics.Color;
import android.media.*;
import android.os.*;
import android.view.*;
import android.widget.*;
import java.io.*;
import java.nio.*;
import javax.net.ssl.HttpsURLConnection;
final class Pixel {
 final Remote r;
 final String path;
 Dialog dialog;
 volatile boolean closed;
 volatile HttpsURLConnection link;
 Pixel(Remote r,String key){this.r=r;path="remote/pixel?id="+r.session+"&key="+key;}
 void open(){
  Home a=r.a;
  dialog=new Dialog(a,android.R.style.Theme_Material_NoActionBar_Fullscreen);
  FrameLayout frame=new FrameLayout(a);frame.setBackgroundColor(Color.BLACK);
  SurfaceView view=new SurfaceView(a);frame.addView(view);
  ProgressBar spinner=new ProgressBar(a);frame.addView(spinner,new FrameLayout.LayoutParams(-2,-2,Gravity.CENTER));
  dialog.setContentView(frame);dialog.getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
  dialog.setOnCancelListener(d->{if(r.pixel==this)r.stop("home");});
  view.getHolder().addCallback(new SurfaceHolder.Callback(){
   public void surfaceCreated(SurfaceHolder h){
    if(closed)return;
    view.post(()->{int w=frame.getWidth(),height=frame.getHeight();if(w>0&&height>0)view.setLayoutParams(new FrameLayout.LayoutParams(Math.min(w,height*16/9),Math.min(height,w*9/16),Gravity.CENTER));});
    new Thread(()->read(h.getSurface(),spinner),"Pixel display").start();
   }
   public void surfaceChanged(SurfaceHolder h,int f,int w,int v){}
   public void surfaceDestroyed(SurfaceHolder h){if(r.pixel==Pixel.this)r.stop("home");}
  });
  dialog.show();dialog.getWindow().getDecorView().setSystemUiVisibility(5894);
 }
 void close(){closed=true;if(dialog!=null)dialog.dismiss();if(link!=null)new Thread(link::disconnect).start();}
 void read(Surface surface,ProgressBar spinner){
  AudioTrack sound=null;MediaCodec decoder=null;
  boolean rendered=false;
  try{
   link=Update.connect(r.a,path);link.setReadTimeout(12000);
   try(DataInputStream in=new DataInputStream(new BufferedInputStream(link.getInputStream(),65536))){
    decoder=MediaCodec.createDecoderByType("video/avc");
    MediaFormat fmt=MediaFormat.createVideoFormat("video/avc",1280,720);
    fmt.setInteger(MediaFormat.KEY_MAX_INPUT_SIZE,2097152);
    decoder.configure(fmt,surface,null,0);decoder.start();
    MediaCodec.BufferInfo info=new MediaCodec.BufferInfo();
    byte[] data=new byte[131072];long start=System.nanoTime();
    while(!closed){
     int type=in.readUnsignedByte(),n=in.readInt();
     if(n<1||n>2097152)throw new IOException();
     if(data.length<n)data=new byte[n];in.readFully(data,0,n);
     if(type==16){
      if(sound==null){
       int ch=AudioFormat.CHANNEL_OUT_STEREO,pcm=AudioFormat.ENCODING_PCM_16BIT;
       sound=new AudioTrack(AudioManager.STREAM_MUSIC,48000,ch,pcm,Math.max(23040,AudioTrack.getMinBufferSize(48000,ch,pcm)),AudioTrack.MODE_STREAM);sound.play();
      }
      sound.write(data,0,n,AudioTrack.WRITE_NON_BLOCKING);
     }else{
      if(type>3)throw new IOException();
      int index=-1;
      for(int tries=0;tries<50&&index<0&&!closed;tries++){
       int out;
       while((out=decoder.dequeueOutputBuffer(info,0))!=MediaCodec.INFO_TRY_AGAIN_LATER){
        if(out>=0){decoder.releaseOutputBuffer(out,true);
         if(!rendered){rendered=true;r.ui.post(()->{if(!closed){spinner.setVisibility(View.GONE);r.mode="pixel";}});}
        }
       }
       index=decoder.dequeueInputBuffer(5000);
      }
      if(index<0)throw new IOException();
      ByteBuffer b=decoder.getInputBuffer(index);b.clear();b.put(data,0,n);
      decoder.queueInputBuffer(index,0,n,(System.nanoTime()-start)/1000,type);
     }
    }
   }
  }catch(Exception ignored){}finally{
   if(sound!=null)sound.release();if(decoder!=null)decoder.release();if(link!=null)link.disconnect();
   final boolean ok=rendered;
   r.ui.post(()->{if(r.pixel==this){r.stop(ok?"home":"mirrorError");if(!ok)r.a.msg("Нет видеопотока с телефона");}});
  }
 }
}

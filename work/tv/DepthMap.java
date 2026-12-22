package tv.gugelgpt.home;
import android.graphics.*;
import java.util.Arrays;

final class DepthMap {
 static final int W=768,H=432,N=W*H;
 final byte[] map;
 final Bitmap matte=Bitmap.createBitmap(W,H,Bitmap.Config.ALPHA_8);
 final Paint erase=new Paint(Paint.FILTER_BITMAP_FLAG);
 int last=-1;
 DepthMap(byte[] bytes){
  map=bytes;erase.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.DST_OUT));
 }
 static DepthMap read(byte[] b){
  int i=b.length-4;
  if(i<N+2||b[i]!='G'||b[i+1]!='D'||b[i+2]!='1'||b[i+3]!='4'||b[i-N-2]!=-1||b[i-N-1]!=-39)return null;
  return new DepthMap(Arrays.copyOfRange(b,i-N,i));
 }
 void apply(Canvas c,int level,float cover,float scale){
  if(last!=level){
   byte[] alpha=new byte[N];
   int edge=255-level*255/100;
   for(int i=0;i<N;i++)alpha[i]=(byte)Math.min(255,Math.max(0,128+((map[i]&255)-edge)*20));
   matte.copyPixelsFromBuffer(java.nio.ByteBuffer.wrap(alpha));last=level;
  }
  float x=768*cover/scale,y=432*cover/scale;
  c.drawBitmap(matte,null,new RectF(768-x,432-y,768+x,432+y),erase);
 }
}

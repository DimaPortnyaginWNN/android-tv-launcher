package tv.gugelgpt.home;

import java.util.Arrays;

// Work on thumbnails; no per-frame readback of the projector surface.
final class ClockColors {
 static final int W=128,H=72;
 private static final float[] LINEAR=new float[256];
 static {
  for(int i=0;i<256;i++){
   double x=i/255.;
   LINEAR[i]=(float)(x<=.04045?x/12.92:Math.pow((x+.055)/1.055,2.4));
  }
 }
 static float light(int c){
  return .2126f*LINEAR[c>>16&255]+.7152f*LINEAR[c>>8&255]+.0722f*LINEAR[c&255];
 }
 static float ratio(float a,float b){return (Math.max(a,b)+.05f)/(Math.min(a,b)+.05f);}
 private final int[] bases=new int[2];
 private final float[] samples=new float[W*H];
 private final int[] result=new int[10];
 ClockColors(int[] raw){
  // Accumulate real image colours in hue sectors. Avoid near-black noise.
  double[][] bins=new double[24][4];int count=0;
  for(int c:raw){
   int r=c>>16&255,g=c>>8&255,b=c&255,hi=Math.max(r,Math.max(g,b)),lo=Math.min(r,Math.min(g,b)),d=hi-lo;
   if(d<14||hi<38)continue;
   count++;
   float hue=hi==r?(g-b)/(float)d:hi==g?2+(b-r)/(float)d:4+(r-g)/(float)d;
   double[] slot=bins[Math.round((6+hue)*4)%24];
   double weight=Math.sqrt(d)*Math.sqrt(hi);
   slot[0]+=weight;slot[1]+=weight*r;slot[2]+=weight*g;slot[3]+=weight*b;
  }
  if(count<raw.length/50){Arrays.fill(bases,0xff888888);return;}
  int first=0,second=-1;
  for(int i=1;i<24;i++)if(bins[i][0]>bins[first][0])first=i;
  for(int i=0;i<24;i++){
   int dist=Math.abs(i-first);
   if(Math.min(dist,24-dist)<2||bins[i][0]<bins[first][0]*.1)continue;
   if(second<0||bins[i][0]>bins[second][0])second=i;
  }
  for(int j=0;j<2;j++){
   double[] bin=bins[j==0||second<0?first:second];
   bases[j]=0xff000000|((int)(bin[1]/bin[0])<<16)|((int)(bin[2]/bin[0])<<8)|(int)(bin[3]/bin[0]);
  }
 }
 static int mix(int c,int target,float amount){
  int value=0xff000000;
  for(int i=0;i<=16;i+=8){
   int a=c>>i&255,b=target>>i&255;value|=Math.round(a+(b-a)*amount)<<i;
  }
  return value;
 }
 private static int tone(int base,float bg,float strength,float minRatio){
  boolean bright=bg<.179f;
  int end=bright?0xffffffff:0xff000000;
  int hi=Math.max(base>>16&255,Math.max(base>>8&255,base&255));
  int vivid=0xff000000;
  for(int i=0;i<=16;i+=8)vivid|=((base>>i&255)*255/hi)<<i;
  int color=mix(vivid,end,strength);
  if(ratio(light(color),bg)>=minRatio&&(light(color)>bg)==bright)return color;
  float lo=0,up=1;
  for(int i=0;i<9;i++){
   float mid=(lo+up)/2;
   if(ratio(light(mix(color,end,mid)),bg)>=minRatio)up=mid;else lo=mid;
  }
  return mix(color,end,up);
 }
 // Keep Pixel digits luminous. Only the shadow follows the local brightness.
 private static int pastel(int base,float amount){
  int hi=Math.max(base>>16&255,Math.max(base>>8&255,base&255));
  int lo=Math.min(base>>16&255,Math.min(base>>8&255,base&255));
  if(hi-lo<12)return mix(0xffcccccc,0xffffffff,amount);
  int full=0xff000000;
  for(int i=0;i<=16;i+=8)full|=(((base>>i&255)-lo)*255/(hi-lo))<<i;
  return mix(full,0xffffffff,amount);
 }
 private float median(int[] pixels,byte[] depth,int limit,float x,float y,float w,float h){
  int n=0;
  for(int j=Math.max(0,(int)(y/12));j<Math.min(H,(y+h)/12);j++)
   for(int i=Math.max(0,(int)(x/12));i<Math.min(W,(x+w)/12);i++){
    if(depth!=null&&(depth[(j*6+3)*768+i*6+3]&255)>limit)continue;
    samples[n++]=light(pixels[j*W+i]);
   }
  if(n==0&&depth!=null)return median(pixels,null,255,x,y,w,h);
  Arrays.sort(samples,0,n);return samples[n/2];
 }
 int[] pick(int[] pixels,byte[] depth,int level,float x,float y,float w,float h,float dateWidth,float bottom){
  int limit=255-level*255/100;
  float bg=median(pixels,depth,limit,x,y,w,Math.max(12,h));
  float date=dateWidth>0?median(pixels,depth,limit,x+(w-dateWidth)/2,bottom-40,dateWidth,32):bg;
  result[0]=tone(bases[0],bg,.77f,4.5f);
  result[1]=tone(bases[0],bg,.35f,3.5f);
  result[2]=tone(bases[1],bg,.27f,3.5f);
  result[3]=tone(bases[1],bg,.61f,3.8f);
  result[4]=tone(bases[0],date,.78f,4.5f);
  int red=bases[0]>>16&255,green=bases[0]>>8&255,blue=bases[0]&255;
  if(blue>red+10&&blue>=green-6){
   result[5]=result[8]=0xfff0f4f9;
   result[6]=0xffd3e3fd;
   result[7]=0xffc2e7ff;
  }else{
   result[5]=pastel(bases[0],.92f);
   result[6]=pastel(bases[0],.70f);
   result[7]=pastel(bases[1],.68f);
   result[8]=pastel(bases[1],.89f);
  }
  result[9]=(Math.round(128+117*Math.min(1,bg*2.6f))<<24)|0x121a37;
  return result;
 }
}

package tv.gugelgpt.home;
import java.util.Locale;
final class Theme {
 static int group(String description,int cat){
  String d=description.toLowerCase(Locale.ROOT);
  if(cat==1||matches(d,"music","музык","spotify","audio","soundcloud","radio","радио","аудио","deezer"))return 2;
  if(cat==2||matches(d,"youtube","кино","kino","netflix","фильм","movie","рутуб","rutube","видео","video","wink","vlc","ivi","okko","kion","smarttube","twitch","iptv","plex","kodi","premier","vimu","player","плеер","start.ru"))return 1;
  return 3;
 }
 static boolean matches(String s,String...parts){for(String part:parts)if(s.contains(part))return true;return false;}
 static int move(int at,int dx,int dy,int count){
  if(count==0)return -1;
  if(at<0)return dy>0?0:-1;
  if(dy<0)return at<5?-1:at-5;
  if(dy>0)return (at/5+1)*5<count?Math.min(count-1,at+5):at;
  return Math.max(0,Math.min(count-1,at+dx));
 }
 static int color(float h,float s,float v){float k=(h%360)/60f,c=v*s,x=c*(1-Math.abs(k%2-1)),m=v-c;float r=0,g=0,b=0;
  switch((int)k){case 0:r=c;g=x;break;case 1:r=x;g=c;break;case 2:g=c;b=x;break;case 3:g=x;b=c;break;case 4:r=x;b=c;break;default:r=c;b=x;}
  return 0xff000000|(Math.round((r+m)*255)<<16)|(Math.round((g+m)*255)<<8)|Math.round((b+m)*255);
 }
 static int[] derive(int[] pixels){
  double[] weights=new double[36];double total=0;
  for(int p:pixels){
   int r=(p>>16)&255,g=(p>>8)&255,b=p&255,hi=Math.max(r,Math.max(g,b)),lo=Math.min(r,Math.min(g,b)),d=hi-lo;
   if(hi<42||d<15)continue;
   float h=hi==r?(g-b)/(float)d:hi==g?2+(b-r)/(float)d:4+(r-g)/(float)d;
   double w=Math.sqrt(d)*(hi/255.0);int i=Math.round((h+6)*6)%36;
   weights[i]+=w;weights[(i+35)%36]+=w*.6;weights[(i+1)%36]+=w*.6;total+=w;
  }
  int best=0;for(int i=1;i<36;i++)if(weights[i]>weights[best])best=i;
  float hue=total<.05*pixels.length?264:best*10;
  return new int[]{color(hue,.32f,1),color(hue,.35f,.275f),color(hue,.085f,1),color(hue,.39f,.145f),color(hue+32,.24f,1),color(hue+32,.55f,.29f)};
 }
}

package tv.gugelgpt.home;
import java.util.Arrays;

class ClockChecks {
 static void check(boolean b){if(!b)throw new AssertionError();}
 public static void main(String[] args){
  int[] pixels=new int[128*72];
  for(int hue=0;hue<360;hue+=5){
   Arrays.fill(pixels,Theme.color(hue,.45f,.85f));
   ClockColors clock=new ClockColors(pixels);
   for(int grey=0;grey<256;grey++){
    int c=0xff000000|grey*0x010101;
    Arrays.fill(pixels,c);
    int[] tones=clock.pick(pixels,null,0,400,80,480,200,300,328);
    for(int i=5;i<=8;i++)check(ClockColors.light(tones[i])>.4f);
    for(int i=0;i<5;i++){
     float contrast=ClockColors.ratio(ClockColors.light(c),ClockColors.light(tones[i]));
     check(contrast>=(i==0||i==4?4.5f:3.5f));
    }
   }
  }
  Arrays.fill(pixels,0xff77559c);
  ClockColors purple=new ClockColors(pixels);
  for(int i=0;i<pixels.length;i++)pixels[i]=i%128<64?0xff141414:0xffeeeeee;
  int[] left=purple.pick(pixels,null,0,90,120,400,160,0,280).clone();
  int[] right=purple.pick(pixels,null,0,920,120,400,160,0,280);
  check(ClockColors.light(left[1])>.5f&&ClockColors.light(right[1])<.18f);
  for(int i=5;i<=8;i++)check(left[i]==right[i]);
  check((left[9]>>>24)<(right[9]>>>24));
  byte[] depth=new byte[768*432];
  for(int i=0;i<depth.length;i++)if(i%768>=384)depth[i]=(byte)255;
  int[] visible=purple.pick(pixels,depth,50,640,120,600,160,0,280);
  check(Arrays.equals(left,visible));
  Arrays.fill(pixels,0xff515b83);
  int[] ice=new ClockColors(pixels).pick(pixels,null,0,400,80,480,200,300,328);
  check(ice[5]==0xfff0f4f9&&ice[6]==0xffd3e3fd&&ice[7]==0xffc2e7ff&&ice[8]==ice[5]);
  Arrays.fill(pixels,0xffdddddd);
  int[] grey=new ClockColors(pixels).pick(pixels,null,0,400,80,480,200,300,328);
  for(int c:Arrays.copyOf(grey,9))check((c&255)==(c>>8&255)&&(c&255)==(c>>16&255));
  System.out.println("OK: 92160 contrast checks, movement, depth mask, neutral image");
 }
}

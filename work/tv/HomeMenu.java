package tv.gugelgpt.home;

final class HomeMenu {
 boolean expanded;
 int lastFavorite;
 int count(int n){return expanded?n+2:Math.max(n,1);}
 int clamp(int index,int n){return Math.max(0,Math.min(index,count(n)-1));}
 int toggle(int row,int col,int n){
  if(row==1)lastFavorite=col;
  expanded=!expanded;
  return clamp(lastFavorite,n);
 }
 static int quickStep(int col,int dx){return (col+dx+4)%4;}
 static int step(int index,int dy){return Math.max(0,Math.min(6,index+dy));}
 static int center(int i){return 167+78*i+20*(i/3);}
 static int hit(float y){
  for(int i=0;i<7;i++)if(y>=center(i)-39&&y<center(i)+39)return i;
  return -1;
 }
 static float shift(float shown){return (1-shown)*169;}
}

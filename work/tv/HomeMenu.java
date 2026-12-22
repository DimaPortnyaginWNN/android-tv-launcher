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
 static float shift(float shown){return (1-shown)*169;}
}

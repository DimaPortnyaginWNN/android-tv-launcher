package tv.gugelgpt.home;
final class Layout {
 static final int[] DEFAULT={0,1,0,0,0,0,0,0,0,0,2};
 static final String[] LABEL={"Часы","Размер","Положение часов","Формат","Дата","Ряды","Плиток в ряду","Выравнивание","Высота ряда","Интервал","Значки"};
 static final String[][] VALUES={
  {"Тонкие","Жирные","Моно","Аналоговые","Скрыть","Pixel Expressive","Pixel в строку"},
  {"Малые","Средние","Крупные"},
  {"Слева","По центру","Справа"},
  {"24 часа","12 часов"},
  {"Показать","Скрыть"},
  {"Один","Два"},
  {"6","5","4","3"},
  {"По центру","Слева","Справа"},
  {"Ниже","Посередине","Выше"},
  {"Обычный","Плотный","Широкий"},
  {"По обоям","Фирменные","Android TV"}
 };
 int[] v=DEFAULT.clone();
 void set(int i,int n){v[i]=Math.max(0,Math.min(VALUES[i].length-1,n));}
 void change(int i,int dx){int len=VALUES[i].length;v[i]=(v[i]+len+dx)%len;}
 int cols(){return 6-v[6];}
 int rows(){return v[5]+1;}
 int capacity(){return cols()*rows();}
 int origin(int first,int selected,int count){
  int w=cols(),last=Math.max(0,((count+w-1)/w-rows())*w);
  if(rows()==1)return Math.max(0,Math.min(Math.max(0,count-w),Math.min(selected,Math.max(first,selected-w+1))));
  int line=selected/w*w;
  return Math.max(0,Math.min(last,Math.min(line,Math.max(first/w*w,line-w))));
 }
 float gap(){return v[9]==0?23:v[9]==1?17:36;}
 float width(){return Math.min(rows()==1?254:187,(1376-gap()*(cols()-1))/cols());}
 float height(){return width()*122/216;}
 float left(){return 80+(1376-(width()+gap())*cols()+gap())*(v[7]==0?.5f:v[7]==1?0:1);}
 float pitch(){return height()+gap();}
 float top(){return 645-v[8]*(rows()==1?50:29)-height()-(rows()-1)*pitch();}
 float title(){return top()-45;}
 float clockCenter(){return (125+title()-32)/2;}
 float clockSize(){float space=title()-159;return Math.min(new float[]{90,146,182}[v[1]],(space-(v[4]==0?46:0))*.91f*new float[]{.63f,.83f,1f}[v[1]]);}
 int firstVisible(int oldFirst,int count){int n=Math.min(count-1,oldFirst);return origin(oldFirst,n,count);}
}



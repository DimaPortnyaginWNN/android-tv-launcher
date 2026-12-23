package tv.gugelgpt.home;
class MenuChecks{
 public static void main(String[] args){
  for(int i=0;i<4;i++){
   if(HomeMenu.quickStep(i,1)!=(i+1)%4||HomeMenu.quickStep(i,-1)!=(i+3)%4)throw new AssertionError("quick");
  }
  for(int i=0;i<7;i++){
   if(HomeMenu.step(i,-1)!=Math.max(0,i-1)||HomeMenu.step(i,1)!=Math.min(6,i+1))throw new AssertionError("drawer");
   for(int y=-39;y<39;y++)if(HomeMenu.hit(HomeMenu.center(i)+y)!=i)throw new AssertionError("touch");
  }
  for(int y:new int[]{0,127,362,381,616,635,714,816})if(HomeMenu.hit(y)!=-1)throw new AssertionError("gap");
  int checks=0;
  Layout l=new Layout();
  for(int rows=0;rows<2;rows++)for(int cols=0;cols<4;cols++)for(int height=0;height<3;height++)for(int gap=0;gap<3;gap++){
   l.set(5,rows);l.set(6,cols);l.set(8,height);l.set(9,gap);
   for(int n=0;n<40;n++)for(int idx=0;idx<Math.max(1,n);idx++){
    HomeMenu m=new HomeMenu();
    if(m.count(n)!=Math.max(1,n))throw new AssertionError();
    if(m.toggle(1,idx,n)!=idx||!m.expanded||m.count(n)!=n+2)throw new AssertionError();
    if(m.toggle(2,5,n)!=idx||m.expanded)throw new AssertionError();
    m.toggle(1,idx,n);
    int f=m.toggle(1,n+1,n),first=l.origin(n,f,m.count(n));
    if(f!=Math.max(0,n-1)||f<first||f>=first+l.capacity())throw new AssertionError();
    float bottom=l.top()+HomeMenu.shift(0)+l.height()+l.pitch()*(l.rows()-1);
    if(bottom>815||l.title()+HomeMenu.shift(0)<300||HomeMenu.shift(1)!=0)throw new AssertionError();
    checks++;
   }
  }
  System.out.println("Menu/focus OK "+checks);
 }
}

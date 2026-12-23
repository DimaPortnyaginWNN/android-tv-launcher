package tv.gugelgpt.home;

public class IdleChecks {
 static void check(boolean ok){if(!ok)throw new AssertionError();}
 public static void main(String[] args){
  IdleTimer t=new IdleTimer();
  check(!t.reset(0));
  check(t.remaining(29999,true)==1);
  check(!t.reset(29999));
  check(t.remaining(30000,true)==29999);
  check(t.remaining(59999,false)==30000);
  check(t.remaining(89999,true)==0);
  check(t.consume(23,false,false,t.reset(90000)));
  check(t.consume(23,false,true,t.reset(90001)));
  check(t.consume(23,true,false,t.reset(90002)));
  check(!t.consume(23,false,false,t.reset(90003)));
  check(!t.consume(23,true,false,t.reset(90004)));
  check(t.remaining(120004,true)==0);
  check(t.consume(82,false,false,t.reset(120005)));
  check(!t.consume(82,false,false,t.reset(120006)));
  System.out.println("Idle checks passed");
 }
}

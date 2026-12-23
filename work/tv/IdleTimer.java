package tv.gugelgpt.home;

final class IdleTimer {
 static final long DELAY=30000;
 private long deadline;
 private boolean asleep;
 private int wakeKey=-1;

 boolean reset(long now){
  boolean woke=asleep;
  asleep=false;
  deadline=now+DELAY;
  return woke;
 }
 long remaining(long now,boolean eligible){
  if(!eligible)reset(now);
  if(now<deadline)return deadline-now;
  asleep=true;
  return 0;
 }
 boolean consume(int key,boolean up,boolean repeat,boolean woke){
  if(woke)wakeKey=key;
  else if(key!=wakeKey)return false;
  else if(!up&&!repeat){wakeKey=-1;return false;}
  if(up)wakeKey=-1;
  return true;
 }
}

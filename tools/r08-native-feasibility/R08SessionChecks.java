public final class R08SessionChecks {
 static int n;static void ok(boolean v){n++;if(!v)throw new AssertionError("R08 lifecycle "+n);}
 public static void main(String[] args){
  R08Session s=new R08Session();long one=s.begin(100);ok(!s.inputAllowed(one,true,true));ok(!s.ready(one,200));ok(s.connected(one,200));ok(s.ready(one,300));ok(!s.inputAllowed(one,true,true));ok(s.arm(one));ok(s.inputAllowed(one,true,true));ok(!s.inputAllowed(one,false,true));ok(!s.inputAllowed(one,true,false));
  s.pauseForQring();ok(!s.inputAllowed(one,true,true));ok(s.fail(one)==-1);boolean rejected=false;try{s.begin(400);}catch(IllegalStateException e){rejected=true;}ok(rejected);s.resume();long two=s.begin(500);ok(!s.connected(one,600));ok(!s.ready(one,600));ok(s.connected(two,600));ok(s.ready(two,700));ok(!s.inputAllowed(two,true,true));s.stop();ok(!s.arm(two));
  R08Session timeout=new R08Session();long t=timeout.begin(0);ok(!timeout.expired(14999));ok(timeout.expired(15000));ok(!timeout.connected(t,15000));
  long[] delays={2000,4000,8000,16000,30000,30000,-1};for(long expected:delays){t=timeout.begin(20000);ok(timeout.fail(t)==expected);ok(!timeout.connected(t,20001));}
  System.out.println("PASS "+n+" offline R08 connection/QRing-handoff checks; no device access");
 }
}

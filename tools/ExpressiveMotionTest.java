package com.example.rokidkeyboardbridge;
public final class ExpressiveMotionTest {
 static int n;static void ok(boolean value,String message){n++;if(!value)throw new AssertionError(message);}
 public static void main(String[] args){
  for(String text:new String[]{"眉間にしわを寄せて耐えて","少しこらえて","身をよじって","もだえて"})ok(ExpressiveReactionMotion.request(text),"explicit action: "+text);
  for(String text:new String[]{"耐える動きとは？","彼女が耐えてと言った","耐えてはいけない","こらえないで","眉間にしわを寄せないで"})ok(!ExpressiveReactionMotion.request(text),"no action: "+text);
  EmbodiedScenePolicy state=new EmbodiedScenePolicy();state.user("座って",1000);state.user("眉間にしわを寄せて耐えて",2000);ok(state.posture()==1,"keep seated");ok(state.motionType(2800)==ExpressiveReactionMotion.STRAIN,"strain dispatched");state.user("やめて",3000);ok(state.motionType(3100)!=ExpressiveReactionMotion.STRAIN,"stop cancels strain");
  float[] mesh=new float[17*17*2];
  for(long age:new long[]{0,1,300,650,1200,2600,4000,4799,4800}){
   StrainFaceMotion.mesh(mesh,16,16,80,100,age);
   for(int row=0;row<=16;row++)for(int col=0;col<=16;col++){int i=(row*17+col)*2;float x=80*col/16f,y=100*row/16f;ok(Float.isFinite(mesh[i])&&Float.isFinite(mesh[i+1]),"finite face mesh");ok(Math.abs(mesh[i]-x)<2&&Math.abs(mesh[i+1]-y)<3,"subtle facial displacement");if(row==0||row==16||col==0||col==16||age==0||age==4800)ok(mesh[i]==x&&mesh[i+1]==y,"head outline and settled face unchanged");}
  }
  double previous=FullBodyHeavyBreathPolicy.phase(0);for(long age=1;age<20000;age++){double phase=FullBodyHeavyBreathPolicy.phase(age),delta=phase-previous;if(delta<0)delta++;ok(delta<.002,"continuous breathing phase");previous=phase;ok(FullBodyHeavyBreathPolicy.from(age)>=0&&FullBodyHeavyBreathPolicy.from(age)<3&&FullBodyHeavyBreathPolicy.to(age)>=0&&FullBodyHeavyBreathPolicy.to(age)<3,"existing frame index");ok(FullBodyHeavyBreathPolicy.blend(age)>=0&&FullBodyHeavyBreathPolicy.blend(age)<=1,"bounded interpolation");}
  System.out.println("PASS "+n+" expressive request, cancellation, pose preservation, brow mesh and breathing continuity checks");
 }
}

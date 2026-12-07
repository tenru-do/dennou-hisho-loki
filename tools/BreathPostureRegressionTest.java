package com.example.rokidkeyboardbridge;
import static com.example.rokidkeyboardbridge.FullBodyPoseCatalog.Kind.*;
public final class BreathPostureRegressionTest {
 static int n;static void ok(boolean v,String s){n++;if(!v)throw new AssertionError(s);}
 public static void main(String[] args){
  for(String s:new String[]{"私は息が切れています。","少し息切れしています。","呼吸が荒いです。","私はあえいでいます。","喘ぎながら息を整えようとしています。","（息を弾ませる）","はぁ…はぁ、少し休ませてください。"})ok(ConversationExpressiveMotion.classify("大丈夫？",s,NEUTRAL)==10,"previously missed breath: "+s);
  for(String s:new String[]{"私は息切れしていないです。","呼吸が荒くないです。","彼女はあえいでいます。","マスターは息切れしています。","『私はあえいでいます。』","私は息切れしていません。"})ok(ConversationExpressiveMotion.classify("そうなんですね",s,NEUTRAL)==0,"no false breath: "+s);
  for(String pose:new String[]{"ロキを寝かせて","座って","立って"}){ConversationExpressiveMotion policy=new ConversationExpressiveMotion();policy.begin();ok(policy.observe(pose,"私は息切れしています。",PANT,false,1000)==10,"posture selection does not suppress breathing");}
  EmbodiedScenePolicy body=new EmbodiedScenePolicy();body.user("ねそべって",1000);body.conversationReaction(10,2000);ok(body.activeReaction(10000)&&body.correctedRest(),"breath outlives short fidget and remains lying");ok(!body.activeReaction(14000),"breath remains finite");
  body.user("別の話をしよう",15000);ok(body.correctedRest(),"topic change does not erase chosen lying pose");body.user("立って",16000);ok(!body.correctedRest()&&body.posture()==0,"explicit standing command still overrides pose");
  float[] mesh=new float[17*25*2];for(long age:new long[]{0,1000,6000,9000,12000}){for(int row=0;row<=24;row++)for(int col=0;col<=16;col++){int i=(row*17+col)*2;mesh[i]=512*col/16f;mesh[i+1]=768*row/24f;}ExpressiveReactionMotion.applyBreath(mesh,16,24,512,768,256,130,80,90,age);float max=0;for(int row=0;row<=24;row++)for(int col=0;col<=16;col++){int i=(row*17+col)*2;float x=512*col/16f,y=768*row/24f;ok(Float.isFinite(mesh[i])&&Float.isFinite(mesh[i+1]),"finite breathing mesh");max=Math.max(max,Math.max(Math.abs(mesh[i]-x),Math.abs(mesh[i+1]-y)));if(y<130||y>500)ok(mesh[i]==x&&mesh[i+1]==y,"head and legs stay fixed");}if(age==0||age==12000)ok(max==0,"exact neutral boundaries");else ok(max>0&&max<5,"visible bounded breathing throughout state");}
  float[] grid=new float[5*7*2],mapped=new float[2];for(int row=0;row<=6;row++)for(int col=0;col<=4;col++){int i=(row*5+col)*2;float x=400*col/4f,y=600*row/6f;grid[i]=x*.8f-y*.1f+13;grid[i+1]=x*.1f+y*.8f-7;}
  for(int x=10;x<400;x+=17)for(int y=10;y<600;y+=29){MeshAttachment.map(grid,4,6,400,600,x,y,mapped,0);ok(Math.abs(mapped[0]-(x*.8f-y*.1f+13))<.001&&Math.abs(mapped[1]-(x*.1f+y*.8f-7))<.001,"glasses follow exact translated/rotated/scaled face anchors");}
  System.out.println("PASS "+n+" missed-breath cues, finite breathing, posture and glasses mesh attachment checks");
 }
}

package com.example.rokidkeyboardbridge;
/** Brief embarrassment/nervous fidget. No body-size change, clothing change or idle trigger. */
final class ExpressiveReactionMotion {
 static final int TYPE=8,STRAIN=9;static final long BREATH_DURATION=12000;
 static boolean isType(int type){return type==TYPE||type==STRAIN||type==ConversationExpressiveMotion.BREATH;}
 static boolean strainRequest(String text){String t=EmbodiedScenePolicy.clean(text);return PoisedMotionPolicy.valid(t)&&!EmbodiedScenePolicy.has(t,"やめて","小説","物語","例文","とは","説明","方法","いけない","しなく","禁止")&&EmbodiedScenePolicy.has(t,"こらえて","堪えて","耐える動き","耐える仕草","耐えて","眉間にしわ","眉間に皺");}static final long DURATION=4800;
 static boolean request(String text){String t=EmbodiedScenePolicy.clean(text);return strainRequest(t)||PoisedMotionPolicy.valid(t)&&!EmbodiedScenePolicy.has(t,"しないで","しない","やめて","ないで","小説","物語","例文")&&EmbodiedScenePolicy.has(t,"もだえて","身をよじって","身もだえして","身もだえて","身もだえる仕草","身悶えして","身悶えて","照れて身をよじって","照れて体をよじって","緊張してもじもじして","もじもじして");}
 static boolean active(long at,long now){return at>=0&&now>=at&&now-at<DURATION;}
 static float envelope(long elapsed){if(elapsed<=0||elapsed>=DURATION)return 0;float t=elapsed/(float)DURATION;float ramp=Math.min(1,elapsed/650f),release=Math.min(1,(DURATION-elapsed)/1400f);return ramp*ramp*(3-2*ramp)*release*release*(3-2*release);}
 static int face(long elapsed){return elapsed<650||elapsed>=3800?0:2;}
 static float headAngle(long elapsed){return 2.8f*(float)Math.sin(elapsed/520.0)*envelope(elapsed);}
 static void applyBreath(float[] points,int cols,int rows,float width,float height,float headX,float headBottom,float headWidth,float headHeight,long elapsed){
  float e=elapsed<=0||elapsed>=BREATH_DURATION?0:Math.min(1,elapsed/800f)*Math.min(1,(BREATH_DURATION-elapsed)/1200f),breath=(float)Math.sin(ConversationBreathPhase(elapsed)*Math.PI*2)*e;
  for(int row=0;row<=rows;row++)for(int col=0;col<=cols;col++){
   float x=width*col/cols,y=height*row/rows,vertical=(y-headBottom)/Math.max(1,headHeight),lateral=Math.max(0,1-Math.abs(x-headX)/Math.max(1,headWidth*1.6f));
   float chest=Math.max(0,1-Math.abs(vertical-.7f)/.65f)*lateral,abdomen=Math.max(0,1-Math.abs(vertical-1.5f)/.6f)*lateral;
   int i=(row*(cols+1)+col)*2;points[i]+=(x-headX)*.012f*breath*chest;points[i+1]-=headHeight*.032f*breath*chest-headHeight*.009f*breath*abdomen;
  }
 }
 private static double ConversationBreathPhase(long elapsed){return FullBodyHeavyBreathPolicy.phase(elapsed);}
 static void apply(float[] points,int cols,int rows,float width,float height,float headX,float headBottom,float headWidth,float headHeight,long elapsed){float e=envelope(elapsed);if(e==0)return;float twist=(float)Math.sin(elapsed/480.0)*e,shoulder=(float)Math.sin(elapsed/330.0)*e;
 for(int row=0;row<=rows;row++)for(int col=0;col<=cols;col++){float x=width*col/cols,y=height*row/rows,tx=(x-headX)/Math.max(1,headWidth*1.25f),ty=(y-(headBottom+headHeight*.55f))/Math.max(1,headHeight*.9f);float torso=Math.max(0,1-Math.abs(tx))*Math.max(0,1-Math.abs(ty));float hand=Math.max(0,1-Math.abs((x-(headX+headWidth*.08f))/Math.max(1,headWidth*.5f)))*Math.max(0,1-Math.abs((y-(headBottom+headHeight*1.35f))/Math.max(1,headHeight*.35f)));int i=(row*(cols+1)+col)*2;points[i]+=headWidth*.044f*twist*torso+headWidth*.014f*shoulder*hand;points[i+1]-=headHeight*.022f*shoulder*torso+headHeight*.011f*twist*hand;}
 }
}

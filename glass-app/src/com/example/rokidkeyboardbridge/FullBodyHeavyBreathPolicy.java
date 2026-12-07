package com.example.rokidkeyboardbridge;
/** Explicit standing panting only; no unsolicited idle or seated posture change. */
final class FullBodyHeavyBreathPolicy {
 static final String[] ASSETS={"loki_heavy_breath_base_v462.png","loki_heavy_breath_inhale_v462.png","loki_heavy_breath_exhale_v462.png"};
 static boolean eligible(FullBodyPoseCatalog.Kind kind,boolean seated){return kind==FullBodyPoseCatalog.Kind.PANT&&!seated;}
 // Integrate the changing rate so the transition to a calmer breath never jumps phase.
 static double phase(long elapsed){double t=Math.max(0,elapsed),cycles=Math.min(t,1800)/1200.0;cycles+=Math.max(0,Math.min(t-1800,6000))/1000.0;double recovery=Math.max(0,Math.min(t-7800,6000));cycles+=recovery/1000.0-recovery*recovery/24000000.0;cycles+=Math.max(0,t-13800)/2000.0;return cycles-Math.floor(cycles);}
 static int from(long elapsed){int step=(int)(phase(elapsed)*4);return step==0?0:step==1?1:step==2?2:1;}
 static int to(long elapsed){int step=(int)(phase(elapsed)*4);return step==0?1:step==1?2:step==2?1:0;}
 static float blend(long elapsed){return FullBodyDramaticMotionPolicy.ease((float)(phase(elapsed)*4%1));}
 static int frame(long elapsed){long t=Math.max(0,elapsed)%1000L;return t<200?0:t<450?1:t<600?0:2;}
}

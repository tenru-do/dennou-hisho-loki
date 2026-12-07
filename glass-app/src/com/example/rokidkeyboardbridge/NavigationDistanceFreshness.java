package com.example.rokidkeyboardbridge;
/** The screen must expire its road distances even when no new packet arrives. */
public final class NavigationDistanceFreshness {
 public static boolean road(String mode){return "walking".equals(mode)||"bicycling".equals(mode);}
 public static boolean stale(long now,long sample,double accuracy){return !NavigationTurnCue.fresh(now,sample,accuracy);}
 public static long delay(long now,long sample){return sample<=0||sample>now?0:Math.max(0,30001-(now-sample));}
 public static String position(long now,long sample){return "位置情報："+(sample<=0?"未取得":now<sample?"時刻不整合":((now-sample)/1000)+"秒前");}
 public static String waiting(long now,long sample){return position(now,sample)+"\n曲がる方向と距離の案内を保留しています。";}
 private NavigationDistanceFreshness(){}
}

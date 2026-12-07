package com.example.rokidgeminisecretary;
/** Compares an explicitly selected event with an obtained route, without searching or blocking late trips. */
final class CalendarArrivalNotice {
 static String text(long start,double seconds,long now){if(start<=0)return "";long delta=start-now;String timing=delta>=0?"予定開始まで"+(long)Math.ceil(delta/60000.0)+"分":"予定開始を"+(long)Math.ceil(-delta/60000.0)+"分経過";if(!Double.isFinite(seconds)||seconds<0)return timing+"／移動時間は未取得";long minutes=(long)Math.ceil(seconds/60);String late=seconds*1000>delta?"・約"+(long)Math.ceil((seconds*1000-delta)/60000.0)+"分遅れる見込み":"";return timing+"／移動見込み"+minutes+"分"+late;}
 static boolean matches(String eventLocation,String destination){return eventLocation!=null&&!eventLocation.isEmpty()&&destination!=null&&(destination.equals(eventLocation)||destination.startsWith(eventLocation+" / "));}
 private CalendarArrivalNotice(){}
}

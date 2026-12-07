package com.example.rokidgeminisecretary;
import org.json.*;
/** An expired scheduled departure suggests review; it never proves a missed train. */
final class NavigationScheduleNotice {
 static boolean reviewAllowed(JSONObject p){
  if(p==null||!p.optBoolean("navigationActive")||p.optBoolean("suppressed")||p.optBoolean("navigationComplete"))return false;
  JSONObject j=p.optJSONObject("journey");
  return p.optString("phase").matches("FIRST_MILE|BOARDING")&&(j==null||!j.optBoolean("rideConfirmed"));
 }
 static String text(JSONObject p,long now){
  if(!reviewAllowed(p)||p.optBoolean("routeRefreshing")||p.optBoolean("guidancePaused"))return "";
  JSONObject j=p.optJSONObject("journey");JSONArray stops=j==null?null:j.optJSONArray("transitStops");
  JSONObject first=stops==null?null:stops.optJSONObject(0);
  if(first==null)return "";
  long departure=NavigationCommutePolicy.instant(TransitJourney.normalizedTime(first.optString("departureTime")));
  if(departure<=0||now-departure<60000)return "";
  return "予定の出発時刻を過ぎました。未乗車なら「次の便を確認」で候補を選び直せます。";
 }
 private NavigationScheduleNotice(){}
}

package com.example.rokidgeminisecretary;
import org.json.*;
import java.time.Instant;
public final class NavigationUsabilityChecks {
 static int n;static void ok(boolean v,String why){n++;if(!v)throw new AssertionError(why);}
 static JSONObject route(String line,String from,String to,String date,boolean average)throws Exception{
  JSONObject stop=new JSONObject().put("departureStop",new JSONObject().put("name",from)).put("arrivalStop",new JSONObject().put("name",to)).put("departureTime",date);
  JSONObject step=new JSONObject().put("travelMode","TRANSIT").put("transitDetails",new JSONObject().put("transitLine",new JSONObject().put("name",line)).put("stopDetails",stop));
  return new JSONObject().put("lokiProvider",average?"navitime":"google").put("lokiTimetableBased",!average).put("legs",new JSONArray().put(new JSONObject().put("steps",new JSONArray().put(step))));
 }
 public static int run()throws Exception{
  n=0;long friday=Instant.parse("2026-11-27T01:00:00Z").toEpochMilli();
  for(String stop:new String[]{"高円寺駅","阿佐ケ谷","阿佐ヶ谷駅","西荻窪駅"}){
   JSONObject saturday=route("中央線快速","新宿",stop,"2026-11-28T10:00:00+09:00",false);
   ok(!NavigationTransitValidity.conflict(saturday,friday).isEmpty(),"scheduled weekend conflict "+stop);
   ok(!NavigationTransitValidity.conflict(route("中央線快速",stop,"東京","2026-11-29T01:00:00Z",false),friday).isEmpty(),"boarding station also checked");
   ok(NavigationTransitValidity.conflict(route("中央・総武線各駅停車","新宿",stop,"2026-11-28T01:00:00Z",true),friday).isEmpty(),"local stays valid");
   ok(NavigationTransitValidity.conflict(route("中央線快速","新宿",stop,"2026-11-27T01:00:00Z",false),friday).isEmpty(),"timetable weekday rapid remains available");
   ok(!NavigationTransitValidity.conflict(route("中央線快速","新宿",stop,"2026-11-27T01:00:00Z",true),friday).isEmpty(),"average must not claim stopping day");
  }
  ok(!NavigationTransitValidity.conflict(route("中央線快速","新宿","高円寺","2026-11-27T16:00:00Z",false),friday).isEmpty(),"Tokyo Saturday despite UTC Friday");
  ok(NavigationTransitValidity.conflict(route("中央線快速","新宿","荻窪","2026-11-28T01:00:00Z",true),friday).isEmpty(),"other rapid stops unaffected");
  JSONObject bad=route("中央線快速","新宿","高円寺","2026-11-28T01:00:00Z",true),good=route("中央・総武線各駅停車","中野","高円寺","2026-11-28T01:00:00Z",true);
  String original=bad.toString();JSONArray filtered=NavigationTransitValidity.filter(new JSONArray().put(bad).put(good),friday);
  ok(filtered.length()==1&&filtered.getJSONObject(0)==good,"whole invalid candidate removed, local retained");ok(bad.toString().equals(original),"no fictional rapid-to-local rewrite");
  boolean rejected=false;try{NavigationTransitValidity.filter(new JSONArray().put(bad),friday);}catch(Exception e){rejected=e.getMessage().contains("各駅停車");}ok(rejected,"all invalid yields actionable error");
  JSONObject row=new JSONObject().put("travelMode","TRANSIT").put("lineName","合成線").put("arrivalStop","合成降車駅");JSONObject journey=new JSONObject().put("currentLeg",row);
  String heading=NavigationTransitHeading.text(journey,"TRANSIT_LEG");ok(!heading.contains("未確認")&&heading.contains("降車予定：合成降車駅"),"missing headsign does not obscure alighting");
  row.put("transitDetails",new JSONObject().put("headsign","合成終点行き"));heading=NavigationTransitHeading.text(journey,"BOARDING");ok(heading.contains("列車・バスの行き先：合成終点行き"),"known headsign unambiguous");
  ok(NavigationTransitHeading.text(journey,"LAST_MILE").isEmpty(),"no previous train heading after alighting");
  return n;
 }
}

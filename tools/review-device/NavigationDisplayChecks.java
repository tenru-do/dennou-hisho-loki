package com.example.rokidkeyboardbridge;
import org.json.*;
public final class NavigationDisplayChecks {
 static int n;static void ok(boolean v,String why){n++;if(!v)throw new AssertionError(why);}
 public static int run()throws Exception{
  n=0;
  for(String suffix:new String[]{" 東京都杉並区高円寺南1-2-3","、東京都杉並区高円寺南1-2-3","（東京都杉並区高円寺南1-2-3）"," 〒166-0003 東京都杉並区","\n東京都杉並区高円寺南1-2-3","\r\n東京都杉並区\r\n高円寺南1-2-3"," 杉並区高円寺南1-2-3"})ok(NavigationCompactDisplay.destination("合成カフェ"+suffix).equals("合成カフェ"),"destination removes address "+suffix);
  ok(NavigationCompactDisplay.destination("高円寺駅 南口").equals("高円寺駅 南口"),"entrance name retained");
  ok(NavigationCompactDisplay.destination("東京都杉並区高円寺南1-2-3").equals("目的地点"),"address-only target avoids full address");
  ok(NavigationCompactDisplay.bicycle("右折","240 m",4,true).contains("240 m先・約1分"),"cycling distance and measured speed estimate");
  ok(!NavigationCompactDisplay.bicycle("右折","240 m",4,false).contains("分"),"no time estimate from stale speed");
  ok(NavigationCompactDisplay.bicycle("左折","",4,true).contains("距離確認中"),"missing distance explicit");
  ok(NavigationCompactDisplay.bicycle("左折","0 m",0,true).contains("0 m先"),"zero distance retained");
  JSONArray geometry=new JSONArray("[[35,139],[35.001,139.001]]");
  for(String mode:new String[]{"WALK","BICYCLE"}){
   JSONObject leg=new JSONObject().put("travelMode",mode).put("instruction","古い区間の直進").put("route",geometry);
   JSONObject journey=new JSONObject().put("version",1).put("id","synthetic").put("positionConfirmed",true).put("wholeRoute",geometry).put("currentLeg",leg);
   JSONObject packet=new JSONObject().put("roadMetricsJourneyId","synthetic").put("journey",journey).put("instruction","右折").put("nextDistance","240 m").put("afterNextInstruction","左折").put("afterNextDistance","80 m").put("totalRemainingDuration","12分");
   JSONObject out=JourneyHud.apply(packet,false);
   ok(out.getString("nextDistance").equals("240 m"),"HUD must preserve distance "+mode);
   ok(out.getString("instruction").equals("右折"),"same-route phone maneuver preserved "+mode);
   ok(out.getString("afterNextDistance").equals("80 m")&&out.getString("totalRemainingDuration").equals("12分"),"remaining metrics preserved "+mode);
   packet.put("roadMetricsJourneyId","different-route");out=JourneyHud.apply(packet,false);ok(out.getString("nextDistance").isEmpty(),"unrelated notification metrics must not mix into road journey");
   packet.put("roadMetricsJourneyId","synthetic");
   leg.put("travelMode","TRANSIT");out=JourneyHud.apply(packet,false);ok(out.getString("nextDistance").isEmpty(),"road distance still removed on train");
  }
  return n;
 }
}

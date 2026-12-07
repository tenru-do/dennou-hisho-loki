package com.example.rokidgeminisecretary;

import org.json.*;
import java.time.*;

/** Reject known stopping-pattern conflicts; never relabel a rapid as a local train. */
final class NavigationTransitValidity {
    static String conflict(JSONObject route,long now) {
        JSONArray legs=route.optJSONArray("legs");
        if(legs==null)return "";
        for(int i=0;i<legs.length();i++){
            JSONObject leg=legs.optJSONObject(i);JSONArray steps=leg==null?null:leg.optJSONArray("steps");
            if(steps==null)continue;
            for(int j=0;j<steps.length();j++){
                JSONObject step=steps.optJSONObject(j);JSONObject d=step==null?null:step.optJSONObject("transitDetails");
                if(d==null)continue;
                JSONObject line=d.optJSONObject("transitLine"),stops=d.optJSONObject("stopDetails");
                if(line==null||stops==null)continue;
                String name=line.optString("name")+" "+line.optString("nameShort");
                boolean rapid=name.contains("中央")&&name.contains("快速")||name.toLowerCase(java.util.Locale.ROOT).matches(".*ch[uū]?[oō].*rapid.*");
                if(!rapid)continue;
                String station="";
                for(String key:new String[]{"departureStop","arrivalStop"}){
                    JSONObject stop=stops.optJSONObject(key);String s=stop==null?"":stop.optString("name").replaceAll("[\\s　]", "").replace("駅", "");
                    if(s.equals("高円寺")||s.equals("阿佐ケ谷")||s.equals("阿佐ヶ谷")||s.equals("西荻窪"))station=s;
                }
                if(station.isEmpty())continue;
                Instant departure=Instant.ofEpochMilli(now);
                try{String time=TransitJourney.normalizedTime(stops.optString("departureTime"));if(!time.isEmpty())departure=Instant.parse(time);}catch(Exception ignored){}
                DayOfWeek day=departure.atZone(ZoneId.of("Asia/Tokyo")).getDayOfWeek();
                if(day==DayOfWeek.SATURDAY||day==DayOfWeek.SUNDAY)
                    return station+"は土休日の中央線快速が通過するため、この候補を使えません。各駅停車を含む経路を選び直してください。";
                if("navitime".equals(route.optString("lokiProvider"))&&!route.optBoolean("lokiTimetableBased"))
                    return station+"への快速の停車を平均時間の経路では確認できません。各駅停車を含む経路を選び直してください。";
            }
        }
        return "";
    }
    static JSONArray filter(JSONArray routes,long now)throws Exception{
        JSONArray safe=new JSONArray();String reason="";
        for(int i=0;i<routes.length();i++){JSONObject route=routes.getJSONObject(i);String error=conflict(route,now);if(error.isEmpty())safe.put(route);else reason=error;}
        if(safe.length()==0&&!reason.isEmpty())throw new Exception(reason);
        return safe;
    }
    static void require(JSONObject route,long now)throws Exception {String error=conflict(route,now);if(!error.isEmpty())throw new Exception(error);}
    private NavigationTransitValidity(){}
}

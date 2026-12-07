package com.example.rokidkeyboardbridge;
import android.content.*;import org.json.*;
public final class KeepWorkflowChecks {
 public static int run(Context base)throws Exception{int n=0;Context c=new ContextWrapper(base){public SharedPreferences getSharedPreferences(String name,int mode){return base.getSharedPreferences("workflow-"+name,mode);}};
  for(int i=0;i<25;i++){KeepCaptureState.record(c,"RUNNING","",100+i,i,0,100000);KeepCaptureState.record(c,"STOPPED","USER_STOP",100+i,i,0,100000);}JSONArray rows=new JSONArray(c.getSharedPreferences("keep_capture_state",0).getString("history","[]"));if(rows.length()!=20)throw new AssertionError("stop history cap");n++;KeepCaptureState.record(c,"STOPPED","USER_STOP",124,24,0,100000);if(new JSONArray(c.getSharedPreferences("keep_capture_state",0).getString("history","[]")).length()!=20)throw new AssertionError("same stopped state duplicates");n++;
  JSONObject safe=KeepCapturePolicy.safe(new JSONObject().put("history",rows));if(safe.getJSONArray("history").length()!=20)throw new AssertionError("bridge must preserve bounded history");n++;
  JSONObject leg=new JSONObject().put("instruction","合成南口改札を出る").put("travelMode","WALK"),j=new JSONObject().put("positionConfirmed",true).put("currentLeg",leg);if(!NavigationJourneyCues.action(j,"","walking").startsWith("出口・改札："))throw new AssertionError("exit information priority");n++;return n;
 }
}

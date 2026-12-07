package com.example.rokidkeyboardbridge;
import org.json.JSONObject;
/** Technical KEEP capture state only; no image, location, or conversation content. */
final class KeepCapturePolicy {
 static JSONObject safe(JSONObject in)throws Exception {
  String phase=in.optString("phase"),reason=in.optString("reason");
  if(!phase.matches("STARTING|RUNNING|WAITING|STOPPED|FAILED|INTERRUPTED"))phase="UNKNOWN";
  if(!reason.matches("LOW_SPACE|SAVE_ERROR|CAPTURE_ERROR|USER_STOP|INTERRUPTED|CAMERA_BUSY|RESOURCE_LOAD|"))reason="";
  JSONObject result=new JSONObject().put("phase",phase).put("reason",reason).put("at",Math.max(0,in.optLong("at"))).put("startedAt",Math.max(0,in.optLong("startedAt"))).put("saved",Math.max(0,in.optInt("saved"))).put("lastSavedAt",Math.max(0,in.optLong("lastSavedAt"))).put("availableBytes",Math.max(0,in.optLong("availableBytes")));
  org.json.JSONArray raw=in.optJSONArray("history"),history=new org.json.JSONArray();if(raw!=null)for(int i=Math.max(0,raw.length()-20);i<raw.length();i++){JSONObject h=raw.optJSONObject(i);if(h==null||!h.optString("phase").matches("WAITING|STOPPED|FAILED|INTERRUPTED")||!h.optString("reason").matches("LOW_SPACE|SAVE_ERROR|CAPTURE_ERROR|USER_STOP|INTERRUPTED|CAMERA_BUSY|RESOURCE_LOAD|"))continue;history.put(new JSONObject().put("phase",h.optString("phase")).put("reason",h.optString("reason")).put("at",Math.max(0,h.optLong("at"))).put("saved",Math.max(0,h.optInt("saved"))));}if(history.length()>0)result.put("history",history);
  return result;
 }
 static String menuCounts(JSONObject state,boolean recording) {
  String phase=state.optString("phase","UNKNOWN");
  String session=recording?"この回":"前回";
  int saved=state.optInt("saved",-1);
  int retained=state.optInt("retainedPhotos",-1);
  String capture=phase.equals("UNKNOWN")||saved<0?"未確認":saved+"枚（保存成功）";
  String current=retained<0?"確認できません":retained+"枚";
  return session+"の撮影累計 "+capture+"\nグラスの保存写真（確認時点） "+current;
 }
 private KeepCapturePolicy(){}
}

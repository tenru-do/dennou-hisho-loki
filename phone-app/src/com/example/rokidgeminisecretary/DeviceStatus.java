package com.example.rokidgeminisecretary;
import android.content.Context;
import android.net.*;
import org.json.*;
import java.util.Locale;

/** Allowlisted technical diagnostics only. No prompts, filenames, SSIDs, addresses or identifiers. */
final class DeviceStatus {
 static String size(long bytes){return bytes<0?"未確認":String.format(Locale.JAPAN,"%.2f GiB",bytes/1073741824d);}
 static synchronized String capacityDelta(Context c,JSONObject capture,boolean connected){
  long at=capture.optLong("storageAt",-1),free=capture.optLong("freeBytes",-1);android.content.SharedPreferences p=c.getSharedPreferences("device_storage_comparison",0);
  if(!connected||at<1||free<0)return "前回との増減：未確認";
  if(at!=p.getLong("at",-1)){boolean comparable=p.contains("free")&&at>p.getLong("at",-1);long delta=free-p.getLong("free",free);p.edit().putLong("at",at).putLong("free",free).putLong("delta",delta).putBoolean("comparable",comparable).commit();}
  return p.getBoolean("comparable",false)?"前回の容量確認からの空き増減："+String.format(Locale.JAPAN,"%+.2f MiB",p.getLong("delta",0)/1048576d):"前回との増減：初回のため未確認";
 }
 static JSONObject snapshot(Context c)throws Exception{
  JSONObject workspace=ConversationWorkspace.snapshot(c),envelope=workspace.optJSONObject("capture"),capture=envelope==null?null:envelope.optJSONObject("keep");
  if(capture==null)capture=new JSONObject();
  JSONObject deletion=PhotoDeletionSync.pending(c),installation=workspace.optJSONObject("installation");
  JSONObject trace=workspace.optJSONObject("trace");
  boolean connected=workspace.optBoolean("connected"),wifi=false,online=false,networkKnown=false;
  try{ConnectivityManager manager=(ConnectivityManager)c.getSystemService(Context.CONNECTIVITY_SERVICE);NetworkCapabilities caps=manager.getNetworkCapabilities(manager.getActiveNetwork());networkKnown=true;if(caps!=null){wifi=caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI);online=caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED);}}catch(SecurityException ignored){}
  long total=capture.optLong("totalBytes",-1),free=capture.optLong("freeBytes",-1),photos=capture.optLong("photoBytes",-1),recordings=capture.optLong("recordingBytes",-1);
  String storage="グラス容量：未確認";
  if(total>=0&&free>=0&&photos>=0&&recordings>=0)storage=(connected?"":"前回受信した容量（現在は未確認）\n")+"KEEP写真："+size(photos)+"\n既存の会議録音："+size(recordings)+"\nその他（OS・アプリ含む）："+size(Math.max(0,total-free-photos-recordings))+"\n空き："+size(free)+" / 全体："+size(total);
  storage+="\n"+capacityDelta(c,capture,connected);
  int pending=deletion.optInt("pending");long confirmed=deletion.optLong("confirmed");
  String deletionText=pending>0?"スマホ側の削除処理済み／グラス原本の削除待ち："+pending+"枚":confirmed>0?"両端末の削除確認済み："+confirmed+"枚（確認記録のある分）":"グラス原本の削除待ち：0枚（過去の完了枚数は未確認）";
  String ai=trace==null?"未確認":trace.optString("phase").equals("RETURNED")?"前回の応答を受信済み（現在の到達性は未検査）":trace.optString("phase").equals("FAILED")?"前回の処理が失敗":trace.optString("phase").equals("RUNNING")?"処理中の記録あり":"未確認";
  String phoneVersion=c.getPackageManager().getPackageInfo(c.getPackageName(),0).versionName;
  String glassVersion=installation==null?"未確認":Long.toString(installation.optLong("version"));
  String connections="スマホ ↔ グラス："+(connected?"通信あり":"通信未確認")+"\nスマホのWi-Fi："+(networkKnown?(wifi?"接続あり":"未接続／別回線"):"未確認")+"\nスマホのインターネット："+(networkKnown?(online?"OSによる到達確認あり":"到達未確認"):"未確認")+"\nグラスのWi-Fi："+(connected&&capture.has("wifiConnected")?(capture.optBoolean("wifiConnected")?"接続あり":"未接続"):"未確認")+"\nグラスのインターネット："+(connected&&capture.has("internetValidated")?(capture.optBoolean("internetValidated")?"OSによる到達確認あり":"到達未確認"):"未確認")+"\nAI接続："+ai;
  String summary="グラス v"+glassVersion+" / スマホ "+phoneVersion+"\n\n"+connections+"\n\n"+KeepCapturePolicy.overview(capture,connected,System.currentTimeMillis())+"\n\n"+deletionText+"\n\n"+storage;
  // Construct export independently: no forwarding arbitrary workspace strings.
  JSONObject diagnostic=new JSONObject().put("schema",1).put("phoneVersion",phoneVersion).put("glassVersion",glassVersion).put("glassConnected",connected).put("phoneWifi",wifi).put("phoneInternetValidated",online).put("capture",KeepCapturePolicy.safe(capture)).put("deletionPending",pending).put("deletionConfirmed",confirmed);
  if(trace!=null){String phase=trace.optString("phase");diagnostic.put("lastAIPhase",phase.matches("RUNNING|RETURNED|FAILED")?phase:"UNKNOWN");}
  return new JSONObject().put("summary",summary).put("diagnostic",diagnostic.toString(2));
 }
 private DeviceStatus(){}
}

package com.example.rokidgeminisecretary;
import android.content.*;import android.util.Base64;import org.json.*;import java.io.*;import java.nio.file.*;import java.util.*;
/** Runs only under the separate, permission-free diagnostic app UID. */
public final class AdoptedEnhancementChecks {
 static int n;static void ok(boolean v,String why){n++;if(!v)throw new AssertionError(why);}
 public static int run(Context c)throws Exception{
  n=0;byte[] jpeg=new byte[300000];for(int i=0;i<jpeg.length;i++)jpeg[i]=(byte)(i%251);jpeg[0]=(byte)255;jpeg[1]=(byte)216;
  String id="1795730000000-00000000-0000-0000-0000-000000000001",sha=RecorderPhotoStore.hash(jpeg);
  JSONObject check=new JSONObject().put("id",id).put("sha",sha).put("total",jpeg.length);
  for(int offset:new int[]{0,0}){
   JSONObject piece=new JSONObject(check.toString()).put("offset",offset).put("data",Base64.encodeToString(Arrays.copyOfRange(jpeg,offset,offset+131072),Base64.NO_WRAP));
   ok(!RecorderPhotoStore.accept(c,piece).optBoolean("complete"),"first and repeated chunk cannot claim full save");
  }
  JSONObject inventory=VerifiedStorage.checkPhoto(c,check);ok(inventory.getJSONArray("offsets").length()==1&&inventory.getJSONArray("offsets").getInt(0)==0,"restart sees one verified chunk, no duplicate");
  for(int offset=131072;offset<jpeg.length;offset+=131072){JSONObject piece=new JSONObject(check.toString()).put("offset",offset).put("data",Base64.encodeToString(Arrays.copyOfRange(jpeg,offset,Math.min(jpeg.length,offset+131072)),Base64.NO_WRAP));JSONObject receipt=RecorderPhotoStore.accept(c,piece);if(offset+131072>=jpeg.length)ok(receipt.optBoolean("stored")&&receipt.optBoolean("complete"),"final chunk produces verified receipt");}
  File photo=new File(RecorderPhotoStore.root(c),id+".gcm");ok(Arrays.equals(jpeg,RecorderPhotoStore.read(photo)),"resumed original bytes identical");
  ok(VerifiedStorage.checkPhoto(c,check).optBoolean("complete"),"saved duplicate is acknowledged before transfer");
  RecorderPhotoStore.deleteEverywhere(c,photo);ok(!photo.exists()&&PhotoDeletionSync.pending(c).getInt("pending")==1,"phone deletion queues glass original");
  JSONArray ids=new JSONArray().put(id).put(id);PhotoDeletionSync.acknowledge(c,ids);PhotoDeletionSync.acknowledge(c,ids);
  JSONObject deletion=PhotoDeletionSync.pending(c);ok(deletion.getInt("pending")==0&&deletion.getLong("confirmed")==1,"duplicate ACK never double-counts or leaves pending");
  ok(VerifiedStorage.checkPhoto(c,check).optBoolean("deleted"),"retry does not resurrect explicitly deleted photo");
  JSONObject dirty=new JSONObject().put("phase","WAITING").put("reason","CAMERA_BUSY").put("saved",4).put("lastSavedAt",1000).put("photoBytes",900L).put("recordingBytes",100L).put("totalBytes",10000L).put("freeBytes",5000L).put("wifiConnected",true).put("internetValidated",true).put("prompt","PRIVATE_PROMPT_SENTINEL").put("location","PRIVATE_LOCATION_SENTINEL");
  JSONObject safe=KeepCapturePolicy.safe(dirty);ok(safe.getString("phase").equals("WAITING")&&!safe.toString().contains("PRIVATE_"),"capture allowlist keeps wait reason and rejects private content");
  ConversationWorkspace.accept(c,new JSONObject().put("at",System.currentTimeMillis()).put("capture",new JSONObject().put("keep",dirty)));
  JSONObject status=DeviceStatus.snapshot(c);ok(status.getString("summary").contains("カメラ待ち")&&status.getString("summary").contains("その他（OS・アプリ含む）"),"state UI shows camera wait and capacity categories");
  ok(!status.getString("diagnostic").contains("PRIVATE_"),"diagnostic excludes photo, prompt and location content");
  JSONObject event=CalendarNavigation.row(1,1000,2000,false,"合成予定","合成目的地").put("timeState","past_end");ok(CalendarNavigation.label(event).contains("終了済み")&&CalendarNavigation.label(event).contains("現在出発"),"past destination remains selectable with clear timing");
  MainActivity[] owner=new MainActivity[1];Throwable[] failure=new Throwable[1];java.util.concurrent.CountDownLatch ready=new java.util.concurrent.CountDownLatch(1);new android.os.Handler(android.os.Looper.getMainLooper()).post(()->{try{owner[0]=new MainActivity();java.lang.reflect.Method attach=ContextWrapper.class.getDeclaredMethod("attachBaseContext",Context.class);attach.setAccessible(true);attach.invoke(owner[0],c);}catch(Throwable error){failure[0]=error;}finally{ready.countDown();}});ok(ready.await(10,java.util.concurrent.TimeUnit.SECONDS)&&failure[0]==null,"synthetic native owner attached");
  class Reply extends java.net.Socket{final ByteArrayOutputStream bytes=new ByteArrayOutputStream();public OutputStream getOutputStream(){return bytes;}String text()throws Exception{return bytes.toString("UTF-8");}}
  Reply asset=new Reply();ok(LokiWebConsole.handle(owner[0],asset,"GET /web/device-status.js HTTP/1.1","","","","fixture")&&asset.text().startsWith("HTTP/1.1 200")&&asset.text().contains("deviceStatusPanel"),"new JS is served by production static whitelist");
  Reply denied=new Reply();LokiWebConsole.handle(owner[0],denied,"GET /web/api/device-status HTTP/1.1","","","","fixture");ok(denied.text().startsWith("HTTP/1.1 401"),"diagnostic endpoint rejects missing session");
  String token="e".repeat(64);c.getSharedPreferences("loki_web_console",0).edit().putString("sessions",new JSONArray().put(new JSONObject().put("hash",RecorderPhotoStore.hash(token.getBytes("UTF-8"))).put("expires",System.currentTimeMillis()+600000).put("scope","read")).toString()).commit();
  Reply allowed=new Reply();LokiWebConsole.handle(owner[0],allowed,"GET /web/api/device-status HTTP/1.1","",token,"","fixture");ok(allowed.text().startsWith("HTTP/1.1 200")&&allowed.text().contains("diagnostic")&&!allowed.text().contains("PRIVATE_"),"authenticated production endpoint returns allowlisted diagnostic");
  JSONObject storage=new JSONObject().put("storageAt",1000L).put("freeBytes",5000L);DeviceStatus.capacityDelta(c,storage,true);storage.put("storageAt",2000L).put("freeBytes",7000L);String delta=DeviceStatus.capacityDelta(c,storage,true);ok(delta.contains("空き増減")&&c.getSharedPreferences("device_storage_comparison",0).getLong("delta",-1)==2000,"capacity delta tracks distinct samples");ok(DeviceStatus.capacityDelta(c,storage,true).equals(delta),"repeat view does not overwrite delta with zero");
  return n;
 }
}

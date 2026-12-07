package com.example.rokidgeminisecretary;
import android.content.*;import android.util.AtomicFile;import org.json.*;import java.io.*;import java.nio.charset.StandardCharsets;import java.util.UUID;
/** Explicit, bounded local feedback. Contains no places, coordinates, images or conversation. */
final class NavigationTripFeedback {
 static final String[] REASONS={"good","direction","distance","late","other"};
 static final String[] LABELS={"問題なく使えた","案内の方向・経路が違った","距離が表示されなかった","案内が遅かった","その他の使いにくさ"};
 static void finish(Context c,String mode,long now){if(!mode.matches("walking|bicycling|driving|transit"))mode="unknown";c.getSharedPreferences("navigation_feedback",0).edit().putString("session",UUID.randomUUID().toString()).putString("mode",mode).putLong("finishedAt",now).apply();}
 static JSONObject session(Context c,long now)throws Exception{android.content.SharedPreferences p=c.getSharedPreferences("navigation_feedback",0);long at=p.getLong("finishedAt",0);return new JSONObject().put("available",at>0&&now>=at&&now-at<=86400000L).put("session",p.getString("session","")).put("finishedAt",at).put("mode",p.getString("mode","unknown"));}
 static AtomicFile file(Context c){return new AtomicFile(new File(c.getFilesDir(),"navigation-feedback.gcm"));}
 static synchronized JSONArray read(Context c)throws Exception{AtomicFile a=file(c);if(!a.getBaseFile().exists()&&!new File(a.getBaseFile()+".bak").exists())return new JSONArray();byte[] b=a.readFully();if(b.length>64000)throw new IOException("振り返り記録を確認してください");return new JSONArray(new String(DeviceSecrets.photos().decrypt(b),StandardCharsets.UTF_8));}
 static synchronized JSONObject save(Context c,String session,String request,String reason,long now)throws Exception{
  JSONObject latest=session(c,now);if(!latest.optBoolean("available")||!latest.optString("session").equals(session)||!request.matches("[a-f0-9-]{36}"))throw new IOException("対象の案内が変わりました。開き直してください");
  int index=-1;for(int i=0;i<REASONS.length;i++)if(REASONS[i].equals(reason))index=i;if(index<0)throw new IOException("記録内容を選んでください");
  JSONArray rows=read(c);for(int i=0;i<rows.length();i++)if(request.equals(rows.getJSONObject(i).optString("request")))return rows.getJSONObject(i);
  JSONObject row=new JSONObject().put("session",session).put("request",request).put("at",now).put("reason",reason).put("mode",latest.optString("mode"));
  JSONArray out=new JSONArray();for(int i=Math.max(0,rows.length()-29);i<rows.length();i++)out.put(rows.getJSONObject(i));out.put(row);
  AtomicFile a=file(c);FileOutputStream stream=null;try{stream=a.startWrite();stream.write(DeviceSecrets.photos().encrypt(out.toString().getBytes(StandardCharsets.UTF_8)));a.finishWrite(stream);}catch(Exception e){if(stream!=null)a.failWrite(stream);throw e;}return row;
 }
 static String label(String reason){for(int i=0;i<REASONS.length;i++)if(REASONS[i].equals(reason))return LABELS[i];return "その他";}
 private NavigationTripFeedback(){}
}

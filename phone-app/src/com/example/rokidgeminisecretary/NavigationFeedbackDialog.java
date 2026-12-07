package com.example.rokidgeminisecretary;
import android.app.*;import org.json.*;import java.util.UUID;
final class NavigationFeedbackDialog {
 static void show(Activity a){try{
  JSONObject session=NavigationTripFeedback.session(a,System.currentTimeMillis());
  if(!session.optBoolean("available")){new AlertDialog.Builder(a).setTitle("移動の振り返り").setMessage("案内の終了後、直近24時間の移動について記録できます。").setPositiveButton("保存した振り返り",(d,w)->history(a)).setNegativeButton("閉じる",null).show();return;}
  new AlertDialog.Builder(a).setTitle("直近の移動はどうでしたか？").setItems(NavigationTripFeedback.LABELS,(d,i)->{try{NavigationTripFeedback.save(a,session.getString("session"),UUID.randomUUID().toString(),NavigationTripFeedback.REASONS[i],System.currentTimeMillis());new AlertDialog.Builder(a).setMessage("この端末に記録しました。").setPositiveButton("閉じる",null).show();}catch(Exception e){error(a);}}).setNeutralButton("保存した振り返り",(d,w)->history(a)).setNegativeButton("閉じる",null).show();
 }catch(Exception e){error(a);}}
 static void history(Activity a){try{JSONArray rows=NavigationTripFeedback.read(a);StringBuilder s=new StringBuilder();for(int i=rows.length()-1;i>=0;i--){JSONObject row=rows.getJSONObject(i);s.append(new java.text.SimpleDateFormat("M/d HH:mm",java.util.Locale.JAPAN).format(new java.util.Date(row.optLong("at")))).append(" ").append(NavigationTripFeedback.label(row.optString("reason"))).append('\n');}new AlertDialog.Builder(a).setTitle("保存した振り返り（最新30件）").setMessage(s.length()==0?"記録はありません":s.toString()).setPositiveButton("閉じる",null).show();}catch(Exception e){error(a);}}
 static void error(Activity a){new AlertDialog.Builder(a).setMessage("振り返りを確認できません。開き直してください。").setPositiveButton("閉じる",null).show();}
 private NavigationFeedbackDialog(){}
}

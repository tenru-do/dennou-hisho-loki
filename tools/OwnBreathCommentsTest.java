package com.example.rokidkeyboardbridge;
import static com.example.rokidkeyboardbridge.FullBodyPoseCatalog.Kind.*;
public final class OwnBreathCommentsTest {
 static int n;static void ok(boolean v,String s){n++;if(!v)throw new AssertionError(s);}
 public static void main(String[] args){
  for(String s:new String[]{"（呼吸を乱し、喘ぎ声を漏らす）","（私は短いあえぎ声を漏らす）","息が乱れて、うまく話せません。","息を切らしながら話します。","（マスターに見つめられて、肩で息をする）","ロキ「はぁ、はぁ……」","ロキ： 「呼吸を乱しています」"})ok(ConversationExpressiveMotion.classify("どうしたの？",s,NEUTRAL)==10,"own comment: "+s);
  for(String s:new String[]{"ああ……","あっ……","あっ、ああ……","（あっ……）","はぁっ…はぁっ…","「あっ……」","（頬を染める）「ああ……」"}){ok(ConversationExpressiveMotion.classify("息切れした状態で話して",s,NEUTRAL)==10,"short breath vocal: "+s);ok(ConversationExpressiveMotion.classify("今から話そう",s,PANT)==10,"pant emotion and vocal: "+s);}
  for(String s:new String[]{"呼吸が荒くなっていません。","呼吸を乱していません。","息切れではありません。","息を切らさないようにします。","彼女があえぎ声を漏らす。","（マスターは呼吸を乱す）","『あっ……』という引用です。"})ok(ConversationExpressiveMotion.classify("どうしたの？",s,NEUTRAL)==0,"excluded: "+s);
  ok(ConversationExpressiveMotion.classify("予定を確認して","あっ、明日の予定を思い出しました。",SURPRISE)==0,"ordinary realization not converted to breath");ok(ConversationExpressiveMotion.classify("確認して","ああ、了解しました。",NEUTRAL)==0,"ordinary acknowledgement not converted to breath");
  ConversationExpressiveMotion p=new ConversationExpressiveMotion();p.begin();ok(p.observe("大丈夫？","息切れしています。",PANT,false,1000)==10,"breath scene established");p.begin();ok(p.observe("そのまま話して","あっ……",NEUTRAL,false,2000)==10,"own short vocal continues established breath without cooldown gap");ok(p.observe("そのまま話して","あっ……ああ……",NEUTRAL,false,2200)==0,"same speech update does not restart");ok(p.observe("そのまま話して","呼吸が整いました。",RECOVERY,false,3000)==-1,"recovery clears vocal context");p.begin();ok(p.observe("気づいた？","あっ、予定です。",SURPRISE,false,4000)==0,"short vocal after recovery is ordinary conversation");
  ConversationExpressiveMotion stream=new ConversationExpressiveMotion();stream.begin();ok(stream.observe("話そう","少し照れてしまいます。",SHY,false,1000)==8,"initial shy response");ok(stream.observe("話そう","（喘ぎ声を漏らす）",PANT,false,1200)==10,"later own breath comment upgrades current shy movement");ok(stream.observe("話そう","（喘ぎ声を漏らす）あっ……",PANT,false,1400)==0,"upgrade happens once, not for each vocal chunk");
  ok(ConversationExpressiveMotion.classify("どうしたの？","（呼吸を乱す）",RECOVERY)==10,"fresh own comment overrides stale recovered stance");
  ConversationExpressiveMotion narrated=new ConversationExpressiveMotion();narrated.begin();ok(narrated.observe("大丈夫？","（呼吸を乱し、喘ぎ声を漏らす）少し待ってください。呼吸が整いました。",RECOVERY,false,1000)==10,"full response starts with own breath comment before later recovery");ok(narrated.observe("大丈夫？","（呼吸を乱し、喘ぎ声を漏らす）少し待ってください。呼吸が整いました。",RECOVERY,false,1500)==0,"repeated full TTS chunk does not immediately cancel or restart breath");ok(narrated.observe("大丈夫？","呼吸が整いました。",RECOVERY,false,2000)==-1,"spoken recovery chunk ends the initial breath");
  narrated.begin();ok(narrated.observe("大丈夫？","（呼吸を乱す）",RECOVERY,false,2500)==10,"fresh own breath comment is not lost to a prior recovery cooldown");
  System.out.println("PASS "+n+" own breath comments, short vocalizations, context continuity and exclusions");
 }
}

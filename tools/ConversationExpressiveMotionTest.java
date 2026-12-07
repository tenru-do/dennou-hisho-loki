package com.example.rokidkeyboardbridge;
import static com.example.rokidkeyboardbridge.FullBodyPoseCatalog.Kind.*;
public final class ConversationExpressiveMotionTest {
 static int n;static void ok(boolean v,String s){n++;if(!v)throw new AssertionError(s);}
 public static void main(String[] args){
  String[][] yes={{"少し照れてしまいます。","8"},{"マスターにそう言われると照れちゃいます。","8"},{"私はもじもじしてしまいます。","8"},{"少し息が上がってしまいました。","10"},{"私は息を切らしています。","10"},{"眉間にしわを寄せています。","9"},{"私はぐっとこらえています。","9"}};
  for(String[] row:yes)ok(ConversationExpressiveMotion.classify("ありがとう",row[0],NEUTRAL)==Integer.parseInt(row[1]),"own state: "+row[0]);
  for(String text:new String[]{"マスターは息が上がっています。","あなたが照れてしまうのですね。","彼女はこらえています。","友人が照れています。","私は照れていません。","照れません。","呼吸が荒くなっていません。","私はこらえていません。","『私は照れています。』","「少し照れています","例えば、私は息を切らしています。","仮に私はこらえていますとしたら。","少し照れているかもしれません。","照れていますか？"})ok(ConversationExpressiveMotion.classify("そうなんですね",text,NEUTRAL)==0,"excluded: "+text);
  ok(ConversationExpressiveMotion.classify("息切れの原因について教えて","私は息を切らしています。",PANT)==0,"educational prompt excluded");
  ok(ConversationExpressiveMotion.classify("ありがとう","呼吸が整いました。",NEUTRAL)==-1,"recovery ends reaction");
  String semantic=FullBodySemanticReaction.decode("そんなふうに言われるとうれしいです。[[LOKI_REACTION:SHY:2:SMILE]]");ok(ConversationExpressiveMotion.classify("ありがとう",semantic,NEUTRAL)==8,"existing model emotion metadata works without stock self-state wording");
  semantic=FullBodySemanticReaction.decode("はい、少し力が入ります。[[LOKI_REACTION:STRAIN:2:DEFAULT]]");ok(ConversationExpressiveMotion.classify("大丈夫？",semantic,NEUTRAL)==9,"existing strain metadata linked");
  semantic=FullBodySemanticReaction.decode("少し休ませてください。[[LOKI_REACTION:PANT:2:DEFAULT]]");ok(ConversationExpressiveMotion.classify("大丈夫？",semantic,NEUTRAL)==10,"existing breath metadata linked");
  for(String prose:new String[]{"友人はこらえています。","ありがとうございます。照れていません。","『少し休ませてください。』"}){semantic=FullBodySemanticReaction.decode(prose+"[[LOKI_REACTION:SHY:2:SMILE]]");ok(ConversationExpressiveMotion.classify("そうなんですね",semantic,NEUTRAL)==0,"prose exclusions beat conflicting metadata");}
  ConversationExpressiveMotion policy=new ConversationExpressiveMotion();policy.begin();ok(policy.observe("ありがとう","少し照れてしまいます。",SHY,false,1000)==8,"starts once");
  ok(policy.observe("ありがとう","少し照れてしまいます。うれしいです。",SHY,false,1500)==0,"stream does not restart");
  policy.begin();ok(policy.observe("ありがとう","少し照れてしまいます。",SHY,false,2000)==0,"cooldown between answers");
  policy.begin();ok(policy.observe("ありがとう","私はこらえています。",STRAIN,true,11000)==-1,"quiet cancels");ok(policy.observe("ありがとう","私はこらえています。",STRAIN,false,12000)==0,"late stream cannot escape quiet suppression");
  policy.begin();ok(policy.observe("身をよじって","少し照れちゃいます。",SHY,false,15000)==0,"explicit action takes priority");
  for(int pose=0;pose<4;pose++){EmbodiedScenePolicy body=new EmbodiedScenePolicy();body.preview(EmbodiedScenePolicy.RELAXED,pose,1000);body.expression(1);EmbodiedScenePolicy.PreviewState before=body.capturePreview();int prior=body.clip(1100,false);body.conversationReaction(9,2000);ok(body.motionType(2500)==9,"conversation strain active");body.restorePreview(before,7000);ok(body.motionType(7100)!=9&&body.clip(7100,false)==prior,"original posture and pinned expression restored");}
  EmbodiedScenePolicy expired=new EmbodiedScenePolicy();expired.user("身をよじって",1000);ok(expired.canConversationReact(8000),"finished manual reaction permits later conversational motion");EmbodiedScenePolicy.PreviewState expiredBase=expired.capturePreview();expired.conversationReaction(9,9000);expired.restorePreview(expiredBase,15000);ok(expired.motionType(15100)!=8,"restoring base never restarts an expired manual gesture");
  System.out.println("PASS "+n+" conversation own-state, quote/negation/context exclusion, stream deduplication, quiet, cooldown and posture restoration checks");
 }
}

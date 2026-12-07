package com.example.rokidkeyboardbridge;
/** Local visual reaction to Loki's own spoken state. Stores no conversation text. */
final class ConversationExpressiveMotion {
 static final int NONE=0,STOP=-1,BREATH=10;
 private boolean fired,blocked;private long last=-1,lastBreath=-1;private int lastType;
 void begin(){fired=false;blocked=false;}
 static boolean has(String s,String... words){for(String w:words)if(s.contains(w))return true;return false;}
 static boolean explanation(String s){return has(s,"とは","について説明","について教","という意味","意味","方法","引用","例えば","たとえば","仮に","もし","ニュース","症状","原因","診断","小説","物語","例文");}
 static String ownText(String text){return text.replaceAll("(?:ロキ|私|わたくし)[：:]?\\s*[「『]([^」』]*)[」』]","$1").replaceAll("「[^」]*(?:」|$)|『[^』]*(?:』|$)|\"[^\"]*\"","");}
 static boolean otherOrConditional(String s){return has(s,"あなたは","あなたが","マスターは","マスターが","ユーザーは","ユーザーが","彼女","彼は","彼が","友人","患者","人は","人が","ロキ以外","ですか","ますか","かもしれ","としたら","ならば","でしょう","ときは","場合は");}
 static boolean breathWords(String s){return has(s,"息が上がって","息が上がり","息が切れ","息を切ら","息切れ","呼吸が荒","呼吸を荒","呼吸を乱","呼吸が乱","呼吸を速め","息が乱","息が苦し","息を荒","息が荒","荒い息","息を弾ませ","息が弾","肩で息","胸が上下","あえいで","喘いで","あえぎ","喘ぎ","あえぐ","喘ぐ","はあ、はあ","はぁ、はぁ","はぁ…はぁ","はっ、はっ");}
 static boolean negativeBreath(String s){return has(s,"わけでは","わけじゃ")||s.matches("(?s).*(?:息切れ(?:は|も)?(?:して|し)?(?:いない|いません|ない|ません)|息(?:が|は)(?:上がっ|切れ)(?:て)?(?:いない|いません|ない)|(?:呼吸|息)(?:が|は)(?:荒く|苦しく)(?:なって)?(?:は)?(?:ない|いない|いません|ありません)|(?:あえ|喘)(?:いで|ぎ|ぐ)(?:は)?(?:いない|いません|ません|ない)|息を切らして(?:いない|いません)|息を切ら(?:さない|しません)|息切れ(?:では|じゃ)(?:ない|ありません)|(?:喘ぎ|あえぎ)(?:では|じゃ)(?:ない|ありません)|呼吸を(?:乱し|荒げ|速め)(?:て)?(?:は)?(?:いない|いません|ない|ません)).*");}
 static boolean vocal(String s){return java.util.regex.Pattern.compile("(?:^|[\\s（(。、，,！!？?…])(?:あ[あぁ]{1,3}っ?|あっ|は[あぁ]っ?)(?=$|[\\s、，,。！!？?…）)ーっ])").matcher(s).find();}
 static boolean directBreathContext(String p){return !explanation(p)&&!has(p,"私は","私が","僕は","僕が","彼女","友人","患者","ないで","しない","やめて")&&breathWords(p);}
 static boolean ownVocal(String p,String a){if(explanation(p)||explanation(a)||otherOrConditional(a))return false;String quoted=a.replaceAll("[（(][^）)]*[）)]","").trim();if(quoted.length()<=120&&quoted.matches("[「『][^」』]*[」』]")){String spoken=quoted.substring(1,quoted.length()-1);if(!negativeBreath(spoken)&&!has(spoken,"やめて","嫌です","お断り")&&vocal(spoken))return true;}for(String sentence:ownText(a).split("[。！？!?\\n]"))if(!otherOrConditional(sentence)&&!negativeBreath(sentence)&&vocal(sentence))return true;return false;}
 static boolean recovery(String text){if(text==null||explanation(text))return false;for(String sentence:ownText(text).split("[。！？!?\\n]"))if(!otherOrConditional(sentence)&&has(sentence,"落ち着きました","呼吸が整いました","息が整いました","もう大丈夫です","元の調子に戻りました"))return true;return false;}
 static int classify(String prompt,String answer,FullBodyPoseCatalog.Kind kind){
  String p=prompt==null?"":prompt,a=answer==null?"":answer;
  if(kind==FullBodyPoseCatalog.Kind.REFUSE||kind==FullBodyPoseCatalog.Kind.ANGER||kind==FullBodyPoseCatalog.Kind.RECOVERY&&!breathWords(a)&&!(ownVocal(p,a)&&directBreathContext(p))||AvatarActionDirector.stop(p))return STOP;
  if(explanation(p)||explanation(a))return NONE;
  // Quotes and third-person statements never provide a state for Loki's body.
  a=ownText(a);
  int result=NONE;boolean ownText=false;
  for(String sentence:a.split("[。！？!?\\n]")){
   if(otherOrConditional(sentence))continue;
   if(has(sentence,"落ち着きました","呼吸が整いました","息が整いました","もう大丈夫です","元の調子に戻りました"))return STOP;
   boolean breathing=breathWords(sentence)||(vocal(sentence)&&(directBreathContext(p)||kind==FullBodyPoseCatalog.Kind.PANT||kind==FullBodyPoseCatalog.Kind.BREATH||kind==FullBodyPoseCatalog.Kind.STRAIN));
   if(breathing&&!negativeBreath(sentence)){result=BREATH;ownText=true;continue;}
   if(has(sentence,"しません","していません","してない","ていません","てない","ていない","ではない","じゃない","しない","くありません","くない","ないです","いません","ません"))continue;
   if(!sentence.trim().isEmpty())ownText=true;
   if(result!=BREATH&&has(sentence,"こらえています","こらえてしま","堪えています","堪えてしま","耐えています","眉間にしわを寄せています","眉間に皺を寄せています","ぐっと力が入ってしま"))result=ExpressiveReactionMotion.STRAIN;
   else if(result==NONE&&has(sentence,"照れちゃ","照れてしま","照れます","照れています","恥ずかしいです","恥ずかしくて","身をよじってしま","もじもじしてしま","身もだえしてしま"))result=ExpressiveReactionMotion.TYPE;
  }
  if(result==NONE&&ownVocal(p,answer==null?"":answer)&&(directBreathContext(p)||kind==FullBodyPoseCatalog.Kind.PANT||kind==FullBodyPoseCatalog.Kind.BREATH||kind==FullBodyPoseCatalog.Kind.STRAIN))result=BREATH;
  if(result==NONE&&ownText&&!has(a,"彼女","彼は","彼が","友人","患者","あなたは","あなたが","マスターは","マスターが","いません","ありません","くない","ていない","てない","ではない","わけじゃ")){
   FullBodySemanticReaction.Reaction semantic=FullBodySemanticReaction.find(answer);
   if(semantic!=null&&semantic.cue.intensity>0&&!semantic.action.startsWith("SCENE_")){
    if(semantic.cue.kind==FullBodyPoseCatalog.Kind.SHY)result=ExpressiveReactionMotion.TYPE;
    else if(semantic.cue.kind==FullBodyPoseCatalog.Kind.STRAIN)result=ExpressiveReactionMotion.STRAIN;
    else if(semantic.cue.kind==FullBodyPoseCatalog.Kind.PANT||semantic.cue.kind==FullBodyPoseCatalog.Kind.BREATH)result=BREATH;
   }
  }
  return result;
 }
 int observe(String prompt,String answer,FullBodyPoseCatalog.Kind kind,boolean quiet,long now){
  int type=classify(prompt,answer,kind);
  if(type==STOP&&kind!=FullBodyPoseCatalog.Kind.REFUSE&&kind!=FullBodyPoseCatalog.Kind.ANGER&&!AvatarActionDirector.stop(prompt)){
   String text=answer==null?"":answer;int end=text.length();for(String recovery:new String[]{"落ち着きました","呼吸が整いました","息が整いました","もう大丈夫です","元の調子に戻りました"}){int index=text.indexOf(recovery);if(index>=0)end=Math.min(end,index);}if(end>0&&end<text.length()&&classify(prompt,text.substring(0,end),FullBodyPoseCatalog.Kind.NEUTRAL)==BREATH)type=BREATH;
  }
  if(quiet||type==STOP){blocked=true;lastBreath=-1;lastType=NONE;return STOP;}
  if((type==NONE||type==ExpressiveReactionMotion.TYPE)&&lastBreath>=0&&now>=lastBreath&&now-lastBreath<20000&&ownVocal(prompt==null?"":prompt,answer==null?"":answer))type=BREATH;
  boolean postureOnly=(RestPoseIntent.wantsLie(RestPoseIntent.kind(prompt))||EmbodiedScenePolicy.postureCommand(prompt)>=0)&&!ExpressiveReactionMotion.request(prompt)&&!EmbodiedScenePolicy.waveCommand(prompt)&&!EmbodiedScenePolicy.legCommand(prompt)&&EmbodiedScenePolicy.everydayCommand(prompt)<0;
  boolean upgrade=fired&&type==BREATH&&lastType!=BREATH;
  if(blocked||fired&&!upgrade||type==NONE||EmbodiedScenePolicy.visualCommand(prompt)&&!postureOnly||last>=0&&now>=last&&now-last<8000&&!upgrade&&type!=BREATH)return NONE;
  fired=true;last=now;lastType=type;if(type==BREATH)lastBreath=now;return type;
 }
}

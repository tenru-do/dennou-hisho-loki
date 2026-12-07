package com.example.rokidkeyboardbridge;
import android.content.*;import android.graphics.*;import android.view.View;import java.io.*;import java.lang.reflect.*;import java.util.*;
/** Actual software Canvas rendering of shipped images. No activity, camera, audio or provider calls. */
public final class ExpressiveRenderChecks {
 static int n;static void ok(boolean v,String why){n++;if(!v)throw new AssertionError(why);}
 static class Host extends View{Host(Context c){super(c);}public boolean isShown(){return true;}public boolean post(Runnable r){r.run();return true;}}
 static Field field(Class<?> c,String name)throws Exception{Field f=c.getDeclaredField(name);f.setAccessible(true);return f;}
 public static int run(Context c)throws Exception{
  n=0;Bitmap montage=Bitmap.createBitmap(1440,2080,Bitmap.Config.ARGB_8888);Canvas output=new Canvas(montage);output.drawColor(Color.BLACK);
  for(int pose=0;pose<4;pose++){
   FullBodyMascotView actual=new FullBodyMascotView(c);actual.previewRelaxed(pose,1);actual.setUserContext("眉間にしわを寄せて耐えて");actual.beginSpeech(actual.localVisualReply("眉間にしわを寄せて耐えて",false));EmbodiedScenePolicy actualState=(EmbodiedScenePolicy)field(FullBodyMascotView.class,"embodied").get(actual);ok(actualState.motionType(android.os.SystemClock.uptimeMillis())==ExpressiveReactionMotion.STRAIN,"actual view dispatch keeps strain through local reply");actual.setUserContext("やめて");ok(actualState.motionType(android.os.SystemClock.uptimeMillis())!=ExpressiveReactionMotion.STRAIN,"actual view cancels strain");actual.releaseInspection();
   FullBodyMascotView conversation=new FullBodyMascotView(c);conversation.layout(0,0,240,520);conversation.previewRelaxed(pose,1);conversation.setSpeechContext("ありがとう");conversation.beginSpeech("マスターにそう言われると、少し照れてしまいます。");EmbodiedScenePolicy conversationState=(EmbodiedScenePolicy)field(FullBodyMascotView.class,"embodied").get(conversation);ok(conversationState.motionType(android.os.SystemClock.uptimeMillis())==ExpressiveReactionMotion.TYPE,"conversation automatically starts fidget in same pose");long started=field(EmbodiedScenePolicy.class,"fidgetAt").getLong(conversationState);conversation.setSpeechText("マスターにそう言われると、少し照れてしまいます。うれしいです。");ok(field(EmbodiedScenePolicy.class,"fidgetAt").getLong(conversationState)==started,"stream update does not restart motion");conversation.setSpeechText("呼吸が整いました。");ok(field(FullBodyMascotView.class,"conversationExpressionBase").get(conversation)==null,"recovery restores base immediately");conversation.releaseInspection();
   FullBodyMascotView breath=new FullBodyMascotView(c);breath.layout(0,0,240,520);breath.previewRelaxed(pose,1);breath.setSpeechContext("大丈夫？");breath.beginSpeech("少し息が上がってしまいました。");EmbodiedScenePolicy breathState=(EmbodiedScenePolicy)field(FullBodyMascotView.class,"embodied").get(breath);ok(breathState.motionType(android.os.SystemClock.uptimeMillis())==ConversationExpressiveMotion.BREATH,"conversation breath stays in existing seated/reclined artwork");ok(!field(FullBodyMascotView.class,"heavyBreathActive").getBoolean(breath),"fixed posture never changes to standing panting");field(FullBodyMascotView.class,"conversationExpressionUntil").setLong(breath,android.os.SystemClock.uptimeMillis()-1);Bitmap expiry=Bitmap.createBitmap(240,520,Bitmap.Config.ARGB_8888);breath.onDraw(new Canvas(expiry));expiry.recycle();ok(field(FullBodyMascotView.class,"conversationExpressionBase").get(breath)==null&&breathState.motionType(android.os.SystemClock.uptimeMillis())!=ConversationExpressiveMotion.BREATH,"finite reaction returns to original posture");breath.releaseInspection();
   FullBodyGestureRenderer renderer=new FullBodyGestureRenderer(new Host(c));int clip=36+pose,base=pose<2?32:33;renderer.request(clip);renderer.request(base);
   long until=System.currentTimeMillis()+15000;while((!renderer.ready(clip)||!renderer.ready(base))&&System.currentTimeMillis()<until)Thread.sleep(20);ok(renderer.ready(clip)&&renderer.ready(base),"existing full body and face ready");
   HashSet<Integer> phases=new HashSet<>();int column=0;
   for(int kind:new int[]{ExpressiveReactionMotion.TYPE,ExpressiveReactionMotion.STRAIN})for(long age:new long[]{0,1600,3200}){
    field(FullBodyGestureRenderer.class,"contactPose").setInt(renderer,0);
    Method expression=FullBodyGestureRenderer.class.getDeclaredMethod("drawExpression",Canvas.class,int.class,int.class,int.class,int.class,long.class,long.class,int.class);expression.setAccessible(true);
    Bitmap frame=Bitmap.createBitmap(240,520,Bitmap.Config.ARGB_8888);Canvas canvas=new Canvas(frame);canvas.drawColor(Color.BLACK);
    ok((Boolean)expression.invoke(renderer,canvas,240,520,clip,0,age,10000L+age,kind),"actual expression and body rendered");
    int[] pixels=new int[240*520];frame.getPixels(pixels,0,240,0,0,240,520);phases.add(Arrays.hashCode(pixels));long visible=0;for(int px:pixels)if((px&0xffffff)!=0)visible++;ok(visible>500,"body is visible");output.drawBitmap(frame,column++*240,pose*520,null);frame.recycle();
   }
   ok(phases.size()>=4,"fidget and strain have distinct visible phases");renderer.release();
  }
  File target=new File(c.getFilesDir(),"expressive-v770-preview.png");try(FileOutputStream out=new FileOutputStream(target)){montage.compress(Bitmap.CompressFormat.PNG,100,out);}montage.recycle();
  FullBodyMascotView view=new FullBodyMascotView(c);String answer=view.localVisualReply("眉間にしわを寄せて耐えて",false);ok(!answer.isEmpty(),"strain handled locally without provider");ok(view.localVisualReply("眉間にしわを寄せて耐えて",true).contains("ナビ"),"navigation suppresses reaction");view.releaseInspection();
  FullBodyMascotView tagged=new FullBodyMascotView(c);tagged.previewRelaxed(0,1);tagged.setSpeechContext("ありがとう");tagged.beginSpeech(FullBodySemanticReaction.decode("そんなふうに言われるとうれしいです。[[LOKI_REACTION:SHY:2:SMILE]]"));EmbodiedScenePolicy taggedState=(EmbodiedScenePolicy)field(FullBodyMascotView.class,"embodied").get(tagged);ok(taggedState.motionType(android.os.SystemClock.uptimeMillis())==ExpressiveReactionMotion.TYPE,"actual model metadata triggers conversational body motion without stock phrases");tagged.releaseInspection();
  n+=BreathPostureDeviceChecks.run(c);
  return n;
 }
}

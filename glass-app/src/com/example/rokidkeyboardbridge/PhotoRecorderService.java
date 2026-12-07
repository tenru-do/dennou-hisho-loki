package com.example.rokidkeyboardbridge;
import android.app.*;
import android.content.*;
import android.os.*;
import java.io.*;
/** User-started camera foreground service; no microphone or Gemini calls. */
public final class PhotoRecorderService extends Service {
 static volatile PhotoRecorderService active; static volatile String status="";
 private volatile String livePhase="STARTING",liveReason="";
 private volatile int savedCount;private volatile long startedAt,lastSavedAt;private volatile boolean failureRecorded;
 private void recordState(String phase,String reason){livePhase=phase;liveReason=reason;KeepCaptureState.record(this,phase,reason,startedAt,savedCount,lastSavedAt,archive==null?getFilesDir().getUsableSpace():archive.root.getUsableSpace());}
 org.json.JSONObject captureState(){try{return KeepCapturePolicy.safe(new org.json.JSONObject().put("phase",livePhase).put("reason",liveReason).put("at",System.currentTimeMillis()).put("startedAt",startedAt).put("saved",savedCount).put("lastSavedAt",lastSavedAt).put("availableBytes",archive==null?getFilesDir().getUsableSpace():archive.root.getUsableSpace()));}catch(Exception e){return new org.json.JSONObject();}}
 private android.hardware.camera2.CameraManager cameraManager;
 private android.hardware.camera2.CameraManager.AvailabilityCallback cameraAvailability;
 private void watchCameraPriority(){
  cameraManager=(android.hardware.camera2.CameraManager)getSystemService(CAMERA_SERVICE);
  final String cameraId;
  try{String[] ids=cameraManager.getCameraIdList();if(ids.length==0)return;cameraId=ids[0];}catch(Exception unavailable){return;}
  cameraAvailability=new android.hardware.camera2.CameraManager.AvailabilityCallback(){
   @Override public void onCameraUnavailable(String id){if(cameraId.equals(id)&&CaptureLease.CAMERA.availablePermits()>0)CameraPriority.SHARED.externalUnavailable();}
   @Override public void onCameraAvailable(String id){if(cameraId.equals(id))CameraPriority.SHARED.externalAvailable(SystemClock.elapsedRealtime());}
   @Override public void onCameraAccessPrioritiesChanged(){CameraPriority.SHARED.defer(SystemClock.elapsedRealtime(),1500);}
  };
  try{cameraManager.registerAvailabilityCallback(cameraAvailability,new Handler(Looper.getMainLooper()));}
  catch(Exception unavailable){cameraAvailability=null;}
 }
 private long previousCaptureElapsed=-1;
 private volatile boolean stopped; private Thread worker; private PhotoArchive archive;
 private volatile KeepSessionController keepCamera;
 static boolean cameraIdleForSpeech(){PhotoRecorderService service=active;return service!=null&&service.keepCamera!=null&&service.keepCamera.ownsCamera()&&!service.captureWaiting&&!service.imageWork.isLocked();}
 private int interval=5000;private volatile long effectiveInterval=5000;private PowerManager.WakeLock wake;
 private final java.util.concurrent.locks.ReentrantLock imageWork=new java.util.concurrent.locks.ReentrantLock(true);
 private volatile String topicImageDecision="";
 String topicImageWaitReason(){return MeetingCameraPolicy.label(topicImageDecision);}
 private volatile boolean captureWaiting;private File latestPhoto;private long latestPhotoAt,latestPhotoWall,lastTopicUse;
 static final class TopicPhoto {final byte[] jpeg;final long capturedAt,ageMs;TopicPhoto(byte[] jpeg,long at,long age){this.jpeg=jpeg;capturedAt=at;ageMs=age;}}
 TopicPhoto topicPhoto(java.util.function.BooleanSupplier cancelled)throws Exception {
  String load=ResourceLoad.optional(this);if(!load.isEmpty()){topicImageDecision="RESOURCE_LOAD";return null;}
  if(stopped||active!=this){topicImageDecision="CANCELLED";return null;}if(captureWaiting||!imageWork.tryLock()){topicImageDecision="KEEP_WAIT";return null;}
  try {
   if(stopped||active!=this||cancelled.getAsBoolean()){topicImageDecision="CANCELLED";return null;}if(latestPhoto==null){topicImageDecision="NO_FRAME";return null;}

   android.app.ActivityManager.MemoryInfo info=new android.app.ActivityManager.MemoryInfo();
   ((android.app.ActivityManager)getSystemService(ACTIVITY_SERVICE)).getMemoryInfo(info);
   Runtime runtime=Runtime.getRuntime();long free=runtime.maxMemory()-(runtime.totalMemory()-runtime.freeMemory()),now=SystemClock.elapsedRealtime();
   topicImageDecision=KeepTopicImagePolicy.reason(now,latestPhotoAt,lastTopicUse,latestPhoto.length(),free,info.lowMemory,captureWaiting);if(!topicImageDecision.isEmpty())return null;
   byte[] source=archive.read(latestPhoto);if(cancelled.getAsBoolean()){topicImageDecision="CANCELLED";return null;}if(captureWaiting){topicImageDecision="KEEP_WAIT";return null;}
   byte[] small=ImageQuestionBitmap.normalize(source,640,250000);
   if(stopped||active!=this||cancelled.getAsBoolean()){topicImageDecision="CANCELLED";return null;}
   long finished=SystemClock.elapsedRealtime();if(finished<latestPhotoAt||finished-latestPhotoAt>15000){topicImageDecision="STALE";return null;}
   topicImageDecision="READY";lastTopicUse=finished;return new TopicPhoto(small,latestPhotoWall,finished-latestPhotoAt);
  }catch(OutOfMemoryError pressure){topicImageDecision="LOW_MEMORY";return null;
  }catch(Exception error){topicImageDecision="READ_ERROR";throw error;
  }finally{imageWork.unlock();}
 }
 TopicPhoto awaitTopicPhoto(java.util.function.BooleanSupplier cancelled)throws Exception {
  long until=SystemClock.elapsedRealtime()+2000;
  do{if(cancelled.getAsBoolean())throw new InterruptedException("observation cancelled");TopicPhoto value=topicPhoto(cancelled);if(value!=null)return value;
   if(!topicImageDecision.matches("KEEP_WAIT|NO_FRAME|STALE"))return null;
   if(SystemClock.elapsedRealtime()>=until)return null;Thread.sleep(100);
  }while(true);
 }
 public IBinder onBind(Intent intent){return null;}
 public void onCreate(){super.onCreate();
  watchCameraPriority();
  try{archive=PhotoArchiveStore.get(this);}
  catch(Exception e){status="写真保存先を開けません";failureRecorded=true;recordState("FAILED","SAVE_ERROR");stopSelf();return;}
  NotificationManager manager=(NotificationManager)getSystemService(NOTIFICATION_SERVICE);manager.createNotificationChannel(new NotificationChannel("loki_recorder","連続撮影",NotificationManager.IMPORTANCE_LOW));
  wake=((PowerManager)getSystemService(POWER_SERVICE)).newWakeLock(PowerManager.PARTIAL_WAKE_LOCK,"loki:recorder");
 }
 private Notification notification(){
  PendingIntent stop=PendingIntent.getService(this,1,new Intent(this,PhotoRecorderService.class).setAction("stop"),PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);
  return new Notification.Builder(this,"loki_recorder").setSmallIcon(android.R.drawable.ic_menu_camera).setContentTitle("ロキ：連続撮影中").setContentText(effectiveInterval/1000+"秒間隔・上限5GB / "+status).setOngoing(true).addAction(0,"停止",stop).build();
 }
 public int onStartCommand(Intent intent,int flags,int id){
  if(intent==null||archive==null){stopSelf();return START_NOT_STICKY;}
  if("stop".equals(intent.getAction())){requestStop();return START_NOT_STICKY;}
  if("keep".equals(intent.getAction())){return START_NOT_STICKY;}
  interval=intent.getIntExtra("interval",5000)==10000?10000:5000;
  startForeground(442,notification());active=this;
  if(worker==null){startedAt=System.currentTimeMillis();getSharedPreferences("keep_session_diagnostics",0).edit().clear().putLong("startedAt",startedAt).putString("phase","STARTING").apply();recordState("STARTING","");wake.acquire();worker=new Thread(this::loop,"LokiPhotoRecorder");worker.start();}
  return START_NOT_STICKY;
 }
 void requestStop(){
  // Cancel first; never wait for archive I/O or camera teardown on the UI thread.
  stopped=true;status="ユーザー操作で停止";recordState("STOPPED","USER_STOP");
  Thread running=worker;if(running!=null)running.interrupt();
  stopSelf();
 }
 private void loop(){keepCamera=new KeepSessionController(CameraPriority.SHARED,SystemClock::elapsedRealtime,cancelled->new KeepCameraSession(this,cancelled));try{archive.encryptLegacy();}catch(Exception e){status="既存写真の暗号化を完了できません。撮影停止";failureRecorded=true;recordState("FAILED","SAVE_ERROR");stopSelf();return;}int failures=0;long next=SystemClock.elapsedRealtime();
  try{while(!stopped){try{
   long wait=next-SystemClock.elapsedRealtime();while(wait>0&&!stopped){keepCamera.yieldIfNeeded(()->stopped);Thread.sleep(Math.min(100,wait));wait=next-SystemClock.elapsedRealtime();}if(stopped)break;int load=ResourceLoad.level(this);effectiveInterval=ResourceLoadPolicy.interval(interval,load);next=SystemClock.elapsedRealtime()+effectiveInterval;if(load>=2){keepCamera.release();livePhase="WAITING";liveReason="RESOURCE_LOAD";status=ResourceLoad.status;((NotificationManager)getSystemService(NOTIFICATION_SERVICE)).notify(442,notification());continue;}
   archive.preflightCapture();
   // Other local camera features take priority; missed slots are never queued.
   if((!keepCamera.ownsCamera()&&CaptureLease.CAMERA.availablePermits()==0)||CameraPriority.SHARED.keepTicket(SystemClock.elapsedRealtime())<0){keepCamera.release();livePhase="WAITING";liveReason="CAMERA_BUSY";status="READ・他アプリの撮影優先：KEEP待機";continue;}

   captureWaiting=true;try{imageWork.lockInterruptibly();}finally{captureWaiting=false;}
   try {
   if(stopped)break;
   long captureStarted=SystemClock.elapsedRealtime(),captureWall=System.currentTimeMillis();byte[] jpeg;MainActivity host=MainActivity.recorderHost.get();
   RecorderPhotoLocation.refresh(host);
   try(AutoCloseable pause=host!=null&&!host.isDestroyed()?host.pauseMascotForCamera():()->{}){
    try{jpeg=keepCamera.capture(()->stopped);}catch(InterruptedException|KeepCameraSession.OversizedJpeg cancelled){throw cancelled;}catch(Exception failed){throw new IllegalStateException("KEEP camera capture failed",failed);}
   }
   if(stopped)break;long captureMs=SystemClock.elapsedRealtime()-captureStarted;long saveStarted=SystemClock.elapsedRealtime();long capturedAt=System.currentTimeMillis();java.io.File saved=archive.save(jpeg,capturedAt);savedCount++;lastSavedAt=capturedAt;livePhase="RUNNING";liveReason="";if(savedCount==1){recordState("RUNNING","");getSharedPreferences("keep_session_diagnostics",0).edit().putString("phase","SAVED").putLong("firstSavedAt",capturedAt).apply();}archive.metadata(saved,RecorderPhotoLocation.snapshot(capturedAt));failures=0;android.util.Log.i("LokiRecorderTiming","capture_ms="+captureMs+" save_ms="+(SystemClock.elapsedRealtime()-saveStarted)+" interval_ms="+interval);
   long gap=previousCaptureElapsed<0?-1:captureStarted-previousCaptureElapsed;
   previousCaptureElapsed=captureStarted;
   String latestPerformance=String.format(java.util.Locale.JAPAN,
       "前回保存 %.2fMB｜撮影 %dms｜保存 %dms",
       jpeg.length/1000000.0,captureMs,SystemClock.elapsedRealtime()-saveStarted)
       +(gap<0?"":"｜撮影間隔 "+String.format(java.util.Locale.JAPAN,"%.1f秒",gap/1000.0));
   getSharedPreferences("keep_session_diagnostics",0).edit().putString("latestPerformance",latestPerformance).apply();
   if(!stopped){MainActivity feedbackHost=MainActivity.recorderHost.get();if(feedbackHost!=null)feedbackHost.onKeepPhotoSaved();}
   latestPhoto=saved;latestPhotoAt=captureStarted;latestPhotoWall=captureWall;
   long[] stats=archive.stats();status="REC "+stats[0]+"枚 / "+String.format(java.util.Locale.US,"%.2fGB",stats[1]/1e9)+" / 保護"+stats[2]+"枚"+(ResourceLoad.status.equals("通常負荷")?"":" / "+ResourceLoad.status);
   }finally{imageWork.unlock();}
  }catch(InterruptedException e){if(stopped)break;status="READ・他アプリの撮影優先：KEEP待機";}
   catch(KeepCameraSession.OversizedJpeg e){status="8MBを超えたため1枚見送り・KEEP継続";android.util.Log.w("LokiRecorderTiming",status);next=SystemClock.elapsedRealtime()+effectiveInterval;}
   catch(IOException e){status=e.getMessage();failureRecorded=true;recordState("FAILED",archive.root.getUsableSpace()<archive.reserve||(e.getMessage()!=null&&e.getMessage().contains("容量不足"))?"LOW_SPACE":"SAVE_ERROR");stopSelf();break;}
   catch(Exception e){Throwable cause=e;for(int depth=0;depth<8&&cause.getCause()!=null;depth++)cause=cause.getCause();android.util.Log.e("LokiKeepSession","capture failure",cause);getSharedPreferences("keep_session_diagnostics",0).edit().putLong("at",System.currentTimeMillis()).putString("phase","FAILED").putString("failureType",cause.getClass().getName()).putString("failureMessage",String.valueOf(cause.getMessage())).putString("failureSite",java.util.Arrays.toString(java.util.Arrays.copyOf(cause.getStackTrace(),Math.min(5,cause.getStackTrace().length)))).commit();status="撮影失敗（"+(++failures)+"）："+cause.getClass().getSimpleName();if(failures>=1){failureRecorded=true;recordState("FAILED","CAPTURE_ERROR");stopSelf();break;}}
   if(!stopped)((NotificationManager)getSystemService(NOTIFICATION_SERVICE)).notify(442,notification());
  }}finally{latestPhoto=null;try{keepCamera.close();}catch(Exception closeError){android.util.Log.w("LokiKeepSession","camera close pending; no new session will be opened");}}
 }
 public void onDestroy(){if(cameraManager!=null&&cameraAvailability!=null){try{cameraManager.unregisterAvailabilityCallback(cameraAvailability);}catch(Exception ignored){}}CameraPriority.SHARED.resetExternal();if(!failureRecorded)recordState("STOPPED",stopped?"USER_STOP":"");stopped=true;if(active==this)active=null;if(worker!=null)worker.interrupt();if(wake!=null&&wake.isHeld())wake.release();MainActivity host=MainActivity.recorderHost.get();if(host!=null)host.onPhotoRecorderStopped(status);stopForeground(true);super.onDestroy();}
}

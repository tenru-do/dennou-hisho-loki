package com.example.rokidkeyboardbridge;

import android.content.Context;
import android.os.SystemClock;
import android.util.Log;
import org.json.JSONObject;

final class KeepCaptureState {
    private static final long COUNT_REFRESH_MS = 15_000L;
    private static long countReadElapsed = -1L;
    private static long countMeasuredAt;
    private static int retainedPhotos = -1;
    private static long photoBytes=-1,recordingBytes=-1,totalBytes=-1,freeBytes=-1;
    private static long directoryBytes(java.io.File root){if(!root.exists())return 0;java.util.ArrayDeque<java.io.File> pending=new java.util.ArrayDeque<>();pending.add(root);long sum=0;int count=0;while(!pending.isEmpty()){java.io.File current=pending.removeFirst();if(++count>20000||java.nio.file.Files.isSymbolicLink(current.toPath()))return -1;if(current.isFile())sum+=current.length();else{java.io.File[] files=current.listFiles();if(files==null)return -1;for(java.io.File f:files)pending.add(f);}}return sum;}


    static void record(Context context, String phase, String reason, long startedAt, int saved,
                       long lastSavedAt, long available) {
        try {
            JSONObject state = KeepCapturePolicy.safe(new JSONObject().put("phase", phase)
                    .put("reason", reason).put("at", System.currentTimeMillis()).put("startedAt", startedAt)
                    .put("saved", saved).put("lastSavedAt", lastSavedAt).put("availableBytes", available));
            android.content.SharedPreferences prefs=context.getSharedPreferences("keep_capture_state",0);JSONObject previous=new JSONObject(prefs.getString("last","{}"));
            if(phase.matches("WAITING|STOPPED|FAILED|INTERRUPTED")&&(!phase.equals(previous.optString("phase"))||!reason.equals(previous.optString("reason"))||startedAt!=previous.optLong("startedAt"))){org.json.JSONArray old=new org.json.JSONArray(prefs.getString("history","[]")),history=new org.json.JSONArray();for(int i=Math.max(0,old.length()-19);i<old.length();i++)history.put(old.getJSONObject(i));history.put(state);prefs.edit().putString("history",history.toString()).apply();}
            if (!context.getSharedPreferences("keep_capture_state", 0).edit()
                    .putString("last", state.toString()).commit()) {
                Log.w("LokiKeepState", "state commit failed");
            }
        } catch (Exception error) {
            Log.w("LokiKeepState", "state unavailable");
        }
    }

    // Both callers run on a worker; never enumerate the archive on the HUD thread.
    static JSONObject snapshot(Context context, boolean refreshCount) {
        JSONObject state = captureSnapshot(context);
        try{state.put("history",new org.json.JSONArray(context.getSharedPreferences("keep_capture_state",0).getString("history","[]")));}catch(Exception ignored){}
        addRetainedPhotos(context, state, refreshCount);
        try{android.net.ConnectivityManager cm=(android.net.ConnectivityManager)context.getSystemService(Context.CONNECTIVITY_SERVICE);android.net.NetworkCapabilities cap=cm.getNetworkCapabilities(cm.getActiveNetwork());state.put("wifiConnected",cap!=null&&cap.hasTransport(android.net.NetworkCapabilities.TRANSPORT_WIFI)).put("internetValidated",cap!=null&&cap.hasCapability(android.net.NetworkCapabilities.NET_CAPABILITY_VALIDATED));}catch(Exception ignored){}
        return state;
    }

    private static JSONObject captureSnapshot(Context context) {
        try {
            PhotoRecorderService recorder = PhotoRecorderService.active;
            if (recorder != null) return recorder.captureState();
            JSONObject state = KeepCapturePolicy.safe(new JSONObject(
                    context.getSharedPreferences("keep_capture_state", 0).getString("last", "{}")));
            if (state.optString("phase").matches("RUNNING|STARTING|WAITING")) {
                state.put("phase", "INTERRUPTED").put("reason", "INTERRUPTED");
            }
            return state;
        } catch (Exception error) {
            return new JSONObject();
        }
    }

    private static synchronized void addRetainedPhotos(Context context, JSONObject state, boolean refresh) {
        long now = SystemClock.elapsedRealtime();
        if (refresh || countReadElapsed < 0 || now - countReadElapsed >= COUNT_REFRESH_MS) {
            try {
                retainedPhotos = PhotoArchiveStore.retainedCount(context);
                java.io.File pictures=context.getExternalFilesDir(android.os.Environment.DIRECTORY_PICTURES);
                photoBytes=pictures==null?-1:directoryBytes(new java.io.File(pictures,"loki-recorder"));
                recordingBytes=directoryBytes(new java.io.File(context.getFilesDir(),"meeting-audio"));
                android.os.StatFs fs=new android.os.StatFs(context.getFilesDir().getPath());totalBytes=fs.getTotalBytes();freeBytes=fs.getAvailableBytes();
                countMeasuredAt = System.currentTimeMillis();
            } catch (Exception unavailable) {
                retainedPhotos = -1;
            }
            countReadElapsed = SystemClock.elapsedRealtime();
        }
        if (retainedPhotos < 0) return;
        try {
            state.put("retainedPhotos", retainedPhotos).put("retainedPhotosAt", countMeasuredAt);
            if(photoBytes>=0&&recordingBytes>=0&&totalBytes>0&&freeBytes>=0)state.put("photoBytes",photoBytes).put("recordingBytes",recordingBytes).put("totalBytes",totalBytes).put("freeBytes",freeBytes).put("storageAt",countMeasuredAt);
        } catch (org.json.JSONException ignored) {
            // Both values are integers; leave the count absent if building the snapshot fails.
            state.remove("retainedPhotos");
            state.remove("retainedPhotosAt");
        }
    }

    static synchronized void refreshCountAfterTransfer() {
        countReadElapsed = -1L;
    }

    private KeepCaptureState() { }
}

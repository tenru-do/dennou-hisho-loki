package com.example.rokidgeminisecretary;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import org.json.JSONObject;

/** Technical KEEP capture state only; no image, location, or conversation content. */
final class KeepCapturePolicy {
    static final long PHOTO_COUNT_FRESH_MS = 30000;

    static JSONObject safe(JSONObject in) throws Exception {
        String phase = in.optString("phase"), reason = in.optString("reason");
        if (!phase.matches("STARTING|RUNNING|WAITING|STOPPED|FAILED|INTERRUPTED")) phase = "UNKNOWN";
        if (!reason.matches("LOW_SPACE|SAVE_ERROR|CAPTURE_ERROR|USER_STOP|INTERRUPTED|CAMERA_BUSY|RESOURCE_LOAD|")) reason = "";
        JSONObject result = new JSONObject().put("phase", phase).put("reason", reason)
                .put("at", Math.max(0, in.optLong("at")))
                .put("startedAt", Math.max(0, in.optLong("startedAt")))
                .put("saved", Math.max(0, in.optInt("saved")))
                .put("lastSavedAt", Math.max(0, in.optLong("lastSavedAt")))
                .put("availableBytes", Math.max(0, in.optLong("availableBytes")));
        long retained = optionalWholeNumber(in.opt("retainedPhotos"));
        long measuredAt = optionalWholeNumber(in.opt("retainedPhotosAt"));
        if (retained >= 0 && retained <= Integer.MAX_VALUE && measuredAt > 0) {
            result.put("retainedPhotos", (int) retained).put("retainedPhotosAt", measuredAt);
        }
        for(String key:new String[]{"photoBytes","recordingBytes","totalBytes","freeBytes","storageAt"}){long n=optionalWholeNumber(in.opt(key));if(n>=0&&n<=100000000000000L)result.put(key,n);}
        for(String key:new String[]{"wifiConnected","internetValidated"})if(in.opt(key) instanceof Boolean)result.put(key,in.getBoolean(key));
        org.json.JSONArray raw=in.optJSONArray("history"),history=new org.json.JSONArray();if(raw!=null)for(int i=Math.max(0,raw.length()-20);i<raw.length();i++){JSONObject h=raw.optJSONObject(i);if(h==null||!h.optString("phase").matches("WAITING|STOPPED|FAILED|INTERRUPTED")||!h.optString("reason").matches("LOW_SPACE|SAVE_ERROR|CAPTURE_ERROR|USER_STOP|INTERRUPTED|CAMERA_BUSY|RESOURCE_LOAD|"))continue;history.put(new JSONObject().put("phase",h.optString("phase")).put("reason",h.optString("reason")).put("at",Math.max(0,h.optLong("at"))).put("saved",Math.max(0,h.optInt("saved"))));}if(history.length()>0)result.put("history",history);
        return result;
    }

    private static long optionalWholeNumber(Object value) {
        return value instanceof Integer || value instanceof Long ? ((Number) value).longValue() : -1;
    }

    static String overview(JSONObject in, boolean connected, long now) throws Exception {
        JSONObject keep = safe(in == null ? new JSONObject() : in);
        int retained = keep.optInt("retainedPhotos", -1);
        long measuredAt = keep.optLong("retainedPhotosAt", 0);
        String photos = "グラスの現在の保存写真：未確認";
        if (retained >= 0 && measuredAt > 0 && now >= measuredAt) {
            String measurement = retained + "枚（" + formatTime(measuredAt) + "確認）";
            photos = connected && now - measuredAt <= PHOTO_COUNT_FRESH_MS
                    ? "グラスの現在の保存写真 " + measurement
                    : photos + " ／ 前回確認 " + measurement;
        }
        String text=in == null ? photos : photos + "\n" + (connected?"":"前回受信した撮影記録（現在は未確認）：") + captureLabel(keep);org.json.JSONArray history=keep.optJSONArray("history");if(history!=null){text+="\nKEEPの停止・待機履歴（最新5件）";for(int i=history.length()-1;i>=Math.max(0,history.length()-5);i--){JSONObject h=history.getJSONObject(i);text+="\n"+formatTime(h.optLong("at"))+" "+captureLabel(safe(h));}}return text;
    }

    private static String captureLabel(JSONObject keep) throws Exception {
        String phase = keep.getString("phase");
        String status;
        switch (phase) {
            case "FAILED": status = "保存・撮影で停止"; break;
            case "INTERRUPTED": status = "処理中断（再起動など）"; break;
            case "STOPPED": status = "停止"; break;
            case "RUNNING": status = "撮影中"; break;
            case "WAITING": status = keep.optString("reason").equals("CAMERA_BUSY") ? "READ・他アプリのカメラ待ち" : "端末の負荷で一時待機"; break;
            case "STARTING": status = "開始要求のみ（保存未確認）"; break;
            default: status = "保存状況は未取得";
        }
        String text = "KEEPの撮影記録：" + status;
        if (!phase.equals("UNKNOWN")) text += " ／ この回の撮影累計（保存成功） " + keep.getInt("saved") + "枚";
        String reason = keep.getString("reason");
        if (reason.equals("LOW_SPACE")) text += " ／ 保存容量不足（空き1GB以上・写真上限5GB）";
        else if (reason.equals("SAVE_ERROR")) text += " ／ 写真の保存に失敗";
        else if (reason.equals("CAPTURE_ERROR")) text += " ／ カメラ撮影に失敗";
        if (keep.optLong("lastSavedAt") > 0) text += " ／ 最終保存 " + formatTime(keep.getLong("lastSavedAt"));
        if (keep.getLong("at") > 0) text += " ／ 記録時刻 " + formatTime(keep.getLong("at"));
        return text;
    }

    private static String formatTime(long timestamp) {
        return new SimpleDateFormat("MM/dd HH:mm:ss", Locale.JAPAN).format(new Date(timestamp));
    }

    private KeepCapturePolicy() {}
}

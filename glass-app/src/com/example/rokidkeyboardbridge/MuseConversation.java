package com.example.rokidkeyboardbridge;

import android.content.SharedPreferences;
import android.security.keystore.KeyProperties;
import android.util.Base64;
import java.io.*;
import java.net.HttpURLConnection;
import java.nio.charset.StandardCharsets;
import org.json.*;

final class MuseConversation {
    static final String ENABLED = "muse_conversation_enabled";
    private static final String KEY = "muse_api_key_cipher";

    static boolean configured(SharedPreferences preferences) {
        return preferences.contains(KEY);
    }

    private static PhotoVaultCipher cipher() throws Exception {
        return new PhotoVaultCipher(DeviceSecrets.key("loki-muse-api-v1", "AES",
                KeyProperties.PURPOSE_ENCRYPT | KeyProperties.PURPOSE_DECRYPT));
    }

    static void save(SharedPreferences preferences, boolean enabled, String replacement) throws Exception {
        SharedPreferences.Editor editor = preferences.edit().putBoolean(ENABLED, enabled);
        if (!replacement.isEmpty()) {
            if (!replacement.matches("[!-~]{8,512}")) throw new IOException("APIキーの形式を確認してください。");
            editor.putString(KEY, Base64.encodeToString(cipher().encrypt(replacement.getBytes(StandardCharsets.UTF_8)), Base64.NO_WRAP));
        } else if (enabled && !configured(preferences)) {
            throw new IOException("Meta Model APIキーを入力してください。");
        }
        if (!editor.commit()) throw new IOException("会話エンジンの設定を保存できませんでした。");
    }

    static String request(HttpURLConnection connection, SharedPreferences preferences, String prompt) throws Exception {
        String encoded = preferences.getString(KEY, "");
        if (encoded.isEmpty()) throw new IOException("Meta Model APIキーを設定してください。");
        String key = new String(cipher().decrypt(Base64.decode(encoded, Base64.NO_WRAP)), StandardCharsets.UTF_8);
        byte[] body = new JSONObject().put("model", "muse-spark-1.3").put("store", false)
                .put("instructions", LokiPersonaPolicy.INSTRUCTION).put("input", prompt)
                .toString().getBytes(StandardCharsets.UTF_8);
        connection.setInstanceFollowRedirects(false);
        connection.setRequestMethod("POST");
        connection.setConnectTimeout(8000);
        connection.setReadTimeout(50000);
        connection.setDoOutput(true);
        connection.setRequestProperty("Content-Type", "application/json; charset=UTF-8");
        connection.setRequestProperty("Authorization", "Bearer " + key);
        try (OutputStream out = connection.getOutputStream()) { out.write(body); }
        int code = connection.getResponseCode();
        if (code < 200 || code >= 300) throw new IOException("Muse HTTP " + code + "。MetaのAPIキー・利用権限・請求設定を確認してください。");
        try (InputStream input = connection.getInputStream(); ByteArrayOutputStream data = new ByteArrayOutputStream()) {
            byte[] buffer = new byte[8192];
            for (int size; (size = input.read(buffer)) != -1;) {
                if (data.size() + size > 2_000_000) throw new IOException("Museの応答が大きすぎます。");
                data.write(buffer, 0, size);
            }
            return reply(new JSONObject(new String(data.toByteArray(), StandardCharsets.UTF_8)));
        }
    }

    static String reply(JSONObject response) throws Exception {
        if (!"completed".equals(response.optString("status"))) throw new IOException("Museの応答が完了しませんでした。");
        StringBuilder text = new StringBuilder();
        JSONArray output = response.getJSONArray("output");
        for (int i = 0; i < output.length(); i++) {
            JSONObject item = output.getJSONObject(i);
            if (!"message".equals(item.optString("type")) || !"assistant".equals(item.optString("role"))) continue;
            JSONArray content = item.getJSONArray("content");
            for (int j = 0; j < content.length(); j++) {
                JSONObject part = content.getJSONObject(j);
                if ("output_text".equals(part.optString("type"))) text.append(part.optString("text"));
            }
        }
        if (text.toString().trim().isEmpty()) throw new IOException("Museから回答本文を取得できませんでした。");
        return text.toString().trim();
    }
}

package com.example.lokiinput;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.graphics.Color;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.net.NetworkRequest;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import java.util.HashMap;
import java.util.Map;

public final class WifiHelpActivity extends Activity {
    private final Handler main = new Handler(Looper.getMainLooper());
    private final Map<Network, NetworkCapabilities> wifiNetworks = new HashMap<>();
    private ConnectivityManager connectivity;
    private ConnectivityManager.NetworkCallback wifiCallback;
    private TextView status;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        connectivity = getSystemService(ConnectivityManager.class);

        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(dp(16), dp(12), dp(16), dp(12));
        content.setBackgroundColor(Color.rgb(244, 248, 250));
        content.setOnApplyWindowInsetsListener((view, insets) -> {
            view.setPadding(dp(16) + insets.getSystemWindowInsetLeft(),
                    dp(12) + insets.getSystemWindowInsetTop(),
                    dp(16) + insets.getSystemWindowInsetRight(),
                    dp(12) + insets.getSystemWindowInsetBottom());
            return insets;
        });
        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.addView(content);
        setContentView(scroll);

        addText(content, "Wi-Fi接続の補助", 22);
        status = addText(content, "Wi-Fiの状態を確認中…", 16);
        addButton(content, "Wi-Fi設定を開く", this::openWifiSettings);
        addButton(content, "Wi-Fi認証の案内", this::showSignInHelp);
        addButton(content, "ロキ入力に戻る", this::finish);
        addText(content, "認証画面の入力欄を選び、スマホの「ロキ入力」で接続して文字を送れます。", 14);
    }

    @Override
    protected void onStart() {
        super.onStart();
        status.setText("Wi-Fiの状態を確認中…");
        if (connectivity == null) {
            showUnavailable();
            return;
        }
        NetworkRequest wifi = new NetworkRequest.Builder()
                .addTransportType(NetworkCapabilities.TRANSPORT_WIFI)
                .build();
        ConnectivityManager.NetworkCallback callback = new ConnectivityManager.NetworkCallback() {
            @Override
            public void onCapabilitiesChanged(Network network, NetworkCapabilities capabilities) {
                if (wifiCallback != this) return;
                wifiNetworks.put(network, capabilities);
                updateStatus();
            }

            @Override
            public void onLost(Network network) {
                if (wifiCallback != this) return;
                wifiNetworks.remove(network);
                updateStatus();
            }
        };
        wifiCallback = callback;
        try {
            // Observe system connectivity only. A callback does not request a Wi-Fi connection.
            connectivity.registerNetworkCallback(wifi, callback, main);
        } catch (RuntimeException unavailable) {
            wifiCallback = null;
            showUnavailable();
            return;
        }
        main.postDelayed(() -> {
            if (wifiCallback == callback) updateStatus();
        }, 600);
    }

    @Override
    protected void onStop() {
        ConnectivityManager.NetworkCallback callback = wifiCallback;
        wifiCallback = null;
        if (callback != null) connectivity.unregisterNetworkCallback(callback);
        wifiNetworks.clear();
        super.onStop();
    }

    private void updateStatus() {
        boolean validated = false;
        for (NetworkCapabilities capabilities : wifiNetworks.values()) {
            if (capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_CAPTIVE_PORTAL)) {
                status.setText("ログインが必要なWi-Fiを検出しました");
                return;
            }
            validated |= capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED);
        }
        if (validated) status.setText("Wi-Fi接続済み（インターネット確認済み）");
        else if (!wifiNetworks.isEmpty()) status.setText("Wi-Fi接続済み（インターネット未確認）");
        else status.setText("接続中のWi-Fiが見つかりません");
    }

    private void showUnavailable() {
        status.setText("Wi-Fiの状態は設定画面で確認してください");
    }

    private void showSignInHelp() {
        // Android Settings or the OS notification owns the sign-in flow.
        new AlertDialog.Builder(this)
                .setTitle("Wi-Fiの認証画面を開くには")
                .setMessage("Wi-Fi設定で接続済みのネットワークを選び、「ログイン」または「サインイン」があれば開いてください。通知が表示されている場合は「Wi-Fiネットワークにログイン」からも開けます。")
                .setPositiveButton("Wi-Fi設定を開く", (dialog, which) -> openWifiSettings())
                .setNegativeButton("戻る", null)
                .show();
    }

    private void openWifiSettings() {
        if (openSettings(Settings.ACTION_WIFI_SETTINGS)) return;
        if (Build.VERSION.SDK_INT >= 29 && openSettings(Settings.Panel.ACTION_WIFI)) return;
        if (openSettings(Settings.ACTION_WIRELESS_SETTINGS)) return;
        new AlertDialog.Builder(this)
                .setTitle("Wi-Fi設定を開けませんでした")
                .setMessage("グラスのホームから「設定」→「Wi-Fi」を開いてください。")
                .setPositiveButton("閉じる", null)
                .show();
    }

    private boolean openSettings(String action) {
        try {
            startActivity(new Intent(action));
            return true;
        } catch (ActivityNotFoundException | SecurityException unavailable) {
            return false;
        }
    }

    private TextView addText(LinearLayout content, String text, int size) {
        TextView view = new TextView(this);
        view.setText(text);
        view.setTextSize(size);
        view.setTextColor(Color.rgb(18, 61, 80));
        view.setPadding(0, dp(4), 0, dp(8));
        content.addView(view);
        return view;
    }

    private void addButton(LinearLayout content, String text, Runnable action) {
        Button button = new Button(this);
        button.setText(text);
        button.setAllCaps(false);
        button.setOnClickListener(view -> action.run());
        content.addView(button);
    }

    private int dp(int size) {
        return Math.round(size * getResources().getDisplayMetrics().density);
    }
}

package com.example.lokiinput;

import android.Manifest;
import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothDevice;
import android.bluetooth.BluetoothManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.UserManager;
import android.provider.Settings;
import android.view.inputmethod.InputMethodInfo;
import android.view.inputmethod.InputMethodManager;
import java.util.Collections;
import java.util.Set;

/** Local Android state used by both the setup screens and the receiver. */
final class ConnectionChecks {
    enum BluetoothState {
        READY("利用可能"),
        PERMISSION("付近のデバイスの権限が必要です"),
        OFF("オフ"),
        CHANGING("切り替え中"),
        UNSUPPORTED("この端末では利用できません"),
        UNKNOWN("状態を確認できません");

        final String label;
        BluetoothState(String label) {
            this.label = label;
        }

        String nextStep() {
            switch (this) {
                case PERMISSION:
                    return "ロキ入力に「付近のデバイス」の権限を許可してください。";
                case OFF:
                    return "Bluetooth設定でオンにしてください。";
                case CHANGING:
                    return "Bluetoothの切り替えが終わってから確認してください。";
                case UNSUPPORTED:
                    return "Bluetooth対応の端末が必要です。";
                case UNKNOWN:
                    return "Bluetooth設定を開いて状態を確認してください。";
                default:
                    return "";
            }
        }
    }

    static final class BluetoothStatus {
        final BluetoothState state;
        final BluetoothAdapter adapter;
        final Set<BluetoothDevice> paired;

        BluetoothStatus(BluetoothState state) {
            this(state, null, Collections.emptySet());
        }

        BluetoothStatus(BluetoothState state, BluetoothAdapter adapter, Set<BluetoothDevice> paired) {
            this.state = state;
            this.adapter = adapter;
            this.paired = paired;
        }

        boolean hasPairedAddress(String address) {
            if (address == null || address.isEmpty()) return false;
            for (BluetoothDevice device : paired) {
                if (address.equals(device.getAddress())) return true;
            }
            return false;
        }
    }

    enum KeyboardState {
        ACTIVE("ロキ入力を使用中"),
        OTHER_SELECTED("別のキーボードを使用中"),
        DISABLED("ロキ入力が無効"),
        UNKNOWN("状態を確認できません");

        final String label;
        KeyboardState(String label) {
            this.label = label;
        }
    }

    static boolean hasBluetoothPermission(Context context) {
        return Build.VERSION.SDK_INT < 31
            || context.checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED;
    }

    static BluetoothStatus bluetooth(Context context) {
        if (!hasBluetoothPermission(context)) return new BluetoothStatus(BluetoothState.PERMISSION);
        try {
            BluetoothManager manager = context.getSystemService(BluetoothManager.class);
            BluetoothAdapter adapter = manager == null ? null : manager.getAdapter();
            if (adapter == null) return new BluetoothStatus(BluetoothState.UNSUPPORTED);
            int state = adapter.getState();
            if (state == BluetoothAdapter.STATE_OFF) return new BluetoothStatus(BluetoothState.OFF);
            if (state != BluetoothAdapter.STATE_ON) return new BluetoothStatus(BluetoothState.CHANGING);
            return new BluetoothStatus(BluetoothState.READY, adapter, adapter.getBondedDevices());
        } catch (RuntimeException unavailable) {
            return new BluetoothStatus(hasBluetoothPermission(context) ? BluetoothState.UNKNOWN : BluetoothState.PERMISSION);
        }
    }

    static KeyboardState keyboard(Context context) {
        InputMethodManager keyboards = context.getSystemService(InputMethodManager.class);
        if (keyboards == null) return KeyboardState.UNKNOWN;
        ComponentName loki = new ComponentName(context, RemoteIme.class);
        try {
            boolean enabled = false;
            for (InputMethodInfo info : keyboards.getEnabledInputMethodList()) {
                if (loki.equals(info.getComponent())) {
                    enabled = true;
                    break;
                }
            }
            if (!enabled) return KeyboardState.DISABLED;
            ComponentName selected;
            if (Build.VERSION.SDK_INT >= 34) {
                InputMethodInfo info = keyboards.getCurrentInputMethodInfo();
                selected = info == null ? null : info.getComponent();
            } else {
                String id = Settings.Secure.getString(context.getContentResolver(), Settings.Secure.DEFAULT_INPUT_METHOD);
                selected = id == null ? null : ComponentName.unflattenFromString(id);
            }
            if (selected == null) return KeyboardState.UNKNOWN;
            return loki.equals(selected) ? KeyboardState.ACTIVE : KeyboardState.OTHER_SELECTED;
        } catch (RuntimeException unavailable) {
            return KeyboardState.UNKNOWN;
        }
    }

    static boolean userUnlocked(Context context) {
        UserManager users = context.getSystemService(UserManager.class);
        return users != null && users.isUserUnlocked();
    }

    private ConnectionChecks() {}
}

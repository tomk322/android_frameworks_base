package com.android.server.ext;

import android.annotation.Nullable;
import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothDevice;
import android.bluetooth.BluetoothManager;
import android.bluetooth.BluetoothProfile;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.PackageManager;
import android.provider.Settings;
import android.util.Slog;

import java.util.List;

/**
 * Turns Bluetooth off after it has been enabled without any connected device for
 * Settings.Global.BLUETOOTH_AUTO_OFF milliseconds (0 = disabled, the default).
 *
 * Port of GrapheneOS's "Bluetooth auto turn off".
 */
class BluetoothAutoOff extends DelayedConditionalAction {
    private static final String TAG = BluetoothAutoOff.class.getSimpleName();

    private final BluetoothManager manager;
    @Nullable
    private final BluetoothAdapter adapter;

    private BluetoothAutoOff(SystemServerExt sse) {
        super(sse, Settings.Global.BLUETOOTH_AUTO_OFF, 0 /* off by default */, sse.bgHandler);
        manager = sse.context.getSystemService(BluetoothManager.class);
        adapter = manager.getAdapter();
    }

    static void maybeInit(SystemServerExt sse) {
        if (sse.context.getPackageManager().hasSystemFeature(PackageManager.FEATURE_BLUETOOTH)) {
            new BluetoothAutoOff(sse).init();
        }
    }

    @Override
    protected boolean shouldScheduleAlarm() {
        return isAdapterOnAndDisconnected();
    }

    @Override
    protected void alarmTriggered() {
        if (isAdapterOnAndDisconnected()) {
            Slog.d(TAG, "adapter.disable(true)");
            adapter.disable(true);
        }
    }

    @Override
    protected void registerStateListener() {
        IntentFilter f = new IntentFilter();
        f.addAction(BluetoothAdapter.ACTION_STATE_CHANGED);
        f.addAction(BluetoothAdapter.ACTION_CONNECTION_STATE_CHANGED);

        sse.context.registerReceiver(new BroadcastReceiver() {
            @Override
            public void onReceive(Context broadcastContext, Intent intent) {
                Slog.d(TAG, "" + intent);
                update();
            }
        }, f, null, handler);
    }

    private boolean isAdapterOnAndDisconnected() {
        if (adapter != null) {
            if (adapter.isLeEnabled()) {
                int connState = adapter.getConnectionState();
                if (connState == BluetoothAdapter.STATE_DISCONNECTED) {
                    // Bluetooth GATT Profile (Bluetooth LE) connection state is ignored
                    // by getConnectionState()
                    List<BluetoothDevice> connectedLeDevices;
                    try {
                        connectedLeDevices = manager.getConnectedDevices(BluetoothProfile.GATT);
                    } catch (NullPointerException e) {
                        // getConnectedDevices() throws an undocumented NullPointerException if
                        // GattService gets racily stopped
                        Slog.e(TAG, "", e);
                        return false;
                    }

                    return connectedLeDevices == null || connectedLeDevices.isEmpty();
                }
            }

            // isLeEnabled() currently implies isEnabled(), but check again anyway in case
            // this changes in the future
            if (adapter.isEnabled()) {
                return adapter.getConnectionState() == BluetoothAdapter.STATE_DISCONNECTED;
            }
        }

        return false;
    }

    @Override
    protected String getLogTag() {
        return TAG;
    }
}

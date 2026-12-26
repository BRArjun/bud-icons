package app.budicons;

import android.bluetooth.BluetoothDevice;
import android.bluetooth.BluetoothProfile;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/**
 * Hears from Android when earbuds connect, disconnect or report their battery, even while the app
 * isn't running, and when the phone has started. Starts the equalizer for a pair that has one, which Android allows right after a
 * connection, offers to get the picture of a new pair, and redraws the widget.
 */
public final class BudsReceiver extends BroadcastReceiver {
    private static final String A2DP_CHANGED =
            "android.bluetooth.a2dp.profile.action.CONNECTION_STATE_CHANGED";

    @Override
    public void onReceive(Context context, Intent intent) {
        String action = String.valueOf(intent.getAction());
        if (Intent.ACTION_MY_PACKAGE_REPLACED.equals(action)) {
            EqService.sync(context);
        } else if (BluetoothDevice.ACTION_ACL_CONNECTED.equals(action)
                || A2DP_CHANGED.equals(action)) {
            BluetoothDevice device = intent.getParcelableExtra(
                    BluetoothDevice.EXTRA_DEVICE, BluetoothDevice.class);
            boolean leaving = intent.getIntExtra(BluetoothProfile.EXTRA_STATE,
                    BluetoothProfile.STATE_CONNECTED) != BluetoothProfile.STATE_CONNECTED;
            if (device != null && !leaving && new EqStore(context).on(device.getAddress())) {
                EqService.start(context);
            }
            if (device != null && !leaving && A2DP_CHANGED.equals(action)) {
                NewPairs.connected(context, device);
            }
        }
        // Android allows starting this right after most of these, so it is a good moment to check.
        PlugService.sync(context);
        BudWidget.refresh(context, goAsync());
    }
}

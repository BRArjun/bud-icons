package app.budicons;

import android.bluetooth.BluetoothDevice;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/**
 * Starts the equalizer when a device that has one connects. Android sends these three to an app
 * that isn't running, and lets it start a service right after them.
 */
public final class EqReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context context, Intent intent) {
        String action = String.valueOf(intent.getAction());
        switch (action) {
            case Intent.ACTION_MY_PACKAGE_REPLACED:
                EqService.sync(context);
                break;
            case BluetoothDevice.ACTION_ACL_CONNECTED:
            case "android.bluetooth.a2dp.profile.action.CONNECTION_STATE_CHANGED":
                BluetoothDevice device = intent.getParcelableExtra(
                        BluetoothDevice.EXTRA_DEVICE, BluetoothDevice.class);
                boolean leaving = intent.getIntExtra(
                        android.bluetooth.BluetoothProfile.EXTRA_STATE,
                        android.bluetooth.BluetoothProfile.STATE_CONNECTED)
                        != android.bluetooth.BluetoothProfile.STATE_CONNECTED;
                if (device != null && !leaving
                        && new EqStore(context).on(device.getAddress())) {
                    EqService.start(context);
                }
                break;
            default:
                break;
        }
    }
}

package app.budicons;

import android.app.Activity;
import android.bluetooth.BluetoothDevice;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.os.Bundle;
import android.provider.Settings;

import java.util.List;

/** Has no screen of its own. Holding the tile lands here and goes on to the earbuds' Device details. */
public final class DetailsActivity extends Activity {
    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        if (state == null) {
            Buds.connected(this, this::open);
        }
    }

    private void open(List<BluetoothDevice> connected) {
        if (isFinishing()) {
            return;
        }
        BluetoothDevice device = EarTileService.pick(connected, new IconStore(this));
        try {
            startActivity(intent(this, device == null ? null : device.getAddress()));
        } catch (ActivityNotFoundException | SecurityException e) {
            startActivity(new Intent(Settings.ACTION_BLUETOOTH_SETTINGS));
        }
        finish();
    }

    /** Settings lets any app with the Nearby devices permission open Device details this way. */
    static Intent intent(android.content.Context context, String address) {
        if (!Buds.allowed(context)) {
            return new Intent(context, MainActivity.class);
        }
        if (address == null) {
            return new Intent(Settings.ACTION_BLUETOOTH_SETTINGS);
        }
        Bundle which = new Bundle();
        which.putString("device_address", address);
        return new Intent("com.android.settings.BLUETOOTH_DEVICE_DETAIL_SETTINGS")
                .setPackage("com.android.settings")
                .putExtra(":settings:show_fragment_args", which);
    }
}

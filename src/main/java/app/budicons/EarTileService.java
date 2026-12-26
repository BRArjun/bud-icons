package app.budicons;

import android.app.PendingIntent;
import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothDevice;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.graphics.Bitmap;
import android.graphics.drawable.Icon;
import android.os.Build;
import android.provider.Settings;
import android.service.quicksettings.Tile;
import android.service.quicksettings.TileService;

import java.util.List;

/**
 * The app's own tile: name, battery and icon of the connected earbuds. Needs no root. The smallest
 * tile shows no text, so with nothing connected it shows the Bluetooth sign and never earbuds.
 */
public final class EarTileService extends TileService {
    private static final String BATTERY_CHANGED =
            "android.bluetooth.device.action.BATTERY_LEVEL_CHANGED";
    private BroadcastReceiver receiver;

    @Override
    public void onStartListening() {
        super.onStartListening();
        stop();
        receiver = new BroadcastReceiver() {
            @Override
            public void onReceive(Context context, Intent intent) {
                refresh();
            }
        };
        IntentFilter filter = new IntentFilter();
        filter.addAction("android.bluetooth.a2dp.profile.action.CONNECTION_STATE_CHANGED");
        filter.addAction("android.bluetooth.headset.profile.action.CONNECTION_STATE_CHANGED");
        filter.addAction(BluetoothDevice.ACTION_ACL_DISCONNECTED);
        filter.addAction(BATTERY_CHANGED);
        filter.addAction(BluetoothAdapter.ACTION_STATE_CHANGED);
        registerReceiver(receiver, filter, Context.RECEIVER_EXPORTED);
        refresh();
    }

    @Override
    public void onStopListening() {
        stop();
        super.onStopListening();
    }

    @Override
    public void onDestroy() {
        stop();
        super.onDestroy();
    }

    private void stop() {
        if (receiver != null) {
            unregisterReceiver(receiver);
            receiver = null;
        }
    }

    private void refresh() {
        Buds.connected(this, this::show);
    }

    void show(List<BluetoothDevice> connected) {
        Tile tile = getQsTile();
        if (tile == null) {
            return;
        }
        BluetoothAdapter adapter = Buds.adapter(this);
        int state = adapter == null ? BluetoothAdapter.STATE_OFF : adapter.getState();
        IconStore store = new IconStore(this);
        BluetoothDevice device =
                state == BluetoothAdapter.STATE_ON ? pick(connected, store) : null;
        Icon icon;
        tile.setState(lit(state) ? Tile.STATE_ACTIVE : Tile.STATE_INACTIVE);
        if (device == null) {
            tile.setLabel(getString(R.string.tile_name));
            tile.setSubtitle(Buds.allowed(this) ? words(state) : "Tap to set up");
            icon = Icon.createWithResource(this, R.drawable.ic_bluetooth);
        } else {
            int battery = Buds.battery(device);
            Bitmap chosen = store.bitmap(device.getAddress());
            icon = chosen != null ? Icon.createWithBitmap(chosen)
                    : Icon.createWithResource(this, Shape.guess(device.getBluetoothClass(),
                            device.getName(), new LevelStore(this).read(device.getAddress())
                                    .separate).drawable);
            tile.setLabel(Buds.name(device));
            tile.setSubtitle(battery >= 0 ? battery + "% battery" : "Connected");
        }
        tile.setIcon(icon);
        tile.updateTile();
    }

    /** The tile is lit while Bluetooth is on, as Nothing's own is. */
    static boolean lit(int state) {
        return state == BluetoothAdapter.STATE_ON || state == BluetoothAdapter.STATE_TURNING_ON;
    }

    static String words(int state) {
        switch (state) {
            case BluetoothAdapter.STATE_ON:
                return "Not connected";
            case BluetoothAdapter.STATE_TURNING_ON:
                return "Turning on";
            case BluetoothAdapter.STATE_TURNING_OFF:
                return "Turning off";
            default:
                return "Bluetooth off";
        }
    }

    /** With several devices connected, one with a chosen icon goes first. */
    static BluetoothDevice pick(List<BluetoothDevice> connected, IconStore store) {
        for (BluetoothDevice device : connected) {
            if (store.has(device.getAddress())) {
                return device;
            }
        }
        return connected.isEmpty() ? null : connected.get(0);
    }

    /**
     * Switches Bluetooth. Android gives an app's tile one tap for the whole tile, so the text can't
     * do something else. Holding the tile opens Device details, see DetailsActivity.
     */
    @Override
    public void onClick() {
        super.onClick();
        if (!Buds.allowed(this)) {
            open(new Intent(this, MainActivity.class));
        } else if (!Buds.toggle(this)) {
            open(new Intent(Settings.ACTION_BLUETOOTH_SETTINGS));
        }
    }

    private void open(Intent intent) {
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        if (Build.VERSION.SDK_INT >= 34) {
            startActivityAndCollapse(
                    PendingIntent.getActivity(this, 0, intent, PendingIntent.FLAG_IMMUTABLE));
        } else {
            startActivityAndCollapse(intent);
        }
    }
}

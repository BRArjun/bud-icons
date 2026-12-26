package app.budicons;

import android.content.Context;
import android.graphics.drawable.Icon;
import android.media.AudioDeviceCallback;
import android.media.AudioDeviceInfo;
import android.media.AudioManager;
import android.os.Handler;
import android.os.Looper;
import android.service.quicksettings.Tile;
import android.service.quicksettings.TileService;

/**
 * The tile for wired headphones. It is only decoration: it lights up while something is plugged in,
 * and a tap does nothing. Holding it opens the sound settings, see DetailsActivity. Android wakes
 * it each time Quick Settings opens, so what you see there is always from now.
 */
public final class WiredTileService extends TileService {
    private AudioDeviceCallback listener;

    @Override
    public void onStartListening() {
        super.onStartListening();
        stop();
        listener = new AudioDeviceCallback() {
            @Override
            public void onAudioDevicesAdded(AudioDeviceInfo[] added) {
                show();
            }

            @Override
            public void onAudioDevicesRemoved(AudioDeviceInfo[] removed) {
                show();
            }
        };
        getSystemService(AudioManager.class)
                .registerAudioDeviceCallback(listener, new Handler(Looper.getMainLooper()));
        show();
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
        if (listener != null) {
            getSystemService(AudioManager.class).unregisterAudioDeviceCallback(listener);
            listener = null;
        }
    }

    private void show() {
        Tile tile = getQsTile();
        if (tile == null) {
            return;
        }
        boolean plugged = plugged(this);
        tile.setState(plugged ? Tile.STATE_ACTIVE : Tile.STATE_INACTIVE);
        tile.setLabel(getString(R.string.wired_name));
        tile.setSubtitle(plugged ? "Plugged in" : "Not plugged in");
        tile.setIcon(Icon.createWithResource(this, R.drawable.wired_earphones));
        tile.updateTile();
    }

    static boolean plugged(Context context) {
        for (AudioDeviceInfo device : context.getSystemService(AudioManager.class)
                .getDevices(AudioManager.GET_DEVICES_OUTPUTS)) {
            if (wired(device.getType())) {
                return true;
            }
        }
        return false;
    }

    /**
     * The round plug and USB-C. Many USB-C adapters only say that they are a USB sound device, so
     * that counts too, although a USB speaker says the same.
     */
    static boolean wired(int type) {
        return type == AudioDeviceInfo.TYPE_WIRED_HEADSET
                || type == AudioDeviceInfo.TYPE_WIRED_HEADPHONES
                || type == AudioDeviceInfo.TYPE_USB_HEADSET
                || type == AudioDeviceInfo.TYPE_USB_DEVICE;
    }
}

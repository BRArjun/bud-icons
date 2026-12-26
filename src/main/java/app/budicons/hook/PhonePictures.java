package app.budicons.hook;

import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothDevice;
import android.bluetooth.BluetoothManager;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.HandlerThread;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;

/**
 * Reads the pictures that the Device details screen shows, and hands them to the app. Android keeps
 * their addresses in its Bluetooth records, which only system apps may read, and the pictures
 * themselves belong to another app (usually Google Play services) that lets chosen system apps open
 * them. So this runs in System UI and in Settings, and whichever may open a picture delivers it.
 */
final class PhonePictures {
    /** BluetoothDevice.METADATA_MAIN_ICON, METADATA_UNTETHERED_LEFT_ICON, _RIGHT_ICON, _CASE_ICON. */
    private static final int MAIN = 5;
    private static final int LEFT = 7;
    private static final int RIGHT = 8;
    private static final int CASE = 9;
    private static final int LONGEST = 320;

    private static Handler worker;
    private static final Map<String, String> SENT = new HashMap<>();

    private PhonePictures() {}

    static synchronized void start(Context context) {
        if (worker != null || context == null) {
            return;
        }
        HandlerThread thread = new HandlerThread("BudIconsPictures");
        thread.start();
        worker = new Handler(thread.getLooper());
        IntentFilter filter = new IntentFilter("android.bluetooth.a2dp.profile.action.CONNECTION_STATE_CHANGED");
        filter.addAction(BluetoothAdapter.ACTION_STATE_CHANGED);
        context.registerReceiver(new BroadcastReceiver() {
            @Override
            public void onReceive(Context c, Intent intent) {
                // New earbuds get their pictures a little after they connect.
                worker.postDelayed(() -> sendAll(context), 5000);
            }
        }, filter, null, worker, Context.RECEIVER_EXPORTED);
        worker.post(() -> sendAll(context));
    }

    static void sendAll(Context context) {
        try {
            BluetoothManager manager = context.getSystemService(BluetoothManager.class);
            BluetoothAdapter adapter = manager == null ? null : manager.getAdapter();
            if (adapter == null || !adapter.isEnabled()) {
                return;
            }
            for (BluetoothDevice device : adapter.getBondedDevices()) {
                send(context, device);
            }
        } catch (Throwable t) {
            BudIconsHook.logOnce("pictures", "the phone's pictures can't be read here: " + t);
        }
    }

    private static void send(Context context, BluetoothDevice device) throws Exception {
        String left = record(device, LEFT);
        String right = record(device, RIGHT);
        String main = record(device, MAIN);
        String box = record(device, CASE);
        String all = left + " " + right + " " + main + " " + box;
        if (left == null && right == null && main == null
                || all.equals(SENT.get(device.getAddress()))) {
            return;
        }
        Bundle pictures = new Bundle();
        put(context, pictures, "left", left);
        put(context, pictures, "right", right);
        put(context, pictures, "main", main);
        put(context, pictures, "case", box);
        if (pictures.isEmpty()) {
            return;
        }
        String alias = device.getAlias();
        pictures.putString("name", alias != null ? alias : device.getName());
        if (context.getContentResolver().call(
                IconCache.URI, "phone-picture", device.getAddress(), pictures) != null) {
            SENT.put(device.getAddress(), all);
            BudIconsHook.log("the phone's own pictures handed over");
        }
    }

    /** One entry of Android's Bluetooth records. The method is there, but not in the public SDK. */
    private static String record(BluetoothDevice device, int key) throws Exception {
        byte[] value = (byte[]) BluetoothDevice.class.getMethod("getMetadata", int.class)
                .invoke(device, key);
        return value == null || value.length == 0 ? null
                : new String(value, StandardCharsets.UTF_8);
    }

    private static void put(Context context, Bundle pictures, String part, String address) {
        if (address == null) {
            return;
        }
        try (InputStream in = context.getContentResolver().openInputStream(Uri.parse(address))) {
            Bitmap bitmap = BitmapFactory.decodeStream(in);
            if (bitmap == null) {
                return;
            }
            int longest = Math.max(bitmap.getWidth(), bitmap.getHeight());
            if (longest > LONGEST) {
                bitmap = Bitmap.createScaledBitmap(bitmap,
                        Math.max(1, bitmap.getWidth() * LONGEST / longest),
                        Math.max(1, bitmap.getHeight() * LONGEST / longest), true);
            }
            ByteArrayOutputStream png = new ByteArrayOutputStream();
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, png);
            pictures.putByteArray(part, png.toByteArray());
        } catch (Exception e) {
            BudIconsHook.logOnce("open-" + part, part + " picture can't be opened here: " + e);
        }
    }
}

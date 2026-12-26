package app.budicons;

import android.Manifest;
import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothClass;
import android.bluetooth.BluetoothDevice;
import android.bluetooth.BluetoothManager;
import android.bluetooth.BluetoothProfile;
import android.content.Context;
import android.content.pm.PackageManager;
import android.os.Handler;
import android.os.Looper;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/** Small helpers over the public Bluetooth API. */
final class Buds {
    private static final int[] PROFILES = {
        BluetoothProfile.A2DP, BluetoothProfile.LE_AUDIO, BluetoothProfile.HEADSET
    };

    private Buds() {}

    static boolean allowed(Context context) {
        return context.checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT)
                == PackageManager.PERMISSION_GRANTED;
    }

    static BluetoothAdapter adapter(Context context) {
        BluetoothManager manager = context.getSystemService(BluetoothManager.class);
        return manager == null ? null : manager.getAdapter();
    }

    /**
     * Turns Bluetooth off or on. Android refuses this to apps built for Android 13 or later, which
     * is why the manifest targets 32. Returns false when the phone refuses.
     */
    @SuppressWarnings("deprecation")
    static boolean toggle(Context context) {
        BluetoothAdapter adapter = adapter(context);
        if (adapter == null) {
            return false;
        }
        try {
            switch (adapter.getState()) {
                case BluetoothAdapter.STATE_ON:
                    return adapter.disable();
                case BluetoothAdapter.STATE_OFF:
                    return adapter.enable();
                default:
                    return true; // Already switching.
            }
        } catch (SecurityException e) {
            return false;
        }
    }

    /** Paired devices that play sound. */
    static List<BluetoothDevice> paired(Context context) {
        List<BluetoothDevice> result = new ArrayList<>();
        BluetoothAdapter adapter = adapter(context);
        if (adapter == null || !allowed(context)) {
            return result;
        }
        for (BluetoothDevice device : adapter.getBondedDevices()) {
            BluetoothClass type = device.getBluetoothClass();
            int major = type == null
                    ? BluetoothClass.Device.Major.UNCATEGORIZED : type.getMajorDeviceClass();
            if (major == BluetoothClass.Device.Major.AUDIO_VIDEO
                    || major == BluetoothClass.Device.Major.UNCATEGORIZED) {
                result.add(device);
            }
        }
        return result;
    }

    /** The name the phone shows: the one you gave the earbuds, or their own. */
    static String name(BluetoothDevice device) {
        String alias = device.getAlias();
        if (alias != null && !alias.isEmpty()) {
            return alias;
        }
        String name = device.getName();
        return name != null ? name : device.getAddress();
    }

    static String nameOf(Context context, String address) {
        for (BluetoothDevice device : paired(context)) {
            if (address.equals(device.getAddress())) {
                return name(device);
            }
        }
        return null;
    }

    /** Battery in percent, or -1. The method is not in the public SDK, so a phone may refuse it. */
    static int battery(BluetoothDevice device) {
        try {
            return (Integer) BluetoothDevice.class.getMethod("getBatteryLevel").invoke(device);
        } catch (ReflectiveOperationException | RuntimeException e) {
            return -1;
        }
    }

    /** Asks each audio profile which devices are connected, then answers once on the main thread. */
    static void connected(Context context, Consumer<List<BluetoothDevice>> answer) {
        BluetoothAdapter adapter = adapter(context);
        Handler main = new Handler(Looper.getMainLooper());
        if (adapter == null || !allowed(context) || !adapter.isEnabled()) {
            main.post(() -> answer.accept(new ArrayList<>()));
            return;
        }
        new Query(adapter, main, answer).start(context);
    }

    private static final class Query {
        private final BluetoothAdapter adapter;
        private final Handler main;
        private final Consumer<List<BluetoothDevice>> answer;
        private final Map<String, BluetoothDevice> found = new LinkedHashMap<>();
        private int waiting = PROFILES.length;
        private boolean done;

        Query(BluetoothAdapter adapter, Handler main, Consumer<List<BluetoothDevice>> answer) {
            this.adapter = adapter;
            this.main = main;
            this.answer = answer;
        }

        void start(Context context) {
            Context app = context.getApplicationContext();
            for (int profile : PROFILES) {
                boolean asked = adapter.getProfileProxy(app, new BluetoothProfile.ServiceListener() {
                    @Override
                    public void onServiceConnected(int id, BluetoothProfile proxy) {
                        main.post(() -> {
                            for (BluetoothDevice device : proxy.getConnectedDevices()) {
                                found.putIfAbsent(device.getAddress(), device);
                            }
                            adapter.closeProfileProxy(id, proxy);
                            one();
                        });
                    }

                    @Override
                    public void onServiceDisconnected(int id) {}
                }, profile);
                if (!asked) {
                    main.post(this::one);
                }
            }
            // A profile the phone lacks may never answer.
            main.postDelayed(this::finish, 1500);
        }

        private void one() {
            if (--waiting == 0) {
                finish();
            }
        }

        private void finish() {
            if (!done) {
                done = true;
                // Bluetooth may have been switched off while the profiles were answering.
                answer.accept(adapter.isEnabled()
                        ? new ArrayList<>(found.values()) : new ArrayList<>());
            }
        }
    }
}

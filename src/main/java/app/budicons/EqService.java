package app.budicons;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.bluetooth.BluetoothDevice;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.graphics.drawable.Icon;
import android.media.AudioAttributes;
import android.media.AudioDeviceCallback;
import android.media.AudioDeviceInfo;
import android.media.AudioManager;
import android.media.AudioPlaybackConfiguration;
import android.media.audiofx.AudioEffect;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.IBinder;
import android.os.Looper;
import android.os.SystemClock;
import android.util.Log;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Keeps the equalizer on while a device that has one is connected, and only while music goes to
 * that device. Android drops an app's sound effects when the app is not running, so this has to be
 * a service with a notification. It stops by itself when the last such device disconnects.
 */
public final class EqService extends Service {
    /** What the equalizer is doing for one device, for the screen to show. */
    enum State { WAITING, ALL_SOUND, PLAYERS, TAKEN, REFUSED }

    /** Where sound goes. A stand-in replaces it in tests, which have no Bluetooth. */
    interface Outputs {
        /** Address of the Bluetooth device that music plays on now, or null. */
        String playing(Context context);

        /** Addresses of all connected Bluetooth devices that play music. */
        List<String> connected(Context context);
    }

    private static final String TAG = "BudIcons";
    private static final String CHANNEL = "eq";
    private static final String TURN_OFF = "app.budicons.EQ_OFF";
    private static final String ACTIVE_CHANGED =
            "android.bluetooth.a2dp.profile.action.ACTIVE_DEVICE_CHANGED";
    private static final String A2DP_CHANGED =
            "android.bluetooth.a2dp.profile.action.CONNECTION_STATE_CHANGED";
    /** A device counts as connected before its sound path is ready. */
    private static final long PATIENCE_MS = 20_000;
    /** Time for the phone to finish moving the sound to another device. */
    private static final long SETTLE_MS = 400;
    /** After a refusal, or after another app took over, the next change of playback tries again. */
    private static final long RETRY_MS = 5000;
    private static final int MOST_PLAYERS = 12;

    static Outputs outputs = new PhoneOutputs();
    private static volatile EqService running;
    private static volatile String shownFor;
    private static volatile State shown = State.WAITING;
    private static Runnable listener;

    private final Handler main = new Handler(Looper.getMainLooper());
    private HandlerThread thread;
    private Handler worker;
    private volatile int lastStart;
    private AudioManager audio;
    private EqStore store;
    private BroadcastReceiver receiver;
    private AudioDeviceCallback devices;
    private AudioManager.AudioPlaybackCallback playback;

    // Used on the worker thread only.
    private final Map<Integer, EqEffect> effects = new LinkedHashMap<>();
    private final List<Integer> players = new ArrayList<>();
    private String current;
    private boolean announced;
    private State state = State.WAITING;
    private long lastSeen;
    private long lastTry;

    private final Runnable check = this::check;
    private final Runnable attach = this::attach;

    /** Applies a changed setting now. Starts the service when it has something to do. */
    static void sync(Context context) {
        EqService service = running;
        if (service != null) {
            service.poke(0);
            return;
        }
        EqStore store = new EqStore(context);
        for (String address : outputs.connected(context)) {
            if (store.on(address)) {
                start(context);
                return;
            }
        }
    }

    /** From the background this works only right after a Bluetooth event or an app update. */
    static void start(Context context) {
        try {
            context.startForegroundService(new Intent(context, EqService.class));
        } catch (RuntimeException e) {
            Log.w(TAG, "The equalizer couldn't start", e);
        }
    }

    static State state(String address) {
        return address.equals(shownFor) ? shown : State.WAITING;
    }

    /** Runs on the main thread after each change of state. */
    static void listen(Runnable run) {
        listener = run;
    }

    @Override
    public void onCreate() {
        super.onCreate();
        audio = getSystemService(AudioManager.class);
        store = new EqStore(this);
        thread = new HandlerThread("equalizer");
        thread.start();
        worker = new Handler(thread.getLooper());
        lastSeen = SystemClock.elapsedRealtime();
        receiver = new BroadcastReceiver() {
            @Override
            public void onReceive(Context context, Intent intent) {
                received(intent);
            }
        };
        IntentFilter filter = new IntentFilter();
        filter.addAction(ACTIVE_CHANGED);
        filter.addAction(A2DP_CHANGED);
        filter.addAction(BluetoothDevice.ACTION_ACL_DISCONNECTED);
        filter.addAction(AudioEffect.ACTION_OPEN_AUDIO_EFFECT_CONTROL_SESSION);
        filter.addAction(AudioEffect.ACTION_CLOSE_AUDIO_EFFECT_CONTROL_SESSION);
        registerReceiver(receiver, filter, null, worker, Context.RECEIVER_EXPORTED);
        devices = new AudioDeviceCallback() {
            @Override
            public void onAudioDevicesAdded(AudioDeviceInfo[] added) {
                poke(100);
            }

            @Override
            public void onAudioDevicesRemoved(AudioDeviceInfo[] removed) {
                poke(0);
            }
        };
        audio.registerAudioDeviceCallback(devices, worker);
        playback = new AudioManager.AudioPlaybackCallback() {
            @Override
            public void onPlaybackConfigChanged(List<AudioPlaybackConfiguration> configs) {
                poke(100);
            }
        };
        audio.registerAudioPlaybackCallback(playback, worker);
        running = this;
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int id) {
        if (intent != null && TURN_OFF.equals(intent.getAction())) {
            String address = shownFor;
            if (address != null) {
                store.setOn(address, false);
                BudWidget.refresh(this);
            }
            tell();
            poke(0);
            return START_NOT_STICKY;
        }
        try {
            startForeground(1, notification());
        } catch (RuntimeException e) {
            // Android restarted the service at a moment when it may not show itself.
            Log.w(TAG, "The equalizer couldn't start", e);
            stopSelf();
            return START_NOT_STICKY;
        }
        lastStart = id;
        worker.post(() -> lastSeen = SystemClock.elapsedRealtime());
        poke(0);
        return START_STICKY;
    }

    @Override
    public void onDestroy() {
        running = null;
        unregisterReceiver(receiver);
        audio.unregisterAudioDeviceCallback(devices);
        audio.unregisterAudioPlaybackCallback(playback);
        worker.removeCallbacksAndMessages(null);
        worker.post(() -> {
            release();
            show(null, State.WAITING);
            thread.quit();
        });
        super.onDestroy();
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

    private void poke(long delay) {
        worker.removeCallbacks(check);
        worker.postDelayed(check, delay);
    }

    private void received(Intent intent) {
        String action = intent.getAction();
        boolean open = AudioEffect.ACTION_OPEN_AUDIO_EFFECT_CONTROL_SESSION.equals(action);
        if (!open && !AudioEffect.ACTION_CLOSE_AUDIO_EFFECT_CONTROL_SESSION.equals(action)) {
            poke(0);
            return;
        }
        // Any app can send these two, so the number is checked and the list is kept short.
        Integer session = intent.getIntExtra(AudioEffect.EXTRA_AUDIO_SESSION, 0);
        if (session <= 0) {
            return;
        }
        players.remove(session);
        if (open) {
            players.add(session);
            if (players.size() > MOST_PLAYERS) {
                drop(players.remove(0));
            }
        } else {
            drop(session);
        }
        if (announced && current != null) {
            attachPlayers();
        }
    }

    /** Looks at where music goes now and brings the engine in line with it. */
    private void check() {
        String playing = outputs.playing(this);
        String wanted = store.on(playing) ? playing : null;
        boolean again = wanted != null && (announced != store.announcedOnly()
                || (state == State.TAKEN || state == State.REFUSED)
                        && SystemClock.elapsedRealtime() - lastTry > RETRY_MS);
        if (!Objects.equals(wanted, current) || again) {
            // Off at once, so that another output never plays with this device's curve.
            release();
            current = wanted;
            if (wanted != null) {
                announced = store.announcedOnly();
                worker.postDelayed(attach, SETTLE_MS);
            }
        } else if (current != null) {
            hear(store.gains(current));
        }
        stay();
    }

    /**
     * Stops the service once no device with an equalizer is connected. Right after a start it
     * waits a little for the device.
     */
    private void stay() {
        long now = SystemClock.elapsedRealtime();
        boolean needed = false;
        for (String address : outputs.connected(this)) {
            needed |= store.on(address);
        }
        if (needed) {
            lastSeen = now;
        } else if (now - lastSeen >= PATIENCE_MS) {
            // Does nothing if another start came in meanwhile.
            int start = lastStart;
            main.post(() -> stopSelfResult(start));
        } else {
            worker.removeCallbacks(check);
            worker.postDelayed(check, PATIENCE_MS - (now - lastSeen) + 50);
        }
    }

    private void attach() {
        lastTry = SystemClock.elapsedRealtime();
        if (announced) {
            show(current, State.PLAYERS);
            attachPlayers();
            return;
        }
        try {
            effects.put(0, new EqEffect(0, store.gains(current)));
            show(current, State.ALL_SOUND);
        } catch (RuntimeException e) {
            Log.w(TAG, "The phone refused an equalizer for all sound", e);
            show(current, State.REFUSED);
        }
    }

    private void attachPlayers() {
        for (Integer session : players) {
            if (!effects.containsKey(session)) {
                try {
                    effects.put(session, new EqEffect(session, store.gains(current)));
                } catch (RuntimeException e) {
                    Log.w(TAG, "No equalizer for player " + session, e);
                }
            }
        }
    }

    private void hear(float[] gains) {
        boolean lost = false;
        for (EqEffect effect : effects.values()) {
            try {
                effect.set(gains);
                lost |= !effect.working();
            } catch (RuntimeException e) {
                Log.w(TAG, "The equalizer didn't take a change", e);
                lost = true;
            }
        }
        if (!effects.isEmpty()) {
            show(current, lost ? State.TAKEN : announced ? State.PLAYERS : State.ALL_SOUND);
        }
    }

    private void drop(Integer session) {
        EqEffect effect = effects.remove(session);
        if (effect != null) {
            effect.release();
        }
    }

    private void release() {
        worker.removeCallbacks(attach);
        for (EqEffect effect : effects.values()) {
            effect.release();
        }
        effects.clear();
        current = null;
        show(null, State.WAITING);
    }

    private void show(String address, State now) {
        state = now;
        boolean changed = now != shown || !Objects.equals(address, shownFor);
        if (running != null && running != this) {
            return; // A newer service already speaks for the equalizer.
        }
        shown = now;
        shownFor = address;
        if (changed) {
            main.post(() -> {
                tell();
                if (running == this) {
                    getSystemService(NotificationManager.class).notify(1, notification());
                }
            });
        }
    }

    private static void tell() {
        if (listener != null) {
            listener.run();
        }
    }

    private Notification notification() {
        NotificationManager manager = getSystemService(NotificationManager.class);
        manager.createNotificationChannel(new NotificationChannel(
                CHANNEL, "Equalizer", NotificationManager.IMPORTANCE_LOW));
        String address = shownFor;
        String name = address == null ? null : Buds.nameOf(this, address);
        Notification.Builder builder = new Notification.Builder(this, CHANNEL)
                .setSmallIcon(R.drawable.bud_tips)
                .setContentTitle(address == null ? "Equalizer is waiting"
                        : "Equalizer on for " + (name == null ? "your earbuds" : name))
                .setContentText(address == null ? "It starts when music goes to your earbuds."
                        : "Tap to change it.")
                .setOngoing(true)
                .setContentIntent(PendingIntent.getActivity(this, 0,
                        new Intent(this, MainActivity.class), PendingIntent.FLAG_IMMUTABLE));
        if (address != null) {
            builder.addAction(new Notification.Action.Builder(
                    Icon.createWithResource(this, R.drawable.bud_tips), "Turn off",
                    PendingIntent.getService(this, 1,
                            new Intent(this, EqService.class).setAction(TURN_OFF),
                            PendingIntent.FLAG_IMMUTABLE)).build());
        }
        return builder.build();
    }

    /** Reads the outputs from Android's audio service. */
    private static final class PhoneOutputs implements Outputs {
        private static final AudioAttributes MUSIC = new AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_MEDIA).build();

        @Override
        public String playing(Context context) {
            List<String> found = addresses(context, context.getSystemService(AudioManager.class)
                    .getAudioDevicesForAttributes(MUSIC));
            return found.isEmpty() ? null : found.get(0);
        }

        @Override
        public List<String> connected(Context context) {
            return addresses(context, List.of(context.getSystemService(AudioManager.class)
                    .getDevices(AudioManager.GET_DEVICES_OUTPUTS)));
        }

        private static List<String> addresses(Context context, List<AudioDeviceInfo> devices) {
            List<String> result = new ArrayList<>();
            for (AudioDeviceInfo device : devices) {
                switch (device.getType()) {
                    case AudioDeviceInfo.TYPE_BLUETOOTH_A2DP:
                    case AudioDeviceInfo.TYPE_BLE_HEADSET:
                    case AudioDeviceInfo.TYPE_BLE_SPEAKER:
                        String address = paired(context, device);
                        if (address != null) {
                            result.add(address);
                        }
                        break;
                    default:
                        break;
                }
            }
            return result;
        }

        /**
         * The paired device behind an output. Android can hide the first four parts of an address
         * ("XX:XX:XX:XX:12:34"), and with LE Audio it can name one earbud where the list of
         * paired devices has the other, so the ending and the name count too.
         */
        private static String paired(Context context, AudioDeviceInfo output) {
            String address = output.getAddress();
            String name = String.valueOf(output.getProductName());
            String byEnding = null;
            String byName = null;
            for (BluetoothDevice device : Buds.paired(context)) {
                String known = device.getAddress();
                if (known.equalsIgnoreCase(address)) {
                    return known;
                }
                if (address.startsWith("XX:") && address.length() == known.length()
                        && known.regionMatches(true, 12, address, 12, 5)) {
                    byEnding = known;
                }
                if (name.equals(Buds.name(device)) || name.equals(device.getName())) {
                    byName = known;
                }
            }
            return byEnding != null ? byEnding : byName;
        }
    }
}

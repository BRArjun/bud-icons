package app.budicons;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.drawable.Icon;
import android.media.AudioDeviceCallback;
import android.media.AudioDeviceInfo;
import android.media.AudioManager;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.util.Log;

/**
 * Lets the wired widget follow the plug. Android tells only running apps when a plug goes in or
 * out, so this keeps the app running, which takes a notification. It sleeps until Android calls,
 * and runs only while a wired widget is on the home screen and its switch in the app is on.
 */
public final class PlugService extends Service {
    private static final String TAG = "BudIcons";
    private static final String CHANNEL = "plug";
    private static final String TURN_OFF = "app.budicons.PLUG_OFF";
    private static PlugService running;

    private AudioDeviceCallback listener;
    private boolean plugged;

    private static SharedPreferences prefs(Context context) {
        return context.getSharedPreferences("plug", Context.MODE_PRIVATE);
    }

    static boolean on(Context context) {
        return prefs(context).getBoolean("follow", true);
    }

    static void setOn(Context context, boolean on) {
        prefs(context).edit().putBoolean("follow", on).apply();
        sync(context);
    }

    /** Whether something is plugged in, or null when nobody is watching the plug. */
    static Boolean plugged(Context context) {
        return running == null ? null : WiredTileService.plugged(context);
    }

    /**
     * Starts or stops the service, whichever is due. From the background Android allows a start
     * only at some moments, such as after a restart, an update or a Bluetooth connection.
     */
    static void sync(Context context) {
        boolean wanted = on(context) && WiredWidget.placed(context);
        Intent service = new Intent(context, PlugService.class);
        if (!wanted) {
            context.stopService(service);
        } else if (running == null) {
            try {
                context.startForegroundService(service);
            } catch (RuntimeException e) {
                Log.i(TAG, "The plug can't be watched yet: " + e.getMessage());
            }
        }
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int id) {
        if (intent != null && TURN_OFF.equals(intent.getAction())) {
            setOn(this, false);
            return START_NOT_STICKY;
        }
        try {
            startForeground(4, notification());
        } catch (RuntimeException e) {
            // Android restarted the service at a moment when it may not show itself.
            Log.w(TAG, "The plug can't be watched", e);
            stopSelf();
            return START_NOT_STICKY;
        }
        if (listener == null) {
            running = this;
            plugged = WiredTileService.plugged(this);
            WiredWidget.refresh(this);
            listener = new AudioDeviceCallback() {
                @Override
                public void onAudioDevicesAdded(AudioDeviceInfo[] added) {
                    look();
                }

                @Override
                public void onAudioDevicesRemoved(AudioDeviceInfo[] removed) {
                    look();
                }
            };
            getSystemService(AudioManager.class)
                    .registerAudioDeviceCallback(listener, new Handler(Looper.getMainLooper()));
        }
        return START_STICKY;
    }

    private void look() {
        boolean now = WiredTileService.plugged(this);
        if (now != plugged) {
            plugged = now;
            WiredWidget.refresh(this);
        }
    }

    @Override
    public void onDestroy() {
        if (listener != null) {
            getSystemService(AudioManager.class).unregisterAudioDeviceCallback(listener);
            running = null;
            WiredWidget.refresh(this);
        }
        super.onDestroy();
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

    private Notification notification() {
        getSystemService(NotificationManager.class).createNotificationChannel(
                new NotificationChannel(CHANNEL, "Wired headphones widget",
                        NotificationManager.IMPORTANCE_MIN));
        String words = "Lets the widget show when headphones are plugged in. You can hide this "
                + "notification: hold it and switch it off.";
        return new Notification.Builder(this, CHANNEL)
                .setSmallIcon(R.drawable.wired_earphones)
                .setContentTitle("Watching the headphone plug")
                .setContentText(words)
                .setStyle(new Notification.BigTextStyle().bigText(words))
                .setShowWhen(false)
                .setContentIntent(PendingIntent.getActivity(this, 14,
                        new Intent(this, MainActivity.class), PendingIntent.FLAG_IMMUTABLE))
                .addAction(new Notification.Action.Builder(
                        Icon.createWithResource(this, R.drawable.wired_earphones), "Stop watching",
                        PendingIntent.getService(this, 15,
                                new Intent(this, PlugService.class).setAction(TURN_OFF),
                                PendingIntent.FLAG_IMMUTABLE)).build())
                .build();
    }
}

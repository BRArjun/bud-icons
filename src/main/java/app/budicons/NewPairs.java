package app.budicons;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.bluetooth.BluetoothClass;
import android.bluetooth.BluetoothDevice;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.net.Uri;

/**
 * Offers to get the picture when earbuds without one connect. Off until you turn it on, and each
 * pair is offered once.
 */
final class NewPairs {
    private static final String CHANNEL = "new";
    private static final int ID = 3;

    private NewPairs() {}

    private static SharedPreferences prefs(Context context) {
        return context.getSharedPreferences("pictures", Context.MODE_PRIVATE);
    }

    static boolean on(Context context) {
        return prefs(context).getBoolean("offer", false);
    }

    static void setOn(Context context, boolean on) {
        prefs(context).edit().putBoolean("offer", on).apply();
        if (on) {
            createChannel(context);
        }
    }

    /** True once you have read what sharing the screen is for. */
    static boolean explained(Context context) {
        return prefs(context).getBoolean("explained", false);
    }

    static void setExplained(Context context) {
        prefs(context).edit().putBoolean("explained", true).apply();
    }

    private static void createChannel(Context context) {
        NotificationChannel channel = new NotificationChannel(
                CHANNEL, "Pictures for new earbuds", NotificationManager.IMPORTANCE_HIGH);
        channel.setDescription("Offers to get the picture when new earbuds connect");
        channel.setSound(null, null);
        channel.enableVibration(false);
        context.getSystemService(NotificationManager.class).createNotificationChannel(channel);
    }

    static void connected(Context context, BluetoothDevice device) {
        String address = device.getAddress();
        if (!on(context) || !Buds.allowed(context) || !worn(device.getBluetoothClass())
                || prefs(context).getBoolean("offered." + address, false)
                || new IconStore(context).decided(address)
                || !PictureService.mayNotify(context)) {
            return;
        }
        createChannel(context);
        // The address is in the data as well, so that two pairs get two different intents.
        Intent open = PictureActivity.intent(context, address, true)
                .setData(Uri.fromParts("pair", address, null))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        String words = "Tap to get their picture for the tile. Android asks to share the screen "
                + "for a few seconds.";
        context.getSystemService(NotificationManager.class).notify(address, ID,
                new Notification.Builder(context, CHANNEL)
                        .setSmallIcon(R.drawable.bud_tips)
                        .setContentTitle("New earbuds: " + Buds.name(device))
                        .setContentText(words)
                        .setStyle(new Notification.BigTextStyle().bigText(words))
                        .setAutoCancel(true)
                        .setContentIntent(PendingIntent.getActivity(
                                context, 0, open, PendingIntent.FLAG_IMMUTABLE))
                        .build());
        prefs(context).edit().putBoolean("offered." + address, true).apply();
    }

    /** Called when a pair gets an icon some other way. */
    static void withdraw(Context context, String address) {
        context.getSystemService(NotificationManager.class).cancel(address, ID);
    }

    /** Headphones and earbuds. Not a car or a speaker, which have no two buds to show. */
    private static boolean worn(BluetoothClass type) {
        switch (type == null ? 0 : type.getDeviceClass()) {
            case BluetoothClass.Device.AUDIO_VIDEO_WEARABLE_HEADSET:
            case BluetoothClass.Device.AUDIO_VIDEO_HEADPHONES:
            case BluetoothClass.Device.AUDIO_VIDEO_PORTABLE_AUDIO:
            case BluetoothClass.Device.AUDIO_VIDEO_UNCATEGORIZED:
                return true;
            default:
                return false;
        }
    }
}

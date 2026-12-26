package app.budicons;

import android.content.ContentProvider;
import android.content.ContentValues;
import android.content.Context;
import android.content.SharedPreferences;
import android.database.Cursor;
import android.net.Uri;
import android.os.Binder;
import android.os.Bundle;
import android.os.SystemClock;

import java.io.IOException;
import java.util.List;

/**
 * The bridge to the module on a rooted phone. Gives the icons to System UI, and takes in the
 * pictures that System UI or Settings may read and this app may not. Refuses everyone else.
 */
public final class IconProvider extends ContentProvider {
    static final Uri URI = Uri.parse("content://app.budicons.icons");
    static final String SYSTEM_UI = "com.android.systemui";
    static final String SETTINGS = "com.android.settings";

    /** When System UI last asked since the phone started, or 0. The sign that the module works. */
    static long lastAsked(Context context) {
        long asked = status(context).getLong("asked", 0);
        long started = System.currentTimeMillis() - SystemClock.elapsedRealtime();
        return asked >= started ? asked : 0;
    }

    private static SharedPreferences status(Context context) {
        return context.getSharedPreferences("status", Context.MODE_PRIVATE);
    }

    @Override
    public boolean onCreate() {
        return true;
    }

    @Override
    public Bundle call(String method, String arg, Bundle extras) {
        // getCallingPackage() is checked by the system against the caller's uid.
        return answer(getCallingPackage(), method, arg, extras);
    }

    Bundle answer(String caller, String method, String arg, Bundle extras) {
        if ("phone-picture".equals(method)
                && (SYSTEM_UI.equals(caller) || SETTINGS.equals(caller))) {
            return takePhonePicture(arg, extras);
        }
        if (!SYSTEM_UI.equals(caller)) {
            throw new SecurityException("Only System UI may read the icons");
        }
        if (!"icons".equals(method)) {
            return null;
        }
        status(getContext()).edit().putLong("asked", System.currentTimeMillis()).apply();
        long identity = Binder.clearCallingIdentity();
        try {
            return toBundle(new IconStore(getContext()).entries());
        } finally {
            Binder.restoreCallingIdentity(identity);
        }
    }

    private Bundle takePhonePicture(String address, Bundle extras) {
        if (address == null || !address.matches("([0-9A-F]{2}:){5}[0-9A-F]{2}") || extras == null) {
            return null;
        }
        long identity = Binder.clearCallingIdentity();
        try {
            new IconStore(getContext()).setPhonePicture(address, extras.getString("name", ""),
                    extras.getByteArray("left"), extras.getByteArray("right"),
                    extras.getByteArray("main"), extras.getByteArray("case"));
            return new Bundle();
        } catch (IOException e) {
            return null;
        } finally {
            Binder.restoreCallingIdentity(identity);
        }
    }

    static Bundle toBundle(List<IconStore.Entry> entries) {
        Bundle reply = new Bundle();
        reply.putInt("count", entries.size());
        for (int i = 0; i < entries.size(); i++) {
            IconStore.Entry entry = entries.get(i);
            reply.putString("address" + i, entry.address);
            reply.putString("name" + i, entry.name);
            reply.putByteArray("png" + i, entry.png);
            reply.putBoolean("color" + i, entry.color);
        }
        return reply;
    }

    @Override
    public Cursor query(Uri uri, String[] projection, String selection, String[] args, String sort) {
        return null;
    }

    @Override
    public String getType(Uri uri) {
        return null;
    }

    @Override
    public Uri insert(Uri uri, ContentValues values) {
        return null;
    }

    @Override
    public int delete(Uri uri, String selection, String[] args) {
        return 0;
    }

    @Override
    public int update(Uri uri, ContentValues values, String selection, String[] args) {
        return 0;
    }
}

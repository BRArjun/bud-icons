package app.budicons.hook;

import android.content.Context;
import android.content.res.Resources;
import android.database.ContentObserver;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Drawable;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

/** The chosen icons, held inside System UI. Loaded off the main thread, reloaded when you change one. */
final class IconCache {
    static final Uri URI = Uri.parse("content://app.budicons.icons");
    private static final long RETRY_MS = 5000;

    /** One icon. The same object is reused, so System UI does not see a change on every refresh. */
    static final class Entry {
        final Bitmap bitmap;
        /** A picture in its own colours rather than an icon to recolour. */
        final boolean color;
        /** Built once by StatePatcher from System UI's own icon class. */
        volatile Object tileIcon;

        Entry(Bitmap bitmap, boolean color) {
            this.bitmap = bitmap;
            this.color = color;
        }

        Drawable drawable(Resources resources) {
            return color ? new PhotoDrawable(resources, bitmap) : new BudDrawable(resources, bitmap);
        }
    }

    /** Lets the view code recognise a drawable that this module placed. */
    interface Placed {
        Bitmap source();
    }

    /** An icon in one colour, recoloured by System UI like its own. */
    static final class BudDrawable extends BitmapDrawable implements Placed {
        private final Bitmap source;

        BudDrawable(Resources resources, Bitmap bitmap) {
            super(resources, bitmap);
            source = bitmap;
        }

        @Override
        public Bitmap source() {
            return source;
        }
    }

    private volatile Map<String, Entry> byAddress = Collections.emptyMap();
    private volatile Map<String, Entry> byName = Collections.emptyMap();
    private boolean loaded;
    private boolean loading;
    private boolean observing;
    private long lastTry = -RETRY_MS;

    Entry forAddress(String address) {
        return address == null ? null : byAddress.get(address);
    }

    Entry forName(CharSequence name) {
        return name == null ? null : byName.get(name.toString().trim());
    }

    boolean isEmpty() {
        return byAddress.isEmpty();
    }

    Map<String, Entry> names() {
        return byName;
    }

    /** Starts a load if none has worked yet. Cheap to call often. */
    synchronized void ensure(Context context) {
        long now = SystemClock.elapsedRealtime();
        if (context == null || loaded || loading || now - lastTry < RETRY_MS) {
            return;
        }
        load(context, now);
    }

    private synchronized void load(Context context, long now) {
        loading = true;
        lastTry = now;
        new Thread(() -> {
            boolean ok = false;
            try {
                // Fails while the phone is still locked after a restart, or if the app was removed.
                Bundle reply = context.getContentResolver().call(URI, "icons", null, null);
                if (reply != null) {
                    accept(reply);
                    ok = true;
                }
                observe(context);
                PhonePictures.start(context);
            } catch (Throwable t) {
                BudIconsHook.logOnce("load", "icons not available yet: " + t);
            } finally {
                synchronized (this) {
                    loading = false;
                    loaded = ok;
                }
            }
        }, "BudIcons").start();
    }

    void accept(Bundle reply) {
        Map<String, Entry> addresses = new HashMap<>();
        Map<String, Entry> names = new HashMap<>();
        int count = reply.getInt("count");
        for (int i = 0; i < count; i++) {
            byte[] png = reply.getByteArray("png" + i);
            String address = reply.getString("address" + i);
            String name = reply.getString("name" + i);
            Bitmap bitmap = png == null ? null : BitmapFactory.decodeByteArray(png, 0, png.length);
            if (bitmap == null || address == null) {
                continue;
            }
            // The picture stands for a 24dp icon, the size of System UI's own.
            bitmap.setDensity(bitmap.getWidth() * 160 / 24);
            Entry entry = new Entry(bitmap, reply.getBoolean("color" + i));
            addresses.put(address, entry);
            if (name != null && !name.trim().isEmpty()) {
                names.put(name.trim(), entry);
            }
        }
        byAddress = addresses;
        byName = names;
        BudIconsHook.log("loaded " + addresses.size() + " icon(s)");
    }

    private void observe(Context context) {
        synchronized (this) {
            if (observing) {
                return;
            }
        }
        context.getContentResolver().registerContentObserver(URI, true,
                new ContentObserver(new Handler(Looper.getMainLooper())) {
                    @Override
                    public void onChange(boolean self) {
                        load(context, SystemClock.elapsedRealtime());
                    }
                });
        synchronized (this) {
            observing = true;
        }
    }
}

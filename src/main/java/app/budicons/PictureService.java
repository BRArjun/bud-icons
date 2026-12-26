package app.budicons;

import android.app.Activity;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.hardware.display.DisplayManager;
import android.hardware.display.VirtualDisplay;
import android.media.Image;
import android.media.ImageReader;
import android.media.projection.MediaProjection;
import android.media.projection.MediaProjectionManager;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.IBinder;
import android.os.Looper;
import android.os.SystemClock;
import android.util.Log;
import android.view.WindowManager;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.util.List;

/**
 * Looks at the shared screen until it shows the pictures of two buds, saves those and ends the
 * share. The screen itself is held in memory only. Android allows a share only while a service with
 * a notification runs.
 */
public final class PictureService extends Service {
    private static final String TAG = "BudIcons";
    private static final String CHANNEL = "picture";
    /** The share ends after this, found or not. */
    private static final long LONGEST_MS = 20000;
    /** The page has to stand still this long, so that it is not caught while its pictures load. */
    private static final long STILL_MS = 400;

    /** One pair and what to do as the work goes on. Called on the main thread. */
    abstract static class Job {
        final String address;
        final String name;
        final int result;
        final Intent data;

        Job(String address, String name, int result, Intent data) {
            this.address = address;
            this.name = name;
            this.result = result;
            this.data = data;
        }

        /** The screen is shared now, time to open the page. */
        abstract void ready();

        abstract void ended(boolean found);
    }

    // Main thread only.
    private static Job job;
    private static PictureService running;

    private final Handler main = new Handler(Looper.getMainLooper());
    private MediaProjection share;
    private VirtualDisplay display;
    private Watcher watcher;

    static void start(Activity activity, Job next) {
        cancel(job);
        job = next;
        try {
            activity.startForegroundService(new Intent(activity, PictureService.class));
        } catch (RuntimeException e) {
            Log.w(TAG, "The screen can't be shared now", e);
            job = null;
            next.ended(false);
        }
    }

    /** Ends the share at once, without telling the job. */
    static void cancel(Job which) {
        if (which == null || which != job) {
            return;
        }
        job = null;
        if (running != null) {
            running.close();
        }
    }

    /** True when this call made the channel. */
    static boolean createChannel(Context context) {
        NotificationManager manager = context.getSystemService(NotificationManager.class);
        boolean first = manager.getNotificationChannel(CHANNEL) == null;
        manager.createNotificationChannel(new NotificationChannel(
                CHANNEL, "Getting a picture", NotificationManager.IMPORTANCE_LOW));
        return first;
    }

    static boolean mayNotify(Context context) {
        return context.getSystemService(NotificationManager.class).areNotificationsEnabled();
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int id) {
        createChannel(this);
        try {
            startForeground(2, new Notification.Builder(this, CHANNEL)
                    .setSmallIcon(R.drawable.bud_tips)
                    .setContentTitle("Getting the picture of your earbuds")
                    .setContentText("The screen is shared for a few seconds. Nothing leaves the phone.")
                    .build(), ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION);
            if (job == null) {
                stopSelf();
            } else if (share == null) {
                running = this;
                begin();
            }
        } catch (RuntimeException e) {
            Log.w(TAG, "The screen can't be shared", e);
            finish(false);
        }
        return START_NOT_STICKY;
    }

    private void begin() {
        MediaProjection mine = getSystemService(MediaProjectionManager.class)
                .getMediaProjection(job.result, job.data);
        share = mine;
        mine.registerCallback(new MediaProjection.Callback() {
            @Override
            public void onStop() {
                if (share == mine) {
                    finish(false); // You ended it from the notification or locked the phone.
                }
            }
        }, main);
        Rect size = getSystemService(WindowManager.class).getMaximumWindowMetrics().getBounds();
        watcher = new Watcher(job, size.width(), size.height());
        display = mine.createVirtualDisplay("Device details", size.width(), size.height(),
                getResources().getConfiguration().densityDpi,
                DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR, watcher.reader.getSurface(),
                null, null);
        main.postDelayed(() -> finish(false), LONGEST_MS);
        job.ready();
    }

    /** Reads the shared screen on a thread of its own. One for each share. */
    private final class Watcher {
        private final Job mine;
        private final HandlerThread thread = new HandlerThread("picture");
        private final Handler worker;
        final ImageReader reader;
        private final Runnable look = this::look;
        private final long started = SystemClock.uptimeMillis();
        /** The newest frame. Copied only when it is looked at, because a clock may bring many. */
        private Image latest;
        private List<Cutout.Pic> matched;
        private long lastLook = started;
        private int looks;
        private volatile boolean done;

        Watcher(Job mine, int width, int height) {
            this.mine = mine;
            thread.start();
            worker = new Handler(thread.getLooper());
            reader = ImageReader.newInstance(width, height, PixelFormat.RGBA_8888, 3);
            reader.setOnImageAvailableListener(this::take, worker);
        }

        /** Android sends a picture only when something on the screen changed. */
        private void take(ImageReader from) {
            if (done) {
                return;
            }
            Image image = from.acquireLatestImage();
            if (image == null) {
                return;
            }
            if (latest != null) {
                latest.close();
            }
            latest = image;
            // Once the screen is still, or now and then while something keeps moving.
            boolean overdue = SystemClock.uptimeMillis() - lastLook > 2 * STILL_MS;
            worker.removeCallbacks(look);
            worker.postDelayed(look, overdue ? 0 : STILL_MS);
        }

        private void look() {
            if (done || latest == null) {
                return;
            }
            looks++;
            List<Cutout.Pic> buds = Cutout.complete(pic(latest));
            lastLook = SystemClock.uptimeMillis();
            List<Cutout.Pic> before = matched;
            matched = buds.isEmpty() ? null : buds;
            if (matched == null) {
                return;
            }
            if (before == null || !alike(before, matched)) {
                worker.removeCallbacks(look);
                worker.postDelayed(look, STILL_MS);
                return;
            }
            Log.i(TAG, "Found the buds after " + looks + " looks and "
                    + (SystemClock.uptimeMillis() - started) + " ms");
            boolean saved = save(matched);
            main.post(() -> {
                if (job == mine) {
                    PictureService.this.finish(saved);
                }
            });
        }

        private boolean alike(List<Cutout.Pic> a, List<Cutout.Pic> b) {
            boolean alike = a.size() == b.size();
            for (int i = 0; alike && i < a.size(); i++) {
                alike = Cutout.alike(a.get(i), b.get(i));
            }
            return alike;
        }

        private boolean save(List<Cutout.Pic> buds) {
            if (done) {
                return false;
            }
            done = true;
            try {
                new IconStore(PictureService.this).setBuds(mine.address, mine.name, buds);
                return true;
            } catch (IOException | RuntimeException e) {
                Log.w(TAG, "The picture couldn't be saved", e);
                return false;
            }
        }

        void close() {
            done = true;
            worker.removeCallbacksAndMessages(null);
            worker.post(() -> {
                Log.i(TAG, "Stopped after " + looks + " looks");
                if (latest != null) {
                    latest.close();
                    latest = null;
                }
                reader.close();
                thread.quit();
            });
        }
    }

    /** The upper two thirds of the screen, where Device details shows the pictures. */
    private static Cutout.Pic pic(Image image) {
        Image.Plane plane = image.getPlanes()[0];
        ByteBuffer bytes = plane.getBuffer();
        int w = image.getWidth();
        int h = image.getHeight() > w ? image.getHeight() * 2 / 3 : image.getHeight();
        int[] px = new int[w * h];
        byte[] row = new byte[w * 4];
        for (int y = 0; y < h; y++) {
            bytes.position(y * plane.getRowStride());
            bytes.get(row);
            for (int x = 0, i = 0; x < w; x++, i += 4) {
                px[y * w + x] = 0xFF000000 | (row[i] & 255) << 16 | (row[i + 1] & 255) << 8
                        | row[i + 2] & 255;
            }
        }
        return new Cutout.Pic(w, h, px);
    }

    private void finish(boolean found) {
        Job current = job;
        job = null;
        close();
        if (current != null) {
            current.ended(found);
        }
    }

    private void close() {
        running = null;
        main.removeCallbacksAndMessages(null);
        MediaProjection ending = share;
        share = null;
        if (ending != null) {
            ending.stop();
        }
        if (display != null) {
            display.release();
            display = null;
        }
        if (watcher != null) {
            watcher.close();
            watcher = null;
        }
        stopForeground(STOP_FOREGROUND_REMOVE);
        stopSelf();
    }

    @Override
    public void onDestroy() {
        if (running == this) {
            finish(false);
        }
        super.onDestroy();
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }
}

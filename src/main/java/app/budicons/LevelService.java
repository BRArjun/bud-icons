package app.budicons;

import android.app.job.JobInfo;
import android.app.job.JobParameters;
import android.app.job.JobScheduler;
import android.app.job.JobService;
import android.bluetooth.BluetoothDevice;
import android.bluetooth.BluetoothSocket;
import android.content.ComponentName;
import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.os.ParcelUuid;
import android.util.Log;

import java.io.IOException;
import java.util.Locale;
import java.util.UUID;

/**
 * Asks the connected earbuds for the battery of each bud and the case, for a second or two at a
 * time. They talk to one app at a time, so it closes the connection right after the answer, and
 * tries again later when another app holds it.
 */
public final class LevelService extends JobService {
    private static final String TAG = "BudIcons";
    private static final int SOON = 1;
    private static final int LATER = 2;
    /** An answer this young is good enough. */
    private static final long FRESH_MS = 60_000;
    /** Between two questions while the earbuds stay connected. */
    private static final long AGAIN_MS = 15 * 60_000;
    /** After no answer: the earbuds may still be starting up, or another app holds them. */
    private static final long[] RETRY_MS = {15_000, 60_000, 5 * 60_000};
    /** Lets the phone finish connecting the sound first. */
    private static final long SETTLE_MS = 1500;
    /** One try takes no longer than this. */
    private static final long PATIENCE_MS = 7000;

    /** The service that OPPO, OnePlus and realme earbuds list for their own app. */
    static final UUID OPPO = UUID.fromString("0000079a-d102-11e1-9b23-00025b00a5a5");
    /** The message stream of Google's public Fast Pair specification. */
    static final UUID FAST_PAIR = UUID.fromString("df21fe2c-2515-4fdb-8886-f12c4d67927c");

    private static Runnable listener;
    private volatile boolean stopped;

    /** Runs on the main thread after each answer. */
    static void listen(Runnable run) {
        listener = run;
    }

    /** Asks now, unless the last answer is fresh or a question is on its way. */
    static void soon(Context context, BluetoothDevice device) {
        LevelStore.Known known = new LevelStore(context).read(device.getAddress());
        long age = System.currentTimeMillis() - known.answered;
        if (age >= 0 && age < FRESH_MS || route(device) == null) {
            return;
        }
        JobScheduler jobs = context.getSystemService(JobScheduler.class);
        // After a miss the retry is already planned.
        if (jobs.getPendingJob(SOON) == null
                && (known.misses == 0 || jobs.getPendingJob(LATER) == null)) {
            jobs.schedule(job(context, SOON).setExpedited(true).build());
        }
    }

    static void stop(Context context) {
        JobScheduler jobs = context.getSystemService(JobScheduler.class);
        jobs.cancel(SOON);
        jobs.cancel(LATER);
    }

    private static JobInfo.Builder job(Context context, int id) {
        return new JobInfo.Builder(id, new ComponentName(context, LevelService.class));
    }

    @Override
    public boolean onStartJob(JobParameters job) {
        Buds.connected(this, connected -> {
            BluetoothDevice device = EarTileService.pick(connected, new IconStore(this));
            if (device == null || stopped) {
                BudWidget.refresh(this);
                jobFinished(job, false);
                return;
            }
            Handler main = new Handler(Looper.getMainLooper());
            new Thread(() -> {
                BudLevels levels = ask(device);
                main.post(() -> answered(job, device, levels));
            }, "levels").start();
        });
        return true;
    }

    @Override
    public boolean onStopJob(JobParameters job) {
        stopped = true;
        return false;
    }

    private void answered(JobParameters job, BluetoothDevice device, BudLevels levels) {
        LevelStore store = new LevelStore(this);
        String address = device.getAddress();
        if (levels != null) {
            store.answered(address, levels);
        } else {
            store.missed(address);
        }
        int misses = store.read(address).misses;
        if (!stopped && BudWidget.placed(this)) {
            long wait = misses > 0 && misses <= RETRY_MS.length
                    ? RETRY_MS[misses - 1] : AGAIN_MS;
            getSystemService(JobScheduler.class).schedule(job(this, LATER)
                    .setMinimumLatency(wait).setOverrideDeadline(2 * wait).build());
        }
        BudWidget.refresh(this);
        if (listener != null) {
            listener.run();
        }
        jobFinished(job, false);
    }

    private static BudLevels ask(BluetoothDevice device) {
        try {
            Thread.sleep(SETTLE_MS);
        } catch (InterruptedException e) {
            return null;
        }
        UUID route = route(device);
        BudLevels levels = route == null ? null : ask(device, route);
        if (levels == null && OPPO.equals(route) && lists(device, FAST_PAIR)) {
            levels = ask(device, FAST_PAIR);
        }
        return levels;
    }

    @SuppressWarnings("MissingPermission")
    private static BudLevels ask(BluetoothDevice device, UUID service) {
        Handler watch = new Handler(Looper.getMainLooper());
        Runnable end = null;
        try (BluetoothSocket socket = device.createRfcommSocketToServiceRecord(service)) {
            // Neither connecting nor reading has a time limit of its own. Closing ends both.
            end = () -> close(socket);
            watch.postDelayed(end, PATIENCE_MS);
            socket.connect();
            return OPPO.equals(service)
                    ? BudLevels.Oppo.ask(socket.getInputStream(), socket.getOutputStream())
                    : BudLevels.FastPair.listen(socket.getInputStream());
        } catch (IOException | RuntimeException e) {
            Log.i(TAG, "No battery levels from the earbuds: " + e.getMessage());
            return null;
        } finally {
            if (end != null) {
                watch.removeCallbacks(end);
            }
        }
    }

    private static void close(BluetoothSocket socket) {
        try {
            socket.close();
        } catch (IOException e) {
            Log.i(TAG, "Closing failed", e);
        }
    }

    /** How to ask this pair, or null when no way is known. */
    static UUID route(BluetoothDevice device) {
        if (lists(device, OPPO)) {
            return OPPO;
        }
        if (lists(device, FAST_PAIR)) {
            return FAST_PAIR;
        }
        // The phone may not have kept the list of services.
        String name = String.valueOf(device.getName()).toLowerCase(Locale.ROOT);
        return device.getUuids() == null && (name.startsWith("oppo") || name.startsWith("oneplus")
                || name.startsWith("realme")) ? OPPO : null;
    }

    private static boolean lists(BluetoothDevice device, UUID service) {
        ParcelUuid[] services = device.getUuids();
        if (services != null) {
            UUID turned = new UUID(Long.reverseBytes(service.getLeastSignificantBits()),
                    Long.reverseBytes(service.getMostSignificantBits()));
            for (ParcelUuid one : services) {
                // Some phones list these with their bytes the other way round.
                if (service.equals(one.getUuid()) || turned.equals(one.getUuid())) {
                    return true;
                }
            }
        }
        return false;
    }
}

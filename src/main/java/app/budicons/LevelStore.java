package app.budicons;

import android.content.Context;
import android.content.SharedPreferences;

/**
 * The last battery levels that each pair of earbuds told, and whether they are from now. Keyed by
 * Bluetooth address, kept in private storage.
 */
final class LevelStore {
    /** The case is silent while it is closed, so its last level stays, but not for ever. */
    private static final long KEEP_MS = 24 * 60 * 60 * 1000L;
    private final SharedPreferences prefs;

    /** What is known about one pair. */
    static final class Known {
        /** In percent, or BudLevels.NONE. In the order left, right, case. */
        final int[] percent = {BudLevels.NONE, BudLevels.NONE, BudLevels.NONE};
        final boolean[] charging = new boolean[3];
        /** False for a level from an earlier answer, because the part was silent in the last one. */
        final boolean[] now = new boolean[3];
        /** True once these earbuds have told more than one level. */
        boolean separate;
        /** How often they gave no answer since the last one, or since they connected. */
        int misses;
        /** When they last answered in this connection, or 0. */
        long answered;

        boolean buds() {
            return now[BudLevels.LEFT] || now[BudLevels.RIGHT];
        }
    }

    LevelStore(Context context) {
        prefs = context.getSharedPreferences("levels", Context.MODE_PRIVATE);
    }

    Known read(String address) {
        Known known = new Known();
        if (address == null) {
            return known;
        }
        known.separate = prefs.getBoolean("separate." + address, false);
        known.misses = prefs.getInt("misses." + address, 0);
        known.answered = prefs.getLong("answered." + address, 0);
        long time = System.currentTimeMillis();
        for (int part = 0; part < 3; part++) {
            String key = part + "." + address;
            long at = prefs.getLong("at." + key, 0);
            if (at > 0 && at <= time && time - at < KEEP_MS) {
                known.percent[part] = prefs.getInt("percent." + key, BudLevels.NONE);
                known.charging[part] = prefs.getBoolean("charging." + key, false);
                known.now[part] = at == known.answered;
            }
        }
        return known;
    }

    void answered(String address, BudLevels levels) {
        long time = System.currentTimeMillis();
        SharedPreferences.Editor edit = prefs.edit();
        for (int part = 0; part < 3; part++) {
            if (levels.percent[part] != BudLevels.NONE) {
                String key = part + "." + address;
                edit.putInt("percent." + key, levels.percent[part])
                        .putBoolean("charging." + key, levels.charging[part])
                        .putLong("at." + key, time);
            }
        }
        // A neckband or headphones tell one level only, and it comes as the left one.
        if (levels.percent[BudLevels.RIGHT] != BudLevels.NONE
                || levels.percent[BudLevels.CASE] != BudLevels.NONE) {
            edit.putBoolean("separate." + address, true);
        }
        edit.putLong("answered." + address, time).remove("misses." + address).apply();
    }

    void missed(String address) {
        String key = "misses." + address;
        prefs.edit().putInt(key, prefs.getInt(key, 0) + 1).apply();
    }

    /** Forgets the buds' levels, which change in the case. The case's own level stays. */
    void disconnected(String address) {
        if (address == null || !prefs.contains("answered." + address)
                && !prefs.contains("misses." + address)) {
            return;
        }
        prefs.edit().remove("answered." + address).remove("misses." + address)
                .remove("at.0." + address).remove("at.1." + address).apply();
    }
}

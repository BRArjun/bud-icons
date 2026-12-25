package app.budicons;

import android.content.Context;
import android.content.SharedPreferences;

/** The equalizer setting of each device. Keyed by Bluetooth address, kept in private storage. */
final class EqStore {
    private final SharedPreferences prefs;

    EqStore(Context context) {
        prefs = context.getSharedPreferences("eq", Context.MODE_PRIVATE);
    }

    boolean on(String address) {
        return address != null && prefs.getBoolean("on." + address, false);
    }

    void setOn(String address, boolean on) {
        prefs.edit().putBoolean("on." + address, on).apply();
    }

    float[] gains(String address) {
        float[] gains = new float[EqCurve.POINTS.length];
        String[] saved = prefs.getString("gains." + address, "").split(",");
        for (int i = 0; i < gains.length && i < saved.length && saved.length > 1; i++) {
            try {
                float gain = Float.parseFloat(saved[i]);
                gains[i] = Math.max(-EqCurve.LIMIT, Math.min(EqCurve.LIMIT, gain));
            } catch (NumberFormatException e) {
                gains[i] = 0;
            }
        }
        return gains;
    }

    void setGains(String address, float[] gains) {
        StringBuilder text = new StringBuilder();
        for (float gain : gains) {
            text.append(text.length() == 0 ? "" : ",").append(gain);
        }
        prefs.edit().putString("gains." + address, text.toString()).apply();
    }

    /** False: all sound on the phone. True: only players that announce themselves to equalizers. */
    boolean announcedOnly() {
        return prefs.getBoolean("announced", false);
    }

    void setAnnouncedOnly(boolean announced) {
        prefs.edit().putBoolean("announced", announced).apply();
    }
}

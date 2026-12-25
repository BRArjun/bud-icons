package app.budicons;

/**
 * The curve you draw, and what Android's own equalizer engine needs to play it. The engine
 * (DynamicsProcessing) has no filters to tune. It takes a row of narrow bands, each with one gain,
 * so the curve is read off at every band.
 */
final class EqCurve {
    /** The points you can drag, one octave apart. */
    static final float[] POINTS = {31.25f, 62.5f, 125, 250, 500, 1000, 2000, 4000, 8000, 16000};
    /** The furthest a point goes, in dB either way. */
    static final float LIMIT = 12;
    /**
     * Android 14 and later accept up to 128. Every band is a call to the audio service, and 64
     * already follow the drawn curve as closely.
     */
    static final int BANDS = 64;
    /**
     * The engine works on blocks of sound. A longer block hears bass more finely but adds more
     * delay. This gives steps of 23 Hz and about 42 ms.
     */
    static final float BLOCK_MS = 40;
    private static final double STEP_HZ = 48000.0 / 2048;
    /** Above every audible tone and valid at each sample rate a phone uses. */
    private static final float TOP_HZ = 22050;
    private static final float[] EDGES = edges();

    private EqCurve() {}

    /** Upper edge of each band in Hz. In the bass, one band covers one step of the engine. */
    private static float[] edges() {
        float[] edges = new float[BANDS];
        double last = 20000 / STEP_HZ;
        long step = 0;
        for (int i = 0; i < BANDS - 1; i++) {
            if (i > 0) {
                double even = step * Math.pow(last / step, 1.0 / (BANDS - 1 - i));
                step = Math.max(step + 1, Math.round(even));
            } else {
                step = 1;
            }
            edges[i] = (float) (step * STEP_HZ);
        }
        edges[BANDS - 1] = TOP_HZ;
        return edges;
    }

    static float edge(int band) {
        return EDGES[band];
    }

    /** What each band gets, in dB: the curve at the middle of the band. */
    static float[] bands(float[] gains) {
        float[] result = new float[BANDS];
        // A band starts one step above the edge below it.
        double from = STEP_HZ / 2;
        for (int i = 0; i < BANDS; i++) {
            result[i] = at(gains, Math.sqrt(from * EDGES[i]));
            from = EDGES[i] + STEP_HZ;
        }
        return result;
    }

    /**
     * How far everything is turned down first, in dB (0 or less), so that the highest boost ends
     * where the music was. The curve never rises above its highest point. Up to 1 dB more goes on
     * uneven curves, because loud songs with clipped peaks can grow a little when parts are cut.
     */
    static float preamp(float[] gains) {
        float highest = gains[0];
        float lowest = gains[0];
        for (float gain : gains) {
            highest = Math.max(highest, gain);
            lowest = Math.min(lowest, gain);
        }
        return -Math.max(0, highest) - Math.min(1, (highest - lowest) / 6);
    }

    /**
     * The curve at one frequency: a smooth line through the points that stays between neighbours
     * (Fritsch and Carlson's monotone cubic) and runs level beyond the first and last.
     */
    static float at(float[] g, double hz) {
        double x = Math.log(hz / POINTS[0]) / Math.log(2);
        int last = g.length - 1;
        if (x <= 0) {
            return g[0];
        }
        if (x >= last) {
            return g[last];
        }
        int i = (int) x;
        double t = x - i;
        double from = slope(g, i);
        double to = slope(g, i + 1);
        double t2 = t * t;
        double t3 = t2 * t;
        return (float) ((2 * t3 - 3 * t2 + 1) * g[i] + (t3 - 2 * t2 + t) * from
                + (3 * t2 - 2 * t3) * g[i + 1] + (t3 - t2) * to);
    }

    /** Level at a peak, a dip and both ends, otherwise the harmonic mean of the two sides. */
    private static double slope(float[] g, int i) {
        if (i == 0 || i == g.length - 1) {
            return 0;
        }
        double before = g[i] - g[i - 1];
        double after = g[i + 1] - g[i];
        return before * after <= 0 ? 0 : 2 * before * after / (before + after);
    }

    static String hz(float hz) {
        return hz >= 1000 ? Math.round(hz / 1000) + "k" : String.valueOf((int) hz);
    }
}

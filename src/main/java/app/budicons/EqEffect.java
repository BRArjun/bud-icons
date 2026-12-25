package app.budicons;

import android.media.audiofx.DynamicsProcessing;

/**
 * Android's own equalizer engine on one stream of sound. Session 0 is everything the phone mixes
 * for the output. Every call here can throw a RuntimeException when the phone refuses it.
 */
final class EqEffect {
    /** With two equalizer apps on one stream, the higher number is in charge. */
    private static final int PRIORITY = 100;
    private final DynamicsProcessing engine;
    private float[] bands;
    private float preamp;

    EqEffect(int session, float[] gains) {
        bands = EqCurve.bands(gains);
        preamp = EqCurve.preamp(gains);
        DynamicsProcessing.Eq eq = new DynamicsProcessing.Eq(true, true, EqCurve.BANDS);
        for (int i = 0; i < EqCurve.BANDS; i++) {
            eq.setBand(i, band(i));
        }
        DynamicsProcessing.Config config = new DynamicsProcessing.Config.Builder(
                DynamicsProcessing.VARIANT_FAVOR_FREQUENCY_RESOLUTION, 2,
                true, EqCurve.BANDS, false, 0, false, 0, true)
                .setPreferredFrameDuration(EqCurve.BLOCK_MS)
                .setInputGainAllChannelsTo(preamp)
                .setPreEqAllChannelsTo(eq)
                // A second guard behind the preamp. The channels are linked, so it can't shift
                // the sound to one side.
                .setLimiterAllChannelsTo(new DynamicsProcessing.Limiter(
                        true, true, 0, 1, 60, 10, -1, 0))
                .build();
        engine = new DynamicsProcessing(PRIORITY, session, config);
        try {
            if (engine.setEnabled(true) != DynamicsProcessing.SUCCESS) {
                throw new UnsupportedOperationException("The phone didn't switch the engine on");
            }
        } catch (RuntimeException e) {
            engine.release();
            throw e;
        }
    }

    private DynamicsProcessing.EqBand band(int i) {
        return new DynamicsProcessing.EqBand(true, EqCurve.edge(i), bands[i]);
    }

    void set(float[] gains) {
        float[] before = bands;
        float quieter = EqCurve.preamp(gains);
        bands = EqCurve.bands(gains);
        // Down first, up last, so that no moment in between is louder than either sound.
        if (quieter < preamp) {
            engine.setInputGainAllChannelsTo(quieter);
        }
        for (int i = 0; i < EqCurve.BANDS; i++) {
            if (Math.abs(bands[i] - before[i]) > 0.01f) {
                engine.setPreEqBandAllChannelsTo(i, band(i));
            } else {
                bands[i] = before[i];
            }
        }
        if (quieter > preamp) {
            engine.setInputGainAllChannelsTo(quieter);
        }
        preamp = quieter;
    }

    /** False once another equalizer app has taken the engine over, or the phone switched it off. */
    boolean working() {
        return engine.hasControl() && engine.getEnabled();
    }

    void release() {
        try {
            engine.setEnabled(false);
        } catch (RuntimeException e) {
            // Already gone.
        }
        engine.release();
    }
}

package app.budicons;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Rect;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;

import java.util.List;
import java.util.Locale;

/** The equalizer curve with ten points to drag up and down. */
final class EqGraph extends View {
    interface Listener {
        /** The curve changed. The point is the one being dragged, or -1 once it is let go. */
        void changed(float[] gains, int point);
    }

    private static final float STEP = 0.5f;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path curve = new Path();
    private final float unit = getResources().getDisplayMetrics().density;
    private final Listener listener;
    private float[] gains = new float[EqCurve.POINTS.length];
    private boolean on;
    private int held = -1;
    private float grabbedY;
    private float grabbedGain;

    EqGraph(Context context, Listener listener) {
        super(context);
        this.listener = listener;
    }

    void show(float[] gains, boolean on) {
        this.gains = gains.clone();
        this.on = on;
        StringBuilder words = new StringBuilder("Equalizer curve");
        for (int i = 0; i < gains.length; i++) {
            words.append(", ").append(EqCurve.hz(EqCurve.POINTS[i])).append(" hertz ")
                    .append(db(gains[i]));
        }
        setContentDescription(words);
        invalidate();
    }

    static String db(float gain) {
        return String.format(Locale.US, gain > 0 ? "+%.1f dB" : "%.1f dB", gain);
    }

    private float left() {
        return 38 * unit;
    }

    private float right() {
        return getWidth() - 18 * unit;
    }

    private float top() {
        return 14 * unit;
    }

    private float bottom() {
        return getHeight() - 30 * unit;
    }

    private float x(float point) {
        return left() + (right() - left()) * point / (gains.length - 1);
    }

    private float y(float gain) {
        return top() + (bottom() - top()) * (EqCurve.LIMIT - gain) / (2 * EqCurve.LIMIT);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        paint.setTextSize(11 * getResources().getDisplayMetrics().scaledDensity);
        for (int gain = -12; gain <= 12; gain += 6) {
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(unit);
            paint.setColor(gain == 0 ? 0x66FFFFFF : 0x22FFFFFF);
            canvas.drawLine(left(), y(gain), right(), y(gain), paint);
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(0x99FFFFFF);
            paint.setTextAlign(Paint.Align.RIGHT);
            canvas.drawText((gain > 0 ? "+" : "") + gain, left() - 12 * unit, y(gain) + 4 * unit,
                    paint);
        }
        paint.setTextAlign(Paint.Align.CENTER);
        for (int i = 0; i < gains.length; i++) {
            paint.setColor(i == held ? Color.WHITE : 0x99FFFFFF);
            canvas.drawText(EqCurve.hz(EqCurve.POINTS[i]), x(i), getHeight() - 8 * unit, paint);
        }
        int color = on ? Color.WHITE : 0xFF8A8A8A;
        curve.reset();
        int steps = (gains.length - 1) * 12;
        for (int i = 0; i <= steps; i++) {
            float point = i / 12f;
            float at = y(EqCurve.at(gains, EqCurve.POINTS[0] * Math.pow(2, point)));
            if (i == 0) {
                curve.moveTo(x(point), at);
            } else {
                curve.lineTo(x(point), at);
            }
        }
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(2.5f * unit);
        paint.setColor(color);
        canvas.drawPath(curve, paint);
        curve.lineTo(right(), y(0));
        curve.lineTo(left(), y(0));
        curve.close();
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(color & 0x24FFFFFF);
        canvas.drawPath(curve, paint);
        for (int i = 0; i < gains.length; i++) {
            if (i == held) {
                paint.setColor(0x33FFFFFF);
                canvas.drawCircle(x(i), y(gains[i]), 20 * unit, paint);
            }
            paint.setColor(color);
            canvas.drawCircle(x(i), y(gains[i]), (i == held ? 9 : 6.5f) * unit, paint);
        }
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                getParent().requestDisallowInterceptTouchEvent(true);
                float width = (right() - left()) / (gains.length - 1);
                held = Math.max(0, Math.min(gains.length - 1,
                        Math.round((event.getX() - left()) / width)));
                // Moves by as much as the finger does, so that a touch alone changes nothing.
                grabbedY = event.getY();
                grabbedGain = gains[held];
                listener.changed(gains.clone(), held);
                invalidate();
                return true;
            case MotionEvent.ACTION_MOVE:
                if (held >= 0) {
                    drag(event.getY());
                }
                return true;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                if (held >= 0) {
                    held = -1;
                    listener.changed(gains.clone(), -1);
                    invalidate();
                }
                return true;
            default:
                return true;
        }
    }

    private void drag(float y) {
        float moved = (grabbedY - y) * 2 * EqCurve.LIMIT / (bottom() - top());
        float gain = Math.round((grabbedGain + moved) / STEP) * STEP;
        gain = Math.max(-EqCurve.LIMIT, Math.min(EqCurve.LIMIT, gain));
        if (gain == gains[held]) {
            return;
        }
        gains[held] = gain;
        if (gain == 0 || Math.abs(gain) == EqCurve.LIMIT) {
            performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK);
        }
        listener.changed(gains.clone(), held);
        invalidate();
    }

    /** Keeps the phone's back swipe off the points at both ends. */
    @Override
    protected void onLayout(boolean changed, int l, int t, int r, int b) {
        super.onLayout(changed, l, t, r, b);
        setSystemGestureExclusionRects(List.of(new Rect(0, 0, r - l, b - t)));
    }
}

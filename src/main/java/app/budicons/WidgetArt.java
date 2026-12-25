package app.budicons;

import android.graphics.Bitmap;
import android.graphics.BlendMode;
import android.graphics.BlendModeColorFilter;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;

/**
 * The drawn parts of the widget: the battery ring and the equalizer curve. Both are white with
 * different strengths, and the layout gives them the colour of light or dark mode.
 */
final class WidgetArt {
    private WidgetArt() {}

    /** A ring that is filled as far as the battery is. With no level (below 0) it stays faint. */
    static Bitmap ring(int size, float unit, int battery) {
        Bitmap bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bitmap);
        Paint paint = line(3 * unit);
        float in = 2 * unit;
        RectF circle = new RectF(in, in, size - in, size - in);
        paint.setAlpha(46);
        canvas.drawOval(circle, paint);
        if (battery > 0) {
            paint.setAlpha(255);
            canvas.drawArc(circle, -90, 3.6f * Math.min(100, battery), false, paint);
        }
        return bitmap;
    }

    /** The curve of the equalizer screen, with its ten points. */
    static Bitmap curve(int w, int h, float unit, float[] gains, boolean on) {
        Bitmap bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bitmap);
        float dot = 3 * unit;
        float left = dot;
        float right = w - dot;
        float zero = h / 2f;
        // A gentle curve would be nearly level in so little space, so its height follows its range.
        float range = 6;
        for (float gain : gains) {
            range = Math.max(range, Math.abs(gain));
        }
        float perDb = (h / 2f - dot) / range;
        int strength = on ? 255 : 120;
        Paint paint = line(unit);
        paint.setAlpha(46);
        canvas.drawLine(left, zero, right, zero, paint);
        Path path = new Path();
        int last = gains.length - 1;
        int steps = last * 12;
        for (int i = 0; i <= steps; i++) {
            float x = left + (right - left) * i / steps;
            float y = zero - perDb * EqCurve.at(gains, EqCurve.POINTS[0] * Math.pow(2, i / 12f));
            if (i == 0) {
                path.moveTo(x, y);
            } else {
                path.lineTo(x, y);
            }
        }
        paint.setStrokeWidth(2 * unit);
        paint.setAlpha(strength);
        canvas.drawPath(path, paint);
        path.lineTo(right, zero);
        path.lineTo(left, zero);
        path.close();
        paint.setStyle(Paint.Style.FILL);
        paint.setAlpha(strength / 8);
        canvas.drawPath(path, paint);
        paint.setAlpha(strength);
        paint.setBlendMode(BlendMode.SRC);
        for (int i = 0; i <= last; i++) {
            canvas.drawCircle(left + (right - left) * i / last, zero - perDb * gains[i], dot,
                    paint);
        }
        return bitmap;
    }

    /** A one-colour shape in the dark tone it has on the light circle. */
    static Bitmap dark(Bitmap shape) {
        Bitmap bitmap = Bitmap.createBitmap(
                shape.getWidth(), shape.getHeight(), Bitmap.Config.ARGB_8888);
        Paint paint = new Paint();
        paint.setColorFilter(new BlendModeColorFilter(0xFF111111, BlendMode.SRC_IN));
        new Canvas(bitmap).drawBitmap(shape, 0, 0, paint);
        return bitmap;
    }

    private static Paint line(float width) {
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        paint.setColor(Color.WHITE);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(width);
        paint.setStrokeCap(Paint.Cap.ROUND);
        paint.setStrokeJoin(Paint.Join.ROUND);
        return paint;
    }
}

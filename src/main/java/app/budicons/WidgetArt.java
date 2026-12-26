package app.budicons;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.drawable.Drawable;

import java.util.HashMap;
import java.util.Map;
import java.util.WeakHashMap;

/** The drawn part of the widget. It is white, and the layout gives it its colour. */
final class WidgetArt {
    private WidgetArt() {}

    /** A slice of a round cake, from the top clockwise, as large as the battery is full. */
    static Bitmap slice(int size, int percent) {
        Bitmap bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        paint.setColor(Color.WHITE);
        new Canvas(bitmap).drawArc(0, 0, size, size, -90, 3.6f * Math.min(100, percent),
                true, paint);
        return bitmap;
    }

    /** The longer side of an outline, in pixels. */
    private static final int OUTLINE_SIZE = 256;

    /** Drawn once for all sizes, which also sends each only once to the home screen. */
    private static final Map<Integer, Bitmap> DRAWINGS = new HashMap<>();
    private static final Map<Bitmap, Bitmap> PICTURES = new WeakHashMap<>();

    /** The outline of one of the app's own drawings. Each is always asked for with one thickness. */
    static synchronized Bitmap outline(Context context, int drawing, float thick) {
        return DRAWINGS.computeIfAbsent(drawing, id -> edge(paint(context.getDrawable(id)), thick));
    }

    /** The outline of a picture of the earbuds. */
    static synchronized Bitmap outline(Bitmap picture, float thick) {
        return PICTURES.computeIfAbsent(picture, key -> edge(key, thick));
    }

    /** True for a picture without a clear background, whose outline would only be a box. */
    static boolean box(Bitmap picture) {
        int w = picture.getWidth();
        int h = picture.getHeight();
        return picture.getPixel(0, 0) >>> 24 > 128 && picture.getPixel(w - 1, 0) >>> 24 > 128
                && picture.getPixel(0, h - 1) >>> 24 > 128
                && picture.getPixel(w - 1, h - 1) >>> 24 > 128;
    }

    private static Bitmap paint(Drawable drawing) {
        Bitmap bitmap = Bitmap.createBitmap(
                OUTLINE_SIZE, OUTLINE_SIZE, Bitmap.Config.ARGB_8888);
        drawing.setBounds(0, 0, OUTLINE_SIZE, OUTLINE_SIZE);
        drawing.draw(new Canvas(bitmap));
        return bitmap;
    }

    /** Only the edge of what the picture shows, drawn inwards. Thick is a part of the whole size. */
    private static Bitmap edge(Bitmap picture, float thick) {
        float scale = (float) OUTLINE_SIZE / Math.max(picture.getWidth(), picture.getHeight());
        // A free row all around, so that a picture that fills its frame has an edge there too.
        int w = Math.max(1, Math.round(picture.getWidth() * scale)) + 2;
        int h = Math.max(1, Math.round(picture.getHeight() * scale)) + 2;
        Bitmap framed = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        new Canvas(framed).drawBitmap(picture, null, new Rect(1, 1, w - 1, h - 1),
                new Paint(Paint.FILTER_BITMAP_FLAG));
        int[] px = new int[w * h];
        framed.getPixels(px, 0, w, 0, 0, w, h);
        int[] solid = new int[w * h];
        for (int i = 0; i < px.length; i++) {
            solid[i] = px[i] >>> 24;
        }
        // Rounds off the small steps that a cut-out picture has along its edge.
        solid = blur(blur(solid, w, h, 3), w, h, 3);
        float[] depth = new float[w * h];
        for (int i = 0; i < depth.length; i++) {
            int x = i % w;
            int y = i / w;
            depth[i] = solid[i] < 128 || x == 0 || y == 0 || x == w - 1 || y == h - 1 ? 0 : w + h;
        }
        // How far each pixel is from the outside: once from the top left, once back.
        for (int y = 1; y < h - 1; y++) {
            for (int x = 1; x < w - 1; x++) {
                near(depth, y * w + x, -1, -w);
            }
        }
        for (int y = h - 2; y > 0; y--) {
            for (int x = w - 2; x > 0; x--) {
                near(depth, y * w + x, 1, w);
            }
        }
        float line = thick * OUTLINE_SIZE;
        for (int i = 0; i < px.length; i++) {
            float in = Math.min(depth[i], line + 0.5f - depth[i]);
            px[i] = Math.round(255 * Math.max(0, Math.min(1, in))) << 24 | 0xFFFFFF;
        }
        framed.setPixels(px, 0, w, 0, 0, w, h);
        return framed;
    }

    private static void near(float[] depth, int i, int side, int row) {
        depth[i] = Math.min(depth[i], Math.min(
                Math.min(depth[i + side], depth[i + row]) + 1,
                Math.min(depth[i + row - 1], depth[i + row + 1]) + 1.414f));
    }

    private static int[] blur(int[] from, int w, int h, int r) {
        return line(line(from, w, h, r, 1, w), h, w, r, w, 1);
    }

    /** The average along each line of n pixels that lie step apart. */
    private static int[] line(int[] from, int n, int lines, int r, int step, int next) {
        int[] to = new int[from.length];
        for (int l = 0; l < lines; l++) {
            int sum = 0;
            for (int i = -r; i < n; i++) {
                sum += i + r < n ? from[l * next + (i + r) * step] : 0;
                sum -= i - r - 1 >= 0 ? from[l * next + (i - r - 1) * step] : 0;
                if (i >= 0) {
                    to[l * next + i * step] = sum / (2 * r + 1);
                }
            }
        }
        return to;
    }
}

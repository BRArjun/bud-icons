package app.budicons.hook;

import android.content.res.ColorStateList;
import android.content.res.Resources;
import android.graphics.Bitmap;
import android.graphics.BlendMode;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.PorterDuff;
import android.graphics.drawable.Drawable;

/**
 * A picture that keeps its own colours. System UI paints every tile icon in one colour, the older
 * tiles with a tint and the Compose tiles with a colour filter, and this drawable takes neither.
 * It is not a BitmapDrawable, because Android's Bluetooth code recycles the bitmap of those.
 */
final class PhotoDrawable extends Drawable implements IconCache.Placed {
    private final Bitmap bitmap;
    private final int size;
    private final Paint paint = new Paint(Paint.FILTER_BITMAP_FLAG | Paint.ANTI_ALIAS_FLAG);

    PhotoDrawable(Resources resources, Bitmap bitmap) {
        this(bitmap, Math.round(24 * resources.getDisplayMetrics().density));
    }

    private PhotoDrawable(Bitmap bitmap, int size) {
        this.bitmap = bitmap;
        this.size = size;
    }

    @Override
    public Bitmap source() {
        return bitmap;
    }

    @Override
    public void draw(Canvas canvas) {
        canvas.drawBitmap(bitmap, null, getBounds(), paint);
    }

    @Override
    public int getIntrinsicWidth() {
        return size;
    }

    @Override
    public int getIntrinsicHeight() {
        return size;
    }

    @Override
    public void setAlpha(int alpha) {
        paint.setAlpha(alpha);
        invalidateSelf();
    }

    @Override
    public int getAlpha() {
        return paint.getAlpha();
    }

    @Override
    public void setColorFilter(ColorFilter filter) {}

    @Override
    public void setColorFilter(int color, PorterDuff.Mode mode) {}

    @Override
    public void setTint(int color) {}

    @Override
    public void setTintList(ColorStateList tint) {}

    @Override
    public void setTintMode(PorterDuff.Mode mode) {}

    @Override
    public void setTintBlendMode(BlendMode mode) {}

    @Override
    public int getOpacity() {
        return PixelFormat.TRANSLUCENT;
    }

    /** System UI copies icons through this. Without it a copy would lose the colours. */
    @Override
    public ConstantState getConstantState() {
        return new ConstantState() {
            @Override
            public Drawable newDrawable() {
                return new PhotoDrawable(bitmap, size);
            }

            @Override
            public int getChangingConfigurations() {
                return 0;
            }
        };
    }
}

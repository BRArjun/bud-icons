package app.budicons.hook;

import android.graphics.drawable.Drawable;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

/**
 * For Nothing OS 4, whose Bluetooth tile is a view of Nothing's own that can hold several devices.
 * Finds the text that is a device's name and swaps the icon next to it.
 */
final class TileViewPatcher {
    private final IconCache cache;
    private final Map<ImageView, Drawable> originals = new WeakHashMap<>();

    TileViewPatcher(IconCache cache) {
        this.cache = cache;
    }

    void watch(View tile) {
        tile.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener() {
            private final android.view.ViewTreeObserver.OnPreDrawListener draw = () -> {
                apply(tile);
                return true;
            };

            @Override
            public void onViewAttachedToWindow(View v) {
                v.getViewTreeObserver().addOnPreDrawListener(draw);
            }

            @Override
            public void onViewDetachedFromWindow(View v) {
                v.getViewTreeObserver().removeOnPreDrawListener(draw);
            }
        });
    }

    void apply(View tile) {
        try {
            cache.ensure(tile.getContext());
            List<ImageView> wanted = new ArrayList<>();
            if (!cache.isEmpty()) {
                swap(tile, tile, wanted);
            }
            restore(tile, wanted);
        } catch (RuntimeException e) {
            BudIconsHook.logOnce("view-error", "tile view differs from what was expected: " + e);
        }
    }

    private void swap(View root, View view, List<ImageView> wanted) {
        if (view instanceof TextView) {
            IconCache.Entry entry = cache.forName(((TextView) view).getText());
            ImageView icon = entry == null ? null : iconNear(root, view);
            if (icon != null) {
                wanted.add(icon);
                Drawable now = icon.getDrawable();
                boolean ours = now instanceof IconCache.Placed;
                if (!ours || ((IconCache.Placed) now).source() != entry.bitmap) {
                    if (!ours) {
                        originals.put(icon, now);
                    }
                    icon.setImageDrawable(entry.drawable(icon.getResources()));
                    BudIconsHook.logOnce("view", "Bluetooth tile view icon replaced");
                }
            }
        } else if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++) {
                swap(root, group.getChildAt(i), wanted);
            }
        }
    }

    /** Puts the phone's icon back where the tile now shows another device or none. */
    private void restore(View view, List<ImageView> wanted) {
        if (view instanceof ImageView) {
            ImageView icon = (ImageView) view;
            if (icon.getDrawable() instanceof IconCache.Placed && !wanted.contains(icon)) {
                icon.setImageDrawable(originals.remove(icon));
            }
        } else if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++) {
                restore(group.getChildAt(i), wanted);
            }
        }
    }

    /** The biggest picture in the smallest part of the tile that holds both a picture and the name. */
    private static ImageView iconNear(View root, View text) {
        for (View part = text; part != null && part != root.getParent();
                part = part.getParent() instanceof View ? (View) part.getParent() : null) {
            ImageView found = biggest(part);
            if (found != null) {
                return found;
            }
        }
        return null;
    }

    private static ImageView biggest(View view) {
        if (view instanceof ImageView) {
            return view.getVisibility() == View.VISIBLE && ((ImageView) view).getDrawable() != null
                    && view.getWidth() > 0 ? (ImageView) view : null;
        }
        ImageView best = null;
        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++) {
                ImageView one = biggest(group.getChildAt(i));
                if (one != null && (best == null
                        || one.getWidth() * one.getHeight() > best.getWidth() * best.getHeight())) {
                    best = one;
                }
            }
        }
        return best;
    }
}

package app.budicons.hook;

import android.content.Context;
import android.graphics.drawable.Drawable;

import java.lang.reflect.Constructor;
import java.lang.reflect.Field;

/**
 * Puts the chosen icon into the state that System UI draws the Bluetooth tile from.
 * Used for both the older view tiles and the Compose tiles, since both read QSTile.State.
 */
final class StatePatcher {
    private static final String DRAWABLE_ICON =
            "com.android.systemui.qs.tileimpl.QSTileImpl$DrawableIcon";
    private final IconCache cache;
    private Constructor<?> drawableIcon;

    StatePatcher(IconCache cache) {
        this.cache = cache;
    }

    /** Returns true when the state now carries a chosen icon. */
    boolean patch(Object state, Context context) {
        if (state == null || context == null) {
            return false;
        }
        cache.ensure(context);
        if (cache.isEmpty()) {
            return false;
        }
        try {
            Object spec = get(state, "spec");
            if (spec != null && !isBluetooth(spec.toString())) {
                return false;
            }
            CharSequence label = (CharSequence) get(state, "label");
            IconCache.Entry entry = cache.forName(label);
            if (entry == null) {
                entry = cache.forName((CharSequence) get(state, "secondaryLabel"));
            }
            if (entry == null) {
                return false;
            }
            Object icon = entry.tileIcon;
            if (icon == null) {
                icon = entry.tileIcon = wrap(state.getClass().getClassLoader(),
                        entry.drawable(context.getResources()));
            }
            field(state.getClass(), "icon").set(state, icon);
            BudIconsHook.logOnce("tile", "Bluetooth tile icon replaced");
            return true;
        } catch (ReflectiveOperationException | RuntimeException e) {
            BudIconsHook.logOnce("tile-error", "tile state differs from what was expected: " + e);
            return false;
        }
    }

    static boolean isBluetooth(String spec) {
        return spec.equals("bt") || spec.equals("bluetooth");
    }

    private Object wrap(ClassLoader loader, Drawable drawable) throws ReflectiveOperationException {
        if (drawableIcon == null) {
            drawableIcon = Class.forName(DRAWABLE_ICON, false, loader)
                    .getDeclaredConstructor(Drawable.class);
            drawableIcon.setAccessible(true);
        }
        return drawableIcon.newInstance(drawable);
    }

    static Object get(Object target, String name) throws ReflectiveOperationException {
        return field(target.getClass(), name).get(target);
    }

    static Field field(Class<?> type, String name) throws NoSuchFieldException {
        for (Class<?> c = type; c != null; c = c.getSuperclass()) {
            try {
                Field field = c.getDeclaredField(name);
                field.setAccessible(true);
                return field;
            } catch (NoSuchFieldException ignored) {
                // Look in the parent.
            }
        }
        throw new NoSuchFieldException(type.getName() + "." + name);
    }
}

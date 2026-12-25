package app.budicons.hook;

import android.app.Application;
import android.bluetooth.BluetoothDevice;
import android.content.Context;
import android.content.res.TypedArray;
import android.graphics.drawable.Drawable;
import android.util.Pair;
import android.view.View;

import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.Collections;
import java.util.HashSet;
import java.util.Set;
import java.util.function.Predicate;

import de.robv.android.xposed.IXposedHookLoadPackage;
import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XposedBridge;
import de.robv.android.xposed.callbacks.XC_LoadPackage;

/**
 * Runs inside System UI on a rooted phone with LSPosed, and inside Settings, which only passes on
 * the earbud pictures from its Device details screen. Every hook stands alone: one that finds
 * nothing to attach to on this version of Nothing OS is logged and skipped.
 */
public final class BudIconsHook implements IXposedHookLoadPackage {
    private static final String SYSTEM_UI = "com.android.systemui";
    private static final String SETTINGS = "com.android.settings";
    private static final Set<String> LOGGED = Collections.synchronizedSet(new HashSet<>());

    final IconCache cache = new IconCache();
    final StatePatcher states = new StatePatcher(cache);
    final TileViewPatcher views = new TileViewPatcher(cache);

    @Override
    public void handleLoadPackage(XC_LoadPackage.LoadPackageParam app) {
        if (SYSTEM_UI.equals(app.packageName) && SYSTEM_UI.equals(app.processName)) {
            install(app.classLoader);
        } else if (SETTINGS.equals(app.packageName) && SETTINGS.equals(app.processName)) {
            try {
                XposedBridge.hookMethod(Application.class.getDeclaredMethod("onCreate"),
                        new XC_MethodHook() {
                            @Override
                            protected void afterHookedMethod(MethodHookParam param) {
                                PhonePictures.start((Context) param.thisObject);
                            }
                        });
            } catch (Throwable t) {
                log("not on this version: Settings");
            }
        }
    }

    void install(ClassLoader loader) {
        // 1. The tile's state, before System UI copies it for drawing.
        hook(loader, "com.android.systemui.plugins.qs.QSTile$State",
                m -> m.getName().equals("copyTo"), new XC_MethodHook() {
                    @Override
                    protected void beforeHookedMethod(MethodHookParam param) {
                        states.patch(param.thisObject, context());
                    }
                });
        // 2. The step that turns the state into what the Compose tiles draw (Nothing OS 5).
        hook(loader, "com.android.systemui.qs.panels.ui.viewmodel.TileUiStateKt",
                m -> m.getName().equals("toUiState"), new XC_MethodHook() {
                    @Override
                    protected void beforeHookedMethod(MethodHookParam param) {
                        states.patch(param.args[0], context());
                    }
                });
        // 3. The generic icon at its source, matched by exact Bluetooth address.
        XC_MethodHook generic = new XC_MethodHook() {
            @Override
            protected void afterHookedMethod(MethodHookParam param) {
                Context context = (Context) param.args[0];
                IconCache.Entry entry = entryOf(param.args[1], context);
                if (entry != null && param.getResult() instanceof Pair) {
                    param.setResult(new Pair<>(tinted(entry, context),
                            ((Pair<?, ?>) param.getResult()).second));
                    logOnce("source", "generic device icon replaced");
                }
            }
        };
        hook(loader, "com.android.settingslib.bluetooth.BluetoothUtils",
                m -> (m.getName().equals("getBtClassDrawableWithDescription")
                        || m.getName().equals("getBtDrawableWithDescription"))
                        && m.getParameterCount() == 2
                        && m.getParameterTypes()[0] == Context.class, generic);
        // 4. The media output chip.
        hook(loader, "com.android.settingslib.media.BluetoothMediaDevice",
                m -> (m.getName().equals("getIcon") || m.getName().equals("getIconWithoutBackground"))
                        && m.getParameterCount() == 0
                        && m.getReturnType() == Drawable.class, new XC_MethodHook() {
                    @Override
                    protected void afterHookedMethod(MethodHookParam param) throws Throwable {
                        Context context = context();
                        IconCache.Entry entry = entryOf(
                                StatePatcher.get(param.thisObject, "mCachedDevice"), context);
                        if (entry != null) {
                            param.setResult(tinted(entry, context));
                            logOnce("chip", "media output icon replaced");
                        }
                    }
                });
        // 5. Nothing's own tile view (Nothing OS 4).
        try {
            Class<?> tile = Class.forName(
                    "com.nothing.systemui.qs.tiles.bt.BluetoothTileViewImpl", false, loader);
            for (Constructor<?> constructor : tile.getDeclaredConstructors()) {
                XposedBridge.hookMethod(constructor, new XC_MethodHook() {
                    @Override
                    protected void afterHookedMethod(MethodHookParam param) {
                        views.watch((View) param.thisObject);
                    }
                });
            }
            log("ready: Nothing's tile view");
        } catch (Throwable t) {
            log("not on this version: Nothing's tile view");
        }
    }

    private static void hook(ClassLoader loader, String type, Predicate<Method> which,
            XC_MethodHook hook) {
        String label = type.substring(type.lastIndexOf('.') + 1);
        int count = 0;
        try {
            for (Method method : Class.forName(type, false, loader).getDeclaredMethods()) {
                if (which.test(method) && !Modifier.isAbstract(method.getModifiers())) {
                    XposedBridge.hookMethod(method, hook);
                    count++;
                }
            }
        } catch (Throwable t) {
            count = 0;
        }
        log((count > 0 ? "ready: " : "not on this version: ") + label);
    }

    /** The icon chosen for a CachedBluetoothDevice, by address. */
    private IconCache.Entry entryOf(Object cachedDevice, Context context) {
        if (cachedDevice == null || context == null) {
            return null;
        }
        cache.ensure(context());
        if (cache.isEmpty()) {
            return null;
        }
        try {
            Object device = cachedDevice.getClass().getMethod("getDevice").invoke(cachedDevice);
            return cache.forAddress(((BluetoothDevice) device).getAddress());
        } catch (ReflectiveOperationException | RuntimeException e) {
            logOnce("device-error", "device differs from what was expected: " + e);
            return null;
        }
    }

    /** Coloured like the icon it replaces, for callers that do not recolour it themselves. */
    private static Drawable tinted(IconCache.Entry entry, Context context) {
        Drawable drawable = entry.drawable(context.getResources());
        TypedArray style = context.obtainStyledAttributes(
                new int[] {android.R.attr.colorControlNormal});
        try {
            if (style.getColorStateList(0) != null) {
                drawable.setTintList(style.getColorStateList(0));
            }
        } finally {
            style.recycle();
        }
        return drawable;
    }

    /** For tests only: System UI's context when there is no running application. */
    static Context testContext;

    private static Context context() {
        if (testContext != null) {
            return testContext;
        }
        try {
            return (Application) Class.forName("android.app.ActivityThread")
                    .getMethod("currentApplication").invoke(null);
        } catch (ReflectiveOperationException e) {
            return null;
        }
    }

    static void log(String message) {
        XposedBridge.log("BudIcons: " + message);
    }

    static void logOnce(String key, String message) {
        if (LOGGED.add(key)) {
            log(message);
        }
    }
}

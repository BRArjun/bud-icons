package app.budicons;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.bluetooth.BluetoothDevice;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.os.Bundle;
import android.util.SizeF;
import android.util.TypedValue;
import android.view.View;
import android.widget.RemoteViews;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/**
 * The home screen widget: picture, name and battery of the connected earbuds, their equalizer
 * curve and its switch. It has no timer. Android wakes it when earbuds connect, disconnect or
 * report their battery (see BudsReceiver), and the app when you change something.
 */
public final class BudWidget extends AppWidgetProvider {
    static final String EQ = "app.budicons.WIDGET_EQ";
    static final String ADDRESS = "address";
    private static final int MARGIN = 14;

    /** What the widget shows. No address means that there are no earbuds to show. */
    static final class State {
        boolean allowed;
        String address;
        String name;
        boolean connected;
        /** In percent, or below 0 when the phone doesn't know it. */
        int battery = -1;
    }

    /** Where the state comes from. A stand-in replaces it in tests, which have no Bluetooth. */
    interface Source {
        void read(Context context, Consumer<State> answer);
    }

    static Source source = BudWidget::readPhone;

    @Override
    public void onReceive(Context context, Intent intent) {
        if (EQ.equals(intent.getAction())) {
            String address = intent.getStringExtra(ADDRESS);
            EqStore store = new EqStore(context);
            store.setOn(address, !store.on(address));
            EqService.sync(context);
            refresh(context, goAsync());
        } else {
            super.onReceive(context, intent);
        }
    }

    /** Also comes after a restart of the phone and after an update of the app. */
    @Override
    public void onUpdate(Context context, AppWidgetManager manager, int[] ids) {
        refresh(context, ids, goAsync());
    }

    @Override
    public void onAppWidgetOptionsChanged(
            Context context, AppWidgetManager manager, int id, Bundle options) {
        refresh(context, new int[] {id}, goAsync());
    }

    static void refresh(Context context) {
        refresh(context, null);
    }

    /** Draws every widget again. Does nothing when there is none. */
    static void refresh(Context context, PendingResult pending) {
        AppWidgetManager manager = AppWidgetManager.getInstance(context);
        refresh(context, manager == null ? new int[0]
                : manager.getAppWidgetIds(new ComponentName(context, BudWidget.class)), pending);
    }

    private static void refresh(Context context, int[] ids, PendingResult pending) {
        if (ids.length == 0) {
            finish(pending);
            return;
        }
        AppWidgetManager manager = AppWidgetManager.getInstance(context);
        source.read(context, state -> {
            try {
                for (int id : ids) {
                    manager.updateAppWidget(id, views(context, state,
                            manager.getAppWidgetOptions(id)));
                }
            } finally {
                finish(pending);
            }
        });
    }

    private static void finish(PendingResult pending) {
        if (pending != null) {
            pending.finish();
        }
    }

    private static void readPhone(Context context, Consumer<State> answer) {
        Buds.connected(context, connected -> {
            State state = new State();
            state.allowed = Buds.allowed(context);
            if (state.allowed) {
                IconStore icons = new IconStore(context);
                SharedPreferences prefs =
                        context.getSharedPreferences("widget", Context.MODE_PRIVATE);
                BluetoothDevice device = EarTileService.pick(connected, icons);
                state.connected = device != null;
                if (device == null) {
                    device = last(Buds.paired(context), prefs.getString(ADDRESS, null), icons);
                } else {
                    prefs.edit().putString(ADDRESS, device.getAddress()).apply();
                }
                if (device != null) {
                    state.address = device.getAddress();
                    state.name = Buds.name(device);
                    state.battery = state.connected ? Buds.battery(device) : -1;
                } else {
                    // Android lists no paired devices while Bluetooth is off.
                    state.address = prefs.getString(ADDRESS, null);
                    state.name = state.address == null ? null : icons.name(state.address);
                }
            }
            answer.accept(state);
        });
    }

    /** The pair shown before, or else one with a chosen icon. */
    private static BluetoothDevice last(
            List<BluetoothDevice> paired, String address, IconStore icons) {
        for (BluetoothDevice device : paired) {
            if (device.getAddress().equals(address)) {
                return device;
            }
        }
        for (BluetoothDevice device : paired) {
            if (icons.has(device.getAddress())) {
                return device;
            }
        }
        return null;
    }

    /** One set of views for each size that the home screen says it needs, such as upright and sideways. */
    private static RemoteViews views(Context context, State state, Bundle options) {
        List<SizeF> sizes = options.getParcelableArrayList(
                AppWidgetManager.OPTION_APPWIDGET_SIZES, SizeF.class);
        if (sizes == null || sizes.isEmpty()) {
            sizes = List.of(new SizeF(60, 60), new SizeF(150, 70), new SizeF(150, 150),
                    new SizeF(250, 70), new SizeF(250, 150));
        }
        Map<SizeF, RemoteViews> all = new HashMap<>();
        for (SizeF size : sizes) {
            if (all.size() < 16) {
                all.put(size, views(context, state, size));
            }
        }
        return new RemoteViews(all);
    }

    static RemoteViews views(Context context, State state, SizeF size) {
        float w = size.getWidth();
        float h = size.getHeight();
        boolean tiny = w < 116;
        boolean square = !tiny && w < 230 && h >= 132;
        // No room for the button beside the picture.
        boolean crowded = square ? w < 130 : w < 200;
        boolean known = state.address != null;
        RemoteViews views = new RemoteViews(context.getPackageName(), tiny ? R.layout.widget_tiny
                : square ? R.layout.widget_square : R.layout.widget_row);
        float round = tiny ? Math.min(w, h) - 16
                : square ? Math.min(72, w - 2 * MARGIN - (crowded ? 0 : 60))
                : Math.min(crowded ? 52 : 64, h - 20);
        badge(context, views, state, Math.max(36, round));
        views.setOnClickPendingIntent(android.R.id.background, open(context, null));

        String detail = !state.allowed ? "Tap to set up"
                : !known ? "No earbuds yet"
                : !state.connected ? "Not connected"
                : state.battery >= 0 ? state.battery + "% battery" : "Connected";
        String name = known && state.name != null ? state.name : context.getString(R.string.app_name);
        views.setContentDescription(android.R.id.background, name + ", " + detail);
        if (tiny) {
            return views;
        }
        views.setTextViewText(R.id.name, name);
        views.setTextViewText(R.id.detail,
                crowded && !square && state.connected && state.battery >= 0
                        ? state.battery + "%" : detail);

        boolean pill = known && !crowded;
        views.setViewVisibility(R.id.eq, pill ? View.VISIBLE : View.GONE);
        // What is left for the curve below or between the other parts.
        float words = 38 * context.getResources().getConfiguration().fontScale;
        float top = Math.max(pill ? 48 : 36, round);
        float room = h - 2 * MARGIN - (square ? top + words + 14 : Math.max(top, words) + 10);
        boolean curve = known && room >= 24;
        views.setViewVisibility(R.id.curve, curve ? View.VISIBLE : View.GONE);
        if (!known) {
            return views;
        }
        EqStore store = new EqStore(context);
        boolean on = store.on(state.address);
        float[] gains = store.gains(state.address);
        if (pill) {
            views.setInt(R.id.eq, "setBackgroundResource",
                    on ? R.drawable.widget_pill_on : R.drawable.widget_pill_off);
            views.setColor(R.id.eq, "setTextColor", on ? R.color.widget_card : R.color.widget_text);
            views.setContentDescription(R.id.eq,
                    "Equalizer for " + name + (on ? ", on" : ", off"));
            // With no curve drawn yet, switching on would change nothing you can hear.
            views.setOnClickPendingIntent(R.id.eq, on || !flat(gains)
                    ? toggle(context, state.address) : open(context, state.address));
        }
        if (curve) {
            float unit = context.getResources().getDisplayMetrics().density;
            views.setImageViewBitmap(R.id.curve, WidgetArt.curve(
                    Math.round((w - 2 * MARGIN) * unit), Math.round(room * unit), unit, gains, on));
            views.setContentDescription(R.id.curve, "Change the equalizer");
            views.setOnClickPendingIntent(R.id.curve, open(context, state.address));
        }
        return views;
    }

    /** The picture on its light circle, with the battery as a ring around it. */
    private static void badge(Context context, RemoteViews views, State state, float round) {
        float unit = context.getResources().getDisplayMetrics().density;
        views.setViewLayoutWidth(R.id.badge, round, TypedValue.COMPLEX_UNIT_DIP);
        views.setViewLayoutHeight(R.id.badge, round, TypedValue.COMPLEX_UNIT_DIP);
        views.setImageViewBitmap(R.id.ring, WidgetArt.ring(Math.round(round * unit), unit,
                state.connected ? state.battery : -1));
        IconStore icons = new IconStore(context);
        Bitmap picture = state.address == null ? null : icons.large(state.address);
        if (picture == null) {
            Bitmap shape = state.address == null ? null : icons.bitmap(state.address);
            picture = WidgetArt.dark(shape != null ? shape : IconStore.render(context, Shape.TIPS));
        }
        views.setImageViewBitmap(R.id.picture, picture);
        int inset = Math.round(round * 0.13f * unit);
        views.setViewPadding(R.id.picture, inset, inset, inset, inset);
        views.setInt(R.id.picture, "setImageAlpha",
                state.connected || state.address == null ? 255 : 110);
    }

    private static boolean flat(float[] gains) {
        for (float gain : gains) {
            if (gain != 0) {
                return false;
            }
        }
        return true;
    }

    /** Opens the app, straight at the equalizer when there is an address. */
    private static PendingIntent open(Context context, String address) {
        Intent intent = new Intent(context, MainActivity.class)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP)
                .putExtra(MainActivity.OPEN_EQ, address);
        return PendingIntent.getActivity(context, address == null ? 10 : 11, intent,
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
    }

    private static PendingIntent toggle(Context context, String address) {
        return PendingIntent.getBroadcast(context, 12, new Intent(context, BudWidget.class)
                        .setAction(EQ).putExtra(ADDRESS, address)
                        .addFlags(Intent.FLAG_RECEIVER_FOREGROUND),
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
    }
}

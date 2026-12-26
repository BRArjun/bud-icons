package app.budicons;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.appwidget.AppWidgetProviderInfo;
import android.bluetooth.BluetoothDevice;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.os.Bundle;
import android.util.SizeF;
import android.util.TypedValue;
import android.widget.RemoteViews;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/**
 * The home screen widget: one card with a cell for the left bud, the right bud, the case and the
 * equalizer. The slice behind an icon is its battery. While the earbuds aren't connected there is
 * only an outline of each. A faded icon is one that isn't telling its level while the others are,
 * such as a closed case. Android wakes the widget when earbuds connect, disconnect or report their battery
 * (see BudsReceiver), and LevelService when they told their separate levels.
 */
public class BudWidget extends AppWidgetProvider {
    static final String EQ = "app.budicons.WIDGET_EQ";
    static final String ADDRESS = "address";
    /** A cell smaller than this is too small to tap. */
    private static final int TAP = 48;
    /** Below this, one icon for the pair says more than three tiny ones. */
    static final int LEAST = 38;
    private static final int FADED = 90;
    /** A picture loses its shape sooner than a drawing. Its slice fades too, or it would shine through. */
    private static final int FADED_PHOTO = 150;
    private static final int FADED_FILL = 100;
    /** How thick an outline is, where the whole picture is 1. */
    private static final float OUTLINE = 0.05f;

    /** Counts the questions and tells which one the widget shows. Both only on the main thread. */
    private static int asked;
    private static int shown;
    private static State newest;

    /** What the widget shows. No address means that there are no earbuds to show. */
    static final class State {
        boolean allowed;
        String address;
        String name;
        boolean connected;
        /** The one level that Android has for the pair, or below 0 when it has none. */
        int battery = -1;
        /** What the earbuds themselves told. */
        LevelStore.Known levels = new LevelStore.Known();
        Shape shape = Shape.TIPS;
    }

    /** One place on the card. */
    private static final class Cell {
        final int icon;
        /** In percent, or below 0 for no slice. */
        final int percent;
        /** Not connected, so only an outline. */
        final boolean off;
        final boolean faded;
        /** The equalizer's cell, which has a tap of its own. */
        final boolean equalizer;
        /** Shown in place of the icon, or null. */
        final Bitmap photo;

        Cell(int icon, Bitmap photo, int percent, boolean off, boolean faded, boolean equalizer) {
            this.icon = icon;
            this.photo = photo;
            this.percent = percent;
            this.off = off;
            this.faded = faded;
            this.equalizer = equalizer;
        }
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
        refresh(context, manager == null ? new int[0] : ids(context, manager), pending);
    }

    /** Both kinds, the one with drawings and the one with pictures. */
    private static int[] ids(Context context, AppWidgetManager manager) {
        int[] drawn = manager.getAppWidgetIds(new ComponentName(context, BudWidget.class));
        int[] photo = manager.getAppWidgetIds(new ComponentName(context, PhotoWidget.class));
        int[] all = Arrays.copyOf(drawn, drawn.length + photo.length);
        System.arraycopy(photo, 0, all, drawn.length, photo.length);
        return all;
    }

    static boolean placed(Context context) {
        AppWidgetManager manager = AppWidgetManager.getInstance(context);
        return manager != null && ids(context, manager).length > 0;
    }

    private static boolean isPhoto(Context context, AppWidgetManager manager, int id) {
        AppWidgetProviderInfo info = manager.getAppWidgetInfo(id);
        return info != null && info.provider.equals(new ComponentName(context, PhotoWidget.class));
    }

    private static void refresh(Context context, int[] ids, PendingResult pending) {
        if (ids.length == 0) {
            finish(pending);
            return;
        }
        AppWidgetManager manager = AppWidgetManager.getInstance(context);
        int number = ++asked;
        source.read(context, answer -> {
            // Bluetooth may answer an older question last, when the earbuds are long gone.
            if (number >= shown) {
                shown = number;
                newest = answer;
            }
            State state = newest;
            try {
                IconStore.Photos photos = null;
                for (int id : ids) {
                    boolean photo = isPhoto(context, manager, id);
                    if (photo && photos == null) {
                        photos = new IconStore(context).photos(state.address);
                    }
                    manager.updateAppWidget(id, views(context, state, photo ? photos : null,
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
                LevelStore levels = new LevelStore(context);
                if (device != null) {
                    state.address = device.getAddress();
                    state.name = Buds.name(device);
                    state.battery = state.connected ? Buds.battery(device) : -1;
                } else {
                    // Android lists no paired devices while Bluetooth is off.
                    state.address = prefs.getString(ADDRESS, null);
                    state.name = state.address == null ? null : icons.name(state.address);
                }
                if (state.connected) {
                    LevelService.soon(context, device);
                } else {
                    LevelService.stop(context);
                    levels.disconnected(state.address);
                }
                state.levels = levels.read(state.address);
                Shape chosen = icons.shape(state.address);
                if (chosen != null) {
                    state.shape = chosen;
                } else if (device != null) {
                    state.shape = Shape.guess(device.getBluetoothClass(), device.getName(),
                            state.levels.separate);
                    prefs.edit().putString("shape", state.shape.name()).apply();
                } else if (state.address != null) {
                    // With Bluetooth off there is no device to look at, so this is from last time.
                    state.shape = Shape.valueOf(prefs.getString("shape", Shape.TIPS.name()));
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
    private static RemoteViews views(
            Context context, State state, IconStore.Photos photos, Bundle options) {
        Map<SizeF, RemoteViews> all = new HashMap<>();
        for (SizeF size : sizes(options)) {
            if (all.size() < 16) {
                all.put(size, views(context, state, photos, size));
            }
        }
        return new RemoteViews(all);
    }

    /** The sizes that the home screen says it needs, or a few usual ones when it says none. */
    static List<SizeF> sizes(Bundle options) {
        List<SizeF> sizes = options.getParcelableArrayList(
                AppWidgetManager.OPTION_APPWIDGET_SIZES, SizeF.class);
        return sizes != null && !sizes.isEmpty() ? sizes
                : List.of(new SizeF(60, 60), new SizeF(150, 70), new SizeF(150, 150),
                        new SizeF(250, 70), new SizeF(250, 150));
    }

    /** With pictures where there are some, and with drawings where photos is null. */
    static RemoteViews views(
            Context context, State state, IconStore.Photos photos, SizeF size) {
        RemoteViews card = new RemoteViews(context.getPackageName(), R.layout.widget_grid);
        card.setOnClickPendingIntent(android.R.id.background, open(context, null));
        card.setContentDescription(android.R.id.background, words(context, state));

        float edge = Math.min(size.getWidth(), size.getHeight()) * 0.055f;
        float w = size.getWidth() - 2 * edge;
        float h = size.getHeight() - 2 * edge;
        List<Cell> cells = cells(context, state, photos);
        int columns = columns(cells.size(), w, h);
        if (cells.size() > 1 && side(cells.size(), columns, w, h) < TAP) {
            cells.remove(cells.size() - 1);
            columns = columns(cells.size(), w, h);
        }
        if (cells.size() > 1 && side(cells.size(), columns, w, h) < LEAST) {
            cells = List.of(pair(state, photos));
            columns = 1;
        }
        int rows = (cells.size() + columns - 1) / columns;
        float side = side(cells.size(), columns, w, h);
        // In a long card the cells move apart, but not so far that they no longer belong together.
        float cellWidth = Math.min(w / columns, side * 1.4f);
        float cellHeight = Math.min(h / rows, side * 1.4f);
        // The home screen keeps the views of the last update and would add these below them.
        card.removeAllViews(R.id.grid);
        for (int row = 0; row < rows; row++) {
            RemoteViews line = new RemoteViews(context.getPackageName(), R.layout.widget_line);
            for (int i = row * columns; i < Math.min(cells.size(), (row + 1) * columns); i++) {
                line.addView(R.id.line, cell(context, state, cells.get(i), photos != null,
                        side, cellWidth, cellHeight));
            }
            card.addView(R.id.grid, line);
        }
        return card;
    }

    /** How large a square cell can be. */
    private static float side(int cells, int columns, float w, float h) {
        return Math.min(w / columns, h / ((cells + columns - 1) / columns));
    }

    /** The number of columns that gives the largest cells. */
    private static int columns(int cells, float w, float h) {
        int best = 1;
        for (int columns = 2; columns <= cells; columns++) {
            if (side(cells, columns, w, h) > side(cells, best, w, h)) {
                best = columns;
            }
        }
        return best;
    }

    /** What there is to show. Only levels that were really told get a slice. */
    private static List<Cell> cells(Context context, State state, IconStore.Photos photos) {
        List<Cell> cells = new ArrayList<>();
        LevelStore.Known levels = state.levels;
        // When the separate levels can't be had now, the pair's one level is better than none.
        boolean separate = levels.separate && state.shape.left != 0
                && (levels.buds() || levels.misses == 0 || state.battery < 0);
        // A picture of both buds that can't be taken apart stays whole.
        if (separate && (photos == null || photos.parts[BudLevels.LEFT] != null)) {
            cells.add(part(state, photos, BudLevels.LEFT, state.shape.left));
            cells.add(part(state, photos, BudLevels.RIGHT, state.shape.right));
            cells.add(part(state, photos, BudLevels.CASE, R.drawable.part_case));
        } else {
            cells.add(pair(state, photos));
            if (photos != null && (separate || photos.parts[BudLevels.CASE] != null)) {
                cells.add(part(state, photos, BudLevels.CASE, R.drawable.part_case));
            }
        }
        if (state.address != null) {
            boolean on = new EqStore(context).on(state.address);
            cells.add(new Cell(on ? R.drawable.widget_dots_on : R.drawable.widget_dots_off,
                    null, -1, false, on && !state.connected, true));
        }
        return cells;
    }

    private static Cell part(State state, IconStore.Photos photos, int part, int icon) {
        boolean told = state.connected && state.levels.now[part];
        // Before the first answer the buds are connected, only their level isn't known yet.
        boolean waiting = state.connected && state.levels.answered == 0 && part != BudLevels.CASE;
        return new Cell(icon, photos == null ? null : photos.parts[part],
                state.connected ? state.levels.percent[part] : -1,
                !state.connected, !told && !waiting, false);
    }

    /** One icon for both buds, with the lower of their levels. */
    private static Cell pair(State state, IconStore.Photos photos) {
        int left = state.levels.now[BudLevels.LEFT] ? state.levels.percent[BudLevels.LEFT] : -1;
        int right = state.levels.now[BudLevels.RIGHT] ? state.levels.percent[BudLevels.RIGHT] : -1;
        int percent = left < 0 ? right : right < 0 ? left : Math.min(left, right);
        return new Cell(state.shape.drawable, photos == null ? null : photos.pair,
                !state.connected ? -1 : percent >= 0 ? percent : state.battery,
                !state.connected, false, false);
    }

    private static RemoteViews cell(
            Context context, State state, Cell cell, boolean photos, float side, float width,
            float height) {
        RemoteViews views = new RemoteViews(context.getPackageName(),
                photos && !cell.equalizer ? R.layout.widget_photo_cell : R.layout.widget_cell);
        size(views, R.id.cell, width, height);
        float round = side * 0.92f;
        size(views, R.id.fill, round, round);
        if (cell.percent > 0) {
            float unit = context.getResources().getDisplayMetrics().density;
            views.setImageViewBitmap(R.id.fill,
                    WidgetArt.slice(Math.round(round * unit), cell.percent));
        }
        // The shapes of the whole pair reach closer to their edges than those of one part.
        float icon = side * (cell.photo != null
                ? cell.icon == R.drawable.part_case ? 0.56f : 0.64f : cell.equalizer || cell.icon == state.shape.drawable ? 0.4f : 0.46f);
        size(views, R.id.icon, icon, icon);
        boolean pair = cell.icon == state.shape.drawable;
        if (cell.off) {
            // Not the same picture in another shade: that is hard to tell apart on dark earbuds.
            views.setInt(R.id.fill, "setBackgroundColor", Color.TRANSPARENT);
            views.setImageViewBitmap(R.id.icon, cell.photo != null && !WidgetArt.box(cell.photo)
                    ? WidgetArt.outline(cell.photo, OUTLINE * 0.64f / (icon / side))
                    : WidgetArt.outline(context, cell.icon, pair ? 0.055f : 0.07f));
            views.setColorStateList(R.id.icon, "setImageTintList", R.color.widget_off);
            return views;
        }
        if (cell.photo != null) {
            views.setImageViewBitmap(R.id.icon, cell.photo);
        } else {
            views.setImageViewResource(R.id.icon, cell.icon);
            if (pair) {
                views.setColorStateList(R.id.icon, "setImageTintList", R.color.widget_text);
            }
        }
        if (cell.faded) {
            views.setInt(R.id.icon, "setImageAlpha", cell.photo != null ? FADED_PHOTO : FADED);
            if (photos && !cell.equalizer) {
                views.setInt(R.id.fill, "setImageAlpha", FADED_FILL);
            }
        }
        if (cell.equalizer) {
            EqStore store = new EqStore(context);
            boolean on = store.on(state.address);
            views.setContentDescription(R.id.cell, "Equalizer, " + (on ? "on" : "off"));
            // With no curve drawn yet, switching on would change nothing you can hear.
            views.setOnClickPendingIntent(R.id.cell, on || !flat(store.gains(state.address))
                    ? toggle(context, state.address) : open(context, state.address));
        }
        return views;
    }

    private static void size(RemoteViews views, int id, float width, float height) {
        views.setViewLayoutWidth(id, width, TypedValue.COMPLEX_UNIT_DIP);
        views.setViewLayoutHeight(id, height, TypedValue.COMPLEX_UNIT_DIP);
    }

    /** The same in words, for a screen reader. */
    private static String words(Context context, State state) {
        String name = state.address != null && state.name != null
                ? state.name : context.getString(R.string.app_name);
        return name + ", " + (!state.allowed ? "tap to set up"
                : state.address == null ? "no earbuds yet"
                : !state.connected ? "not connected"
                : state.levels.buds() ? levels(state.levels)
                : state.battery >= 0 ? state.battery + "% battery" : "connected");
    }

    /** Such as "Left 80%, right 75%, case 60% earlier". Leaves out what isn't known. */
    static String levels(LevelStore.Known known) {
        String[] names = {"left", "right", "case"};
        StringBuilder words = new StringBuilder();
        for (int part = 0; part < 3; part++) {
            if (known.percent[part] >= 0) {
                words.append(words.length() == 0 ? "" : ", ").append(names[part]).append(' ')
                        .append(known.percent[part]).append('%')
                        .append(!known.now[part] ? " earlier"
                                : known.charging[part] ? " charging" : "");
            }
        }
        if (words.length() > 0) {
            words.setCharAt(0, Character.toUpperCase(words.charAt(0)));
        }
        return words.toString();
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

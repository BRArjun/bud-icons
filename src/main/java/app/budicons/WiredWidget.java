package app.budicons;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.util.SizeF;
import android.widget.RemoteViews;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * The home screen widget for wired headphones. Faded while nothing is plugged in, like the earbuds
 * in the other widgets. PlugService tells it about the plug. Without that it always looks the same.
 */
public final class WiredWidget extends AppWidgetProvider {
    private static final int FADED = 90;

    /** Also comes after a restart of the phone and after an update of the app. */
    @Override
    public void onUpdate(Context context, AppWidgetManager manager, int[] ids) {
        draw(context, manager, ids);
        PlugService.sync(context);
    }

    @Override
    public void onAppWidgetOptionsChanged(
            Context context, AppWidgetManager manager, int id, Bundle options) {
        draw(context, manager, new int[] {id});
    }

    /** The last one is gone, so nobody has to watch the plug any more. */
    @Override
    public void onDisabled(Context context) {
        PlugService.sync(context);
    }

    private static int[] ids(Context context) {
        AppWidgetManager manager = AppWidgetManager.getInstance(context);
        return manager == null ? new int[0]
                : manager.getAppWidgetIds(new ComponentName(context, WiredWidget.class));
    }

    static boolean placed(Context context) {
        return ids(context).length > 0;
    }

    static void refresh(Context context) {
        draw(context, AppWidgetManager.getInstance(context), ids(context));
    }

    private static void draw(Context context, AppWidgetManager manager, int[] ids) {
        Boolean plugged = PlugService.plugged(context);
        for (int id : ids) {
            draw(context, manager, id, manager.getAppWidgetOptions(id), plugged);
        }
    }

    private static void draw(Context context, AppWidgetManager manager, int id, Bundle options,
            Boolean plugged) {
        Map<SizeF, RemoteViews> all = new HashMap<>();
        for (SizeF size : BudWidget.sizes(options)) {
            if (all.size() < 16) {
                all.put(size, views(context, size, plugged));
            }
        }
        manager.updateAppWidget(id, new RemoteViews(all));
    }

    static RemoteViews views(Context context, SizeF size, Boolean plugged) {
        RemoteViews card = new RemoteViews(context.getPackageName(), R.layout.widget_wired);
        card.setImageViewResource(R.id.icon, drawing(size.getWidth(), size.getHeight()));
        card.setInt(R.id.icon, "setImageAlpha", Boolean.FALSE.equals(plugged) ? FADED : 255);
        card.setContentDescription(android.R.id.background,
                context.getString(R.string.wired_widget_name) + (plugged == null ? ""
                        : plugged ? ", plugged in" : ", not plugged in"));
        card.setOnClickPendingIntent(android.R.id.background, PendingIntent.getActivity(context, 13,
                new Intent(context, MainActivity.class).addFlags(
                        Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP),
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT));
        return card;
    }

    /** The whole cable in two rows or in one, whichever is larger, or the simple icon. */
    static int drawing(float width, float height) {
        float square = Math.min(width, height) / 2;
        float row = Math.min(width / 3, height);
        return Math.max(square, row) < BudWidget.LEAST ? R.drawable.wired_small
                : row > square ? R.drawable.wired_row : R.drawable.wired_whole;
    }
}

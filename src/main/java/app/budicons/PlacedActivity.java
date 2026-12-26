package app.budicons;

import android.app.Activity;
import android.appwidget.AppWidgetManager;
import android.content.Intent;
import android.os.Bundle;

/**
 * Has no screen of its own. The home screen opens it when you place a wired widget from its list,
 * because Android lets an app start watching the plug only while the app itself is open.
 */
public final class PlacedActivity extends Activity {
    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        int id = getIntent().getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID,
                AppWidgetManager.INVALID_APPWIDGET_ID);
        setResult(RESULT_OK, new Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id));
        WiredWidget.refresh(this);
        PlugService.sync(this);
        finish();
    }
}

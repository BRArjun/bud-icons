/*
 * From Android. Copyright (C) The Android Open Source Project.
 * Licensed under the Apache License, Version 2.0, see licenses/Apache-2.0.txt.
 * Changed for Bud Icons: shortened to the parts it calls, for building only. The phone supplies
 * the real class.
 */
package android.service.quicksettings;
public class TileService extends android.app.Service {
    public void onStartListening() {}
    public void onStopListening() {}
    public void onClick() {}
    public final Tile getQsTile() { return null; }
    public final void startActivityAndCollapse(android.content.Intent intent) {}
    public final void startActivityAndCollapse(android.app.PendingIntent intent) {}
    @Override public android.os.IBinder onBind(android.content.Intent intent) { return null; }
}

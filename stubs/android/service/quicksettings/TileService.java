package android.service.quicksettings;
/** Compile-only copy of the public API. The phone's own class is used at run time. */
public class TileService extends android.app.Service {
    public void onStartListening() {}
    public void onStopListening() {}
    public void onClick() {}
    public final Tile getQsTile() { return null; }
    public final void startActivityAndCollapse(android.content.Intent intent) {}
    public final void startActivityAndCollapse(android.app.PendingIntent intent) {}
    @Override public android.os.IBinder onBind(android.content.Intent intent) { return null; }
}

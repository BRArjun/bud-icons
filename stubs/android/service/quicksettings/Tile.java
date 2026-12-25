package android.service.quicksettings;
/** Compile-only copy of the public API. The phone's own class is used at run time. */
public final class Tile {
    public static final int STATE_UNAVAILABLE = 0, STATE_INACTIVE = 1, STATE_ACTIVE = 2;
    public void setState(int state) {}
    public void setLabel(CharSequence label) {}
    public void setSubtitle(CharSequence subtitle) {}
    public void setIcon(android.graphics.drawable.Icon icon) {}
    public void updateTile() {}
}

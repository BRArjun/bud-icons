/*
 * From Android. Copyright (C) The Android Open Source Project.
 * Licensed under the Apache License, Version 2.0, see licenses/Apache-2.0.txt.
 * Changed for Bud Icons: shortened to the parts it calls, for building only. The phone supplies
 * the real class.
 */
package android.service.quicksettings;
public final class Tile {
    public static final int STATE_UNAVAILABLE = 0, STATE_INACTIVE = 1, STATE_ACTIVE = 2;
    public void setState(int state) {}
    public void setLabel(CharSequence label) {}
    public void setSubtitle(CharSequence subtitle) {}
    public void setIcon(android.graphics.drawable.Icon icon) {}
    public void updateTile() {}
}

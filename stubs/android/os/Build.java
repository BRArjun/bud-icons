/*
 * From Android. Copyright (C) The Android Open Source Project.
 * Licensed under the Apache License, Version 2.0, see licenses/Apache-2.0.txt.
 * Changed for Bud Icons: shortened to the parts it calls, for building only. The phone supplies
 * the real class.
 */
package android.os;
/** Compile-only: Google's layoutlib jar leaves this class out. */
public class Build {
    public static class VERSION { public static final int SDK_INT = Integer.parseInt("0"); }
}

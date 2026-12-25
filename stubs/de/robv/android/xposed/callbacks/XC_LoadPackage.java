/*
 * From the Xposed API, version 82. Copyright 2013 rovo89, Tungstwenty.
 * Licensed under the Apache License, Version 2.0, see licenses/Apache-2.0.txt.
 * Changed for Bud Icons: shortened to the parts it calls, for building only. LSPosed supplies the
 * real classes on the phone.
 */
package de.robv.android.xposed.callbacks;
public abstract class XC_LoadPackage {
    public static final class LoadPackageParam {
        public String packageName;
        public String processName;
        public ClassLoader classLoader;
    }
}

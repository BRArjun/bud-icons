/*
 * From the Xposed API, version 82. Copyright 2013 rovo89, Tungstwenty.
 * Licensed under the Apache License, Version 2.0, see licenses/Apache-2.0.txt.
 * Changed for Bud Icons: shortened to the parts it calls, for building only. LSPosed supplies the
 * real classes on the phone.
 */
package de.robv.android.xposed;
public final class XposedBridge {
    public static void log(String text) {}
    public static XC_MethodHook.Unhook hookMethod(java.lang.reflect.Member method, XC_MethodHook callback) { return null; }
}

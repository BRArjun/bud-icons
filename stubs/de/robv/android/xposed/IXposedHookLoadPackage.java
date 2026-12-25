package de.robv.android.xposed;
/** Compile-only copy of the Xposed API (version 82). LSPosed supplies the real classes. */
public interface IXposedHookLoadPackage {
    void handleLoadPackage(de.robv.android.xposed.callbacks.XC_LoadPackage.LoadPackageParam param) throws Throwable;
}

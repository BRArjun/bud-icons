package de.robv.android.xposed.callbacks;
/** Compile-only copy of the Xposed API (version 82). */
public abstract class XC_LoadPackage {
    public static final class LoadPackageParam {
        public String packageName;
        public String processName;
        public ClassLoader classLoader;
    }
}

package com.revilodev.avarice.devtools;

import net.neoforged.fml.loading.FMLEnvironment;

public final class DevEnv {
    private static boolean remoteEnabled;
    private DevEnv() { }

    public static void remote(boolean enabled) { remoteEnabled = enabled; }
    public static boolean clientEnabled() { return remoteEnabled || enabled(); }

    public static boolean enabled() {
        if (Debug.active()) return true;
        if (System.getProperty("avarice.devtools") != null) return Boolean.getBoolean("avarice.devtools");
        return !FMLEnvironment.isProduction();
    }
}

package com.revilodev.avarice.devtools;

import net.neoforged.fml.loading.FMLEnvironment;

public final class DevEnv {
    private DevEnv() { }

    public static boolean enabled() {
        if (Debug.active()) return true;
        if (System.getProperty("avarice.devtools") != null) return Boolean.getBoolean("avarice.devtools");
        return !FMLEnvironment.isProduction();
    }
}

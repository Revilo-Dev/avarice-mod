package com.revilodev.avarice.devtools;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class DevEnvTest {
    @Test void serverPermissionEnablesClientHelpersWithoutEnablingServerTools() {
        var previous = System.getProperty("avarice.devtools");
        try {
            System.setProperty("avarice.devtools", "false");
            DevEnv.remote(false);
            assertFalse(DevEnv.clientEnabled());
            DevEnv.remote(true);
            assertTrue(DevEnv.clientEnabled());
            assertFalse(DevEnv.enabled());
            DevEnv.remote(false);
            assertFalse(DevEnv.clientEnabled());
        } finally {
            DevEnv.remote(false);
            if (previous == null) System.clearProperty("avarice.devtools"); else System.setProperty("avarice.devtools", previous);
        }
    }
    @Test void dungeonToolsKeepBothCommandPaths() {
        var previous = System.getProperty("avarice.devtools");
        try {
            System.setProperty("avarice.devtools", "false");
            var dispatcher = new com.mojang.brigadier.CommandDispatcher<net.minecraft.commands.CommandSourceStack>();
            var registries = net.minecraft.core.RegistryAccess.fromRegistryOfRegistries(net.minecraft.core.registries.BuiltInRegistries.REGISTRY);
            com.revilodev.avarice.world.AvariceServerEvents.registerCommands(new net.neoforged.neoforge.event.RegisterCommandsEvent(dispatcher,
                    net.minecraft.commands.Commands.CommandSelection.ALL, net.minecraft.commands.CommandBuildContext.simple(registries, net.minecraft.world.flag.FeatureFlags.DEFAULT_FLAGS)));
            var dev = dispatcher.getRoot().getChild("avarice").getChild("dev");
            for (String path : new String[]{"structure", "dungeon"}) {
                var node = dev.getChild(path);
                assertNotNull(node.getChild("save").getChild("all").getCommand());
                assertNotNull(node.getChild("reset").getChild("all").getCommand());
                assertNotNull(node.getChild("validate").getCommand());
            }
            assertNotNull(dev.getChild("dungeon").getChild("reset").getCommand());
        } finally { if (previous == null) System.clearProperty("avarice.devtools"); else System.setProperty("avarice.devtools", previous); }
    }
    @Test void explicitSettingOverridesTheLaunchEnvironment() {
        var previous = System.getProperty("avarice.devtools");
        try {
            System.setProperty("avarice.devtools", "true"); assertTrue(DevEnv.enabled());
            System.setProperty("avarice.devtools", "false"); assertFalse(DevEnv.enabled());
            System.clearProperty("avarice.devtools"); assertEquals(!net.neoforged.fml.loading.FMLEnvironment.isProduction(), DevEnv.enabled());
        } finally { if (previous == null) System.clearProperty("avarice.devtools"); else System.setProperty("avarice.devtools", previous); }
    }
}

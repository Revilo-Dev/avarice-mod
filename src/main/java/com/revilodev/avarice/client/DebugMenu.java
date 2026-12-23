package com.revilodev.avarice.client;

import com.revilodev.avarice.network.DebugPayload;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.network.chat.Component;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ScreenEvent;

@EventBusSubscriber(modid = "avarice", value = Dist.CLIENT)
public final class DebugMenu {
    private static boolean enabled;
    private DebugMenu() { }
    public static boolean enabled() { return enabled; }
    public static void apply(DebugPayload payload) { enabled = payload.enabled(); com.revilodev.avarice.devtools.DevEnv.remote(enabled); com.revilodev.avarice.devtools.Debug.logging(enabled); }
    @SubscribeEvent public static void logout(net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent.LoggingOut event) { enabled = false; com.revilodev.avarice.devtools.DevEnv.remote(false); com.revilodev.avarice.devtools.Debug.logging(false); }
    @SubscribeEvent public static void init(ScreenEvent.Init.Post event) {
        if (!enabled || !(event.getScreen() instanceof PauseScreen screen)) return;
        String[] labels = {"Enter Abyss", "Enter Build World", "Enter Tower", "New Tower Run", "New Loadout"};
        String[] actions = {"abyss", "build", "dungeon", "new", "loadout"};
        int x = Math.min(screen.width - 126, screen.width / 2 + 108), y = screen.height / 2 - 48;
        for (int i = 0; i < labels.length; i++) {
            String action = actions[i];
            event.addListener(Button.builder(Component.literal(labels[i]), b -> {
                var minecraft = Minecraft.getInstance();
                if (minecraft.getConnection() != null) minecraft.getConnection().sendCommand("avarice debug travel " + action);
                com.revilodev.avarice.client.ui.ClientScreenAccess.open(null);
            }).bounds(x, y + i * 24, 120, 20).build());
        }
    }
}

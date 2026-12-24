package com.revilodev.avarice.client.ui;

import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ScreenEvent;

@EventBusSubscriber(modid = "avarice", value = Dist.CLIENT)
public final class MagnetInput {
    @SubscribeEvent(priority = EventPriority.HIGHEST, receiveCanceled = true)
    public static void press(ScreenEvent.MouseButtonPressed.Pre event) {
        if (event.getScreen() instanceof InventoryOverrideScreen screen && screen.configureMagnet(event.getMouseButtonEvent())) event.setCanceled(true);
    }
}

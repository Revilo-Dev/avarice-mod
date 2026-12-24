package com.revilodev.avarice.client.ui;

import net.minecraft.network.chat.Component;
import net.minecraft.ChatFormatting;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;

@EventBusSubscriber(modid = "avarice", value = Dist.CLIENT)
public final class JunkTooltip {
    @SubscribeEvent public static void tooltip(ItemTooltipEvent event) {
        if (event.getItemStack().getItem() instanceof com.revilodev.avarice.item.MagnetItem) {
            var player = net.minecraft.client.Minecraft.getInstance().player;
            boolean equipped = false;
            if (player != null && com.revilodev.avarice.client.ui.ClientScreenAccess.current() instanceof InventoryOverrideScreen screen) {
                equipped = screen.getMenu().getSlot(40).getItem() == event.getItemStack();
            }
            if (!equipped) event.getToolTip().add(Component.literal("Cannot be extracted from the tower").withStyle(ChatFormatting.RED));
        }
        if (event.getItemStack().is(com.revilodev.avarice.item.MagnetFilter.JUNK))
            event.getToolTip().add(Component.literal("Category: Junk").withStyle(ChatFormatting.GRAY));
    }
}

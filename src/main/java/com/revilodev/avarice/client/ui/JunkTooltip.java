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
        if (event.getItemStack().is(com.revilodev.avarice.item.MagnetFilter.JUNK))
            event.getToolTip().add(Component.literal("Category: Junk").withStyle(ChatFormatting.GRAY));
    }
}

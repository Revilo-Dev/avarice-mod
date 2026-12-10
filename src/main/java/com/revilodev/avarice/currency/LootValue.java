package com.revilodev.avarice.currency;

import com.revilodev.avarice.shop.GatewaySellValues;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FontDescription;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;

@EventBusSubscriber(modid = "avarice")
public final class LootValue {
    private LootValue() { }

    public static long value(ItemStack stack) {
        return GatewaySellValues.stackValue(stack);
    }

    public static int unitValue(ItemStack stack) {
        return GatewaySellValues.unitValue(stack);
    }

    public static boolean isSellable(ItemStack stack) {
        return GatewaySellValues.isSellable(stack);
    }

    @SubscribeEvent
    public static void tooltip(ItemTooltipEvent event) {
        ItemStack stack = event.getItemStack();
        int unit = unitValue(stack);
        if (unit > 0) {
            Component icon = Component.literal("\uE000").withStyle(style -> style.withFont(
                    new FontDescription.Resource(Identifier.fromNamespaceAndPath("avarice", "coin"))));
            event.getToolTip().add(Component.empty().append(icon)
                    .append(Component.literal(" " + unit).withStyle(ChatFormatting.GOLD)));
        }
    }
}

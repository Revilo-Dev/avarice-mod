package com.revilodev.avarice.currency;

import com.revilodev.avarice.datagen.AvariceTags;
import java.util.Map;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FontDescription;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;

@EventBusSubscriber(modid = "avarice")
public final class LootValue {
    private static final int DEFAULT_LOOT_VALUE = 10;
    private static final Map<Item, Integer> VALUES = Map.of(
            Items.GOLD_INGOT, 150, Items.COPPER_INGOT, 40, Items.IRON_INGOT, 100,
            Items.DIAMOND, 300, Items.EMERALD, 200, Items.ROTTEN_FLESH, 5, Items.BONE, 10);

    private LootValue() { }

    public static long value(ItemStack stack) {
        return unitValue(stack) * (long) stack.getCount();
    }

    public static int unitValue(ItemStack stack) {
        int value = VALUES.getOrDefault(stack.getItem(), 0);
        return value > 0 ? value : stack.is(AvariceTags.Items.LOOT) ? DEFAULT_LOOT_VALUE : 0;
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

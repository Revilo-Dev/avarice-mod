package com.revilodev.avarice.inventory;

import com.revilodev.avarice.item.PaxelItem;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;

@EventBusSubscriber(modid = "avarice")
public final class Mining {
    private Mining() { }
    public static boolean equipped(Player player) {
        return !player.isCreative() && player.getInventory().getItem(AvariceInventoryMenu.PAXEL_SLOT).getItem() instanceof PaxelItem;
    }
    public static ItemStack tool(Player player, ItemStack held) {
        return equipped(player) ? player.getInventory().getItem(AvariceInventoryMenu.PAXEL_SLOT) : held;
    }
    @SubscribeEvent public static void speed(net.neoforged.neoforge.event.entity.player.PlayerEvent.BreakSpeed event) {
        var player = event.getEntity();
        var tool = tool(player, player.getMainHandItem());
        if (!equipped(player) || tool == player.getMainHandItem()) return;
        double bonus = net.revilodev.runic.stat.RuneStats.get(tool).get(net.revilodev.runic.stat.RuneStatType.MINING_SPEED);
        event.setNewSpeed((float)(event.getNewSpeed() * (1 + bonus / 100D)));
    }
}

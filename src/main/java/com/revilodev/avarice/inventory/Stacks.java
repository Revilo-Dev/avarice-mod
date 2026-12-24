package com.revilodev.avarice.inventory;

import com.revilodev.avarice.knowledge.Research;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;

@EventBusSubscriber(modid = "avarice")
public final class Stacks {
    private Stacks() { }
    public static int capacity(Player player) {
        int ranks = 0;
        while (ranks < 4 && Research.knows(player, "avarice:inventory_space_" + (ranks + 1))) ranks++;
        return 64 * (ranks + 1);
    }
    public static void apply(Player player, ItemStack stack) {
        if (stack.getItem() instanceof com.revilodev.avarice.item.HeartStone) com.revilodev.avarice.item.HeartStone.normalize(stack);
        if (stack.isEmpty() || stack.isDamageableItem() || stack.getItem() instanceof net.revilodev.runic.item.custom.RuneItem
                || stack.getItem() instanceof com.revilodev.avarice.item.Pouch) return;
        int normal = stack.getItem().getDefaultInstance().getMaxStackSize();
        if (normal < 64) return;
        int limit = capacity(player);
        if (stack.getMaxStackSize() != limit) stack.set(DataComponents.MAX_STACK_SIZE, limit);
    }
    public static void prepare(Player player, net.minecraft.world.inventory.AbstractContainerMenu menu) {
        for (var slot : menu.slots) if (slot.getItem().getCount() <= capacity(player)) apply(player, slot.getItem());
        apply(player, menu.getCarried());
    }
    @SubscribeEvent public static void tick(net.neoforged.neoforge.event.tick.PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof net.minecraft.server.level.ServerPlayer player) || player.tickCount % 5 != 0) return;
        var inventory = player.getInventory();
        for (int i = 0; i < inventory.getContainerSize(); i++) {
            var stack = inventory.getItem(i);
            apply(player, stack);
            if (!stack.isEmpty() && stack.getCount() > stack.getMaxStackSize()) {
                var excess = stack.split(stack.getCount() - stack.getMaxStackSize());
                inventory.add(excess);
                if (!excess.isEmpty()) {
                    int moved = com.revilodev.avarice.stash.Stash.get(player).deposit(player, excess);
                    excess.shrink(moved);
                    if (!excess.isEmpty()) player.drop(excess, false, net.minecraft.util.Prediction.SERVER_ONLY);
                }
            }
        }
        apply(player, player.containerMenu.getCarried());
        inventory.setChanged();
    }
}

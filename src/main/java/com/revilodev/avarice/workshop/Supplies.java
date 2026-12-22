package com.revilodev.avarice.workshop;

import com.revilodev.avarice.stash.Stash;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

public final class Supplies {
    private Supplies() { }
    public static long count(ServerPlayer player, ItemStack item) { return count(player, item, true); }
    public static long materials(ServerPlayer player, ItemStack item) { return count(player, item, false); }
    private static boolean matches(ItemStack a, ItemStack b, boolean exact) { return exact ? ItemStack.isSameItemSameComponents(a, b) : a.is(b.getItem()); }
    private static long count(ServerPlayer player, ItemStack item, boolean exact) {
        long total = 0;
        for (int i = 0; i < 41; i++) {
            var stack = player.getInventory().getItem(i);
            if (matches(stack, item, exact)) total += stack.getCount();
        }
        for (var entry : Stash.get(player).entries(player)) if (matches(entry.item(), item, exact)) total += entry.count();
        return total;
    }
    public static boolean take(ServerPlayer player, ItemStack item, int count) { return take(player, item, count, true); }
    public static boolean takeMaterials(ServerPlayer player, ItemStack item, int count) { return take(player, item, count, false); }
    private static boolean take(ServerPlayer player, ItemStack item, int count, boolean exact) {
        if (count < 1 || count(player, item, exact) < count) return false;
        int remaining = count;
        for (int i = 0; i < 41 && remaining > 0; i++) {
            var stack = player.getInventory().getItem(i);
            if (!matches(stack, item, exact)) continue;
            int removed = Math.min(remaining, stack.getCount());
            stack.shrink(removed); remaining -= removed;
        }
        for (var entry : Stash.get(player).entries(player)) {
            if (remaining <= 0) break;
            if (!matches(entry.item(), item, exact)) continue;
            int removed = (int)Math.min(remaining, entry.count());
            Stash.get(player).takeExact(player, entry.item(), removed); remaining -= removed;
        }
        player.getInventory().setChanged();
        return true;
    }
}

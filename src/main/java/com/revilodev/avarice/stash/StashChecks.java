package com.revilodev.avarice.stash;

import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.*;
import net.minecraft.world.level.GameType;

public final class StashChecks {
    private StashChecks() { }
    private static void require(boolean condition, String message) { if (!condition) throw new IllegalStateException(message); }
    private static long count(Stash stash, ServerPlayer player, Item item) {
        return stash.entries(player).stream().filter(entry -> entry.item().is(item)).mapToLong(Stash.Entry::count).sum();
    }
    private static void fill(ServerPlayer player) {
        for (int slot = 0; slot < 36; slot++) if (!com.revilodev.avarice.inventory.SlotRules.equipment(slot))
            player.getInventory().setItem(slot, new ItemStack(Items.COBBLESTONE, Items.COBBLESTONE.getDefaultMaxStackSize()));
        player.getInventory().setItem(3, new ItemStack(Items.IRON_SWORD));
        player.getInventory().setItem(5, new ItemStack(Items.GOLDEN_APPLE));
    }
    public static void check(GameTestHelper helper) {
        for (var mode : java.util.List.of(GameType.SURVIVAL, GameType.CREATIVE)) {
            var player = (ServerPlayer) helper.makeMockServerPlayer(mode);
            fill(player);
            var stash = Stash.get(player);
            player.containerMenu.setCarried(new ItemStack(Items.EMERALD, 7));
            require(stash.overflow(player) == 7, "full inventory did not stash overflow in " + mode);
            require(count(stash, player, Items.EMERALD) == 7 && player.containerMenu.getCarried().isEmpty(), "overflow was lost or duplicated");
            require(player.getInventory().getItem(9).is(Items.COBBLESTONE), "automatic overflow moved existing loot");
            player.getInventory().setItem(9, new ItemStack(Items.EMERALD, Items.EMERALD.getDefaultMaxStackSize() - 2));
            player.containerMenu.setCarried(new ItemStack(Items.EMERALD, 7));
            require(stash.overflow(player) == 5, "partial stack space was not used before stashing");
            require(player.getInventory().getItem(9).getCount() == Items.EMERALD.getDefaultMaxStackSize() && count(stash, player, Items.EMERALD) == 12, "partial overflow count changed");
        }
        var player = (ServerPlayer) helper.makeMockServerPlayer(GameType.SURVIVAL);
        var stash = Stash.get(player);
        player.getInventory().setItem(0, new ItemStack(Items.COBBLESTONE, 3));
        player.getInventory().setItem(3, new ItemStack(Items.IRON_SWORD));
        player.getInventory().setItem(5, new ItemStack(Items.GOLDEN_APPLE));
        player.containerMenu.setCarried(new ItemStack(Items.EMERALD, 4));
        require(stash.overflow(player) == 0 && stash.entries(player).isEmpty(), "fitting loot was stashed automatically");
        require(player.getInventory().getItem(0).getCount() == 3, "existing loot was changed before manual stashing");
        require(RunStash.collect(player) == -1 && player.getInventory().getItem(0).getCount() == 3, "unavailable result action stashed items");
        require(stash.collect(player) == 7, "manual stash did not move the kept loot");
        require(stash.collect(player) == 0 && count(stash, player, Items.EMERALD) == 4, "repeated stash duplicated loot");
        require(player.getInventory().getItem(3).is(Items.IRON_SWORD) && player.getInventory().getItem(5).is(Items.GOLDEN_APPLE), "manual stash removed equipped items");
        helper.succeed();
    }
}

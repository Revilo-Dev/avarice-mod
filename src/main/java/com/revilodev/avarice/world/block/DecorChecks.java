package com.revilodev.avarice.world.block;

import com.revilodev.avarice.registry.AvariceBlocks;
import com.revilodev.avarice.registry.AvariceItems;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.WallBlock;

public final class DecorChecks {
    private DecorChecks() { }
    private static void require(boolean condition, String message) {
        if (!condition) throw new IllegalStateException(message);
    }
    public static void check(GameTestHelper helper) {
        int variants = 0;
        for (var entry : AvariceBlocks.DECOR.entrySet()) {
            var block = entry.getValue().get();
            var state = block.defaultBlockState();
            if (entry.getKey().endsWith("_stairs")) {
                require(block instanceof StairBlock && state.is(net.minecraft.tags.BlockTags.STAIRS), "stairs registration or tag is missing " + entry.getKey());
                variants++;
            } else if (entry.getKey().endsWith("_slab")) {
                require(block instanceof SlabBlock && state.is(net.minecraft.tags.BlockTags.SLABS), "slab registration or tag is missing " + entry.getKey());
                variants++;
            } else if (entry.getKey().endsWith("_wall")) {
                require(block instanceof WallBlock && state.is(net.minecraft.tags.BlockTags.WALLS), "wall registration or tag is missing " + entry.getKey());
                variants++;
            }
        }
        require(variants == 44, "some decor variants are missing");
        var player = helper.makeMockServerPlayer(GameType.SURVIVAL);
        var stone = AvariceItems.LOOT.get("heart").get();
        var stack = new ItemStack(stone, 2);
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        player.setHealth(2);
        stone.use(helper.getLevel(), player, InteractionHand.MAIN_HAND);
        require(player.getHealth() == 10 && stack.getCount() == 1, "heart stone did not heal and consume exactly one item");
        require(stack.getRarity() == Rarity.UNCOMMON, "heart stone rarity is not uncommon");
        require(com.revilodev.avarice.inventory.AvariceInventorySlots.isUtility(stack), "heart stone is rejected by the utility slot");
        player.setHealth(player.getMaxHealth());
        require(stone.use(helper.getLevel(), player, InteractionHand.MAIN_HAND) == InteractionResult.FAIL && stack.getCount() == 1, "heart stone was consumed at full health");
    }
}

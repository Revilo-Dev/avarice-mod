package com.revilodev.avarice.world.block;

import com.revilodev.avarice.registry.AvariceBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.*;

public final class DecorChecks {
    private DecorChecks() { }
    public static void check(GameTestHelper helper) {
        var level = helper.getLevel();
        for (String wood : java.util.List.of("chestnut", "mahogany", "timber", "willow")) {
            var oldId = net.minecraft.resources.Identifier.parse("avarice:" + wood + "_planks");
            if (net.minecraft.core.registries.BuiltInRegistries.BLOCK.getValue(oldId) != AvariceBlocks.DECOR.get(wood + "_planks").get())
                throw new IllegalStateException("plank block did not resolve separately");
        }
        if (net.minecraft.core.registries.BuiltInRegistries.BLOCK.getValue(net.minecraft.resources.Identifier.parse("avarice:test_crafter")) != Blocks.CRAFTING_TABLE)
            throw new IllegalStateException("removed test crafter did not migrate");
        if (AvariceBlocks.DECOR.size() != 16 || com.revilodev.avarice.registry.AvariceItems.LOOT.size() != 14)
            throw new IllegalStateException("new building blocks or loot items are missing");
        var tab = com.revilodev.avarice.registry.AvariceCreativeTabs.BLOCKS.get();
        tab.buildContents(new net.minecraft.world.item.CreativeModeTab.ItemDisplayParameters(
                net.minecraft.world.flag.FeatureFlags.DEFAULT_FLAGS, false, level.registryAccess()));
        for (var block : AvariceBlocks.DECOR.values())
            if (tab.getDisplayItems().stream().noneMatch(stack -> stack.is(block.get().asItem()))) throw new IllegalStateException("building block is missing from blocks tab");
        if (tab.getDisplayItems().stream().anyMatch(stack -> !(stack.getItem() instanceof net.minecraft.world.item.BlockItem)))
            throw new IllegalStateException("non block item appeared in blocks tab");
        var pos = helper.absolutePos(new BlockPos(20, 4, 0));
        for (var carpet : AvariceBlocks.CARPETS.values()) {
            level.setBlock(pos.below(), Blocks.STONE.defaultBlockState(), Block.UPDATE_ALL);
            level.setBlock(pos.east().below(), Blocks.STONE.defaultBlockState(), Block.UPDATE_ALL);
            level.setBlock(pos, carpet.get().defaultBlockState(), Block.UPDATE_ALL);
            level.setBlock(pos.east(), carpet.get().defaultBlockState(), Block.UPDATE_ALL);
            if (!level.getBlockState(pos).getValue(ConnectedCarpet.EAST)) throw new IllegalStateException("carpet did not connect");
            for (var other : AvariceBlocks.CARPETS.values()) {
                String own = net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(carpet.get()).getPath().replace("old_", "");
                String next = net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(other.get()).getPath().replace("old_", "");
                level.setBlock(pos.east(), other.get().defaultBlockState(), Block.UPDATE_ALL);
                if (level.getBlockState(pos).getValue(ConnectedCarpet.EAST) != own.equals(next)) throw new IllegalStateException("mixed carpet connection failed");
            }
            level.removeBlock(pos.east(), false);
            if (level.getBlockState(pos).getValue(ConnectedCarpet.EAST)) throw new IllegalStateException("carpet connection stayed after removal");
            level.removeBlock(pos, false);
        }
        if (AvariceBlocks.BOOKSHELF.get().getStateDefinition().getPossibleStates().size() != 28) throw new IllegalStateException("bookshelf variants or facing missing");
    }
}

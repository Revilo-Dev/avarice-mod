package com.revilodev.avarice.world.block;

import com.revilodev.avarice.stash.Stash;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Prediction;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

public final class TestCrafterBlock extends Block {
    public TestCrafterBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!(player instanceof ServerPlayer serverPlayer)) return InteractionResult.SUCCESS;
        if (!Stash.get(serverPlayer).craftTestRecipe(serverPlayer)) {
            serverPlayer.sendSystemMessage(Component.literal("The stash needs 1 iron ingot and 1 emerald."));
            return InteractionResult.SUCCESS;
        }
        ItemStack diamond = new ItemStack(Items.DIAMOND);
        serverPlayer.getInventory().placeItemBackInInventory(diamond, Prediction.SERVER_ONLY);
        serverPlayer.sendSystemMessage(Component.literal("Crafted 1 diamond from the stash."));
        return InteractionResult.SUCCESS;
    }
}

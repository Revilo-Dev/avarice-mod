package com.revilodev.avarice.world.block;

import com.revilodev.avarice.dungeon.DungeonRunManager;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

public final class NextFloorBlock extends Block {
    public NextFloorBlock(Properties properties) { super(properties); }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        return advance(level, player);
    }

    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
                                          net.minecraft.world.InteractionHand hand, BlockHitResult hit) {
        return advance(level, player);
    }

    private InteractionResult advance(Level level, Player player) {
        if (player instanceof ServerPlayer serverPlayer) {
            var result = DungeonRunManager.get(serverPlayer.level().getServer()).handleGateway(serverPlayer);
            serverPlayer.sendSystemMessage(Component.translatable(result.messageKey(), result.run() == null ? 0 : result.run().currentFloor()));
        }
        return InteractionResult.SUCCESS;
    }
}

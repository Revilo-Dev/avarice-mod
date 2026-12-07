package com.revilodev.avarice.world.block;

import com.revilodev.avarice.room.RoomAuthoring;
import com.revilodev.avarice.network.Network;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

public final class RoomControllerBlock extends Block implements net.minecraft.world.level.block.EntityBlock {
    public RoomControllerBlock(Properties properties) { super(properties); }

    @Override
    public net.minecraft.world.level.block.entity.BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new RoomEditData(pos, state);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (player instanceof ServerPlayer serverPlayer && RoomAuthoring.enabled(serverPlayer)
                && level.getBlockEntity(pos) instanceof RoomEditData editor) {
            Network.openRoomAuthoring(serverPlayer, editor, 0);
        }
        return InteractionResult.SUCCESS;
    }
}

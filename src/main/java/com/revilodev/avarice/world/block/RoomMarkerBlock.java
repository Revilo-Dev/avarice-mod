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
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;

public final class RoomMarkerBlock extends Block implements net.minecraft.world.level.block.EntityBlock {
    public static final EnumProperty<com.revilodev.avarice.room.RoomMarkerType> TYPE =
            EnumProperty.create("type", com.revilodev.avarice.room.RoomMarkerType.class);

    public RoomMarkerBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(TYPE, com.revilodev.avarice.room.RoomMarkerType.CONNECTION));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(TYPE);
    }

    @Override
    public net.minecraft.world.level.block.entity.BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new RoomEditData(pos, state);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (player instanceof ServerPlayer serverPlayer && RoomAuthoring.enabled(serverPlayer)
                && level.getBlockEntity(pos) instanceof RoomEditData editor) {
            Network.openRoomAuthoring(serverPlayer, editor, 1);
        }
        return InteractionResult.SUCCESS;
    }
}

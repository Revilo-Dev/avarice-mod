package com.revilodev.avarice.world.block;

import com.revilodev.avarice.room.RoomAuthoring;
import com.revilodev.avarice.registry.AvariceDataComponents;
import com.revilodev.avarice.network.Network;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.item.ItemStack;

public final class RoomMarkerBlock extends Block implements net.minecraft.world.level.block.EntityBlock {
    public static final EnumProperty<com.revilodev.avarice.room.RoomMarkerType> TYPE =
            EnumProperty.create("type", com.revilodev.avarice.room.RoomMarkerType.class);
    public static final EnumProperty<net.minecraft.core.Direction> FACING = net.minecraft.world.level.block.state.properties.BlockStateProperties.HORIZONTAL_FACING;

    public RoomMarkerBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(TYPE, com.revilodev.avarice.room.RoomMarkerType.CONNECTION).setValue(FACING, net.minecraft.core.Direction.NORTH));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(TYPE, FACING);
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

    @Override
    protected ItemStack getCloneItemStack(LevelReader level, BlockPos pos, BlockState state, boolean includeData) {
        var stack = super.getCloneItemStack(level, pos, state, includeData);
        var type = state.getValue(TYPE);
        if (level.getBlockEntity(pos) instanceof RoomEditData editor && editor.marker() != null) {
            type = editor.marker().type();
        }
        stack.set(AvariceDataComponents.MARKER_TYPE.get(), type);
        return stack;
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, net.minecraft.world.entity.LivingEntity placer,
                            ItemStack stack) {
        var type = stack.get(AvariceDataComponents.MARKER_TYPE.get());
        if (type != null) {
            level.setBlock(pos, state.setValue(TYPE, type), Block.UPDATE_CLIENTS);
        }
        super.setPlacedBy(level, pos, state, placer, stack);
        var facing = placer == null ? net.minecraft.core.Direction.NORTH : placer.getDirection();
        level.setBlock(pos, level.getBlockState(pos).setValue(FACING, facing), Block.UPDATE_CLIENTS);
        if (level.getBlockEntity(pos) instanceof RoomEditData editor) editor.setMarker(new com.revilodev.avarice.room.RoomMarker(
                type == null ? com.revilodev.avarice.room.RoomMarkerType.CONNECTION : type, 0, 0, 0, facing.getSerializedName(), "", "forgotten_archives_1", 3, 4));
    }
}

package com.revilodev.avarice.world.block;

import net.minecraft.core.*;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.level.block.state.properties.BooleanProperty;

public final class ConnectedCarpet extends CarpetBlock {
    public static final BooleanProperty NORTH = BooleanProperty.create("north"), EAST = BooleanProperty.create("east"),
            SOUTH = BooleanProperty.create("south"), WEST = BooleanProperty.create("west");
    public ConnectedCarpet(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(NORTH, false).setValue(EAST, false).setValue(SOUTH, false).setValue(WEST, false));
    }
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) { builder.add(NORTH, EAST, SOUTH, WEST); }
    private boolean connects(BlockState state) {
        if (!(state.getBlock() instanceof ConnectedCarpet)) return false;
        String own = net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(this).getPath().replace("old_", "");
        return net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(state.getBlock()).getPath().replace("old_", "").equals(own);
    }
    private BlockState connections(BlockState state, LevelReader level, BlockPos pos) {
        return state.setValue(NORTH, connects(level.getBlockState(pos.north()))).setValue(EAST, connects(level.getBlockState(pos.east())))
                .setValue(SOUTH, connects(level.getBlockState(pos.south()))).setValue(WEST, connects(level.getBlockState(pos.west())));
    }
    @Override public BlockState getStateForPlacement(BlockPlaceContext context) { return connections(defaultBlockState(), context.getLevel(), context.getClickedPos()); }
    @Override protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos,
            Direction direction, BlockPos neighbor, BlockState neighborState, RandomSource random) {
        var updated = super.updateShape(state, level, ticks, pos, direction, neighbor, neighborState, random);
        return updated.is(this) ? connections(updated, level, pos) : updated;
    }
    @Override protected BlockState rotate(BlockState state, Rotation rotation) {
        for (int turns = 0; turns < rotation.ordinal(); turns++) {
            boolean north = state.getValue(NORTH);
            state = state.setValue(NORTH, state.getValue(WEST)).setValue(WEST, state.getValue(SOUTH))
                    .setValue(SOUTH, state.getValue(EAST)).setValue(EAST, north);
        }
        return state;
    }
}

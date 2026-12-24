package com.revilodev.avarice.workshop;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.phys.BlockHitResult;

public final class StationBlock extends Block {
    public enum Mode implements net.minecraft.util.StringRepresentable {
        WANDER, STATIONARY, OFF;
        @Override public String getSerializedName() { return name().toLowerCase(java.util.Locale.ROOT); }
        public String label() { return switch (this) { case WANDER -> "Wander"; case STATIONARY -> "Stationary"; case OFF -> "Off"; }; }
        public Mode next() { return values()[(ordinal() + 1) % values().length]; }
    }
    public static final net.minecraft.world.level.block.state.properties.EnumProperty<Mode> NPC_STATUS =
            net.minecraft.world.level.block.state.properties.EnumProperty.create("npc_status", Mode.class);
    public final int kind;
    public StationBlock(Properties properties, int kind) {
        super(properties.randomTicks()); this.kind = kind;
        registerDefaultState(stateDefinition.any().setValue(NPC_STATUS, Mode.WANDER));
    }
    @Override protected void createBlockStateDefinition(net.minecraft.world.level.block.state.StateDefinition.Builder<Block, BlockState> builder) { builder.add(NPC_STATUS); }
    @Override protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState previous, boolean moved) {
        super.onPlace(state, level, pos, previous, moved);
        if (level instanceof net.minecraft.server.level.ServerLevel server && !previous.is(this)) {
            Attendants.ensure(server, pos, kind);
            server.scheduleTick(pos, this, 20);
        }
    }
    @Override public void setPlacedBy(Level level, BlockPos pos, BlockState state, net.minecraft.world.entity.LivingEntity entity, net.minecraft.world.item.ItemStack stack) {
        super.setPlacedBy(level, pos, state, entity, stack);
        if (level instanceof net.minecraft.server.level.ServerLevel server) Attendants.ensure(server, pos, kind);
    }
    @Override protected void tick(BlockState state, net.minecraft.server.level.ServerLevel level, BlockPos pos, net.minecraft.util.RandomSource random) { Attendants.ensure(level, pos, kind); }
    @Override protected void randomTick(BlockState state, net.minecraft.server.level.ServerLevel level, BlockPos pos, net.minecraft.util.RandomSource random) { Attendants.ensure(level, pos, kind); }
    @Override protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (player instanceof net.minecraft.server.level.ServerPlayer server) { Attendants.ensure(server.level(), pos, kind); StationMenu.open(server, pos, kind, -1, -1); }
        return InteractionResult.SUCCESS;
    }
}

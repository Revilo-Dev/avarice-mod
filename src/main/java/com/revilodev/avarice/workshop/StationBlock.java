package com.revilodev.avarice.workshop;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.phys.BlockHitResult;

public final class StationBlock extends Block {
    public final int kind;
    public StationBlock(Properties properties, int kind) { super(properties); this.kind = kind; }
    @Override protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (player instanceof net.minecraft.server.level.ServerPlayer server) StationMenu.open(server, pos, kind, -1, -1);
        return InteractionResult.SUCCESS;
    }
}

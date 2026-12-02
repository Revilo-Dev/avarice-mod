package com.revilodev.avarice.world.block;

import com.revilodev.avarice.registry.AvariceBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

public final class DaylightEmitter extends BlockEntity {
    public DaylightEmitter(BlockPos pos, BlockState state) {
        super(AvariceBlockEntities.DAYLIGHT.get(), pos, state);
    }
}

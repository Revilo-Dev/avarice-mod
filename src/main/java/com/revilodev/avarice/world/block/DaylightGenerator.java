package com.revilodev.avarice.world.block;

import com.revilodev.avarice.world.AvariceDimensions;
import com.revilodev.avarice.world.Daylight;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

public final class DaylightGenerator extends Block implements EntityBlock {
    public DaylightGenerator(Properties properties) { super(properties); }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new DaylightEmitter(pos, state);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (level instanceof ServerLevel server && player instanceof ServerPlayer user) {
            if (!com.revilodev.avarice.knowledge.Research.knows(user, com.revilodev.avarice.knowledge.Knowledge.DAYLIGHT)) {
                user.sendSystemMessage(Component.literal("Research Daylight Generator in the knowledge tree first"));
                return InteractionResult.FAIL;
            }
            if (!server.dimension().equals(AvariceDimensions.ABYSS)) {
                user.sendSystemMessage(Component.translatable("message.avarice.daylight.abyss_only"));
            } else if (!Daylight.get(server).toggle(server, pos)) {
                user.sendSystemMessage(Component.translatable("message.avarice.daylight.busy"));
            }
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    protected void affectNeighborsAfterRemoval(BlockState state, ServerLevel level, BlockPos pos, boolean movedByPiston) {
        super.affectNeighborsAfterRemoval(state, level, pos, movedByPiston);
        if (level.dimension().equals(AvariceDimensions.ABYSS)) Daylight.get(level).removed(level, pos);
    }
}

package com.revilodev.avarice.world.block;

import com.revilodev.avarice.dungeon.DungeonOperationResult;
import com.revilodev.avarice.dungeon.DungeonPreview;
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

public final class DungeonExitBlock extends Block {
    public DungeonExitBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        return useExit(level, player);
    }

    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
                                          net.minecraft.world.InteractionHand hand, BlockHitResult hit) {
        return useExit(level, player);
    }

    private InteractionResult useExit(Level level, Player player) {
        if (player instanceof ServerPlayer serverPlayer) {
            var runs = DungeonRunManager.get(serverPlayer.level().getServer());
            if (DungeonPreview.owns(serverPlayer) && runs.findActiveRun(serverPlayer.getUUID()).isEmpty()) {
                try {
                    DungeonPreview.exit(serverPlayer);
                } catch (IllegalStateException e) {
                    serverPlayer.sendSystemMessage(Component.literal(e.getMessage()));
                }
                return InteractionResult.SUCCESS;
            }
            DungeonOperationResult result = runs.exitDungeon(serverPlayer);
            serverPlayer.sendSystemMessage(Component.translatable(result.messageKey(), result.run() == null ? 0 : result.run().currentFloor()));
        }
        return InteractionResult.SUCCESS;
    }
}

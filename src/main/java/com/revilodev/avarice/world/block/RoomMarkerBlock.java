package com.revilodev.avarice.world.block;

import com.revilodev.avarice.room.RoomAuthoring;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.Permissions;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

public final class RoomMarkerBlock extends Block {
    public RoomMarkerBlock(Properties properties) { super(properties); }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (player instanceof ServerPlayer serverPlayer && serverPlayer.permissions().hasPermission(Permissions.COMMANDS_GAMEMASTER)) {
            RoomAuthoring.activateMarker(serverPlayer, pos);
            serverPlayer.sendSystemMessage(net.minecraft.network.chat.Component.literal("Marker selected; configure its data with the room authoring command."));
        }
        return InteractionResult.SUCCESS;
    }
}

package com.revilodev.avarice.world.block;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

public final class SummoningAltar extends Block {
    public SummoningAltar(Properties properties) { super(properties); }
    @Override protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (player instanceof ServerPlayer server) {
            if (com.revilodev.avarice.dungeon.Summons.get(server.level().getServer()).available(server, pos))
                server.openMenu(new com.revilodev.avarice.dungeon.SummonMenu.Provider(pos));
            else server.sendOverlayMessage(net.minecraft.network.chat.Component.literal("Defeat this floor's boss before using the Summoning Altar"));
        }
        return InteractionResult.SUCCESS;
    }
    @Override protected InteractionResult useItemOn(ItemStack item, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        return useWithoutItem(state, level, pos, player, hit);
    }
}

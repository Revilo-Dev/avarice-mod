package com.revilodev.avarice.world.block;

import com.revilodev.avarice.knowledge.*;
import com.revilodev.avarice.currency.*;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

public final class SacrificeAltar extends Block {
    public SacrificeAltar(Properties properties) { super(properties); }
    @Override protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
            Player player, InteractionHand hand, BlockHitResult hit) {
        if (!(player instanceof ServerPlayer server)) return InteractionResult.SUCCESS;
        if (!Research.knows(server, Knowledge.SACRIFICES)) {
            server.sendSystemMessage(Component.literal("Research Sacrifices first"));
            return InteractionResult.FAIL;
        }
        if (!com.revilodev.avarice.inventory.AvariceInventoryMenu.sacrificeable(stack)) {
            server.sendSystemMessage(Component.literal("Hold sellable dungeon loot to sacrifice it"));
            return InteractionResult.FAIL;
        }
        long value = LootValue.value(stack);
        long amount = Math.min(value, Long.MAX_VALUE - Coins.balance(server));
        if (amount != value || amount <= 0) return InteractionResult.FAIL;
        Coins.add(server, amount);
        stack.setCount(0);
        CoinEffects.burst(server, pos, (int)Math.min(Integer.MAX_VALUE, amount));
        com.revilodev.avarice.network.Network.sendSaleFeedback(server, amount);
        return InteractionResult.SUCCESS;
    }
}

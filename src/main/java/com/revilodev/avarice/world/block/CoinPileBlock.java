package com.revilodev.avarice.world.block;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

public final class CoinPileBlock extends Block {
    private static final VoxelShape SHAPE = Shapes.or(
            Block.box(1, 0, 2, 5, 1, 6),
            Block.box(3, 0, 6, 7, 5, 10),
            Block.box(7, 0, 3, 11, 4, 7),
            Block.box(7, 0, 7, 11, 4, 11),
            Block.box(11, 0, 11, 15, 1, 15),
            Block.box(3, 0, 10, 7, 2, 14),
            Block.box(11, 0, 4, 15, 1, 8));

    public CoinPileBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected float getDestroyProgress(BlockState state, net.minecraft.world.entity.player.Player player, BlockGetter level, BlockPos pos) {
        return com.revilodev.avarice.inventory.Mining.tool(player, player.getMainHandItem()).getItem() instanceof com.revilodev.avarice.item.PaxelItem ? 1 : super.getDestroyProgress(state, player, level, pos);
    }

    @Override
    public void playerDestroy(net.minecraft.server.level.ServerLevel level, net.minecraft.server.level.ServerPlayer player, BlockPos pos,
                              BlockState state, net.minecraft.world.level.block.entity.@org.jetbrains.annotations.Nullable BlockEntity blockEntity,
                              net.minecraft.world.item.ItemStack tool) {
        reward(player, pos);
        super.playerDestroy(level, player, pos, state, blockEntity, tool);
    }

    public static void reward(net.minecraft.server.level.ServerPlayer player, BlockPos pos) {
        int value = com.revilodev.avarice.currency.CoinRewards.pileValue(player);
        if (!player.isCreative() && player.level().dimension().equals(com.revilodev.avarice.world.AvariceDimensions.DUNGEON))
            com.revilo.levelup.api.LevelUpApi.spawnLevelPointOrb(player.level(), pos.getX() + .5, pos.getY() + .6, pos.getZ() + .5, 1);
        com.revilodev.avarice.currency.Coins.add(player, value);
        com.revilodev.avarice.currency.CoinEffects.burst(player, pos, value);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, net.minecraft.world.phys.shapes.CollisionContext context) {
        return SHAPE;
    }
}

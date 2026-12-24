package com.revilodev.avarice.world.block;

import com.revilodev.avarice.registry.AvariceItems;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

public final class KnowledgeBookBlock extends Block {
    private static final VoxelShape SHAPE = Block.box(4, 0, 3, 12, 3, 13);

    public KnowledgeBookBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected float getDestroyProgress(BlockState state, Player player, net.minecraft.world.level.BlockGetter level, BlockPos pos) {
        return com.revilodev.avarice.inventory.Mining.tool(player, player.getMainHandItem()).getItem() instanceof com.revilodev.avarice.item.PaxelItem ? 1 : super.getDestroyProgress(state, player, level, pos);
    }

    @Override
    protected VoxelShape getShape(BlockState state, net.minecraft.world.level.BlockGetter level, BlockPos pos,
                                  CollisionContext context) {
        return SHAPE;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (player instanceof ServerPlayer serverPlayer) drop(level, pos, serverPlayer);
        return InteractionResult.SUCCESS;
    }

    @Override
    public void playerDestroy(ServerLevel level, ServerPlayer player, BlockPos pos, BlockState state, net.minecraft.world.level.block.entity.@org.jetbrains.annotations.Nullable BlockEntity blockEntity, ItemStack tool) {
        drop(level, pos, player);
        super.playerDestroy(level, player, pos, state, blockEntity, tool);
    }

    private static void drop(Level level, BlockPos pos, ServerPlayer player) {
        if (level instanceof ServerLevel serverLevel) {
            if (!player.isCreative() && serverLevel.dimension().equals(com.revilodev.avarice.world.AvariceDimensions.DUNGEON))
                com.revilo.levelup.api.LevelUpApi.spawnLevelPointOrb(serverLevel, pos.getX() + .5, pos.getY() + .6, pos.getZ() + .5, 1);
            serverLevel.addFreshEntity(new ItemEntity(serverLevel, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5,
                    com.revilodev.avarice.knowledge.KnowledgeBook.roll(player)));
        }
        level.removeBlock(pos, false);
    }
}

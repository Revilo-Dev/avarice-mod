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
    protected VoxelShape getShape(BlockState state, net.minecraft.world.level.BlockGetter level, BlockPos pos,
                                  CollisionContext context) {
        return SHAPE;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!level.isClientSide()) drop(level, pos);
        return InteractionResult.SUCCESS;
    }

    @Override
    public void playerDestroy(ServerLevel level, ServerPlayer player, BlockPos pos, BlockState state, net.minecraft.world.level.block.entity.@org.jetbrains.annotations.Nullable BlockEntity blockEntity, ItemStack tool) {
        drop(level, pos);
        super.playerDestroy(level, player, pos, state, blockEntity, tool);
    }

    private static void drop(Level level, BlockPos pos) {
        if (level instanceof ServerLevel serverLevel) {
            serverLevel.addFreshEntity(new ItemEntity(serverLevel, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5,
                    new ItemStack(AvariceItems.KNOWLEDGE_BOOK.get())));
        }
        level.removeBlock(pos, false);
    }
}

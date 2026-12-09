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
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, net.minecraft.world.phys.shapes.CollisionContext context) {
        return SHAPE;
    }
}

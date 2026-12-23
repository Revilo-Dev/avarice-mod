package com.revilodev.avarice.world.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.InsideBlockEffectApplier;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

public class PortalBlock extends Block {
    public enum Kind { ENTER, EXIT, NEXT, BAIL }
    private final Kind kind;
    public PortalBlock(Kind kind, Properties properties) {
        super(properties.noCollision().noOcclusion());
        this.kind = kind;
        registerDefaultState(stateDefinition.any().setValue(BlockStateProperties.HORIZONTAL_AXIS, Direction.Axis.X));
    }
    public Kind kind() { return kind; }
    @Override public void animateTick(BlockState state, Level level, BlockPos pos, net.minecraft.util.RandomSource random) {
        if (kind != Kind.ENTER || random.nextInt(12) != 0) return;
        boolean alongX = state.getValue(BlockStateProperties.HORIZONTAL_AXIS) == Direction.Axis.X;
        level.addParticle(net.minecraft.core.particles.ParticleTypes.END_ROD,
                pos.getX() + (alongX ? random.nextDouble() : .5 + (random.nextDouble() - .5) * .2),
                pos.getY() + random.nextDouble(),
                pos.getZ() + (alongX ? .5 + (random.nextDouble() - .5) * .2 : random.nextDouble()),
                (random.nextDouble() - .5) * .008, .012 + random.nextDouble() * .012, (random.nextDouble() - .5) * .008);
    }
    @Override protected net.minecraft.world.level.block.RenderShape getRenderShape(BlockState state) {
        return net.minecraft.world.level.block.RenderShape.INVISIBLE;
    }
    @Override protected BlockState rotate(BlockState state, net.minecraft.world.level.block.Rotation rotation) {
        var axis = state.getValue(BlockStateProperties.HORIZONTAL_AXIS);
        return rotation == net.minecraft.world.level.block.Rotation.CLOCKWISE_90 || rotation == net.minecraft.world.level.block.Rotation.COUNTERCLOCKWISE_90
                ? state.setValue(BlockStateProperties.HORIZONTAL_AXIS, axis == Direction.Axis.X ? Direction.Axis.Z : Direction.Axis.X) : state;
    }
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) { builder.add(BlockStateProperties.HORIZONTAL_AXIS); }
    @Override public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_AXIS, context.getHorizontalDirection().getClockWise().getAxis());
    }
    @Override protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return state.getValue(BlockStateProperties.HORIZONTAL_AXIS) == Direction.Axis.X ? Block.box(0, 0, 6, 16, 16, 10) : Block.box(6, 0, 0, 10, 16, 16);
    }
    @Override protected void entityInside(BlockState state, Level level, BlockPos pos, Entity entity, InsideBlockEffectApplier effects, boolean precise) {
        if (entity instanceof net.minecraft.server.level.ServerPlayer player && !player.isSpectator() && getShape(state, level, pos, CollisionContext.empty()).bounds().move(pos).intersects(entity.getBoundingBox()))
            com.revilodev.avarice.dungeon.Portals.touch(player, pos, kind);
    }
}

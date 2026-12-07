package com.revilodev.avarice.world.block;

import com.revilodev.avarice.registry.AvariceItems;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

public final class LootCrateBlock extends Block {
    public LootCrateBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!level.isClientSide()) open(level, pos);
        return InteractionResult.SUCCESS;
    }

    @Override
    public void playerDestroy(ServerLevel level, ServerPlayer player, BlockPos pos, BlockState state, net.minecraft.world.level.block.entity.@org.jetbrains.annotations.Nullable BlockEntity blockEntity, ItemStack tool) {
        open(level, pos);
        super.playerDestroy(level, player, pos, state, blockEntity, tool);
    }

    private static void open(Level level, BlockPos pos) {
        if (level instanceof ServerLevel serverLevel) {
            RandomSource random = serverLevel.getRandom();
            int count = 3 + random.nextInt(3);
            for (int index = 0; index < count; index++) {
                ItemStack item = switch (random.nextInt(4)) {
                    case 0 -> new ItemStack(Items.IRON_INGOT);
                    case 1 -> new ItemStack(Items.EMERALD);
                    case 2 -> new ItemStack(AvariceItems.RUSTY_COIN.get());
                    default -> new ItemStack(AvariceItems.SCRAP_METAL.get());
                };
                item.setCount(1 + random.nextInt(3));
                serverLevel.addFreshEntity(new ItemEntity(serverLevel, pos.getX() + 0.5, pos.getY() + 0.6, pos.getZ() + 0.5, item));
            }
        }
        level.removeBlock(pos, false);
    }
}

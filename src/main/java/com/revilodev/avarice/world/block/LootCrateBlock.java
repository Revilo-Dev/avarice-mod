package com.revilodev.avarice.world.block;

import com.revilodev.avarice.registry.AvariceItems;
import com.revilodev.avarice.loot.LootRarityRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.world.phys.BlockHitResult;

public final class LootCrateBlock extends Block {
    public static final EnumProperty<LootboxRarity> RARITY = EnumProperty.create("rarity", LootboxRarity.class);

    public LootCrateBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(RARITY, LootboxRarity.COMMON));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(RARITY);
    }

    @Override
    public void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
        super.onPlace(state, level, pos, oldState, movedByPiston);
        if (!level.isClientSide() && state.getValue(RARITY) == LootboxRarity.COMMON
                && oldState.getBlock() != this) {
            level.setBlock(pos, state.setValue(RARITY, LootboxRarity.random(level.getRandom())), Block.UPDATE_CLIENTS);
        }
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (player instanceof ServerPlayer serverPlayer) open(level, pos, level.getBlockState(pos).getValue(RARITY), serverPlayer);
        return InteractionResult.SUCCESS;
    }

    @Override
    public void playerDestroy(ServerLevel level, ServerPlayer player, BlockPos pos, BlockState state, net.minecraft.world.level.block.entity.@org.jetbrains.annotations.Nullable BlockEntity blockEntity, ItemStack tool) {
        open(level, pos, state.getValue(RARITY), player);
        super.playerDestroy(level, player, pos, state, blockEntity, tool);
    }

    private static void open(Level level, BlockPos pos, LootboxRarity rarity, ServerPlayer player) {
        if (level instanceof ServerLevel serverLevel) {
            RandomSource random = serverLevel.getRandom();
            int count = rarity.itemCount(random);
            for (int index = 0; index < count; index++) {
                ItemStack item = loot(serverLevel, rarity, random, player);
                if (!com.revilodev.avarice.knowledge.Research.allows(player, item)) item = new ItemStack(AvariceItems.RUSTY_COIN.get());
                if (item.isEmpty()) continue;
                serverLevel.addFreshEntity(new ItemEntity(serverLevel, pos.getX() + 0.5, pos.getY() + 0.6, pos.getZ() + 0.5, item));
                serverLevel.sendParticles(new ItemParticleOption(ParticleTypes.ITEM, ItemStackTemplate.fromNonEmptyStack(item)),
                        pos.getX() + 0.5, pos.getY() + 0.7, pos.getZ() + 0.5, 8,
                        0.25, 0.35, 0.25, 0.08);
            }
            serverLevel.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK,
                    com.revilodev.avarice.registry.AvariceBlocks.LOOT_CRATE.get().defaultBlockState().setValue(RARITY, rarity)), pos.getX() + 0.5, pos.getY() + 0.5,
                    pos.getZ() + 0.5, 32, 0.35, 0.35, 0.35, 0.18);
            serverLevel.playSound(null, pos, net.minecraft.sounds.SoundEvents.AMETHYST_BLOCK_BREAK,
                    net.minecraft.sounds.SoundSource.BLOCKS, 1.0F, 0.8F + random.nextFloat() * 0.4F);
        }
        level.removeBlock(pos, false);
    }

    private static ItemStack loot(ServerLevel level, LootboxRarity rarity, RandomSource random, ServerPlayer player) {
        ItemStack stack = com.revilodev.avarice.runic.Gear.loot(level, rarity.name().toLowerCase(java.util.Locale.ROOT), random, com.revilodev.avarice.dungeon.DungeonRunManager.get(level.getServer()).findActiveRun(player.getUUID()).map(run -> run.currentFloor()).orElse(1));
        return stack.isEmpty() ? new ItemStack(AvariceItems.RUSTY_COIN.get()) : stack;
    }
}

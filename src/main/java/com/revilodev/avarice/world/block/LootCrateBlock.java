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
    public static final net.minecraft.world.level.block.state.properties.IntegerProperty HITS = net.minecraft.world.level.block.state.properties.IntegerProperty.create("hits", 0, 2);
    public static final net.minecraft.world.level.block.state.properties.IntegerProperty SHAKE = net.minecraft.world.level.block.state.properties.IntegerProperty.create("shake", 0, 3);
    public static final EnumProperty<LootboxRarity> RARITY = EnumProperty.create("rarity", LootboxRarity.class);

    public LootCrateBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(RARITY, LootboxRarity.COMMON).setValue(HITS, 0).setValue(SHAKE, 0));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(RARITY, HITS, SHAKE);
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
        if (player instanceof ServerPlayer serverPlayer) hit((ServerLevel)level, pos, serverPlayer);
        return InteractionResult.SUCCESS;
    }

    @Override
    protected float getDestroyProgress(BlockState state, Player player, net.minecraft.world.level.BlockGetter level, BlockPos pos) { return 0; }

    public static void hit(ServerLevel level, BlockPos pos, ServerPlayer player) {
        if (!com.revilodev.avarice.dungeon.FloorKeys.mayOpen(level, pos, player)) return;
        var state = level.getBlockState(pos);
        if (!(state.getBlock() instanceof LootCrateBlock)) return;
        boolean paxel = com.revilodev.avarice.inventory.Mining.tool(player, player.getMainHandItem()).getItem() instanceof com.revilodev.avarice.item.PaxelItem
                || player.getMainHandItem().is(net.minecraft.tags.TagKey.create(net.minecraft.core.registries.Registries.ITEM, net.minecraft.resources.Identifier.parse("c:tools/paxel")));
        if (paxel || state.getValue(HITS) == 2) { open(level, pos, state.getValue(RARITY), player); return; }
        if (state.getValue(SHAKE) != 0) return;
        level.destroyBlockProgress(pos.hashCode(), pos, state.getValue(HITS) == 0 ? 3 : 7);
        level.setBlock(pos, state.setValue(HITS, state.getValue(HITS) + 1).setValue(SHAKE, 3), Block.UPDATE_ALL);
        level.scheduleTick(pos, state.getBlock(), 2);
        level.playSound(null, pos, net.minecraft.sounds.SoundEvents.WOOD_HIT, net.minecraft.sounds.SoundSource.BLOCKS, .8F, 1);
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        int frame = state.getValue(SHAKE);
        if (frame == 0) return;
        level.setBlock(pos, state.setValue(SHAKE, frame - 1), Block.UPDATE_ALL);
        if (frame > 1) level.scheduleTick(pos, this, 2);
    }

    @Override
    public void playerDestroy(ServerLevel level, ServerPlayer player, BlockPos pos, BlockState state, net.minecraft.world.level.block.entity.@org.jetbrains.annotations.Nullable BlockEntity blockEntity, ItemStack tool) {
        open(level, pos, state.getValue(RARITY), player);
        super.playerDestroy(level, player, pos, state, blockEntity, tool);
    }

    private static void open(Level level, BlockPos pos, LootboxRarity rarity, ServerPlayer player) {
        if (!(level.getBlockState(pos).getBlock() instanceof LootCrateBlock)) return;
        level.destroyBlockProgress(pos.hashCode(), pos, -1);
        level.removeBlock(pos, false);
        if (level instanceof ServerLevel serverLevel) {
            RandomSource random = serverLevel.getRandom();
            if (!player.isCreative() && serverLevel.dimension().equals(com.revilodev.avarice.world.AvariceDimensions.DUNGEON))
                com.revilo.levelup.api.LevelUpApi.spawnLevelPointOrb(serverLevel, pos.getX() + .5, pos.getY() + .6, pos.getZ() + .5, 1);
            boolean common = rarity == LootboxRarity.COMMON;
            boolean weapon = weaponDrop(random);
            var manager = com.revilodev.avarice.dungeon.DungeonRunManager.get(serverLevel.getServer());
            var run = manager.findActiveRun(player.getUUID()).orElse(null);
            int floor = run == null ? 1 : com.revilodev.avarice.dungeon.PlayerFloors.floor(player, run);
            var modifiers = run == null ? com.revilodev.avarice.dungeon.DungeonDeck.Modifiers.empty() : manager.lootModifiers(run.runId());
            if (!weapon && run != null) weapon = random.nextDouble() < manager.cardBonus(run.runId(), com.revilodev.avarice.dungeon.DungeonDeck.CardType.WEAPON_CHANCE);
            var curve = com.revilodev.avarice.runic.GearData.current().progression();
            boolean treasure = com.revilodev.avarice.dungeon.FloorKeys.treasure(serverLevel, pos);
            com.revilodev.avarice.dungeon.FloorKeys.collect(serverLevel, pos, player);
            double quality = Math.clamp(curve.quality(floor) + modifiers.rarityBonusModifier() + (treasure ? .1 : 0), -1, 1);
            if (random.nextDouble() < Math.abs(quality)) rarity = LootboxRarity.values()[Math.clamp(rarity.ordinal() + (quality > 0 ? 1 : -1), 0, LootboxRarity.values().length - 1)];
            int count = Math.clamp((int)Math.round(Math.max(1, rarity.itemCount(random) / 2) * curve.quantity(floor) * Math.max(0, 1 + modifiers.quantityBonusModifier()) * (treasure ? 1.5 : 1)), 1, 128);
            if (run != null) count = Math.min(128, count + (int)Math.round(manager.cardBonus(run.runId(), com.revilodev.avarice.dungeon.DungeonDeck.CardType.EXTRA_DROPS) * 100));
            double metalsBonus = run == null ? 0 : manager.cardBonus(run.runId(), com.revilodev.avarice.dungeon.DungeonDeck.CardType.METALS_CHANCE);
            for (int index = 0; index < count; index++) {
                ItemStack item = com.revilodev.avarice.runic.Gear.loot(serverLevel, rarity.name().toLowerCase(java.util.Locale.ROOT), random, floor, (runeDrop(random, index) || index == 0 && run != null && random.nextDouble() < manager.cardBonus(run.runId(), com.revilodev.avarice.dungeon.DungeonDeck.CardType.RUNE_CHANCE)), weapon && index == 0, metalsBonus);
                if (!com.revilodev.avarice.knowledge.Research.allows(player, item)) item = new ItemStack(AvariceItems.RUSTY_COIN.get());
                if (item.isEmpty()) continue;
                serverLevel.addFreshEntity(new ItemEntity(serverLevel, pos.getX() + 0.5, pos.getY() + 0.6, pos.getZ() + 0.5, item));

            }
            serverLevel.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK,
                    com.revilodev.avarice.registry.AvariceBlocks.LOOT_CRATE.get().defaultBlockState().setValue(RARITY, rarity)), pos.getX() + 0.5, pos.getY() + 0.5,
                    pos.getZ() + 0.5, 12, 0.2, 0.2, 0.2, 0.04);
            serverLevel.playSound(null, pos, net.minecraft.sounds.SoundEvents.AMETHYST_BLOCK_BREAK,
                    net.minecraft.sounds.SoundSource.BLOCKS, 1.0F, 0.8F + random.nextFloat() * 0.4F);
        }
        level.removeBlock(pos, false);
    }

    public static boolean runeDrop(RandomSource random, int index) { return index == 0 && random.nextDouble() < .10; }
    public static boolean weaponDrop(RandomSource random) { return random.nextInt(20) == 0; }

    private static ItemStack loot(ServerLevel level, LootboxRarity rarity, RandomSource random, ServerPlayer player) {
        ItemStack stack = com.revilodev.avarice.runic.Gear.loot(level, rarity.name().toLowerCase(java.util.Locale.ROOT), random, com.revilodev.avarice.dungeon.DungeonRunManager.get(level.getServer()).findActiveRun(player.getUUID()).map(run -> com.revilodev.avarice.dungeon.PlayerFloors.floor(player, run)).orElse(1));
        return stack.isEmpty() ? new ItemStack(AvariceItems.RUSTY_COIN.get()) : stack;
    }
}

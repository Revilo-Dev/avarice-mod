package com.revilodev.avarice.dungeon;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.*;
import net.minecraft.util.profiling.ProfilerFiller;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;

@EventBusSubscriber(modid = "avarice")
public final class DeckRules extends SimplePreparableReloadListener<DeckRules.Capacity> {
    public record Capacity(int levelsPerBand, int slotsPerBand, java.util.List<Integer> rarityWeights, double rarityGrowthPerFloor) {
        public Capacity(int levelsPerBand, int slotsPerBand) { this(levelsPerBand, slotsPerBand, java.util.List.of(490, 300, 150, 50, 1)); }
        public Capacity(int levelsPerBand, int slotsPerBand, java.util.List<Integer> weights) { this(levelsPerBand, slotsPerBand, weights, .25); }
        public Capacity {
            if (!Double.isFinite(rarityGrowthPerFloor) || rarityGrowthPerFloor < 0 || rarityGrowthPerFloor > 10) throw new IllegalArgumentException("invalid rarity growth");
            if (levelsPerBand < 1 || levelsPerBand > 100 || slotsPerBand < 1 || slotsPerBand > 24) throw new IllegalArgumentException("invalid capacity bands");
            rarityWeights = java.util.List.copyOf(rarityWeights);
            if (rarityWeights.size() != 5 || rarityWeights.stream().anyMatch(weight -> weight < 0 || weight > 1000)
                    || rarityWeights.stream().mapToInt(Integer::intValue).sum() == 0) throw new IllegalArgumentException("invalid rarity weights");
        }
        public static final Codec<Capacity> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.intRange(1, 100).fieldOf("levels_per_band").forGetter(Capacity::levelsPerBand),
                Codec.intRange(1, 24).fieldOf("slots_per_band").forGetter(Capacity::slotsPerBand),
                Codec.intRange(0, 1000).listOf().optionalFieldOf("rarity_weights", java.util.List.of(490, 300, 150, 50, 1)).forGetter(Capacity::rarityWeights),
                Codec.doubleRange(0, 10).optionalFieldOf("rarity_growth_per_floor", .25).forGetter(Capacity::rarityGrowthPerFloor)).apply(i, Capacity::new));
        public int atLevel(int level) { return Math.min(512, slotsPerBand * (1 + (Math.clamp(level, 1, 100) - 1) / levelsPerBand)); }
    }
    private static volatile Capacity capacity = new Capacity(5, 6);
    public static int capacity(int level) { return capacity.atLevel(level); }
    public static DungeonDeck.Rarity rollRarity(net.minecraft.util.RandomSource random) {
        return rollRarity(random, 1);
    }
    public static double rarityWeight(int rarity, int floor) {
        return capacity.rarityWeights().get(rarity) * (rarity == 4 ? 1 : (1 + (Math.clamp(floor, 1, 100) - 1) * rarity * capacity.rarityGrowthPerFloor()));
    }
    public static DungeonDeck.Rarity rollRarity(net.minecraft.util.RandomSource random, int floor) {
        double total = 0;
        for (int index = 0; index < 5; index++) total += rarityWeight(index, floor);
        double roll = random.nextDouble() * total;
        for (int index = 0; index < 5; index++) {
            roll -= rarityWeight(index, floor);
            if (roll < 0) return DungeonDeck.Rarity.values()[index];
        }
        throw new IllegalStateException("invalid rarity weights");
    }

    @SubscribeEvent public static void register(net.neoforged.neoforge.event.AddServerReloadListenersEvent event) {
        event.addListener(Identifier.parse("avarice:deck_capacity"), new DeckRules());
    }
    @Override protected Capacity prepare(ResourceManager resources, ProfilerFiller profiler) {
        try (var reader = resources.getResourceOrThrow(Identifier.parse("avarice:deck/capacity.json")).openAsReader()) {
            return Capacity.CODEC.parse(com.mojang.serialization.JsonOps.INSTANCE, com.google.gson.JsonParser.parseReader(reader)).getOrThrow();
        } catch (Exception error) {
            com.revilodev.avarice.Avarice.LOGGER.error("deck capacity rejected keeping previous values", error);
            return capacity;
        }
    }
    @Override protected void apply(Capacity value, ResourceManager resources, ProfilerFiller profiler) { capacity = value; }
}

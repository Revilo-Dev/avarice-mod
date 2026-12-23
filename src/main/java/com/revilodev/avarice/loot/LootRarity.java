package com.revilodev.avarice.loot;

import java.util.Locale;
import net.minecraft.util.RandomSource;
import net.minecraft.util.StringRepresentable;

public enum LootRarity implements StringRepresentable {
    COMMON(55),
    UNCOMMON(28),
    RARE(12),
    EPIC(4),
    LEGENDARY(1);

    private final int weight;

    LootRarity(int weight) {
        this.weight = weight;
    }

    public int weight() {
        return weight;
    }

    public int getWeight() {
        return weight;
    }

    public double chance() {
        return weight / 100.0D;
    }

    public double dropChance() {
        return chance();
    }

    public static LootRarity vanilla(net.minecraft.resources.Identifier id) {
        if (!id.getNamespace().equals("minecraft")) return null;
        String path = id.getPath();
        if (java.util.Set.of("echo_shard", "netherite_ingot", "netherite_scrap").contains(path)) return RARE;
        if (java.util.Set.of("blaze_rod", "breeze_rod").contains(path)) return UNCOMMON;
        if (java.util.Set.of("string", "coal", "quartz", "amethyst_shard", "lapis_lazuli", "copper_ingot", "iron_ingot", "gold_ingot", "raw_copper", "raw_iron", "raw_gold", "ink_sac", "clay_ball").contains(path)) return COMMON;
        if (path.equals("diamond") || path.startsWith("diamond_") || path.endsWith("_diamond_ore")) return RARE;
        if (path.equals("gold") || path.startsWith("gold_") || path.startsWith("golden_")
                || path.startsWith("raw_gold") || path.endsWith("_gold_ore")
                || path.equals("enchanted_golden_apple") || path.equals("gilded_blackstone")) return UNCOMMON;
        return COMMON;
    }

    public static LootRarity random(RandomSource random) {
        return weightedRandom(random);
    }

    public static LootRarity weightedRandom(RandomSource random) {
        int roll = random.nextInt(100);
        int threshold = 0;
        for (LootRarity rarity : values()) {
            threshold += rarity.weight;
            if (roll < threshold) return rarity;
        }
        return LEGENDARY;
    }

    @Override
    public String getSerializedName() {
        return name().toLowerCase(Locale.ROOT);
    }
}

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

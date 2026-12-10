package com.revilodev.avarice.world.block;

import com.revilodev.avarice.loot.LootRarity;
import net.minecraft.util.StringRepresentable;
import net.minecraft.util.RandomSource;

public enum LootboxRarity implements StringRepresentable {
    COMMON,
    UNCOMMON,
    RARE,
    EPIC,
    LEGENDARY;

    public static LootboxRarity random(RandomSource random) {
        return valueOf(LootRarity.weightedRandom(random).name());
    }

    public int itemCount(RandomSource random) {
        return switch (this) {
            case COMMON -> 3 + random.nextInt(3);
            case UNCOMMON -> 4 + random.nextInt(3);
            case RARE -> 5 + random.nextInt(3);
            case EPIC -> 6 + random.nextInt(3);
            case LEGENDARY -> 7 + random.nextInt(3);
        };
    }

    @Override
    public String getSerializedName() { return name().toLowerCase(java.util.Locale.ROOT); }
}

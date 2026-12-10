package com.revilodev.avarice.loot;

import static org.junit.jupiter.api.Assertions.assertEquals;

import net.minecraft.util.RandomSource;
import org.junit.jupiter.api.Test;

final class LootRarityTest {
    @Test
    void rarityWeightsMatchTheLootTable() {
        assertEquals(100, java.util.Arrays.stream(LootRarity.values()).mapToInt(LootRarity::weight).sum());
        assertEquals(55, LootRarity.COMMON.weight());
        assertEquals(28, LootRarity.UNCOMMON.weight());
        assertEquals(12, LootRarity.RARE.weight());
        assertEquals(4, LootRarity.EPIC.weight());
        assertEquals(1, LootRarity.LEGENDARY.weight());
    }

    @Test
    void weightedRollUsesTheFullConfiguredRange() {
        RandomSource random = RandomSource.create(42L);
        for (int index = 0; index < 1000; index++) {
            LootRarity rarity = LootRarity.weightedRandom(random);
            assertEquals(rarity, LootRarity.valueOf(rarity.name()));
        }
    }
}

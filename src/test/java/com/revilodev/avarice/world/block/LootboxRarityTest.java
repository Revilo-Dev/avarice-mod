package com.revilodev.avarice.world.block;

import static org.junit.jupiter.api.Assertions.assertTrue;

import net.minecraft.util.RandomSource;
import org.junit.jupiter.api.Test;

final class LootboxRarityTest {
    @Test
    void higherRaritiesAlwaysHaveAtLeastAsManyLootRolls() {
        var random = RandomSource.create(42L);
        for (var rarity : LootboxRarity.values()) {
            int count = rarity.itemCount(random);
            assertTrue(count >= 3 + rarity.ordinal());
        }
    }
}

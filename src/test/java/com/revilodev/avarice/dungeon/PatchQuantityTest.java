package com.revilodev.avarice.dungeon;

import net.minecraft.util.RandomSource;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class PatchQuantityTest {
    @Test void soloScalingIsUnchangedAndEachPlayerAddsAnotherShare() {
        for (int seed = 0; seed < 100; seed++) {
            int solo = PatchQuantity.roll(RandomSource.create(seed), 1, 1);
            assertTrue(solo >= 3 && solo <= 8);
            assertEquals(solo, PatchQuantity.roll(RandomSource.create(seed), 1, 1, 1));
            assertEquals(solo * 2, PatchQuantity.roll(RandomSource.create(seed), 1, 1, 2));
            assertEquals(solo * 4, PatchQuantity.roll(RandomSource.create(seed), 1, 1, 4));
        }
    }

    @Test void playerScalingCombinesWithFloorAndCardsBeforeRounding() {
        int seed = 58;
        int base = PatchQuantity.roll(RandomSource.create(seed), 1, 1);
        assertEquals(Math.round(base * Math.pow(1.08, 4) * 1.25 * 3),
                PatchQuantity.roll(RandomSource.create(seed), 5, 1.25, 3));
    }

    @Test void EmptyOrLargePartiesRespectExistingSpawnLimits() {
        assertEquals(PatchQuantity.roll(RandomSource.create(4), 1, 1),
                PatchQuantity.roll(RandomSource.create(4), 1, 1, 0));
        assertEquals(256, PatchQuantity.roll(RandomSource.create(4), 100, 10, 64));
    }
}

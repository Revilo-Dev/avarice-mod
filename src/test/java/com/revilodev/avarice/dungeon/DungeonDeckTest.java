package com.revilodev.avarice.dungeon;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Set;
import java.util.UUID;
import net.minecraft.util.RandomSource;
import org.junit.jupiter.api.Test;

final class DungeonDeckTest {
    @Test
    void opensFloorBoostersAfterArrivalAndPreservesPendingChoices() {
        UUID owner = UUID.randomUUID();
        DungeonDeck.RunState run = new DungeonDeck.RunState(owner, Set.of(owner));
        var random = RandomSource.create(13L);
        DungeonDeck.rollBoosterOptions(run, random);
        var first = run.boosterOptions();
        DungeonDeck.enterFloor(run, 1, random);
        assertEquals(first, run.boosterOptions());
        assertEquals(DungeonDeck.Phase.SELECTING_BOOSTER, run.phase());
        assertTrue(DungeonDeck.applyBooster(run, new DungeonDeck.BoosterOption(null, null, 1, new int[DungeonDeck.CardType.values().length], 0)));
        DungeonDeck.enterFloor(run, 2, random);
        assertEquals(DungeonDeck.Phase.SELECTING_BOOSTER, run.phase());
        var second = run.boosterOptions();
        DungeonDeck.enterFloor(run, 2, random);
        assertEquals(second, run.boosterOptions());
    }

    @Test
    void rollsAllBoosterTiersAndAppliesModifierCopies() {
        UUID owner = UUID.randomUUID();
        DungeonDeck.RunState run = new DungeonDeck.RunState(owner, Set.of(owner));

        DungeonDeck.rollBoosterOptions(run, RandomSource.create(11L));

        assertEquals(4, run.boosterOptions().size());
        DungeonDeck.BoosterOption option = new DungeonDeck.BoosterOption(null, null, 1, new int[]{2, 0, 0, 0, 0, 0, 0, 0, 0}, 0);
        assertTrue(DungeonDeck.applyBooster(run, option));
        assertEquals(1.10D, run.modifiers().healthMultiplier());
    }

    @Test
    void rejectsBoosterWhenCapacityWouldBeExceeded() {
        UUID owner = UUID.randomUUID();
        DungeonDeck.RunState run = new DungeonDeck.RunState(owner, Set.of(owner));
        DungeonDeck.rollBoosterOptions(run, RandomSource.create(12L));

        int[] cards = new int[DungeonDeck.CardType.values().length];
        cards[0] = DungeonDeck.deckCapacity(run) + 1;

        assertFalse(DungeonDeck.applyBooster(run, new DungeonDeck.BoosterOption(null, null, 1, cards, 0)));
    }
}

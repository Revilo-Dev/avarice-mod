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

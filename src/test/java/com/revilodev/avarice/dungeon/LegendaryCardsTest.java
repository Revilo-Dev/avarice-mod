package com.revilodev.avarice.dungeon;

import org.junit.jupiter.api.Test;
import net.minecraft.util.RandomSource;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

final class LegendaryCardsTest {
    @Test void legendaryCardsOnlyHaveOneFixedBenefit() {
        var random = RandomSource.create(112);
        var found = new HashSet<DungeonDeck.CardType>();
        for (int i = 0; i < 1000; i++) {
            var card = DungeonDeck.pullCard(random, DungeonDeck.Rarity.LEGENDARY);
            assertNull(card.negative());
            assertTrue(card.positive().legendaryOnly());
            assertEquals(1, card.amount(card.positive()));
            found.add(card.positive());
        }
        assertEquals(7, found.size());
    }
    @Test void betterPacksGiveStrongerNonLegendaryCards() {
        var random = RandomSource.create(17);
        for (var tier : DungeonDeck.BoosterTier.values()) for (int i = 0; i < 50; i++) {
            var pack = DungeonDeck.BoosterOption.random(random, tier, 0, 1);
            for (var card : pack.cards()) if (card.rarity() != DungeonDeck.Rarity.LEGENDARY) {
                assertTrue(card.rarity().ordinal() >= tier.ordinal());
                assertNotNull(card.negative());
                assertFalse(card.positive().legendaryOnly());
            }
        }
    }
    @Test void legendaryDrawsAreVeryRareAndDoNotGainFloorWeight() {
        var random = RandomSource.create(7349);
        int legendary = 0;
        for (int i = 0; i < 100000; i++) if (DeckRules.rollRarity(random, 1) == DungeonDeck.Rarity.LEGENDARY) legendary++;
        assertTrue(legendary > 50 && legendary < 160);
        assertEquals(DeckRules.rarityWeight(4, 1), DeckRules.rarityWeight(4, 100));
    }
}

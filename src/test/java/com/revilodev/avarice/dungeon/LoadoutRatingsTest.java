package com.revilodev.avarice.dungeon;

import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.Test;
import net.minecraft.util.RandomSource;

final class LoadoutRatingsTest {
    @Test void ratingsKeepOldPointScaleAndReflectBuildDifferences() {
        for (var definition : LoadoutPresetRegistry.all())
            for (int rating : LoadoutRatings.of(definition)) assertTrue(rating >= 1 && rating <= 5);
        var spellblade = LoadoutRatings.of(LoadoutPresetRegistry.byId("spellblade").orElseThrow());
        var knight = LoadoutRatings.of(LoadoutPresetRegistry.byId("knight").orElseThrow());
        assertTrue(spellblade[2] > knight[2]);
    }
    @Test void boosterPoolIncludesEliteModifierWithoutChangingExistingCardOrdinals() {
        assertEquals(8, DungeonDeck.CardType.XP.ordinal());
        int elites = 0;
        var random = RandomSource.create(8153);
        for (int i = 0; i < 200; i++) elites += DungeonDeck.BoosterOption.random(random, DungeonDeck.BoosterTier.BASIC, 0)
                .cards().stream().filter(card -> card.negative() == DungeonDeck.CardType.ELITES).count();
        assertTrue(elites > 0);
    }
}

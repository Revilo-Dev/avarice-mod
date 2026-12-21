package com.revilodev.avarice.dungeon;

import static org.junit.jupiter.api.Assertions.*;
import java.util.Set;
import java.util.UUID;
import net.minecraft.util.RandomSource;
import org.junit.jupiter.api.Test;

final class DungeonDeckTest {
    @Test void laterFloorsImproveBoosterRarities() {
        int first = 0, second = 0, tenth = 0;
        var floorOne = RandomSource.create(831);
        var floorTwo = RandomSource.create(831);
        var floorTen = RandomSource.create(831);
        for (int draw = 0; draw < 2000; draw++) {
            first += DungeonDeck.BoosterOption.random(floorOne, DungeonDeck.BoosterTier.BASIC, 0, 1).cards().stream().mapToInt(DungeonDeck.Card::strength).sum();
            second += DungeonDeck.BoosterOption.random(floorTwo, DungeonDeck.BoosterTier.BASIC, 0, 2).cards().stream().mapToInt(DungeonDeck.Card::strength).sum();
            tenth += DungeonDeck.BoosterOption.random(floorTen, DungeonDeck.BoosterTier.BASIC, 0, 10).cards().stream().mapToInt(DungeonDeck.Card::strength).sum();
        }
        assertTrue(second > first);
        assertTrue(tenth > second);
    }
    @Test void pendingFloorSurvivesSavingAndRetriesWithoutAnotherPack() {
        var original = run();
        DungeonDeck.resumeActiveRun(original);
        DungeonDeck.prepareFloor(original, 2, RandomSource.create(7));
        DungeonDeck.applyBooster(original, original.boosterOptions().getFirst());
        var snapshot = DungeonDeck.snapshot(UUID.randomUUID(), original);
        var encoded = DungeonDeck.Snapshot.CODEC.encodeStart(com.mojang.serialization.JsonOps.INSTANCE, snapshot).getOrThrow();
        var decoded = DungeonDeck.Snapshot.CODEC.parse(com.mojang.serialization.JsonOps.INSTANCE, encoded).getOrThrow();
        var restored = run();
        DungeonDeck.restore(restored, decoded, RandomSource.create(9));
        assertEquals(2, restored.pendingFloor());
        var hand = restored.hand();
        DungeonDeck.resumeActiveRun(restored);
        assertEquals(0, restored.pendingFloor());
        DungeonDeck.retryFloor(restored, 2);
        assertEquals(hand, restored.hand());
        assertEquals(2, restored.pendingFloor());
        assertEquals(DungeonDeck.Phase.EDITING_DECK, restored.phase());
    }
    @Test void treasureRoomCardsAddOneRegardlessOfRarity() {
        var run = run();
        var card = new DungeonDeck.Card(DungeonDeck.Rarity.LEGENDARY, DungeonDeck.CardType.TREASURE_ROOMS, null);
        DungeonDeck.addCard(run, card);
        DungeonDeck.moveCard(run, true, 0);
        assertEquals(1, run.deckCardCounts()[DungeonDeck.CardType.TREASURE_ROOMS.ordinal()]);
        assertEquals("+1 Treasure rooms", card.effectText(card.positive()));
    }
    @Test void sortsHandByRarityButPreservesManualDeckOrder() {
        var run = run();
        var common = DungeonDeck.pullCard(RandomSource.create(1), DungeonDeck.Rarity.COMMON);
        var rare = DungeonDeck.pullCard(RandomSource.create(2), DungeonDeck.Rarity.RARE);
        var legendary = DungeonDeck.pullCard(RandomSource.create(3), DungeonDeck.Rarity.LEGENDARY);
        DungeonDeck.addCard(run, common);
        DungeonDeck.addCard(run, legendary);
        DungeonDeck.addCard(run, rare);
        assertEquals(java.util.List.of(legendary, rare, common), run.hand());
        assertTrue(DungeonDeck.placeCard(run, true, 2, 0));
        assertTrue(DungeonDeck.placeCard(run, true, 0, 0));
        assertEquals(java.util.List.of(legendary, common), run.cards());
        assertTrue(DungeonDeck.placeCard(run, false, 0, 2));
        assertEquals(java.util.List.of(common, legendary), run.cards());
        assertFalse(DungeonDeck.placeCard(run, true, 0, 3));
        assertEquals(java.util.List.of(rare), run.hand());
    }
    private DungeonDeck.RunState run() {
        var owner = UUID.randomUUID();
        return new DungeonDeck.RunState(owner, Set.of(owner));
    }

    @Test void expandsCapacityEveryFiveLevels() {
        assertEquals(6, DungeonDeck.capacityForLevel(1));
        assertEquals(6, DungeonDeck.capacityForLevel(5));
        assertEquals(12, DungeonDeck.capacityForLevel(6));
        assertEquals(12, DungeonDeck.capacityForLevel(10));
        assertEquals(18, DungeonDeck.capacityForLevel(11));
        assertEquals(24, DungeonDeck.capacityForLevel(16));
        assertEquals(30, DungeonDeck.capacityForLevel(21));
        assertEquals(120, DungeonDeck.capacityForLevel(100));
        assertEquals(6, DungeonDeck.capacityForLevel(-1));
    }

    @Test void boosterAddsToHandAndWaitsForConfirmation() {
        var run = run();
        DungeonDeck.rollBoosterOptions(run, RandomSource.create(1));
        assertTrue(DungeonDeck.applyBooster(run, run.boosterOptions().getFirst()));
        assertEquals(DungeonDeck.Phase.EDITING_DECK, run.phase());
        assertTrue(run.hand().size() >= 3);
        assertEquals(0, DungeonDeck.deckCardCount(run));
        assertEquals(DungeonDeck.Modifiers.empty(), run.modifiers());
    }

    @Test void everyNonLegendaryHasBothEffects() {
        var random = RandomSource.create(42);
        for (var rarity : DungeonDeck.Rarity.values()) for (int count = 0; count < 100; count++) {
            var card = DungeonDeck.pullCard(random, rarity);
            assertFalse(card.positive().negative());
            if (rarity == DungeonDeck.Rarity.LEGENDARY) assertNull(card.negative());
            else assertTrue(card.negative().negative());
        }
        assertThrows(IllegalArgumentException.class, () -> new DungeonDeck.Card(DungeonDeck.Rarity.COMMON, DungeonDeck.CardType.PLAYER_HEALTH, null));
    }

    @Test void fullDeckStillAcceptsPacksButRejectsExtraEquippedCards() {
        var run = run();
        var card = new DungeonDeck.Card(DungeonDeck.Rarity.COMMON, DungeonDeck.CardType.LOOT_QUANTITY, DungeonDeck.CardType.ENEMY_DAMAGE);
        for (int i = 0; i < 7; i++) DungeonDeck.addCard(run, card);
        for (int i = 0; i < 6; i++) assertTrue(DungeonDeck.moveCard(run, true, 0));
        assertFalse(DungeonDeck.moveCard(run, true, 0));
        assertEquals(6, run.cards().size());
        assertEquals(.3, run.modifiers().quantityBonusModifier(), .00001);
        assertEquals(1.3, run.modifiers().damageMultiplier(), .00001);
        DungeonDeck.rollBoosterOptions(run, RandomSource.create(5));
        assertTrue(DungeonDeck.applyBooster(run, run.boosterOptions().getFirst()));
        assertTrue(DungeonDeck.moveCard(run, false, 0));
        assertEquals(5, run.cards().size());
        assertEquals(.25, run.modifiers().quantityBonusModifier(), .00001);
        assertFalse(DungeonDeck.moveCard(run, true, -1));
        assertFalse(DungeonDeck.moveCard(run, false, 100));
    }

    @Test void floorPreparationKeepsCardsAndPendingChoices() {
        var run = run();
        DungeonDeck.addCard(run, DungeonDeck.pullCard(RandomSource.create(1), DungeonDeck.Rarity.LEGENDARY));
        DungeonDeck.moveCard(run, true, 0);
        DungeonDeck.resumeActiveRun(run);
        DungeonDeck.prepareFloor(run, 2, RandomSource.create(2));
        var options = run.boosterOptions();
        DungeonDeck.prepareFloor(run, 2, RandomSource.create(3));
        assertEquals(options, run.boosterOptions());
        assertEquals(1, run.cards().size());
        assertEquals(DungeonDeck.Phase.SELECTING_BOOSTER, run.phase());
    }

    @Test void snapshotsPreserveIndividualCardsAndEditingPhase() {
        var original = run();
        DungeonDeck.addCard(original, DungeonDeck.pullCard(RandomSource.create(5), DungeonDeck.Rarity.LEGENDARY));
        DungeonDeck.addCard(original, DungeonDeck.pullCard(RandomSource.create(6), DungeonDeck.Rarity.RARE));
        DungeonDeck.moveCard(original, true, 0);
        DungeonDeck.editDeck(original);
        var snapshot = DungeonDeck.snapshot(UUID.randomUUID(), original);
        var encoded = DungeonDeck.Snapshot.CODEC.encodeStart(com.mojang.serialization.JsonOps.INSTANCE, snapshot).getOrThrow();
        var decoded = DungeonDeck.Snapshot.CODEC.parse(com.mojang.serialization.JsonOps.INSTANCE, encoded).getOrThrow();
        var restored = run();
        DungeonDeck.restore(restored, decoded, RandomSource.create(1));
        assertEquals(original.cards(), restored.cards());
        assertEquals(original.hand(), restored.hand());
        assertEquals(original.deckCardCounts().length, restored.deckCardCounts().length);
        assertArrayEquals(original.deckCardCounts(), restored.deckCardCounts());
        assertEquals(DungeonDeck.Phase.EDITING_DECK, restored.phase());
    }

    @Test void discardingOnlyRemovesSelectedHandCard() {
        var run = run();
        var first = DungeonDeck.pullCard(RandomSource.create(1), DungeonDeck.Rarity.RARE);
        var second = DungeonDeck.pullCard(RandomSource.create(2), DungeonDeck.Rarity.LEGENDARY);
        DungeonDeck.addCard(run, first);
        DungeonDeck.addCard(run, second);
        assertTrue(DungeonDeck.discardCard(run, 1));
        assertEquals(java.util.List.of(second), run.hand());
        assertFalse(DungeonDeck.discardCard(run, -1));
        assertFalse(DungeonDeck.discardCard(run, 1));
    }

    @Test void invalidRulesAreRejectedAndCapacityIsBounded() {
        assertThrows(IllegalArgumentException.class, () -> new DeckRules.Capacity(5, 6, java.util.List.of(0, 0, 0, 0, 0)));
        assertThrows(IllegalArgumentException.class, () -> new DeckRules.Capacity(5, 6, java.util.List.of(1, 1)));
        var invalid = com.google.gson.JsonParser.parseString("{\"levels_per_band\":0,\"slots_per_band\":6}");
        assertTrue(DeckRules.Capacity.CODEC.parse(com.mojang.serialization.JsonOps.INSTANCE, invalid).error().isPresent());
        assertEquals(512, new DeckRules.Capacity(1, 24).atLevel(100));
    }
}

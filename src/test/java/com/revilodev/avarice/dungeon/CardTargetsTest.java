package com.revilodev.avarice.dungeon;

import com.mojang.serialization.JsonOps;
import java.util.List;
import net.minecraft.util.RandomSource;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static com.revilodev.avarice.dungeon.DungeonDeck.*;

final class CardTargetsTest {
    @Test void metalsCardsScaleWithRarityAndSurviveSaving() {
        for (var rarity : Rarity.values()) {
            var card = new Card(rarity, CardType.METALS_CHANCE, rarity == Rarity.LEGENDARY ? null : CardType.ENEMY_DAMAGE);
            var encoded = Card.CODEC.encodeStart(JsonOps.INSTANCE, card).getOrThrow();
            assertEquals(card, Card.CODEC.parse(JsonOps.INSTANCE, encoded).getOrThrow());
            assertEquals("+" + (rarity.ordinal() + 1) * 5 + "% Metals chance", card.effectText(CardType.METALS_CHANCE));
        }
        var random = RandomSource.create(734);
        assertTrue(java.util.stream.IntStream.range(0, 1000).anyMatch(i -> pullCard(random, Rarity.RARE).positive() == CardType.METALS_CHANCE));
    }
    @Test void codecRetainsTargetsAndMigratesOldGenericCards() {
        var card = new Card(Rarity.RARE, CardType.SKILLS, CardType.ENEMY_DAMAGE, "AGILITY");
        var encoded = Card.CODEC.encodeStart(JsonOps.INSTANCE, card).getOrThrow();
        assertEquals(card, Card.CODEC.parse(JsonOps.INSTANCE, encoded).getOrThrow());
        encoded.getAsJsonObject().remove("target");
        assertEquals("STRENGTH", Card.CODEC.parse(JsonOps.INSTANCE, encoded).getOrThrow().target());
        assertThrows(IllegalArgumentException.class, () -> new Card(Rarity.COMMON, CardType.SKILLS, CardType.ENEMY_DAMAGE, "INVALID"));
    }
    @Test void rankBonusesApplyOnlyToTheirSpecificTargetAndClear() {
        var data = new Object();
        var cards = List.of(new Card(Rarity.COMMON, CardType.SKILLS, CardType.ENEMY_DAMAGE, "STRENGTH"),
                new Card(Rarity.EPIC, CardType.SKILLS, CardType.ENEMY_HEALTH, "AGILITY"),
                new Card(Rarity.LEGENDARY, CardType.MASTERY, null, "ICE"));
        DeckEffects.bind(data, cards, CardType.SKILLS);
        assertEquals(1, DeckEffects.ranks(data, "STRENGTH"));
        assertEquals(1, DeckEffects.ranks(data, "AGILITY"));
        assertEquals(0, DeckEffects.ranks(data, "LUCK"));
        assertEquals(0, DeckEffects.ranks(data, "ICE"));
        DeckEffects.bind(data, List.of(), CardType.SKILLS);
        assertEquals(0, DeckEffects.ranks(data, "AGILITY"));
    }
    @Test void lootTradeoffsHaveStrongerAlternativeBonusesAndFlatRoomLosses() {
        var random = RandomSource.create(281);
        int tradeoffs = 0;
        for (int index = 0; index < 1000; index++) {
            var card = pullCard(random, Rarity.EPIC);
            if (!card.negative().economyLoss()) continue;
            tradeoffs++;
            assertEquals(8, card.amount(card.positive()));
            assertEquals(card.negative().flat() ? 1 : 4, card.amount(card.negative()));
            assertNotEquals(card.positive().title(), card.negative().title());
        }
        assertTrue(tradeoffs > 0);
        assertEquals("+5% Enemy Damage", new Card(Rarity.COMMON, CardType.PLAYER_DAMAGE, CardType.ENEMY_DAMAGE).effectText(CardType.ENEMY_DAMAGE));
        assertEquals("-1 Treasure room", new Card(Rarity.EPIC, CardType.LOOT_QUANTITY, CardType.TREASURE_ROOM_LOSS).effectText(CardType.TREASURE_ROOM_LOSS));
        assertThrows(IllegalArgumentException.class, () -> new Card(Rarity.COMMON, CardType.SKILLS, CardType.LOOT_QUANTITY_LOSS));
        var rules = new com.revilodev.avarice.room.RoomRules("archive", List.of(com.revilodev.avarice.room.RoomType.ENTRY_ROOM, com.revilodev.avarice.room.RoomType.EXIT_ROOM), 100, 18, 1.25, 3, 2);
        assertEquals(0, rules.withTreasures(1, -9).treasureRooms());
        assertEquals(16, rules.withTreasures(1, -9).roomCount(1));
    }
}

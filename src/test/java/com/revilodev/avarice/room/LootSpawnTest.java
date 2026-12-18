package com.revilodev.avarice.room;

import static org.junit.jupiter.api.Assertions.*;
import net.minecraft.util.RandomSource;
import org.junit.jupiter.api.Test;

final class LootSpawnTest {
    private RoomMarker marker(String category, int weight) {
        return new RoomMarker(RoomMarkerType.LOOT_SPAWN, 0, 1, 0, "north", "", "", 1, 1, 3, weight, category);
    }

    @Test void anyKeepsCratesWithRareCompanionBooks() {
        var random = RandomSource.create(6742);
        int books = 0;
        for (int i = 0; i < 10000; i++) {
            var pick = LootSpawn.roll(marker("any", 100), random);
            if (pick.category().equals(LootSpawn.BOOKS)) {
                books++;
                assertTrue(pick.companion());
            } else assertEquals(new LootSpawn("any", false), pick);
        }
        assertTrue(books > 100 && books < 300, "knowledge books should be rare in any");
    }

    @Test void explicitCategoriesHonorTheExistingWeightControl() {
        var random = RandomSource.create(924);
        for (String category : LootSpawn.CATEGORIES) {
            if (category.equals("any")) continue;
            for (int i = 0; i < 100; i++) assertEquals(new LootSpawn(category, false), LootSpawn.roll(marker(category, 100), random));
        }
        for (int i = 0; i < 100; i++) {
            var pick = LootSpawn.roll(marker(LootSpawn.BOOKS, 0), random);
            assertTrue(pick.category().equals("any") || pick.companion());
        }
    }

    @Test void oldBookPoisMigrateAndBookCategorySurvivesSave() throws Exception {
        var migrated = new RoomMarker(RoomMarkerType.POINT_OF_INTEREST, 0, 1, 0, "north", "avarice:knowledge_book_block", "", 1, 1);
        assertEquals(RoomMarkerType.LOOT_SPAWN, migrated.type());
        assertEquals(LootSpawn.BOOKS, migrated.lootType());
        assertEquals(100, migrated.lootWeight());
        assertEquals("", migrated.dataId());
        var definition = new RoomDefinition(1, "books", RoomType.ROOM, 2, 2, 2, 0, 0, 0,
                java.util.List.of("minecraft:air"), java.util.List.of(migrated), java.util.List.of(RoomRotation.NONE), java.util.List.of(), 1);
        var snapshot = new RoomSnapshot(definition, java.util.List.of());
        var store = new RoomStore(java.nio.file.Files.createTempDirectory("avarice-loot-books"));
        store.save(snapshot);
        assertEquals(migrated, store.load("books").definition().markers().getFirst());
    }
}

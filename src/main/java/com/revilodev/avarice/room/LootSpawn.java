package com.revilodev.avarice.room;

import java.util.List;
import net.minecraft.util.RandomSource;

public record LootSpawn(String category, boolean companion) {
    public static final String BOOKS = "knowledge_books";
    public static final List<String> CATEGORIES = List.of("any", "common", "uncommon", "rare", "epic", "legendary", "coins", BOOKS, "treasure");
    public static final int ANY_BOOK_WEIGHT = 2;
    public static final int ANY_COIN_WEIGHT = 20;

    public static LootSpawn roll(RoomMarker marker, RandomSource random) {
        if (marker.lootType().equals("coins")) return new LootSpawn("coins", false);
        if (!marker.lootType().equals("any") && random.nextInt(100) < marker.lootWeight())
            return new LootSpawn(marker.lootType(), false);
        if (random.nextInt(100) < ANY_COIN_WEIGHT) return new LootSpawn("coins", false);
        return random.nextInt(100) < ANY_BOOK_WEIGHT ? new LootSpawn(BOOKS, true) : new LootSpawn("any", false);
    }
}

package com.revilodev.avarice.room;

public record RoomMarker(
        RoomMarkerType type,
        int x,
        int y,
        int z,
        String facing,
        String dataId,
        String connectionId,
        int openingWidth,
        int openingHeight,
        int radius,
        int lootWeight,
        String lootType,
        Integer spawnPercent,
        boolean locked
) {
    public static final String PLAYER = "player";

    public boolean playerSpawn() { return type == RoomMarkerType.MOB_SPAWN && dataId.equals(PLAYER); }

    public RoomMarker(RoomMarkerType type, int x, int y, int z, String facing, String dataId, String connectionId,
                      int openingWidth, int openingHeight, int radius, int lootWeight, String lootType, Integer spawnPercent) {
        this(type, x, y, z, facing, dataId, connectionId, openingWidth, openingHeight, radius, lootWeight, lootType, spawnPercent, false);
    }
    public RoomMarker(RoomMarkerType type, int x, int y, int z, String facing, String dataId, String connectionId,
                      int openingWidth, int openingHeight, int radius, int lootWeight, String lootType) {
        this(type, x, y, z, facing, dataId, connectionId, openingWidth, openingHeight, radius, lootWeight, lootType, 25);
    }
    public RoomMarker {
        if (spawnPercent == null) spawnPercent = 25;
        if (spawnPercent < 0 || spawnPercent > 100) throw new IllegalArgumentException("spawn percent must be between 0 and 100");
        if (type == RoomMarkerType.CHEST_SPAWN) type = RoomMarkerType.LOOT_SPAWN;
        if (type == null) throw new IllegalArgumentException("marker type is required");
        if (type != RoomMarkerType.CONNECTION) locked = false;
        if (dataId == null) dataId = "";
        if (type == RoomMarkerType.MOB_SPAWN && dataId.equals("minecraft:player")) dataId = PLAYER;
        if ((type == RoomMarkerType.POINT_OF_INTEREST || type == RoomMarkerType.LOOT_SPAWN) && dataId.equals("avarice:coin_pile")) {
            if (type == RoomMarkerType.POINT_OF_INTEREST) spawnPercent = 100;
            type = RoomMarkerType.LOOT_SPAWN;
            dataId = "";
            lootType = "coins";
            lootWeight = 100;
            if (radius == 0) radius = 3;
        }
        if (type == RoomMarkerType.POINT_OF_INTEREST && dataId.equals("avarice:knowledge_book_block")) {
            type = RoomMarkerType.LOOT_SPAWN;
            dataId = "";
            lootType = LootSpawn.BOOKS;
            lootWeight = 100;
            if (radius == 0) radius = 3;
        }
        if (type == RoomMarkerType.MOB_SPAWN && dataId.isBlank()) dataId = "pool:d1-random";
        if (connectionId == null) connectionId = "";
        if (facing == null) facing = "north";
        if (!java.util.Set.of("north", "south", "east", "west").contains(facing)) throw new IllegalArgumentException("Invalid marker facing");
        if (openingWidth < 1 || openingHeight < 1) throw new IllegalArgumentException("marker opening must be positive");
        if (radius == 0) radius = type == RoomMarkerType.MOB_SPAWN ? 5 : type == RoomMarkerType.LOOT_SPAWN ? 10 : 0;
        int maximumRadius = type == RoomMarkerType.LOOT_SPAWN ? 10 : 32;
        if (radius < 0 || radius > maximumRadius) throw new IllegalArgumentException("marker radius must be between 0 and " + maximumRadius);
        if (lootWeight < 0 || lootWeight > 100) throw new IllegalArgumentException("loot weight must be between 0 and 100");
        if (lootType == null || lootType.isBlank()) lootType = "any";
        lootType = lootType.toLowerCase(java.util.Locale.ROOT);
        if (!LootSpawn.CATEGORIES.contains(lootType)) {
            throw new IllegalArgumentException("unknown loot type " + lootType);
        }
    }

    public RoomMarker(RoomMarkerType type, int x, int y, int z, String facing, String dataId,
                      String connectionId, int openingWidth, int openingHeight) {
        this(type, x, y, z, facing, dataId, connectionId, openingWidth, openingHeight, 0, 0, "any");
    }
}

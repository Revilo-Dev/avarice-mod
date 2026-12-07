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
        int openingHeight
) {
    public RoomMarker {
        if (type == null) throw new IllegalArgumentException("marker type is required");
        if (dataId == null) dataId = "";
        if (connectionId == null) connectionId = "";
        if (facing == null) facing = "north";
        if (!java.util.Set.of("north", "south", "east", "west").contains(facing)) throw new IllegalArgumentException("Invalid marker facing");
        if (openingWidth < 1 || openingHeight < 1) throw new IllegalArgumentException("marker opening must be positive");
    }
}

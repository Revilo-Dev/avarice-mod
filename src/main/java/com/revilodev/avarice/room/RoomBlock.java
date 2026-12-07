package com.revilodev.avarice.room;

public record RoomBlock(int x, int y, int z, int paletteIndex, String blockEntityData) {
    public RoomBlock {
        if (x < 0 || y < 0 || z < 0) throw new IllegalArgumentException("room block coordinates must be local");
        if (blockEntityData == null) blockEntityData = "";
    }
}

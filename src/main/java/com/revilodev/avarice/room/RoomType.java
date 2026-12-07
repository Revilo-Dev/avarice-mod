package com.revilodev.avarice.room;

import java.util.Locale;

public enum RoomType {
    HALLWAY,
    CORRIDOR,
    ROOM,
    SPECIAL_ROOM,
    BOSS_ROOM,
    SPAWN_ROOM,
    TREASURE_ROOM;

    public static RoomType parse(String value) {
        return valueOf(value.trim().toUpperCase(Locale.ROOT));
    }

    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }
}

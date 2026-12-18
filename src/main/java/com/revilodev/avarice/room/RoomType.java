package com.revilodev.avarice.room;

import java.util.Arrays;
import java.util.Locale;

public enum RoomType {
    MINI_STRUCTURE("mini"), ENTRY_ROOM("entry"), HALLWAY("hallway"), CORRIDOR("corridor"), ROOM("common"),
    SPECIAL_ROOM("special"), BOSS_ROOM("boss"), SPAWN_ROOM("spawn"), TREASURE_ROOM("treasure"), EXIT_ROOM("exit");

    private final String id;

    RoomType(String id) { this.id = id; }

    public static RoomType parse(String value) {
        String key = value.trim().toLowerCase(Locale.ROOT);
        return Arrays.stream(values()).filter(type -> type.id.equals(key) || type.name().equalsIgnoreCase(key))
                .findFirst().orElseThrow(() -> new IllegalArgumentException("Unknown structure type " + value));
    }

    public String id() { return id; }
}

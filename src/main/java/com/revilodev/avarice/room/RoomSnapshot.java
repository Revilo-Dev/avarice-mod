package com.revilodev.avarice.room;

import java.util.List;

public record RoomSnapshot(RoomDefinition definition, List<RoomBlock> blocks) {
    public RoomSnapshot {
        if (definition == null || blocks == null) throw new IllegalArgumentException("room snapshot values are required");
    }
}

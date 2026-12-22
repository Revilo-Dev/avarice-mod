package com.revilodev.avarice.room;

import java.util.List;

public record RoomSnapshot(RoomDefinition definition, List<RoomBlock> blocks) {
    public boolean hasBlock(String id) {
        return blocks.stream().anyMatch(block -> {
            String state = definition.palette().get(block.paletteIndex());
            return state.equals(id) || state.startsWith(id + "[");
        });
    }
    public RoomSnapshot {
        if (definition == null || blocks == null) throw new IllegalArgumentException("room snapshot values are required");
    }
}

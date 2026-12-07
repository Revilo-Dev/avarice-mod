package com.revilodev.avarice.room;

import java.util.List;

public record FloorLayout(List<RoomPlacement> rooms, List<RoomLink> links) {
    public FloorLayout {
        if (rooms == null || links == null) throw new IllegalArgumentException("floor layout values are required");
        rooms = List.copyOf(rooms);
        links = List.copyOf(links);
    }
}

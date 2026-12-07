package com.revilodev.avarice.room;

import java.util.List;
import net.minecraft.core.BlockPos;

public record RoomLink(RoomPlacement from, RoomPlacement to, List<BlockPos> path) {
    public RoomLink {
        if (from == null || to == null || path == null || path.size() < 2) throw new IllegalArgumentException("room link values are required");
        path = List.copyOf(path);
    }
}

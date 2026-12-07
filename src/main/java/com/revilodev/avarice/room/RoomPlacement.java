package com.revilodev.avarice.room;

import net.minecraft.core.BlockPos;

public record RoomPlacement(RoomSnapshot room, BlockPos origin, RoomRotation rotation) {
    public BlockPos at(int x, int y, int z) {
        var def = room.definition();
        return origin.offset(rotation.x(x, z, def.width(), def.depth()), y, rotation.z(x, z, def.width(), def.depth()));
    }

    public BlockPos at(RoomMarker marker) {
        return at(marker.x(), marker.y(), marker.z());
    }

    public BlockPos end() {
        return origin.offset(width() - 1, room.definition().height() - 1, depth() - 1);
    }

    public int width() { return rotation.width(room.definition().width(), room.definition().depth()); }
    public int depth() { return rotation.depth(room.definition().width(), room.definition().depth()); }
    public boolean contains(BlockPos pos) {
        return pos.getX() >= origin.getX() && pos.getX() < origin.getX() + width()
                && pos.getY() >= origin.getY() && pos.getY() < origin.getY() + room.definition().height()
                && pos.getZ() >= origin.getZ() && pos.getZ() < origin.getZ() + depth();
    }
}

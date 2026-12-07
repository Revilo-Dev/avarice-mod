package com.revilodev.avarice.room;

import net.minecraft.core.BlockPos;

public record RoomPlacement(RoomSnapshot room, BlockPos origin, RoomRotation rotation) {
    public int width() { return rotation.width(room.definition().width(), room.definition().depth()); }
    public int depth() { return rotation.depth(room.definition().width(), room.definition().depth()); }
    public boolean contains(BlockPos pos) {
        return pos.getX() >= origin.getX() && pos.getX() < origin.getX() + width()
                && pos.getY() >= origin.getY() && pos.getY() < origin.getY() + room.definition().height()
                && pos.getZ() >= origin.getZ() && pos.getZ() < origin.getZ() + depth();
    }
}

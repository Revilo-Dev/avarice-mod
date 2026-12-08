package com.revilodev.avarice.room;

import net.minecraft.util.StringRepresentable;

public enum RoomMarkerType implements StringRepresentable {
    CONNECTION,
    POINT_OF_INTEREST,
    CHEST_SPAWN,
    MOB_SPAWN,
    SUBSTRUCTURE_SPAWN;

    @Override
    public String getSerializedName() { return name().toLowerCase(java.util.Locale.ROOT); }
}

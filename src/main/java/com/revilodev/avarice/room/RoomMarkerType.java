package com.revilodev.avarice.room;

import net.minecraft.util.StringRepresentable;

public enum RoomMarkerType implements StringRepresentable {
    CONNECTION,
    POINT_OF_INTEREST,
    LOOT_SPAWN,
    MOB_SPAWN,
    SUBSTRUCTURE_SPAWN,
    CHEST_SPAWN;

    public static final net.minecraft.util.StringRepresentable.EnumCodec<RoomMarkerType> CODEC =
            net.minecraft.util.StringRepresentable.fromEnum(RoomMarkerType::values);

    @Override
    public String getSerializedName() { return name().toLowerCase(java.util.Locale.ROOT); }
}

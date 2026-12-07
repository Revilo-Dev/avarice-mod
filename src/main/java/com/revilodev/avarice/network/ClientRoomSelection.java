package com.revilodev.avarice.network;

import net.minecraft.core.BlockPos;

public final class ClientRoomSelection {
    private static BlockPos first;
    private static BlockPos second;

    private ClientRoomSelection() { }

    public static void apply(RoomSelectionPayload payload) {
        first = payload.clear() ? null : payload.first();
        second = payload.clear() ? null : payload.second();
    }

    public static BlockPos first() { return first; }
    public static BlockPos second() { return second; }
}

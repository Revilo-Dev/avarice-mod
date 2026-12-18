package com.revilodev.avarice.client.ui;

import com.revilodev.avarice.network.RoomAuthoringPayload;
public final class ClientRoomAuthoring {
    public static java.util.List<com.revilodev.avarice.room.RoomDefinition> minis = java.util.List.of();
    private ClientRoomAuthoring() { }

    public static void open(RoomAuthoringPayload payload) {
        minis = java.util.List.of(new com.google.gson.Gson().fromJson(payload.minis(), com.revilodev.avarice.room.RoomDefinition[].class));
        ClientScreenAccess.open(new RoomAuthoringScreen(payload));
    }
}

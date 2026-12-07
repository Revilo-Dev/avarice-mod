package com.revilodev.avarice.client.ui;

import com.revilodev.avarice.network.RoomAuthoringPayload;
public final class ClientRoomAuthoring {
    private ClientRoomAuthoring() { }

    public static void open(RoomAuthoringPayload payload) {
        ClientScreenAccess.open(new RoomAuthoringScreen(payload));
    }
}

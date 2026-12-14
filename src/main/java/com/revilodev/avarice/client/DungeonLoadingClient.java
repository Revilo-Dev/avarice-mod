package com.revilodev.avarice.client;

import com.revilodev.avarice.client.ui.ClientScreenAccess;
import com.revilodev.avarice.client.ui.DungeonLoadingScreen;
import com.revilodev.avarice.network.DungeonLoadingPayload;

public final class DungeonLoadingClient {
    private DungeonLoadingClient() { }

    public static void apply(DungeonLoadingPayload payload) {
        if (payload.loading()) ClientScreenAccess.open(new DungeonLoadingScreen(payload.floor()));
        else if (ClientScreenAccess.current() instanceof DungeonLoadingScreen) ClientScreenAccess.open(null);
    }
}

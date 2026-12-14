package com.revilodev.avarice.client;

import com.revilodev.avarice.client.ui.ClientScreenAccess;
import com.revilodev.avarice.client.ui.DungeonCompleteScreen;
import com.revilodev.avarice.network.DungeonCompletePayload;

public final class DungeonCompleteClient {
    private DungeonCompleteClient() { }

    public static void open(DungeonCompletePayload payload) {
        ClientScreenAccess.open(new DungeonCompleteScreen(payload));
    }
}

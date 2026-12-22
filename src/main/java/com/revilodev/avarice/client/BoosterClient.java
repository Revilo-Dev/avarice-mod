package com.revilodev.avarice.client;

import com.revilodev.avarice.client.ui.ClientScreenAccess;
import com.revilodev.avarice.client.ui.DungeonWaveScreen;
import com.revilodev.avarice.network.BoosterDrawPayload;

public final class BoosterClient {
    private BoosterClient() { }
    public static void apply(BoosterDrawPayload payload) {
        if (ClientScreenAccess.current() instanceof DungeonWaveScreen screen && screen.getMenu().containerId == payload.menuId()) screen.purchased(payload);
    }
}

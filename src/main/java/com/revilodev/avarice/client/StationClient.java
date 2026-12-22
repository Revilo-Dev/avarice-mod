package com.revilodev.avarice.client;

import com.revilodev.avarice.client.ui.*;
import com.revilodev.avarice.network.StationUpdate;

public final class StationClient {
    private StationClient() { }
    public static void apply(StationUpdate payload) {
        if (ClientScreenAccess.current() instanceof StationScreen screen && screen.getMenu().containerId == payload.menuId()) {
            screen.getMenu().apply(payload); screen.refreshView();
        }
    }
}

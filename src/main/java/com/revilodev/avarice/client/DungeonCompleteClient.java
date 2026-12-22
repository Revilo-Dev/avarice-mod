package com.revilodev.avarice.client;

import com.revilodev.avarice.client.ui.ClientScreenAccess;
import com.revilodev.avarice.client.ui.DungeonCompleteScreen;
import com.revilodev.avarice.network.DungeonCompletePayload;

@net.neoforged.fml.common.EventBusSubscriber(modid = "avarice", value = net.neoforged.api.distmarker.Dist.CLIENT)
public final class DungeonCompleteClient {
    private DungeonCompleteClient() { }

    @net.neoforged.bus.api.SubscribeEvent
    public static void register(net.neoforged.neoforge.client.network.event.RegisterClientPayloadHandlersEvent event) {
        event.register(com.revilodev.avarice.network.CompletionStash.TYPE, (payload, context) -> stashed(payload));
    }

    public static void open(DungeonCompletePayload payload) {
        ClientScreenAccess.open(new DungeonCompleteScreen(payload));
    }
    public static void stashed(com.revilodev.avarice.network.CompletionStash payload) {
        if (ClientScreenAccess.current() instanceof DungeonCompleteScreen screen) screen.stashed(payload.count());
    }
}

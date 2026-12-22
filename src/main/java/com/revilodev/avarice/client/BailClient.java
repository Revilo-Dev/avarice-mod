package com.revilodev.avarice.client;

import com.revilodev.avarice.client.ui.ClientScreenAccess;
import com.revilodev.avarice.network.BailPayload;
import net.minecraft.client.gui.screens.ConfirmScreen;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;

@net.neoforged.fml.common.EventBusSubscriber(modid = "avarice", value = net.neoforged.api.distmarker.Dist.CLIENT)
public final class BailClient {
    private BailClient() { }
    @net.neoforged.bus.api.SubscribeEvent
    public static void register(net.neoforged.neoforge.client.network.event.RegisterClientPayloadHandlersEvent event) {
        event.register(BailPayload.TYPE, (payload, context) -> open(payload));
    }

    public static void open(BailPayload payload) {
        ClientScreenAccess.open(new ConfirmScreen(accepted -> {
            ClientScreenAccess.open(null);
            ClientPacketDistributor.sendToServer(new BailPayload(payload.token(), accepted));
        }, Component.literal("Bail the tower?"), Component.literal("Bailing here will not reward you with any XP, knowledge or items.\nDo you accept your losses?"),
                Component.literal("YES"), Component.literal("NO")) {
            @Override public boolean isPauseScreen() { return false; }
        });
    }
}

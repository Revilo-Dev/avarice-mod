package com.revilodev.avarice.network;

import io.netty.buffer.Unpooled;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.RegistryFriendlyByteBuf;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class CompletionStashTest {
    @Test void everyClientboundAvaricePayloadHasAClientHandler() throws Exception {
        var registry = net.neoforged.neoforge.network.registration.NetworkRegistry.class;
        var registrations = registry.getDeclaredField("PAYLOAD_REGISTRATIONS");
        var handlers = registry.getDeclaredField("CLIENTBOUND_HANDLERS");
        registrations.setAccessible(true);
        handlers.setAccessible(true);
        var payloads = (java.util.Map<?, ?>)registrations.get(null);
        var clients = (java.util.Map<?, ?>)handlers.get(null);
        var event = new net.neoforged.neoforge.client.network.event.RegisterClientPayloadHandlersEvent();
        var play = (java.util.Map<?, ?>)clients.get(net.minecraft.network.ConnectionProtocol.PLAY);
        if (!play.containsKey(BailPayload.TYPE.id())) com.revilodev.avarice.client.BailClient.register(event);
        if (!play.containsKey(CompletionStash.TYPE.id())) com.revilodev.avarice.client.DungeonCompleteClient.register(event);
        assertTrue(play.containsKey(CompletionStash.TYPE.id()));
        for (var entry : payloads.entrySet()) {
            var registered = (java.util.Map<?, ?>)entry.getValue();
            var clientHandlers = (java.util.Map<?, ?>)clients.get(entry.getKey());
            for (var value : registered.values()) {
                var payload = (net.neoforged.neoforge.network.registration.PayloadRegistration<?>)value;
                if (payload.id().getNamespace().equals("avarice") && payload.matchesFlow(net.minecraft.network.protocol.PacketFlow.CLIENTBOUND))
                    assertTrue(clientHandlers.containsKey(payload.id()), "missing client handler for " + payload.id());
            }
        }
    }

    @Test void requestsEmptyResultsAndDepositsRoundTrip() {
        for (int count : new int[]{-1, 0, 256, Integer.MAX_VALUE}) {
            var buffer = new RegistryFriendlyByteBuf(Unpooled.buffer(), RegistryAccess.EMPTY);
            try {
                var value = new CompletionStash(count);
                CompletionStash.CODEC.encode(buffer, value);
                assertEquals(value, CompletionStash.CODEC.decode(buffer));
                assertEquals(0, buffer.readableBytes());
            } finally { buffer.release(); }
        }
    }
}

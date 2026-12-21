package com.revilodev.avarice.network;

import static org.junit.jupiter.api.Assertions.*;
import io.netty.buffer.Unpooled;
import java.util.List;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.RegistryFriendlyByteBuf;
import org.junit.jupiter.api.Test;

final class DungeonCompletePayloadTest {
    @Test void roundTripsRunStatistics() {
        var payload = new DungeonCompletePayload(false, 2, 2, 400, 12, 8, List.of(), 100, List.of(210L, 90L, 1000L, 6L, 1L));
        var buffer = new RegistryFriendlyByteBuf(Unpooled.buffer(), RegistryAccess.EMPTY);
        try {
            DungeonCompletePayload.STREAM_CODEC.encode(buffer, payload);
            assertEquals(payload, DungeonCompletePayload.STREAM_CODEC.decode(buffer));
            assertEquals(0, buffer.readableBytes());
        } finally { buffer.release(); }
    }
}

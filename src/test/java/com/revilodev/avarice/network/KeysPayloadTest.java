package com.revilodev.avarice.network;

import io.netty.buffer.Unpooled;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.RegistryFriendlyByteBuf;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class KeysPayloadTest {
    @Test void keyCounterRoundTripsIncludingClearingTheHud() {
        for (var value : java.util.List.of(new KeysPayload(true, 7), new KeysPayload(true, 512), new KeysPayload(false, 0))) {
            var buffer = new RegistryFriendlyByteBuf(Unpooled.buffer(), RegistryAccess.EMPTY);
            try {
                KeysPayload.CODEC.encode(buffer, value);
                assertEquals(value, KeysPayload.CODEC.decode(buffer));
                assertEquals(0, buffer.readableBytes());
            } finally { buffer.release(); }
        }
    }
    @Test void invalidKeyCountsAreRejected() {
        assertThrows(IllegalArgumentException.class, () -> new KeysPayload(true, -1));
        assertThrows(IllegalArgumentException.class, () -> new KeysPayload(true, 513));
    }
}

package com.revilodev.avarice.network;

import io.netty.buffer.Unpooled;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.RegistryFriendlyByteBuf;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class BailPayloadTest {
    @Test void promptsAndRepliesPreserveTheirTokenAndDecision() {
        for (boolean accepted : new boolean[]{true, false}) {
            var value = new BailPayload(Long.MIN_VALUE, accepted);
            var buffer = new RegistryFriendlyByteBuf(Unpooled.buffer(), RegistryAccess.EMPTY);
            try {
                BailPayload.CODEC.encode(buffer, value);
                assertEquals(value, BailPayload.CODEC.decode(buffer));
                assertEquals(0, buffer.readableBytes());
            } finally { buffer.release(); }
        }
    }
}

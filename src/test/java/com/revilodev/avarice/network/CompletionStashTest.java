package com.revilodev.avarice.network;

import io.netty.buffer.Unpooled;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.RegistryFriendlyByteBuf;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class CompletionStashTest {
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

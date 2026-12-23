package com.revilodev.avarice.network;

import io.netty.buffer.Unpooled;
import java.util.List;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.RegistryFriendlyByteBuf;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class PartyHudPayloadTest {
    @Test void teammateHealthAndMapColorsRoundTripAndEmptyUpdatesClearTheParty() {
        var members = List.of(new PartyHudPayload.Member("Knight", 83.5F, 120F, 0xFF66CC88),
                new PartyHudPayload.Member("Ranger", 14F, 80F, 0xFF6699EE));
        for (var value : List.of(new PartyHudPayload("Tower party", members), new PartyHudPayload("", List.of()))) {
            var buffer = new RegistryFriendlyByteBuf(Unpooled.buffer(), RegistryAccess.EMPTY);
            try {
                PartyHudPayload.STREAM_CODEC.encode(buffer, value);
                assertEquals(value, PartyHudPayload.STREAM_CODEC.decode(buffer));
                assertEquals(0, buffer.readableBytes());
            } finally { buffer.release(); }
        }
    }
}

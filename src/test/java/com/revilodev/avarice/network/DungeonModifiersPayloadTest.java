package com.revilodev.avarice.network;

import static org.junit.jupiter.api.Assertions.*;
import com.revilodev.avarice.dungeon.DungeonDeck;
import io.netty.buffer.Unpooled;
import java.util.Collections;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.RegistryFriendlyByteBuf;
import org.junit.jupiter.api.Test;

final class DungeonModifiersPayloadTest {
    @Test void roundTripsSpecificCardTargets() {
        var card = new DungeonDeck.Card(DungeonDeck.Rarity.RARE, DungeonDeck.CardType.SKILLS, DungeonDeck.CardType.ENEMY_DAMAGE, "AGILITY");
        var payload = new DungeonModifiersPayload(true, 6, 1, java.util.List.of(), java.util.List.of(card));
        var buffer = new RegistryFriendlyByteBuf(Unpooled.buffer(), RegistryAccess.EMPTY);
        try {
            DungeonModifiersPayload.STREAM_CODEC.encode(buffer, payload);
            assertEquals(payload, DungeonModifiersPayload.STREAM_CODEC.decode(buffer));
        } finally { buffer.release(); }
    }
    @Test void roundTripsEveryCardEffect() {
        var counts = Collections.nCopies(DungeonDeck.CardType.values().length, 2);
        assertTrue(counts.size() > 16);
        var payload = new DungeonModifiersPayload(true, 18, 12, counts);
        var buffer = new RegistryFriendlyByteBuf(Unpooled.buffer(), RegistryAccess.EMPTY);
        try {
            DungeonModifiersPayload.STREAM_CODEC.encode(buffer, payload);
            assertEquals(payload, DungeonModifiersPayload.STREAM_CODEC.decode(buffer));
            assertEquals(0, buffer.readableBytes());
        } finally { buffer.release(); }
    }

    @Test void rejectsOversizedEffectLists() {
        var payload = new DungeonModifiersPayload(true, 6, 0, Collections.nCopies(DungeonModifiersPayload.MAX_MODIFIERS + 1, 0));
        var buffer = new RegistryFriendlyByteBuf(Unpooled.buffer(), RegistryAccess.EMPTY);
        try { assertThrows(io.netty.handler.codec.EncoderException.class, () -> DungeonModifiersPayload.STREAM_CODEC.encode(buffer, payload)); }
        finally { buffer.release(); }
    }
}

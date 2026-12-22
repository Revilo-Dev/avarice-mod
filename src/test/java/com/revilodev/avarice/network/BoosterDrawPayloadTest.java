package com.revilodev.avarice.network;

import com.revilodev.avarice.dungeon.DungeonDeck;
import io.netty.buffer.Unpooled;
import java.util.List;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.RegistryFriendlyByteBuf;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class BoosterDrawPayloadTest {
    @Test void actualCardsAndSpecificTargetsSurviveTheRevealAndDeckTransfer() {
        var skill = new DungeonDeck.Card(DungeonDeck.Rarity.RARE, DungeonDeck.CardType.SKILLS, DungeonDeck.CardType.ENEMY_DAMAGE, "STRENGTH");
        var ability = new DungeonDeck.Card(DungeonDeck.Rarity.LEGENDARY, DungeonDeck.CardType.MASTERY, null, "FIRE");
        var value = new BoosterDrawPayload(128, 4, 9100, true, List.of(skill, ability, skill), List.of(skill, ability));
        var buffer = new RegistryFriendlyByteBuf(Unpooled.buffer(), RegistryAccess.EMPTY);
        try {
            BoosterDrawPayload.CODEC.encode(buffer, value);
            assertEquals(value, BoosterDrawPayload.CODEC.decode(buffer));
            assertEquals(0, buffer.readableBytes());
        } finally { buffer.release(); }
    }
    @Test void rejectedPurchaseKeepsAnEmptyReveal() {
        var value = new BoosterDrawPayload(1, 2, 0, false, List.of(), List.of());
        var buffer = new RegistryFriendlyByteBuf(Unpooled.buffer(), RegistryAccess.EMPTY);
        try {
            BoosterDrawPayload.CODEC.encode(buffer, value);
            assertEquals(value, BoosterDrawPayload.CODEC.decode(buffer));
        } finally { buffer.release(); }
    }
}

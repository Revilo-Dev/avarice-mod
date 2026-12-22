package com.revilodev.avarice.network;

import com.revilodev.avarice.dungeon.DeckMenu;
import com.revilodev.avarice.dungeon.DungeonDeck;
import java.util.List;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

public record BoosterDrawPayload(int menuId, int option, long wallet, boolean success, List<DungeonDeck.Card> hand, List<DungeonDeck.Card> cards) implements CustomPacketPayload {
    public static final Type<BoosterDrawPayload> TYPE = new Type<>(Identifier.parse("avarice:booster_draw"));
    public static final StreamCodec<RegistryFriendlyByteBuf, BoosterDrawPayload> CODEC = StreamCodec.of((buffer, value) -> {
        buffer.writeVarInt(value.menuId()); buffer.writeVarInt(value.option()); buffer.writeVarLong(value.wallet()); buffer.writeBoolean(value.success());
        DeckMenu.writeCards(buffer, value.hand()); DeckMenu.writeCards(buffer, value.cards());
    }, buffer -> new BoosterDrawPayload(buffer.readVarInt(), buffer.readVarInt(), buffer.readVarLong(), buffer.readBoolean(), DeckMenu.readCards(buffer), DeckMenu.readCards(buffer)));
    public BoosterDrawPayload { hand = List.copyOf(hand); cards = List.copyOf(cards); }
    @Override public Type<BoosterDrawPayload> type() { return TYPE; }
}

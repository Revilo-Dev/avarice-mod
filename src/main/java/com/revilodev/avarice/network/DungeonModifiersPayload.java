package com.revilodev.avarice.network;

import com.revilodev.avarice.Avarice;
import java.util.List;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

public record DungeonModifiersPayload(boolean active, int capacity, int deckSize, List<Integer> cardCounts) implements CustomPacketPayload {
    public static final int MAX_MODIFIERS = 64;
    public static final Type<DungeonModifiersPayload> TYPE = new Type<>(Identifier.fromNamespaceAndPath(Avarice.MODID, "dungeon_modifiers"));
    public static final StreamCodec<RegistryFriendlyByteBuf, DungeonModifiersPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.BOOL, DungeonModifiersPayload::active,
            ByteBufCodecs.VAR_INT, DungeonModifiersPayload::capacity,
            ByteBufCodecs.VAR_INT, DungeonModifiersPayload::deckSize,
            ByteBufCodecs.VAR_INT.apply(ByteBufCodecs.list(MAX_MODIFIERS)), DungeonModifiersPayload::cardCounts,
            DungeonModifiersPayload::new);

    public DungeonModifiersPayload {
        capacity = Math.max(0, capacity);
        cardCounts = cardCounts == null ? List.of() : List.copyOf(cardCounts);
    }

    @Override public Type<DungeonModifiersPayload> type() { return TYPE; }
}

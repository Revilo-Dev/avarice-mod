package com.revilodev.avarice.network;

import com.revilodev.avarice.Avarice;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

public record DungeonLoadingPayload(boolean loading, int floor) implements CustomPacketPayload {
    public static final Type<DungeonLoadingPayload> TYPE = new Type<>(Identifier.fromNamespaceAndPath(Avarice.MODID, "dungeon_loading"));
    public static final StreamCodec<RegistryFriendlyByteBuf, DungeonLoadingPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.BOOL, DungeonLoadingPayload::loading,
            ByteBufCodecs.VAR_INT, DungeonLoadingPayload::floor,
            DungeonLoadingPayload::new);

    @Override public Type<DungeonLoadingPayload> type() { return TYPE; }
}

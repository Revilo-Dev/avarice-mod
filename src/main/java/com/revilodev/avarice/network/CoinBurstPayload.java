package com.revilodev.avarice.network;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

public record CoinBurstPayload(double x, double y, double z, int count) implements CustomPacketPayload {
    public static final Type<CoinBurstPayload> TYPE = new Type<>(Identifier.fromNamespaceAndPath("avarice", "coin_burst"));
    public static final StreamCodec<RegistryFriendlyByteBuf, CoinBurstPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.DOUBLE, CoinBurstPayload::x,
            ByteBufCodecs.DOUBLE, CoinBurstPayload::y,
            ByteBufCodecs.DOUBLE, CoinBurstPayload::z,
            ByteBufCodecs.VAR_INT, CoinBurstPayload::count,
            CoinBurstPayload::new);

    @Override public Type<CoinBurstPayload> type() { return TYPE; }
}

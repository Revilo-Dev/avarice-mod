package com.revilodev.avarice.network;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

public record BailPayload(long token, boolean accepted) implements CustomPacketPayload {
    public static final Type<BailPayload> TYPE = new Type<>(Identifier.parse("avarice:bail"));
    public static final StreamCodec<RegistryFriendlyByteBuf, BailPayload> CODEC = StreamCodec.composite(
            ByteBufCodecs.LONG, BailPayload::token, ByteBufCodecs.BOOL, BailPayload::accepted, BailPayload::new);
    @Override public Type<BailPayload> type() { return TYPE; }
}

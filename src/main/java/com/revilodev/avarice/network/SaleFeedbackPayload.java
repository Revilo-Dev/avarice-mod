package com.revilodev.avarice.network;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

public record SaleFeedbackPayload(long amount) implements CustomPacketPayload {
    public static final Type<SaleFeedbackPayload> TYPE = new Type<>(Identifier.fromNamespaceAndPath("avarice", "sale_feedback"));
    public static final StreamCodec<RegistryFriendlyByteBuf, SaleFeedbackPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_LONG, SaleFeedbackPayload::amount, SaleFeedbackPayload::new);

    @Override public Type<SaleFeedbackPayload> type() { return TYPE; }
}

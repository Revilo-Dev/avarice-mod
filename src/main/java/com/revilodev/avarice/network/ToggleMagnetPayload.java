package com.revilodev.avarice.network;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

public record ToggleMagnetPayload() implements CustomPacketPayload {
    public static final ToggleMagnetPayload INSTANCE = new ToggleMagnetPayload();
    public static final Type<ToggleMagnetPayload> TYPE = new Type<>(Identifier.fromNamespaceAndPath("avarice", "toggle_magnet"));
    public static final StreamCodec<RegistryFriendlyByteBuf, ToggleMagnetPayload> CODEC = StreamCodec.unit(INSTANCE);

    @Override
    public Type<ToggleMagnetPayload> type() { return TYPE; }
}

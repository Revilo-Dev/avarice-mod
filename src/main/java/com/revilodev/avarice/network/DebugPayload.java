package com.revilodev.avarice.network;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.*;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

public record DebugPayload(boolean enabled) implements CustomPacketPayload {
    public static final Type<DebugPayload> TYPE = new Type<>(Identifier.parse("avarice:debug"));
    public static final StreamCodec<RegistryFriendlyByteBuf, DebugPayload> CODEC = StreamCodec.composite(ByteBufCodecs.BOOL, DebugPayload::enabled, DebugPayload::new);
    public Type<DebugPayload> type() { return TYPE; }
}

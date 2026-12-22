package com.revilodev.avarice.network;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

public record KeysPayload(boolean active, int count) implements CustomPacketPayload {
    public static final Type<KeysPayload> TYPE = new Type<>(Identifier.parse("avarice:floor_keys"));
    public static final StreamCodec<RegistryFriendlyByteBuf, KeysPayload> CODEC = StreamCodec.composite(
            ByteBufCodecs.BOOL, KeysPayload::active, ByteBufCodecs.VAR_INT, KeysPayload::count, KeysPayload::new);
    public KeysPayload { if (count < 0 || count > 512) throw new IllegalArgumentException("invalid floor key count"); }
    @Override public Type<KeysPayload> type() { return TYPE; }
}

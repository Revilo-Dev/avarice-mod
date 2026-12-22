package com.revilodev.avarice.network;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

public record CompletionStash(int count) implements CustomPacketPayload {
    public static final Type<CompletionStash> TYPE = new Type<>(Identifier.parse("avarice:completion_stash"));
    public static final StreamCodec<RegistryFriendlyByteBuf, CompletionStash> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, CompletionStash::count, CompletionStash::new);
    @Override public Type<CompletionStash> type() { return TYPE; }
}

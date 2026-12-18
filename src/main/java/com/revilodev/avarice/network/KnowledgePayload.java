package com.revilodev.avarice.network;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.*;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

public record KnowledgePayload(String json, boolean open, String summary) implements CustomPacketPayload {
    public static final Type<KnowledgePayload> TYPE = new Type<>(Identifier.parse("avarice:knowledge"));
    public static final StreamCodec<RegistryFriendlyByteBuf, KnowledgePayload> CODEC = StreamCodec.composite(
            ByteBufCodecs.stringUtf8(262144), KnowledgePayload::json, ByteBufCodecs.BOOL, KnowledgePayload::open,
            ByteBufCodecs.stringUtf8(4096), KnowledgePayload::summary, KnowledgePayload::new);
    @Override public Type<KnowledgePayload> type() { return TYPE; }
}

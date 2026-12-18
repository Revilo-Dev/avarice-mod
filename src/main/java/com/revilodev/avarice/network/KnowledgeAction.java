package com.revilodev.avarice.network;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.*;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

public record KnowledgeAction(String action, String id) implements CustomPacketPayload {
    public static final Type<KnowledgeAction> TYPE = new Type<>(Identifier.parse("avarice:knowledge_action"));
    public static final StreamCodec<RegistryFriendlyByteBuf, KnowledgeAction> CODEC = StreamCodec.composite(
            ByteBufCodecs.stringUtf8(32), KnowledgeAction::action, ByteBufCodecs.stringUtf8(256), KnowledgeAction::id, KnowledgeAction::new);
    @Override public Type<KnowledgeAction> type() { return TYPE; }
}

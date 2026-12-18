package com.revilodev.avarice.network;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.*;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

public record SurveyPayload(String json) implements CustomPacketPayload {
    public static final Type<SurveyPayload> TYPE = new Type<>(Identifier.parse("avarice:survey"));
    public static final StreamCodec<RegistryFriendlyByteBuf, SurveyPayload> CODEC = StreamCodec.composite(
            ByteBufCodecs.stringUtf8(262144), SurveyPayload::json, SurveyPayload::new);
    @Override public Type<SurveyPayload> type() { return TYPE; }
}

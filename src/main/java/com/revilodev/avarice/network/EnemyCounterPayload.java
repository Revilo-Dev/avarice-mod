package com.revilodev.avarice.network;

import com.revilodev.avarice.Avarice;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

public record EnemyCounterPayload(boolean visible, int remaining) implements CustomPacketPayload {
    public static final Type<EnemyCounterPayload> TYPE = new Type<>(Identifier.fromNamespaceAndPath(Avarice.MODID, "enemy_counter"));
    public static final StreamCodec<RegistryFriendlyByteBuf, EnemyCounterPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.BOOL, EnemyCounterPayload::visible,
            ByteBufCodecs.VAR_INT, EnemyCounterPayload::remaining,
            EnemyCounterPayload::new);

    @Override public Type<EnemyCounterPayload> type() { return TYPE; }
}

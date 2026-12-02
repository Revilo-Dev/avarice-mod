package com.revilodev.avarice.network;

import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;

public record DaylightPayload(BlockPos source, boolean active, long changedAt) implements CustomPacketPayload {
    public static final int TRANSITION_TICKS = 120;
    public static final DaylightPayload DARK = new DaylightPayload(BlockPos.ZERO, false, -TRANSITION_TICKS);
    public static final Type<DaylightPayload> TYPE = new Type<>(Identifier.fromNamespaceAndPath("avarice", "daylight"));
    public static final StreamCodec<RegistryFriendlyByteBuf, DaylightPayload> CODEC = StreamCodec.composite(
            BlockPos.STREAM_CODEC, DaylightPayload::source,
            ByteBufCodecs.BOOL, DaylightPayload::active,
            ByteBufCodecs.VAR_LONG, DaylightPayload::changedAt,
            DaylightPayload::new);

    public float phase(long gameTime, float partialTick) {
        float progress = Mth.clamp(((gameTime - changedAt) + partialTick) / TRANSITION_TICKS, 0, 1);
        return active ? progress : 1 - progress;
    }

    @Override public Type<DaylightPayload> type() { return TYPE; }
}

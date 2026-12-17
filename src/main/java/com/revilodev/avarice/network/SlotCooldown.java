package com.revilodev.avarice.network;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

public record SlotCooldown(int role, int ticks) implements CustomPacketPayload {
    public static final Type<SlotCooldown> TYPE = new Type<>(Identifier.parse("avarice:slot_cooldown"));
    public static final StreamCodec<RegistryFriendlyByteBuf, SlotCooldown> CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, SlotCooldown::role, ByteBufCodecs.VAR_INT, SlotCooldown::ticks, SlotCooldown::new);
    @Override public Type<SlotCooldown> type() { return TYPE; }
}

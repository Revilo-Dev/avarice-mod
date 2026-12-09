package com.revilodev.avarice.network;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

public record SellAllPayload(int menuId, int slotIndex) implements CustomPacketPayload {
    public static final Type<SellAllPayload> TYPE = new Type<>(Identifier.fromNamespaceAndPath("avarice", "sell_all"));
    public static final StreamCodec<RegistryFriendlyByteBuf, SellAllPayload> CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, SellAllPayload::menuId,
            ByteBufCodecs.VAR_INT, SellAllPayload::slotIndex,
            SellAllPayload::new);

    @Override
    public Type<SellAllPayload> type() { return TYPE; }
}

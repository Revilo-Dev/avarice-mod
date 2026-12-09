package com.revilodev.avarice.network;

import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

public record StashDeposit(int menuId) implements CustomPacketPayload {
    public static final Type<StashDeposit> TYPE = new Type<>(Identifier.fromNamespaceAndPath("avarice", "stash_deposit"));
    public static final StreamCodec<net.minecraft.network.RegistryFriendlyByteBuf, StashDeposit> CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, StashDeposit::menuId, StashDeposit::new);

    @Override
    public Type<StashDeposit> type() {
        return TYPE;
    }
}

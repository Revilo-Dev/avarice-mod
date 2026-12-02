package com.revilodev.avarice.network;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

public record StashSearch(int menuId, String query) implements CustomPacketPayload {
    public static final Type<StashSearch> TYPE = new Type<>(Identifier.fromNamespaceAndPath("avarice", "stash_search"));
    public static final StreamCodec<RegistryFriendlyByteBuf, StashSearch> CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, StashSearch::menuId, ByteBufCodecs.stringUtf8(80), StashSearch::query, StashSearch::new);

    @Override public Type<StashSearch> type() { return TYPE; }
}

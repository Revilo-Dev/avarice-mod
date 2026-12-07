package com.revilodev.avarice.network;

import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

public record RoomSelectionPayload(BlockPos first, BlockPos second, boolean clear) implements CustomPacketPayload {
    public static final Type<RoomSelectionPayload> TYPE = new Type<>(Identifier.fromNamespaceAndPath("avarice", "room_selection"));
    public static final StreamCodec<RegistryFriendlyByteBuf, RoomSelectionPayload> CODEC = StreamCodec.composite(
            BlockPos.STREAM_CODEC, RoomSelectionPayload::first,
            BlockPos.STREAM_CODEC, RoomSelectionPayload::second,
            ByteBufCodecs.BOOL, RoomSelectionPayload::clear,
            RoomSelectionPayload::new);

    @Override public Type<RoomSelectionPayload> type() { return TYPE; }
}

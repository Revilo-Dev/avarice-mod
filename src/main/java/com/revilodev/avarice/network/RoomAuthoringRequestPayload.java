package com.revilodev.avarice.network;

import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

public record RoomAuthoringRequestPayload(BlockPos pos, int mode, String form, String action,
                                          Optional<BlockPos> first, Optional<BlockPos> second) implements CustomPacketPayload {
    public static final Type<RoomAuthoringRequestPayload> TYPE = new Type<>(Identifier.fromNamespaceAndPath("avarice", "room_authoring_request"));
    public static final StreamCodec<RegistryFriendlyByteBuf, RoomAuthoringRequestPayload> CODEC = StreamCodec.composite(
            BlockPos.STREAM_CODEC, RoomAuthoringRequestPayload::pos,
            ByteBufCodecs.VAR_INT, RoomAuthoringRequestPayload::mode,
            ByteBufCodecs.stringUtf8(2048), RoomAuthoringRequestPayload::form,
            ByteBufCodecs.stringUtf8(20), RoomAuthoringRequestPayload::action,
            ByteBufCodecs.optional(BlockPos.STREAM_CODEC), RoomAuthoringRequestPayload::first,
            ByteBufCodecs.optional(BlockPos.STREAM_CODEC), RoomAuthoringRequestPayload::second,
            RoomAuthoringRequestPayload::new);

    @Override public Type<RoomAuthoringRequestPayload> type() { return TYPE; }
}

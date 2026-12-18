package com.revilodev.avarice.network;

import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

public record RoomAuthoringPayload(BlockPos pos, int mode, String form, Optional<BlockPos> first,
                                   Optional<BlockPos> second, boolean editing, List<String> connections, String minis) implements CustomPacketPayload {
    public static final Type<RoomAuthoringPayload> TYPE = new Type<>(Identifier.fromNamespaceAndPath("avarice", "room_authoring"));
    public static final StreamCodec<RegistryFriendlyByteBuf, RoomAuthoringPayload> CODEC = StreamCodec.composite(
            BlockPos.STREAM_CODEC, RoomAuthoringPayload::pos,
            ByteBufCodecs.VAR_INT, RoomAuthoringPayload::mode,
            ByteBufCodecs.stringUtf8(2048), RoomAuthoringPayload::form,
            ByteBufCodecs.optional(BlockPos.STREAM_CODEC), RoomAuthoringPayload::first,
            ByteBufCodecs.optional(BlockPos.STREAM_CODEC), RoomAuthoringPayload::second,
            ByteBufCodecs.BOOL, RoomAuthoringPayload::editing,
            ByteBufCodecs.stringUtf8(64).apply(ByteBufCodecs.list(128)), RoomAuthoringPayload::connections,
            ByteBufCodecs.stringUtf8(262144), RoomAuthoringPayload::minis,
            RoomAuthoringPayload::new);

    @Override public Type<RoomAuthoringPayload> type() { return TYPE; }
}

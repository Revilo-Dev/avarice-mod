package com.revilodev.avarice.network;

import com.revilodev.avarice.Avarice;
import java.util.List;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

public record PartyHudPayload(String partyName, List<Member> members) implements CustomPacketPayload {
    public static final Type<PartyHudPayload> TYPE = new Type<>(Identifier.fromNamespaceAndPath(Avarice.MODID, "party_hud"));
    public static final StreamCodec<RegistryFriendlyByteBuf, PartyHudPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.stringUtf8(128), PartyHudPayload::partyName,
            Member.STREAM_CODEC.apply(ByteBufCodecs.list(64)), PartyHudPayload::members,
            PartyHudPayload::new);

    public record Member(String name, float health, float maxHealth, int color) {
        public static final StreamCodec<RegistryFriendlyByteBuf, Member> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.stringUtf8(128), Member::name,
                ByteBufCodecs.FLOAT, Member::health,
                ByteBufCodecs.FLOAT, Member::maxHealth,
                ByteBufCodecs.INT, Member::color,
                Member::new);
    }

    public PartyHudPayload {
        partyName = partyName == null ? "" : partyName;
        members = List.copyOf(members);
    }

    @Override public Type<PartyHudPayload> type() { return TYPE; }
}

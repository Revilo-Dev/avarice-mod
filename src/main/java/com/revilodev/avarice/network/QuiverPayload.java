package com.revilodev.avarice.network;

import com.revilodev.avarice.combat.Quiver;
import com.revilodev.avarice.combat.RangedBalance;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.*;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

import java.util.List;

public record QuiverPayload(List<Quiver.Arrow> arrows, RangedBalance.Values balance)
        implements CustomPacketPayload {
    public static final Type<QuiverPayload> TYPE = new Type<>(Identifier.parse("avarice:quiver"));
    public static final StreamCodec<RegistryFriendlyByteBuf, QuiverPayload> CODEC =
            StreamCodec.composite(
                    ByteBufCodecs.fromCodecWithRegistries(Quiver.Arrow.CODEC.listOf()),
                    QuiverPayload::arrows,
                    ByteBufCodecs.fromCodecWithRegistries(RangedBalance.Values.CODEC),
                    QuiverPayload::balance,
                    QuiverPayload::new);

    public QuiverPayload {
        arrows = List.copyOf(arrows);
    }

    @Override
    public Type<QuiverPayload> type() {
        return TYPE;
    }
}

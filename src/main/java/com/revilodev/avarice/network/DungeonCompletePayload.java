package com.revilodev.avarice.network;

import com.revilodev.avarice.Avarice;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import java.util.ArrayList;
import java.util.List;

public record DungeonCompletePayload(boolean survived, int floor, int bestFloor, long timeSpentTicks,
                                     long coinsEarned, int mobsKilled, List<ItemStack> loot, long lootValue) implements CustomPacketPayload {
    public static final Type<DungeonCompletePayload> TYPE = new Type<>(Identifier.fromNamespaceAndPath(Avarice.MODID, "dungeon_complete"));
    public static final StreamCodec<RegistryFriendlyByteBuf, DungeonCompletePayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.BOOL, DungeonCompletePayload::survived,
            ByteBufCodecs.VAR_INT, DungeonCompletePayload::floor,
            ByteBufCodecs.VAR_INT, DungeonCompletePayload::bestFloor,
            ByteBufCodecs.VAR_LONG, DungeonCompletePayload::timeSpentTicks,
            ByteBufCodecs.VAR_LONG, DungeonCompletePayload::coinsEarned,
            ByteBufCodecs.VAR_INT, DungeonCompletePayload::mobsKilled,
            ByteBufCodecs.collection(ArrayList::new, ItemStack.STREAM_CODEC, 128), DungeonCompletePayload::loot,
            ByteBufCodecs.VAR_LONG, DungeonCompletePayload::lootValue,
            DungeonCompletePayload::new);

    public DungeonCompletePayload {
        loot = loot.stream().map(ItemStack::copy).toList();
    }

    @Override public Type<DungeonCompletePayload> type() { return TYPE; }
}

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
                                     long coinsEarned, int mobsKilled, List<ItemStack> loot, long lootValue, List<Long> stats) implements CustomPacketPayload {
    public static final Type<DungeonCompletePayload> TYPE = new Type<>(Identifier.fromNamespaceAndPath(Avarice.MODID, "dungeon_complete"));
    private static final StreamCodec<RegistryFriendlyByteBuf, DungeonCompletePayload> BASE_CODEC = StreamCodec.composite(
            ByteBufCodecs.BOOL, DungeonCompletePayload::survived,
            ByteBufCodecs.VAR_INT, DungeonCompletePayload::floor,
            ByteBufCodecs.VAR_INT, DungeonCompletePayload::bestFloor,
            ByteBufCodecs.VAR_LONG, DungeonCompletePayload::timeSpentTicks,
            ByteBufCodecs.VAR_LONG, DungeonCompletePayload::coinsEarned,
            ByteBufCodecs.VAR_INT, DungeonCompletePayload::mobsKilled,
            ByteBufCodecs.collection(ArrayList::new, ItemStack.STREAM_CODEC, 128), DungeonCompletePayload::loot,
            ByteBufCodecs.VAR_LONG, DungeonCompletePayload::lootValue,
            (survived, floor, best, time, coins, kills, loot, value) -> new DungeonCompletePayload(survived, floor, best, time, coins, kills, loot, value, List.of()));
    public static final StreamCodec<RegistryFriendlyByteBuf, DungeonCompletePayload> STREAM_CODEC = StreamCodec.composite(
            BASE_CODEC, payload -> payload,
            ByteBufCodecs.VAR_LONG.apply(ByteBufCodecs.list(5)), DungeonCompletePayload::stats,
            (base, stats) -> new DungeonCompletePayload(base.survived(), base.floor(), base.bestFloor(), base.timeSpentTicks(), base.coinsEarned(), base.mobsKilled(), base.loot(), base.lootValue(), stats));

    public DungeonCompletePayload {
        loot = loot.stream().map(ItemStack::copy).toList();
        stats = List.copyOf(stats);
    }
    public long stat(int index) { return index < stats.size() ? stats.get(index) : 0; }

    @Override public Type<DungeonCompletePayload> type() { return TYPE; }
}

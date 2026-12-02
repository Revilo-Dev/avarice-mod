package com.revilodev.avarice.knowledge;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

public final class KnowledgeData extends SavedData {
    private static final Codec<Map<UUID, Progress>> CODEC = Codec.unboundedMap(UUIDUtil.STRING_CODEC, Progress.CODEC);
    private static final SavedDataType<KnowledgeData> TYPE = new SavedDataType<>(
            Identifier.fromNamespaceAndPath("avarice", "knowledge"), () -> new KnowledgeData(Map.of()),
            CODEC.xmap(KnowledgeData::new, data -> data.players));
    private final Map<UUID, Progress> players;

    private KnowledgeData(Map<UUID, Progress> players) { this.players = new HashMap<>(players); }

    public static KnowledgeData get(ServerPlayer player) {
        return player.level().getServer().getDataStorage().computeIfAbsent(TYPE);
    }

    public Progress progress(ServerPlayer player) {
        return players.getOrDefault(player.getUUID(), new Progress(0, Set.of()));
    }

    public boolean redeem(ServerPlayer player, String id, Knowledge.Entry entry) {
        Progress current = progress(player);
        if (Knowledge.POINT.equals(id) || entry != null && entry.category() == Knowledge.Category.LORE && current.unlocked().contains(id)) {
            if (current.points() == Integer.MAX_VALUE) return false;
            put(player, new Progress(current.points() + 1, current.unlocked()));
            return true;
        }
        if (entry == null || entry.cost() != 0 || !canUnlock(current, entry)) return false;
        unlock(player, current, entry);
        return true;
    }

    public boolean research(ServerPlayer player, Knowledge.Entry entry) {
        Progress current = progress(player);
        if (!entry.researchable() || current.points() < entry.cost() || !canUnlock(current, entry)) return false;
        unlock(player, current, entry);
        return true;
    }

    private static boolean canUnlock(Progress progress, Knowledge.Entry entry) {
        return !progress.unlocked().contains(entry.id()) && progress.unlocked().containsAll(entry.requires());
    }

    private void unlock(ServerPlayer player, Progress progress, Knowledge.Entry entry) {
        var unlocked = new HashSet<>(progress.unlocked());
        unlocked.add(entry.id());
        put(player, new Progress(progress.points() - entry.cost(), unlocked));
        Identifier reward = Identifier.tryParse(entry.reward());
        if (reward == null) return;
        BuiltInRegistries.ITEM.getOptional(reward).filter(item -> item != Items.AIR)
                .ifPresent(item -> player.getInventory().placeItemBackInInventory(new ItemStack(item), net.minecraft.util.Prediction.SERVER_ONLY));
    }

    private void put(ServerPlayer player, Progress progress) {
        players.put(player.getUUID(), progress);
        setDirty();
    }

    public record Progress(int points, Set<String> unlocked) {
        private static final Codec<Progress> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.intRange(0, Integer.MAX_VALUE).fieldOf("points").forGetter(Progress::points),
                Codec.STRING.listOf().xmap(Set::copyOf, List::copyOf).fieldOf("unlocked").forGetter(Progress::unlocked)
        ).apply(instance, Progress::new));

        public Progress { unlocked = Set.copyOf(unlocked); }
    }
}

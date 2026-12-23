package com.revilodev.avarice.knowledge;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.*;
import net.minecraft.core.UUIDUtil;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.saveddata.*;

public final class KnowledgeData extends SavedData {
    public static final Codec<Map<UUID, Progress>> CODEC = Codec.unboundedMap(UUIDUtil.STRING_CODEC, Progress.CODEC);
    private static final SavedDataType<KnowledgeData> TYPE = new SavedDataType<>(
            Identifier.parse("avarice:knowledge"), () -> new KnowledgeData(Map.of()),
            CODEC.xmap(KnowledgeData::new, data -> data.players));
    private final Map<UUID, Progress> players;

    private KnowledgeData(Map<UUID, Progress> players) { this.players = new HashMap<>(players); }
    public static KnowledgeData get(ServerPlayer player) { return player.level().getServer().getDataStorage().computeIfAbsent(TYPE); }
    public Progress progress(ServerPlayer player) { return players.getOrDefault(player.getUUID(), new Progress(0, Set.of())); }
    public static boolean knows(ServerPlayer player, String id) { return get(player).progress(player).unlocked().contains(id); }

    public boolean redeem(ServerPlayer player, String id, Knowledge.Entry entry) {
        if (!player.level().dimension().equals(com.revilodev.avarice.world.AvariceDimensions.ABYSS)) return false;
        var definitions = Knowledge.get(player.level().getServer());
        var result = redeem(progress(player), id, definitions);
        if (result == null) return false;
        var previous = progress(player);
        put(player, result);
        for (String unlocked : result.unlocked()) if (!previous.unlocked().contains(unlocked)) reward(player, definitions.find(unlocked));
        return true;
    }

    public static Progress redeem(Progress current, String id, Knowledge definitions) {
        var entry = definitions.find(id);
        if (Knowledge.POINT.equals(id) || entry != null && entry.category() != Knowledge.Category.PROGRESSION
                && !entry.researchable() && current.unlocked().contains(id)) {
            return current.points() == Integer.MAX_VALUE ? null : new Progress(current.points() + 1, current.unlocked());
        }
        if (entry == null || entry.researchable() || !canUnlock(current, entry)) return null;
        var unlocked = new HashSet<>(current.unlocked());
        if (entry.category() == Knowledge.Category.PROGRESSION) {
            var node = definitions.find(entry.teaches());
            if (node == null || !canUnlock(current, node)) return null;
            unlocked.add(node.id());
        }
        unlocked.add(entry.id());
        return new Progress(current.points(), unlocked);
    }

    public boolean research(ServerPlayer player, Knowledge.Entry entry) {
        if (entry == null || !entry.equals(Knowledge.get(player.level().getServer()).find(entry.id()))) return false;
        var result = research(progress(player), entry);
        if (result == null) return false;
        put(player, result);
        reward(player, entry);
        return true;
    }

    private static void reward(ServerPlayer player, Knowledge.Entry entry) {
        if (entry == null) return;
        var id = Identifier.tryParse(entry.reward());
        if (id != null) net.minecraft.core.registries.BuiltInRegistries.ITEM.getOptional(id)
                .filter(item -> item != net.minecraft.world.item.Items.AIR).ifPresent(item -> player.getInventory()
                        .placeItemBackInInventory(new net.minecraft.world.item.ItemStack(item), net.minecraft.util.Prediction.SERVER_ONLY));
        if (entry.id().equals(Knowledge.COMPASS)) player.awardRecipesByKey(List.of(net.minecraft.resources.ResourceKey.create(
                net.minecraft.core.registries.Registries.RECIPE, Identifier.parse("avarice:hunters_compass"))));
    }

    public static Progress research(Progress current, Knowledge.Entry entry) {
        if (entry == null || !entry.researchable() || current.points() < entry.cost() || !canUnlock(current, entry)) return null;
        var unlocked = new HashSet<>(current.unlocked());
        unlocked.add(entry.id());
        return new Progress(current.points() - entry.cost(), unlocked);
    }

    public static boolean canUnlock(Progress progress, Knowledge.Entry entry) {
        return !progress.unlocked().contains(entry.id()) && progress.unlocked().containsAll(entry.requires());
    }

    public void debug(ServerPlayer player, Progress progress) { put(player, progress); if (player.connection != null) Archive.sync(player, false, "Knowledge updated"); }

    private void put(ServerPlayer player, Progress progress) {
        players.put(player.getUUID(), progress);
        setDirty();
    }

    public record Progress(int points, Set<String> unlocked) {
        public static final Codec<Progress> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.intRange(0, Integer.MAX_VALUE).fieldOf("points").forGetter(Progress::points),
                Codec.STRING.listOf().xmap(Set::copyOf, List::copyOf).fieldOf("unlocked").forGetter(Progress::unlocked)
        ).apply(i, Progress::new));
        public Progress { if (points < 0) throw new IllegalArgumentException("negative knowledge points"); unlocked = Set.copyOf(unlocked); }
    }
}

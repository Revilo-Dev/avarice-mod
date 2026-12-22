package com.revilodev.avarice.knowledge;

import com.google.gson.JsonParser;
import com.mojang.serialization.Codec;
import com.mojang.serialization.JsonOps;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.revilodev.avarice.Avarice;
import java.util.*;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.packs.resources.*;
import net.minecraft.util.profiling.ProfilerFiller;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.AddServerReloadListenersEvent;

@EventBusSubscriber(modid = "avarice")
public final class Knowledge extends SimplePreparableReloadListener<Knowledge> {
    public static final String POINT = "avarice:point";
    public static final String POUCHES = "avarice:pouches";
    public static final String DAYLIGHT = "avarice:daylight";
    public static final String COMPASS = "avarice:hunters_compass";
    public static final String FULL_MAP = "avarice:full_map";
    public static final String MAP = "avarice:dungeon_map";
    public static final String TRASH = "avarice:salvage";
    public static final String SACRIFICES = "avarice:sacrifices";
    private static final Identifier FILE = Identifier.parse("avarice:knowledge/archive.json");
    private static volatile Knowledge active;
    private final Map<String, Entry> entries;

    public Knowledge(List<Entry> definitions) {
        if (definitions.size() > 256) throw new IllegalArgumentException("archive.json supports at most 256 definitions");
        var candidate = new LinkedHashMap<String, Entry>();
        for (var entry : definitions) {
            if (entry.id().equals(POINT) || Identifier.tryParse(entry.id()) == null || entry.title().isBlank()
                    || candidate.putIfAbsent(entry.id(), entry) != null)
                throw new IllegalArgumentException("archive.json entries invalid or duplicate id " + entry.id());
            if (!entry.branch().isEmpty() && !List.of("storage", "world", "exploration", "greed", "blueprints").contains(entry.branch()))
                throw new IllegalArgumentException(entry.id() + ".branch is unknown");
            if (entry.cost() < 0 || entry.dungeonFloor() < 0) throw new IllegalArgumentException(entry.id() + " has negative values");
            if (entry.id().length() > 256 || entry.title().length() > 128 || entry.text().length() > 2048
                    || Identifier.tryParse(entry.icon()) == null || !entry.reward().isEmpty() && Identifier.tryParse(entry.reward()) == null)
                throw new IllegalArgumentException(entry.id() + " has invalid text or item identifiers");
        }
        var itemOwners = new HashMap<String, String>();
        for (var entry : candidate.values()) {
            if (!candidate.keySet().containsAll(entry.requires())) throw new IllegalArgumentException(entry.id() + ".requires has unknown ids");
            if (!entry.teaches().isEmpty() && (entry.category() != Category.PROGRESSION || !candidate.containsKey(entry.teaches())
                    || !candidate.get(entry.teaches()).researchable())) throw new IllegalArgumentException(entry.id() + ".teaches must reference a research node");
            visit(entry.id(), candidate, new HashSet<>(), new HashSet<>());
            for (String item : entry.unlockItems()) {
                if (Identifier.tryParse(item) == null) throw new IllegalArgumentException(entry.id() + ".unlock_items invalid id " + item);
                String previous = itemOwners.putIfAbsent(item, entry.id());
                if (previous != null) throw new IllegalArgumentException(entry.id() + ".unlock_items repeats " + item + " owned by " + previous);
            }
        }
        this.entries = Collections.unmodifiableMap(candidate);
        if (Entry.CODEC.listOf().encodeStart(JsonOps.INSTANCE, definitions).getOrThrow().toString().length() > 200000)
            throw new IllegalArgumentException("archive.json definitions exceed the knowledge network limit");
    }

    private static void visit(String id, Map<String, Entry> entries, Set<String> path, Set<String> done) {
        if (done.contains(id)) return;
        if (!path.add(id)) throw new IllegalArgumentException("knowledge prerequisite cycle at " + id);
        for (String parent : entries.get(id).requires()) visit(parent, entries, path, done);
        path.remove(id);
        done.add(id);
    }

    public static Knowledge get(MinecraftServer server) {
        if (active == null) throw new IllegalStateException("knowledge definitions have not loaded");
        return active;
    }

    @SubscribeEvent
    public static void register(AddServerReloadListenersEvent event) {
        event.addListener(Identifier.parse("avarice:knowledge"), new Knowledge(List.of()));
    }

    @Override protected Knowledge prepare(ResourceManager resources, ProfilerFiller profiler) {
        try (var reader = resources.getResourceOrThrow(FILE).openAsReader()) {
            var text = new java.io.StringWriter();
            reader.transferTo(text);
            return candidate(text.toString(), active);
        } catch (Exception error) {
            Avarice.LOGGER.error("Rejected knowledge/archive.json keeping last valid definitions", error);
            if (active == null) throw new IllegalStateException("initial knowledge definitions are invalid", error);
            return active;
        }
    }

    static Knowledge candidate(String text, Knowledge previous) {
        try {
            var document = JsonParser.parseString(text).getAsJsonObject();
            return new Knowledge(Entry.CODEC.listOf().parse(JsonOps.INSTANCE, document.get("entries")).getOrThrow());
        } catch (Exception error) {
            if (previous == null) throw new IllegalArgumentException("knowledge/archive.json: " + error.getMessage(), error);
            Avarice.LOGGER.error("Rejected knowledge/archive.json keeping last valid definitions: {}", error.getMessage());
            return previous;
        }
    }

    @SubscribeEvent public static void stopped(net.neoforged.neoforge.event.server.ServerStoppedEvent event) { active = null; }
    @SubscribeEvent public static void sync(net.neoforged.neoforge.event.OnDatapackSyncEvent event) {
        if (event.getPlayer() != null) Archive.sync(event.getPlayer(), false, "");
        else for (var player : event.getPlayerList().getPlayers()) Archive.sync(player, false, "");
    }

    @Override protected void apply(Knowledge candidate, ResourceManager resources, ProfilerFiller profiler) { active = candidate; }
    public List<Entry> entries() { return List.copyOf(entries.values()); }
    public Entry find(String id) { return entries.get(id); }

    public enum Category {
        LORE, WEAPONS, ITEMS, SECRETS, PROGRESSION, ENEMY_AND_ITEM_INFO, BLUEPRINTS;
        public String label() { return name().toLowerCase(Locale.ROOT).replace('_', ' '); }
        public static final Codec<Category> CODEC = Codec.STRING.comapFlatMap(value -> {
            for (var category : values()) if (category.name().equalsIgnoreCase(value)) return com.mojang.serialization.DataResult.success(category);
            return com.mojang.serialization.DataResult.error(() -> "unknown knowledge category " + value);
        }, category -> category.name().toLowerCase(Locale.ROOT));
    }

    public record Entry(String id, Category category, String title, String text, int cost, List<String> requires,
                        String reward, int dungeonFloor, String branch, String teaches, String icon, List<String> unlockItems) {
        public static final Codec<Entry> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.STRING.fieldOf("id").forGetter(Entry::id), Category.CODEC.fieldOf("category").forGetter(Entry::category),
                Codec.STRING.fieldOf("title").forGetter(Entry::title), Codec.STRING.fieldOf("text").forGetter(Entry::text),
                Codec.intRange(0, Integer.MAX_VALUE).optionalFieldOf("cost", 0).forGetter(Entry::cost),
                Codec.STRING.listOf().optionalFieldOf("requires", List.of()).forGetter(Entry::requires),
                Codec.STRING.optionalFieldOf("reward", "").forGetter(Entry::reward),
                Codec.intRange(0, Integer.MAX_VALUE).optionalFieldOf("dungeon_floor", 0).forGetter(Entry::dungeonFloor),
                Codec.STRING.optionalFieldOf("branch", "").forGetter(Entry::branch),
                Codec.STRING.optionalFieldOf("teaches", "").forGetter(Entry::teaches),
                Codec.STRING.optionalFieldOf("icon", "minecraft:book").forGetter(Entry::icon),
                Codec.STRING.listOf().optionalFieldOf("unlock_items", List.of()).forGetter(Entry::unlockItems)
        ).apply(i, Entry::new));
        public Entry { requires = List.copyOf(requires); unlockItems = List.copyOf(unlockItems); }
        public boolean researchable() { return !branch.isEmpty() && cost > 0 && category != Category.LORE && category != Category.PROGRESSION && category != Category.BLUEPRINTS; }
        public Entry visible(boolean known) { return new Entry(id, category, known || researchable() ? title : "Unknown fragment", known || researchable() ? text : "", cost, requires, reward, dungeonFloor, branch, teaches, icon, unlockItems); }
    }
}

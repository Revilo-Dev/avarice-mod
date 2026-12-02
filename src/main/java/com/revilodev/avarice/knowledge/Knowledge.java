package com.revilodev.avarice.knowledge;

import com.google.gson.JsonParser;
import com.mojang.serialization.Codec;
import com.mojang.serialization.JsonOps;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.revilodev.avarice.Avarice;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.packs.resources.ResourceManager;

public final class Knowledge {
    public static final String POINT = "avarice:point";
    private static final Identifier FILE = Identifier.fromNamespaceAndPath("avarice", "knowledge/archive.json");
    private static final Map<ResourceManager, Knowledge> CACHE = new WeakHashMap<>();
    private final Map<String, Entry> entries = new LinkedHashMap<>();

    private Knowledge(List<Entry> definitions) {
        for (Entry definition : definitions) {
            if (definition.id().equals(POINT) || Identifier.tryParse(definition.id()) == null
                    || entries.putIfAbsent(definition.id(), definition) != null) {
                throw new IllegalArgumentException("invalid or duplicate knowledge id " + definition.id());
            }
        }
        for (Entry definition : entries.values()) {
            if (!entries.keySet().containsAll(definition.requires())) {
                throw new IllegalArgumentException("unknown prerequisite for " + definition.id());
            }
        }
    }

    public static synchronized Knowledge get(MinecraftServer server) {
        return CACHE.computeIfAbsent(server.getResourceManager(), Knowledge::load);
    }

    private static Knowledge load(ResourceManager resources) {
        try (var reader = resources.getResourceOrThrow(FILE).openAsReader()) {
            var document = JsonParser.parseReader(reader).getAsJsonObject();
            return new Knowledge(Entry.CODEC.listOf().parse(JsonOps.INSTANCE, document.get("entries")).getOrThrow());
        } catch (Exception error) {
            Avarice.LOGGER.error("Could not load knowledge definitions {}", FILE, error);
            return new Knowledge(List.of());
        }
    }

    public List<Entry> entries() { return List.copyOf(entries.values()); }
    public Entry find(String id) { return entries.get(id); }

    public enum Category {
        LORE, WEAPONS, ITEMS, SECRETS, PROGRESSION, ENEMY_AND_ITEM_INFO;

        public String label() { return name().toLowerCase(Locale.ROOT).replace('_', ' '); }

        private static final Codec<Category> CODEC = Codec.STRING.comapFlatMap(value -> {
            for (Category category : values()) {
                if (category.name().toLowerCase(Locale.ROOT).equals(value)) return com.mojang.serialization.DataResult.success(category);
            }
            return com.mojang.serialization.DataResult.error(() -> "unknown knowledge category " + value);
        }, category -> category.name().toLowerCase(Locale.ROOT));
    }

    public record Entry(String id, Category category, String title, String text, int cost,
                        List<String> requires, String reward, int dungeonFloor) {
        private static final Codec<Entry> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.STRING.fieldOf("id").forGetter(Entry::id),
                Category.CODEC.fieldOf("category").forGetter(Entry::category),
                Codec.STRING.fieldOf("title").forGetter(Entry::title),
                Codec.STRING.fieldOf("text").forGetter(Entry::text),
                Codec.intRange(0, Integer.MAX_VALUE).optionalFieldOf("cost", 0).forGetter(Entry::cost),
                Codec.STRING.listOf().optionalFieldOf("requires", List.of()).forGetter(Entry::requires),
                Codec.STRING.optionalFieldOf("reward", "").forGetter(Entry::reward),
                Codec.intRange(0, Integer.MAX_VALUE).optionalFieldOf("dungeon_floor", 0).forGetter(Entry::dungeonFloor)
        ).apply(instance, Entry::new));

        public boolean researchable() { return cost > 0 && category != Category.LORE && category != Category.PROGRESSION; }
    }
}

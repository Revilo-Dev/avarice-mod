package com.revilodev.avarice.runic;

import com.google.gson.*;
import com.mojang.serialization.Codec;
import com.mojang.serialization.JsonOps;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.revilodev.avarice.Avarice;
import com.revilodev.avarice.dungeon.LoadoutModels.*;

import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.packs.resources.*;
import net.minecraft.util.RandomSource;
import net.minecraft.util.StrictJsonParser;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.item.*;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.AddServerReloadListenersEvent;
import net.revilodev.runic.event.EnchantBlacklist;
import net.revilodev.runic.item.custom.RuneItem;
import net.revilodev.runic.stat.RuneStatType;

import java.util.*;

@EventBusSubscriber(modid = Avarice.MODID)
public final class GearData extends SimplePreparableReloadListener<GearData.Snapshot> {
    public record Range(int min, int max) {
        public static final Codec<Range> CODEC =
                RecordCodecBuilder.create(
                        i ->
                                i.group(
                                                Codec.INT.fieldOf("min").forGetter(Range::min),
                                                Codec.INT.fieldOf("max").forGetter(Range::max))
                                        .apply(i, Range::new));

        public Range {
            if (min < 0 || max < min || max > 256)
                throw new IllegalArgumentException("invalid inclusive range " + min + ".." + max);
        }

        public int roll(RandomSource random) {
            return min + random.nextInt(max - min + 1);
        }
    }

    public record Capacity(
            Range fallback, Map<String, Range> materials, Map<String, Range> overrides) {
        public static final Codec<Capacity> CODEC =
                RecordCodecBuilder.create(
                        i ->
                                i.group(
                                                Codec.INT
                                                        .validate(
                                                                v ->
                                                                        v == 1
                                                                                ? com.mojang
                                                                                        .serialization
                                                                                        .DataResult
                                                                                        .success(v)
                                                                                : com.mojang
                                                                                        .serialization
                                                                                        .DataResult
                                                                                        .error(
                                                                                                () ->
                                                                                                        "version"
                                                                                                            + " must"
                                                                                                            + " be 1"))
                                                        .fieldOf("version")
                                                        .forGetter(c -> 1),
                                                Range.CODEC
                                                        .fieldOf("default")
                                                        .forGetter(Capacity::fallback),
                                                Codec.unboundedMap(Codec.STRING, Range.CODEC)
                                                        .fieldOf("materials")
                                                        .forGetter(Capacity::materials),
                                                Codec.unboundedMap(Codec.STRING, Range.CODEC)
                                                        .fieldOf("item_overrides")
                                                        .forGetter(Capacity::overrides))
                                        .apply(
                                                i,
                                                (version, fallback, materials, overrides) ->
                                                        new Capacity(
                                                                fallback, materials, overrides)));

        public Capacity {
            materials = Map.copyOf(materials);
            overrides = Map.copyOf(overrides);
        }

        public Range range(ItemStack stack) {
            String id = BuiltInRegistries.ITEM.getKey(stack.getItem()).toString();
            if (overrides.containsKey(id)) return overrides.get(id);
            Range matched = null;
            for (var entry : materials.entrySet()) {
                var tag =
                        net.minecraft.tags.TagKey.create(
                                Registries.ITEM,
                                Identifier.parse("avarice:runic_materials/" + entry.getKey()));
                if (stack.is(tag)) {
                    if (matched != null)
                        throw new IllegalArgumentException(
                                "ambiguous runic material tags for " + id);
                    matched = entry.getValue();
                }
            }
            return matched == null ? fallback : matched;
        }
    }

    public record Stat(String id, float value, String domain, boolean optional) {}

    public record Effect(String id, int level, String kind, boolean optional) {}

    public record Preset(
            LoadoutDefinition definition,
            Map<String, Item> armor,
            List<Stat> armorStats,
            List<Stat> primaryStats,
            List<Stat> secondaryStats,
            List<Effect> armorEffects,
            List<Effect> primaryEffects,
            List<Effect> secondaryEffects, int utilityCount, List<Stat> utilityStats) {
        public Preset {
            armor = Map.copyOf(armor);
        }
    }

    public record Entry(
            String type,
            String id,
            int weight,
            Range count,
            Range preapplied,
            String pool,
            boolean optional, List<String> weaponKinds) {
        public Entry(String type, String id, int weight, Range count, Range preapplied, String pool, boolean optional) {
            this(type, id, weight, count, preapplied, pool, optional, List.of());
        }
        public Entry { weaponKinds = List.copyOf(weaponKinds); }
    }

    public record Snapshot(
            Map<String, Preset> loadouts,
            Capacity weapons,
            Capacity armor,
            Map<String, List<Entry>> boxes,
            Map<String, List<Entry>> pools, com.revilodev.avarice.loot.LootProgression progression) {
        public Snapshot {
            loadouts = Map.copyOf(loadouts);
            boxes = Map.copyOf(boxes);
            pools = Map.copyOf(pools);
        }
    }

    private final HolderLookup.Provider registries;

    public GearData(HolderLookup.Provider registries) {
        this.registries = registries;
    }

    private static volatile Snapshot active;

    public static Snapshot current() {
        if (active == null)
            throw new IllegalStateException("avarice runic datapack has not loaded successfully");
        return active;
    }

    public static Optional<Snapshot> loaded() {
        return Optional.ofNullable(active);
    }

    private static Snapshot bundled;

    public static synchronized Snapshot bundled() {
        if (bundled != null) return bundled;
        Map<String, JsonObject> files = new HashMap<>();
        List<String> paths =
                new ArrayList<>(
                        List.of("weapon_capacity", "armor_capacity", "rune_pools/weapon_runes", "loot_progression"));
        for (var theme : LoadoutTheme.values())
            paths.add("loadouts/" + theme.name().toLowerCase(Locale.ROOT));
        for (var rarity : com.revilodev.avarice.loot.LootRarity.values())
            paths.add("lootboxes/" + rarity.name().toLowerCase(Locale.ROOT));
        for (String path : paths) {
            String resource = "/data/avarice/runic/" + path + ".json";
            try (var stream =
                            Objects.requireNonNull(
                                    GearData.class.getResourceAsStream(resource), resource);
                    var reader =
                            new java.io.InputStreamReader(
                                    stream, java.nio.charset.StandardCharsets.UTF_8)) {
                files.put(
                        "runic/" + path + ".json",
                        StrictJsonParser.parse(reader).getAsJsonObject());
            } catch (java.io.IOException e) {
                throw new IllegalStateException(resource, e);
            }
        }
        bundled = decode(files);
        return bundled;
    }

    @SubscribeEvent
    public static void register(AddServerReloadListenersEvent event) {
        event.addListener(
                Identifier.parse("avarice:runic"),
                new GearData(event.getServerResources().getRegistryLookup()));
        event.addDependency(
                Identifier.parse("runic:runic_effects"), Identifier.parse("avarice:runic"));
    }

    @Override
    protected Snapshot prepare(ResourceManager manager, ProfilerFiller profiler) {
        try {
            Map<String, JsonObject> files = new HashMap<>();
            for (var entry :
                    manager.listResources(
                                    "runic",
                                    id ->
                                            id.getNamespace().equals("avarice")
                                                    && id.getPath().endsWith(".json"))
                            .entrySet()) {
                String path = entry.getKey().getPath();
                try (var reader = entry.getValue().openAsReader()) {
                    JsonObject json = StrictJsonParser.parse(reader).getAsJsonObject();
                    require(json.get("version").getAsInt() == 1, path + ".version must be 1");
                    files.put(path, json);
                } catch (Exception e) {
                    throw new IllegalArgumentException(path + ": " + e.getMessage(), e);
                }
            }
            return candidate(files);
        } catch (Exception e) {
            Avarice.LOGGER.error(
                    "Rejected avarice runic reload keeping last valid snapshot: {}",
                    e.getMessage(),
                    e);
            if (active == null) throw new IllegalStateException("initial runic data is invalid", e);
            return active;
        }
    }

    @Override
    protected void apply(Snapshot snapshot, ResourceManager manager, ProfilerFiller profiler) {
        try {
            validateEffects(snapshot);
            active = snapshot;
        } catch (Exception e) {
            Avarice.LOGGER.error(
                    "Rejected avarice runic reload keeping last valid snapshot: {}",
                    e.getMessage(),
                    e);
            if (active == null)
                throw new IllegalStateException("initial runic effects are invalid", e);
        }
    }

    private void validateEffects(Snapshot snapshot) {
        var registry = registries.lookupOrThrow(Registries.ENCHANTMENT);
        for (var preset : snapshot.loadouts().values()) {
            for (var effects :
                    List.of(
                            preset.armorEffects(),
                            preset.primaryEffects(),
                            preset.secondaryEffects()))
                for (var effect : effects) {
                    var holder =
                            registry.get(
                                            ResourceKey.create(
                                                    net.minecraft.core.registries.Registries
                                                            .ENCHANTMENT,
                                                    Identifier.parse(effect.id())))
                                    .orElse(null);
                    boolean valid =
                            holder != null
                                    && (effect.kind().equals("ordinary")
                                            || net.revilodev.runic.item.custom.RuneItem
                                                    .isEffectEnchantment(holder));
                    String diagnostic =
                            "runic/loadouts/"
                                    + preset.definition().id()
                                    + ".json effect "
                                    + effect.id()
                                    + " unavailable or disallowed";
                    if (!valid && !effect.optional())
                        throw new IllegalArgumentException(diagnostic);
                    if (!valid) Avarice.LOGGER.warn(diagnostic + " explicitly optional");
                }
        }
        for (var pool :
                java.util.stream.Stream.concat(
                                snapshot.boxes().entrySet().stream(),
                                snapshot.pools().entrySet().stream())
                        .toList())
            for (var entry : pool.getValue())
                if (entry.type().equals("effect_rune")) {
                    var holder =
                            registry.get(
                                            ResourceKey.create(
                                                    net.minecraft.core.registries.Registries
                                                            .ENCHANTMENT,
                                                    Identifier.parse(entry.id())))
                                    .orElse(null);
                    if (holder == null
                            || !RuneItem.isEffectEnchantment(holder)
                            || EnchantBlacklist.isBlacklisted(holder)) {
                        if (!entry.optional())
                            throw new IllegalArgumentException(
                                    "runic pool "
                                            + pool.getKey()
                                            + " effect rune "
                                            + entry.id()
                                            + " unavailable or blacklisted");
                    }
                }
    }

    static Snapshot candidate(Map<String, JsonObject> files) {
        try {
            return decode(files);
        } catch (RuntimeException e) {
            if (active == null) throw e;
            Avarice.LOGGER.error(
                    "Rejected avarice runic candidate keeping last valid snapshot: {}",
                    e.getMessage());
            return active;
        }
    }

    @SubscribeEvent
    public static void stopped(net.neoforged.neoforge.event.server.ServerStoppedEvent event) {
        active = null;
    }

    public static Snapshot decode(Map<String, JsonObject> files) {
        Map<String, Preset> presets = new LinkedHashMap<>();
        Map<String, List<Entry>> boxes = new HashMap<>(), pools = new HashMap<>();
        for (var file : files.entrySet()) {
            try {
                if (file.getKey().startsWith("runic/loadouts/")) {
                    Preset preset = preset(file.getValue());
                    require(
                            file.getKey()
                                    .equals("runic/loadouts/" + preset.definition().id() + ".json"),
                            "id must match filename");
                    presets.put(preset.definition().id(), preset);
                } else if (file.getKey().startsWith("runic/lootboxes/")) {
                    String rarity = str(file.getValue(), "rarity");
                    com.revilodev.avarice.loot.LootRarity.valueOf(rarity.toUpperCase(Locale.ROOT));
                    boxes.put(rarity, entries(file.getValue(), false));
                } else if (file.getKey().startsWith("runic/rune_pools/")) {
                    pools.put(
                            "avarice:"
                                    + file.getKey()
                                            .substring("runic/rune_pools/".length())
                                            .replace(".json", ""),
                            entries(file.getValue(), true));
                }
            } catch (Exception e) {
                throw new IllegalArgumentException(file.getKey() + ": " + e.getMessage(), e);
            }
        }
        for (LoadoutTheme theme : LoadoutTheme.values())
            require(
                    presets.containsKey(theme.name().toLowerCase(Locale.ROOT)),
                    "missing loadout " + theme);
        for (var rarity : com.revilodev.avarice.loot.LootRarity.values())
            require(
                    boxes.containsKey(rarity.name().toLowerCase(Locale.ROOT)),
                    "missing lootbox " + rarity);
        Capacity weapons = capacity(files, "runic/weapon_capacity.json");
        Capacity armor = capacity(files, "runic/armor_capacity.json");
        for (var box : boxes.entrySet())
            for (Entry entry : box.getValue())
                if (entry.type().equals("weapon")) {
                    require(
                            pools.containsKey(entry.pool()),
                            "lootboxes/" + box.getKey() + " unknown pool " + entry.pool());
                    int minimum =
                            weapons.overrides().getOrDefault(entry.id(), weapons.fallback()).min();
                    require(
                            entry.preapplied().max() <= minimum,
                            "lootboxes/"
                                    + box.getKey()
                                    + " preapplied max exceeds minimum capacity");
                }
        return new Snapshot(presets, weapons, armor, boxes, pools, com.revilodev.avarice.loot.LootProgression.parse(java.util.Objects.requireNonNull(files.get("runic/loot_progression.json"), "missing loot_progression.json")));
    }

    private static Capacity capacity(Map<String, JsonObject> files, String path) {
        try {
            Capacity policy =
                    Capacity.CODEC
                            .parse(JsonOps.INSTANCE, Objects.requireNonNull(files.get(path), path))
                            .getOrThrow();
            require(policy.fallback().min() > 0, "default.min must be positive");
            for (var entry : policy.materials().entrySet())
                require(
                        entry.getValue().min() > 0,
                        "materials." + entry.getKey() + ".min must be positive");
            for (String material :
                    List.of(
                            "mana_steel",
                            "elixrite",
                            "astrite",
                            "lunarium",
                            "ignite",
                            "iridium",
                            "mythril",
                            "arcanium",
                            "prismatic_steel"))
                require(
                        policy.materials().containsKey(material),
                        "materials." + material + " missing");
            for (var entry : policy.overrides().entrySet()) {
                item(entry.getKey(), null);
                require(
                        entry.getValue().min() > 0,
                        "item_overrides." + entry.getKey() + ".min must be positive");
            }
            return policy;
        } catch (RuntimeException e) {
            throw new IllegalArgumentException(path + ": " + e.getMessage(), e);
        }
    }

    private static Range range(JsonElement json) {
        return Range.CODEC.parse(JsonOps.INSTANCE, json).getOrThrow();
    }

    private static Preset preset(JsonObject json) {
        String id = str(json, "id");
        require(
                id.equals(str(json, "theme").toLowerCase(Locale.ROOT)),
                "id must match canonical theme");
        var kinds =
                Set.of(
                        "dagger",
                        "sickle",
                        "cleaver",
                        "longsword",
                        "battleaxe",
                        "machete",
                        "hammer",
                        "broadsword",
                        "glaive",
                        "short_bow",
                        "long_bow",
                        "heavy_crossbow",
                        "dual_crossbow",
                        "scatter_crossbow",
                        "shield");
        require(
                kinds.contains(str(json, "primary")),
                "primary unknown weapon selector " + str(json, "primary"));
        require(
                kinds.contains(str(json, "secondary")),
                "secondary unknown weapon selector " + str(json, "secondary"));
        JsonObject armor = json.getAsJsonObject("armor");
        Map<String, Item> items = new HashMap<>();
        armor.getAsJsonObject("items")
                .entrySet()
                .forEach(e -> items.put(e.getKey(), item(e.getValue().getAsString(), null)));
        for (String slot : List.of("helmet", "chestplate", "leggings", "boots"))
            Objects.requireNonNull(items.get(slot), "armor.items." + slot);
        List<Stat> as = stats(json, "armor_stats"),
                ps = stats(json, "primary_stats"),
                ss = stats(json, "secondary_stats");
        List<Effect> ae = effects(json, "armor_effects"),
                pe = effects(json, "primary_effects"),
                se = effects(json, "secondary_effects");
        List<FoodSupplySpec> supplies = new ArrayList<>();
        for (var value : json.getAsJsonArray("supplies")) {
            var o = value.getAsJsonObject();
            int count = o.get("count").getAsInt();
            supplies.add(
                    new FoodSupplySpec(item(str(o, "item"), str(o, "fallback")), count, count));
        }
        List<AmmoSupplySpec> ammo = new ArrayList<>();
        for (var value : json.getAsJsonArray("ammunition")) {
            var o = value.getAsJsonObject();
            ammo.add(
                    new AmmoSupplySpec(
                            str(o, "id"), o.get("count").getAsInt(), o.get("bonus").getAsInt()));
        }
        var utility = json.getAsJsonObject("utility");
        var definition =
                new LoadoutDefinition(
                        id,
                        str(json, "display_name"),
                        LoadoutTheme.valueOf(str(json, "theme")),
                        LoadoutSpecType.valueOf(str(json, "spec")),
                        str(json, "primary"),
                        str(json, "secondary"),
                        item(
                                str(utility, "id"),
                                utility.has("fallback") ? str(utility, "fallback") : null),
                        new ArmorSetDefinition(
                                str(armor, "id"),
                                str(armor, "name"),
                                finite(armor, "total"),
                                finite(armor, "resistance"),
                                finite(armor, "knockback")),
                        ranges(as),
                        ranges(ps),
                        ranges(ss),
                        specs(ae),
                        specs(pe),
                        specs(se),
                        supplies,
                        ammo);
        int count = utility.has("count") ? utility.get("count").getAsInt() : 1;
        require(count >= 1 && count <= 64, "utility count must be between 1 and 64");
        return new Preset(definition, items, as, ps, ss, ae, pe, se, count,
                json.has("utility_stats") ? stats(json, "utility_stats") : List.of());
    }

    private static List<StatRollRange> ranges(List<Stat> stats) {
        return stats.stream().map(s -> new StatRollRange(s.id(), s.value(), s.value())).toList();
    }

    private static List<EffectSpec> specs(List<Effect> effects) {
        return effects.stream().map(s -> new EffectSpec(s.id(), s.level(), s.level())).toList();
    }

    private static List<Stat> stats(JsonObject json, String key) {
        List<Stat> result = new ArrayList<>();
        for (var value : json.getAsJsonArray(key)) {
            var o = value.getAsJsonObject();
            String id = str(o, "id"), domain = str(o, "domain");
            boolean optional = o.has("optional") && o.get("optional").getAsBoolean();
            require(
                    domain.equals("runic") || domain.equals("aura"),
                    key + "." + id + " invalid domain");
            boolean known =
                    domain.equals("runic")
                            ? RuneStatType.byId(id) != null
                            : domain.equals("aura")
                                    && BuiltInRegistries.ATTRIBUTE
                                            .getOptional(Identifier.parse(id))
                                            .isPresent();
            require(known || optional, key + "." + id + " unsupported stat or attribute");
            if (!known)
                Avarice.LOGGER.warn(
                        "loadouts/{}.json {}.{} unsupported and explicitly optional",
                        str(json, "id"),
                        key,
                        id);
            result.add(new Stat(id, finite(o, "value"), domain, optional));
        }
        return List.copyOf(result);
    }

    private static List<Effect> effects(JsonObject json, String key) {
        List<Effect> result = new ArrayList<>();
        for (var value : json.getAsJsonArray(key)) {
            var o = value.getAsJsonObject();
            String id = str(o, "id");
            require(id.contains(":"), key + " requires namespaced enchantment");
            Identifier.parse(id);
            int level = o.get("level").getAsInt();
            require(level > 0, key + " level must be positive");
            String kind = str(o, "kind");
            require(kind.equals("runic") || kind.equals("ordinary"), key + " invalid effect kind");
            result.add(new Effect(id, level, kind, o.get("optional").getAsBoolean()));
        }
        return List.copyOf(result);
    }

    private static List<Entry> entries(JsonObject json, boolean pool) {
        List<Entry> result = new ArrayList<>();
        long total = 0;
        for (var value : json.getAsJsonArray("entries")) {
            var o = value.getAsJsonObject();
            String type = str(o, "type");
            int weight = o.get("weight").getAsInt();
            require(weight > 0, "entries.weight must be positive");
            total += weight;
            String id =
                    switch (type) {
                        case "item" -> str(o, "id");
                        case "weapon" -> str(o, "item");
                        case "stat_rune" -> str(o, "stat");
                        case "effect_rune" -> str(o, "enchantment");
                        default -> throw new IllegalArgumentException("unknown entry type " + type);
                    };
            require(!pool || type.endsWith("_rune"), "rune pool must contain individual runes");
            boolean optional = o.has("optional") && o.get("optional").getAsBoolean();
            if (type.equals("item") || type.equals("weapon")) {
                if (optional && BuiltInRegistries.ITEM.getOptional(Identifier.parse(id)).isEmpty())
                    continue;
                item(id, null);
            }
            if (type.equals("stat_rune"))
                require(
                        id.equals("random") && !pool || RuneStatType.byId(id) != null,
                        "unknown stat " + id);
            if (type.equals("effect_rune")) {
                require(id.contains(":"), "effect id must be namespaced");
                Identifier.parse(id);
            }
            Range count =
                    type.equals("item")
                            ? new Range(
                                    o.get("min_count").getAsInt(), o.get("max_count").getAsInt())
                            : new Range(1, 1);
            require(count.min() > 0, "count must be positive");
            var pre = o.getAsJsonObject("preapplied_runes");
            Range preRange = pre == null ? new Range(0, 0) : range(pre);
            String name = pre == null ? "" : str(pre, "pool");
            var weaponKinds = new ArrayList<String>();
            if (o.has("weapon_types")) {
                require(type.equals("weapon"), "weapon_types is only valid for weapon entries");
                for (var weaponType : o.getAsJsonArray("weapon_types")) {
                    String kind = weaponType.getAsString();
                    require(Set.of("sword", "dagger", "longsword", "glaive", "hammer", "machete", "battleaxe", "broadsword", "short_bow", "long_bow", "heavy_crossbow", "dual_crossbow", "scatter_crossbow").contains(kind), "unknown loot weapon type " + kind);
                    require(!weaponKinds.contains(kind), "duplicate loot weapon type " + kind);
                    weaponKinds.add(kind);
                }
                require(!weaponKinds.isEmpty(), "weapon_types must not be empty");
            }
            result.add(new Entry(type, id, weight, count, preRange, name, optional, weaponKinds));
        }
        require(
                !result.isEmpty() && total <= Integer.MAX_VALUE,
                "empty or overflowing weighted pool");
        return List.copyOf(result);
    }

    public static Entry pick(List<Entry> entries, RandomSource random) {
        int roll = random.nextInt(entries.stream().mapToInt(Entry::weight).sum());
        for (Entry entry : entries) {
            roll -= entry.weight();
            if (roll < 0) return entry;
        }
        throw new IllegalStateException("empty weighted pool");
    }

    private static float finite(JsonObject o, String key) {
        float v = o.get(key).getAsFloat();
        require(Float.isFinite(v) && v >= 0, key + " must be finite and nonnegative");
        return v;
    }

    private static String str(JsonObject o, String key) {
        return Objects.requireNonNull(o.get(key), key).getAsString();
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new IllegalArgumentException(message);
    }

    private static Item item(String id, String fallback) {
        return BuiltInRegistries.ITEM
                .getOptional(Identifier.parse(id))
                .orElseGet(
                        () -> {
                            if (fallback != null) return item(fallback, null);
                            throw new IllegalArgumentException("unresolved item " + id);
                        });
    }
}

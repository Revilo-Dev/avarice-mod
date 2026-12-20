package com.revilodev.avarice.room;

import java.util.List;
import java.util.Map;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.EntityType;

public final class MobPool {
    private static final List<String> D1_HOARD = List.of(
            "minecraft:zombie",
            "minecraft:drowned",
            "minecraft:husk",
            "variantsandventures:thicket",
            "variantsandventures:gelid"
    );
    private static final List<String> D1_MIXED = List.of(
            "minecraft:zombie",
            "minecraft:drowned",
            "minecraft:husk",
            "variantsandventures:thicket",
            "variantsandventures:gelid",
            "minecraft:skeleton",
            "minecraft:parched",
            "minecraft:bogged",
            "minecraft:stray"
    );
    private static final List<String> D1_RANGED = List.of(
            "minecraft:skeleton",
            "minecraft:parched",
            "minecraft:bogged",
            "minecraft:stray",
            "variantsandventures:murk",
            "variantsandventures:verdant"
    );
    private static final List<String> D1_HARD = List.of(
            "minecraft:wither_skeleton",
            "minecraft:zombie",
            "minecraft:drowned",
            "minecraft:husk",
            "variantsandventures:thicket",
            "variantsandventures:gelid",
            "minecraft:skeleton",
            "minecraft:parched",
            "minecraft:bogged",
            "minecraft:stray"
    );
    private static final List<String> D1_RANDOM = List.of(
            "minecraft:zombie",
            "minecraft:drowned",
            "minecraft:husk",
            "variantsandventures:thicket",
            "variantsandventures:gelid",
            "minecraft:skeleton",
            "minecraft:parched",
            "minecraft:bogged",
            "minecraft:stray",
            "variantsandventures:murk",
            "variantsandventures:verdant",
            "minecraft:wither_skeleton"
    );
    private static final Map<String, List<String>> GROUPS = Map.of(
            "d1-hoard", D1_HOARD,
            "d1-mixed", D1_MIXED,
            "d1-ranged", D1_RANGED,
            "d1-hard", D1_HARD,
            "d1-random", D1_RANDOM,
            "boss", D1_RANDOM,
            "archive", D1_RANDOM
    );

    private MobPool() { }

    public static List<EntityType<?>> resolve(String dataId) {
        String group = dataId.startsWith("pool:") ? dataId.substring("pool:".length()) : dataId;
        List<String> ids = GROUPS.containsKey(group)
                ? GROUPS.get(group)
                : List.of(dataId);
        var types = ids.stream()
                .map(MobPool::find)
                .filter(java.util.Optional::isPresent)
                .map(java.util.Optional::get)
                .toList();
        if (types.isEmpty()) throw new IllegalArgumentException("No registered mobs in pool " + dataId);
        if (!GROUPS.containsKey(group) && types.size() != ids.size()) {
            throw new IllegalArgumentException("Unknown entity " + dataId);
        }
        return types;
    }

    public static boolean isCoinMob(EntityType<?> type) {
        return D1_RANDOM.stream().map(MobPool::find).flatMap(java.util.Optional::stream).anyMatch(type::equals);
    }

    private static java.util.Optional<EntityType<?>> find(String id) {
        return BuiltInRegistries.ENTITY_TYPE.get(Identifier.parse(id)).map(holder -> holder.value());
    }
}

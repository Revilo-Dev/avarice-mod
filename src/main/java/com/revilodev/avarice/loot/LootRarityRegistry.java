package com.revilodev.avarice.loot;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;

public final class LootRarityRegistry {
    private static final List<String> COMMON = List.of(
            "minecraft:gold_ingot",
            "minecraft:copper_ingot",
            "minecraft:iron_ingot",
            "minecraft:rotten_flesh",
            "minecraft:bone",
            "avarice:hardened_flesh",
            "avarice:shattered_bones",
            "avarice:metal_ingot",
            "avarice:mana_steel_scrap",
            "avarice:mana_steel_ingot",
            "avarice:scrap_metal",
            "avarice:rusty_coin"
    );

    private static final List<String> UNCOMMON = List.of(
            "avarice:heart",
            "minecraft:emerald",
            "avarice:arcane_essence",
            "avarice:silk_spool",
            "avarice:magnetite_scrap",
            "avarice:magnetite_ingot",
            "avarice:elixrite_scrap",
            "avarice:elixrite_ingot",
            "avarice:astrite_scrap",
            "avarice:astrite_ingot"
    );

    private static final List<String> RARE = List.of(
            "avarice:spectral_dust", "avarice:spectral_ingot",
            "minecraft:diamond",
            "avarice:dark_essence",
            "avarice:saphire",
            "avarice:solar_shard",
            "avarice:ruby",
            "avarice:lunarium_scrap",
            "avarice:lunarium_ingot",
            "avarice:ignium_scrap",
            "avarice:ignium_ingot",
            "avarice:iridium_scrap",
            "avarice:iridium_ingot"
    );

    private static final List<String> EPIC = List.of(
            "avarice:opal",
            "avarice:prismatic_shard",
            "avarice:mythril_scrap",
            "avarice:mythril_ingot",
            "avarice:prismatic_steel_scrap",
            "avarice:prismatic_steel_ingot"
    );

    private static final List<String> LEGENDARY = List.of(
            "avarice:prismatic_core",
            "avarice:prismatic_diamond",
            "avarice:arcanium_scrap",
            "avarice:arcanium_ingot"
    );

    private LootRarityRegistry() { }

    public static LootRarity rarity(String itemId) {
        for (LootRarity rarity : LootRarity.values()) {
            if (ids(rarity).contains(itemId)) return rarity;
        }
        return LootRarity.COMMON;
    }

    public static ItemStack randomStack(LootRarity rarity, RandomSource random, net.minecraft.server.level.ServerLevel level) {
        return com.revilodev.avarice.runic.Gear.loot(level, rarity.name().toLowerCase(java.util.Locale.ROOT), random);
    }

    public static ItemStack randomStack(LootRarity rarity, RandomSource random) {
        ArrayList<String> available = new ArrayList<>();
        for (String itemId : ids(rarity)) {
            BuiltInRegistries.ITEM.getOptional(Identifier.parse(itemId))
                    .ifPresent(item -> available.add(itemId));
        }
        if (available.isEmpty()) return ItemStack.EMPTY;
        return BuiltInRegistries.ITEM.getOptional(
                        Identifier.parse(available.get(random.nextInt(available.size()))))
                .map(ItemStack::new)
                .orElse(ItemStack.EMPTY);
    }

    private static List<String> ids(LootRarity rarity) {
        return switch (rarity) {
            case COMMON -> COMMON;
            case UNCOMMON -> UNCOMMON;
            case RARE -> RARE;
            case EPIC -> EPIC;
            case LEGENDARY -> LEGENDARY;
        };
    }
}

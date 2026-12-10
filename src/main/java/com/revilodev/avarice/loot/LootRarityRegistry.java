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
            "avarice:rusty_coin",
            "avarice:mana_steel_magnet",
            "avarice:mana_steel_sword",
            "avarice:mana_steel_paxel"
    );

    private static final List<String> UNCOMMON = List.of(
            "minecraft:emerald",
            "avarice:arcane_essence",
            "avarice:silk_spool",
            "avarice:magnetite_scrap",
            "avarice:magnetite_ingot",
            "avarice:elixrite_scrap",
            "avarice:elixrite_ingot",
            "avarice:elixrite_magnet",
            "avarice:elixrite_sword",
            "avarice:elixrite_paxel",
            "avarice:astrite_scrap",
            "avarice:astrite_ingot",
            "avarice:astrite_magnet",
            "avarice:astrite_sword",
            "avarice:astrite_paxel"
    );

    private static final List<String> RARE = List.of(
            "minecraft:diamond",
            "avarice:dark_essence",
            "avarice:saphire",
            "avarice:solar_shard",
            "avarice:ruby",
            "avarice:lunarium_scrap",
            "avarice:lunarium_ingot",
            "avarice:lunarium_magnet",
            "avarice:lunarium_sword",
            "avarice:lunarium_paxel",
            "avarice:ignium_scrap",
            "avarice:ignium_ingot",
            "avarice:ignite_magnet",
            "avarice:ignite_sword",
            "avarice:ignite_paxel",
            "avarice:iridium_scrap",
            "avarice:iridium_ingot",
            "avarice:iridium_magnet",
            "avarice:iridium_sword",
            "avarice:iridium_paxel"
    );

    private static final List<String> EPIC = List.of(
            "avarice:opal",
            "avarice:prismatic_shard",
            "avarice:mythril_scrap",
            "avarice:mythril_ingot",
            "avarice:mythril_magnet",
            "avarice:mythril_sword",
            "avarice:mythril_paxel",
            "avarice:prismatic_steel_scrap",
            "avarice:prismatic_steel_ingot",
            "avarice:prismatic_steel_magnet",
            "avarice:prismatic_steel_sword",
            "avarice:prismatic_steel_paxel"
    );

    private static final List<String> LEGENDARY = List.of(
            "avarice:prismatic_core",
            "avarice:prismatic_diamond",
            "avarice:arcanium_scrap",
            "avarice:arcanium_ingot",
            "avarice:arcanium_magnet",
            "avarice:arcanium_sword",
            "avarice:arcanium_paxel"
    );

    private LootRarityRegistry() { }

    public static LootRarity rarity(String itemId) {
        for (LootRarity rarity : LootRarity.values()) {
            if (ids(rarity).contains(itemId)) return rarity;
        }
        return LootRarity.COMMON;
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

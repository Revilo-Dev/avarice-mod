package com.revilodev.avarice.shop;

import java.util.Map;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.core.component.DataComponents;

public final class GatewaySellValues {
    private static final String AVARICE_NAMESPACE = "avarice";
    private static final String ROOT_KEY = "avarice";
    private static final String BOUND_KEY = "dungeon_bound";
    private static final Map<String, Integer> VALUES = Map.ofEntries(
            entry("avarice:grimstone", 7), entry("avarice:mystic_essence", 10),
            entry("avarice:hardened_flesh", 5), entry("avarice:shattered_bones", 6),
            entry("avarice:scrap_metal", 8), entry("avarice:rusty_coin", 6),
            entry("avarice:heart_fragment", 25), entry("avarice:mana_gems", 24),
            entry("avarice:plasma", 30), entry("avarice:silk_spool", 30),
            entry("avarice:saphire", 75), entry("avarice:mana_steel_scrap", 30),
            entry("avarice:mana_steel_ingot", 250), entry("avarice:magnetite_scrap", 40),
            entry("avarice:magnetite_ingot", 150), entry("avarice:upgrade_base", 100),
            entry("avarice:arcane_essence", 35), entry("avarice:manastones", 50),
            entry("avarice:elixrite_scrap", 50), entry("avarice:elixrite_ingot", 450),
            entry("avarice:astrite_scrap", 80), entry("avarice:astrite_ingot", 750),
            entry("avarice:solar_shard", 70), entry("avarice:petrified_soul_shard", 75),
            entry("avarice:ruby", 100), entry("avarice:opal", 150),
            entry("avarice:arcane_apple", 100), entry("avarice:enchanted_arcane_apple", 400),
            entry("avarice:prismatic_shard", 90), entry("avarice:prismatic_diamond", 850),
            entry("avarice:lunarium_scrap", 150), entry("avarice:lunarium_ingot", 950),
            entry("avarice:ignite_scrap", 250), entry("avarice:ignite_ingot", 1500),
            entry("avarice:ignium_scrap", 250), entry("avarice:ignium_ingot", 1500),
            entry("avarice:iridium_scrap", 300), entry("avarice:iridium_ingot", 2500),
            entry("avarice:mythril_scrap", 350), entry("avarice:mythril_ingot", 3000),
            entry("avarice:arcanium_scrap", 450), entry("avarice:arcanium_ingot", 4500),
            entry("avarice:prismatic_steel_scrap", 500), entry("avarice:prismatic_steel_ingot", 5000),
            entry("avarice:dark_essence", 150), entry("avarice:prismatic_core", 10000),
            entry("avarice:stability_pearl", 500), entry("avarice:useless_knowledge_book", 500),
            entry("minecraft:rotten_flesh", 2), entry("minecraft:bone", 2),
            entry("minecraft:coal", 2), entry("minecraft:potato", 1), entry("minecraft:carrot", 1),
            entry("minecraft:golden_carrot", 6), entry("minecraft:copper_ingot", 1),
            entry("minecraft:arrow", 1), entry("minecraft:bow", 12), entry("minecraft:nautilus_shell", 30),
            entry("minecraft:stone_sword", 1), entry("minecraft:wooden_sword", 1),
            entry("minecraft:stone_axe", 1), entry("minecraft:stone_pickaxe", 1),
            entry("minecraft:stone_shovel", 1), entry("minecraft:stone_hoe", 1),
            entry("minecraft:slime_ball", 1), entry("minecraft:spider_eye", 2),
            entry("minecraft:string", 1), entry("minecraft:gunpowder", 1), entry("minecraft:feather", 1),
            entry("minecraft:leather", 1), entry("minecraft:flint", 1), entry("minecraft:blaze_rod", 4),
            entry("minecraft:ender_pearl", 4), entry("minecraft:prismarine_shard", 4),
            entry("minecraft:wheat_seeds", 1), entry("minecraft:beetroot_seeds", 1),
            entry("minecraft:melon_seeds", 1), entry("minecraft:pumpkin_seeds", 1),
            entry("minecraft:porkchop", 1), entry("minecraft:beef", 1), entry("minecraft:chicken", 1),
            entry("minecraft:mutton", 1), entry("minecraft:rabbit", 1),
            entry("architects_palette:withered_bone", 1), entry("architects_pallet:withered_bone", 1),
            entry("farmersdelight:onion", 1), entry("deeperdarker:resonarium", 15),
            entry("runic:blank_etching", 22), entry("runic:etching", 34),
            entry("runic:blank_inscription", 26), entry("runic:repair_rune", 34),
            entry("runic:enhanced_rune", 52), entry("runic:reroll_inscription", 78),
            entry("runic:expansion_rune", 92), entry("runic:nullification_rune", 104),
            entry("runic:upgrade_rune", 118), entry("runic:wild_inscription", 126),
            entry("runic:extraction_inscription", 142), entry("runic:cursed_inscription", 168),
            entry("runic:artisans_workbench", 180), entry("runic:etching_table", 220)
    );

    private GatewaySellValues() { }

    public static int unitValue(ItemStack stack) {
        if (stack.isEmpty()) return 0;
        Identifier id = BuiltInRegistries.ITEM.getKey(stack.getItem());
        return id == null ? 0 : unitValue(id);
    }

    public static int unitValue(Identifier itemId) {
        return VALUES.getOrDefault(itemId.toString(), 0);
    }

    public static int getUnitValue(ItemStack stack) {
        return unitValue(stack);
    }

    public static int stackValue(ItemStack stack) {
        return unitValue(stack) * stack.getCount();
    }

    public static int getStackValue(ItemStack stack) {
        return stackValue(stack);
    }

    public static boolean isSellable(ItemStack stack) {
        if (stack.isEmpty()) return false;
        Identifier itemId = BuiltInRegistries.ITEM.getKey(stack.getItem());
        String id = itemId == null ? "" : itemId.toString();
        if (!id.equals(AVARICE_NAMESPACE + ":heart_fragment") && isDungeonBound(stack)) return false;
        return unitValue(stack) > 0;
    }

    public static int buyPrice(ItemStack stack) {
        int value = unitValue(stack);
        return buyPrice(value, stack.getRarity());
    }

    public static int getBuyPrice(ItemStack stack) {
        return buyPrice(stack);
    }

    public static double rarityMultiplier(ItemStack stack) {
        return rarityMultiplier(stack.getRarity());
    }

    public static int buyPrice(int unitValue, Rarity rarity) {
        return unitValue == 0 ? 0 : Math.max(1, (int) Math.ceil(unitValue * rarityMultiplier(rarity)));
    }

    public static double rarityMultiplier(Rarity rarity) {
        return switch (rarity) {
            case COMMON -> 2.5D;
            case UNCOMMON -> 4.5D;
            case RARE -> 6.5D;
            case EPIC -> 9.0D;
        };
    }

    private static boolean isDungeonBound(ItemStack stack) {
        return stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY)
                .copyTag().getCompoundOrEmpty(ROOT_KEY).getBooleanOr(BOUND_KEY, false);
    }

    private static Map.Entry<String, Integer> entry(String id, int value) {
        return Map.entry(id, value);
    }
}

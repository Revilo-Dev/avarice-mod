package com.revilodev.avarice.registry;

import com.revilodev.avarice.Avarice;
import com.revilodev.avarice.item.PaxelItem;
import com.revilodev.avarice.item.PaxelTier;
import com.revilodev.avarice.item.TierItem;
import com.revilodev.avarice.item.MagnetItem;
import com.revilodev.avarice.item.BoosterPackItem;
import com.revilodev.avarice.item.GatewayCardItem;
import com.revilodev.avarice.item.BailStoneItem;
import com.revilodev.avarice.card.BoosterRarity;
import java.util.List;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.item.equipment.ArmorMaterials;
import net.minecraft.world.item.equipment.ArmorType;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class AvariceItems {
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(Avarice.MODID);
    public static final java.util.List<DeferredItem<BlockItem>> STATIONS = AvariceBlocks.STATIONS.values().stream().map(ITEMS::registerSimpleBlockItem).toList();
    static {
        ITEMS.addAlias(Identifier.parse("avarice:test_crafter"), Identifier.parse("minecraft:crafting_table"));
    }
    public static final java.util.List<DeferredItem<BlockItem>> DECOR = AvariceBlocks.DECOR.values().stream().map(ITEMS::registerSimpleBlockItem).toList();
    public static final java.util.Map<String, DeferredItem<Item>> LOOT = lootItems();
    private static java.util.Map<String, DeferredItem<Item>> lootItems() {
        var items = new java.util.LinkedHashMap<String, DeferredItem<Item>>();
        for (String id : List.of("willow_scrap", "timber_scrap", "mahogany_scrap", "chestnut_scrap", "spectral_dust", "spectral_ingot", "stone_brick", "stone_clump", "wooden_clump", "moss_clump", "grimstone_chunk", "dirt_clump")) items.put(id, ITEMS.registerSimpleItem(id, properties -> properties.stacksTo(99).rarity(id.startsWith("spectral_") ? net.minecraft.world.item.Rarity.RARE : net.minecraft.world.item.Rarity.COMMON)));
        items.put("heart", ITEMS.registerItem("heart", com.revilodev.avarice.item.HeartStone::new, properties -> properties.stacksTo(99).rarity(Rarity.UNCOMMON)));
        items.put("arcane_apple", ITEMS.registerSimpleItem("arcane_apple", properties -> properties.food(net.minecraft.world.food.Foods.APPLE)));
        return java.util.Collections.unmodifiableMap(items);
    }
    public static final java.util.List<DeferredItem<BlockItem>> CARPETS = AvariceBlocks.CARPETS.values().stream().map(ITEMS::registerSimpleBlockItem).toList();
    public static final DeferredItem<BlockItem> BOOKSHELF = ITEMS.registerSimpleBlockItem(AvariceBlocks.BOOKSHELF);
    public static final DeferredItem<BlockItem> DUNGEON_GATEWAY = ITEMS.register("dungeon_gateway", id -> new BlockItem(AvariceBlocks.DUNGEON_GATEWAY.get(), new Item.Properties().setId(ResourceKey.create(Registries.ITEM, id)).stacksTo(99)));
    public static final DeferredItem<BlockItem> STASH = ITEMS.registerSimpleBlockItem(AvariceBlocks.STASH);
    public static final DeferredItem<BlockItem> ARCHIVE = ITEMS.registerSimpleBlockItem(AvariceBlocks.ARCHIVE);
    public static final DeferredItem<BlockItem> DAYLIGHT = ITEMS.registerSimpleBlockItem(AvariceBlocks.DAYLIGHT);
    public static final DeferredItem<BlockItem> SACRIFICE = ITEMS.registerSimpleBlockItem(AvariceBlocks.SACRIFICE);
    public static final DeferredItem<BlockItem> SUMMONING_ALTAR = ITEMS.registerSimpleBlockItem(AvariceBlocks.SUMMONING_ALTAR);
    public static final DeferredItem<Item> HUNTERS_COMPASS = ITEMS.registerSimpleItem("hunters_compass", properties -> properties.stacksTo(1)
            .component(net.minecraft.core.component.DataComponents.LODESTONE_TRACKER, new net.minecraft.world.item.component.LodestoneTracker(java.util.Optional.empty(), false)));
    public static final DeferredItem<BlockItem> MINI_CONTROLLER = ITEMS.registerSimpleBlockItem(AvariceBlocks.MINI_CONTROLLER);
    public static final DeferredItem<BlockItem> ROOM_CONTROLLER = ITEMS.registerSimpleBlockItem(AvariceBlocks.ROOM_CONTROLLER);
    public static final DeferredItem<BlockItem> ROOM_MARKER = ITEMS.registerSimpleBlockItem(AvariceBlocks.ROOM_MARKER);
    public static final DeferredItem<BlockItem> DUNGEON_SPACE = ITEMS.registerSimpleBlockItem(AvariceBlocks.DUNGEON_SPACE);
    public static final DeferredItem<com.revilodev.avarice.item.Pouch> POUCH =
            ITEMS.registerItem("pouch", com.revilodev.avarice.item.Pouch::new, properties -> properties.stacksTo(1));
    public static final DeferredItem<com.revilodev.avarice.item.Pouch> POUCH_8 = pouch("pouch_8", 8);
    public static final DeferredItem<com.revilodev.avarice.item.Pouch> POUCH_16 = pouch("pouch_16", 16);
    public static final DeferredItem<com.revilodev.avarice.item.Pouch> POUCH_32 = pouch("pouch_32", 32);
    public static final DeferredItem<com.revilodev.avarice.knowledge.KnowledgeBook> KNOWLEDGE_BOOK =
            ITEMS.registerItem("knowledge_book", com.revilodev.avarice.knowledge.KnowledgeBook::new);
    public static final DeferredItem<BlockItem> COIN_PILE = ITEMS.register("coin_pile", id -> new BlockItem(AvariceBlocks.COIN_PILE.get(), new Item.Properties().setId(ResourceKey.create(Registries.ITEM, id)).stacksTo(99)));
    public static final DeferredItem<BlockItem> KNOWLEDGE_BOOK_BLOCK = ITEMS.registerSimpleBlockItem(AvariceBlocks.KNOWLEDGE_BOOK_BLOCK);
    public static final DeferredItem<BlockItem> LOOT_CRATE = ITEMS.registerSimpleBlockItem(AvariceBlocks.LOOT_CRATE);
    public static final DeferredItem<BlockItem> DUNGEON_EXIT = ITEMS.registerSimpleBlockItem(AvariceBlocks.DUNGEON_EXIT);
    public static final DeferredItem<BlockItem> NEXT_FLOOR = ITEMS.registerSimpleBlockItem(AvariceBlocks.NEXT_FLOOR);
    public static final DeferredItem<BlockItem> EARLY_EXIT = ITEMS.registerSimpleBlockItem(AvariceBlocks.EARLY_EXIT);
    public static final DeferredItem<GatewayCardItem> GATEWAY_CARD = ITEMS.registerItem("gateway_card", GatewayCardItem::new, properties -> properties.stacksTo(99).rarity(Rarity.UNCOMMON));
    public static final DeferredItem<BailStoneItem> BAIL_STONE = ITEMS.registerItem("bail_stone", BailStoneItem::new, properties -> properties.stacksTo(1).rarity(Rarity.RARE));
    public static final DeferredItem<BoosterPackItem> COMMON_BOOSTER_PACK = booster("common_booster_pack", BoosterRarity.COMMON, Rarity.COMMON);
    public static final DeferredItem<BoosterPackItem> UNCOMMON_BOOSTER_PACK = booster("uncommon_booster_pack", BoosterRarity.UNCOMMON, Rarity.UNCOMMON);
    public static final DeferredItem<BoosterPackItem> RARE_BOOSTER_PACK = booster("rare_booster_pack", BoosterRarity.RARE, Rarity.RARE);
    public static final DeferredItem<BoosterPackItem> EPIC_BOOSTER_PACK = booster("epic_booster_pack", BoosterRarity.EPIC, Rarity.EPIC);
    public static final DeferredItem<BoosterPackItem> LEGENDARY_BOOSTER_PACK = booster("legendary_booster_pack", BoosterRarity.LEGENDARY, Rarity.EPIC);

    public static final DeferredItem<TierItem> MANA_STEEL_BATTLEAXE = combat("mana_steel_battleaxe", 8.0, -2.9, List.of());
    public static final java.util.Map<String, DeferredItem<TierItem>> BATTLEAXES = java.util.Map.of(
            "mana_steel", MANA_STEEL_BATTLEAXE,
            "elixrite", combat("elixrite_battleaxe", 9, -2.9, List.of()),
            "astrite", combat("astrite_battleaxe", 9, -2.9, List.of()),
            "lunarium", combat("lunarium_battleaxe", 10, -2.9, List.of()),
            "ignite", combat("ignite_battleaxe", 10, -2.9, List.of()),
            "iridium", combat("iridium_battleaxe", 11, -2.9, List.of()),
            "mythril", combat("mythril_battleaxe", 11, -2.9, List.of()),
            "arcanium", combat("arcanium_battleaxe", 11, -2.9, List.of()),
            "prismatic_steel", combat("prismatic_steel_battleaxe", 14, -2.9, List.of()));
    public static final DeferredItem<TierItem> MANA_STEEL_SWORD = sword("mana_steel_sword", 8.0, -2.4);
    public static final DeferredItem<TierItem> ELIXRITE_SWORD = sword("elixrite_sword", 9.0, -2.4);
    public static final DeferredItem<TierItem> ASTRITE_SWORD = sword("astrite_sword", 9.0, -2.3);
    public static final DeferredItem<TierItem> LUNARIUM_SWORD = sword("lunarium_sword", 10.0, -2.3);
    public static final DeferredItem<TierItem> IGNITE_SWORD = sword("ignite_sword", 10.0, -2.3);
    public static final DeferredItem<TierItem> IRIDIUM_SWORD = sword("iridium_sword", 11.0, -2.3);
    public static final DeferredItem<TierItem> MYTHRIL_SWORD = sword("mythril_sword", 11.0, -2.2);
    public static final DeferredItem<TierItem> ARCANIUM_SWORD = sword("arcanium_sword", 11.0, -2.2);
    public static final DeferredItem<TierItem> PRISMATIC_STEEL_SWORD = sword("prismatic_steel_sword", 14.0, -2.2);

    public static final DeferredItem<PaxelItem> MANA_STEEL_PAXEL = paxel("mana_steel_paxel", 4.0F, -2.9F, 3, PaxelTiers.MANA_STEEL);
    public static final DeferredItem<PaxelItem> ELIXRITE_PAXEL = paxel("elixrite_paxel", 5.0F, -2.8F, 4, PaxelTiers.ELIXRITE);
    public static final DeferredItem<PaxelItem> ASTRITE_PAXEL = paxel("astrite_paxel", 5.0F, -2.8F, 5, PaxelTiers.ASTRITE);
    public static final DeferredItem<PaxelItem> LUNARIUM_PAXEL = paxel("lunarium_paxel", 6.0F, -2.8F, 6, PaxelTiers.LUNARIUM);
    public static final DeferredItem<PaxelItem> IGNITE_PAXEL = paxel("ignite_paxel", 6.5F, -2.75F, 7, PaxelTiers.IGNITE);
    public static final DeferredItem<PaxelItem> IRIDIUM_PAXEL = paxel("iridium_paxel", 7.0F, -2.7F, 8, PaxelTiers.IRIDIUM);
    public static final DeferredItem<PaxelItem> MYTHRIL_PAXEL = paxel("mythril_paxel", 7.5F, -2.7F, 9, PaxelTiers.MYTHRIL);
    public static final DeferredItem<PaxelItem> ARCANIUM_PAXEL = paxel("arcanium_paxel", 8.0F, -2.65F, 10, PaxelTiers.ARCANIUM);
    public static final DeferredItem<PaxelItem> PRISMATIC_STEEL_PAXEL = paxel("prismatic_steel_paxel", 9.0F, -2.6F, 11, PaxelTiers.PRISMATIC_STEEL);

    public static final DeferredItem<MagnetItem> MANA_STEEL_MAGNET = magnet("mana_steel_magnet", 1, 5, 2);
    public static final DeferredItem<MagnetItem> ELIXRITE_MAGNET = magnet("elixrite_magnet", 2, 7, 2);
    public static final DeferredItem<MagnetItem> ASTRITE_MAGNET = magnet("astrite_magnet", 3, 9, 2);
    public static final DeferredItem<MagnetItem> LUNARIUM_MAGNET = magnet("lunarium_magnet", 3, 11, 2);
    public static final DeferredItem<MagnetItem> IGNITE_MAGNET = magnet("ignite_magnet", 4, 13, 2);
    public static final DeferredItem<MagnetItem> IRIDIUM_MAGNET = magnet("iridium_magnet", 4, 15, 2);
    public static final DeferredItem<MagnetItem> MYTHRIL_MAGNET = magnet("mythril_magnet", 5, 17, 2);
    public static final DeferredItem<MagnetItem> ARCANIUM_MAGNET = magnet("arcanium_magnet", 6, 18, 2);
    public static final DeferredItem<MagnetItem> PRISMATIC_STEEL_MAGNET = magnet("prismatic_steel_magnet", 8, 20, 3);

    public static final DeferredItem<TierItem> MANA_STEEL_INGOT = metal("mana_steel_ingot");
    public static final DeferredItem<TierItem> MANA_STEEL_SCRAP = metal("mana_steel_scrap");
    public static final DeferredItem<TierItem> ELIXRITE_INGOT = metal("elixrite_ingot");
    public static final DeferredItem<TierItem> ELIXRITE_SCRAP = metal("elixrite_scrap");
    public static final DeferredItem<TierItem> ASTRITE_INGOT = metal("astrite_ingot");
    public static final DeferredItem<TierItem> ASTRITE_SCRAP = metal("astrite_scrap");
    public static final DeferredItem<TierItem> LUNARIUM_INGOT = metal("lunarium_ingot");
    public static final DeferredItem<TierItem> LUNARIUM_SCRAP = metal("lunarium_scrap");
    public static final DeferredItem<TierItem> IGNIUM_INGOT = metal("ignium_ingot");
    public static final DeferredItem<TierItem> IGNIUM_SCRAP = metal("ignium_scrap");
    public static final DeferredItem<TierItem> IRIDIUM_INGOT = metal("iridium_ingot");
    public static final DeferredItem<TierItem> IRIDIUM_SCRAP = metal("iridium_scrap");
    public static final DeferredItem<TierItem> MYTHRIL_INGOT = metal("mythril_ingot");
    public static final DeferredItem<TierItem> MYTHRIL_SCRAP = metal("mythril_scrap");
    public static final DeferredItem<TierItem> ARCANIUM_INGOT = metal("arcanium_ingot");
    public static final DeferredItem<TierItem> ARCANIUM_SCRAP = metal("arcanium_scrap");
    public static final DeferredItem<TierItem> PRISMATIC_STEEL_INGOT = metal("prismatic_steel_ingot");
    public static final DeferredItem<TierItem> PRISMATIC_STEEL_SCRAP = metal("prismatic_steel_scrap");
    public static final DeferredItem<TierItem> MAGNETITE_INGOT = metal("magnetite_ingot");
    public static final DeferredItem<TierItem> MAGNETITE_SCRAP = metal("magnetite_scrap");

    public static final DeferredItem<Item> ASSASSIN_HELMET = armor("assassin_helmet");
    public static final DeferredItem<Item> ASSASSIN_CHESTPLATE = armor("assassin_chestplate");
    public static final DeferredItem<Item> ASSASSIN_LEGGINGS = armor("assassin_leggings");
    public static final DeferredItem<Item> ASSASSIN_BOOTS = armor("assassin_boots");
    public static final DeferredItem<Item> BESERKER_HELMET = armor("beserker_helmet");
    public static final DeferredItem<Item> BESERKER_CHESTPLATE = armor("beserker_chestplate");
    public static final DeferredItem<Item> BESERKER_LEGGINGS = armor("beserker_leggings");
    public static final DeferredItem<Item> BESERKER_BOOTS = armor("beserker_boots");
    public static final DeferredItem<Item> GLADIATOR_HELMET = armor("gladiator_helmet");
    public static final DeferredItem<Item> GLADIATOR_CHESTPLATE = armor("gladiator_chestplate");
    public static final DeferredItem<Item> GLADIATOR_LEGGINGS = armor("gladiator_leggings");
    public static final DeferredItem<Item> GLADIATOR_BOOTS = armor("gladiator_boots");
    public static final DeferredItem<Item> KNIGHT_HELMET = armor("knight_helmet");
    public static final DeferredItem<Item> KNIGHT_CHESTPLATE = armor("knight_chestplate");
    public static final DeferredItem<Item> KNIGHT_LEGGINGS = armor("knight_leggings");
    public static final DeferredItem<Item> KNIGHT_BOOTS = armor("knight_boots");
    public static final DeferredItem<Item> MARKSMAN_HELMET = armor("marksman_helmet");
    public static final DeferredItem<Item> MARKSMAN_CHESTPLATE = armor("marksman_chestplate");
    public static final DeferredItem<Item> MARKSMAN_LEGGINGS = armor("marksman_leggings");
    public static final DeferredItem<Item> MARKSMAN_BOOTS = armor("marksman_boots");
    public static final DeferredItem<Item> NOMAD_HELMET = armor("nomad_helmet");
    public static final DeferredItem<Item> NOMAD_CHESTPLATE = armor("nomad_chestplate");
    public static final DeferredItem<Item> NOMAD_LEGGINGS = armor("nomad_leggings");
    public static final DeferredItem<Item> NOMAD_BOOTS = armor("nomad_boots");
    public static final DeferredItem<Item> RANGER_HELMET = armor("ranger_helmet");
    public static final DeferredItem<Item> RANGER_CHESTPLATE = armor("ranger_chestplate");
    public static final DeferredItem<Item> RANGER_LEGGINGS = armor("ranger_leggings");
    public static final DeferredItem<Item> RANGER_BOOTS = armor("ranger_boots");
    public static final DeferredItem<Item> REAPER_HELMET = armor("reaper_helmet");
    public static final DeferredItem<Item> REAPER_CHESTPLATE = armor("reaper_chestplate");
    public static final DeferredItem<Item> REAPER_LEGGINGS = armor("reaper_leggings");
    public static final DeferredItem<Item> REAPER_BOOTS = armor("reaper_boots");
    public static final DeferredItem<Item> SAMURAI_HELMET = armor("samurai_helmet");
    public static final DeferredItem<Item> SAMURAI_CHESTPLATE = armor("samurai_chestplate");
    public static final DeferredItem<Item> SAMURAI_LEGGINGS = armor("samurai_leggings");
    public static final DeferredItem<Item> SAMURAI_BOOTS = armor("samurai_boots");
    public static final DeferredItem<Item> SPELLBLADE_HELMET = armor("spellblade_helmet");
    public static final DeferredItem<Item> SPELLBLADE_CHESTPLATE = armor("spellblade_chestplate");
    public static final DeferredItem<Item> SPELLBLADE_LEGGINGS = armor("spellblade_leggings");
    public static final DeferredItem<Item> SPELLBLADE_BOOTS = armor("spellblade_boots");
    public static final DeferredItem<Item> VANGUARD_HELMET = armor("vanguard_helmet");
    public static final DeferredItem<Item> VANGUARD_CHESTPLATE = armor("vanguard_chestplate");
    public static final DeferredItem<Item> VANGUARD_LEGGINGS = armor("vanguard_leggings");
    public static final DeferredItem<Item> VANGUARD_BOOTS = armor("vanguard_boots");
    public static final DeferredItem<Item> WARLOCK_HELMET = armor("warlock_helmet");
    public static final DeferredItem<Item> WARLOCK_CHESTPLATE = armor("warlock_chestplate");
    public static final DeferredItem<Item> WARLOCK_LEGGINGS = armor("warlock_leggings");
    public static final DeferredItem<Item> WARLOCK_BOOTS = armor("warlock_boots");

    public static final List<DeferredItem<Item>> ARMOR = List.of(
            ASSASSIN_HELMET, ASSASSIN_CHESTPLATE, ASSASSIN_LEGGINGS, ASSASSIN_BOOTS, BESERKER_HELMET, BESERKER_CHESTPLATE, BESERKER_LEGGINGS, BESERKER_BOOTS,
            GLADIATOR_HELMET, GLADIATOR_CHESTPLATE, GLADIATOR_LEGGINGS, GLADIATOR_BOOTS, KNIGHT_HELMET, KNIGHT_CHESTPLATE, KNIGHT_LEGGINGS, KNIGHT_BOOTS,
            MARKSMAN_HELMET, MARKSMAN_CHESTPLATE, MARKSMAN_LEGGINGS, MARKSMAN_BOOTS, NOMAD_HELMET, NOMAD_CHESTPLATE, NOMAD_LEGGINGS, NOMAD_BOOTS,
            RANGER_HELMET, RANGER_CHESTPLATE, RANGER_LEGGINGS, RANGER_BOOTS, REAPER_HELMET, REAPER_CHESTPLATE, REAPER_LEGGINGS, REAPER_BOOTS,
            SAMURAI_HELMET, SAMURAI_CHESTPLATE, SAMURAI_LEGGINGS, SAMURAI_BOOTS, SPELLBLADE_HELMET, SPELLBLADE_CHESTPLATE, SPELLBLADE_LEGGINGS, SPELLBLADE_BOOTS,
            VANGUARD_HELMET, VANGUARD_CHESTPLATE, VANGUARD_LEGGINGS, VANGUARD_BOOTS, WARLOCK_HELMET, WARLOCK_CHESTPLATE, WARLOCK_LEGGINGS, WARLOCK_BOOTS
    );

    public static final DeferredItem<Item> ARCANE_ESSENCE = ITEMS.registerSimpleItem("arcane_essence");
    public static final DeferredItem<Item> DARK_ESSENCE = ITEMS.registerSimpleItem("dark_essence");
    public static final DeferredItem<Item> HARDENED_FLESH = ITEMS.registerSimpleItem("hardened_flesh");
    public static final DeferredItem<Item> OPAL = ITEMS.registerSimpleItem("opal");
    public static final DeferredItem<Item> RUBY = ITEMS.registerSimpleItem("ruby");
    public static final DeferredItem<Item> RUSTY_COIN = ITEMS.registerSimpleItem("rusty_coin");
    public static final DeferredItem<Item> SAPHIRE = ITEMS.registerSimpleItem("saphire");
    public static final DeferredItem<Item> SHATTERED_BONES = ITEMS.registerSimpleItem("shattered_bones");
    public static final DeferredItem<Item> SILK_SPOOL = ITEMS.registerSimpleItem("silk_spool");
    public static final DeferredItem<Item> SOLAR_SHARD = ITEMS.registerSimpleItem("solar_shard");
    public static final DeferredItem<Item> PRISMATIC_SHARD = ITEMS.registerSimpleItem("prismatic_shard");
    public static final DeferredItem<Item> PRISMATIC_CORE = ITEMS.registerSimpleItem("prismatic_core");
    public static final DeferredItem<Item> PRISMATIC_DIAMOND = ITEMS.registerSimpleItem("prismatic_diamond");
    public static final DeferredItem<Item> METAL_INGOT = ITEMS.registerSimpleItem("metal_ingot");
    public static final DeferredItem<Item> SCRAP_METAL = ITEMS.registerSimpleItem("scrap_metal");

    public static final List<DeferredItem<Item>> MATERIALS = List.of(ARCANE_ESSENCE, DARK_ESSENCE, HARDENED_FLESH, OPAL, RUBY, RUSTY_COIN, SAPHIRE, SHATTERED_BONES, SILK_SPOOL, SOLAR_SHARD, PRISMATIC_SHARD, PRISMATIC_CORE, PRISMATIC_DIAMOND, METAL_INGOT, SCRAP_METAL);

    public static final List<DeferredItem<? extends Item>> CONTENT = List.of(
            MANA_STEEL_SWORD, ELIXRITE_SWORD, ASTRITE_SWORD, LUNARIUM_SWORD, IGNITE_SWORD, IRIDIUM_SWORD, MYTHRIL_SWORD, ARCANIUM_SWORD, PRISMATIC_STEEL_SWORD,
            MANA_STEEL_PAXEL, ELIXRITE_PAXEL, ASTRITE_PAXEL, LUNARIUM_PAXEL, IGNITE_PAXEL, IRIDIUM_PAXEL, MYTHRIL_PAXEL, ARCANIUM_PAXEL, PRISMATIC_STEEL_PAXEL,
            MANA_STEEL_MAGNET, ELIXRITE_MAGNET, ASTRITE_MAGNET, LUNARIUM_MAGNET, IGNITE_MAGNET, IRIDIUM_MAGNET, MYTHRIL_MAGNET, ARCANIUM_MAGNET, PRISMATIC_STEEL_MAGNET,
            MANA_STEEL_INGOT, MANA_STEEL_SCRAP, ELIXRITE_INGOT, ELIXRITE_SCRAP, ASTRITE_INGOT, ASTRITE_SCRAP, LUNARIUM_INGOT, LUNARIUM_SCRAP, IGNIUM_INGOT, IGNIUM_SCRAP, IRIDIUM_INGOT, IRIDIUM_SCRAP, MYTHRIL_INGOT, MYTHRIL_SCRAP, ARCANIUM_INGOT, ARCANIUM_SCRAP, PRISMATIC_STEEL_INGOT, PRISMATIC_STEEL_SCRAP, MAGNETITE_INGOT, MAGNETITE_SCRAP
    );

    private static DeferredItem<com.revilodev.avarice.item.Pouch> pouch(String id, int capacity) {
        return ITEMS.registerItem(id, properties -> new com.revilodev.avarice.item.Pouch(properties, capacity), properties -> properties.stacksTo(1));
    }

    private static DeferredItem<BoosterPackItem> booster(String id, BoosterRarity rarity, Rarity itemRarity) {
        return ITEMS.registerItem(id, properties -> new BoosterPackItem(rarity, properties), properties -> properties.stacksTo(99).rarity(itemRarity));
    }

    private AvariceItems() { }

    private static DeferredItem<TierItem> sword(String id, double damage, double speed) {
        return combat(id, damage, speed, List.of());
    }

    private static DeferredItem<PaxelItem> paxel(String id, float damage, float speed, int slots, PaxelTier tier) {
        return ITEMS.register(id, key -> new PaxelItem(
                new Item.Properties().setId(ResourceKey.create(Registries.ITEM, key)),
                tier,
                damage,
                speed,
                List.of()
        ));
    }

    private static DeferredItem<TierItem> combat(String id, double damage, double speed, List<String> stats) {
        return ITEMS.register(id, key -> new TierItem(combatProperties(key, id, damage, speed), stats));
    }

    private static DeferredItem<MagnetItem> magnet(String id, int bonusRange, int pullSpeed, int slots) {
        return ITEMS.register(id, key -> new MagnetItem(new Item.Properties().setId(ResourceKey.create(Registries.ITEM, key)).stacksTo(1).component(net.revilodev.runic.registry.ModDataComponents.RUNE_SLOTS_CAPACITY.get(), slots), List.of(
                "Bonus range: +" + bonusRange,
                "Pull speed: " + pullSpeed,
                "Attraction range: " + (3 + bonusRange) + " blocks",
                "Attraction force: " + String.format(java.util.Locale.ROOT, "%.3f", 0.025 + pullSpeed * 0.03)
        ), bonusRange, pullSpeed));
    }

    private static DeferredItem<TierItem> metal(String id) {
        return ITEMS.register(id, key -> new TierItem(new Item.Properties().setId(ResourceKey.create(Registries.ITEM, key)).stacksTo(99), List.of()));
    }

    private static DeferredItem<Item> armor(String id) {
        return ITEMS.register(id, key -> new Item(new Item.Properties().setId(ResourceKey.create(Registries.ITEM, key))
                .humanoidArmor(ArmorMaterials.IRON, armorType(id))));
    }

    private static ArmorType armorType(String id) {
        if (id.endsWith("_helmet")) return ArmorType.HELMET;
        if (id.endsWith("_chestplate")) return ArmorType.CHESTPLATE;
        if (id.endsWith("_leggings")) return ArmorType.LEGGINGS;
        if (id.endsWith("_boots")) return ArmorType.BOOTS;
        throw new IllegalArgumentException("Unknown armor slot: " + id);
    }

    private static Item.Properties combatProperties(Identifier id, String name, double damage, double speed) {
        ItemAttributeModifiers attributes = ItemAttributeModifiers.builder()
                .add(Attributes.ATTACK_DAMAGE, new AttributeModifier(Identifier.fromNamespaceAndPath(Avarice.MODID, name + "_damage"), damage - 1.0, AttributeModifier.Operation.ADD_VALUE), EquipmentSlotGroup.MAINHAND)
                .add(Attributes.ATTACK_SPEED, new AttributeModifier(Identifier.fromNamespaceAndPath(Avarice.MODID, name + "_speed"), speed, AttributeModifier.Operation.ADD_VALUE), EquipmentSlotGroup.MAINHAND)
                .build();
        return new Item.Properties().setId(ResourceKey.create(Registries.ITEM, id)).stacksTo(1).attributes(attributes);
    }
}

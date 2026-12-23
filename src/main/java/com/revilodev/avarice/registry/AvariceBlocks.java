package com.revilodev.avarice.registry;

import com.revilodev.avarice.Avarice;
import com.revilodev.avarice.world.block.DungeonGatewayBlock;
import net.minecraft.world.level.block.BarrierBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class AvariceBlocks {
    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(Avarice.MODID);
    public static final java.util.Map<String, DeferredBlock<com.revilodev.avarice.workshop.StationBlock>> STATIONS = stations();
    private static java.util.Map<String, DeferredBlock<com.revilodev.avarice.workshop.StationBlock>> stations() {
        var result = new java.util.LinkedHashMap<String, DeferredBlock<com.revilodev.avarice.workshop.StationBlock>>();
        var names = java.util.List.of("enchanter", "inscription_table", "upgrade_station", "forge");
        for (int i = 0; i < names.size(); i++) {
            int kind = i;
            result.put(names.get(i), BLOCKS.registerBlock(names.get(i), properties -> new com.revilodev.avarice.workshop.StationBlock(properties, kind), properties -> properties.strength(3.5F).sound(SoundType.METAL)));
        }
        return java.util.Collections.unmodifiableMap(result);
    }
    public static final java.util.Map<String, DeferredBlock<Block>> DECOR = decor();
    private static java.util.Map<String, DeferredBlock<Block>> decor() {
        var blocks = new java.util.LinkedHashMap<String, DeferredBlock<Block>>();
        for (String id : java.util.List.of("chestnut_panel", "chestnut_planks", "mahogany_panel", "mahogany_planks", "timber_panel", "timber_planks", "willow_panel", "willow_planks", "polished_grimstone", "grimstone_tiles_cracked", "grimstone_tiles", "grimstone_tile_cracked", "grimstone_tile", "grimstone_bricks_cracked", "grimstone_bricks", "grimstone")) {
            boolean wood = id.endsWith("_panel") || id.endsWith("_planks");
            var base = BLOCKS.registerBlock(id, Block::new, properties -> properties.strength(wood ? 2F : 1.5F).sound(wood ? SoundType.WOOD : SoundType.STONE));
            blocks.put(id, base);
            blocks.put(id + "_stairs", BLOCKS.registerBlock(id + "_stairs", properties -> new net.minecraft.world.level.block.StairBlock(base.get().defaultBlockState(), properties), properties -> properties.strength(wood ? 2F : 1.5F).sound(wood ? SoundType.WOOD : SoundType.STONE)));
            blocks.put(id + "_slab", BLOCKS.registerBlock(id + "_slab", net.minecraft.world.level.block.SlabBlock::new, properties -> properties.strength(wood ? 2F : 1.5F).sound(wood ? SoundType.WOOD : SoundType.STONE)));
            if (!wood) blocks.put(id + "_wall", BLOCKS.registerBlock(id + "_wall", net.minecraft.world.level.block.WallBlock::new, properties -> properties.strength(1.5F).sound(SoundType.STONE)));
        }
        for (String color : java.util.List.of("red", "brown", "old_red", "old_brown")) {
            String id = color + "_carpet_stairs";
            blocks.put(id, BLOCKS.registerBlock(id, properties -> new net.minecraft.world.level.block.StairBlock(blocks.get("grimstone_bricks").get().defaultBlockState(), properties), properties -> properties.strength(1.5F).sound(SoundType.WOOL)));
        }
        BLOCKS.addAlias(net.minecraft.resources.Identifier.parse("avarice:test_crafter"), net.minecraft.resources.Identifier.parse("minecraft:crafting_table"));
        return java.util.Collections.unmodifiableMap(blocks);
    }
    public static final java.util.Map<String, DeferredBlock<com.revilodev.avarice.world.block.ConnectedCarpet>> CARPETS = java.util.Map.of(
            "red", carpet("red_carpet"), "old_red", carpet("old_red_carpet"),
            "brown", carpet("brown_carpet"), "old_brown", carpet("old_brown_carpet"));
    private static DeferredBlock<com.revilodev.avarice.world.block.ConnectedCarpet> carpet(String id) {
        return BLOCKS.registerBlock(id, com.revilodev.avarice.world.block.ConnectedCarpet::new, properties -> properties.strength(.1F).sound(SoundType.WOOL).noOcclusion());
    }
    public static final DeferredBlock<com.revilodev.avarice.world.block.ArchiveShelf> BOOKSHELF = BLOCKS.registerBlock("archive_bookshelf", com.revilodev.avarice.world.block.ArchiveShelf::new, properties -> properties.strength(1.5F).sound(SoundType.WOOD));
    public static final DeferredBlock<DungeonGatewayBlock> DUNGEON_GATEWAY = BLOCKS.registerBlock(
            "dungeon_gateway",
            DungeonGatewayBlock::new,
            properties -> properties.strength(-1.0F, 3_600_000.0F).lightLevel(state -> 15).sound(SoundType.AMETHYST).noLootTable()
    );
    public static final DeferredBlock<com.revilodev.avarice.world.block.CoinPileBlock> COIN_PILE = BLOCKS.registerBlock(
            "coin_pile", com.revilodev.avarice.world.block.CoinPileBlock::new,
            properties -> properties.strength(0.2F).sound(SoundType.METAL).noLootTable().noOcclusion());
    public static final DeferredBlock<com.revilodev.avarice.world.block.KnowledgeBookBlock> KNOWLEDGE_BOOK_BLOCK = BLOCKS.registerBlock(
            "knowledge_book_block", com.revilodev.avarice.world.block.KnowledgeBookBlock::new,
            properties -> properties.strength(0.5F).sound(SoundType.WOOD).noLootTable().noOcclusion());
    public static final DeferredBlock<com.revilodev.avarice.world.block.LootCrateBlock> LOOT_CRATE = BLOCKS.registerBlock(
            "loot_crate", com.revilodev.avarice.world.block.LootCrateBlock::new,
            properties -> properties.strength(1.5F).sound(SoundType.WOOD).noLootTable().noOcclusion());
    public static final DeferredBlock<com.revilodev.avarice.world.block.DungeonExitBlock> DUNGEON_EXIT = BLOCKS.registerBlock(
            "dungeon_exit", com.revilodev.avarice.world.block.DungeonExitBlock::new,
            properties -> properties.strength(-1.0F, 3_600_000.0F).lightLevel(state -> 12).sound(SoundType.AMETHYST).noLootTable());
    public static final DeferredBlock<com.revilodev.avarice.world.block.NextFloorBlock> NEXT_FLOOR = BLOCKS.registerBlock(
            "next_floor", com.revilodev.avarice.world.block.NextFloorBlock::new,
            properties -> properties.strength(-1.0F, 3_600_000.0F).lightLevel(state -> 12).sound(SoundType.AMETHYST).noLootTable());

    public static final DeferredBlock<com.revilodev.avarice.world.block.StashBlock> STASH = BLOCKS.registerBlock(
            "stash", com.revilodev.avarice.world.block.StashBlock::new,
            properties -> properties.strength(-1.0F, 3_600_000.0F).noLootTable());

    public static final DeferredBlock<com.revilodev.avarice.world.block.PortalBlock> EARLY_EXIT = BLOCKS.registerBlock("early_dungeon_exit",
            properties -> new com.revilodev.avarice.world.block.PortalBlock(com.revilodev.avarice.world.block.PortalBlock.Kind.BAIL, properties),
            properties -> properties.strength(-1F, 3_600_000F).lightLevel(state -> 12).noLootTable());

    public static final DeferredBlock<com.revilodev.avarice.world.block.ArchiveBlock> ARCHIVE = BLOCKS.registerBlock(
            "archive", com.revilodev.avarice.world.block.ArchiveBlock::new,
            properties -> properties.strength(-1.0F, 3_600_000.0F).noLootTable());

    public static final DeferredBlock<com.revilodev.avarice.world.block.DaylightGenerator> DAYLIGHT = BLOCKS.registerBlock(
            "daylight_generator", com.revilodev.avarice.world.block.DaylightGenerator::new,
            properties -> properties.strength(3.5F).sound(SoundType.METAL).lightLevel(state -> 8));
    public static final DeferredBlock<com.revilodev.avarice.world.block.SacrificeAltar> SACRIFICE = BLOCKS.registerBlock(
            "sacrifice_altar", com.revilodev.avarice.world.block.SacrificeAltar::new,
            properties -> properties.strength(3.5F).sound(SoundType.STONE));
    public static final DeferredBlock<com.revilodev.avarice.world.block.SummoningAltar> SUMMONING_ALTAR = BLOCKS.registerBlock(
            "summoning_altar", com.revilodev.avarice.world.block.SummoningAltar::new,
            properties -> properties.strength(-1F, 3600000F).sound(SoundType.AMETHYST).lightLevel(state -> 8).noLootTable());


    public static final DeferredBlock<com.revilodev.avarice.world.block.RoomControllerBlock> MINI_CONTROLLER = BLOCKS.registerBlock("mini_controller", com.revilodev.avarice.world.block.RoomControllerBlock::new, properties -> properties.strength(2.0F).sound(SoundType.METAL));
    public static final DeferredBlock<com.revilodev.avarice.world.block.RoomControllerBlock> ROOM_CONTROLLER = BLOCKS.registerBlock(
            "room_controller", com.revilodev.avarice.world.block.RoomControllerBlock::new,
            properties -> properties.strength(2.0F).sound(SoundType.METAL));

    public static final DeferredBlock<com.revilodev.avarice.world.block.RoomMarkerBlock> ROOM_MARKER = BLOCKS.registerBlock(
            "room_marker", com.revilodev.avarice.world.block.RoomMarkerBlock::new,
            properties -> properties.strength(0.5F).sound(SoundType.WOOD));
    public static final DeferredBlock<BarrierBlock> DUNGEON_SPACE = BLOCKS.registerBlock(
            "dungeon_space", BarrierBlock::new,
            properties -> properties.strength(-1.0F, 3_600_000.0F).noLootTable());

    private AvariceBlocks() { }
}

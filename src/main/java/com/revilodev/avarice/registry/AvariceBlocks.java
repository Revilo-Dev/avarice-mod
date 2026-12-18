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
    public static final DeferredBlock<DungeonGatewayBlock> DUNGEON_GATEWAY = BLOCKS.registerBlock(
            "dungeon_gateway",
            DungeonGatewayBlock::new,
            properties -> properties.strength(-1.0F, 3_600_000.0F).lightLevel(state -> 12).sound(SoundType.AMETHYST).noLootTable()
    );
    public static final DeferredBlock<com.revilodev.avarice.world.block.CoinPileBlock> COIN_PILE = BLOCKS.registerBlock(
            "coin_pile", com.revilodev.avarice.world.block.CoinPileBlock::new,
            properties -> properties.strength(0.2F).sound(SoundType.METAL).noLootTable().noOcclusion());
    public static final DeferredBlock<com.revilodev.avarice.world.block.KnowledgeBookBlock> KNOWLEDGE_BOOK_BLOCK = BLOCKS.registerBlock(
            "knowledge_book_block", com.revilodev.avarice.world.block.KnowledgeBookBlock::new,
            properties -> properties.strength(0.5F).sound(SoundType.WOOD).noLootTable().noOcclusion());
    public static final DeferredBlock<com.revilodev.avarice.world.block.LootCrateBlock> LOOT_CRATE = BLOCKS.registerBlock(
            "loot_crate", com.revilodev.avarice.world.block.LootCrateBlock::new,
            properties -> properties.strength(1.5F).sound(SoundType.WOOD).noLootTable());
    public static final DeferredBlock<com.revilodev.avarice.world.block.DungeonExitBlock> DUNGEON_EXIT = BLOCKS.registerBlock(
            "dungeon_exit", com.revilodev.avarice.world.block.DungeonExitBlock::new,
            properties -> properties.strength(-1.0F, 3_600_000.0F).lightLevel(state -> 12).sound(SoundType.AMETHYST).noLootTable());
    public static final DeferredBlock<com.revilodev.avarice.world.block.NextFloorBlock> NEXT_FLOOR = BLOCKS.registerBlock(
            "next_floor", com.revilodev.avarice.world.block.NextFloorBlock::new,
            properties -> properties.strength(-1.0F, 3_600_000.0F).lightLevel(state -> 12).sound(SoundType.AMETHYST).noLootTable());

    public static final DeferredBlock<com.revilodev.avarice.world.block.StashBlock> STASH = BLOCKS.registerBlock(
            "stash", com.revilodev.avarice.world.block.StashBlock::new,
            properties -> properties.strength(-1.0F, 3_600_000.0F).noLootTable());

    public static final DeferredBlock<com.revilodev.avarice.world.block.ArchiveBlock> ARCHIVE = BLOCKS.registerBlock(
            "archive", com.revilodev.avarice.world.block.ArchiveBlock::new,
            properties -> properties.strength(-1.0F, 3_600_000.0F).noLootTable());

    public static final DeferredBlock<com.revilodev.avarice.world.block.DaylightGenerator> DAYLIGHT = BLOCKS.registerBlock(
            "daylight_generator", com.revilodev.avarice.world.block.DaylightGenerator::new,
            properties -> properties.strength(3.5F).sound(SoundType.METAL).lightLevel(state -> 8));
    public static final DeferredBlock<com.revilodev.avarice.world.block.SacrificeAltar> SACRIFICE = BLOCKS.registerBlock(
            "sacrifice_altar", com.revilodev.avarice.world.block.SacrificeAltar::new,
            properties -> properties.strength(3.5F).sound(SoundType.STONE));

    public static final DeferredBlock<com.revilodev.avarice.world.block.TestCrafterBlock> TEST_CRAFTER = BLOCKS.registerBlock(
            "test_crafter", com.revilodev.avarice.world.block.TestCrafterBlock::new,
            properties -> properties.strength(2.0F).sound(SoundType.METAL));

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

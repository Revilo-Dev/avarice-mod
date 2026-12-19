package com.revilodev.avarice.room;

import com.revilodev.avarice.registry.AvariceBlocks;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

public final class LootChecks {
    private LootChecks() { }
    private static void require(boolean value, String message) { if (!value) throw new IllegalStateException(message); }

    public static void check(GameTestHelper helper) {
        var level = helper.getLevel();
        String previousDevTools = System.getProperty("avarice.devtools");
        try {
            System.setProperty("avarice.devtools", "true");
            var dispatcher = new com.mojang.brigadier.CommandDispatcher<net.minecraft.commands.CommandSourceStack>();
            var context = net.minecraft.commands.CommandBuildContext.simple(level.registryAccess(), net.minecraft.world.flag.FeatureFlags.DEFAULT_FLAGS);
            com.revilodev.avarice.world.AvariceServerEvents.registerCommands(new net.neoforged.neoforge.event.RegisterCommandsEvent(
                    dispatcher, net.minecraft.commands.Commands.CommandSelection.ALL, context));
            int result = dispatcher.execute("avarice dev structure doorways set 1 minecraft:glass", level.getServer().createCommandSourceStack());
            require(result == 1 && Doorways.get(level.getServer()).block("1", null).is(Blocks.GLASS), "numeric floor doorway command failed");
        } catch (com.mojang.brigadier.exceptions.CommandSyntaxException error) {
            throw new IllegalStateException("doorway command did not parse", error);
        } finally {
            if (previousDevTools == null) System.clearProperty("avarice.devtools");
            else System.setProperty("avarice.devtools", previousDevTools);
        }
        var doorways = Doorways.get(level.getServer());
        doorways.set("check_floor", Blocks.GLASS.defaultBlockState());
        require(doorways.block("check_floor", Blocks.STONE.defaultBlockState()).is(Blocks.GLASS), "doorway override was lost");
        require(doorways.block("other_floor", Blocks.STONE.defaultBlockState()).is(Blocks.STONE), "doorway override leaked between floors");
        var facingPlayer = helper.makeMockServerPlayer(net.minecraft.world.level.GameType.CREATIVE);
        facingPlayer.setYRot(90);
        var markerPos = helper.absolutePos(new BlockPos(0, 3, 12));
        var markerState = AvariceBlocks.ROOM_MARKER.get().defaultBlockState();
        level.setBlock(markerPos, markerState, Block.UPDATE_ALL);
        AvariceBlocks.ROOM_MARKER.get().setPlacedBy(level, markerPos, markerState, facingPlayer,
                new net.minecraft.world.item.ItemStack(com.revilodev.avarice.registry.AvariceItems.ROOM_MARKER.get()));
        require(level.getBlockEntity(markerPos) instanceof com.revilodev.avarice.world.block.RoomEditData edit
                && edit.marker().facing().equals("west"), "door marker did not detect placement direction");
        var origin = helper.absolutePos(new BlockPos(0, 5, 16));
        for (int x = 0; x < 13; x++) for (int z = 0; z < 13; z++)
            level.setBlock(origin.offset(x, 0, z), Blocks.STONE.defaultBlockState(), Block.UPDATE_CLIENTS);
        level.getRandom().setSeed(8295L);
        int books = 0;
        for (int trial = 0; trial < 128; trial++) {
            clear(level, origin);
            spawn(level, origin, "any");
            var crates = new ArrayList<BlockPos>();
            var fragments = new ArrayList<BlockPos>();
            for (int x = 0; x < 13; x++) for (int z = 0; z < 13; z++) {
                var pos = origin.offset(x, 1, z);
                var state = level.getBlockState(pos);
                if (state.is(AvariceBlocks.LOOT_CRATE.get())) crates.add(pos);
                if (state.is(AvariceBlocks.KNOWLEDGE_BOOK_BLOCK.get())) fragments.add(pos);
            }
            require(!crates.isEmpty(), "any patch lost its crates");
            for (var book : fragments)
                require(crates.stream().anyMatch(crate -> crate.distSqr(book) <= 9), "knowledge book spawned away from crates");
            books += fragments.size();
        }
        require(books > 0, "any patches never spawned knowledge books");
        clear(level, origin);
        spawn(level, origin, LootSpawn.BOOKS);
        int dedicated = 0;
        for (int x = 0; x < 13; x++) for (int z = 0; z < 13; z++) {
            var state = level.getBlockState(origin.offset(x, 1, z));
            require(!state.is(AvariceBlocks.LOOT_CRATE.get()), "dedicated book patch spawned crates");
            if (state.is(AvariceBlocks.KNOWLEDGE_BOOK_BLOCK.get())) dedicated++;
        }
        require(dedicated > 0, "dedicated knowledge category spawned no books");
        com.revilodev.avarice.Avarice.LOGGER.info("loot checks passed any companions and dedicated knowledge patches");
    }

    private static void clear(ServerLevel level, BlockPos origin) {
        for (int x = 0; x < 13; x++) for (int z = 0; z < 13; z++)
            level.setBlock(origin.offset(x, 1, z), Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_SUPPRESS_DROPS);
    }

    private static void spawn(ServerLevel level, BlockPos origin, String category) {
        var marker = new RoomMarker(RoomMarkerType.LOOT_SPAWN, 6, 1, 6, "north", "", "", 1, 1, 3, 100, category);
        var definition = new RoomDefinition(1, "loot-check", RoomType.ROOM, 13, 3, 13, 0, 0, 0,
                List.of("minecraft:air"), List.of(marker), List.of(RoomRotation.NONE), List.of(), 1);
        var placement = new RoomPlacement(new RoomSnapshot(definition, List.of()), origin, RoomRotation.NONE);
        var step = RoomAssembler.runtimeMarkers(level, List.of(placement), new FloorLayout(List.of(placement), List.of()), 42, "loot_check");
        int steps = 0;
        while (!step.advance()) require(++steps < 100, "loot patch did not finish");
    }
}

package com.revilodev.avarice.dungeon;

import com.revilodev.avarice.room.*;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.Blocks;

public final class EnclosureChecks {
    private EnclosureChecks() { }
    private static void require(boolean value, String message) { if (!value) throw new IllegalStateException(message); }
    public static void check(GameTestHelper helper) {
        var level = helper.getLevel();
        var origin = helper.absolutePos(BlockPos.ZERO).offset(0, 1, 0);
        var east = new RoomMarker(RoomMarkerType.CONNECTION, 2, 1, 2, "east", "", "door", 3, 2);
        var west = new RoomMarker(RoomMarkerType.CONNECTION, 0, 1, 2, "west", "", "door", 3, 2);
        var definition = new RoomDefinition(1, "enclosure", RoomType.ROOM, 3, 4, 5, 0, 0, 0, List.of("minecraft:air"), List.of(east), List.of(RoomRotation.NONE), List.of(), 1);
        var secondDefinition = new RoomDefinition(1, "second", RoomType.ROOM, 3, 4, 5, 0, 0, 0, List.of("minecraft:air"), List.of(west), List.of(RoomRotation.NONE), List.of(), 1);
        var first = new RoomPlacement(new RoomSnapshot(definition, List.of()), origin, RoomRotation.NONE);
        var second = new RoomPlacement(new RoomSnapshot(secondDefinition, List.of()), origin.offset(8, 0, 0), RoomRotation.NONE);
        var path = java.util.stream.IntStream.rangeClosed(2, 8).mapToObj(x -> origin.offset(x, 1, 2)).toList();
        var enclosure = new Bedrock(List.of(first, second), List.of(new RoomLink(first, second, path)));
        for (long i = 0; i < enclosure.bounds().volume(); i++) level.setBlock(enclosure.bounds().at(i), Blocks.AIR.defaultBlockState(), 3);
        var decoration = origin.offset(1, 0, 1);
        level.setBlock(decoration, Blocks.STONE.defaultBlockState(), 3);
        var step = enclosure.place(level);
        while (!step.advance()) { }
        require(level.getBlockState(origin.offset(1, 1, 2)).isAir(), "bedrock filled a structure interior");
        require(level.getBlockState(decoration).is(Blocks.STONE), "bedrock replaced a structure block");
        require(level.getBlockState(origin.offset(5, 1, 2)).isAir(), "bedrock blocked a doorway passage");
        require(level.getBlockState(origin.offset(5, 1, 0)).is(Blocks.BEDROCK), "space outside structures was not filled");
        require(level.getBlockState(enclosure.bounds().min()).is(Blocks.BEDROCK), "outer shell was not closed");
        var carpet = net.minecraft.core.registries.BuiltInRegistries.BLOCK.getValue(net.minecraft.resources.Identifier.parse("minecraft:white_carpet"));
        level.setBlock(decoration.above(), carpet.defaultBlockState(), 3);
        var torch = origin.offset(1, 1, 3);
        level.setBlock(torch.below(), Blocks.STONE.defaultBlockState(), 3);
        level.setBlock(torch, Blocks.TORCH.defaultBlockState(), 3);
        var builder = new FloorBuilder(); var run = UUID.randomUUID();
        final Map<String, Object>[] stored = new Map[1];
        try {
            var dataMethod = FloorBuilder.class.getDeclaredMethod("data", net.minecraft.server.level.ServerLevel.class); dataMethod.setAccessible(true);
            var data = dataMethod.invoke(null, level);
            var field = data.getClass().getDeclaredField("floors"); field.setAccessible(true);
            var floors = (Map<String, Object>)field.get(data);
            stored[0] = floors;
            var boxType = Class.forName(FloorBuilder.class.getName() + "$Box");
            var box = boxType.getDeclaredMethod("enclosure", Selection.class); box.setAccessible(true);
            var stateType = Class.forName(FloorBuilder.class.getName() + "$State");
            var state = stateType.getDeclaredConstructor(UUID.class, List.class, boolean.class, List.class); state.setAccessible(true);
            floors.put("0/1", state.newInstance(run, List.of(box.invoke(null, enclosure.bounds())), true, List.of()));
            require(FloorBuilder.mapRooms(level, run, 1).isEmpty(), "bedrock enclosure appeared as a map room");
            builder.reset(level, new DungeonArea(0));
            require(!builder.ready(level, new DungeonArea(0), 1, run), "reset floor remained enterable while clearing");
            floors.put("0/1", state.newInstance(run, List.of(box.invoke(null, enclosure.bounds())), false, List.of()));
        } catch (ReflectiveOperationException error) { throw new IllegalStateException(error); }
        helper.runAfterDelay(20, () -> {
            for (long i = 0; i < enclosure.bounds().volume(); i++) require(level.getBlockState(enclosure.bounds().at(i)).isAir(), "reset left structure or bedrock blocks behind");
            require(builder.isGenerated(level, decoration), "old reset deleted metadata for a newly preparing floor");
            stored[0].remove("0/1");
            require(!builder.isGenerated(level, decoration), "removed floor retained stale enclosure bounds");
            helper.succeed();
        });
    }
}

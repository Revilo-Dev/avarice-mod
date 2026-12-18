package com.revilodev.avarice.room;

import static org.junit.jupiter.api.Assertions.*;
import java.util.List;
import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;

final class MiniStructuresTest {
    @Test void selectorsFilterMiniStructuresAndExpandAtPoiOrigin() {
        var mini = new RoomDefinition(1, "test-mini-01", RoomType.MINI_STRUCTURE, 2, 2, 2, 0, 0, 0,
                List.of("minecraft:air"), List.of(), List.of(RoomRotation.NONE), List.of("shrines"), 1).named("test", "mini", "01");
        assertTrue(MiniStructures.matches(mini, "structure:any"));
        assertTrue(MiniStructures.matches(mini, "structure:group:shrines"));
        assertTrue(MiniStructures.matches(mini, "structure:mini/test-mini-01"));
        assertFalse(MiniStructures.matches(mini, "structure:group:treasure"));
        var marker = new RoomMarker(RoomMarkerType.POINT_OF_INTEREST, 1, 1, 1, "north", "structure:any", "", 1, 1);
        var parent = new RoomDefinition(1, "parent", RoomType.ROOM, 4, 4, 4, 0, 0, 0,
                List.of("minecraft:air"), List.of(marker), List.of(RoomRotation.NONE), List.of(), 1).named("test", "parent", "01");
        var snapshot = new RoomSnapshot(parent, List.of());
        var placement = new RoomPlacement(snapshot, BlockPos.ZERO, RoomRotation.NONE);
        var result = RoomAssembler.expand(new FloorLayout(List.of(placement), List.of()),
                List.of(snapshot, new RoomSnapshot(mini, List.of())), new Selection(BlockPos.ZERO, new BlockPos(10, 10, 10)));
        assertEquals(2, result.size());
        assertEquals(new BlockPos(1, 1, 1), result.getLast().origin());
        assertThrows(IllegalArgumentException.class, () -> RoomAssembler.expand(new FloorLayout(List.of(placement), List.of()),
                List.of(snapshot), new Selection(BlockPos.ZERO, new BlockPos(10, 10, 10))));
    }
    @Test void bundledBookRoomParsesWithCurrentMarkerConstructor() throws Exception {
        var file = java.nio.file.Path.of(System.getProperty("avarice.projectDir"), "src/main/resources/data/avarice/structures/common/archive-room-03.json");
        try (var reader = java.nio.file.Files.newBufferedReader(file)) {
            var room = RoomStore.readJson(reader);
            assertTrue(room.definition().markers().stream().anyMatch(marker -> marker.lootType().equals(LootSpawn.BOOKS)));
        }
    }
}

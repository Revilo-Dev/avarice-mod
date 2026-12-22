package com.revilodev.avarice.room;

import com.revilodev.avarice.dungeon.FloorKeys;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class KeyLayoutTest {
    @Test void unmarkedDoorsStayUnlockedAndTreasureRoomsRemainLeaves() throws Exception {
        var rooms = new java.util.ArrayList<RoomSnapshot>();
        var root = Path.of(System.getProperty("avarice.projectDir"), "src/main/resources/data/avarice/structures");
        try (var files = Files.walk(root)) {
            for (var file : files.filter(Files::isRegularFile).sorted().toList()) try (var reader = Files.newBufferedReader(file)) { rooms.add(RoomStore.readJson(reader)); }
        }
        var rules = new RoomRules("archive", List.of(RoomType.ENTRY_ROOM, RoomType.EXIT_ROOM), 10000, 18, 1.25, 3, 2);
        var bounds = new Selection(new BlockPos(-160, -48, -160), new BlockPos(160, 200, 160));
        for (int seed = 0; seed < 16; seed++) {
            var layout = RoomAssembler.plan(rooms, rules, BlockPos.ZERO, seed, bounds, 1);
            var plan = FloorKeys.plan(layout, layout.rooms());
            assertEquals(0, plan.locks().size());
            assertFalse(plan.fallback().isEmpty());
            for (var room : layout.rooms()) if (room.room().definition().type() == RoomType.TREASURE_ROOM) {
                assertEquals(1, layout.links().stream().filter(link -> link.from().equals(room) || link.to().equals(room)).count());
                assertFalse(plan.accessible().contains(room));
            }
            for (var pos : plan.fallback()) assertTrue(plan.accessible().stream().anyMatch(room -> room.contains(pos)));
            assertTrue(plan.locks().stream().allMatch(lock -> !lock.cells().isEmpty()));
        }
    }
    @Test void keyAssignmentIsPredeterminedAndConservesEnoughKeysWithFewCrates() {
        var sites = List.of(11L, 22L, 33L);
        assertEquals(FloorKeys.distribute(sites, 7, 482), FloorKeys.distribute(List.of(33L, 11L, 22L), 7, 482));
        assertEquals(7, FloorKeys.distribute(sites, 7, 482).values().stream().mapToInt(Integer::intValue).sum());
        assertEquals(java.util.Map.of(11L, 5), FloorKeys.distribute(List.of(11L), 5, 1));
        assertThrows(IllegalArgumentException.class, () -> FloorKeys.distribute(List.of(), 1, 1));
    }
    @Test void treasureIsAnAcceptedLootMarkerType() {
        var marker = new RoomMarker(RoomMarkerType.LOOT_SPAWN, 1, 1, 1, "north", "", "", 1, 1, 3, 100, "treasure");
        assertEquals("treasure", LootSpawn.roll(marker, net.minecraft.util.RandomSource.create(1)).category());
    }
}

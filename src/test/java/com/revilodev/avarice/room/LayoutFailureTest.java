package com.revilodev.avarice.room;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class LayoutFailureTest {
    private static final Selection BOUNDS = new Selection(new BlockPos(-160, -48, -160), new BlockPos(160, 200, 160));
    private static final RoomRules RULES = new RoomRules("archive", List.of(RoomType.ENTRY_ROOM, RoomType.EXIT_ROOM), 100, 18, 1.25, 1, 2);

    @Test void singleDoorBossNamesTheStructureAndRequiredFixBeforeSearching() {
        var failure = assertThrows(LayoutFailure.class, () -> RoomAssembler.plan(rooms(true, "floor_one"), RULES, BlockPos.ZERO, 57, BOUNDS, 1));
        assertTrue(failure.getMessage().contains("boss/archive-boss-01"));
        assertTrue(failure.report().contains("seed=57"));
        assertTrue(failure.report().contains("add a second connection marker"));
        assertTrue(failure.report().contains("(3,1,0) north"));
        assertTrue(failure.report().contains("opening=3x4"));
        assertFalse(failure.report().contains("budget exhausted"));
    }

    @Test void failedExitRetainsDeepestBlockAndConnectionMismatch() {
        var failure = assertThrows(LayoutFailure.class, () -> RoomAssembler.plan(rooms(false, "incompatible_exit"), RULES, BlockPos.ZERO, 11, BOUNDS, 1));
        assertTrue(failure.report().contains("blocked pool 17 (EXIT_ROOM)"), failure.report());
        assertTrue(failure.report().contains("candidate exit/archive-exit-01"));
        assertTrue(failure.report().contains("connection id mismatch"));
        assertTrue(failure.report().contains("occupied"));
        assertTrue(failure.report().contains("normalized=forgotten_archives_1"));
    }

    @Test void correctedBossGeneratesWithoutOverlapsOrReusedDoorways() {
        for (int seed = 0; seed < 8; seed++) {
            var layout = RoomAssembler.plan(rooms(false, "floor_one"), RULES, BlockPos.ZERO, seed, BOUNDS, 1);
            assertEquals(18, layout.rooms().size());
            var doors = new java.util.HashMap<RoomPlacement, java.util.Set<BlockPos>>();
            for (var link : layout.links()) {
                assertTrue(doors.computeIfAbsent(link.from(), ignored -> new java.util.HashSet<>()).add(link.path().getFirst()));
                assertTrue(doors.computeIfAbsent(link.to(), ignored -> new java.util.HashSet<>()).add(link.path().getLast()));
            }
            for (int a = 0; a < layout.rooms().size(); a++) for (int b = a + 1; b < layout.rooms().size(); b++)
                assertFalse(RoomAssembler.overlaps(layout.rooms().get(a), layout.rooms().get(b)));
        }
    }

    private static List<RoomSnapshot> rooms(boolean singleBossDoor, String exitId) {
        return List.of(room(RoomType.ENTRY_ROOM, "entry", false, "floor_one"),
                room(RoomType.ROOM, "common", false, "floor_one"), room(RoomType.TREASURE_ROOM, "treasure", false, "floor_one"),
                room(RoomType.BOSS_ROOM, "boss", singleBossDoor, "floor_one"), room(RoomType.EXIT_ROOM, "exit", false, exitId));
    }

    private static RoomSnapshot room(RoomType type, String name, boolean singleDoor, String id) {
        var doors = new ArrayList<RoomMarker>();
        doors.add(new RoomMarker(RoomMarkerType.CONNECTION, 3, 1, 0, "north", "", id, 3, 4));
        if (!singleDoor) {
            doors.add(new RoomMarker(RoomMarkerType.CONNECTION, 3, 1, 6, "south", "", id, 3, 4));
            doors.add(new RoomMarker(RoomMarkerType.CONNECTION, 0, 1, 3, "west", "", id, 3, 4));
            doors.add(new RoomMarker(RoomMarkerType.CONNECTION, 6, 1, 3, "east", "", id, 3, 4));
        }
        var definition = new RoomDefinition(1, "unused", type, 7, 6, 7, 3, 1, 3,
                List.of("minecraft:stone"), doors, List.of(RoomRotation.NONE), List.of(), 1).named("archive", name, "01");
        return new RoomSnapshot(definition, List.of());
    }
}

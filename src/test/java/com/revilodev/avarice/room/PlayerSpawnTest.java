package com.revilodev.avarice.room;

import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class PlayerSpawnTest {
    private static final RoomMarker PLAYER = new RoomMarker(RoomMarkerType.MOB_SPAWN, 4, 1, 4, "north", RoomMarker.PLAYER, "", 1, 1);

    static RoomSnapshot entry(RoomRotation rotation) { return room(RoomType.ENTRY_ROOM, List.of(PLAYER), List.of(rotation)); }

    private static RoomSnapshot room(RoomType type, List<RoomMarker> markers, List<RoomRotation> rotations) {
        var all = new ArrayList<>(markers);
        all.add(new RoomMarker(RoomMarkerType.CONNECTION, 0, 1, 3, "west", "", "door", 1, 2));
        all.add(new RoomMarker(RoomMarkerType.CONNECTION, 6, 1, 3, "east", "", "door", 1, 2));
        all.add(new RoomMarker(RoomMarkerType.CONNECTION, 3, 1, 0, "north", "", "door", 1, 2));
        all.add(new RoomMarker(RoomMarkerType.CONNECTION, 3, 1, 6, "south", "", "door", 1, 2));
        return new RoomSnapshot(new RoomDefinition(1, "test", type, 7, 5, 7, 3, 1, 3,
                List.of("minecraft:air"), all, rotations, List.of(), 1).named("test", type.id(), "01"), List.of());
    }

    @Test void bothPlannersAlignRotatedPlayerMarkersToTheTeleportDestination() {
        var target = new BlockPos(30, 10, 40);
        var bounds = new Selection(target.offset(-20, -5, -20), target.offset(20, 20, 20));
        var rotations = List.of(RoomRotation.values());
        var rules = new RoomRules("test", List.of(RoomType.ENTRY_ROOM, RoomType.ROOM, RoomType.EXIT_ROOM), 1000, 3, 1, 1, 0);
        for (var rotation : rotations) {
            var rooms = List.of(entry(rotation), room(RoomType.ROOM, List.of(), rotations),
                    room(RoomType.TREASURE_ROOM, List.of(), rotations), room(RoomType.EXIT_ROOM, List.of(), rotations));
            for (var layout : List.of(RoomAssembler.plan(rooms, rules, target, 18, bounds), RoomAssembler.plan(rooms, rules, target, 18, bounds, 1))) {
                var entry = layout.rooms().getFirst();
                assertEquals(target, entry.at(PLAYER));
                assertNotEquals(target, entry.at(3, 1, 3));
                assertEquals(rotation, entry.rotation());
            }
        }
    }

    @Test void playerChoiceSurvivesCompressedSavingAndVanillaPlayerIdsAreRecognized() throws Exception {
        var entry = entry(RoomRotation.NONE);
        var store = new RoomStore(Files.createTempDirectory("avarice-player-spawn"));
        store.save(entry);
        assertEquals(entry, store.load(entry.definition().id()));
        assertEquals(new BlockPos(4, 1, 4), store.load(entry.definition().id()).definition().spawn());
        assertTrue(new RoomMarker(RoomMarkerType.MOB_SPAWN, 0, 1, 0, "north", "minecraft:player", "", 1, 1).playerSpawn());
    }

    @Test void existingEntryOriginsRemainValidAndAmbiguousPlayerSpawnsAreRejected() {
        assertEquals(new BlockPos(3, 1, 3), room(RoomType.ENTRY_ROOM, List.of(), List.of(RoomRotation.NONE)).definition().spawn());
        assertThrows(IllegalArgumentException.class, () -> room(RoomType.ROOM, List.of(PLAYER), List.of(RoomRotation.NONE)));
        assertThrows(IllegalArgumentException.class, () -> room(RoomType.ENTRY_ROOM, List.of(PLAYER, PLAYER), List.of(RoomRotation.NONE)));
    }
}

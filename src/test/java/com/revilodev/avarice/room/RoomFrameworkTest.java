package com.revilodev.avarice.room;

import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;
import java.nio.file.Files;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;

class RoomFrameworkTest {
    @Test
    void capturedCatalogueAssemblesWhenAvailable() throws Exception {
        var project = java.nio.file.Path.of(System.getProperty("avarice.projectDir"));
        var saved = project.resolve("run/avarice/structures");
        org.junit.jupiter.api.Assumptions.assumeTrue(Files.isDirectory(saved));
        var rooms = new java.util.TreeMap<String, RoomSnapshot>();
        try (var files = Files.walk(project.resolve("src/main/resources/data/avarice/structures"))) {
            for (var file : files.filter(Files::isRegularFile).sorted().toList())
                try (var reader = Files.newBufferedReader(file)) {
                    var room = RoomStore.readJson(reader);
                    rooms.put(RoomLibrary.key(room), room);
                }
        }
        try (var files = Files.walk(saved)) {
            for (var file : files.filter(path -> path.toString().endsWith(".room.gz")).sorted().toList()) {
                var room = RoomStore.read(file);
                rooms.put(RoomLibrary.key(room), room);
            }
        }
        var limits = new Selection(new BlockPos(-160, -48, -160), new BlockPos(160, 200, 160));
        var invalidBosses = rooms.values().stream().filter(room -> room.definition().type() == RoomType.BOSS_ROOM
                && room.definition().markers().stream().filter(marker -> marker.type() == RoomMarkerType.CONNECTION).count() == 1).toList();
        if (!invalidBosses.isEmpty()) {
            var rules = new RoomRules("archive", List.of(RoomType.ENTRY_ROOM, RoomType.EXIT_ROOM), 10000, 18, 1.25, 3, 2);
            var failure = assertThrows(LayoutFailure.class, () -> RoomAssembler.plan(List.copyOf(rooms.values()), rules, new BlockPos(6, 1, 6), 0, limits, 1));
            for (var room : invalidBosses) assertTrue(failure.report().contains(RoomLibrary.key(room)));
            var report = project.resolve("build/reports/avarice/captured-layout-failure.txt");
            Files.createDirectories(report.getParent());
            Files.writeString(report, failure.getMessage() + "\n" + failure.report());
            for (var room : invalidBosses) {
                var d = room.definition();
                var markers = new java.util.ArrayList<>(d.markers());
                var door = markers.stream().filter(marker -> marker.type() == RoomMarkerType.CONNECTION).findFirst().orElseThrow();
                markers.add(new RoomMarker(RoomMarkerType.CONNECTION, door.x(), door.y(), d.depth() - 1, "south", "", door.connectionId(), door.openingWidth(), door.openingHeight()));
                rooms.put(RoomLibrary.key(room), new RoomSnapshot(new RoomDefinition(d.formatVersion(), d.id(), d.type(), d.width(), d.height(), d.depth(),
                        d.originX(), d.originY(), d.originZ(), d.palette(), markers, d.allowedRotations(), d.tags(), d.selectionWeight(), d.theme(), d.name(), d.variant()), room.blocks()));
            }
        }
        for (int count : List.of(18, 36)) {
            var rules = new RoomRules("archive", List.of(RoomType.ENTRY_ROOM, RoomType.ROOM, RoomType.EXIT_ROOM), 10000, count, 1.25D, 3, 2);
            for (int seed = 0; seed < 8; seed++) {
                var layout = RoomAssembler.plan(List.copyOf(rooms.values()), rules, new BlockPos(6, 1, 6), seed, limits, 1);
                assertEquals(count, layout.rooms().size());
                assertDoesNotThrow(() -> RoomAssembler.expand(layout, List.copyOf(rooms.values()), limits));
            }
        }
    }

    @Test
    void themedBossConnectsToLegacyArchiveDoors() throws Exception {
        var root = java.nio.file.Path.of(System.getProperty("avarice.projectDir"), "src/main/resources/data/avarice/structures");
        var rooms = new java.util.ArrayList<RoomSnapshot>();
        try (var files = Files.walk(root)) {
            for (var file : files.filter(Files::isRegularFile).sorted().toList()) {
                try (var reader = Files.newBufferedReader(file)) {
                    var json = com.google.gson.JsonParser.parseReader(reader).getAsJsonObject();
                    for (var marker : json.getAsJsonArray("markers")) {
                        var value = marker.getAsJsonObject();
                        if (value.get("type").getAsString().equals("CONNECTION")) value.addProperty("connectionId", "floor_one");
                    }
                    var room = RoomStore.readJson(new java.io.StringReader(json.toString()));
                    if (room.definition().type() != RoomType.BOSS_ROOM) rooms.add(room);
                }
            }
        }
        try (var reader = new java.io.InputStreamReader(getClass().getResourceAsStream("/rooms/archive-boss.json"))) {
            rooms.add(RoomStore.readJson(reader));
        }
        var rules = new RoomRules("archive", List.of(RoomType.ENTRY_ROOM, RoomType.ROOM, RoomType.EXIT_ROOM), 10000, 36, 1.65D, 3, 2);
        var limits = new Selection(new BlockPos(-160, -48, -160), new BlockPos(160, 200, 160));
        for (int seed = 0; seed < 8; seed++) {
            var layout = RoomAssembler.plan(rooms, rules, new BlockPos(6, 1, 6), seed, limits, 1);
            assertEquals(36, layout.rooms().size());
            assertEquals(RoomType.BOSS_ROOM, layout.rooms().get(34).room().definition().type());
            assertTrue(layout.links().stream().anyMatch(link -> link.from().equals(layout.rooms().get(34)) && link.to().equals(layout.rooms().getLast())));
        }
    }

    @Test
    void selectionUsesInclusiveOverflowSafeDimensions() {
        Selection selection = new Selection(new BlockPos(4, -2, 9), new BlockPos(1, 1, 5));
        assertEquals(4, selection.width());
        assertEquals(4, selection.height());
        assertEquals(5, selection.depth());
        assertEquals(80, selection.volume());
    }

    @Test
    void selectionVolumeRejectsOverflow() {
        Selection selection = new Selection(new BlockPos(Integer.MIN_VALUE, Integer.MIN_VALUE, Integer.MIN_VALUE),
                new BlockPos(Integer.MAX_VALUE, Integer.MAX_VALUE, Integer.MAX_VALUE));
        assertThrows(ArithmeticException.class, selection::volume);
    }

    @Test
    void rotationsTransformCoordinatesAndDimensions() {
        assertEquals(3, RoomRotation.CLOCKWISE_90.width(2, 3));
        assertEquals(2, RoomRotation.CLOCKWISE_90.depth(2, 3));
        assertEquals(2, RoomRotation.CLOCKWISE_90.x(0, 0, 2, 3));
        assertEquals(0, RoomRotation.CLOCKWISE_90.z(0, 0, 2, 3));
        assertEquals("south", RoomRotation.CLOCKWISE_90.facing("east"));
    }

    @Test
    void branchingFloorProfileScalesRoomCountAndBounds() {
        var rules = new RoomRules("archive", List.of(RoomType.ENTRY_ROOM, RoomType.EXIT_ROOM), 4000,
                20, 1.65D, 10, 2);

        assertEquals(20, rules.roomCount(1));
        assertEquals(33, rules.roomCount(2));
        assertEquals(54, rules.roomCount(3));
        assertEquals(160, rules.floorRadius(1));
        assertEquals(264, rules.floorRadius(2));
    }

    @Test void treasureBonusesAddRoomsWithoutMultiplyingTheBonusByFloorGrowth() {
        var rules = new RoomRules("archive", List.of(RoomType.ENTRY_ROOM, RoomType.EXIT_ROOM), 4000, 18, 1.25, 3, 2);
        assertEquals(18, rules.roomCount(1));
        assertEquals(23, rules.roomCount(2));
        assertEquals(28, rules.roomCount(3));
        var modified = rules.withTreasures(3, 1);
        assertEquals(29, modified.roomCount(3));
        assertEquals(3, modified.treasureRooms());
        assertEquals(2, rules.treasureRooms());
    }

    @Test
    void overlapDetectionRejectsIntersectingBounds() {
        RoomSnapshot first = snapshot("first", RoomType.ROOM);
        RoomSnapshot second = snapshot("second", RoomType.CORRIDOR);
        assertTrue(RoomAssembler.overlaps(new RoomPlacement(first, BlockPos.ZERO, RoomRotation.NONE),
                new RoomPlacement(second, new BlockPos(1, 0, 0), RoomRotation.NONE)));
        assertFalse(RoomAssembler.overlaps(new RoomPlacement(first, BlockPos.ZERO, RoomRotation.NONE),
                new RoomPlacement(second, new BlockPos(9, 0, 0), RoomRotation.NONE)));
    }

    @Test
    void roomPayloadRoundTripsAndFailedValidationDoesNotReplaceRoom() throws Exception {
        var root = Files.createTempDirectory("avarice-rooms");
        var store = new RoomStore(root);
        RoomSnapshot valid = snapshot("test", RoomType.ROOM);
        store.save(valid);
        assertEquals(valid.definition().id(), store.load("test").definition().id());
        RoomSnapshot invalid = new RoomSnapshot(valid.definition(), List.of(new RoomBlock(8, 0, 0, 0, "")));
        assertThrows(IllegalArgumentException.class, () -> store.save(invalid));
        assertEquals(1, store.load("test").blocks().size());
    }

    @Test
    void malformedRoomVersionIsRejected() {
        assertThrows(IllegalArgumentException.class, () -> new RoomDefinition(2, "test", RoomType.ROOM, 1, 1, 1, 0, 0, 0,
                List.of("minecraft:stone"), List.of(), List.of(RoomRotation.NONE), List.of(), 1));
    }

    @Test
    void prototypeDefinitionsAssembleDeterministicallyThroughSavedConnections() throws Exception {
        var root = java.nio.file.Path.of(System.getProperty("avarice.projectDir"), "src/test/resources/structures/prototype");
        while (!Files.isDirectory(root) && root.getNameCount() < 12) root = java.nio.file.Path.of("..").resolve(root);
        while (!Files.isDirectory(root) && root.getNameCount() < 12) root = java.nio.file.Path.of("..").resolve(root);
        var rooms = new java.util.ArrayList<RoomSnapshot>();
        try (var files = Files.walk(root)) {
            for (var file : files.filter(Files::isRegularFile).sorted().toList()) {
                try (var reader = Files.newBufferedReader(file)) {
                    var room = RoomStore.readJson(reader);
                    assertEquals(RoomLibrary.key(room) + ".json", root.relativize(file).toString().replace('\\', '/'));
                    rooms.add(room);
                }
            }
        }
        var rules = new RoomRules("archive", List.of(RoomType.ENTRY_ROOM, RoomType.HALLWAY, RoomType.ROOM,
                RoomType.CORRIDOR, RoomType.ROOM, RoomType.SPECIAL_ROOM, RoomType.TREASURE_ROOM, RoomType.EXIT_ROOM), 4000);
        var limits = new Selection(new BlockPos(-96, -8, -96), new BlockPos(96, 96, 96));
        for (long seed = 0; seed < 32; seed++) {
            var floor = RoomAssembler.plan(rooms, rules, BlockPos.ZERO, seed, limits);
            assertEquals(floor, RoomAssembler.plan(rooms, rules, BlockPos.ZERO, seed, limits));
            assertEquals(8, floor.rooms().size());
            assertEquals(7, floor.links().size());
            for (int a = 0; a < floor.rooms().size(); a++) {
                for (int b = a + 1; b < floor.rooms().size(); b++) {
                    assertFalse(RoomAssembler.overlaps(floor.rooms().get(a), floor.rooms().get(b)));
                }
            }
            for (var link : floor.links()) {
                var delta = link.path().getFirst().subtract(link.path().getLast());
                assertEquals(1, Math.abs(delta.getX()) + Math.abs(delta.getZ()));
                assertEquals(0, delta.getY());
            }
        }

        var branching = new RoomRules("archive", rules.sequence(), 10000, 20, 1.65D, 3, 2);
        var layouts = new java.util.HashSet<FloorLayout>();
        var branchingLimits = new Selection(new BlockPos(-120, -8, -120), new BlockPos(120, 96, 120));
        for (long seed = 0; seed < 32; seed++) {
            var generated = RoomAssembler.plan(rooms, branching, BlockPos.ZERO, seed, branchingLimits, 1);
            assertEquals(20, generated.rooms().size());
            assertTrue(generated.links().size() >= 19);
            layouts.add(generated);
            assertEquals(2, generated.rooms().stream().filter(room ->
                    room.room().definition().type() == RoomType.TREASURE_ROOM).count());
            for (var treasure : generated.rooms().stream().filter(room -> room.room().definition().type() == RoomType.TREASURE_ROOM).toList()) {
                assertEquals(1, generated.links().stream().filter(link -> link.from().equals(treasure) || link.to().equals(treasure)).count());
            }
            assertEquals(RoomType.EXIT_ROOM, generated.rooms().getLast().room().definition().type());
            assertEquals(RoomType.BOSS_ROOM, generated.rooms().get(generated.rooms().size() - 2).room().definition().type());
            assertTrue(generated.links().stream().anyMatch(link -> link.to().equals(generated.rooms().getLast()) && link.from().room().definition().type() == RoomType.BOSS_ROOM));
        }
        assertTrue(layouts.size() > 1);
    }

    @Test
    void bossPrecedesExitInGeneratedFloors() throws Exception {
        var root = java.nio.file.Path.of(System.getProperty("avarice.projectDir"), "src/main/resources/data/avarice/structures");
        var rooms = new java.util.ArrayList<RoomSnapshot>();
        try (var files = Files.walk(root)) {
            for (var file : files.filter(Files::isRegularFile).sorted().toList())
                try (var reader = Files.newBufferedReader(file)) { rooms.add(RoomStore.readJson(reader)); }
        }
        var rules = new RoomRules("archive", List.of(RoomType.ENTRY_ROOM, RoomType.ROOM, RoomType.EXIT_ROOM), 10000, 36, 1.65D, 3, 2);
        var limits = new Selection(new BlockPos(-160, -48, -160), new BlockPos(160, 200, 160));
        for (int seed = 0; seed < 32; seed++) {
            var generated = RoomAssembler.plan(rooms, rules, new BlockPos(6, 1, 6), seed, limits, 1);
            assertEquals(36, generated.rooms().size());
            var boss = generated.rooms().get(generated.rooms().size() - 2);
            assertEquals(RoomType.BOSS_ROOM, boss.room().definition().type());
            assertTrue(boss.room().definition().markers().stream().anyMatch(m -> m.dataId().equals("pool:boss")));
            assertTrue(generated.links().stream().anyMatch(l -> l.from().equals(boss) && l.to().equals(generated.rooms().getLast())));
        }
    }

    @Test
    void branchingPlannerSurvivesManySeeds() throws Exception {
        var root = java.nio.file.Path.of("src/main/resources/data/avarice/structures");
        while (!Files.isDirectory(root) && root.getNameCount() < 12) root = java.nio.file.Path.of("..").resolve(root);
        var rooms = new java.util.ArrayList<RoomSnapshot>();
        try (var files = Files.walk(root)) {
            for (var file : files.filter(Files::isRegularFile).sorted().toList()) {
                try (var reader = Files.newBufferedReader(file)) { rooms.add(RoomStore.readJson(reader)); }
            }
        }
        var rules = new RoomRules("archive", List.of(RoomType.ENTRY_ROOM, RoomType.HALLWAY, RoomType.ROOM,
                RoomType.CORRIDOR, RoomType.ROOM, RoomType.SPECIAL_ROOM, RoomType.TREASURE_ROOM, RoomType.EXIT_ROOM), 10000, 18, 1.25D, 3, 2);
        var limits = new Selection(new BlockPos(-160, -48, -160), new BlockPos(160, 200, 160));
        for (long seed = 0; seed < 64; seed++) {
            long currentSeed = seed;
            assertDoesNotThrow(() -> RoomAssembler.plan(rooms, rules, BlockPos.ZERO, currentSeed, limits, 1), "seed=" + currentSeed);
            if (seed < 8) {
                var bonus = RoomAssembler.plan(rooms, rules.withTreasures(1, 1), BlockPos.ZERO, seed, limits, 1);
                assertEquals(19, bonus.rooms().size());
                assertEquals(3, bonus.rooms().stream().filter(room -> room.room().definition().type() == RoomType.TREASURE_ROOM).count());
            }
        }
    }

    @Test
    void branchingPlannerUsesMultipleParentsAndRoomVariants() throws Exception {
        var root = java.nio.file.Path.of("src/main/resources/data/avarice/structures");
        while (!Files.isDirectory(root) && root.getNameCount() < 12) root = java.nio.file.Path.of("..").resolve(root);
        var rooms = new java.util.ArrayList<RoomSnapshot>();
        try (var files = Files.walk(root)) {
            for (var file : files.filter(Files::isRegularFile).sorted().toList()) {
                try (var reader = Files.newBufferedReader(file)) { rooms.add(RoomStore.readJson(reader)); }
            }
        }
        var rules = new RoomRules("archive", List.of(RoomType.ENTRY_ROOM, RoomType.HALLWAY, RoomType.ROOM,
                RoomType.CORRIDOR, RoomType.ROOM, RoomType.SPECIAL_ROOM, RoomType.TREASURE_ROOM, RoomType.EXIT_ROOM),
                10000, 36, 1.65D, 3, 2);
        var layout = RoomAssembler.plan(rooms, rules, BlockPos.ZERO, 17L,
                new Selection(new BlockPos(-160, -48, -160), new BlockPos(160, 200, 160)), 1);
        var degrees = layout.rooms().stream().mapToInt(room -> (int) layout.links().stream()
                .filter(link -> link.from().equals(room) || link.to().equals(room)).count()).toArray();
        var commonVariants = layout.rooms().stream()
                .filter(room -> room.room().definition().type() == RoomType.ROOM)
                .map(room -> room.room().definition().id()).distinct().count();

        assertTrue(java.util.Arrays.stream(degrees).anyMatch(degree -> degree >= 3));
        assertTrue(java.util.Arrays.stream(degrees).filter(degree -> degree >= 2).count() >= 4);
        assertTrue(commonVariants >= 4);
    }

    @Test
    void markerAndAuthoredIdentitySurviveCompressedSave() throws Exception {
        var root = Files.createTempDirectory("avarice-structure");
        var marker = new RoomMarker(RoomMarkerType.CONNECTION, 0, 1, 1, "west", "minecraft:stone", "door", 3, 2);
        var def = new RoomDefinition(1, "unused", RoomType.HALLWAY, 4, 4, 3, 0, 0, 0, List.of("minecraft:stone"),
                List.of(marker), List.of(RoomRotation.NONE, RoomRotation.CLOCKWISE_90), List.of("test"), 2)
                .named("test", "wide-hall", "01");
        var room = new RoomSnapshot(def, List.of(new RoomBlock(0, 0, 0, 0, "")));
        var store = new RoomStore(root);
        store.save(room);
        assertTrue(Files.isRegularFile(root.resolve("hallway/test-wide-hall-01.room.gz")));
        assertEquals(room, store.load(def.id()));
        assertThrows(IllegalArgumentException.class, () -> store.load("../escape"));
    }

    @Test
    void cyclicSubstructureReferencesAreRejected() {
        var a = linked("first", "common/test-second-01");
        var b = linked("second", "common/test-first-01");
        var library = java.util.Map.of(RoomLibrary.key(a), a, RoomLibrary.key(b), b);
        var error = assertThrows(IllegalArgumentException.class, () -> RoomAssembler.validateSubstructures(library));
        assertTrue(error.getMessage().contains("cycle"));
    }

    private static RoomSnapshot linked(String name, String reference) {
        var marker = new RoomMarker(RoomMarkerType.SUBSTRUCTURE_SPAWN, 0, 0, 0, "north", reference, "", 1, 1);
        var definition = new RoomDefinition(1, "unused", RoomType.ROOM, 1, 1, 1, 0, 0, 0,
                List.of("minecraft:air"), List.of(marker), List.of(RoomRotation.NONE), List.of(), 1).named("test", name, "01");
        return new RoomSnapshot(definition, List.of());
    }

    private static RoomSnapshot snapshot(String id, RoomType type) {
        RoomDefinition definition = new RoomDefinition(1, id, type, 2, 1, 1, 0, 0, 0,
                List.of("minecraft:stone"), List.of(), List.of(RoomRotation.NONE), List.of(), 1);
        return new RoomSnapshot(definition, List.of(new RoomBlock(0, 0, 0, 0, "")));
    }
}

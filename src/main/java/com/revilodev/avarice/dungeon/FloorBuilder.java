package com.revilodev.avarice.dungeon;

import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;
import com.mojang.serialization.Codec;
import com.revilodev.avarice.room.RoomAssembler;
import com.revilodev.avarice.room.RoomLibrary;
import com.revilodev.avarice.room.RoomPlacement;
import com.revilodev.avarice.room.RoomRules;
import com.revilodev.avarice.room.RoomTasks;
import com.revilodev.avarice.room.Selection;
import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

public final class FloorBuilder {
    public static final int MIN_FLOOR = 1;
    public static final int MAX_FLOOR = 3;
    private final Map<Integer, List<Box>> resetDrops = new java.util.HashMap<>();

    public boolean supports(int floor) { return floor >= MIN_FLOOR && floor <= MAX_FLOOR; }

    public boolean ready(ServerLevel level, DungeonArea area, int floor, UUID run) {
        var state = data(level).floors.get(key(area, floor));
        return state != null && state.complete() && state.run().equals(run);
    }

    public boolean isGenerated(ServerLevel level, BlockPos pos) {
        return data(level).floors.values().stream()
                .flatMap(state -> state.boxes().stream())
                .anyMatch(box -> box.selection().contains(pos));
    }

    public void reset(ServerLevel level, DungeonArea area) {
        FloorData floorData = data(level);
        String prefix = area.slot() + "/";
        floorData.floors.entrySet().stream().filter(entry -> entry.getKey().startsWith(prefix))
                .map(entry -> entry.getValue().run()).distinct().forEach(run -> FloorKeys.clear(level, run));
        resetDrops.put(area.slot(), floorData.floors.entrySet().stream().filter(entry -> entry.getKey().startsWith(prefix))
                .flatMap(entry -> entry.getValue().boxes().stream()).toList());
        for (var entry : floorData.floors.entrySet()) {
            if (!entry.getKey().startsWith(prefix)) continue;
            int floor = Integer.parseInt(entry.getKey().substring(prefix.length()));
            String mobTag = "avarice_floor_" + area.slot() + "_" + floor;
            level.getEntities(net.minecraft.world.level.entity.EntityTypeTest.forClass(net.minecraft.world.entity.Entity.class),
                    entity -> entity.entityTags().contains(mobTag)).forEach(net.minecraft.world.entity.Entity::discard);
            for (Box box : entry.getValue().boxes()) {
                Selection selection = box.selection();
                for (long index = 0; index < selection.volume(); index++) {
                    BlockPos pos = selection.at(index);
                    if (!level.getBlockState(pos).isAir()) {
                        level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_SUPPRESS_DROPS);
                    }
                }
            }
            removeDrops(level, entry.getValue().boxes());
        }
        floorData.floors.entrySet().removeIf(entry -> entry.getKey().startsWith(prefix));
        floorData.setDirty();
    }

    private static void removeDrops(ServerLevel level, List<Box> boxes) {
        level.getEntities(net.minecraft.world.level.entity.EntityTypeTest.forClass(net.minecraft.world.entity.item.ItemEntity.class),
                item -> boxes.stream().anyMatch(box -> {
                    var min = box.selection().min();
                    var max = box.selection().max();
                    // include drops that fell while the old floor was being cleared
                    return item.getX() >= min.getX() - 2 && item.getX() <= max.getX() + 3
                            && item.getZ() >= min.getZ() - 2 && item.getZ() <= max.getZ() + 3;
                }))
                .forEach(net.minecraft.world.entity.Entity::discard);
    }
    public void prepare(ServerLevel level, DungeonArea area, int floor, UUID run, Runnable complete, Consumer<String> failed) {
        long seed = run.getMostSignificantBits() ^ run.getLeastSignificantBits() ^ (floor * 31L);
        prepare(level, area, floor, run, run, seed, complete, failed);
    }

    public void prepare(ServerLevel level, DungeonArea area, int floor, UUID run, UUID job, long seed,
                        Runnable complete, Consumer<String> failed) {
        if (!supports(floor)) throw new IllegalArgumentException("Unsupported floor " + floor);
        if (ready(level, area, floor, run)) {
            complete.run();
            return;
        }
        var server = level.getServer();
        if (RoomTasks.busy(server, job)) return;
        var data = data(level);
        var key = key(area, floor);
        var previous = data.floors.get(key);
        try {
            var catalogue = RoomLibrary.rooms(server);
            var rules = RoomRules.load(server);
            var origin = area.floorOrigin(floor);
            int radius = rules.floorRadius(floor);
            rules = rules.withTreasures(floor, (int)Math.round((DungeonRunManager.get(server).cardBonus(run, DungeonDeck.CardType.TREASURE_ROOMS)
                    - DungeonRunManager.get(server).cardBonus(run, DungeonDeck.CardType.TREASURE_ROOM_LOSS)) * 100));
            var limits = new Selection(origin.offset(-radius, -48, -radius), origin.offset(radius, 200, radius));
            var layout = RoomAssembler.plan(catalogue, rules, area.floorSpawn(floor), seed, limits, floor);
            var rooms = RoomAssembler.expand(layout, catalogue, limits);
            var keyPlan = FloorKeys.plan(layout, rooms);
            var crateSites = new java.util.ArrayList<FloorKeys.Site>();
            var exit = layout.rooms().getLast();
            var exitId = Identifier.fromNamespaceAndPath("avarice", "next_floor").toString();
            if (exit.room().definition().markers().stream().noneMatch(marker ->
                    marker.type() == com.revilodev.avarice.room.RoomMarkerType.POINT_OF_INTEREST && marker.dataId().equals(exitId))
                    && !exit.room().hasBlock("avarice:next_floor") && !exit.room().hasBlock("avarice:dungeon_exit")) {
                throw new IllegalArgumentException("Exit structure " + RoomLibrary.key(exit.room()) + " requires a pre-built avarice:next_floor or avarice:dungeon_exit portal or an avarice:next_floor POI");
            }
            var writes = rooms.stream().map(piece -> RoomAssembler.blocks(level, piece)).iterator();
            var current = rooms.stream().map(Box::of).toList();
            var old = previous == null ? List.<Box>of() : previous.boxes();
            String mobTag = "avarice_floor_" + area.slot() + "_" + floor;
            var markers = RoomAssembler.runtimeMarkers(level, rooms, layout, seed, mobTag, floor, DungeonRunManager.get(level.getServer()).lootChance(run),
                    Math.max(0, 1 + DungeonRunManager.get(level.getServer()).lootModifiers(run).quantityBonusModifier()),
                    (pos, treasure) -> crateSites.add(new FloorKeys.Site(pos.immutable(), treasure || layout.rooms().stream()
                            .anyMatch(room -> room.room().definition().type() == com.revilodev.avarice.room.RoomType.TREASURE_ROOM && room.contains(pos)))),
                    (int)Math.round(DungeonRunManager.get(server).cardBonus(run, DungeonDeck.CardType.EXTRA_CRATES) * 100));
            var owned = java.util.stream.Stream.concat(old.stream(), current.stream()).distinct().toList();
            data.floors.put(key, new State(run, owned, false, List.of()));
            data.setDirty();
            var clears = old.stream().map(Box::selection).iterator();
            RoomTasks.enqueue(server, job, new RoomTasks.Step() {
                private Selection clear;
                private long index;
                private RoomTasks.Step write;
                private boolean removedOldMobs;

                @Override public boolean advance() {
                    if (clear == null && clears.hasNext()) {
                        clear = clears.next();
                        index = 0;
                    }
                    if (clear != null) {
                        var pos = clear.at(index++);
                        if (!level.getBlockState(pos).isAir()) {
                            level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_SUPPRESS_DROPS);
                        }
                        if (index == clear.volume()) clear = null;
                        return false;
                    }
                    if (!removedOldMobs) {
                        // clear tagged mobs after loading the previous floor chunks
                        if (previous != null) {
                            level.getEntities(net.minecraft.world.level.entity.EntityTypeTest.forClass(net.minecraft.world.entity.Entity.class),
                                    entity -> entity.entityTags().contains(mobTag)).forEach(net.minecraft.world.entity.Entity::discard);
                        }
                        removeDrops(level, old);
                        removedOldMobs = true;
                    }
                    if (write == null && writes.hasNext()) write = writes.next();
                    if (write == null) return markers.advance();
                    if (write.advance()) write = null;
                    return false;
                }
            }, () -> {
                removeDrops(level, old);
                var reset = resetDrops.remove(area.slot());
                if (reset != null) removeDrops(level, reset);
                var spawn = area.floorSpawn(floor);
                if (!level.getBlockState(spawn).isAir() || !level.getBlockState(spawn.above()).isAir()
                        || level.getBlockState(spawn.below()).isAir()) {
                    throw new IllegalStateException("Entry structure " + RoomLibrary.key(layout.rooms().getFirst().room())
                            + " player spawn at " + spawn.toShortString() + " needs two air blocks above a floor");
                }
                FloorKeys.install(level, run, floor, keyPlan, crateSites, seed);
                data.floors.put(key, new State(run, current, true, mapLinks(layout)));
                data.setDirty();
                com.revilodev.avarice.room.RoomCombat.register(level.getServer(), run, level, rooms, layout, mobTag, floor);
                complete.run();
            }, failed);
        } catch (com.revilodev.avarice.room.LayoutFailure error) {
            String report = "run=" + run + " area=" + area.slot()
                    + "\nstructure overrides=" + RoomLibrary.root(server).toAbsolutePath()
                    + "\nstructure keys use <type>/<id> and match .room.gz or .json files\n" + error.report();
            com.revilodev.avarice.Avarice.LOGGER.error("Tower generation failed\n{}", report);
            var path = server.getServerDirectory().resolve("logs/avarice-generation-latest.txt");
            try {
                java.nio.file.Files.createDirectories(path.getParent());
                java.nio.file.Files.writeString(path, report);
            } catch (IOException writeError) {
                com.revilodev.avarice.Avarice.LOGGER.error("Could not write generation report {}", path, writeError);
            }
            throw new IllegalArgumentException(error.getMessage() + "; details: logs/avarice-generation-latest.txt", error);
        } catch (IOException e) {
            com.revilodev.avarice.Avarice.LOGGER.error("Could not read tower definitions for floor {} seed {}", floor, seed, e);
            throw new IllegalStateException("Could not read tower definitions: " + e.getMessage(), e);
        }
    }

    private static String key(DungeonArea area, int floor) { return area.slot() + "/" + floor; }

    private static FloorData data(ServerLevel level) { return level.getDataStorage().computeIfAbsent(FloorData.TYPE); }

    public static List<com.revilodev.avarice.knowledge.Survey.Room> mapRooms(ServerLevel level, UUID run, int floor) {
        return data(level).floors.entrySet().stream()
                .filter(entry -> entry.getKey().endsWith("/" + floor) && entry.getValue().run().equals(run) && entry.getValue().complete())
                .flatMap(entry -> entry.getValue().boxes().stream())
                .filter(box -> !"mini".equals(box.kind()))
                .map(box -> new com.revilodev.avarice.knowledge.Survey.Room(box.x() + 1, box.y() + 1, box.z() + 1, box.endX() - 1, box.endY() - 1, box.endZ() - 1, box.kind() == null ? "common" : box.kind())).toList();
    }

    public static List<com.revilodev.avarice.knowledge.Survey.Link> mapLinks(ServerLevel level, UUID run, int floor) {
        return data(level).floors.entrySet().stream().filter(entry -> entry.getKey().endsWith("/" + floor) && entry.getValue().run().equals(run) && entry.getValue().complete())
                .flatMap(entry -> entry.getValue().links() == null ? java.util.stream.Stream.empty() : entry.getValue().links().stream()).toList();
    }
    private static List<com.revilodev.avarice.knowledge.Survey.Link> mapLinks(com.revilodev.avarice.room.FloorLayout layout) {
        var links = new java.util.ArrayList<com.revilodev.avarice.knowledge.Survey.Link>();
        for (var connection : layout.links()) for (int i = 1; i < connection.path().size(); i++) {
            var from = connection.path().get(i - 1); var to = connection.path().get(i);
            links.add(new com.revilodev.avarice.knowledge.Survey.Link(from.getX(), from.getZ(), to.getX(), to.getZ()));
        }
        return List.copyOf(links);
    }

    private record Box(int x, int y, int z, int endX, int endY, int endZ, String kind) {
        static Box of(RoomPlacement piece) {
            var pos = piece.origin().offset(-1, -1, -1);
            var end = piece.end().offset(1, 1, 1);
            return new Box(pos.getX(), pos.getY(), pos.getZ(), end.getX(), end.getY(), end.getZ(), piece.room().definition().tags().contains("shop") ? "shop" : piece.room().definition().type().id());
        }

        Selection selection() { return new Selection(new BlockPos(x, y, z), new BlockPos(endX, endY, endZ)); }
    }

    private record State(UUID run, List<Box> boxes, boolean complete, List<com.revilodev.avarice.knowledge.Survey.Link> links) { }

    private static final class FloorData extends SavedData {
        private static final Gson GSON = new Gson();
        private static final java.lang.reflect.Type MAP_TYPE = new TypeToken<Map<String, State>>() { }.getType();
        private static final SavedDataType<FloorData> TYPE = new SavedDataType<>(
                Identifier.fromNamespaceAndPath("avarice", "dungeon_floors"), FloorData::new,
                Codec.STRING.xmap(FloorData::read, data -> GSON.toJson(data.floors)));
        private final Map<String, State> floors = new TreeMap<>();

        private static FloorData read(String text) {
            var data = new FloorData();
            data.floors.putAll(GSON.<Map<String, State>>fromJson(text, MAP_TYPE));
            return data;
        }
    }
}

package com.revilodev.avarice.room;

import com.revilodev.avarice.registry.AvariceBlocks;
import com.revilodev.avarice.world.block.RoomEditData;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.TreeMap;
import net.minecraft.commands.arguments.blocks.BlockStateParser;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.TagParser;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.TagValueInput;

public final class RoomAssembler {
    private RoomAssembler() { }

    public static FloorLayout plan(List<RoomSnapshot> rooms, RoomRules rules, BlockPos origin, long seed, Selection bounds) {
        var random = new Random(seed);
        var layout = new ArrayList<RoomPlacement>();
        var links = new ArrayList<RoomLink>();
        var pools = rules.sequence().stream().map(type -> rooms.stream()
                .filter(room -> room.definition().type() == type && room.definition().theme().equals(rules.theme())).toList()).toList();
        int[] attempts = {rules.attempts()};
        if (!extend(pools, origin, bounds, random, layout, links, attempts)) {
            throw new IllegalArgumentException("No connected layout satisfies the structure rules within " + rules.attempts() + " attempts");
        }
        return new FloorLayout(layout, links);
    }

    private static boolean extend(List<List<RoomSnapshot>> pools, BlockPos origin, Selection bounds, Random random,
                                  List<RoomPlacement> layout, List<RoomLink> links, int[] attempts) {
        int index = layout.size();
        if (index == pools.size()) return true;
        if (attempts[0] <= 0) return false;
        var candidates = new ArrayList<>(pools.get(index).stream().map(room ->
                new Weighted(room, -Math.log(1 - random.nextDouble()) / room.definition().selectionWeight())).toList());
        candidates.sort(java.util.Comparator.comparingDouble(Weighted::key));
        var parent = index == 0 ? null : layout.getLast();
        for (var candidate : candidates) {
            var room = candidate.room();
            var rotations = new ArrayList<>(room.definition().allowedRotations());
            java.util.Collections.shuffle(rotations, random);
            for (var rotation : rotations) {
                var zero = new RoomPlacement(room, BlockPos.ZERO, rotation);
                if (parent == null) {
                    var d = room.definition();
                    var start = new RoomPlacement(room, origin.subtract(zero.at(d.originX(), d.originY(), d.originZ())), rotation);
                    if (tryPiece(start, null, pools, origin, bounds, random, layout, links, attempts)) return true;
                    continue;
                }
                for (var out : connections(parent)) {
                    if (!links.isEmpty() && links.getLast().path().getLast().equals(parent.at(out))) continue;
                    var direction = facing(parent, out);
                    for (var in : connections(zero)) {
                        if (!compatible(out, direction, in, facing(zero, in))) continue;
                        var start = parent.at(out).relative(direction).subtract(zero.at(in));
                        var next = new RoomPlacement(room, start, rotation);
                        var link = new RoomLink(parent, next, List.of(parent.at(out), next.at(in)));
                        if (tryPiece(next, link, pools, origin, bounds, random, layout, links, attempts)) return true;
                        if (attempts[0] <= 0) return false;
                    }
                }
            }
        }
        return false;
    }

    private static boolean tryPiece(RoomPlacement next, RoomLink link, List<List<RoomSnapshot>> pools, BlockPos origin,
                                    Selection bounds, Random random, List<RoomPlacement> layout, List<RoomLink> links, int[] attempts) {
        if (--attempts[0] < 0 || !bounds.contains(next.origin()) || !bounds.contains(next.end())
                || layout.stream().anyMatch(existing -> overlaps(existing, next))) return false;
        layout.add(next);
        if (link != null) links.add(link);
        if (extend(pools, origin, bounds, random, layout, links, attempts)) return true;
        layout.removeLast();
        if (link != null) links.removeLast();
        return false;
    }

    private static boolean compatible(RoomMarker out, Direction facing, RoomMarker in, Direction other) {
        return facing.getOpposite() == other && out.connectionId().equals(in.connectionId())
                && out.openingWidth() == in.openingWidth() && out.openingHeight() == in.openingHeight();
    }

    private static List<RoomMarker> connections(RoomPlacement placement) {
        return placement.room().definition().markers().stream().filter(marker -> marker.type() == RoomMarkerType.CONNECTION).toList();
    }

    private static Direction facing(RoomPlacement placement, RoomMarker marker) {
        return Direction.byName(placement.rotation().facing(marker.facing()));
    }

    public static boolean overlaps(RoomPlacement first, RoomPlacement second) {
        var a = first.origin();
        var b = second.origin();
        var ae = first.end();
        var be = second.end();
        return a.getX() <= be.getX() && b.getX() <= ae.getX() && a.getY() <= be.getY() && b.getY() <= ae.getY()
                && a.getZ() <= be.getZ() && b.getZ() <= ae.getZ();
    }

    public static void validate(ServerLevel level, Collection<RoomSnapshot> rooms) {
        var byId = new TreeMap<String, RoomSnapshot>();
        for (var room : rooms) byId.put(RoomLibrary.key(room), room);
        for (var room : rooms) {
            for (var state : room.definition().palette()) {
                var parsed = parse(level, state);
                if (parsed.is(AvariceBlocks.ROOM_CONTROLLER.get()) || parsed.is(AvariceBlocks.ROOM_MARKER.get())) {
                    throw new IllegalArgumentException("Authoring blocks belong in marker metadata: " + RoomLibrary.key(room));
                }
            }
            for (var marker : room.definition().markers()) {
                try {
                    validateMarker(level, room.definition(), marker, byId);
                } catch (RuntimeException e) {
                    throw new IllegalArgumentException(RoomLibrary.key(room) + " marker " + marker.x() + "," + marker.y()
                            + "," + marker.z() + ": " + e.getMessage(), e);
                }
            }
        }
        validateSubstructures(byId);
    }

    private static void validateMarker(ServerLevel level, RoomDefinition def, RoomMarker marker, Map<String, RoomSnapshot> rooms) {
        switch (marker.type()) {
            case CONNECTION -> {
                int x = marker.x();
                int y = marker.y();
                int z = marker.z();
                var direction = Direction.byName(marker.facing());
                if (marker.connectionId().isBlank() || def.contains(x + direction.getStepX(), y, z + direction.getStepZ())) {
                    throw new IllegalArgumentException("Connection requires a compatibility ID and an outward facing on the boundary");
                }
                int half = marker.openingWidth() / 2;
                if (marker.openingWidth() % 2 == 0 || (long) y + marker.openingHeight() > def.height()
                        || !def.contains(x - Math.abs(direction.getStepZ()) * half, y, z - Math.abs(direction.getStepX()) * half)
                        || !def.contains(x + Math.abs(direction.getStepZ()) * half, y, z + Math.abs(direction.getStepX()) * half)) {
                    throw new IllegalArgumentException("Connection opening requires an odd width and must fit the structure");
                }
                if (!marker.dataId().isBlank()) parse(level, marker.dataId());
            }
            case POINT_OF_INTEREST -> parse(level, marker.dataId());
            case MOB_SPAWN -> entityType(marker);
            case CHEST_SPAWN -> {
                if (level.getServer().reloadableRegistries().lookup().lookupOrThrow(Registries.LOOT_TABLE)
                        .get(loot(marker)).isEmpty()) throw new IllegalArgumentException("Unknown loot table " + marker.dataId());
            }
            case SUBSTRUCTURE_SPAWN -> {
                if (!rooms.containsKey(marker.dataId())) throw new IllegalArgumentException("Unknown substructure " + marker.dataId());
            }
        }
    }

    static void validateSubstructures(Map<String, RoomSnapshot> rooms) {
        var depths = new java.util.HashMap<String, Integer>();
        for (var key : rooms.keySet()) validateTree(key, rooms, new HashSet<>(), depths);
    }

    private static int validateTree(String id, Map<String, RoomSnapshot> rooms, Set<String> ancestors, Map<String, Integer> depths) {
        Integer known = depths.get(id);
        if (known != null) return known;
        if (!ancestors.add(id)) throw new IllegalArgumentException("Substructure cycle at " + id);
        if (ancestors.size() > 16) throw new IllegalArgumentException("Substructure nesting exceeds 16 at " + id);
        int depth = 1;
        for (var marker : rooms.get(id).definition().markers()) {
            if (marker.type() == RoomMarkerType.SUBSTRUCTURE_SPAWN) {
                depth = Math.max(depth, 1 + validateTree(marker.dataId(), rooms, ancestors, depths));
            }
        }
        if (depth > 16) throw new IllegalArgumentException("Substructure nesting exceeds 16 at " + id);
        ancestors.remove(id);
        depths.put(id, depth);
        return depth;
    }

    public static List<RoomPlacement> expand(FloorLayout layout, List<RoomSnapshot> rooms, Selection bounds) {
        var catalogue = new TreeMap<String, RoomSnapshot>();
        for (var room : rooms) catalogue.put(RoomLibrary.key(room), room);
        var result = new ArrayList<>(layout.rooms());
        long budget = 0;
        for (int i = 0; i < result.size(); i++) {
            var parent = result.get(i);
            budget += parent.room().blocks().size();
            if (result.size() > 512 || budget > RoomStore.MAX_BLOCKS) throw new IllegalArgumentException("Dungeon placement budget exceeded");
            for (var marker : parent.room().definition().markers()) {
                if (marker.type() != RoomMarkerType.SUBSTRUCTURE_SPAWN) continue;
                var room = catalogue.get(marker.dataId());
                var rotation = switch (parent.rotation().facing(marker.facing())) {
                    case "east" -> RoomRotation.CLOCKWISE_90;
                    case "south" -> RoomRotation.CLOCKWISE_180;
                    case "west" -> RoomRotation.COUNTERCLOCKWISE_90;
                    default -> RoomRotation.NONE;
                };
                if (!room.definition().allows(rotation)) throw new IllegalArgumentException("Substructure rotation is disabled for " + marker.dataId());
                var d = room.definition();
                var local = new RoomPlacement(room, BlockPos.ZERO, rotation);
                var child = new RoomPlacement(room, parent.at(marker).subtract(local.at(d.originX(), d.originY(), d.originZ())), rotation);
                if (!bounds.contains(child.origin()) || !bounds.contains(child.end())
                        || result.stream().anyMatch(existing -> existing != parent && overlaps(child, existing))
                        || overlapsParentGeometry(child, parent)) {
                    throw new IllegalArgumentException("Substructure " + marker.dataId() + " overlaps another piece or lies outside the floor");
                }
                result.add(child);
            }
        }
        return List.copyOf(result);
    }

    private static boolean overlapsParentGeometry(RoomPlacement child, RoomPlacement parent) {
        if (!overlaps(child, parent)) return false;
        var occupied = new HashSet<BlockPos>();
        for (var block : parent.room().blocks()) {
            var pos = parent.at(block.x(), block.y(), block.z());
            if (child.contains(pos) && !parent.room().definition().palette().get(block.paletteIndex()).equals("minecraft:air")) occupied.add(pos);
        }
        for (var block : child.room().blocks()) {
            if (occupied.contains(child.at(block.x(), block.y(), block.z()))) return true;
        }
        for (var marker : child.room().definition().markers()) {
            if (occupied.contains(child.at(marker))) return true;
        }
        return false;
    }

    public static void checkBounds(ServerLevel level, RoomPlacement placement) {
        if (!level.isInWorldBounds(placement.origin()) || !level.isInWorldBounds(placement.end())
                || !level.getWorldBorder().isWithinBounds(placement.origin()) || !level.getWorldBorder().isWithinBounds(placement.end())) {
            throw new IllegalArgumentException("Placement exceeds world bounds for " + placement.room().definition().id());
        }
    }

    public static RoomTasks.Step blocks(ServerLevel level, RoomPlacement placement) {
        checkBounds(level, placement);
        var def = placement.room().definition();
        var rotation = Rotation.valueOf(placement.rotation().name());
        List<BlockState> palette = def.palette().stream().map(state -> parse(level, state).rotate(rotation)).toList();
        var iterator = placement.room().blocks().iterator();
        return () -> {
            if (!iterator.hasNext()) return true;
            var block = iterator.next();
            BlockPos pos = placement.at(block.x(), block.y(), block.z());
            var state = palette.get(block.paletteIndex());
            level.setBlock(pos, state, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
            if (!block.blockEntityData().isEmpty() && level.getBlockEntity(pos) != null) {
                try {
                    var data = TagParser.parseCompoundFully(block.blockEntityData());
                    level.getBlockEntity(pos).loadWithComponents(TagValueInput.create(ProblemReporter.DISCARDING, level.registryAccess(), data));
                    level.getBlockEntity(pos).setChanged();
                    level.sendBlockUpdated(pos, state, state, Block.UPDATE_CLIENTS);
                } catch (com.mojang.brigadier.exceptions.CommandSyntaxException e) {
                    throw new IllegalArgumentException("Invalid block entity at " + pos.toShortString(), e);
                }
            }
            return !iterator.hasNext();
        };
    }

    public static void editorMarkers(ServerLevel level, RoomPlacement placement) {
        for (var marker : placement.room().definition().markers()) {
            var pos = placement.at(marker);
            level.setBlock(pos, AvariceBlocks.ROOM_MARKER.get().defaultBlockState(), Block.UPDATE_ALL);
            if (level.getBlockEntity(pos) instanceof RoomEditData editor) editor.setMarker(marker);
        }
    }

    public static RoomTasks.Step runtimeMarkers(ServerLevel level, List<RoomPlacement> rooms, FloorLayout layout, long seed, String mobTag) {
        var openings = new HashSet<BlockPos>();
        for (var link : layout.links()) openings.addAll(link.path());
        var random = new Random(seed);
        var work = new ArrayList<RoomTasks.Step>();
        for (var placement : rooms) {
            for (var marker : placement.room().definition().markers()) {
                var pos = placement.at(marker);
                switch (marker.type()) {
                    case CONNECTION -> {
                        boolean open = openings.contains(pos);
                        if (!open && marker.dataId().isBlank()) continue;
                        var state = open ? Blocks.AIR.defaultBlockState() : parse(level, marker.dataId()).rotate(Rotation.valueOf(placement.rotation().name()));
                        var direction = facing(placement, marker);
                        int half = marker.openingWidth() / 2;
                        work.add(new RoomTasks.Step() {
                            private long index;
                            private final long count = (long) marker.openingWidth() * marker.openingHeight();

                            @Override public boolean advance() {
                                int w = (int) (index % marker.openingWidth()) - half;
                                int h = (int) (index++ / marker.openingWidth());
                                level.setBlock(pos.offset(Math.abs(direction.getStepZ()) * w, h, Math.abs(direction.getStepX()) * w), state, Block.UPDATE_ALL);
                                return index == count;
                            }
                        });
                    }
                    case POINT_OF_INTEREST -> work.add(() -> {
                        level.setBlock(pos, parse(level, marker.dataId()).rotate(Rotation.valueOf(placement.rotation().name())), Block.UPDATE_ALL);
                        return true;
                    });
                    case CHEST_SPAWN -> work.add(() -> {
                        var state = Blocks.CHEST.defaultBlockState().setValue(net.minecraft.world.level.block.ChestBlock.FACING, facing(placement, marker));
                        level.setBlock(pos, state, Block.UPDATE_ALL);
                        if (level.getBlockEntity(pos) instanceof RandomizableContainerBlockEntity chest) {
                            chest.setLootTable(loot(marker), random.nextLong());
                            chest.setChanged();
                        } else throw new IllegalStateException("Could not place loot chest at " + pos.toShortString());
                        return true;
                    });
                    case MOB_SPAWN -> work.add(() -> {
                        var entity = entityType(marker).create(level, EntitySpawnReason.STRUCTURE);
                        if (entity == null) throw new IllegalStateException("Could not create entity " + marker.dataId());
                        entity.snapTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, facing(placement, marker).toYRot(), 0);
                        entity.addTag(mobTag);
                        if (entity instanceof net.minecraft.world.entity.Mob mob) mob.setPersistenceRequired();
                        if (!level.addFreshEntity(entity)) throw new IllegalStateException("Could not spawn " + marker.dataId());
                        return true;
                    });
                    case SUBSTRUCTURE_SPAWN -> { }
                }
            }
        }
        var remaining = work.iterator();
        return new RoomTasks.Step() {
            private RoomTasks.Step current;

            @Override public boolean advance() {
                if (current == null && remaining.hasNext()) current = remaining.next();
                if (current == null) return true;
                if (current.advance()) current = null;
                return current == null && !remaining.hasNext();
            }
        };
    }

    private static net.minecraft.world.entity.EntityType<?> entityType(RoomMarker marker) {
        return BuiltInRegistries.ENTITY_TYPE.get(Identifier.parse(marker.dataId())).orElseThrow(
                () -> new IllegalArgumentException("Unknown entity " + marker.dataId())).value();
    }

    private static ResourceKey<net.minecraft.world.level.storage.loot.LootTable> loot(RoomMarker marker) {
        return ResourceKey.create(Registries.LOOT_TABLE, Identifier.parse(marker.dataId()));
    }

    private static BlockState parse(ServerLevel level, String state) {
        try {
            return BlockStateParser.parseForBlock(level.registryAccess().lookupOrThrow(Registries.BLOCK), state, false).blockState();
        } catch (com.mojang.brigadier.exceptions.CommandSyntaxException e) {
            throw new IllegalArgumentException("Unknown block state " + state, e);
        }
    }

    private record Weighted(RoomSnapshot room, double key) { }
}

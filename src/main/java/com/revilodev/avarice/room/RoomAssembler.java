package com.revilodev.avarice.room;

import com.revilodev.avarice.registry.AvariceBlocks;
import com.revilodev.avarice.world.block.RoomEditData;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.TreeMap;
import net.minecraft.commands.arguments.blocks.BlockStateParser;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.TagParser;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.TagValueInput;

public final class RoomAssembler {
    private static final double HALLWAY_DEAD_END_CHANCE = 0.05D;

    private RoomAssembler() { }

    public static FloorLayout plan(List<RoomSnapshot> rooms, RoomRules rules, BlockPos origin, long seed, Selection bounds) {
        var random = new Random(seed);
        var layout = new ArrayList<RoomPlacement>();
        var links = new ArrayList<RoomLink>();
        var pools = rules.sequence().stream().map(type -> rooms.stream()
                .filter(room -> room.definition().type() == type && themeMatches(room, rules.theme())).toList()).toList();
        int[] attempts = {rules.attempts()};
        if (!extend(pools, origin, bounds, random, layout, links, attempts)) {
            throw new IllegalArgumentException("No connected layout satisfies the structure rules within " + rules.attempts() + " attempts");
        }
        return new FloorLayout(layout, links);
    }

    public static FloorLayout plan(List<RoomSnapshot> rooms, RoomRules rules, BlockPos origin, long seed,
                                   Selection bounds, int floor) {
        if (floor < 1) throw new IllegalArgumentException("floor must be positive");
        try {
            return branchingPlan(rooms, rules, origin, seed, bounds, floor);
        } catch (LayoutFailure failure) {
            throw new LayoutFailure(failure.getMessage(), "floor=" + floor + " seed=" + seed + " theme=" + rules.theme()
                    + " origin=" + origin.toShortString() + " bounds=" + bounds.min().toShortString() + " to " + bounds.max().toShortString()
                    + " attempts per search=" + rules.attempts() + " minimum exit distance=" + rules.minimumExitDistance()
                    + "\n" + failure.report());
        }
    }

    private static FloorLayout branchingPlan(List<RoomSnapshot> rooms, RoomRules rules, BlockPos origin, long seed,
                                               Selection bounds, int floor) {
        var random = new Random(seed);
        var pools = branchingPools(rooms, rules, floor, true);
        var searchFailure = new StringBuilder("connector search 1\n");
        var result = frontierLayout(pools, origin, bounds, rules.minimumExitDistance(), rules.attempts(), random, searchFailure);
        // restart trapped searches with deterministic alternative branch ordering
        for (int restart = 0; result == null && restart < 3; restart++) {
            searchFailure.append("\nconnector search ").append(restart + 2).append('\n');
            result = frontierLayout(pools, origin, bounds, rules.minimumExitDistance(), rules.attempts(), random, searchFailure);
        }
        if (result == null) {
            searchFailure.append("\ncommon room fallback\n");
            var fallbackPools = branchingPools(rooms, rules, floor, false);
            result = frontierLayout(fallbackPools, origin, bounds, rules.minimumExitDistance(), rules.attempts(), random, searchFailure);
        }
        if (result == null) {
            var fallbackPools = branchingPools(rooms, rules, floor, false);
            var fallbackRooms = new ArrayList<RoomPlacement>();
            var fallbackLinks = new ArrayList<RoomLink>();
            int[] attempts = {rules.attempts()};
            if (extend(fallbackPools, origin, bounds, new Random(0xD1B54A32D192ED03L), fallbackRooms,
                    fallbackLinks, attempts, 1, false)) {
                result = new BranchingLayout(fallbackRooms, fallbackLinks);
            }
            if (result == null) searchFailure.append("\nlegacy fallback also failed; remaining attempts=").append(attempts[0]);
        }
        if (result == null) throw new LayoutFailure("No connected layout for floor " + floor + " (" + rules.roomCount(floor)
                + " rooms); see generation report", searchFailure.toString());
        var layout = result.rooms();
        var links = result.links();
        addCrossLinks(layout, links);
        return new FloorLayout(layout, links);
    }

    private static BranchingLayout frontierLayout(List<List<RoomSnapshot>> pools, BlockPos origin, Selection bounds,
                                                   int minimumExitDistance, int attemptLimit, Random random,
                                                   StringBuilder failure) {
        var layout = new ArrayList<RoomPlacement>();
        var links = new ArrayList<RoomLink>();
        int[] attempts = {attemptLimit};
        var state = new FrontierState();
        if (!failure.isEmpty()) failure.append("\n\n");
        for (int index = 0; index < pools.size(); index++) {
            if (pools.get(index).isEmpty()) {
                failure.append("room pool ").append(index).append(" is empty; check room types and theme filters");
                return null;
            }
        }
        for (var first : pools.getFirst()) {
            for (var rotation : first.definition().allowedRotations()) {
                var zero = new RoomPlacement(first, BlockPos.ZERO, rotation);
                var spawn = first.definition().spawn();
                var start = new RoomPlacement(first,
                        origin.subtract(zero.at(spawn.getX(), spawn.getY(), spawn.getZ())), rotation);
                if (!fits(start, layout, bounds)) continue;
                layout.add(start);
                if (extendFrontier(pools, 1, layout, links, bounds, minimumExitDistance, attempts, random, state)) {
                    return new BranchingLayout(layout, links);
                }
                layout.clear();
                links.clear();
            }
        }
        failure.append("best placed=").append(state.maxPlaced).append('/').append(pools.size())
                .append(" budget exhausted=").append(state.exhausted).append('\n');
        if (state.failure != null) failure.append(state.failure);
        else for (var entry : pools.getFirst()) failure.append("entry cannot fit: ").append(describe(entry)).append('\n');
        return null;
    }

    private static boolean extendFrontier(List<List<RoomSnapshot>> pools, int index, List<RoomPlacement> layout,
                                          List<RoomLink> links, Selection bounds, int minimumExitDistance,
                                          int[] attempts, Random random, FrontierState state) {
        if (index == pools.size()) return true;
        state.maxPlaced = Math.max(state.maxPlaced, layout.size());
        if (attempts[0] <= 0) { state.exhausted = true; return false; }
        boolean exit = index == pools.size() - 1;
        var options = frontierOptions(pools.get(index), layout, links, bounds, exit, minimumExitDistance,
                true, random);
        if (options.isEmpty()) {
            if (index > state.blockedIndex) {
                state.blockedIndex = index;
                state.failure = "blocked pool " + index + " (" + pools.get(index).getFirst().definition().type()
                        + ") after " + layout.size() + " rooms; remaining branches=" + attempts[0]
                        + "\n" + placementReport(pools.get(index), layout, links, bounds, exit, minimumExitDistance);
            }
            return false;
        }
        for (var option : options) {
            if (attempts[0]-- <= 0) {
                state.exhausted = true;
                return false;
            }
            layout.add(option.placement());
            links.add(new RoomLink(option.parent(), option.placement(), List.of(
                    option.parent().at(option.out()), option.placement().at(option.in()))));
            if (extendFrontier(pools, index + 1, layout, links, bounds, minimumExitDistance, attempts, random, state)) return true;
            links.removeLast();
            layout.removeLast();
        }
        return false;
    }

    private static final class FrontierState {
        private int maxPlaced;
        private int blockedIndex = -1;
        private boolean exhausted;
        private String failure;
    }

    private static String describe(RoomSnapshot room) {
        var d = room.definition();
        return RoomLibrary.key(room) + " size=" + d.width() + "x" + d.height() + "x" + d.depth()
                + " rotations=" + d.allowedRotations() + " connections=" + d.markers().stream()
                .filter(m -> m.type() == RoomMarkerType.CONNECTION).map(RoomAssembler::describe).toList();
    }

    private static String describe(RoomMarker door) {
        return "(" + door.x() + "," + door.y() + "," + door.z() + ") " + door.facing()
                + " id=" + door.connectionId() + " normalized=" + connectionId(door)
                + " opening=" + door.openingWidth() + "x" + door.openingHeight();
    }

    private static String placementReport(List<RoomSnapshot> pool, List<RoomPlacement> layout, List<RoomLink> links,
                                           Selection bounds, boolean exit, int minimumExitDistance) {
        var report = new StringBuilder();
        boolean hasBoss = layout.stream().anyMatch(r -> r.room().definition().type() == RoomType.BOSS_ROOM);
        var parents = layout.stream().filter(parent -> parent.room().definition().type() != RoomType.TREASURE_ROOM)
                .filter(parent -> !exit || !hasBoss || parent.room().definition().type() == RoomType.BOSS_ROOM)
                .filter(parent -> !exit || graphDistance(layout.getFirst(), parent, links) >= minimumExitDistance - 1).toList();
        if (parents.isEmpty()) {
            report.append("no eligible parent satisfies the boss route and minimum exit distance\n");
            for (var parent : layout) report.append("  excluded ").append(RoomLibrary.key(parent.room()))
                    .append(" type=").append(parent.room().definition().type()).append(" graph distance=")
                    .append(graphDistance(layout.getFirst(), parent, links)).append('\n');
        }
        for (var parent : parents) {
            report.append("parent ").append(RoomLibrary.key(parent.room())).append(" at ").append(parent.origin().toShortString())
                    .append(" rotation=").append(parent.rotation()).append(" graph distance=")
                    .append(graphDistance(layout.getFirst(), parent, links)).append('\n');
            for (var door : connections(parent)) report.append("  ").append(used(parent, door, links) ? "occupied " : "available ")
                    .append(describe(door)).append(" world=").append(parent.at(door).toShortString())
                    .append(" facing=").append(facing(parent, door)).append('\n');
        }
        for (var room : pool) {
            var counts = new TreeMap<String, Integer>();
            report.append("candidate ").append(describe(room)).append('\n');
            if (room.definition().markers().stream().noneMatch(marker -> marker.type() == RoomMarkerType.CONNECTION))
                counts.put("no CONNECTION markers", 1);
            for (var parent : parents) for (var out : connections(parent)) {
                if (used(parent, out, links)) { counts.merge("occupied parent doorway", 1, Integer::sum); continue; }
                for (var rotation : room.definition().allowedRotations()) {
                    var zero = new RoomPlacement(room, BlockPos.ZERO, rotation);
                    for (var in : connections(zero)) {
                        String reason;
                        if (facing(parent, out).getOpposite() != facing(zero, in)) reason = "facing mismatch";
                        else if (!connectionId(out).equals(connectionId(in))) reason = "connection id mismatch";
                        else if (out.openingWidth() != in.openingWidth() || out.openingHeight() != in.openingHeight()) reason = "opening size mismatch";
                        else {
                            var next = new RoomPlacement(room, parent.at(out).relative(facing(parent, out)).subtract(zero.at(in)), rotation);
                            if (!bounds.contains(next.origin()) || !bounds.contains(next.end())) reason = "outside bounds at " + next.origin().toShortString();
                            else {
                                var collisions = layout.stream().filter(existing -> overlaps(existing, next)).map(existing -> RoomLibrary.key(existing.room())).distinct().toList();
                                reason = collisions.isEmpty() ? "valid placement" : "overlap with " + collisions;
                            }
                        }
                        counts.merge(reason, 1, Integer::sum);
                    }
                }
            }
            report.append("  rejection checks=").append(counts).append('\n');
        }
        return report.toString();
    }

    private static List<PlacementOption> frontierOptions(List<RoomSnapshot> pool, List<RoomPlacement> layout,
                                                         List<RoomLink> links, Selection bounds, boolean exit,
                                                         int minimumExitDistance, boolean allowRoomPair, Random random) {
        var options = new ArrayList<PlacementOption>();
        var usedVariants = new HashMap<String, Integer>();
        for (var placed : layout) {
            usedVariants.merge(RoomLibrary.key(placed.room()), 1, Integer::sum);
        }
        for (var parent : layout) {
            if (parent.room().definition().type() == RoomType.TREASURE_ROOM) continue;
            if (exit && layout.stream().anyMatch(r -> r.room().definition().type() == RoomType.BOSS_ROOM) && parent.room().definition().type() != RoomType.BOSS_ROOM) continue;
            int distance = graphDistance(layout.getFirst(), parent, links);
            if (exit && distance < minimumExitDistance - 1) continue;
            var parentConnections = connections(parent);
            int parentFree = parentConnections.size() - degree(parent, links);
            for (var out : parentConnections) {
                if (used(parent, out, links)) continue;
                var direction = facing(parent, out);
                for (var room : pool) {
                    var rotations = new ArrayList<>(room.definition().allowedRotations());
                    for (var rotation : rotations) {
                        var zero = new RoomPlacement(room, BlockPos.ZERO, rotation);
                        for (var in : connections(zero)) {
                            boolean roomPair = requiresConnector(parent, room);
                            if (roomPair && !allowRoomPair && !(exit && parent.room().definition().type() == RoomType.BOSS_ROOM)) continue;
                            if (!compatible(out, direction, in, facing(zero, in))) continue;
                            var placement = new RoomPlacement(room,
                                    parent.at(out).relative(direction).subtract(zero.at(in)), rotation);
                            if (!fits(placement, layout, bounds)) continue;
                            int free = connections(placement).size() - 1;
                            int alternateLinks = potentialLinks(placement, layout);
                            int parentDegree = degree(parent, links);
                            int reuse = usedVariants.getOrDefault(RoomLibrary.key(room), 0);
                            int variety = reuse == 0 ? 140 : reuse == 1 ? 10 : -reuse * 50;
                            int weight = Math.min(room.definition().selectionWeight(), 100);
                            boolean largeLayout = allowRoomPair;
                            int connectorParent = isConnector(parent) ? (largeLayout ? -120 : 450) : 0;
                            int connectorPair = largeLayout && isConnector(parent) && isConnector(room) ? -500 : 0;
                            int roomPairPenalty = roomPair ? -700 : 0;
                            int route = routeScore(room, parent, layout.getFirst(), bounds);
                            if (exit) route += (int) Math.min(600, horizontalDistance(placement, layout.getFirst()) / 8);
                            int score = alternateLinks * 30 + free * 100 + parentFree * 55
                                    + connectorParent + connectorPair + roomPairPenalty + route + variety + weight
                                    - distance * 7 - parentDegree * 10
                                    + random.nextInt(40);
                            options.add(new PlacementOption(parent, placement, out, in, score));
                        }
                    }
                }
            }
        }
        options.sort(java.util.Comparator.comparingInt(PlacementOption::score).reversed());
        return options;
    }

    private static boolean fits(RoomPlacement placement, List<RoomPlacement> layout, Selection bounds) {
        return bounds.contains(placement.origin()) && bounds.contains(placement.end())
                && layout.stream().noneMatch(existing -> overlaps(existing, placement));
    }

    private static boolean requiresConnector(RoomPlacement parent, RoomSnapshot child) {
        return !isConnector(parent) && !isConnector(child);
    }

    private static boolean isConnector(RoomPlacement placement) {
        return isConnector(placement.room());
    }

    private static boolean isConnector(RoomSnapshot room) {
        return room.definition().type() == RoomType.CORRIDOR || room.definition().type() == RoomType.HALLWAY;
    }

    private static int routeScore(RoomSnapshot child, RoomPlacement parent, RoomPlacement start, Selection bounds) {
        if (!isConnector(child)) return 0;
        long distance = horizontalDistance(parent, start);
        long threshold = Math.round(bounds.width() * 0.30D);
        boolean far = distance >= threshold * threshold;
        boolean hallway = child.definition().type() == RoomType.HALLWAY;
        return hallway == far ? 320 : -320;
    }

    private static boolean farEnoughFromStart(RoomPlacement candidate, RoomPlacement start, Selection bounds) {
        long minimum = Math.round(bounds.width() * 0.35D);
        return horizontalDistance(candidate, start) >= minimum * minimum;
    }

    private static long horizontalDistance(RoomPlacement first, RoomPlacement second) {
        long x = centerX(first) - centerX(second);
        long z = centerZ(first) - centerZ(second);
        return x * x + z * z;
    }

    private static long centerX(RoomPlacement placement) {
        return ((long) placement.origin().getX() + placement.end().getX()) / 2;
    }

    private static long centerZ(RoomPlacement placement) {
        return ((long) placement.origin().getZ() + placement.end().getZ()) / 2;
    }

    private static boolean used(RoomPlacement placement, RoomMarker marker, List<RoomLink> links) {
        var position = placement.at(marker);
        return links.stream().anyMatch(link -> link.from().equals(placement) && link.path().getFirst().equals(position)
                || link.to().equals(placement) && link.path().getLast().equals(position));
    }

    private static int degree(RoomPlacement placement, List<RoomLink> links) {
        return (int) links.stream().filter(link -> link.from().equals(placement) || link.to().equals(placement)).count();
    }

    private static int potentialLinks(RoomPlacement placement, List<RoomPlacement> layout) {
        var endpoints = new HashSet<ConnectionPoint>();
        for (var other : layout) for (var out : connections(other)) {
            endpoints.add(new ConnectionPoint(other.at(out), connectionId(out), out.openingWidth(),
                    out.openingHeight(), facing(other, out)));
        }
        int count = 0;
        for (var in : connections(placement)) {
            var direction = facing(placement, in);
            if (endpoints.contains(new ConnectionPoint(placement.at(in).relative(direction.getOpposite()),
                    connectionId(in), in.openingWidth(), in.openingHeight(), direction.getOpposite()))) count++;
        }
        return count;
    }

    private static List<List<RoomSnapshot>> branchingPools(List<RoomSnapshot> rooms, RoomRules rules, int floor,
                                                            boolean includeConnectors) {
        var entry = rooms.stream().filter(room -> room.definition().type() == RoomType.ENTRY_ROOM
                && themeMatches(room, rules.theme())).toList();
        var exit = rooms.stream().filter(room -> room.definition().type() == RoomType.EXIT_ROOM
                && themeMatches(room, rules.theme())).toList();
        var treasure = rooms.stream().filter(room -> room.definition().type() == RoomType.TREASURE_ROOM
                && themeMatches(room, rules.theme())).toList();
        var special = rooms.stream().filter(room -> room.definition().type() == RoomType.SPECIAL_ROOM
                && themeMatches(room, rules.theme())).toList();
        var common = rooms.stream().filter(room -> room.definition().type() == RoomType.ROOM
                && themeMatches(room, rules.theme())).toList();
        var corridors = rooms.stream().filter(room -> room.definition().type() == RoomType.CORRIDOR
                && themeMatches(room, rules.theme())).toList();
        var hallways = rooms.stream().filter(room -> room.definition().type() == RoomType.HALLWAY
                && themeMatches(room, rules.theme())).toList();
        if (entry.isEmpty() || exit.isEmpty() || treasure.isEmpty()) {
            throw new LayoutFailure("Missing structures for theme " + rules.theme(), "required pools: entry=" + entry.size()
                    + " exit=" + exit.size() + " treasure=" + treasure.size() + "\ncatalogue:\n"
                    + rooms.stream().map(RoomAssembler::describe).collect(java.util.stream.Collectors.joining("\n")));
        }
        var ordinary = rooms.stream().filter(room -> themeMatches(room, rules.theme())
                && room.definition().type() != RoomType.ENTRY_ROOM && room.definition().type() != RoomType.EXIT_ROOM
                && room.definition().type() != RoomType.TREASURE_ROOM && room.definition().type() != RoomType.SPECIAL_ROOM && room.definition().type() != RoomType.BOSS_ROOM).toList();
        var pools = new ArrayList<List<RoomSnapshot>>();
        pools.add(entry);
        int middle = rules.roomCount(floor) - 3;
        int treasureCount = Math.min(rules.treasureRooms(), middle);
        int treasureStart = Math.max(1, middle - treasureCount - 1);
        int specialIndex = special.isEmpty() ? -1 : Math.min(middle - treasureCount - 2, treasureStart - 1);
        int ordinaryIndex = 0;
        boolean largeLayout = rules.roomCount(floor) >= 36;
        for (int index = 0; index < middle; index++) {
            if (index >= treasureStart && index < treasureStart + treasureCount) pools.add(treasure);
            else if (index == specialIndex) pools.add(special);
            else {
                List<RoomSnapshot> pool = includeConnectors ? largeLayout ? switch (ordinaryIndex++ % 3) {
                    case 0 -> ordinaryIndex % 3 == 0 ? hallways : corridors;
                    default -> common;
                } : switch (ordinaryIndex++ % 3) {
                    case 0 -> corridors;
                    case 1 -> hallways;
                    default -> common;
                } : common;
                pools.add(pool.isEmpty() ? ordinary : pool);
            }
        }
        var bosses = rooms.stream().filter(r -> r.definition().type() == RoomType.BOSS_ROOM && themeMatches(r, rules.theme())).toList();
        var bossChoices = bosses.isEmpty() ? common : bosses;
        var usableBosses = bossChoices.stream().filter(room -> room.definition().markers().stream()
                .filter(marker -> marker.type() == RoomMarkerType.CONNECTION)
                .map(marker -> new BlockPos(marker.x(), marker.y(), marker.z())).distinct().count() >= 2).toList();
        if (usableBosses.isEmpty()) {
            String candidates = bossChoices.stream().map(RoomAssembler::describe).collect(java.util.stream.Collectors.joining("\n"));
            throw new LayoutFailure("Boss structures need separate entrance and exit connections: "
                    + bossChoices.stream().map(RoomLibrary::key).toList(),
                    "boss route cannot connect entry -> boss -> exit because every boss candidate has fewer than two distinct connection markers\n"
                            + "add a second connection marker on another exterior doorway with a matching connection id and opening size then recapture the structure\n"
                            + candidates);
        }
        if (usableBosses.size() < bossChoices.size()) com.revilodev.avarice.Avarice.LOGGER.warn(
                "Skipping boss structures without separate entrance and exit connections: {}",
                bossChoices.stream().filter(room -> !usableBosses.contains(room)).map(RoomLibrary::key).toList());
        pools.add(usableBosses.stream().map(RoomAssembler::bossRoom).toList());
        pools.add(exit);
        for (int index = 1; index < pools.size() - 2; index++) {
            var sources = pools.get(index).stream().filter(room -> room.definition().type() != RoomType.TREASURE_ROOM
                    && room.definition().markers().stream().anyMatch(marker -> marker.type() == RoomMarkerType.LOOT_SPAWN && !marker.lootType().equals("treasure")
                    || marker.type() == RoomMarkerType.POINT_OF_INTEREST && marker.dataId().startsWith("avarice:loot_crate"))).toList();
            if (!sources.isEmpty()) { pools.set(index, sources); break; }
        }
        return pools;
    }

    private static boolean themeMatches(RoomSnapshot room, String theme) {
        String roomTheme = room.definition().theme();
        return roomTheme.equals(theme) || roomTheme.equals("forgotten_archives") && theme.equals("archive");
    }

    private static boolean extend(List<List<RoomSnapshot>> pools, BlockPos origin, Selection bounds, Random random,
                                  List<RoomPlacement> layout, List<RoomLink> links, int[] attempts) {
        return extend(pools, origin, bounds, random, layout, links, attempts, 0);
    }

    private static boolean extend(List<List<RoomSnapshot>> pools, BlockPos origin, Selection bounds, Random random,
                                  List<RoomPlacement> layout, List<RoomLink> links, int[] attempts, int minimumExitDistance) {
        return extend(pools, origin, bounds, random, layout, links, attempts, minimumExitDistance, true);
    }

    private static boolean extend(List<List<RoomSnapshot>> pools, BlockPos origin, Selection bounds, Random random,
                                  List<RoomPlacement> layout, List<RoomLink> links, int[] attempts,
                                  int minimumExitDistance, boolean enforceHallwayRule) {
        int index = layout.size();
        if (index == pools.size()) {
            return graphDistance(layout.getFirst(), layout.getLast(), links) >= minimumExitDistance
                    && (!enforceHallwayRule || hallwaysHaveNoUnexpectedDeadEnds(layout, links, random, minimumExitDistance == 0));
        }
        if (attempts[0] <= 0) return false;
        var candidates = new ArrayList<>(pools.get(index).stream().map(room ->
                new Weighted(room, -Math.log(1 - random.nextDouble()) / room.definition().selectionWeight())).toList());
        candidates.sort(java.util.Comparator.comparingDouble(Weighted::key));
        var parents = index == 0 ? java.util.Collections.<RoomPlacement>singletonList(null) : new ArrayList<>(layout);
        if (index > 0) parents.removeIf(parent -> parent.room().definition().type() == RoomType.TREASURE_ROOM);
        if (index == pools.size() - 1) {
            if (layout.stream().anyMatch(r -> r.room().definition().type() == RoomType.BOSS_ROOM)) parents.removeIf(r -> r.room().definition().type() != RoomType.BOSS_ROOM);
            parents.removeIf(parent -> graphDistance(layout.getFirst(), parent, links) < minimumExitDistance - 1);
        } else if (index > 0 && minimumExitDistance == 0) {
            parents = List.of(layout.getLast());
        } else if (index > 0 && index <= minimumExitDistance) {
            parents = List.of(layout.getLast());
        } else {
            boolean largeLayout = pools.size() >= 30;
            parents.sort(java.util.Comparator.comparingInt(parent ->
                    isUnfinishedConnector(parent, links) == largeLayout ? 1 : 0));
        }
        if (parents.isEmpty()) return false;
        for (var parent : parents) {
            for (var candidate : candidates) {
                var room = candidate.room();
                var rotations = new ArrayList<>(room.definition().allowedRotations());
                rotations.sort(java.util.Comparator.comparingInt(rotation ->
                        rotation.width(room.definition().width(), room.definition().depth())));
                for (var rotation : rotations) {
                    var zero = new RoomPlacement(room, BlockPos.ZERO, rotation);
                    if (parent == null) {
                        var spawn = room.definition().spawn();
                        var start = new RoomPlacement(room, origin.subtract(zero.at(spawn.getX(), spawn.getY(), spawn.getZ())), rotation);
                        if (tryPiece(start, null, pools, origin, bounds, random, layout, links, attempts,
                                minimumExitDistance, enforceHallwayRule)) return true;
                        continue;
                    }
                    for (var out : connections(parent)) {
                        if (used(parent, out, links)) continue;
                        var direction = facing(parent, out);
                        for (var in : connections(zero)) {
                            if (!compatible(out, direction, in, facing(zero, in))) continue;
                            var start = parent.at(out).relative(direction).subtract(zero.at(in));
                            var next = new RoomPlacement(room, start, rotation);
                            if (index == pools.size() - 1 && !farEnoughFromStart(next, layout.getFirst(), bounds)) continue;
                            var link = new RoomLink(parent, next, List.of(parent.at(out), next.at(in)));
                            if (tryPiece(next, link, pools, origin, bounds, random, layout, links, attempts,
                                    minimumExitDistance, enforceHallwayRule)) return true;
                            if (attempts[0] <= 0) return false;
                        }
                    }
                }
            }
        }
        return false;
    }

    private static int graphDistance(RoomPlacement start, RoomPlacement target, List<RoomLink> links) {
        if (start.equals(target)) return 0;
        var distances = new java.util.HashMap<RoomPlacement, Integer>();
        var pending = new java.util.ArrayDeque<RoomPlacement>();
        distances.put(start, 0);
        pending.add(start);
        while (!pending.isEmpty()) {
            var current = pending.remove();
            int distance = distances.get(current) + 1;
            for (var link : links) {
                RoomPlacement next = link.from().equals(current) ? link.to()
                        : link.to().equals(current) ? link.from() : null;
                if (next != null && distances.putIfAbsent(next, distance) == null) {
                    if (next.equals(target)) return distance;
                    pending.add(next);
                }
            }
        }
        return Integer.MAX_VALUE;
    }

    private static boolean hallwaysHaveNoUnexpectedDeadEnds(List<RoomPlacement> layout, List<RoomLink> links,
                                                            Random random, boolean legacy) {
        if (legacy) return true;
        boolean deadEnd = false;
        for (var placement : layout) {
            if (placement.room().definition().type() == RoomType.HALLWAY
                    && links.stream().filter(link -> link.from().equals(placement) || link.to().equals(placement)).count() <= 1) {
                deadEnd = true;
            }
        }
        return !deadEnd || random.nextDouble() <= HALLWAY_DEAD_END_CHANCE;
    }

    private static boolean isUnfinishedHallway(RoomPlacement placement, List<RoomLink> links) {
        return placement.room().definition().type() == RoomType.HALLWAY
                && links.stream().filter(link -> link.from().equals(placement) || link.to().equals(placement)).count() <= 1;
    }

    private static boolean isUnfinishedConnector(RoomPlacement placement, List<RoomLink> links) {
        return isConnector(placement) && links.stream()
                .filter(link -> link.from().equals(placement) || link.to().equals(placement)).count() <= 1;
    }

    private static void addCrossLinks(List<RoomPlacement> layout, List<RoomLink> links) {
        for (int firstIndex = 0; firstIndex < layout.size(); firstIndex++) {
            var first = layout.get(firstIndex);
            if (first.room().definition().type() == RoomType.TREASURE_ROOM || first.room().definition().type() == RoomType.BOSS_ROOM || first.room().definition().type() == RoomType.EXIT_ROOM) continue;
            for (int secondIndex = firstIndex + 1; secondIndex < layout.size(); secondIndex++) {
                var second = layout.get(secondIndex);
                if (second.room().definition().type() == RoomType.TREASURE_ROOM || second.room().definition().type() == RoomType.BOSS_ROOM || second.room().definition().type() == RoomType.EXIT_ROOM) continue;
                if (overlaps(first, second)) continue;
                for (var out : connections(first)) {
                    var direction = facing(first, out);
                    for (var in : connections(second)) {
                        if (!compatible(out, direction, in, facing(second, in))
                                || !first.at(out).relative(direction).equals(second.at(in))) continue;
                        boolean known = links.stream().anyMatch(link -> link.from().equals(first) && link.to().equals(second)
                                || link.from().equals(second) && link.to().equals(first));
                        if (!known) links.add(new RoomLink(first, second, List.of(first.at(out), second.at(in))));
                    }
                }
            }
        }
    }

    private static boolean tryPiece(RoomPlacement next, RoomLink link, List<List<RoomSnapshot>> pools, BlockPos origin,
                                    Selection bounds, Random random, List<RoomPlacement> layout, List<RoomLink> links, int[] attempts) {
        return tryPiece(next, link, pools, origin, bounds, random, layout, links, attempts, 0);
    }

    private static boolean tryPiece(RoomPlacement next, RoomLink link, List<List<RoomSnapshot>> pools, BlockPos origin,
                                    Selection bounds, Random random, List<RoomPlacement> layout, List<RoomLink> links,
                                    int[] attempts, int minimumExitDistance) {
        return tryPiece(next, link, pools, origin, bounds, random, layout, links, attempts, minimumExitDistance, true);
    }

    private static boolean tryPiece(RoomPlacement next, RoomLink link, List<List<RoomSnapshot>> pools, BlockPos origin,
                                    Selection bounds, Random random, List<RoomPlacement> layout, List<RoomLink> links,
                                    int[] attempts, int minimumExitDistance, boolean enforceHallwayRule) {
        if (--attempts[0] < 0 || !bounds.contains(next.origin()) || !bounds.contains(next.end())
                || layout.stream().anyMatch(existing -> overlaps(existing, next))) return false;
        layout.add(next);
        if (link != null) links.add(link);
        if (extend(pools, origin, bounds, random, layout, links, attempts, minimumExitDistance, enforceHallwayRule)) return true;
        layout.removeLast();
        if (link != null) links.removeLast();
        return false;
    }

    private static boolean compatible(RoomMarker out, Direction facing, RoomMarker in, Direction other) {
        return facing.getOpposite() == other && connectionId(out).equals(connectionId(in))
                && out.openingWidth() == in.openingWidth() && out.openingHeight() == in.openingHeight();
    }

    private static String connectionId(RoomMarker marker) {
        // older saved archive rooms predate themed connection ids
        return marker.connectionId().equals("floor_one") ? "forgotten_archives_1" : marker.connectionId();
    }

    private static List<RoomMarker> connections(RoomPlacement placement) {
        return placement.room().definition().markers().stream().filter(marker -> marker.type() == RoomMarkerType.CONNECTION).toList();
    }

    private static Direction facing(RoomPlacement placement, RoomMarker marker) {
        return Direction.byName(placement.rotation().facing(marker.facing()));
    }

    public static List<BlockPos> doorwayPositions(RoomPlacement placement, RoomMarker marker) {
        BlockPos pos = placement.at(marker);
        Direction direction = facing(placement, marker);
        int half = marker.openingWidth() / 2;
        List<BlockPos> positions = new ArrayList<>();
        for (int index = 0; index < marker.openingWidth() * marker.openingHeight(); index++) {
            int width = index % marker.openingWidth() - half;
            int height = index / marker.openingWidth();
            positions.add(pos.offset(Math.abs(direction.getStepZ()) * width, height, Math.abs(direction.getStepX()) * width));
        }
        return positions;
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
                if (parsed.is(AvariceBlocks.ROOM_CONTROLLER.get()) || parsed.is(AvariceBlocks.MINI_CONTROLLER.get()) || parsed.is(AvariceBlocks.ROOM_MARKER.get())) {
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
        switch (marker.type().name()) {
            case "CONNECTION" -> {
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
            case "POINT_OF_INTEREST" -> { if (!MiniStructures.selected(marker)) parse(level, marker.dataId()); else if (MiniStructures.candidates(List.copyOf(rooms.values()), marker.dataId()).isEmpty()) throw new IllegalArgumentException("Empty mini structure selection " + marker.dataId()); }
            case "MOB_SPAWN" -> { if (!marker.playerSpawn()) entityType(marker); }
            case "LOOT_SPAWN", "CHEST_SPAWN" -> {
                if (!marker.dataId().isBlank() && level.getServer().reloadableRegistries().lookup().lookupOrThrow(Registries.LOOT_TABLE)
                        .get(loot(marker)).isEmpty()) throw new IllegalArgumentException("Unknown loot table " + marker.dataId());
            }
            case "SUBSTRUCTURE_SPAWN" -> {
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
            } else if (MiniStructures.selected(marker)) {
                var candidates = MiniStructures.candidates(List.copyOf(rooms.values()), marker.dataId());
                if (candidates.isEmpty()) throw new IllegalArgumentException("Empty mini structure selection " + marker.dataId());
                for (var candidate : candidates) depth = Math.max(depth, 1 + validateTree(RoomLibrary.key(candidate), rooms, ancestors, depths));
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
            if (result.size() > 512 || budget > RoomStore.MAX_BLOCKS) throw new IllegalArgumentException("Tower placement budget exceeded");
            for (var marker : parent.room().definition().markers()) {
                if (marker.type() != RoomMarkerType.SUBSTRUCTURE_SPAWN && !MiniStructures.selected(marker)) continue;
                var pool = MiniStructures.selected(marker) ? MiniStructures.candidates(rooms, marker.dataId()) : List.of(catalogue.get(marker.dataId()));
                if (pool.isEmpty()) throw new IllegalArgumentException("Empty mini structure selection " + marker.dataId());
                var room = pool.get(Math.floorMod(parent.at(marker).hashCode(), pool.size()));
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

    public static int spawnMobs(ServerLevel level, RoomPlacement placement, RoomMarker marker, int floor,
                                String mobTag, String floorMobTag) {
        return spawnMobs(level, placement, marker, floor, mobTag, floorMobTag, 0);
    }
    public static int spawnMobs(ServerLevel level, RoomPlacement placement, RoomMarker marker, int floor,
                                String mobTag, String floorMobTag, double eliteBonus) {
        return spawnMobs(level, placement, marker, floor, mobTag, floorMobTag, eliteBonus, null);
    }
    public static int spawnMobs(ServerLevel level, RoomPlacement placement, RoomMarker marker, int floor,
                                String mobTag, String floorMobTag, double eliteBonus, java.util.UUID runId) {
        if (marker.playerSpawn()) return 0;
        var manager = com.revilodev.avarice.dungeon.DungeonRunManager.get(level.getServer());
        var modifiers = runId == null ? com.revilodev.avarice.dungeon.DungeonDeck.Modifiers.empty() : manager.lootModifiers(runId);
        var mobTypes = MobPool.resolve(marker.dataId());
        var random = level.getRandom();
        int count = marker.dataId().equals("pool:boss") ? 1 : com.revilodev.avarice.dungeon.PatchQuantity.roll(random, floor,
                modifiers.enemyCountMultiplier(), runId == null ? 1 : manager.towerPlayers(runId, floor).size());
        int spawned = 0;
        var candidates = new ArrayList<BlockPos>();
        var center = placement.at(marker);
        for (int x = -marker.radius(); x <= marker.radius(); x++) for (int z = -marker.radius(); z <= marker.radius(); z++)
            if (x * x + z * z <= marker.radius() * marker.radius()) candidates.add(center.offset(x, 0, z));
        java.util.Collections.shuffle(candidates, new Random(random.nextLong()));
        for (var spawnPos : candidates) {
            if (spawned >= count) break;
            var entity = mobTypes.get(random.nextInt(mobTypes.size())).create(level, EntitySpawnReason.STRUCTURE);
            if (entity == null) continue;
            var surface = mobGround(level, spawnPos, placement.origin().getY() - 1);
            if (surface.isEmpty()) continue;
            entity.snapTo(spawnPos.getX() + 0.5, surface.getAsDouble(), spawnPos.getZ() + 0.5,
                    facing(placement, marker).toYRot(), 0);
            if (!level.noCollision(entity)) continue;
            entity.addTag(floorMobTag);
            entity.addTag(mobTag);
            if (entity instanceof net.minecraft.world.entity.Mob mob) {
                mob.setPersistenceRequired();
                if (runId != null) mob.getPersistentData().putString("avarice_deck_run", runId.toString());
                var health = mob.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH);
                if (health != null && floor == 1) {
                    health.addPermanentModifier(new net.minecraft.world.entity.ai.attributes.AttributeModifier(net.minecraft.resources.Identifier.parse("avarice:floor_health"), .5, net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
                    mob.setHealth(mob.getMaxHealth());
                }
                if (health != null && modifiers.healthMultiplier() != 1) {
                    health.addPermanentModifier(new net.minecraft.world.entity.ai.attributes.AttributeModifier(net.minecraft.resources.Identifier.parse("avarice:deck_health"), modifiers.healthMultiplier() - 1, net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
                    mob.setHealth(mob.getMaxHealth());
                }
                var speed = mob.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED);
                if (speed != null && modifiers.speedMultiplier() != 1) speed.addPermanentModifier(new net.minecraft.world.entity.ai.attributes.AttributeModifier(net.minecraft.resources.Identifier.parse("avarice:deck_speed"), modifiers.speedMultiplier() - 1, net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
                var attack = mob.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE);
                if (attack != null) attack.addPermanentModifier(new net.minecraft.world.entity.ai.attributes.AttributeModifier(net.minecraft.resources.Identifier.parse("avarice:dungeon_damage"), .1, net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
                if (marker.dataId().equals("pool:boss")) com.revilodev.avarice.combat.Bosses.apply(mob, floor);
                else if (random.nextDouble() < com.revilodev.avarice.combat.Elites.chance(eliteBonus)) com.revilodev.avarice.combat.Elites.apply(mob);
            }
            if (entity instanceof net.minecraft.world.entity.Mob mob) com.revilodev.avarice.combat.Armaments.equip(mob, runId == null ? 0 : manager.cardBonus(runId, com.revilodev.avarice.dungeon.DungeonDeck.CardType.MOB_WEAPONRY), runId == null ? 1 : Math.max(0, 1 + manager.cardBonus(runId, com.revilodev.avarice.dungeon.DungeonDeck.CardType.LESS_MOB_WEAPONS)));
            if (!level.noCollision(entity)) continue;
            if (level.addFreshEntity(entity)) spawned++;
        }
        return spawned;
    }

    public static java.util.OptionalDouble mobGround(net.minecraft.world.level.Level level, BlockPos start, int bottom) {
        for (int y = start.getY(); y >= Math.max(bottom, level.getMinY()); y--) {
            var pos = new BlockPos(start.getX(), y, start.getZ());
            var state = level.getBlockState(pos);
            if (!state.getFluidState().isEmpty()) return java.util.OptionalDouble.empty();
            var shape = state.getCollisionShape(level, pos);
            if (!shape.isEmpty()) return java.util.OptionalDouble.of(y + shape.max(Direction.Axis.Y));
        }
        return java.util.OptionalDouble.empty();
    }

    public static RoomTasks.Step runtimeMarkers(ServerLevel level, List<RoomPlacement> rooms, FloorLayout layout, long seed, String mobTag) {
        return runtimeMarkers(level, rooms, layout, seed, mobTag, 1);
    }

    public static RoomTasks.Step runtimeMarkers(ServerLevel level, List<RoomPlacement> rooms, FloorLayout layout, long seed,
                                                String mobTag, int floor) {
        return runtimeMarkers(level, rooms, layout, seed, mobTag, floor, 0, 1);
    }
    public static RoomTasks.Step runtimeMarkers(ServerLevel level, List<RoomPlacement> rooms, FloorLayout layout, long seed,
                                                String mobTag, int floor, double chanceBonus, double quantity) {
        return runtimeMarkers(level, rooms, layout, seed, mobTag, floor, chanceBonus, quantity, (pos, treasure) -> { });
    }
    public static RoomTasks.Step runtimeMarkers(ServerLevel level, List<RoomPlacement> rooms, FloorLayout layout, long seed,
                                                String mobTag, int floor, double chanceBonus, double quantity,
                                                java.util.function.BiConsumer<BlockPos, Boolean> cratePlaced) {
        return runtimeMarkers(level, rooms, layout, seed, mobTag, floor, chanceBonus, quantity, cratePlaced, 0);
    }
    public static RoomTasks.Step runtimeMarkers(ServerLevel level, List<RoomPlacement> rooms, FloorLayout layout, long seed,
                                                String mobTag, int floor, double chanceBonus, double quantity,
                                                java.util.function.BiConsumer<BlockPos, Boolean> cratePlaced, int extraCrates) {
        var openings = new HashSet<BlockPos>();
        for (var link : layout.links()) openings.addAll(link.path());
        var work = new ArrayList<RoomTasks.Step>();
        for (int roomIndex = 0; roomIndex < rooms.size(); roomIndex++) {
            var placement = rooms.get(roomIndex);
            for (var marker : placement.room().definition().markers()) {
                var pos = placement.at(marker);
                switch (marker.type().name()) {
                    case "CONNECTION" -> {
                        boolean open = openings.contains(pos);
                        if (!open && placement.room().definition().type() != RoomType.TREASURE_ROOM && placement.room().definition().type() != RoomType.BOSS_ROOM && marker.dataId().isBlank() && Doorways.get(level.getServer()).block(marker.connectionId(), null) == null && Doorways.get(level.getServer()).block(Integer.toString(floor), null) == null) continue;
                        var state = open ? Blocks.AIR.defaultBlockState() : Doorways.get(level.getServer()).block(Integer.toString(floor), Doorways.get(level.getServer()).block(marker.connectionId(), marker.dataId().isBlank() ? Blocks.STONE_BRICKS.defaultBlockState() : parse(level, marker.dataId()))).rotate(Rotation.valueOf(placement.rotation().name()));
                        var direction = facing(placement, marker);
                        int half = marker.openingWidth() / 2;
                        work.add(new DoorStep(level, pos, direction, state, marker.openingWidth(), marker.openingHeight()));
                    }
                    case "POINT_OF_INTEREST" -> { if (MiniStructures.selected(marker)) continue; work.add(() -> {
                        var state = parse(level, marker.dataId()).rotate(Rotation.valueOf(placement.rotation().name()));
                        boolean treasure = layout.rooms().stream().anyMatch(room -> room.room().definition().type() == RoomType.TREASURE_ROOM && room.contains(pos));
                        int count = state.is(AvariceBlocks.COIN_PILE.get()) || state.is(AvariceBlocks.LOOT_CRATE.get())
                                ? com.revilodev.avarice.dungeon.PatchQuantity.roll(level.getRandom(), floor, treasure ? 1.5 : 1) : 1;
                        for (var patchPos : patchPositions(level, pos, count, 3, level.getRandom())) {
                            level.setBlock(patchPos, state, Block.UPDATE_ALL);
                            if (state.is(AvariceBlocks.LOOT_CRATE.get())) cratePlaced.accept(patchPos, treasure);
                        }
                        return true;
                    }); }
                    case "LOOT_SPAWN", "CHEST_SPAWN" -> work.add(() -> {
                        if (level.getRandom().nextDouble() >= Math.clamp(marker.spawnPercent() / 100.0 + chanceBonus, 0, 1)) return true;
                        boolean treasure = marker.lootType().equals("treasure") || layout.rooms().stream().anyMatch(room -> room.room().definition().type() == RoomType.TREASURE_ROOM && room.contains(pos));
                        int count = com.revilodev.avarice.dungeon.PatchQuantity.roll(level.getRandom(), floor, quantity * (treasure ? 1.5 : 1));
                        var companions = new ArrayList<BlockPos>();
                        var coinAnchors = new ArrayList<BlockPos>();
                        for (var spawnPos : patchPositions(level, pos, count, marker.radius(), level.getRandom())) {
                            var loot = LootSpawn.roll(marker, level.getRandom());
                            if (loot.category().equals("coins")) {
                                level.setBlock(spawnPos, AvariceBlocks.COIN_PILE.get().defaultBlockState(), Block.UPDATE_ALL);
                                continue;
                            }
                            if (loot.category().equals(LootSpawn.BOOKS) && !loot.companion()) {
                                level.setBlock(spawnPos, AvariceBlocks.KNOWLEDGE_BOOK_BLOCK.get().defaultBlockState(), Block.UPDATE_ALL);
                                continue;
                            }
                            var state = AvariceBlocks.LOOT_CRATE.get().defaultBlockState();
                            if (!loot.category().equals("any") && !loot.category().equals("treasure") && !loot.companion()) {
                                state = state.setValue(com.revilodev.avarice.world.block.LootCrateBlock.RARITY,
                                        com.revilodev.avarice.world.block.LootboxRarity.valueOf(loot.category().toUpperCase(java.util.Locale.ROOT)));
                            }
                            level.setBlock(spawnPos, state, Block.UPDATE_ALL);
                            cratePlaced.accept(spawnPos, treasure);
                            coinAnchors.add(spawnPos);
                            if (loot.companion()) companions.add(spawnPos);
                        }
                        // place companions after crates so later crate positions cannot overwrite books
                        for (var anchor : companions) {
                            for (var bookPos : patchPositions(level, anchor, 1, 3, level.getRandom())) {
                                if (level.getBlockState(bookPos).isAir())
                                    level.setBlock(bookPos, AvariceBlocks.KNOWLEDGE_BOOK_BLOCK.get().defaultBlockState(), Block.UPDATE_ALL);
                            }
                        }
                        for (var anchor : coinAnchors) {
                            for (var coinPos : patchPositions(level, anchor, 2, 3, level.getRandom())) {
                                if (level.isEmptyBlock(coinPos)) level.setBlock(coinPos, AvariceBlocks.COIN_PILE.get().defaultBlockState(), Block.UPDATE_ALL);
                            }
                        }
                        return true;
                    });
                    case "MOB_SPAWN" -> { }
                    case "SUBSTRUCTURE_SPAWN" -> { }
                    default -> throw new IllegalArgumentException("unknown marker type " + marker.type());
                }
            }
        }
        return new MarkerSteps(work.iterator());
    }

    private static final class DoorStep implements RoomTasks.Step {
        private final ServerLevel level;
        private final BlockPos pos;
        private final Direction direction;
        private final BlockState state;
        private final int width, height;
        private int index;
        private DoorStep(ServerLevel level, BlockPos pos, Direction direction, BlockState state, int width, int height) {
            this.level = level; this.pos = pos; this.direction = direction; this.state = state; this.width = width; this.height = height;
        }
        public boolean advance() {
            int w = index % width - width / 2, h = index++ / width;
            level.setBlock(pos.offset(Math.abs(direction.getStepZ()) * w, h, Math.abs(direction.getStepX()) * w), state, Block.UPDATE_ALL);
            return index == width * height;
        }
    }
    private static final class MarkerSteps implements RoomTasks.Step {
        private final java.util.Iterator<RoomTasks.Step> remaining;
        private RoomTasks.Step current;
        private MarkerSteps(java.util.Iterator<RoomTasks.Step> remaining) { this.remaining = remaining; }
        public boolean advance() {
            if (current == null && remaining.hasNext()) current = remaining.next();
            if (current == null) return true;
            if (current.advance()) current = null;
            return current == null && !remaining.hasNext();
        }
    }

    private static RoomSnapshot bossRoom(RoomSnapshot room) {
        var d = room.definition();
        var markers = new ArrayList<>(d.markers().stream().filter(m -> m.type() != RoomMarkerType.MOB_SPAWN).toList());
        markers.add(new RoomMarker(RoomMarkerType.MOB_SPAWN, d.width() / 2, d.height() - 2, d.depth() / 2, "north", "pool:boss", "", 1, 1, 5, 0, "any"));
        return new RoomSnapshot(new RoomDefinition(d.formatVersion(), d.id(), RoomType.BOSS_ROOM, d.width(), d.height(), d.depth(), d.originX(), d.originY(), d.originZ(), d.palette(), markers, d.allowedRotations(), d.tags(), d.selectionWeight(), d.theme(), d.name(), d.variant()), room.blocks());
    }

    private static List<BlockPos> patchPositions(ServerLevel level, BlockPos center, int count, int radius,
                                                 net.minecraft.util.RandomSource random) {
        var candidates = new ArrayList<BlockPos>();
        int range = Math.max(1, radius);
        for (int x = -range; x <= range; x++) for (int z = -range; z <= range; z++) {
            if (x * x + z * z <= range * range) candidates.add(center.offset(x, 0, z));
        }
        java.util.Collections.shuffle(candidates, new Random(random.nextLong()));
        candidates.sort(java.util.Comparator.comparingInt(pos -> pos.distManhattan(center)));
        var result = new ArrayList<BlockPos>();
        for (var candidate : candidates) {
            if (result.size() >= count || !level.getBlockState(candidate).isAir()
                    || !clearSpawnPath(level, center, candidate)
                    || !level.getBlockState(candidate.below()).isFaceSturdy(level, candidate.below(), Direction.UP)) continue;
            result.add(candidate);
        }
        if (result.isEmpty()) result.add(center);
        return result;
    }

    private static boolean clearSpawnPath(ServerLevel level, BlockPos center, BlockPos target) {
        int deltaX = target.getX() - center.getX();
        int deltaZ = target.getZ() - center.getZ();
        int steps = Math.max(Math.abs(deltaX), Math.abs(deltaZ));
        for (int step = 1; step < steps; step++) {
            int x = Mth.floor(center.getX() + deltaX * step / (double) steps);
            int z = Mth.floor(center.getZ() + deltaZ * step / (double) steps);
            BlockPos position = new BlockPos(x, center.getY(), z);
            if (blocksSpawnPath(level, position) || blocksSpawnPath(level, position.above())) return false;
        }
        return true;
    }

    private static boolean blocksSpawnPath(ServerLevel level, BlockPos position) {
        return !level.getBlockState(position).getCollisionShape(level, position).isEmpty();
    }

    private static net.minecraft.world.entity.EntityType<?> entityType(RoomMarker marker) {
        return MobPool.resolve(marker.dataId()).get(0);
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

    private record BranchingLayout(List<RoomPlacement> rooms, List<RoomLink> links) { }

    private record PlacementOption(RoomPlacement parent, RoomPlacement placement, RoomMarker out,
                                   RoomMarker in, int score) { }

    private record ConnectionPoint(BlockPos position, String id, int width, int height, Direction facing) { }

    private record Weighted(RoomSnapshot room, double key) { }
}

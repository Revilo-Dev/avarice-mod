package com.revilodev.avarice.room;

import com.revilodev.avarice.network.Network;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.entity.EntityTypeTest;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;

@EventBusSubscriber(modid = "avarice")
public final class RoomCombat {
    private static final int ACTIVATION_RADIUS = 12;
    private static final Map<MinecraftServer, List<Encounter>> ENCOUNTERS = new WeakHashMap<>();
    private static final Map<MinecraftServer, Map<UUID, Boolean>> VISIBLE = new WeakHashMap<>();

    private RoomCombat() { }

    public static void register(MinecraftServer server, UUID runId, ServerLevel level, List<RoomPlacement> rooms,
                                FloorLayout layout, String mobTag, int floor) {
        clearRun(server, runId);
        List<Encounter> encounters = new ArrayList<>();
        for (int roomIndex = 0; roomIndex < rooms.size(); roomIndex++) {
            RoomPlacement room = rooms.get(roomIndex);
            List<MobSpawn> spawns = room.room().definition().markers().stream()
                    .filter(marker -> marker.type() == RoomMarkerType.MOB_SPAWN && !marker.playerSpawn())
                    .map(marker -> new MobSpawn(room, marker))
                    .toList();
            if (spawns.isEmpty()) continue;
            List<BlockPos> doorways = new ArrayList<>();
            for (RoomMarker marker : room.room().definition().markers()) {
                if (marker.type() != RoomMarkerType.CONNECTION) continue;
                boolean linked = layout.links().stream().anyMatch(link ->
                        (link.from().equals(room) || link.to().equals(room)) && link.path().contains(room.at(marker)));
                if (linked) doorways.addAll(RoomAssembler.doorwayPositions(room, marker));
            }
            var exitDoors = new ArrayList<BlockPos>();
            if (room.room().definition().type() == RoomType.BOSS_ROOM) {
                for (var exit : layout.rooms()) if (exit.room().definition().type() == RoomType.EXIT_ROOM)
                    for (var marker : exit.room().definition().markers()) if (marker.type() == RoomMarkerType.CONNECTION)
                        exitDoors.addAll(RoomAssembler.doorwayPositions(exit, marker));
            }
            encounters.add(new Encounter(runId, level, room, mobTag + "_room_" + roomIndex, mobTag,
                    List.copyOf(doorways), List.copyOf(spawns), floor, exitDoors));
        }
        ENCOUNTERS.computeIfAbsent(server, ignored -> new ArrayList<>()).addAll(encounters);
    }

    @SubscribeEvent public static void bossDied(net.neoforged.neoforge.event.entity.living.LivingDeathEvent event) {
        if (!(event.getEntity().level() instanceof ServerLevel level) || !event.getEntity().entityTags().contains("avarice_boss")) return;
        for (var encounter : ENCOUNTERS.getOrDefault(level.getServer(), List.of()))
            if (event.getEntity().entityTags().contains(encounter.mobTag())) {
                encounter.bossDefeated = true;
                com.revilodev.avarice.dungeon.Summons.get(level.getServer()).bossDefeated(encounter.runId(), encounter.floor());
            }
    }

    public static boolean locked(ServerLevel level, BlockPos pos) {
        return ENCOUNTERS.getOrDefault(level.getServer(), List.of()).stream().anyMatch(e -> e.level == level && e.previousDoors.containsKey(pos));
    }

    public static void clearRun(MinecraftServer server, UUID runId) {
        var encounters = ENCOUNTERS.get(server);
        if (encounters == null) return;
        for (var encounter : encounters) if (encounter.runId().equals(runId)) encounter.restoreDoors();
        encounters.removeIf(encounter -> encounter.runId().equals(runId));
        if (encounters.isEmpty()) ENCOUNTERS.remove(server);
    }

    @SubscribeEvent
    public static void tick(ServerTickEvent.Post event) {
        var encounters = ENCOUNTERS.get(event.getServer());
        if (encounters == null || encounters.isEmpty()) return;
        var seen = new java.util.HashSet<UUID>();
        for (Encounter encounter : List.copyOf(encounters)) update(event.getServer(), encounter, seen);
        var visible = VISIBLE.computeIfAbsent(event.getServer(), ignored -> new HashMap<>());
        for (UUID playerId : new java.util.HashSet<>(visible.keySet())) {
            if (!seen.contains(playerId)) {
                ServerPlayer player = event.getServer().getPlayerList().getPlayer(playerId);
                if (player != null) Network.sendEnemyCounter(player, false, 0);
                visible.remove(playerId);
            }
        }
    }

    private static void update(MinecraftServer server, Encounter encounter, java.util.Set<UUID> seen) {
        if (!com.revilodev.avarice.dungeon.DungeonRunManager.get(server).combatReady(encounter.runId())) return;
        if (!encounter.spawned() && isApproaching(server, encounter)) {
            int spawned = 0;
            for (MobSpawn spawn : encounter.spawns()) {
                spawned += RoomAssembler.spawnMobs(encounter.level(), spawn.room(), spawn.marker(), encounter.floor(),
                        encounter.mobTag(), encounter.floorMobTag(), com.revilodev.avarice.dungeon.DungeonRunManager.get(server).eliteBonus(encounter.runId()), encounter.runId());
            }
            encounter.spawned(spawned > 0 || encounter.room().room().definition().type() != RoomType.BOSS_ROOM);
        }
        int remaining = encounter.level().getEntities(EntityTypeTest.forClass(Entity.class),
                entity -> entity.entityTags().contains(encounter.mobTag())).size();
        if (encounter.spawned() && !encounter.bossDefeated && encounter.room().room().definition().type() == RoomType.BOSS_ROOM && remaining == 0) remaining = 1;
        if (encounter.spawned() && remaining == 0) encounter.restoreDoors();
        if (!encounter.spawned() || remaining > 0) encounter.lockExit();
        if (encounter.entered() && remaining > 0) encounter.closeDoors(server);
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            if (player.level() != encounter.level() || !encounter.room().contains(player.blockPosition())) continue;
            if (remaining > 0 && !encounter.entered() && inside(encounter.room(), player)
                    && com.revilodev.avarice.dungeon.DungeonRunManager.get(server).participant(encounter.runId(), player.getUUID())) {
                encounter.entered(true);
                encounter.closeDoors(server);
            }
            boolean active = encounter.entered() && remaining > 0;
            Network.sendEnemyCounter(player, active, remaining);
            if (active) {
                seen.add(player.getUUID());
                VISIBLE.computeIfAbsent(server, ignored -> new HashMap<>()).put(player.getUUID(), true);
            }
        }
    }

    private static boolean isApproaching(MinecraftServer server, Encounter encounter) {
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            if (player.level() != encounter.level()) continue;
            if (!com.revilodev.avarice.dungeon.DungeonRunManager.get(server).participant(encounter.runId(), player.getUUID())) continue;
            if (encounter.room().room().definition().type() == RoomType.BOSS_ROOM) {
                if (inside(encounter.room(), player)) return true;
                continue;
            }
            BlockPos pos = player.blockPosition();
            BlockPos origin = encounter.room().origin();
            BlockPos end = encounter.room().end();
            if (pos.getX() >= origin.getX() - ACTIVATION_RADIUS && pos.getX() <= end.getX() + ACTIVATION_RADIUS
                    && pos.getY() >= origin.getY() - ACTIVATION_RADIUS && pos.getY() <= end.getY() + ACTIVATION_RADIUS
                    && pos.getZ() >= origin.getZ() - ACTIVATION_RADIUS && pos.getZ() <= end.getZ() + ACTIVATION_RADIUS) {
                return true;
            }
        }
        return false;
    }

    public static boolean inside(RoomPlacement room, ServerPlayer player) {
        if (!room.contains(player.blockPosition())) return false;
        return room.room().definition().markers().stream().filter(marker -> marker.type() == RoomMarkerType.CONNECTION)
                .flatMap(marker -> RoomAssembler.doorwayPositions(room, marker).stream())
                .noneMatch(pos -> new net.minecraft.world.phys.AABB(pos).inflate(.75).intersects(player.getBoundingBox()));
    }

    private record MobSpawn(RoomPlacement room, RoomMarker marker) { }

    private static final class Encounter {
        private final UUID runId;
        private final ServerLevel level;
        private final RoomPlacement room;
        private final String mobTag;
        private final String floorMobTag;
        private final Map<BlockPos, net.minecraft.world.level.block.state.BlockState> previousDoors = new HashMap<>();
        private final List<BlockPos> doorways;
        private final List<BlockPos> exitDoors;
        private void lockExit() {
            for (var pos : exitDoors) {
                previousDoors.putIfAbsent(pos, level.getBlockState(pos));
                level.setBlock(pos, net.minecraft.world.level.block.Blocks.IRON_BARS.defaultBlockState(), net.minecraft.world.level.block.Block.UPDATE_ALL);
            }
        }
        private void closeDoors(MinecraftServer server) {
            if (server.getPlayerList().getPlayers().stream().anyMatch(player -> player.level() == level && doorways.stream()
                    .anyMatch(pos -> new net.minecraft.world.phys.AABB(pos).inflate(.35).intersects(player.getBoundingBox())))) return;
            String group = room.room().definition().markers().stream().filter(marker -> marker.type() == RoomMarkerType.CONNECTION)
                    .map(RoomMarker::connectionId).findFirst().orElse("");
            var block = Doorways.get(server).block(Integer.toString(floor), Doorways.get(server).block(group, null));
            if (block == null && room.room().definition().type() == RoomType.BOSS_ROOM) block = net.minecraft.world.level.block.Blocks.IRON_BARS.defaultBlockState();
            if (block == null) return;
            for (var pos : doorways) {
                previousDoors.putIfAbsent(pos, level.getBlockState(pos));
                if (!level.getBlockState(pos).equals(block)) level.setBlock(pos, block, net.minecraft.world.level.block.Block.UPDATE_ALL);
            }
        }
        private void restoreDoors() {
            previousDoors.forEach((pos, block) -> level.setBlock(pos, block, net.minecraft.world.level.block.Block.UPDATE_ALL));
            previousDoors.clear();
        }
        private final List<MobSpawn> spawns;
        private final int floor;
        private boolean entered;
        private boolean spawned;
        private boolean bossDefeated;

        private Encounter(UUID runId, ServerLevel level, RoomPlacement room, String mobTag, String floorMobTag,
                          List<BlockPos> doorways, List<MobSpawn> spawns, int floor, List<BlockPos> exitDoors) {
            this.runId = runId;
            this.level = level;
            this.room = room;
            this.mobTag = mobTag;
            this.floorMobTag = floorMobTag;
            this.doorways = doorways;
            this.exitDoors = List.copyOf(exitDoors);
            this.spawns = spawns;
            this.floor = floor;
        }

        private UUID runId() { return runId; }
        private ServerLevel level() { return level; }
        private RoomPlacement room() { return room; }
        private String mobTag() { return mobTag; }
        private String floorMobTag() { return floorMobTag; }
        private List<BlockPos> doorways() { return doorways; }
        private List<MobSpawn> spawns() { return spawns; }
        private int floor() { return floor; }
        private boolean entered() { return entered; }
        private void entered(boolean value) { entered = value; }
        private boolean spawned() { return spawned; }
        private void spawned(boolean value) { spawned = value; }
    }
}

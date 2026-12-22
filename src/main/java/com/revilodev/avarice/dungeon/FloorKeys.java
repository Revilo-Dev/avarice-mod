package com.revilodev.avarice.dungeon;

import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;
import com.mojang.serialization.Codec;
import com.revilodev.avarice.room.*;
import com.revilodev.avarice.registry.AvariceBlocks;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;

@EventBusSubscriber(modid = "avarice")
public final class FloorKeys extends SavedData {
    private static final Gson GSON = new Gson();
    static final Codec<FloorKeys> CODEC = Codec.STRING.xmap(FloorKeys::read, data -> GSON.toJson(data.runs));
    private static final SavedDataType<FloorKeys> TYPE = new SavedDataType<>(Identifier.parse("avarice:floor_keys"), FloorKeys::new, CODEC);
    private static final Map<UUID, com.revilodev.avarice.network.KeysPayload> SENT = new HashMap<>();
    private final Map<String, State> runs = new TreeMap<>();
    public record Lock(String room, List<Long> cells) { }
    public record Site(BlockPos pos, boolean treasure) { }
    public record Plan(List<Lock> locks, List<RoomPlacement> accessible, List<BlockPos> fallback, List<RoomPlacement> treasures) { }
    private static final class State {
        int floor;
        int keys;
        List<Lock> locks = new ArrayList<>();
        Map<String, Integer> crates = new TreeMap<>();
        Set<Long> treasure = new HashSet<>();
    }
    private static FloorKeys read(String text) {
        var data = new FloorKeys();
        Map<String, State> saved = GSON.fromJson(text, new TypeToken<Map<String, State>>() { }.getType());
        if (saved != null) data.runs.putAll(saved);
        return data;
    }
    static FloorKeys get(ServerLevel level) { return level.getDataStorage().computeIfAbsent(TYPE); }

    public static Plan plan(FloorLayout layout, List<RoomPlacement> expanded) {
        var lockedLinks = layout.links().stream().filter(link -> connection(link.from(), link.path().getFirst()).locked()
                || connection(link.to(), link.path().getLast()).locked()).toList();
        var reachable = new LinkedHashSet<RoomPlacement>();
        reachable.add(layout.rooms().getFirst());
        boolean changed;
        do {
            changed = false;
            for (var link : layout.links()) {
                if (lockedLinks.contains(link)) continue;
                if (reachable.contains(link.from()) && ordinary(link.to())) changed |= reachable.add(link.to());
                if (reachable.contains(link.to()) && ordinary(link.from())) changed |= reachable.add(link.from());
            }
        } while (changed);
        var locks = new ArrayList<Lock>();
        for (var room : layout.rooms()) {
            var type = room.room().definition().type();
            if (type == RoomType.TREASURE_ROOM && layout.links().stream().filter(link -> link.from().equals(room) || link.to().equals(room)).count() != 1)
                throw new LayoutFailure("Treasure room blocks a route: " + RoomLibrary.key(room.room()), "Treasure rooms must have one entrance and no outgoing links");
        }
        for (var entrance : lockedLinks) {
            var cells = new LinkedHashSet<Long>();
            for (var side : List.of(entrance.from(), entrance.to())) {
                var endpoint = side.equals(entrance.from()) ? entrance.path().getFirst() : entrance.path().getLast();
                var marker = connection(side, endpoint);
                RoomAssembler.doorwayPositions(side, marker).forEach(pos -> cells.add(pos.asLong()));
            }
            locks.add(new Lock(RoomLibrary.key(entrance.to().room()) + "@" + entrance.path().getLast().toShortString(), List.copyOf(cells)));
        }
        var fallback = new ArrayList<BlockPos>();
        for (var room : expanded) for (var marker : room.room().definition().markers()) {
            if (marker.lootType().equals("treasure") || marker.type() != RoomMarkerType.LOOT_SPAWN && !(marker.type() == RoomMarkerType.POINT_OF_INTEREST && marker.dataId().equals("avarice:loot_crate"))) continue;
            var pos = room.at(marker);
            if (reachable.stream().anyMatch(root -> root.contains(pos))) fallback.add(pos);
        }
        for (var room : expanded) for (var block : room.room().blocks()) {
            if (!room.room().definition().palette().get(block.paletteIndex()).startsWith("avarice:loot_crate")) continue;
            var pos = room.at(block.x(), block.y(), block.z());
            if (reachable.stream().anyMatch(root -> root.contains(pos))) fallback.add(pos);
        }
        if (!locks.isEmpty() && fallback.isEmpty()) throw new LayoutFailure("No reachable loot markers for guaranteed keys",
                "Add a non-treasure loot marker before the first locked door\nReachable rooms: " + reachable.stream().map(room -> RoomLibrary.key(room.room())).toList()
                        + "\nLocked doors: " + locks.stream().map(Lock::room).toList());
        return new Plan(List.copyOf(locks), List.copyOf(reachable), List.copyOf(fallback), expanded.stream().filter(room -> layout.rooms().stream()
                .anyMatch(root -> root.room().definition().type() == RoomType.TREASURE_ROOM && root.contains(room.origin()))).toList());
    }
    private static RoomMarker connection(RoomPlacement room, BlockPos endpoint) {
        return room.room().definition().markers().stream().filter(marker -> marker.type() == RoomMarkerType.CONNECTION && room.at(marker).equals(endpoint)).findFirst()
                .orElseThrow(() -> new LayoutFailure("Missing door marker at " + endpoint.toShortString(), "Structure: " + RoomLibrary.key(room.room())));
    }
    private static boolean ordinary(RoomPlacement room) {
        return room.room().definition().type() != RoomType.TREASURE_ROOM;
    }
    public static Map<Long, Integer> distribute(List<Long> crates, int keys, long seed) {
        if (keys < 0 || keys > 512 || keys > 0 && crates.isEmpty()) throw new IllegalArgumentException("not enough reachable crates for keys");
        var shuffled = new ArrayList<>(new TreeSet<>(crates));
        Collections.shuffle(shuffled, new Random(seed));
        var result = new TreeMap<Long, Integer>();
        for (int index = 0; index < keys; index++) result.merge(shuffled.get(index % shuffled.size()), 1, Integer::sum);
        return Map.copyOf(result);
    }
    public static void install(ServerLevel level, UUID run, int floor, Plan plan, List<Site> sites, long seed) {
        var state = new State();
        state.floor = floor;
        state.locks.addAll(plan.locks());
        var eligible = new ArrayList<Long>();
        for (var site : sites) {
            if (!level.getBlockState(site.pos()).is(AvariceBlocks.LOOT_CRATE.get())) continue;
            boolean treasure = site.treasure();
            if (treasure) state.treasure.add(site.pos().asLong());
            else if (plan.accessible().stream().anyMatch(room -> room.contains(site.pos()))) eligible.add(site.pos().asLong());
        }
        for (var pos : plan.fallback()) if (level.getBlockState(pos).is(AvariceBlocks.LOOT_CRATE.get()) && !state.treasure.contains(pos.asLong())) eligible.add(pos.asLong());
        for (var room : plan.treasures()) for (var block : room.room().blocks()) {
            if (!room.room().definition().palette().get(block.paletteIndex()).startsWith("avarice:loot_crate")) continue;
            var pos = room.at(block.x(), block.y(), block.z());
            if (level.getBlockState(pos).is(AvariceBlocks.LOOT_CRATE.get())) state.treasure.add(pos.asLong());
        }
        if (eligible.isEmpty() && !plan.locks().isEmpty()) {
            search: for (var center : plan.fallback()) for (int radius = 0; radius <= 3; radius++) {
                for (int x = -radius; x <= radius; x++) for (int z = -radius; z <= radius; z++) {
                    var pos = center.offset(x, 0, z);
                    if (!level.getBlockState(pos).isAir() || level.getBlockState(pos.below()).isAir()
                            || plan.accessible().stream().noneMatch(room -> room.contains(pos))) continue;
                    level.setBlock(pos, AvariceBlocks.LOOT_CRATE.get().defaultBlockState(), Block.UPDATE_ALL);
                    eligible.add(pos.asLong());
                    break search;
                }
            }
        }
        if (eligible.isEmpty() && !plan.locks().isEmpty()) throw new IllegalStateException("No safe crate position for guaranteed keys; check loot marker ground in reachable rooms");
        distribute(eligible, plan.locks().size(), seed).forEach((pos, count) -> state.crates.put(Long.toString(pos), count));
        var data = get(level);
        data.runs.put(run.toString(), state);
        data.setDirty();
        for (var lock : state.locks) for (long cell : lock.cells()) level.setBlock(BlockPos.of(cell), Blocks.IRON_BARS.defaultBlockState(), Block.UPDATE_ALL);
    }
    public static boolean treasure(ServerLevel level, BlockPos pos) { return get(level).runs.values().stream().anyMatch(state -> state.treasure.contains(pos.asLong())); }
    public static void collect(ServerLevel level, BlockPos pos, ServerPlayer player) {
        var manager = DungeonRunManager.get(level.getServer());
        var run = manager.findActiveRun(player.getUUID()).orElse(null);
        var data = get(level);
        var state = run == null ? null : data.runs.get(run.runId().toString());
        if (state == null || state.floor != run.currentFloor()) return;
        int amount = state.crates.getOrDefault(Long.toString(pos.asLong()), 0);
        if (amount == 0) return;
        state.crates.remove(Long.toString(pos.asLong()));
        state.keys += amount;
        data.setDirty();
        player.sendOverlayMessage(Component.literal("+" + amount + (amount == 1 ? " Key" : " Keys")));
        level.playSound(null, pos, net.minecraft.sounds.SoundEvents.EXPERIENCE_ORB_PICKUP, net.minecraft.sounds.SoundSource.PLAYERS, .8F, 1.2F);
    }
    public static boolean locked(ServerLevel level, BlockPos pos) {
        return get(level).runs.values().stream().anyMatch(state -> state.locks.stream().anyMatch(lock -> lock.cells().contains(pos.asLong())));
    }
    private static boolean keyCrate(ServerLevel level, BlockPos pos) { return get(level).runs.values().stream().anyMatch(state -> state.crates.containsKey(Long.toString(pos.asLong()))); }
    public static boolean mayOpen(ServerLevel level, BlockPos pos, ServerPlayer player) {
        for (var entry : get(level).runs.entrySet()) if (entry.getValue().crates.containsKey(Long.toString(pos.asLong())))
            return DungeonRunManager.get(level.getServer()).participant(UUID.fromString(entry.getKey()), player.getUUID());
        return true;
    }
    public static void clear(ServerLevel level, UUID run) { var data = get(level); if (data.runs.remove(run.toString()) != null) data.setDirty(); }

    @SubscribeEvent public static void interact(net.neoforged.neoforge.event.entity.player.PlayerInteractEvent.RightClickBlock event) {
        if (!(event.getLevel() instanceof ServerLevel level) || !(event.getEntity() instanceof ServerPlayer player)) return;
        var data = get(level);
        for (var entry : data.runs.entrySet()) {
            var state = entry.getValue();
            var lock = state.locks.stream().filter(door -> door.cells().contains(event.getPos().asLong())).findFirst().orElse(null);
            if (lock == null) continue;
            event.setCanceled(true);
            event.setCancellationResult(net.minecraft.world.InteractionResult.SUCCESS);
            var manager = DungeonRunManager.get(level.getServer());
            if (!manager.participant(UUID.fromString(entry.getKey()), player.getUUID())) return;
            if (state.keys == 0) { player.sendOverlayMessage(Component.literal("Requires 1 key — find keys in ordinary loot crates")); return; }
            state.keys--;
            state.locks.remove(lock);
            data.setDirty();
            for (long cell : lock.cells()) if (level.getBlockState(BlockPos.of(cell)).is(Blocks.IRON_BARS)) level.setBlock(BlockPos.of(cell), Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
            level.playSound(null, event.getPos(), net.minecraft.sounds.SoundEvents.IRON_DOOR_OPEN, net.minecraft.sounds.SoundSource.BLOCKS, 1, 1);
            return;
        }
    }
    @SubscribeEvent public static void breakDoor(net.neoforged.neoforge.event.level.block.BreakBlockEvent event) {
        if (event.getLevel() instanceof ServerLevel level && !event.getPlayer().isCreative() && locked(level, event.getPos())) event.setCanceled(true);
    }
    @SubscribeEvent public static void explosion(net.neoforged.neoforge.event.level.ExplosionEvent.Detonate event) {
        if (event.getLevel() instanceof ServerLevel level) event.getAffectedBlocks().removeIf(pos -> locked(level, pos) || keyCrate(level, pos));
    }
    @SubscribeEvent public static void tick(net.neoforged.neoforge.event.tick.ServerTickEvent.Post event) {
        if (event.getServer().getTickCount() % 10 != 0) return;
        for (var player : event.getServer().getPlayerList().getPlayers()) {
            var run = DungeonRunManager.get(event.getServer()).findActiveRun(player.getUUID()).orElse(null);
            var state = run == null || !player.level().dimension().equals(com.revilodev.avarice.world.AvariceDimensions.DUNGEON) ? null : get(player.level()).runs.get(run.runId().toString());
            var payload = new com.revilodev.avarice.network.KeysPayload(state != null, state == null ? 0 : state.keys);
            if (!payload.equals(SENT.put(player.getUUID(), payload))) net.neoforged.neoforge.network.PacketDistributor.sendToPlayer(player, payload);
        }
    }
    @SubscribeEvent public static void logout(net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerLoggedOutEvent event) { SENT.remove(event.getEntity().getUUID()); }
    @SubscribeEvent public static void stop(net.neoforged.neoforge.event.server.ServerStoppedEvent event) { SENT.clear(); }
}

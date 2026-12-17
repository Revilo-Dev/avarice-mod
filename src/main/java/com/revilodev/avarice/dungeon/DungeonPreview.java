package com.revilodev.avarice.dungeon;

import com.revilodev.avarice.room.RoomAuthoring;
import com.revilodev.avarice.room.RoomLibrary;
import com.revilodev.avarice.room.RoomTasks;
import com.revilodev.avarice.world.AvariceDimensions;
import com.revilodev.avarice.world.AvariceTeleporter;
import com.revilodev.avarice.world.StructureWorld;
import java.io.IOException;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

public final class DungeonPreview {
    private static final int FLOOR = 1;
    private static final DungeonArea AREA = new DungeonArea(DungeonAreaAllocator.CAPACITY);
    private static final UUID JOB = new UUID(0, 2);
    private static final Map<MinecraftServer, Session> SESSIONS = new WeakHashMap<>();

    private DungeonPreview() { }

    public static void enter(ServerPlayer player) throws IOException {
        enter(player, player.level().getServer().overworld().getSeed());
    }

    public static void enter(ServerPlayer player, long seed) throws IOException {
        if (owns(player) && player.level().dimension().equals(AvariceDimensions.DUNGEON)) {
            throw new IllegalStateException("You are already in the preview. Use dungeon reset to rebuild it.");
        }
        build(player, seed, false);
    }

    public static void reset(ServerPlayer player) throws IOException {
        var server = player.level().getServer();
        var current = SESSIONS.get(server);
        long seed = current == null ? server.overworld().getSeed() : current.seed();
        build(player, seed, true);
    }

    private static void build(ServerPlayer player, long seed, boolean reset) throws IOException {
        var from = (ServerLevel) player.level();
        var server = from.getServer();
        var previous = SESSIONS.get(server);
        if (previous != null && !previous.owner().equals(player.getUUID())) {
            throw new IllegalStateException("Another player is using the dungeon preview.");
        }
        if (RoomTasks.busy(server, JOB)) throw new IllegalStateException("The dungeon preview is already being generated.");
        if (DungeonRunManager.get(server).findActiveRun(player.getUUID()).isPresent()) {
            throw new IllegalStateException("Leave your active dungeon run before opening a preview.");
        }
        boolean inside = from.dimension().equals(AvariceDimensions.DUNGEON);
        if (inside ? previous == null : !StructureWorld.isGallery(from) && !from.dimension().equals(AvariceDimensions.ABYSS)) {
            throw new IllegalStateException("Start the dungeon preview from Avarice Structure World or the Abyss.");
        }
        var dungeon = server.getLevel(AvariceDimensions.DUNGEON);
        if (dungeon == null) throw new IllegalStateException("The dungeon dimension is unavailable in this save.");

        long startedAt = System.nanoTime();
        RoomLibrary.refresh(server);

        var session = new Session(player.getUUID(), inside ? previous.origin() : DungeonLocation.fromPlayer(player), seed);
        SESSIONS.put(server, session);
        try {
            new FloorBuilder().prepare(dungeon, AREA, FLOOR, UUID.randomUUID(), JOB, seed, () -> {
                if (SESSIONS.get(server) != session) return;
                var expectedDimension = inside ? AvariceDimensions.DUNGEON : session.origin().dimension();
                if (player.isRemoved() || !player.level().dimension().equals(expectedDimension)) {
                    SESSIONS.remove(server, session);
                    return;
                }
                if (!inside && !AvariceTeleporter.teleport(player, dungeon, DungeonLocation.at(dungeon.dimension(), AREA.floorSpawn(FLOOR), 180))) {
                    failed(player, session, "Could not enter the generated preview.");
                    return;
                }
                if (reset) {
                    double seconds = (System.nanoTime() - startedAt) / 1_000_000_000.0D;
                    RoomAuthoring.message(player, String.format(Locale.ROOT,
                            "Dungeon regenerated in %.2f seconds with seed %d.", seconds, seed));
                } else {
                    RoomAuthoring.message(player, "Dungeon preview ready with seed " + seed + ".");
                }
            }, error -> failed(player, session, error));
        } catch (RuntimeException e) {
            SESSIONS.remove(server, session);
            throw e;
        }
        RoomAuthoring.message(player, (reset ? "Regenerating" : "Generating") + " the dungeon preview with the latest saved structures.");
    }

    public static boolean owns(ServerPlayer player) {
        var session = SESSIONS.get(player.level().getServer());
        return session != null && session.owner().equals(player.getUUID());
    }

    public static void exit(ServerPlayer player) {
        var server = player.level().getServer();
        var session = SESSIONS.get(server);
        if (!owns(player) || DungeonRunManager.get(server).findActiveRun(player.getUUID()).isPresent()) {
            throw new IllegalStateException("You are not using the dungeon preview.");
        }
        if (!player.level().dimension().equals(session.origin().dimension()) && !returnTo(player, session)) {
            throw new IllegalStateException("Could not return you to a safe position.");
        }
        player.setHealth(player.getMaxHealth());
        close(player);
        RoomAuthoring.message(player, "Exited the dungeon preview.");
    }

    public static void close(ServerPlayer player) {
        if (!owns(player)) return;
        var server = player.level().getServer();
        SESSIONS.remove(server);
        RoomTasks.cancel(server, JOB);
    }

    public static boolean restoreGallery(ServerPlayer player) {
        var level = player.level().getServer().overworld();
        return player.level().dimension().equals(AvariceDimensions.DUNGEON) && StructureWorld.isGallery(level)
                && !owns(player) && StructureWorld.returnToSpawn(player, level);
    }

    private static boolean returnTo(ServerPlayer player, Session session) {
        var destination = player.level().getServer().getLevel(session.origin().dimension());
        if (destination == null) return false;
        if (AvariceTeleporter.teleport(player, destination, session.origin())) return true;
        if (StructureWorld.isGallery(destination)) return StructureWorld.returnToSpawn(player, destination);
        return AvariceTeleporter.teleport(player, destination,
                DungeonLocation.at(destination.dimension(), AvariceDimensions.ABYSS_SPAWN, 180));
    }

    private static void failed(ServerPlayer player, Session session, String error) {
        var server = player.level().getServer();
        if (SESSIONS.remove(server, session)) RoomAuthoring.message(player, "Dungeon preview failed: " + error);
    }

    private record Session(UUID owner, DungeonLocation origin, long seed) { }
}

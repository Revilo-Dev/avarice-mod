package com.revilodev.avarice.room;

import java.util.ArrayDeque;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import java.util.function.Consumer;
import net.minecraft.server.MinecraftServer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

@EventBusSubscriber(modid = "avarice")
public final class RoomTasks {
    private static final Map<MinecraftServer, ArrayDeque<Job>> JOBS = new WeakHashMap<>();

    private RoomTasks() { }

    @FunctionalInterface
    public interface Step {
        boolean advance();
    }

    public static void enqueue(MinecraftServer server, UUID owner, Step step, Runnable complete, Consumer<String> failed) {
        JOBS.computeIfAbsent(server, ignored -> new ArrayDeque<>()).addLast(new Job(owner, step, complete, failed));
    }

    public static boolean busy(MinecraftServer server, UUID owner) {
        var jobs = JOBS.get(server);
        return jobs != null && jobs.stream().anyMatch(job -> owner.equals(job.owner()));
    }
    public static boolean busy(MinecraftServer server) {
        var jobs = JOBS.get(server);
        return jobs != null && !jobs.isEmpty();
    }

    public static boolean cancel(MinecraftServer server, UUID owner) {
        var jobs = JOBS.get(server);
        if (jobs == null) return false;
        for (var iterator = jobs.iterator(); iterator.hasNext();) {
            var job = iterator.next();
            if (owner.equals(job.owner())) {
                iterator.remove();
                job.failed().accept("Cancelled. Any blocks already placed remain in the target region.");
                return true;
            }
        }
        return false;
    }

    @SubscribeEvent
    public static void tick(ServerTickEvent.Post event) {
        var jobs = JOBS.get(event.getServer());
        if (jobs == null || jobs.isEmpty()) return;
        long deadline = System.nanoTime() + 4_000_000L;
        int limit = 4096;
        while (!jobs.isEmpty() && limit-- > 0 && System.nanoTime() < deadline) {
            var job = jobs.removeFirst();
            try {
                if (job.step().advance()) job.complete().run();
                else jobs.addLast(job);
            } catch (RuntimeException e) {
                job.failed().accept(e.getMessage());
            }
        }
        if (jobs.isEmpty()) JOBS.remove(event.getServer());
    }

    private record Job(UUID owner, Step step, Runnable complete, Consumer<String> failed) { }
}

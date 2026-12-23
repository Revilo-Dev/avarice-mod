package com.revilodev.avarice.dungeon;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.saveddata.*;

public final class Summons extends SavedData {
    public static final long COST = 500;
    public record Death(UUID player, UUID run) {
        public static final Codec<Death> CODEC = RecordCodecBuilder.create(i -> i.group(
                UUIDUtil.STRING_CODEC.fieldOf("player").forGetter(Death::player),
                UUIDUtil.STRING_CODEC.fieldOf("run").forGetter(Death::run)).apply(i, Death::new));
    }
    public static final Codec<Summons> CODEC = RecordCodecBuilder.create(i -> i.group(
            Death.CODEC.listOf().optionalFieldOf("fallen", List.of()).forGetter(data -> List.copyOf(data.fallen.values())),
            Codec.STRING.listOf().optionalFieldOf("bosses", List.of()).forGetter(data -> List.copyOf(data.bosses))
    ).apply(i, Summons::new));
    private static final SavedDataType<Summons> TYPE = new SavedDataType<>(Identifier.parse("avarice:summons"), () -> new Summons(List.of(), List.of()), CODEC);
    private final Map<UUID, Death> fallen = new HashMap<>();
    private final Set<String> bosses;
    private Summons(List<Death> fallen, List<String> bosses) {
        fallen.forEach(death -> this.fallen.put(death.player(), death));
        this.bosses = new HashSet<>(bosses);
    }
    public static Summons get(MinecraftServer server) { return server.getDataStorage().computeIfAbsent(TYPE); }
    public void died(ServerPlayer player, DungeonRun run) {
        fallen.put(player.getUUID(), new Death(player.getUUID(), run.runId())); setDirty();
    }
    public void bossDefeated(UUID run, int floor) { bosses.add(run + "/" + floor); setDirty(); }
    public boolean available(ServerPlayer player, BlockPos pos) {
        var manager = DungeonRunManager.get(player.level().getServer());
        var run = manager.findActiveRun(player.getUUID()).orElse(null);
        if (run == null || run.status() != DungeonRunStatus.ACTIVE || !player.isAlive() || player.isSpectator()
                || !player.level().dimension().equals(com.revilodev.avarice.world.AvariceDimensions.DUNGEON)
                || player.distanceToSqr(pos.getX() + .5, pos.getY() + .5, pos.getZ() + .5) > 64
                || !player.level().getBlockState(pos).is(com.revilodev.avarice.registry.AvariceBlocks.SUMMONING_ALTAR.get())) return false;
        int floor = PlayerFloors.floor(player, run);
        if (!bosses.contains(run.runId() + "/" + floor)) return false;
        var rooms = FloorBuilder.mapRooms(player.level(), run.runId(), floor);
        if (rooms.stream().noneMatch(room -> (room.kind().equals("boss") || room.kind().equals("exit")) && room.contains(pos))) return false;
        return player.level().getEntities(net.minecraft.world.level.entity.EntityTypeTest.forClass(net.minecraft.world.entity.Mob.class),
                mob -> mob.isAlive() && mob.entityTags().stream().anyMatch(tag -> tag.startsWith("avarice_floor_"))
                        && rooms.stream().anyMatch(room -> room.kind().equals("boss") && room.contains(mob.blockPosition()))).isEmpty();
    }
    public List<ServerPlayer> allies(ServerPlayer player) {
        var manager = DungeonRunManager.get(player.level().getServer());
        var run = manager.findActiveRun(player.getUUID()).orElse(null);
        if (run == null) return List.of();
        return run.participants().stream().sorted().filter(id -> !id.equals(player.getUUID()))
                .filter(id -> fallen.containsKey(id) && fallen.get(id).run().equals(run.runId()))
                .map(player.level().getServer().getPlayerList()::getPlayer).filter(Objects::nonNull)
                .filter(ally -> ally.isAlive() && !ally.isSpectator() && (PlayerFloors.returning(ally, run)
                        || PlayerFloors.floor(ally, run) < PlayerFloors.floor(player, run)))
                .toList();
    }
    public boolean summon(ServerPlayer player, UUID ally, BlockPos pos) {
        if (!available(player, pos) || allies(player).stream().noneMatch(target -> target.getUUID().equals(ally))) return false;
        if (!com.revilodev.avarice.currency.Coins.trySpend(player, COST)) return false;
        var target = player.level().getServer().getPlayerList().getPlayer(ally);
        if (!DungeonRunManager.get(player.level().getServer()).summonPlayer(player, target)) {
            com.revilodev.avarice.currency.Coins.set(player, com.revilodev.avarice.currency.Coins.balance(player) + COST); return false;
        }
        fallen.remove(ally); setDirty();
        return true;
    }
}

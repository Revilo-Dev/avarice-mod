package com.revilodev.avarice.workshop;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.network.chat.Component;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;

@EventBusSubscriber(modid = "avarice")
public final class Attendants {
    private Attendants() { }
    private static final String TAG = "avarice_station";
    private static final String MODE = "avarice_station_mode";
    private static final String ANCHOR = "avarice_station_anchor";
    public static final int RADIUS = 4;
    public static boolean stationNpc(net.minecraft.world.entity.Entity entity) {
        return entity instanceof net.minecraft.world.entity.npc.villager.Villager && entity.getPersistentData().contains(TAG);
    }
    public static void ensure(ServerLevel level, BlockPos pos, int kind) {
        var state = level.getBlockState(pos);
        if (!(state.getBlock() instanceof StationBlock)) return;
        var mode = state.getValue(StationBlock.NPC_STATUS);
        var existing = level.getEntities(net.minecraft.world.level.entity.EntityTypeTest.forClass(net.minecraft.world.entity.npc.villager.Villager.class),
                mob -> !mob.isRemoved() && mob.getPersistentData().contains(TAG) && mob.getPersistentData().getLongOr(TAG, 0) == pos.asLong());
        if (mode == StationBlock.Mode.OFF) { existing.forEach(net.minecraft.world.entity.Entity::discard); return; }
        if (!existing.isEmpty()) {
            for (int i = 1; i < existing.size(); i++) existing.get(i).discard();
            configure(existing.getFirst(), level, pos, kind, mode);
            return;
        }
        var npc = EntityTypes.VILLAGER.create(level, EntitySpawnReason.STRUCTURE);
        if (npc == null) return;
        npc.getPersistentData().putLong(TAG, pos.asLong());
        if (!bringHome(npc, level, pos)) return;
        configure(npc, level, pos, kind, mode);
        level.addFreshEntity(npc);
    }
    private static void configure(net.minecraft.world.entity.npc.villager.Villager npc, ServerLevel level, BlockPos pos, int kind, StationBlock.Mode mode) {
        npc.getBrain().stopAll(level, npc);
        npc.getBrain().removeAllBehaviors();
        npc.getBrain().clearMemories();
        npc.removeAllGoals(goal -> true);
        npc.setHomeTo(pos, RADIUS);
        npc.setNoAi(mode != StationBlock.Mode.WANDER);
        npc.setCanPickUpLoot(false);
        npc.setPermanentlyInvulnerable(true);
        npc.setPersistenceRequired();
        npc.setCustomName(Component.literal(java.util.List.of("Enchanter", "Inscription Table", "Upgrade Station", "Forge").get(kind)));
        npc.setCustomNameVisible(true);
        if (npc.getPersistentData().getIntOr(MODE, -1) != mode.ordinal()) {
            npc.getNavigation().stop();
            npc.getPersistentData().putLong(ANCHOR, BlockPos.containing(npc.getX(), Math.ceil(npc.getY() - .00001), npc.getZ()).asLong());
        }
        npc.getPersistentData().putInt(MODE, mode.ordinal());
    }
    static boolean inside(BlockPos home, double x, double y, double z) {
        double dx = x - home.getX() - .5, dz = z - home.getZ() - .5;
        return dx * dx + dz * dz <= RADIUS * RADIUS && Math.abs(y - home.getY()) <= 2;
    }
    private static boolean safe(net.minecraft.world.entity.npc.villager.Villager npc, ServerLevel level, BlockPos pos) {
        return level.hasChunkAt(pos) && level.getFluidState(pos).isEmpty()
                && !level.getBlockState(pos.below()).getCollisionShape(level, pos.below()).isEmpty()
                && level.noCollision(npc, npc.getBoundingBox().move(pos.getX() + .5 - npc.getX(), standingY(level, pos) - npc.getY(), pos.getZ() + .5 - npc.getZ()));
    }
    private static double standingY(ServerLevel level, BlockPos pos) {
        var support = level.getBlockState(pos.below()).getCollisionShape(level, pos.below());
        return support.isEmpty() ? pos.getY() : pos.getY() - 1 + support.max(net.minecraft.core.Direction.Axis.Y);
    }
    private static boolean bringHome(net.minecraft.world.entity.npc.villager.Villager npc, ServerLevel level, BlockPos home) {
        npc.getNavigation().stop();
        npc.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);
        for (int radius : new int[]{2, 1, 3}) for (int x = -radius; x <= radius; x++) for (int z = -radius; z <= radius; z++) for (int dy : new int[]{0, -1, 1, -2, 2}) {
            if (Math.max(Math.abs(x), Math.abs(z)) != radius) continue;
            var spot = home.offset(x, dy, z);
            if (!safe(npc, level, spot) || !inside(home, spot.getX() + .5, standingY(level, spot), spot.getZ() + .5)) continue;
            npc.snapTo(spot.getX() + .5, standingY(level, spot), spot.getZ() + .5, npc.getYRot(), 0);
            npc.getPersistentData().putLong(ANCHOR, spot.asLong());
            return true;
        }
        return false;
    }
    public static void manage(net.minecraft.world.entity.npc.villager.Villager npc) {
        if (!(npc.level() instanceof ServerLevel level) || !npc.getPersistentData().contains(TAG)) return;
        var home = BlockPos.of(npc.getPersistentData().getLongOr(TAG, 0));
        if (!level.hasChunkAt(home)) { npc.getNavigation().stop(); npc.setNoAi(true); return; }
        var state = level.getBlockState(home);
        if (!(state.getBlock() instanceof StationBlock station) || state.getValue(StationBlock.NPC_STATUS) == StationBlock.Mode.OFF) { npc.discard(); return; }
        var mode = state.getValue(StationBlock.NPC_STATUS);
        if (npc.tickCount % 20 == 0 || npc.getPersistentData().getIntOr(MODE, -1) != mode.ordinal()) configure(npc, level, home, station.kind, mode);
        if (!inside(home, npc.getX(), npc.getY(), npc.getZ())) { bringHome(npc, level, home); return; }
        if (mode == StationBlock.Mode.STATIONARY) {
            var anchor = BlockPos.of(npc.getPersistentData().getLongOr(ANCHOR, npc.blockPosition().asLong()));
            if (!safe(npc, level, anchor)) { bringHome(npc, level, home); return; }
            npc.snapTo(anchor.getX() + .5, standingY(level, anchor), anchor.getZ() + .5, npc.getYRot(), npc.getXRot());
            npc.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);
            return;
        }
        if (npc.tickCount % 20 != 0 || !npc.getNavigation().isDone() || npc.getRandom().nextInt(3) != 0) return;
        for (int attempt = 0; attempt < 12; attempt++) {
            var spot = home.offset(npc.getRandom().nextInt(9) - 4, npc.getRandom().nextInt(3) - 1, npc.getRandom().nextInt(9) - 4);
            if (!inside(home, spot.getX() + .5, spot.getY(), spot.getZ() + .5) || !safe(npc, level, spot)) continue;
            var destination = BlockPos.containing(spot.getX() + .5, standingY(level, spot), spot.getZ() + .5);
            var path = npc.getNavigation().createPath(destination, 0);
            if (path == null || !path.canReach()) continue;
            boolean bounded = true;
            for (int i = 0; i < path.getNodeCount(); i++) {
                var node = path.getNodePos(i);
                if (!inside(home, node.getX() + .5, node.getY(), node.getZ() + .5)) { bounded = false; break; }
            }
            if (bounded) { npc.getNavigation().moveTo(path, .6); return; }
        }
    }
    @SubscribeEvent public static void joined(net.neoforged.neoforge.event.entity.EntityJoinLevelEvent event) {
        if (!(event.getLevel() instanceof ServerLevel level) || !(event.getEntity() instanceof net.minecraft.world.entity.npc.villager.Villager npc)
                || !npc.getPersistentData().contains(TAG)) return;
        var pos = BlockPos.of(npc.getPersistentData().getLongOr(TAG, 0));
        if (!level.hasChunkAt(pos) || !(level.getBlockState(pos).getBlock() instanceof StationBlock station)) return;
        var mode = level.getBlockState(pos).getValue(StationBlock.NPC_STATUS);
        if (mode == StationBlock.Mode.OFF) { event.setCanceled(true); npc.discard(); return; }
        configure(npc, level, pos, station.kind, mode);
        level.scheduleTick(pos, station, 1);
    }
    @SubscribeEvent public static void load(net.neoforged.neoforge.event.level.ChunkEvent.Load event) {
        if (!(event.getLevel() instanceof ServerLevel level)) return;
        var chunk = event.getChunk();
        var sections = chunk.getSections();
        for (int index = 0; index < sections.length; index++) {
            var section = sections[index];
            if (!section.maybeHas(state -> state.getBlock() instanceof StationBlock)) continue;
            int baseY = chunk.getMinY() + index * 16;
            for (int x = 0; x < 16; x++) for (int y = 0; y < 16; y++) for (int z = 0; z < 16; z++) {
                if (!(section.getBlockState(x, y, z).getBlock() instanceof StationBlock station)) continue;
                var pos = new BlockPos(chunk.getPos().getMinBlockX() + x, baseY + y, chunk.getPos().getMinBlockZ() + z);
                level.getServer().execute(() -> level.scheduleTick(pos, station, 40));
            }
        }
    }
    @SubscribeEvent public static void interact(net.neoforged.neoforge.event.entity.player.PlayerInteractEvent.EntityInteract event) {
        if (!(event.getEntity() instanceof net.minecraft.server.level.ServerPlayer player) || !event.getTarget().getPersistentData().contains(TAG)) return;
        var pos = BlockPos.of(event.getTarget().getPersistentData().getLongOr(TAG, 0));
        if (player.level().getBlockState(pos).getBlock() instanceof StationBlock station && player.distanceToSqr(pos.getX() + .5, pos.getY(), pos.getZ() + .5) <= 64) {
            StationMenu.open(player, pos, station.kind, -1, -1);
            event.setCanceled(true);
            event.setCancellationResult(net.minecraft.world.InteractionResult.SUCCESS);
        }
    }
    @SubscribeEvent public static void tick(net.neoforged.neoforge.event.tick.EntityTickEvent.Post event) {
        if (event.getEntity() instanceof net.minecraft.world.entity.npc.villager.Villager npc) manage(npc);
    }
}

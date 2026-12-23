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
    public static void ensure(ServerLevel level, BlockPos pos, int kind) {
        if (!level.getEntitiesOfClass(net.minecraft.world.entity.npc.villager.Villager.class, new net.minecraft.world.phys.AABB(pos).inflate(12),
                mob -> mob.getPersistentData().contains(TAG) && mob.getPersistentData().getLongOr(TAG, 0) == pos.asLong()).isEmpty()) return;
        var npc = EntityTypes.VILLAGER.create(level, EntitySpawnReason.STRUCTURE);
        if (npc == null) return;
        for (var direction : net.minecraft.core.Direction.Plane.HORIZONTAL) {
            var spot = pos.relative(direction, 2);
            npc.snapTo(spot.getX() + .5, spot.getY(), spot.getZ() + .5, 0, 0);
            if (!level.noCollision(npc) || level.getBlockState(spot.below()).getCollisionShape(level, spot.below()).isEmpty()) continue;
            npc.setNoAi(true);
            npc.setPermanentlyInvulnerable(true);
            npc.setPersistenceRequired();
            npc.setCustomName(Component.literal(java.util.List.of("Enchanter", "Inscription Table", "Upgrade Station", "Forge").get(kind)));
            npc.setCustomNameVisible(true);
            npc.getPersistentData().putLong(TAG, pos.asLong());
            level.addFreshEntity(npc);
            return;
        }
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
        var entity = event.getEntity();
        if (!(entity.level() instanceof ServerLevel level) || entity.tickCount % 20 != 0 || !entity.getPersistentData().contains(TAG)) return;
        var pos = BlockPos.of(entity.getPersistentData().getLongOr(TAG, 0));
        if (level.hasChunkAt(pos) && !(level.getBlockState(pos).getBlock() instanceof StationBlock)) entity.discard();
    }
}

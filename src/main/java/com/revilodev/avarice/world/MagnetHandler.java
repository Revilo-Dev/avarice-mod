package com.revilodev.avarice.world;

import com.revilodev.avarice.item.MagnetItem;
import com.revilodev.avarice.persistence.PlayerDataStore;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

@EventBusSubscriber(modid = "avarice")
public final class MagnetHandler {
    private static final ThreadLocal<ServerPlayer> COLLECTING = new ThreadLocal<>();
    public static boolean collecting(net.minecraft.world.entity.player.Player player) { return player != null && COLLECTING.get() == player; }
    private MagnetHandler() { }

    @SubscribeEvent
    public static void pullItems(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        if (!player.isAlive() || player.isSpectator()) return;
        PlayerDataStore data = PlayerDataStore.get(player.level().getServer());
        if (!data.magnetEnabled(player.getUUID())) return;

        ItemStack stack = data.magnetSlot(player.getUUID());
        MagnetItem magnet = stack.getItem() instanceof MagnetItem value ? value : null;
        if (magnet == null) return;

        double range = magnet.attractionRange(stack);
        AABB area = player.getBoundingBox().inflate(range);
        var filter = com.revilodev.avarice.item.MagnetFilter.read(stack);
        for (ItemEntity item : player.level().getEntitiesOfClass(ItemEntity.class, area, ItemEntity::isAlive)) {
            if (item.hasPickUpDelay() || !filter.accepts(item.getItem()) || item.getTarget() != null && !item.getTarget().equals(player.getUUID())) continue;
            pull(player, item, magnet.attractionForce(stack), range);
            if (item.getBoundingBox().intersects(player.getBoundingBox().inflate(.5))) {
                COLLECTING.set(player);
                try { item.playerTouch(player); }
                finally { COLLECTING.remove(); }
            }
        }
    }

    private static void pull(ServerPlayer player, ItemEntity item, double force, double range) {
        Vec3 target = player.position().add(0.0D, player.getEyeHeight() * 0.4D, 0.0D);
        Vec3 direction = target.subtract(item.position());
        double distance = direction.length();
        if (distance <= 0.001D || distance > range) return;

        Vec3 unit = direction.scale(1.0D / distance);
        double normalizedDistance = Math.min(distance / range, 1.0D);
        double strength = force * (0.8D + (1.0D - normalizedDistance) * 1.6D);
        double maxSpeed = 0.18D + force * 1.8D;
        Vec3 desired = unit.scale(Math.min(strength, maxSpeed));
        Vec3 velocity = item.getDeltaMovement().scale(0.45D).add(desired.scale(0.55D));
        if (distance <= 0.85D) velocity = velocity.scale(0.6D);
        if (velocity.lengthSqr() > maxSpeed * maxSpeed) velocity = velocity.normalize().scale(maxSpeed);
        item.setDeltaMovement(velocity);
    }
}

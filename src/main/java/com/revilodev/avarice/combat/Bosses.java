package com.revilodev.avarice.combat;

import java.util.*;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.*;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.world.BossEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;

@EventBusSubscriber(modid = "avarice")
public final class Bosses {
    private static final Map<UUID, ServerBossEvent> BARS = new HashMap<>();
    private Bosses() { }
    public static void apply(Mob mob) {
        if (mob.entityTags().contains("avarice_boss")) return;
        mob.addTag("avarice_boss");
        boost(mob, Attributes.SCALE, .5); boost(mob, Attributes.MAX_HEALTH, 2); boost(mob, Attributes.ATTACK_DAMAGE, 2);
        mob.setHealth(mob.getMaxHealth());
        mob.setCustomName(Component.literal("Boss ").append(mob.getType().getDescription()));
        mob.setCustomNameVisible(true);
    }
    private static void boost(Mob mob, net.minecraft.core.Holder<Attribute> attribute, double value) {
        var instance = mob.getAttribute(attribute);
        if (instance != null) instance.addPermanentModifier(new AttributeModifier(Identifier.parse("avarice:boss"), value, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
    }
    @SubscribeEvent public static void projectileDamage(net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent event) {
        if (event.getSource().getDirectEntity() instanceof net.minecraft.world.entity.projectile.Projectile
                && event.getSource().getEntity() instanceof Mob mob && mob.entityTags().contains("avarice_boss")) event.setAmount(event.getAmount() * 3);
    }
    @SubscribeEvent public static void tick(net.neoforged.neoforge.event.tick.ServerTickEvent.Post event) {
        var seen = new HashSet<UUID>();
        for (var level : event.getServer().getAllLevels()) for (var entity : level.getAllEntities()) {
            if (!(entity instanceof Mob mob) || !mob.isAlive() || !mob.entityTags().contains("avarice_boss")) continue;
            seen.add(mob.getUUID());
            var bar = BARS.computeIfAbsent(mob.getUUID(), id -> new ServerBossEvent(id, mob.getDisplayName(), BossEvent.BossBarColor.RED, BossEvent.BossBarOverlay.PROGRESS));
            bar.setProgress(Math.clamp(mob.getHealth() / mob.getMaxHealth(), 0, 1));
            for (var player : event.getServer().getPlayerList().getPlayers()) {
                boolean near = player.level() == level && player.distanceToSqr(mob) < 4096;
                if (near && !bar.getPlayers().contains(player)) {
                    bar.addPlayer(player);
                    player.connection.send(new net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket(mob.getDisplayName()));
                } else if (!near) bar.removePlayer(player);
            }
        }
        BARS.entrySet().removeIf(e -> { if (seen.contains(e.getKey())) return false; e.getValue().removeAllPlayers(); return true; });
    }
    @SubscribeEvent public static void stopped(net.neoforged.neoforge.event.server.ServerStoppedEvent event) { BARS.values().forEach(ServerBossEvent::removeAllPlayers); BARS.clear(); }
}

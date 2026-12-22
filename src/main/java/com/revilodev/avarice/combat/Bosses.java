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
    private static final Identifier MIN_HEALTH = Identifier.parse("avarice:boss_min_health");
    private Bosses() { }
    public static void apply(Mob mob) {
        apply(mob, 1);
    }
    public static void apply(Mob mob, int floor) {
        if (mob.entityTags().contains("avarice_boss")) return;
        mob.addTag("avarice_boss");
        mob.getPersistentData().putInt("avarice_boss_floor", floor);
        boost(mob, Attributes.SCALE, .5); boost(mob, Attributes.MAX_HEALTH, 4);
        damageBonus(mob, floor);
        minimumHealth(mob);
        regeneration(mob);
        mob.setHealth(mob.getMaxHealth());
        mob.setCustomName(Component.literal("Boss ").append(mob.getType().getDescription()));
        mob.setCustomNameVisible(true);
    }
    private static double damageMultiplier(int floor) { return floor <= 1 ? 1.25 : 3; }
    private static void damageBonus(Mob mob, int floor) {
        var attribute = mob.getAttribute(Attributes.ATTACK_DAMAGE);
        if (attribute == null) return;
        var id = Identifier.parse("avarice:boss");
        double amount = damageMultiplier(floor) - 1;
        var existing = attribute.getModifier(id);
        if (existing != null && existing.amount() == amount) return;
        attribute.removeModifier(id);
        attribute.addPermanentModifier(new AttributeModifier(id, amount, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
    }
    private static void minimumHealth(Mob mob) {
        var health = mob.getAttribute(Attributes.MAX_HEALTH);
        if (health == null || health.getValue() >= 250) return;
        health.removeModifier(MIN_HEALTH);
        double current = Math.max(1, health.getValue());
        if (current < 250) health.addPermanentModifier(new AttributeModifier(MIN_HEALTH, 250 / current - 1, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
    }
    static void regeneration(Mob mob) {
        mob.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.REGENERATION, 220, 0, false, false, true));
        if (!mob.hasEffect(net.minecraft.world.effect.MobEffects.REGENERATION)) mob.heal(1);
    }
    private static void abilities(Mob mob, net.minecraft.server.level.ServerLevel level) {
        net.revilodev.aura.abilities.logic.AbilityLogic.tickMob(mob);
        int floor = mob.getPersistentData().getIntOr("avarice_boss_floor", 1);
        if (floor < 1 || floor > 5 || level.getGameTime() < mob.getPersistentData().getLongOr("avarice_boss_cast", 0)) return;
        var target = mob.getTarget();
        if (target == null || !target.isAlive() || target.isSpectator()) {
            target = level.getNearestPlayer(mob, 24);
            if (target == null || target instanceof net.minecraft.world.entity.player.Player player && player.isCreative()) return;
            mob.setTarget(target);
        }
        if (mob.distanceToSqr(target) > 24 * 24 || !mob.hasLineOfSight(target)) return;
        var choices = net.revilodev.aura.abilities.logic.AbilityLogic.mobAbilities();
        int start = mob.getRandom().nextInt(choices.size());
        for (int index = 0; index < choices.size(); index++) {
            if (net.revilodev.aura.abilities.logic.AbilityLogic.tryActivate(mob, choices.get((start + index) % choices.size()), Math.clamp(floor, 1, 5), 1)) {
                mob.getPersistentData().putLong("avarice_boss_cast", level.getGameTime() + 60);
                return;
            }
        }
    }
    private static void boost(Mob mob, net.minecraft.core.Holder<Attribute> attribute, double value) {
        var instance = mob.getAttribute(attribute);
        if (instance != null) instance.addPermanentModifier(new AttributeModifier(Identifier.parse("avarice:boss"), value, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
    }
    @SubscribeEvent public static void projectileDamage(net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent event) {
        if (event.getSource().getDirectEntity() instanceof net.minecraft.world.entity.projectile.Projectile
                && event.getSource().getEntity() instanceof Mob mob && mob.entityTags().contains("avarice_boss")) event.setAmount((float) (event.getAmount() * damageMultiplier(mob.getPersistentData().getIntOr("avarice_boss_floor", 1))));
    }
    @SubscribeEvent public static void tick(net.neoforged.neoforge.event.tick.ServerTickEvent.Post event) {
        var seen = new HashSet<UUID>();
        for (var level : event.getServer().getAllLevels()) for (var entity : level.getAllEntities()) {
            if (!(entity instanceof Mob mob) || !mob.isAlive() || !mob.entityTags().contains("avarice_boss")) continue;
            minimumHealth(mob);
            damageBonus(mob, mob.getPersistentData().getIntOr("avarice_boss_floor", 1));
            if (mob.tickCount % 50 == 0) regeneration(mob);
            abilities(mob, level);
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

package com.revilodev.avarice.dungeon;

import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;

@EventBusSubscriber(modid = "avarice")
public final class DeckEffects {
    private static final java.util.Map<Object, java.util.Map<String, Integer>> RANKS = java.util.Collections.synchronizedMap(new java.util.WeakHashMap<>());
    private static final Identifier HEALTH = Identifier.parse("avarice:deck_health");
    private static final java.util.Set<java.util.UUID> REFILLS = new java.util.HashSet<>();
    private DeckEffects() { }

    public static int ranks(Object data, String target) { return RANKS.getOrDefault(data, java.util.Map.of()).getOrDefault(target, 0); }
    public static int revision(Object data) { return RANKS.getOrDefault(data, java.util.Map.of()).hashCode(); }
    public static void bind(Object data, java.util.List<DungeonDeck.Card> cards, DungeonDeck.CardType type) {
        var ranks = new java.util.TreeMap<String, Integer>();
        for (var card : cards) if (card.positive() == type) ranks.merge(card.target(), card.amount(type), Integer::sum);
        if (ranks.isEmpty()) RANKS.remove(data); else RANKS.put(data, java.util.Map.copyOf(ranks));
    }
    public static void refill(ServerPlayer player) { REFILLS.add(player.getUUID()); }

    public static double bonus(ServerPlayer player, DungeonDeck.CardType type) {
        if (!player.level().dimension().equals(com.revilodev.avarice.world.AvariceDimensions.DUNGEON)) return 0;
        var manager = DungeonRunManager.get(player.level().getServer());
        var run = manager.findActiveRun(player.getUUID()).orElse(null);
        return run == null ? 0 : manager.cardBonus(run.runId(), type);
    }

    @SubscribeEvent public static void tick(net.neoforged.neoforge.event.tick.ServerTickEvent.Post event) {
        for (var player : event.getServer().getPlayerList().getPlayers()) {
            double health = bonus(player, DungeonDeck.CardType.PLAYER_HEALTH) + bonus(player, DungeonDeck.CardType.LEGENDARY_HEALTH);
            var attribute = player.getAttribute(Attributes.MAX_HEALTH);
            if (attribute != null) {
                var previous = attribute.getModifier(HEALTH);
                if (previous == null && health > 0 || previous != null && previous.amount() != health) {
                    attribute.removeModifier(HEALTH);
                    if (health > 0) attribute.addTransientModifier(new AttributeModifier(HEALTH, health, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
                    if (player.getHealth() > player.getMaxHealth()) player.setHealth(player.getMaxHealth());
                }
            }
            var manager = DungeonRunManager.get(event.getServer());
            var run = manager.findActiveRun(player.getUUID()).orElse(null);
            var cards = run == null || !player.level().dimension().equals(com.revilodev.avarice.world.AvariceDimensions.DUNGEON)
                    ? java.util.List.<DungeonDeck.Card>of() : manager.cards(run.runId());
            bind(player.getData(net.revilodev.aura.abilities.AbilitiesAttachments.PLAYER_ABILITIES), cards, DungeonDeck.CardType.MASTERY);
            bind(player.getData(net.revilodev.aura.skills.SkillsAttachments.PLAYER_SKILLS), cards, DungeonDeck.CardType.SKILLS);
            if (REFILLS.remove(player.getUUID())) {
                player.setHealth(player.getMaxHealth());
                var abilities = player.getData(net.revilodev.aura.abilities.AbilitiesAttachments.PLAYER_ABILITIES);
                abilities.setSouls(abilities.maxSouls());
            }
            if (event.getServer().getTickCount() % 100 == 0) {
                double regeneration = bonus(player, DungeonDeck.CardType.REGENERATION);
                if (regeneration > 0 && player.isAlive()) player.heal((float)(player.getMaxHealth() * regeneration));
            }
        }
    }

    @SubscribeEvent public static void damage(net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent event) {
        double multiplier = 1;
        if (event.getSource().getEntity() instanceof net.minecraft.world.entity.Mob mob && mob.level() instanceof net.minecraft.server.level.ServerLevel level) {
            String runId = mob.getPersistentData().getStringOr("avarice_deck_run", "");
            if (!runId.isEmpty()) {
                var manager = DungeonRunManager.get(level.getServer());
                multiplier *= Math.max(.1, 1 + manager.cardBonus(java.util.UUID.fromString(runId), DungeonDeck.CardType.ENEMY_DAMAGE) + manager.cardBonus(java.util.UUID.fromString(runId), DungeonDeck.CardType.LESS_MOB_DAMAGE));
            }
        }
        if (event.getSource().getEntity() instanceof ServerPlayer attacker) multiplier *= 1 + bonus(attacker, DungeonDeck.CardType.PLAYER_DAMAGE);
        if (event.getEntity() instanceof ServerPlayer player && !event.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            double reduction = bonus(player, DungeonDeck.CardType.RESISTANCE);
            if (event.getSource().is(DamageTypeTags.IS_FIRE)) reduction += bonus(player, DungeonDeck.CardType.FIRE_RESISTANCE);
            if (event.getSource().is(DamageTypeTags.IS_PROJECTILE)) reduction += bonus(player, DungeonDeck.CardType.PROJECTILE_RESISTANCE);
            if (event.getSource().is(DamageTypeTags.IS_EXPLOSION)) reduction += bonus(player, DungeonDeck.CardType.BLAST_RESISTANCE);
            multiplier *= 1 - Math.clamp(reduction, 0, .9);
        }
        event.setAmount((float)(event.getAmount() * multiplier));
    }

    @SubscribeEvent public static void leech(net.neoforged.neoforge.event.entity.living.LivingDamageEvent.Post event) {
        if (event.getSource().getEntity() instanceof net.minecraft.world.entity.Mob mob && mob.level() instanceof net.minecraft.server.level.ServerLevel level) {
            String runId = mob.getPersistentData().getStringOr("avarice_deck_run", "");
            if (!runId.isEmpty()) mob.heal((float)(event.getHealthDamage() * DungeonRunManager.get(level.getServer()).cardBonus(java.util.UUID.fromString(runId), DungeonDeck.CardType.ENEMY_LEECH)));
        }
    }

    @SubscribeEvent public static void souls(net.revilodev.aura.soul.SoulGainCalculationEvent event) {
        event.multiplySouls(1 + bonus(event.getPlayer(), DungeonDeck.CardType.SOUL_AFFINITY));
    }

    @SubscribeEvent public static void experience(com.revilo.levelup.event.LevelUpXpGainedEvent event) {
        event.setAmount(Math.max(0, Math.round(event.getAmount() * (1 + bonus(event.getPlayer(), DungeonDeck.CardType.XP)))));
    }

    @SubscribeEvent public static void level(com.revilo.levelup.api.event.PlayerLevelChangeEvent event) {
        DungeonRunManager.get(event.getPlayer().level().getServer()).refreshDeckLevel(event.getPlayer());
    }

    @SubscribeEvent public static void reload(net.neoforged.neoforge.event.OnDatapackSyncEvent event) {
        if (event.getPlayer() != null) DungeonRunManager.get(event.getPlayer().level().getServer()).refreshDeckLevel(event.getPlayer());
        else for (var player : event.getPlayerList().getPlayers()) DungeonRunManager.get(player.level().getServer()).refreshDeckLevel(player);
    }

    @SubscribeEvent public static void stopped(net.neoforged.neoforge.event.server.ServerStoppedEvent event) { REFILLS.clear(); RANKS.clear(); }
}

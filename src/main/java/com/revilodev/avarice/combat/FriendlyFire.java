package com.revilodev.avarice.combat;

import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;

@EventBusSubscriber(modid = "avarice")
public final class FriendlyFire {
    private FriendlyFire() { }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void attack(net.neoforged.neoforge.event.entity.player.AttackEntityEvent event) {
        if (event.getTarget() instanceof Player) event.setCanceled(true);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void damage(net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent event) {
        if (!(event.getEntity() instanceof Player)) return;
        var attacker = event.getSource().getEntity();
        if (attacker == null) attacker = net.revilodev.aura.abilities.logic.AbilityLogic.currentDamageAttacker();
        if (attacker instanceof Player && attacker != event.getEntity()) event.setCanceled(true);
    }
}

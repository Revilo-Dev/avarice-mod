package com.revilodev.avarice.combat;

import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.revilodev.aura.abilities.AbilitiesAttachments;
import net.revilodev.aura.abilities.AbilityId;
import net.revilodev.aura.abilities.logic.AbilityLogic;
import net.revilodev.aura.effect.CodexMobEffects;

public final class BossChecks {
    private BossChecks() { }
    private static void require(boolean value, String message) {
        if (!value) throw new IllegalStateException(message);
    }
    public static void check(GameTestHelper helper) {
        var level = helper.getLevel();
        var origin = helper.absolutePos(net.minecraft.core.BlockPos.ZERO);
        var boss = EntityTypes.ZOMBIE.create(level, EntitySpawnReason.COMMAND);
        var target = EntityTypes.COW.create(level, EntitySpawnReason.COMMAND);
        require(boss != null && target != null, "boss test entities could not spawn");
        boss.setPos(origin.getX() + 2, origin.getY() + 1, origin.getZ() + 2);
        target.setPos(boss.getX() + 1, boss.getY(), boss.getZ());
        boss.setNoAi(true);
        target.setNoAi(true);
        level.addFreshEntity(boss);
        level.addFreshEntity(target);
        try {
            double baseDamage = boss.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE);
            Bosses.apply(boss, 1);
            require(Math.abs(boss.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE) - baseDamage * 1.25) < .001, "floor one boss damage exceeds the reduced multiplier");
            require(boss.getMaxHealth() >= 249.99F, "boss maximum health is below 250");
            require(boss.getHealth() == boss.getMaxHealth(), "new boss did not start at full health");
            boss.setHealth(boss.getMaxHealth() - 10);
            float injured = boss.getHealth();
            Bosses.regeneration(boss);
            require(boss.hasEffect(MobEffects.REGENERATION) || boss.getHealth() > injured, "boss regeneration is absent");
            boss.setTarget(target);
            require(AbilityLogic.tryActivate(boss, AbilityId.FORCE_BURST, 1, 1), "mob force burst did not activate");
            require(target.getHealth() < target.getMaxHealth(), "mob force burst did not damage its target");
            require(!AbilityLogic.tryActivate(boss, AbilityId.FORCE_BURST, 1, 1), "mob force burst ignored its cooldown");
            require(AbilityLogic.tryActivate(boss, AbilityId.FORCE_SHOCKWAVE, 1, 1), "mob force shockwave did not activate");
            require(AbilityLogic.tryActivate(boss, AbilityId.FORCE_RAMPAGE, 1, 1), "mob force rampage did not activate");
            require(boss.hasEffect(CodexMobEffects.RAMPAGING), "mob rampage effect is absent");
            require(AbilityLogic.tryActivate(boss, AbilityId.FORCE_AEGIS, 1, 1), "mob force aegis did not activate");
            var data = boss.getData(AbilitiesAttachments.PLAYER_ABILITIES.get());
            int cooldown = data.cooldownTicks(AbilityId.FORCE_BURST);
            AbilityLogic.tickMob(boss);
            require(data.cooldownTicks(AbilityId.FORCE_BURST) == cooldown - 1, "mob ability cooldown did not tick");
        } finally {
            AbilityLogic.clearMob(boss);
            boss.discard();
            target.discard();
        }
    }
}

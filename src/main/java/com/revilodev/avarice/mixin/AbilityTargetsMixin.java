package com.revilodev.avarice.mixin;

import java.util.List;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.revilodev.aura.abilities.AbilityElement;
import net.revilodev.aura.abilities.logic.AbilityLogic;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = AbilityLogic.class, remap = false)
public abstract class AbilityTargetsMixin {
    @Inject(method = "nearby", at = @At("RETURN"), cancellable = true)
    private static void partyTargets(LivingEntity caster, double radius, CallbackInfoReturnable<List<LivingEntity>> result) {
        if (caster instanceof Player) result.setReturnValue(result.getReturnValue().stream().filter(target -> !(target instanceof Player)).toList());
    }

    @Inject(method = "applyElementHit", at = @At("HEAD"), cancellable = true)
    private static void partyElement(ServerPlayer caster, AbilityElement element, LivingEntity target, float damage,
                                    int duration, boolean finalForm, CallbackInfo callback) {
        if (target instanceof Player && target != caster) callback.cancel();
    }
}

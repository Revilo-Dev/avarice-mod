package com.revilodev.avarice.mixin;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.revilodev.runic.stat.RuneStatType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = "net.revilodev.runic.stat.RuneStatEvents", remap = false)
public abstract class RunicShieldMixin {
    @Inject(method = "getTotal", at = @At("HEAD"), cancellable = true, require = 0)
    private static void block(LivingEntity entity, RuneStatType type, CallbackInfoReturnable<Float> result) {
        if (type == RuneStatType.BLOCK_CHANCE && entity instanceof Player && com.revilodev.avarice.combat.Shields.held(entity)) result.setReturnValue(0F);
    }
}

package com.revilodev.avarice.mixin;

import com.revilodev.avarice.combat.Quiver;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.*;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ProjectileWeaponItem.class)
public abstract class ProjectileAmmoMixin {
    @Inject(method = "useAmmo", at = @At("HEAD"), cancellable = true)
    private static void quiverAmmo(
            ItemStack weapon,
            ItemStack ammo,
            LivingEntity entity,
            boolean extra,
            CallbackInfoReturnable<ItemStack> result) {
        if (entity instanceof ServerPlayer && Quiver.virtual(ammo))
            result.setReturnValue(Quiver.use(weapon, ammo, entity, extra));
    }
}

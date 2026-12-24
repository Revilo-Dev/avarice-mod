package com.revilodev.avarice.mixin;

import com.revilodev.avarice.combat.DualWield;
import com.revilodev.avarice.combat.Quiver;
import java.util.*;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;

@Pseudo
@Mixin(targets = "com.moonfazer.arsenal.item.VariantCrossbowItem", remap = false)
public abstract class DualCrossbowMixin {
    @Shadow @Final private int multishotProjectileCount;

    @Inject(method = "drawProjectiles", at = @At("HEAD"), cancellable = true)
    private void pairedAmmo(ItemStack weapon, ItemStack ammo, LivingEntity shooter, CallbackInfoReturnable<List<ItemStack>> result) {
        if (!DualWield.crossbow(weapon) || !Quiver.virtual(ammo) || !(shooter instanceof ServerPlayer player)) return;
        var projectile = Quiver.use(weapon, ammo, shooter, false);
        if (projectile.isEmpty()) { result.setReturnValue(List.of()); return; }
        int count = net.minecraft.world.item.enchantment.EnchantmentHelper.processProjectileCount(player.level(), weapon, shooter, 1) > 1 ? multishotProjectileCount : 1;
        var projectiles = new ArrayList<ItemStack>();
        for (int i = 0; i < count; i++) {
            var copy = projectile.copy();
            if (i > 0) copy.set(net.minecraft.core.component.DataComponents.INTANGIBLE_PROJECTILE, net.minecraft.util.Unit.INSTANCE);
            projectiles.add(copy);
        }
        result.setReturnValue(projectiles);
    }

    @Inject(method = "releaseUsing", at = @At("RETURN"))
    private void loadedPair(ItemStack weapon, Level level, LivingEntity entity, int remaining, CallbackInfoReturnable<Boolean> result) {
        if (entity instanceof ServerPlayer player && DualWield.crossbow(weapon)) DualWield.update(player);
    }

    @Inject(method = "performShooting", at = @At("RETURN"))
    private void firedPair(Level level, LivingEntity entity, InteractionHand hand, ItemStack weapon, float velocity, float inaccuracy, LivingEntity target, CallbackInfo callback) {
        if (entity instanceof ServerPlayer player && DualWield.crossbow(weapon)) DualWield.update(player);
    }
}

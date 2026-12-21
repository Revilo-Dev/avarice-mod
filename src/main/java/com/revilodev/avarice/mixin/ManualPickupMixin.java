package com.revilodev.avarice.mixin;

import com.revilodev.avarice.world.MagnetHandler;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = "dev.welles.itempickup.ItemPickup", remap = false)
public abstract class ManualPickupMixin {
    @Shadow private static Player pickingUp;
    @Inject(method = "picksUpOnTouch", at = @At("HEAD"), cancellable = true)
    private static void magnetPickup(Player player, CallbackInfoReturnable<Boolean> result) {
        result.setReturnValue(pickingUp != null && pickingUp == player || MagnetHandler.collecting(player));
    }
}

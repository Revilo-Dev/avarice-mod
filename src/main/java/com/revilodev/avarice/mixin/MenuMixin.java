package com.revilodev.avarice.mixin;

import com.revilodev.avarice.inventory.SlotRules;

import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.*;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(AbstractContainerMenu.class)
public abstract class MenuMixin {
    @Inject(method = "clicked", at = @At("HEAD"), cancellable = true)
    private void equipmentClicks(
            int slot, int button, ContainerInput type, Player player, CallbackInfo result) {
        com.revilodev.avarice.inventory.Stacks.prepare(player, (AbstractContainerMenu)(Object)this);
        if (SlotRules.click((AbstractContainerMenu) (Object) this, slot, button, type, player))
            result.cancel();
    }
}

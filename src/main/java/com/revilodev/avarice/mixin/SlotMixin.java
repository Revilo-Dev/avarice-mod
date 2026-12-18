package com.revilodev.avarice.mixin;

import com.revilodev.avarice.inventory.SlotRules;

import net.minecraft.world.entity.player.*;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.ItemStack;

import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;

@Mixin(Slot.class)
public abstract class SlotMixin {
    @Inject(method = "mayPlace", at = @At("HEAD"), cancellable = true)
    private void validEquipment(ItemStack item, CallbackInfoReturnable<Boolean> result) {
        var slot = (Slot) (Object) this;
        if (slot.container instanceof Inventory inventory
                && !SlotRules.accepts(inventory.player, slot.getContainerSlot(), item)) result.setReturnValue(false);
    }

    @Inject(method = "mayPickup", at = @At("HEAD"), cancellable = true)
    private void retainWeapons(Player player, CallbackInfoReturnable<Boolean> result) {
        var slot = (Slot) (Object) this;
        if (slot instanceof ResultSlot && !com.revilodev.avarice.knowledge.Research.allows(player, slot.getItem())) {
            result.setReturnValue(false);
            return;
        }
        if (SlotRules.locked((Slot) (Object) this, player)) result.setReturnValue(false);
    }
}

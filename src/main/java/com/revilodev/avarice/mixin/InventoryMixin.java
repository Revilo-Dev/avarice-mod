package com.revilodev.avarice.mixin;

import com.revilodev.avarice.combat.Quiver;

import net.minecraft.world.entity.player.*;
import net.minecraft.world.item.ItemStack;

import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Inventory.class)
public abstract class InventoryMixin {
    @Shadow public Player player;

    @Inject(
            method = "add(ILnet/minecraft/world/item/ItemStack;)Z",
            at = @At("HEAD"),
            cancellable = true)
    private void bankArrows(int slot, ItemStack stack, CallbackInfoReturnable<Boolean> result) {
        com.revilodev.avarice.inventory.Stacks.apply(player, stack);
        if (player.isCreative()) return;
        if (slot >= 0 && !com.revilodev.avarice.inventory.SlotRules.accepts(player, slot, stack)) {
            result.setReturnValue(false);
            return;
        }
        if (player instanceof net.minecraft.server.level.ServerPlayer server
                && Quiver.isArrow(stack)) {
            Quiver.collect(server, stack);
            result.setReturnValue(stack.isEmpty());
        }
    }

    @Inject(method = "getFreeSlot", at = @At("HEAD"), cancellable = true)
    private void skipEquipment(CallbackInfoReturnable<Integer> result) {
        if (player.isCreative()) return;
        var inventory = (Inventory) (Object) this;
        for (int i = 9; i < 36; i++)
            if (inventory.getItem(i).isEmpty()) {
                result.setReturnValue(i);
                return;
            }
        for (int i = 0; i < 9; i++)
            if (!com.revilodev.avarice.inventory.SlotRules.equipment(i)
                    && inventory.getItem(i).isEmpty()) {
                result.setReturnValue(i);
                return;
            }
        result.setReturnValue(-1);
    }
}

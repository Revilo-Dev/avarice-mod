package com.revilodev.avarice.mixin;

import com.revilodev.avarice.inventory.Mining;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;

@Mixin(Player.class)
public abstract class MiningMixin {
    @Redirect(method = {"getDestroySpeed(Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/core/BlockPos;)F", "hasCorrectToolForDrops(Lnet/minecraft/world/level/block/state/BlockState;)Z"},
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/player/Inventory;getSelectedItem()Lnet/minecraft/world/item/ItemStack;"))
    private ItemStack miningTool(Inventory inventory) {
        return Mining.tool((Player)(Object)this, inventory.getSelectedItem());
    }
}

package com.revilodev.avarice.mixin;

import com.revilodev.avarice.inventory.Mining;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerPlayerGameMode;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;

@Mixin(ServerPlayerGameMode.class)
public abstract class MiningDropsMixin {
    @Redirect(method = {"destroyBlock", "handleBlockBreakAction"}, at = @At(value = "INVOKE", target = "Lnet/minecraft/server/level/ServerPlayer;getMainHandItem()Lnet/minecraft/world/item/ItemStack;"))
    private ItemStack miningTool(ServerPlayer player) { return Mining.tool(player, player.getMainHandItem()); }
}

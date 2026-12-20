package com.revilodev.avarice.mixin;

import com.revilodev.avarice.inventory.*;

import net.minecraft.network.protocol.game.ServerboundPlayerActionPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;

import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ServerGamePacketListenerImpl.class)
public abstract class PlayerActionMixin {
    @Shadow public ServerPlayer player;

    @Inject(method = "handlePlayerAction", at = @At("HEAD"), cancellable = true)
    private void retainEquippedWeapon(ServerboundPlayerActionPacket packet, CallbackInfo result) {
        if (packet.getAction() == ServerboundPlayerActionPacket.Action.SWAP_ITEM_WITH_OFFHAND
                && com.revilodev.avarice.combat.DualWield.copy(player.getOffhandItem())) { result.cancel(); return; }
        if (!SlotRules.inDungeon(player)
                || !AvariceInventorySlots.isWeaponSlot(player.getInventory().getSelectedSlot())
                || player.getMainHandItem().isEmpty()) return;
        switch (packet.getAction()) {
            case DROP_ITEM, DROP_ALL_ITEMS, SWAP_ITEM_WITH_OFFHAND -> result.cancel();
            default -> {}
        }
    }
}

package com.revilodev.avarice.client;

import com.revilodev.avarice.inventory.AvariceInventorySlots;
import com.revilodev.avarice.inventory.Mining;
import net.minecraft.client.Minecraft;
import net.minecraft.world.phys.HitResult;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.InputEvent;

@EventBusSubscriber(modid = "avarice", value = Dist.CLIENT)
public final class PaxelInput {
    private PaxelInput() { }
    @SubscribeEvent public static void attack(InputEvent.InteractionKeyMappingTriggered event) {
        var mc = Minecraft.getInstance();
        if (event.isAttack() && mc.player != null && !mc.player.isCreative() && mc.hitResult != null
                && mc.hitResult.getType() == HitResult.Type.BLOCK && !Mining.equipped(mc.player)
                && AvariceInventorySlots.isWeapon(mc.player.getMainHandItem())) {
            event.setCanceled(true);
            event.setSwingHand(false);
        }
    }
}

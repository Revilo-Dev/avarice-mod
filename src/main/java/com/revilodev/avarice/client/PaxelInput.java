package com.revilodev.avarice.client;

import com.revilodev.avarice.inventory.AvariceInventoryMenu;
import com.revilodev.avarice.inventory.AvariceInventorySlots;
import com.revilodev.avarice.item.PaxelItem;
import net.minecraft.client.Minecraft;
import net.minecraft.network.protocol.game.ServerboundSetCarriedItemPacket;
import net.minecraft.world.phys.HitResult;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;

@EventBusSubscriber(modid = "avarice", value = Dist.CLIENT)
public final class PaxelInput {
    private static int previous = -1;
    private PaxelInput() { }

    @SubscribeEvent
    public static void attack(InputEvent.InteractionKeyMappingTriggered event) {
        var mc = Minecraft.getInstance();
        if (!event.isAttack() || mc.player == null || mc.player.isCreative()) return;
        if (mc.hitResult == null || mc.hitResult.getType() != HitResult.Type.BLOCK) { restore(); return; }
        if (mc.player.getInventory().getItem(AvariceInventoryMenu.PAXEL_SLOT).getItem() instanceof PaxelItem) {
            if (previous < 0 && mc.player.getInventory().getSelectedSlot() != AvariceInventoryMenu.PAXEL_SLOT)
                previous = mc.player.getInventory().getSelectedSlot();
            select(AvariceInventoryMenu.PAXEL_SLOT);
        } else if (AvariceInventorySlots.isWeapon(mc.player.getMainHandItem())) {
            event.setCanceled(true);
            event.setSwingHand(false);
        }
    }

    @SubscribeEvent
    public static void tick(ClientTickEvent.Pre event) {
        var mc = Minecraft.getInstance();
        if (previous >= 0 && (mc.player == null || com.revilodev.avarice.client.ui.ClientScreenAccess.current() != null || !mc.options.keyAttack.isDown()
                || mc.hitResult == null || mc.hitResult.getType() != HitResult.Type.BLOCK)) restore();
    }

    private static void restore() {
        var mc = Minecraft.getInstance();
        if (previous >= 0 && mc.player != null && mc.player.getInventory().getSelectedSlot() == AvariceInventoryMenu.PAXEL_SLOT) select(previous);
        previous = -1;
    }

    private static void select(int slot) {
        var mc = Minecraft.getInstance();
        if (mc.player.getInventory().getSelectedSlot() == slot) return;
        mc.player.getInventory().setSelectedSlot(slot);
        if (mc.getConnection() != null) mc.getConnection().send(new ServerboundSetCarriedItemPacket(slot));
    }
}

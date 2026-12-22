package com.revilodev.avarice.combat;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ShieldItem;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;

@EventBusSubscriber(modid = "avarice")
public final class Shields {
    private Shields() { }
    public static boolean held(LivingEntity entity) {
        return entity.getMainHandItem().getItem() instanceof ShieldItem || entity.getOffhandItem().getItem() instanceof ShieldItem;
    }
    public static float chance(LivingEntity entity) {
        float bonus = 0;
        if (net.neoforged.fml.ModList.get().isLoaded("runic"))
            bonus = net.revilodev.runic.stat.RuneStats.getTotalFromEquipment(entity, net.revilodev.runic.stat.RuneStatType.BLOCK_CHANCE);
        return Math.clamp(5 + bonus, 0, 100) / 100F;
    }
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void damage(net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent event) {
        if (!(event.getEntity() instanceof Player player) || player.level().isClientSide() || !held(player)
                || event.getAmount() <= 0 || event.getSource().getEntity() == null) return;
        if (player.getRandom().nextFloat() >= chance(player)) return;
        event.setAmount(0);
        event.setCanceled(true);
        player.level().playSound(null, player.blockPosition(), net.minecraft.sounds.SoundEvents.SHIELD_BLOCK.value(), net.minecraft.sounds.SoundSource.PLAYERS, 1, 1);
    }
    @SubscribeEvent public static void use(net.neoforged.neoforge.event.entity.player.PlayerInteractEvent.RightClickItem event) {
        if (!(event.getItemStack().getItem() instanceof ShieldItem)) return;
        event.setCanceled(true);
        event.setCancellationResult(net.minecraft.world.InteractionResult.FAIL);
    }
    @SubscribeEvent public static void start(net.neoforged.neoforge.event.entity.living.LivingEntityUseItemEvent.Start event) {
        if (event.getEntity() instanceof Player && event.getItem().getItem() instanceof ShieldItem) event.setCanceled(true);
    }
    @SubscribeEvent public static void tooltip(net.neoforged.neoforge.event.entity.player.ItemTooltipEvent event) {
        if (event.getItemStack().getItem() instanceof ShieldItem)
            event.getToolTip().add(net.minecraft.network.chat.Component.literal("Passive block: 5% base + Runic bonus").withStyle(net.minecraft.ChatFormatting.GRAY));
    }
}

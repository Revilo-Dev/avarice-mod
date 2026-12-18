package com.revilodev.avarice.combat;

import com.revilodev.avarice.network.QuiverState;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.*;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.item.*;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.OnDatapackSyncEvent;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.living.*;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

@EventBusSubscriber(modid = "avarice")
public final class Ranged {
    private Ranged() {}

    public static boolean weapon(ItemStack stack) {
        return stack.getItem() instanceof ProjectileWeaponItem
                || net.revilodev.runic.runes.RunicItemTargets.isRangedWeapon(stack);
    }

    @SubscribeEvent
    public static void projectile(LivingGetProjectileEvent event) {
        if (!(event.getEntity() instanceof Player player)
                || !weapon(event.getProjectileWeaponItemStack())) return;
        var arrows =
                player instanceof ServerPlayer server
                        ? Quiver.get(server).arrows(server.getUUID())
                        : QuiverState.arrows();
        ItemStack selected = Quiver.select(arrows, event.getProjectileWeaponItemStack());
        if (!selected.isEmpty()) event.setProjectileItemStack(selected);
    }

    @SubscribeEvent
    public static void start(LivingEntityUseItemEvent.Start event) {
        if (weapon(event.getItem()))
            event.getEntity().getPersistentData().putDouble("avarice_draw_fraction", 0);
    }

    @SubscribeEvent
    public static void draw(LivingEntityUseItemEvent.Tick event) {
        if (!(event.getEntity() instanceof Player) || !weapon(event.getItem())) return;
        double speed =
                event.getEntity().level().isClientSide()
                        ? QuiverState.balance().drawSpeed()
                        : RangedBalance.current().drawSpeed();
        double bonus =
                net.revilodev.runic.stat.RuneStats.get(event.getItem())
                                .get(net.revilodev.runic.stat.RuneStatType.DRAW_SPEED)
                        / 100.0;
        double progress =
                event.getEntity().getPersistentData().getDoubleOr("avarice_draw_fraction", 0)
                        + speed * (1 + bonus)
                        - 1;
        int extra = (int) Math.floor(progress);
        event.getEntity().getPersistentData().putDouble("avarice_draw_fraction", progress - extra);
        event.setDuration(Math.max(1, event.getDuration() - extra));
    }

    @SubscribeEvent
    public static void launched(EntityJoinLevelEvent event) {
        if (event.getLevel().isClientSide()
                || !(event.getEntity() instanceof Projectile projectile)
                || !(projectile.getOwner() instanceof Player owner)) return;
        if (projectile instanceof AbstractArrow arrow
                ? arrow.getWeaponItem() != null && weapon(arrow.getWeaponItem())
                : weapon(owner.getMainHandItem()))
            projectile.getPersistentData().putBoolean("avarice_ranged", true);
    }

    @SubscribeEvent
    public static void damage(LivingIncomingDamageEvent event) {
        if (event.getSource().getDirectEntity() instanceof Projectile projectile
                && projectile.getPersistentData().getBooleanOr("avarice_ranged", false))
            event.setAmount((float) (event.getAmount() * RangedBalance.current().damage()));
    }

    @SubscribeEvent
    public static void login(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) Quiver.sync(player);
    }

    @SubscribeEvent
    public static void respawn(PlayerEvent.PlayerRespawnEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) Quiver.sync(player);
    }

    @SubscribeEvent
    public static void reload(OnDatapackSyncEvent event) {
        if (event.getPlayer() != null) Quiver.sync(event.getPlayer());
        else for (var player : event.getPlayerList().getPlayers()) Quiver.sync(player);
    }

    @SubscribeEvent
    public static void migrate(PlayerTickEvent.Pre event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || player.isCreative()) return;
        for (int i = 0; i < 36; i++) {
            ItemStack stack = player.getInventory().getItem(i);
            if (Quiver.isArrow(stack)) Quiver.collect(player, stack);
        }
        for (int i = 3; i <= 5; i++) {
            ItemStack stack = player.getInventory().getItem(i);
            if (com.revilodev.avarice.inventory.SlotRules.accepts(i, stack)) continue;
            player.getInventory().setItem(i, ItemStack.EMPTY);
            if (!player.getInventory().add(stack))
                player.drop(stack, false, net.minecraft.util.Prediction.SERVER_ONLY);
        }
    }
}

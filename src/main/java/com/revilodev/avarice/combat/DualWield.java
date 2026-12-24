package com.revilodev.avarice.combat;

import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

@EventBusSubscriber(modid = "avarice")
public final class DualWield {
    private static final String SAVED = "avarice_dual_offhand";
    private static final String COPY = "avarice_dual_copy";
    private static final String CHARGED = "avarice_dual_charged";

    private DualWield() { }

    public static boolean copy(ItemStack stack) {
        return stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag().getBooleanOr(COPY, false);
    }

    public static boolean paired(ItemStack stack) {
        String path = BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath();
        return path.endsWith("_dagger") || path.endsWith("_sickle") || crossbow(stack);
    }

    public static boolean crossbow(ItemStack stack) {
        return BuiltInRegistries.ITEM.getKey(stack.getItem()).toString().equals("arsenal:dual_crossbow");
    }

    @SubscribeEvent
    public static void tick(PlayerTickEvent.Post event) {
        if (event.getEntity() instanceof ServerPlayer player) update(player);
    }

    public static void update(ServerPlayer player) {
        // copies are equipment views and must never become inventory loot
        for (int slot = 0; slot < 40; slot++)
            if (copy(player.getInventory().getItem(slot))) player.getInventory().setItem(slot, ItemStack.EMPTY);
        if (copy(player.containerMenu.getCarried())) player.containerMenu.setCarried(ItemStack.EMPTY);
        var main = player.getMainHandItem();
        if (!player.isAlive() || !paired(main) || copy(main)) { restore(player); return; }
        var offhand = player.getOffhandItem();
        if (!player.getPersistentData().contains(SAVED)) {
            var encoded = offhand.isEmpty() ? new CompoundTag()
                    : ItemStack.CODEC.encodeStart(player.registryAccess().createSerializationContext(NbtOps.INSTANCE), offhand).getOrThrow();
            player.getPersistentData().put(SAVED, encoded);
        } else if (!offhand.isEmpty() && !copy(offhand)) {
            restore(player);
            update(player);
            return;
        }
        net.minecraft.world.item.component.ChargedProjectiles charged = null;
        if (crossbow(main)) {
            var ops = player.registryAccess().createSerializationContext(NbtOps.INSTANCE);
            var stored = main.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag().get(CHARGED);
            charged = copy(offhand) && offhand.is(main.getItem())
                    ? offhand.getOrDefault(DataComponents.CHARGED_PROJECTILES, net.minecraft.world.item.component.ChargedProjectiles.EMPTY)
                    : stored == null ? net.minecraft.world.item.component.ChargedProjectiles.EMPTY
                    : net.minecraft.world.item.component.ChargedProjectiles.CODEC.parse(ops, stored).getOrThrow();
            var encoded = charged.isEmpty() ? null : net.minecraft.world.item.component.ChargedProjectiles.CODEC.encodeStart(ops, charged).getOrThrow();
            CustomData.update(DataComponents.CUSTOM_DATA, main, tag -> { if (encoded == null) tag.remove(CHARGED); else tag.put(CHARGED, encoded); });
        }
        var duplicate = main.copyWithCount(1);
        if (charged != null) duplicate.set(DataComponents.CHARGED_PROJECTILES, charged);
        CustomData.update(DataComponents.CUSTOM_DATA, duplicate, tag -> tag.putBoolean(COPY, true));
        if (!ItemStack.matches(offhand, duplicate)) player.setItemSlot(EquipmentSlot.OFFHAND, duplicate);
    }

    public static void restore(ServerPlayer player) {
        var data = player.getPersistentData();
        if (!data.contains(SAVED)) {
            if (copy(player.getOffhandItem())) player.setItemSlot(EquipmentSlot.OFFHAND, ItemStack.EMPTY);
            return;
        }
        var saved = data.getCompoundOrEmpty(SAVED);
        var original = saved.isEmpty() ? ItemStack.EMPTY
                : ItemStack.CODEC.parse(player.registryAccess().createSerializationContext(NbtOps.INSTANCE), saved).getOrThrow();
        data.remove(SAVED);
        if (copy(player.getOffhandItem()) || player.getOffhandItem().isEmpty()) player.setItemSlot(EquipmentSlot.OFFHAND, original);
        else if (!original.isEmpty() && !player.getInventory().add(original)) player.drop(original, false, net.minecraft.util.Prediction.SERVER_ONLY);
    }

    @SubscribeEvent
    public static void death(LivingDeathEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) restore(player);
    }

    @SubscribeEvent
    public static void logout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) restore(player);
    }
}

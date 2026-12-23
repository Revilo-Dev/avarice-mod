package com.revilodev.avarice.inventory;

import com.revilodev.avarice.Avarice;
import com.revilodev.avarice.world.AvariceDimensions;
import com.revilodev.avarice.item.BailStoneItem;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.core.Holder;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.PotionItem;
import net.minecraft.world.item.ThrowablePotionItem;

public final class AvariceInventorySlots {
    public static final TagKey<Item> WEAPONS = TagKey.create(net.minecraft.core.registries.Registries.ITEM, Identifier.fromNamespaceAndPath(Avarice.MODID, "weapons"));
    private static final TagKey<Item> ARSENAL_WEAPONS = TagKey.create(net.minecraft.core.registries.Registries.ITEM, Identifier.fromNamespaceAndPath("arsenal", "weapons"));
    public static final TagKey<Item> TRINKETS = TagKey.create(net.minecraft.core.registries.Registries.ITEM, Identifier.fromNamespaceAndPath(Avarice.MODID, "trinkets"));
    public static final TagKey<Item> MAGNETS = TagKey.create(net.minecraft.core.registries.Registries.ITEM, Identifier.fromNamespaceAndPath(Avarice.MODID, "magnets"));
    private static final TagKey<Item> UTILITY = TagKey.create(net.minecraft.core.registries.Registries.ITEM, Identifier.fromNamespaceAndPath(Avarice.MODID, "utility"));
    private static final Identifier WEAPON_SPEED = Identifier.fromNamespaceAndPath(Avarice.MODID, "slotted_weapon_speed");
    private static final Identifier WEAPON_DAMAGE = Identifier.fromNamespaceAndPath(Avarice.MODID, "slotted_weapon_damage");

    public static final long REPLACEMENT_COOLDOWN_TICKS = 10L;
    private static final Map<UUID, long[]> COOLDOWNS = new ConcurrentHashMap<>();
    private static final Map<UUID, long[]> CLIENT_COOLDOWNS = new ConcurrentHashMap<>();

    private AvariceInventorySlots() { }

    public static boolean mayPlace(Player player, Role role, ItemStack stack) {
        if (player.isCreative() || stack.isEmpty()) return true;
        return switch (role) {
            case GENERAL -> !isWeapon(stack) && !stack.is(TRINKETS);
            case PRIMARY, SECONDARY -> isWeapon(stack) && !onCooldown(player, role);
            case TRINKET -> isUtility(stack) && !onCooldown(player, role);
        };
    }

    public static boolean isUtility(ItemStack stack) {
        return !stack.isEmpty() && !com.revilodev.avarice.workshop.Crafting.bomb(stack) && (isConsumableUtility(stack.getItem())
                || stack.is(TRINKETS) || stack.is(UTILITY) || stack.getItem() instanceof BailStoneItem
                || stack.is(com.revilodev.avarice.registry.AvariceItems.HUNTERS_COMPASS.get()));
    }
    public static boolean isConsumableUtility(Item item) {
        return item instanceof com.revilodev.avarice.item.HeartStone || item == Items.GOLDEN_APPLE || item == Items.ENCHANTED_GOLDEN_APPLE
                || item instanceof PotionItem || item instanceof ThrowablePotionItem;
    }

    public static void updateWeaponModifiers(Player player, int selectedSlot) {
        boolean weapon = isWeapon(player.getMainHandItem()) && isWeaponSlot(selectedSlot);
        boolean secondary = weapon && selectedSlot == AvariceInventoryMenu.SECONDARY_SLOT;
        double speed = secondary ? -0.02 : 0;
        updateModifier(player, Attributes.ATTACK_SPEED, WEAPON_SPEED, speed);
        updateModifier(player, Attributes.ATTACK_DAMAGE, WEAPON_DAMAGE, secondary ? -0.01 : 0);
    }

    private static void updateModifier(Player player, Holder<Attribute> type, Identifier id, double amount) {
        var attribute = player.getAttribute(type);
        if (attribute == null) return;
        var current = attribute.getModifier(id);
        if (current != null && current.amount() == amount) return;
        if (current != null) attribute.removeModifier(id);
        if (amount != 0) {
            attribute.addTransientModifier(new AttributeModifier(id, amount, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
        }
    }

    public static void markPlaced(Player player, Role role, ItemStack previous, ItemStack current) {
        if (player.isCreative() || player.level().isClientSide() || !isCooldownRole(role) || previous.isEmpty() || current.isEmpty() || ItemStack.isSameItemSameComponents(previous, current) || !inDungeon(player)) return;
        COOLDOWNS.computeIfAbsent(player.getUUID(), ignored -> new long[3])[cooldownIndex(role)] = player.level().getGameTime() + REPLACEMENT_COOLDOWN_TICKS;
        if (player instanceof net.minecraft.server.level.ServerPlayer serverPlayer) {
            net.neoforged.neoforge.network.PacketDistributor.sendToPlayer(serverPlayer,
                    new com.revilodev.avarice.network.SlotCooldown(role.ordinal(), (int) REPLACEMENT_COOLDOWN_TICKS));
        }
    }

    public static boolean onCooldown(Player player, Role role) {
        if (player.isCreative() || !isCooldownRole(role) || !inDungeon(player)) return false;
        long[] cooldowns = cooldowns(player).get(player.getUUID());
        return cooldowns != null && cooldowns[cooldownIndex(role)] > player.level().getGameTime();
    }

    public static long cooldownRemaining(Player player, Role role) {
        if (!isCooldownRole(role)) return 0;
        long[] cooldowns = cooldowns(player).get(player.getUUID());
        return cooldowns == null ? 0 : Math.max(0, cooldowns[cooldownIndex(role)] - player.level().getGameTime());
    }

    private static boolean inDungeon(Player player) { return player.level().dimension().equals(AvariceDimensions.DUNGEON); }
    private static Map<UUID, long[]> cooldowns(Player player) { return player.level().isClientSide() ? CLIENT_COOLDOWNS : COOLDOWNS; }
    public static void syncCooldown(Player player, int roleId, int ticks) {
        if (!player.level().isClientSide() || roleId < 0 || roleId >= Role.values().length) return;
        Role role = Role.values()[roleId];
        if (isCooldownRole(role)) CLIENT_COOLDOWNS.computeIfAbsent(player.getUUID(), ignored -> new long[3])[cooldownIndex(role)] = player.level().getGameTime() + Math.max(0, ticks);
    }
    public static void clearCooldowns(Player player) {
        COOLDOWNS.remove(player.getUUID());
        CLIENT_COOLDOWNS.remove(player.getUUID());
    }
    private static boolean isCooldownRole(Role role) { return role != Role.GENERAL; }
    private static int cooldownIndex(Role role) { return switch (role) { case PRIMARY -> 0; case SECONDARY -> 1; case TRINKET -> 2; case GENERAL -> throw new IllegalArgumentException("General slots have no cooldown"); }; }

    public static boolean isWeapon(ItemStack stack) {
        return !stack.isEmpty() && !(stack.getItem() instanceof com.revilodev.avarice.item.PaxelItem) && (stack.is(WEAPONS) || stack.is(ARSENAL_WEAPONS));
    }

    public static boolean isWeaponSlot(int inventorySlot) {
        return inventorySlot == AvariceInventoryMenu.PRIMARY_SLOT || inventorySlot == AvariceInventoryMenu.SECONDARY_SLOT;
    }

    public static boolean canUseWeapon(Player player, net.minecraft.world.InteractionHand hand) {
        if (hand == net.minecraft.world.InteractionHand.OFF_HAND
                && com.revilodev.avarice.combat.DualWield.copy(player.getOffhandItem())) return true;
        if (player.isCreative()) return true;
        if (!isWeapon(player.getItemInHand(hand))) return true;
        return hand == net.minecraft.world.InteractionHand.MAIN_HAND
                && isWeaponSlot(player.getInventory().getSelectedSlot());
    }

    public enum Role { GENERAL, PRIMARY, SECONDARY, TRINKET }
}

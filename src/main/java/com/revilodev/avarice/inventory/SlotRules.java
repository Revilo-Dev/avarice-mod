package com.revilodev.avarice.inventory;

import com.revilodev.avarice.world.AvariceDimensions;

import net.minecraft.world.entity.player.*;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.ItemStack;

public final class SlotRules {
    private SlotRules() {}

    public static boolean inDungeon(Player player) {
        return player.level().dimension().equals(AvariceDimensions.DUNGEON);
    }

    public static AvariceInventorySlots.Role role(int index) {
        return switch (index) {
            case 3 -> AvariceInventorySlots.Role.PRIMARY;
            case 4 -> AvariceInventorySlots.Role.SECONDARY;
            case 5 -> AvariceInventorySlots.Role.TRINKET;
            default -> AvariceInventorySlots.Role.GENERAL;
        };
    }

    public static boolean equipment(int index) {
        return index >= 3 && index <= 5 || index == AvariceInventoryMenu.PAXEL_SLOT;
    }

    public static boolean locked(Slot slot, Player player) {
        return locked(slot, player, inDungeon(player));
    }

    private static boolean locked(Slot slot, Player player, boolean dungeon) {
        return slot.container == player.getInventory()
                && !player.isCreative()
                && (AvariceInventorySlots.isWeaponSlot(slot.getContainerSlot()) || armor(slot.getContainerSlot()))
                && dungeon
                && !slot.getItem().isEmpty();
    }

    public static boolean armor(int index) { return index >= 36 && index <= 39; }

    public static boolean accepts(int index, ItemStack item) {
        if (index == AvariceInventoryMenu.PAXEL_SLOT) return item.isEmpty() || item.getItem() instanceof com.revilodev.avarice.item.PaxelItem;
        return !equipment(index)
                || item.isEmpty()
                || (index == 5
                        ? AvariceInventorySlots.isUtility(item)
                        : AvariceInventorySlots.isWeapon(item));
    }

    public static boolean accepts(Player player, int index, ItemStack item) {
        return player.isCreative() || accepts(index, item);
    }

    public static boolean click(
            AbstractContainerMenu menu,
            int slotId,
            int button,
            ContainerInput type,
            Player player) {
        return click(menu, slotId, button, type, player, inDungeon(player));
    }

    static boolean click(
            AbstractContainerMenu menu,
            int slotId,
            int button,
            ContainerInput type,
            Player player,
            boolean dungeon) {
        Slot clicked = slotId >= 0 && slotId < menu.slots.size() ? menu.getSlot(slotId) : null;
        if (com.revilodev.avarice.combat.DualWield.copy(menu.getCarried())
                || clicked != null && com.revilodev.avarice.combat.DualWield.copy(clicked.getItem())
                || type == ContainerInput.SWAP && button == 40
                && com.revilodev.avarice.combat.DualWield.copy(player.getOffhandItem())) return true;
        if (player.isCreative()) return false;
        Slot slot = slotId >= 0 && slotId < menu.slots.size() ? menu.getSlot(slotId) : null;
        if (slot != null && armor(slot.getContainerSlot()) && locked(slot, player, dungeon)) {
            ItemStack incoming = type == ContainerInput.PICKUP ? menu.getCarried()
                    : type == ContainerInput.SWAP && button >= 0 && button < 9 ? player.getInventory().getItem(button) : ItemStack.EMPTY;
            if ((type == ContainerInput.PICKUP || type == ContainerInput.SWAP) && incoming.getCount() == 1 && slot.mayPlace(incoming)
                    && (type != ContainerInput.SWAP || accepts(button, slot.getItem()))) {
                ItemStack old = slot.getItem();
                slot.setByPlayer(incoming, old);
                if (type == ContainerInput.PICKUP) menu.setCarried(old);
                else player.getInventory().setItem(button, old);
                menu.broadcastChanges();
            }
            return true;
        }
        if (type == ContainerInput.SWAP && slot != null) {
            int target = button == 40 ? 40 : button;
            if (target < 0 || target > 40) return true;
            ItemStack incoming = slot.getItem();
            if (!accepts(target, incoming)) return true;
            if (equipment(target) && AvariceInventorySlots.onCooldown(player, role(target)))
                return true;
            if (AvariceInventorySlots.isWeaponSlot(target)
                    && dungeon
                    && !player.getInventory().getItem(target).isEmpty()
                    && !AvariceInventorySlots.isWeapon(incoming)) return true;
            if (AvariceInventorySlots.isWeaponSlot(target) && dungeon && !locked(slot, player, dungeon)) {
                ItemStack previous = player.getInventory().getItem(target);
                if (incoming.getCount() != 1 || !slot.mayPickup(player) || !slot.mayPlace(previous)) return true;
                slot.setByPlayer(previous, incoming);
                player.getInventory().setItem(target, incoming);
                AvariceInventorySlots.markPlaced(player, role(target), previous, incoming);
                menu.broadcastChanges();
                return true;
            }
        }
        if (slot == null) return false;
        if (type == ContainerInput.PICKUP
                && slot.container == player.getInventory()
                && equipment(slot.getContainerSlot())
                && !accepts(slot.getContainerSlot(), menu.getCarried())) return true;
        if (!locked(slot, player, dungeon)) return false;
        if (type == ContainerInput.PICKUP) {
            ItemStack incoming = menu.getCarried();
            if (!AvariceInventorySlots.isWeapon(incoming)
                    || incoming.getCount() != 1
                    || !slot.mayPlace(incoming)
                    || AvariceInventorySlots.onCooldown(player, role(slot.getContainerSlot())))
                return true;
            ItemStack old = slot.getItem();
            slot.setByPlayer(incoming, old);
            menu.setCarried(old);
            menu.broadcastChanges();
            return true;
        }
        if (type == ContainerInput.SWAP && button >= 0 && button < 9) {
            ItemStack incoming = player.getInventory().getItem(button);
            if (!AvariceInventorySlots.isWeapon(incoming)
                    || incoming.getCount() != 1
                    || !accepts(button, slot.getItem())
                    || AvariceInventorySlots.onCooldown(player, role(slot.getContainerSlot())))
                return true;
            ItemStack old = slot.getItem();
            slot.setByPlayer(incoming, old);
            player.getInventory().setItem(button, old);
            menu.broadcastChanges();
            return true;
        }
        return type != ContainerInput.CLONE;
    }
}

package com.revilodev.avarice.inventory;

import com.revilodev.avarice.registry.AvariceMenus;
import com.revilodev.avarice.persistence.PlayerDataStore;
import com.revilodev.avarice.item.Pouch;
import com.revilodev.avarice.item.TierItem;
import com.revilodev.avarice.knowledge.KnowledgeBook;
import com.revilodev.avarice.currency.LootValue;
import java.util.Objects;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.util.Prediction;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.Container;
import net.minecraft.server.level.ServerPlayer;

public final class AvariceInventoryMenu extends AbstractContainerMenu {
    public static final int TRASH_X = 175;
    public static final int TRASH_Y = 142;
    public static final int HOTBAR_SLOT_Y = 142;
    public static final int PRIMARY_SLOT = 3;
    public static final int SECONDARY_SLOT = 4;
    public static final int UTILITY_SLOT = 5;
    public static final int PAXEL_SLOT = 8;
    private final net.minecraft.world.SimpleContainer trash = new net.minecraft.world.SimpleContainer(1);
    private final Player player;

    public AvariceInventoryMenu(int containerId, Inventory inventory) {
        super(AvariceMenus.INVENTORY.get(), containerId);
        player = inventory.player;
        addArmorSlots(inventory);
        addMainInventorySlots(inventory);
        addHotbarSlots(inventory);
        addSlot(new Slot(new MagnetSlotContainer(player), 0, 80, 44) {
            @Override public boolean mayPlace(ItemStack stack) { return stack.is(AvariceInventorySlots.MAGNETS); }
            @Override public int getMaxStackSize() { return 1; }
        });
        addSlot(new Slot(inventory, 40, 80, 62) {
            @Override public boolean mayPlace(ItemStack stack) { return com.revilodev.avarice.workshop.Crafting.bomb(stack) || !AvariceInventorySlots.isWeapon(stack); }
            @Override public void setByPlayer(ItemStack itemStack, ItemStack previous) { player.onEquipItem(EquipmentSlot.OFFHAND, previous, itemStack); super.setByPlayer(itemStack, previous); }
        });
        addSlot(new Slot(trash, 0, TRASH_X, TRASH_Y) {
            @Override public boolean isActive() { return com.revilodev.avarice.knowledge.Research.knows(player, com.revilodev.avarice.knowledge.Knowledge.TRASH); }
            @Override public boolean mayPlace(ItemStack stack) { return canTrash(stack) && com.revilodev.avarice.knowledge.Research.knows(player, com.revilodev.avarice.knowledge.Knowledge.TRASH); }
            @Override public boolean mayPickup(Player player) { return false; }
            @Override public void set(ItemStack itemStack) {
                super.set(itemStack);
                sellTrash();
            }
        });
    }

    public int trashIndex() { return slots.size() - 1; }
    @Override public boolean clickMenuButton(Player player, int id) {
        if (!(player instanceof ServerPlayer serverPlayer) || this.player != player || id < 4096 || !getCarried().isEmpty()) return false;
        int index = (id - 4096) / 2;
        if (index < 0 || index >= slots.size()) return false;
        var slot = slots.get(index);
        if (!slot.isActive() || !(slot.getItem().getItem() instanceof com.revilodev.avarice.item.MagnetItem)) return false;
        var stack = slot.getItem().copy();
        com.revilodev.avarice.item.MagnetItem.configure(stack, (id - 4096) % 2 == 1);
        serverPlayer.sendOverlayMessage(net.minecraft.network.chat.Component.literal(com.revilodev.avarice.item.MagnetFilter.read(stack).summary()));
        slot.set(stack); slot.setChanged(); broadcastChanges();
        var data = PlayerDataStore.get(serverPlayer.level().getServer());
        com.revilodev.avarice.network.Network.sendPlayerData(serverPlayer, data.getOrCreate(player.getUUID()));
        return true;
    }

    @Override
    public void broadcastChanges() {
        super.broadcastChanges();
    }

    @Override
    public void removed(Player player) {
        sellTrash();
        super.removed(player);
    }

    private void addArmorSlots(Inventory inventory) {
        EquipmentSlot[] slots = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
        for (int index = 0; index < slots.length; index++) {
            EquipmentSlot equipmentSlot = slots[index];
            addSlot(new Slot(inventory, 39 - index, 8, 8 + index * 18) {
                @Override public boolean mayPlace(ItemStack stack) { return player.getEquipmentSlotForItem(stack) == equipmentSlot; }
                @Override public int getMaxStackSize() { return 1; }
            });
        }
    }

    private void addMainInventorySlots(Inventory inventory) {
        for (int row = 0; row < 3; row++) for (int column = 0; column < 9; column++) addSlot(new Slot(inventory, column + (row + 1) * 9, 8 + column * 18, 84 + row * 18));
    }

    private void addHotbarSlots(Inventory inventory) {
        for (int index = 0; index < 9; index++) {
            if (index == PAXEL_SLOT) {
                addSlot(new Slot(inventory, index, 80, 26) {
                    @Override public boolean mayPlace(ItemStack stack) { return stack.getItem() instanceof com.revilodev.avarice.item.PaxelItem; }
                    @Override public int getMaxStackSize() { return 1; }
                });
                continue;
            }
            AvariceInventorySlots.Role role = switch (index) { case SECONDARY_SLOT -> AvariceInventorySlots.Role.SECONDARY; case PRIMARY_SLOT -> AvariceInventorySlots.Role.PRIMARY; case UTILITY_SLOT -> AvariceInventorySlots.Role.TRINKET; default -> AvariceInventorySlots.Role.GENERAL; };
            addSlot(new RestrictedSlot(inventory, index, hotbarSlotX(index), HOTBAR_SLOT_Y, player, role));
        }
    }

    public static int hotbarSlotX(int index) {
        return 8 + index * 18;
    }

    @Override public boolean stillValid(Player player) { return Objects.equals(this.player, player); }
    @Override
    public ItemStack quickMoveStack(Player player, int slotIndex) {
        if (!(player instanceof ServerPlayer serverPlayer) || slotIndex < 0 || slotIndex >= trashIndex()) return ItemStack.EMPTY;
        Slot sourceSlot = slots.get(slotIndex);
        if (SlotRules.locked(sourceSlot, player) || sourceSlot.container != player.getInventory()) return ItemStack.EMPTY;
        ItemStack source = sourceSlot.getItem();
        if (!canSell(source)) return ItemStack.EMPTY;
        return sellAll(serverPlayer, slotIndex);
    }

    public ItemStack sellAll(ServerPlayer serverPlayer, int slotIndex) {
        if (!com.revilodev.avarice.knowledge.Research.knows(serverPlayer, com.revilodev.avarice.knowledge.Knowledge.TRASH)) return ItemStack.EMPTY;
        if (slotIndex < 0 || slotIndex >= trashIndex()) return ItemStack.EMPTY;
        Slot sourceSlot = slots.get(slotIndex);
        if (SlotRules.locked(sourceSlot, serverPlayer) || sourceSlot.container != serverPlayer.getInventory()) return ItemStack.EMPTY;
        ItemStack source = sourceSlot.getItem();
        if (!canSell(source)) return ItemStack.EMPTY;
        ItemStack original = source.copy();
        long payout = 0;
        for (Slot slot : slots) {
            if (SlotRules.locked(slot, player) || slot.container != player.getInventory() || !ItemStack.isSameItemSameComponents(source, slot.getItem())
                    || !canSell(slot.getItem())) continue;
            payout = safeAdd(payout, payout(serverPlayer, slot.getItem()));
            slot.setByPlayer(ItemStack.EMPTY, slot.getItem());
        }
        finishSale(serverPlayer, payout);
        serverPlayer.level().playSound(null, serverPlayer.blockPosition(), net.minecraft.sounds.SoundEvents.FURNACE_FIRE_CRACKLE, net.minecraft.sounds.SoundSource.PLAYERS, .8F, 1F);
        return original;
    }

    private void sellTrash() {
        if (!(player instanceof ServerPlayer serverPlayer)) return;
        ItemStack stack = trash.removeItemNoUpdate(0);
        if (stack.isEmpty()) return;
        if (!com.revilodev.avarice.knowledge.Research.knows(serverPlayer, com.revilodev.avarice.knowledge.Knowledge.TRASH)) {
            serverPlayer.getInventory().placeItemBackInInventory(stack, Prediction.SERVER_ONLY);
            return;
        }
        if (!canSell(stack)) serverPlayer.getInventory().placeItemBackInInventory(stack, Prediction.SERVER_ONLY);
        else {
            finishSale(serverPlayer, payout(serverPlayer, stack));
            serverPlayer.level().playSound(null, serverPlayer.blockPosition(), net.minecraft.sounds.SoundEvents.FURNACE_FIRE_CRACKLE, net.minecraft.sounds.SoundSource.PLAYERS, .8F, 1F);
        }
    }

    public static boolean canTrash(ItemStack stack) { return trashable(stack, 0); }
    private static boolean trashable(ItemStack stack, int depth) {
        if (stack.isEmpty() || depth > 16 || com.revilodev.avarice.combat.DualWield.copy(stack)) return false;
        var container = stack.get(net.minecraft.core.component.DataComponents.CONTAINER);
        if (container != null && container.nonEmptyItemCopyStream().anyMatch(item -> !trashable(item, depth + 1))) return false;
        var bundle = stack.get(net.minecraft.core.component.DataComponents.BUNDLE_CONTENTS);
        return bundle == null || bundle.itemCopies().allMatch(item -> trashable(item, depth + 1));
    }
    private static boolean canSell(ItemStack stack) { return canTrash(stack); }

    public static boolean sacrificeable(ItemStack stack) {
        return !stack.isEmpty() && !protectedItem(stack) && LootValue.isSellable(stack) && LootValue.value(stack) > 0;
    }

    private static boolean protectedItem(ItemStack stack) {
        return stack.getItem() instanceof Pouch || stack.getItem() instanceof KnowledgeBook
                || stack.isDamageableItem() || stack.getItem() instanceof TierItem && !isMetal(stack)
                || AvariceInventorySlots.isWeapon(stack) || stack.is(Items.BOOK)
                || stack.is(Items.ENCHANTED_BOOK) || stack.is(Items.WRITABLE_BOOK) || stack.is(Items.WRITTEN_BOOK);
    }

    private static boolean isMetal(ItemStack stack) {
        var id = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(stack.getItem());
        return id != null && id.getNamespace().equals(com.revilodev.avarice.Avarice.MODID)
                && (id.getPath().endsWith("_ingot") || id.getPath().endsWith("_scrap")
                || id.getPath().equals("metal_ingot") || id.getPath().equals("scrap_metal"));
    }

    private static long payout(ServerPlayer player, ItemStack stack) {
        int upgrades = 0;
        for (int tier = 7; tier >= 1; tier--) {
            if (com.revilodev.avarice.knowledge.Research.knows(player, "avarice:salvage_" + tier)) { upgrades = tier; break; }
        }
        return TrashValue.payout(LootValue.value(stack), upgrades);
    }

    private static long safeAdd(long first, long second) {
        return Long.MAX_VALUE - first < second ? Long.MAX_VALUE : first + second;
    }

    private static void finishSale(ServerPlayer player, long payout) {
        if (payout <= 0) return;
        long balance = com.revilodev.avarice.currency.Coins.balance(player);
        long paid = Math.min(payout, Long.MAX_VALUE - balance);
        com.revilodev.avarice.currency.Coins.add(player, paid);
        com.revilodev.avarice.network.Network.sendSaleFeedback(player, paid);
    }

    private static final class RestrictedSlot extends Slot {
        private final Player player;
        private final AvariceInventorySlots.Role role;
        private RestrictedSlot(Inventory inventory, int index, int x, int y, Player player, AvariceInventorySlots.Role role) { super(inventory, index, x, y); this.player = player; this.role = role; }
        @Override public boolean mayPlace(ItemStack stack) { return AvariceInventorySlots.mayPlace(player, role, stack); }
        @Override public boolean mayPickup(Player player) { return !SlotRules.locked(this, player) && !AvariceInventorySlots.onCooldown(this.player, role); }
        @Override public void setByPlayer(ItemStack stack, ItemStack previous) { super.setByPlayer(stack, previous); AvariceInventorySlots.markPlaced(player, role, previous, stack); }
    }

    private static final class MagnetSlotContainer implements Container {
        private final Player player;
        private ItemStack clientItem = ItemStack.EMPTY;

        private MagnetSlotContainer(Player player) { this.player = player; }
        @Override public int getContainerSize() { return 1; }
        @Override public boolean isEmpty() { return getItem(0).isEmpty(); }
        @Override public ItemStack getItem(int index) { return index == 0 ? readItem() : ItemStack.EMPTY; }
        @Override public ItemStack removeItem(int index, int amount) {
            if (index != 0 || amount <= 0) return ItemStack.EMPTY;
            ItemStack current = readItem();
            ItemStack removed = current.split(amount);
            writeItem(current);
            return removed;
        }
        @Override public ItemStack removeItemNoUpdate(int index) {
            if (index != 0) return ItemStack.EMPTY;
            ItemStack current = readItem();
            writeItem(ItemStack.EMPTY);
            return current;
        }
        @Override public void setItem(int index, ItemStack itemStack) { if (index == 0) writeItem(itemStack); }
        @Override public void setChanged() { }
        @Override public boolean stillValid(Player player) { return this.player == player; }
        @Override public void clearContent() { writeItem(ItemStack.EMPTY); }

        private ItemStack readItem() {
            if (player instanceof ServerPlayer serverPlayer) return PlayerDataStore.get(serverPlayer.level().getServer()).magnetSlot(player.getUUID());
            return clientItem;
        }

        private void writeItem(ItemStack itemStack) {
            ItemStack stored = itemStack.isEmpty() ? ItemStack.EMPTY : itemStack.copyWithCount(1);
            if (player instanceof ServerPlayer serverPlayer) PlayerDataStore.get(serverPlayer.level().getServer()).setMagnetSlot(player.getUUID(), stored);
            else clientItem = stored;
        }
    }
}

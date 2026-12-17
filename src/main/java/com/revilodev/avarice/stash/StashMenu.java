package com.revilodev.avarice.stash;

import com.revilodev.avarice.registry.AvariceMenus;
import java.util.List;
import java.util.Locale;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.DataSlot;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import com.revilodev.avarice.registry.AvariceBlocks;

public final class StashMenu extends AbstractContainerMenu {
    public static final int ROWS = 6;
    public static final int COLUMNS = 9;
    public static final int SIZE = ROWS * COLUMNS;
    public static final int X = 8;
    public static final int Y = 20;
    public static final int PREVIOUS = SIZE;
    public static final int NEXT = SIZE + 1;

    public static final int DEPOSIT = SIZE + 2;

    private final SimpleContainer preview = new SimpleContainer(SIZE);
    private final DataSlot[][] counts = new DataSlot[SIZE][4];
    private final DataSlot depositedLow = addDataSlot(DataSlot.standalone());
    private final DataSlot depositedHigh = addDataSlot(DataSlot.standalone());
    private final DataSlot depositAttempt = addDataSlot(DataSlot.standalone());
    private final ContainerLevelAccess access;
    private List<Stash.Entry> visible = List.of();
    private String query = "";
    private int firstRow;

    public StashMenu(int id, Inventory inventory) {
        this(id, inventory, ContainerLevelAccess.NULL);
    }

    public StashMenu(int id, Inventory inventory, ContainerLevelAccess access) {
        super(AvariceMenus.STASH.get(), id);
        this.access = access;
        for (int row = 0; row < SIZE; row++) {
            addSlot(new Slot(preview, row, X + row % COLUMNS * 18, Y + row / COLUMNS * 18) {
                @Override public boolean mayPlace(ItemStack stack) { return false; }
            });
            for (int part = 0; part < 4; part++) counts[row][part] = addDataSlot(DataSlot.standalone());
        }
        for (int index = 9; index < 36; index++) {
            addSlot(new Slot(inventory, index, X + index % COLUMNS * 18, 141 + (index / COLUMNS - 1) * 18));
        }
        for (int index = 0; index < COLUMNS; index++) {
            addSlot(new Slot(inventory, index, X + index * 18, 198));
        }
        if (inventory.player instanceof ServerPlayer player) refresh(player);
    }

    public int depositAttempt() { return depositAttempt.get() & 0xffff; }

    public long deposited() {
        return (depositedLow.get() & 0xffffL) | ((depositedHigh.get() & 0xffffL) << 16);
    }

    public long count(int row) {
        long value = 0;
        for (int part = 0; part < 4; part++) value |= (counts[row][part].get() & 0xffffL) << (part * 16);
        return value;
    }

    public void search(ServerPlayer player, String query) {
        if (!stillValid(player)) return;
        this.query = query.strip().toLowerCase(Locale.ROOT);
        firstRow = 0;
        refresh(player);
    }

    @Override
    public boolean clickMenuButton(Player player, int id) {
        if (!(player instanceof ServerPlayer serverPlayer) || !stillValid(player)) return false;
        if (id == PREVIOUS) firstRow = Math.max(0, firstRow - 1);
        else if (id == NEXT) firstRow++;
        else if (id == DEPOSIT) {
            depositAll(serverPlayer);
            return true;
        }
        else if (id >= 0 && id < visible.size()) Stash.get(serverPlayer).withdraw(serverPlayer, visible.get(id));
        else return false;
        refresh(serverPlayer);
        return true;
    }

    public void depositAll(ServerPlayer player) {
        if (player.containerMenu != this || !stillValid(player)) return;
        int added = Stash.get(player).collect(player);
        long total = deposited() + added;
        depositedLow.set((short) total);
        depositedHigh.set((short) (total >>> 16));
        depositAttempt.set((short) (depositAttempt() + 1));
        refresh(player);
    }

    private void refresh(ServerPlayer player) {
        var results = Stash.get(player).entries(player).stream()
                .filter(entry -> entry.item().getHoverName().getString().toLowerCase(Locale.ROOT).contains(query)
                        || BuiltInRegistries.ITEM.getKey(entry.item().getItem()).toString().contains(query))
                .toList();
        firstRow = Math.min(firstRow, Math.max(0, (results.size() + COLUMNS - 1) / COLUMNS - ROWS));
        int start = firstRow * COLUMNS;
        visible = results.subList(start, Math.min(start + SIZE, results.size()));
        for (int row = 0; row < SIZE; row++) {
            var entry = row < visible.size() ? visible.get(row) : null;
            preview.setItem(row, entry == null ? ItemStack.EMPTY : entry.item().copy());
            long count = entry == null ? 0 : entry.count();
            for (int part = 0; part < 4; part++) counts[row][part].set((short) (count >>> (part * 16)));
        }
        broadcastChanges();
    }

    @Override
    public void clicked(int slot, int button, net.minecraft.world.inventory.ContainerInput type, Player player) {
        if (slot >= 0 && slot < SIZE) {
            if (!(player instanceof ServerPlayer serverPlayer)) return;
            Stash.Entry entry = slot < visible.size() ? visible.get(slot) : null;
            if (entry == null && getCarried().isEmpty()) return;
            if (type == ContainerInput.QUICK_MOVE) {
                if (entry != null) Stash.get(serverPlayer).withdraw(serverPlayer, entry);
            } else if (type == ContainerInput.PICKUP) {
                handlePickup(serverPlayer, entry, button == 1);
            }
            refresh(serverPlayer);
            return;
        }
        super.clicked(slot, button, type, player);
    }

    private void handlePickup(ServerPlayer player, Stash.Entry entry, boolean one) {
        ItemStack carried = getCarried();
        if (carried.isEmpty()) {
            if (entry == null) return;
            int amount = (int) Math.min(entry.count(), entry.item().getMaxStackSize());
            if (one) amount = Math.max(1, (amount + 1) / 2);
            setCarried(Stash.get(player).take(entry, amount, player));
            return;
        }
        if (!Stash.isStashable(carried) || (entry != null && !ItemStack.isSameItemSameComponents(carried, entry.item()))) return;
        int amount = one ? 1 : carried.getCount();
        ItemStack deposit = carried.copyWithCount(amount);
        int moved = Stash.get(player).deposit(player, deposit);
        if (moved > 0) carried.shrink(moved);
    }

    @Override
    public ItemStack quickMoveStack(Player player, int slotIndex) {
        if (!(player instanceof ServerPlayer serverPlayer) || slotIndex < SIZE || slotIndex >= slots.size()) return ItemStack.EMPTY;
        ItemStack source = getSlot(slotIndex).getItem();
        if (!Stash.isStashable(source)) return ItemStack.EMPTY;
        ItemStack moved = source.copy();
        int deposited = Stash.get(serverPlayer).deposit(serverPlayer, source);
        if (deposited <= 0) return ItemStack.EMPTY;
        source.shrink(deposited);
        refresh(serverPlayer);
        return moved;
    }
    @Override public boolean stillValid(Player player) { return stillValid(access, player, AvariceBlocks.STASH.get()); }
}

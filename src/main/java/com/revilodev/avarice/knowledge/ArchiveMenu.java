package com.revilodev.avarice.knowledge;

import com.revilodev.avarice.registry.AvariceBlocks;
import com.revilodev.avarice.registry.AvariceMenus;
import java.util.List;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.DataSlot;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemLore;

public final class ArchiveMenu extends AbstractContainerMenu {
    public static final int ROWS = 6;
    public static final int PREVIOUS = ROWS;
    public static final int NEXT = ROWS + 1;
    private final ContainerLevelAccess access;
    private final SimpleContainer display = new SimpleContainer(ROWS);
    private final DataSlot low = addDataSlot(DataSlot.standalone());
    private final DataSlot high = addDataSlot(DataSlot.standalone());
    private List<Knowledge.Entry> visible = List.of();
    private int offset;

    public ArchiveMenu(int id, Inventory inventory) { this(id, inventory, ContainerLevelAccess.NULL); }

    public ArchiveMenu(int id, Inventory inventory, ContainerLevelAccess access) {
        super(AvariceMenus.ARCHIVE.get(), id);
        this.access = access;
        for (int row = 0; row < ROWS; row++) addSlot(new Slot(display, row, 12, 38 + row * 22) {
            @Override public boolean mayPlace(ItemStack stack) { return false; }
            @Override public boolean mayPickup(Player player) { return false; }
        });
        if (inventory.player instanceof ServerPlayer player) refresh(player);
    }

    public int points() { return (low.get() & 0xffff) | (high.get() << 16); }

    @Override
    public boolean clickMenuButton(Player player, int id) {
        if (!(player instanceof ServerPlayer serverPlayer) || !stillValid(player)) return false;
        if (id == PREVIOUS) offset = Math.max(0, offset - ROWS);
        else if (id == NEXT) offset += ROWS;
        else if (id >= 0 && id < visible.size()) {
            var entry = visible.get(id);
            if (entry.equals(Knowledge.get(serverPlayer.level().getServer()).find(entry.id()))) {
                KnowledgeData.get(serverPlayer).research(serverPlayer, entry);
            }
        } else return false;
        refresh(serverPlayer);
        return true;
    }

    private void refresh(ServerPlayer player) {
        var entries = Knowledge.get(player.level().getServer()).entries();
        var progress = KnowledgeData.get(player).progress(player);
        offset = Math.min(offset, Math.max(0, (entries.size() - 1) / ROWS * ROWS));
        visible = entries.subList(offset, Math.min(entries.size(), offset + ROWS));
        low.set((short) progress.points());
        high.set((short) (progress.points() >>> 16));
        for (int row = 0; row < ROWS; row++) {
            if (row >= visible.size()) {
                display.setItem(row, ItemStack.EMPTY);
                continue;
            }
            var entry = visible.get(row);
            boolean unlocked = progress.unlocked().contains(entry.id());
            String status = unlocked ? "Unlocked"
                    : entry.researchable() ? "Research: " + entry.cost() + " points"
                    : "Redeem a knowledge book";
            var stack = new ItemStack(unlocked ? Items.KNOWLEDGE_BOOK : Items.BOOK);
            stack.set(DataComponents.CUSTOM_NAME, Component.literal(entry.title()));
            var lore = new java.util.ArrayList<Component>();
            lore.add(Component.literal(entry.category().label() + " • " + status));
            if (unlocked) lore.add(Component.literal(entry.text()));
            else if (entry.researchable() && !entry.requires().isEmpty()) {
                lore.add(Component.literal("Requires: " + entry.requires().stream()
                        .map(id -> Knowledge.get(player.level().getServer()).find(id).title())
                        .collect(java.util.stream.Collectors.joining(", "))));
            }
            stack.set(DataComponents.LORE, new ItemLore(lore));
            display.setItem(row, stack);
        }
        broadcastChanges();
    }

    @Override public void clicked(int slot, int button, ContainerInput type, Player player) { }
    @Override public ItemStack quickMoveStack(Player player, int index) { return ItemStack.EMPTY; }
    @Override public boolean stillValid(Player player) { return stillValid(access, player, AvariceBlocks.ARCHIVE.get()); }
}

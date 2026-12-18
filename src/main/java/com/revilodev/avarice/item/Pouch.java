package com.revilodev.avarice.item;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.entity.SlotAccess;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ClickAction;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.inventory.tooltip.BundleTooltip;
import net.minecraft.world.inventory.tooltip.TooltipComponent;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.item.ItemStackTemplate;

public final class Pouch extends Item {
    private final int capacity;

    public Pouch(Properties properties) {
        this(properties, 4);
    }

    public Pouch(Properties properties, int capacity) {
        super(properties.component(DataComponents.CONTAINER, ItemContainerContents.EMPTY));
        this.capacity = capacity;
    }

    @Override
    public boolean overrideStackedOnOther(ItemStack pouch, Slot slot, ClickAction action, Player player) {
        if (!com.revilodev.avarice.knowledge.Research.allows(player, pouch)) return false;
        if (action != ClickAction.SECONDARY || pouch.getCount() != 1) return false;
        var contents = contentsCopy(pouch);
        ItemStack target = slot.getItem();
        if (target.isEmpty()) {
            if (contents.isEmpty()) return false;
            ItemStack next = contents.getLast();
            if (!slot.mayPlace(next)) return true;
            int amount = Math.min(next.getCount(), slot.getMaxStackSize(next));
            if (amount <= 0) return true;
            slot.setByPlayer(next.split(amount));
            if (next.isEmpty()) contents.removeLast();
        } else {
            int room = room(contents, target, capacity);
            if (room == 0) return true;
            insert(contents, slot.safeTake(Math.min(room, target.getCount()), room, player));
        }
        pouch.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(contents));
        return true;
    }

    @Override
    public boolean overrideOtherStackedOnMe(ItemStack pouch, ItemStack carried, Slot slot, ClickAction action,
                                            Player player, SlotAccess cursor) {
        if (!com.revilodev.avarice.knowledge.Research.allows(player, pouch)) return false;
        if (action != ClickAction.SECONDARY || pouch.getCount() != 1 || !slot.allowModification(player)) return false;
        var contents = contentsCopy(pouch);
        if (carried.isEmpty()) {
            if (contents.isEmpty() || !cursor.set(contents.getLast())) return false;
            contents.removeLast();
        } else {
            int room = room(contents, carried, capacity);
            if (room == 0) return true;
            insert(contents, carried.split(room));
        }
        pouch.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(contents));
        slot.setChanged();
        return true;
    }

    public static ArrayList<ItemStack> contentsCopy(ItemStack pouch) {
        return new ArrayList<>(pouch.getOrDefault(DataComponents.CONTAINER, ItemContainerContents.EMPTY)
                .nonEmptyItemCopyStream().toList());
    }

    public static void setContents(ItemStack pouch, List<ItemStack> contents) {
        pouch.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(contents));
    }

    private int room(List<ItemStack> contents, ItemStack target, int capacity) {
        if (!target.getItem().canFitInsideContainerItems() || target.has(DataComponents.CONTAINER)
                || target.has(DataComponents.BUNDLE_CONTENTS)
                || (!contents.isEmpty() && !ItemStack.isSameItemSameComponents(contents.getFirst(), target))) return 0;
        return Math.max(0, capacity * target.getMaxStackSize() - count(contents));
    }

    private static int count(List<ItemStack> contents) {
        return contents.stream().mapToInt(ItemStack::getCount).sum();
    }

    private static void insert(List<ItemStack> contents, ItemStack incoming) {
        if (incoming.isEmpty()) return;
        int limit = incoming.getMaxStackSize();
        for (ItemStack stored : contents) {
            int amount = Math.min(incoming.getCount(), limit - stored.getCount());
            if (amount <= 0) continue;
            stored.grow(amount);
            incoming.shrink(amount);
        }
        while (!incoming.isEmpty()) contents.add(incoming.split(limit));
    }

    @Override
    public Optional<TooltipComponent> getTooltipImage(ItemStack stack) {
        var bundle = contentsCopy(stack).stream().map(ItemStackTemplate::fromNonEmptyStack).toList();
        return Optional.of(new PouchTooltip(new net.minecraft.world.item.component.BundleContents(bundle)));
    }

    @Override
    public boolean canFitInsideContainerItems() {
        return false;
    }
}

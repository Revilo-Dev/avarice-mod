package com.revilodev.avarice.item;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.SlotAccess;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ClickAction;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.item.component.TooltipDisplay;

public final class Pouch extends Item {
    public Pouch(Properties properties) {
        super(properties.component(DataComponents.CONTAINER, ItemContainerContents.EMPTY));
    }

    @Override
    public boolean overrideStackedOnOther(ItemStack pouch, Slot slot, ClickAction action, Player player) {
        if (action != ClickAction.SECONDARY || pouch.getCount() != 1) return false;
        var contents = contents(pouch);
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
            int room = room(contents, target);
            if (room == 0) return true;
            insert(contents, slot.safeTake(Math.min(room, target.getCount()), room, player));
        }
        pouch.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(contents));
        return true;
    }

    @Override
    public boolean overrideOtherStackedOnMe(ItemStack pouch, ItemStack carried, Slot slot, ClickAction action,
                                            Player player, SlotAccess cursor) {
        if (action != ClickAction.SECONDARY || pouch.getCount() != 1 || !slot.allowModification(player)) return false;
        var contents = contents(pouch);
        if (carried.isEmpty()) {
            if (contents.isEmpty() || !cursor.set(contents.getLast())) return false;
            contents.removeLast();
        } else {
            int room = room(contents, carried);
            if (room == 0) return true;
            insert(contents, carried.split(room));
        }
        pouch.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(contents));
        slot.setChanged();
        return true;
    }

    private static ArrayList<ItemStack> contents(ItemStack pouch) {
        return new ArrayList<>(pouch.getOrDefault(DataComponents.CONTAINER, ItemContainerContents.EMPTY)
                .nonEmptyItemCopyStream().toList());
    }

    private static int room(List<ItemStack> contents, ItemStack target) {
        if (!target.getItem().canFitInsideContainerItems() || target.has(DataComponents.CONTAINER)
                || target.has(DataComponents.BUNDLE_CONTENTS)
                || (!contents.isEmpty() && !ItemStack.isSameItemSameComponents(contents.getFirst(), target))) return 0;
        return Math.max(0, 4 * target.getMaxStackSize() - count(contents));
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
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display,
                                Consumer<Component> tooltip, TooltipFlag flag) {
        var contents = contents(stack);
        if (!contents.isEmpty()) {
            ItemStack first = contents.getFirst();
            tooltip.accept(Component.literal(count(contents) + " / " + 4 * first.getMaxStackSize() + " ").append(first.getHoverName()));
        }
        tooltip.accept(Component.literal("Right-click in an inventory to pack or unpack."));
    }

    @Override
    public boolean canFitInsideContainerItems() {
        return false;
    }
}

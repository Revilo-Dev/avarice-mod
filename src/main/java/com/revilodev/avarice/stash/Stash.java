package com.revilodev.avarice.stash;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.revilodev.avarice.Avarice;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

public final class Stash extends SavedData {
    private static final Codec<Map<UUID, List<Entry>>> CODEC = Codec.unboundedMap(UUIDUtil.STRING_CODEC, Entry.CODEC.listOf());
    private static final SavedDataType<Stash> TYPE = new SavedDataType<>(
            Identifier.fromNamespaceAndPath(Avarice.MODID, "stash"), () -> new Stash(Map.of()),
            CODEC.xmap(Stash::new, stash -> stash.players));

    private final Map<UUID, List<Entry>> players = new HashMap<>();

    private Stash(Map<UUID, List<Entry>> entries) {
        entries.forEach((id, contents) -> players.put(id, new ArrayList<>(contents)));
    }

    public static Stash get(ServerPlayer player) {
        return player.level().getServer().getDataStorage().computeIfAbsent(TYPE);
    }

    public List<Entry> entries(ServerPlayer player) {
        return List.copyOf(players.getOrDefault(player.getUUID(), List.of()));
    }
    public boolean takeExact(ServerPlayer player, ItemStack item, long amount) {
        var contents = players.get(player.getUUID());
        if (amount < 1 || contents == null || contents.stream().filter(e -> ItemStack.isSameItemSameComponents(e.item(), item)).mapToLong(Entry::count).sum() < amount) return false;
        for (int i = contents.size() - 1; i >= 0 && amount > 0; i--) {
            var entry = contents.get(i);
            if (!ItemStack.isSameItemSameComponents(entry.item(), item)) continue;
            long used = Math.min(amount, entry.count());
            amount -= used;
            if (used == entry.count()) contents.remove(i); else contents.set(i, new Entry(entry.item(), entry.count() - used));
        }
        setDirty();
        return true;
    }

    public static boolean isLoot(ItemStack stack) {
        return !stack.isEmpty() && stack.is(net.minecraft.tags.TagKey.create(Registries.ITEM,
                Identifier.fromNamespaceAndPath(Avarice.MODID, "loot")));
    }

    public static boolean isStashable(ItemStack stack) {
        return !stack.isEmpty();
    }

    public int collect(ServerPlayer player) {
        int collected = 0;
        var inventory = player.getInventory();
        for (int slot = 0; slot < 36; slot++) {
            if (com.revilodev.avarice.inventory.SlotRules.equipment(slot)) continue;
            ItemStack stack = inventory.getItem(slot);
            if (!isStashable(stack)) continue;
            int amount = deposit(player, stack.copy());
            if (amount <= 0) continue;
            collected += amount;
            stack.shrink(amount);
            if (stack.isEmpty()) inventory.setItem(slot, ItemStack.EMPTY);
        }
        if (collected > 0) inventory.setChanged();
        return collected;
    }

    public int overflow(ServerPlayer player) {
        if (com.revilodev.avarice.inventory.SlotRules.inDungeon(player)) return 0;
        int stashed = 0;
        var inventory = player.getInventory();
        var carried = player.containerMenu.getCarried();
        if (!carried.isEmpty()) {
            player.containerMenu.setCarried(ItemStack.EMPTY);
            stashed += keepOrStash(player, carried);
        }
        for (int slot = 0; slot < 36; slot++) {
            var stack = inventory.getItem(slot);
            int limit = Math.min(stack.getMaxStackSize(), inventory.getMaxStackSize());
            if (!stack.isEmpty() && stack.getCount() > limit) stashed += keepOrStash(player, stack.split(stack.getCount() - limit));
        }
        inventory.setChanged();
        return stashed;
    }

    private int keepOrStash(ServerPlayer player, ItemStack stack) {
        if (com.revilodev.avarice.combat.DualWield.copy(stack)) { stack.setCount(0); return 0; }
        if (!player.isCreative() && com.revilodev.avarice.combat.Quiver.isArrow(stack)) {
            com.revilodev.avarice.combat.Quiver.collect(player, stack);
            return 0;
        }
        var inventory = player.getInventory();
        for (int pass = 0; pass < 2 && !stack.isEmpty(); pass++) for (int index = 0; index < 36 && !stack.isEmpty(); index++) {
            int slot = (index + 9) % 36;
            if (com.revilodev.avarice.inventory.SlotRules.equipment(slot)) continue;
            var current = inventory.getItem(slot);
            if (pass == 0 && current.isEmpty() || pass == 1 && !current.isEmpty()
                    || !current.isEmpty() && !ItemStack.isSameItemSameComponents(current, stack)) continue;
            int limit = Math.min(stack.getMaxStackSize(), inventory.getMaxStackSize());
            int amount = Math.min(stack.getCount(), limit - current.getCount());
            if (amount <= 0) continue;
            if (current.isEmpty()) inventory.setItem(slot, stack.split(amount));
            else { current.grow(amount); stack.shrink(amount); }
        }
        if (stack.isEmpty()) return 0;
        int deposited = deposit(player, stack);
        stack.shrink(deposited);
        return deposited;
    }

    public int deposit(ServerPlayer player, ItemStack stack) {
        if (com.revilodev.avarice.combat.DualWield.copy(stack)) return 0;
        if (com.revilodev.avarice.inventory.SlotRules.inDungeon(player)
                && !com.revilodev.avarice.dungeon.LoadoutPresetRegistry.extractionAllowed(stack, -1)) return 0;
        if (!isStashable(stack)) return 0;
        var entries = players.computeIfAbsent(player.getUUID(), id -> new ArrayList<>());
        if (com.revilodev.avarice.inventory.AvariceInventorySlots.isWeapon(stack)) {
            for (int amount = 0; amount < stack.getCount(); amount++) entries.add(new Entry(stack.copyWithCount(1), 1));
            setDirty();
            return stack.getCount();
        }
        int index = 0;
        while (index < entries.size() && !ItemStack.isSameItemSameComponents(entries.get(index).item(), stack)) index++;
        if (index == entries.size()) {
            entries.add(new Entry(stack.copyWithCount(1), stack.getCount()));
        } else {
            Entry old = entries.get(index);
            if (Long.MAX_VALUE - old.count() < stack.getCount()) entries.add(new Entry(stack.copyWithCount(1), stack.getCount()));
            else entries.set(index, new Entry(old.item(), old.count() + stack.getCount()));
        }
        setDirty();
        return stack.getCount();
    }

    public boolean craftTestRecipe(ServerPlayer player) {
        var contents = players.get(player.getUUID());
        if (contents == null || count(contents, Items.IRON_INGOT) < 1 || count(contents, Items.EMERALD) < 1) return false;
        remove(contents, Items.IRON_INGOT, 1);
        remove(contents, Items.EMERALD, 1);
        if (contents.isEmpty()) players.remove(player.getUUID());
        setDirty();
        return true;
    }

    private static long count(List<Entry> contents, Item item) {
        return contents.stream().filter(entry -> entry.item().is(item)).mapToLong(Entry::count).sum();
    }

    private static void remove(List<Entry> contents, Item item, long amount) {
        for (int index = contents.size() - 1; index >= 0 && amount > 0; index--) {
            Entry entry = contents.get(index);
            if (!entry.item().is(item)) continue;
            long removed = Math.min(amount, entry.count());
            amount -= removed;
            if (removed == entry.count()) contents.remove(index);
            else contents.set(index, new Entry(entry.item(), entry.count() - removed));
        }
    }

    public void withdraw(ServerPlayer player, Entry entry) {
        var contents = players.get(player.getUUID());
        if (contents == null) return;
        int index = contents.indexOf(entry);
        if (index < 0) return;
        int amount = (int) Math.min(entry.count(), entry.item().getMaxStackSize());
        ItemStack stack = entry.item().copyWithCount(amount);
        var inventory = player.getInventory();
        while (!stack.isEmpty()) {
            int slot = inventory.getSlotWithRemainingSpace(stack);
            if (slot < 0) slot = inventory.getFreeSlot();
            if (slot < 0) break;
            ItemStack current = inventory.getItem(slot);
            int limit = Math.min(stack.getMaxStackSize(), inventory.getMaxStackSize());
            int transfer = Math.min(stack.getCount(), limit - current.getCount());
            if (transfer <= 0) break;
            if (current.isEmpty()) inventory.setItem(slot, stack.split(transfer));
            else {
                current.grow(transfer);
                stack.shrink(transfer);
            }
        }
        long remaining = entry.count() - (amount - stack.getCount());
        if (remaining == entry.count()) return;
        if (remaining == 0) contents.remove(index);
        else contents.set(index, new Entry(entry.item(), remaining));
        if (contents.isEmpty()) players.remove(player.getUUID());
        setDirty();
    }

    public ItemStack take(Entry entry, int amount, ServerPlayer player) {
        var contents = players.get(player.getUUID());
        if (contents == null) return ItemStack.EMPTY;
        int index = contents.indexOf(entry);
        if (index < 0) return ItemStack.EMPTY;
        Entry current = contents.get(index);
        int taken = (int) Math.min(Math.min((long) amount, current.count()), current.item().getMaxStackSize());
        ItemStack result = current.item().copyWithCount(taken);
        long remaining = current.count() - taken;
        if (remaining == 0) contents.remove(index);
        else contents.set(index, new Entry(current.item(), remaining));
        if (contents.isEmpty()) players.remove(player.getUUID());
        setDirty();
        return result;
    }

    public record Entry(ItemStack item, long count) {
        private static final Codec<Entry> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                ItemStack.CODEC.fieldOf("item").forGetter(Entry::item),
                Codec.LONG.validate(count -> count > 0 ? com.mojang.serialization.DataResult.success(count) : com.mojang.serialization.DataResult.error(() -> "invalid stash count")).fieldOf("count").forGetter(Entry::count)
        ).apply(instance, Entry::new));
    }
}

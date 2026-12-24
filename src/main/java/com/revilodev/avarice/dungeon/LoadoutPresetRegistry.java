package com.revilodev.avarice.dungeon;

import static com.revilodev.avarice.dungeon.LoadoutModels.EffectSpec;
import static com.revilodev.avarice.dungeon.LoadoutModels.FoodSupplySpec;
import static com.revilodev.avarice.dungeon.LoadoutModels.LoadoutDefinition;
import static com.revilodev.avarice.dungeon.LoadoutModels.LoadoutOption;
import static com.revilodev.avarice.dungeon.LoadoutModels.StatRollRange;

import com.revilodev.avarice.inventory.AvariceInventoryMenu;
import com.revilodev.avarice.registry.AvariceItems;
import com.revilodev.avarice.runic.Gear;
import com.revilodev.avarice.runic.GearData;
import com.revilodev.avarice.stash.Stash;

import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Prediction;
import net.minecraft.util.RandomSource;
import net.minecraft.util.Unit;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public final class LoadoutPresetRegistry {
    private static final String ROOT_KEY = "avarice";
    private static final String BOUND_KEY = "dungeon_bound";

    private LoadoutPresetRegistry() {}

    public static List<LoadoutDefinition> all() {
        return GearData.loaded().orElseGet(GearData::bundled).loadouts().values().stream()
                .map(GearData.Preset::definition)
                .sorted(java.util.Comparator.comparing(LoadoutDefinition::id))
                .toList();
    }

    public static Optional<LoadoutDefinition> byId(String id) {
        return all().stream().filter(preset -> preset.id().equals(id)).findFirst();
    }

    public static LoadoutDefinition random(RandomSource random) {
        var presets = all();
        return presets.get(random.nextInt(presets.size()));
    }

    public static List<LoadoutOption> rollOptions(RandomSource random) {
        ArrayList<LoadoutDefinition> eligible = new ArrayList<>(all());
        ArrayList<LoadoutOption> rolled = new ArrayList<>(3);
        for (int index = 0; index < 3 && !eligible.isEmpty(); index++) {
            rolled.add(buildOption(eligible.remove(random.nextInt(eligible.size())), random));
        }
        return List.copyOf(rolled);
    }

    public static LoadoutOption buildOption(LoadoutDefinition definition, RandomSource random) {
        return new LoadoutOption(
                definition.id(),
                Component.literal(definition.displayName()),
                Component.literal(description(definition)),
                armor(definition, "helmet"),
                armor(definition, "chestplate"),
                armor(definition, "leggings"),
                armor(definition, "boots"),
                weapon(definition.primaryWeaponKind()),
                weapon(definition.secondaryWeaponKind()),
                new ItemStack(definition.utilityItem(), GearData.loaded().orElseGet(GearData::bundled).loadouts().get(definition.id()).utilityCount()),
                definition.supplies().stream()
                        .map(supply -> new ItemStack(supply.item(), rollCount(supply, random)))
                        .filter(stack -> !stack.isEmpty())
                        .toList(),
                definition.ammunition(),
                details(definition.armorStats(), definition.armorEffects()),
                weaponDetails(
                        definition.primaryStats(),
                        definition.primaryEffects(),
                        weapon(definition.primaryWeaponKind())),
                weaponDetails(
                        definition.secondaryStats(),
                        definition.secondaryEffects(),
                        weapon(definition.secondaryWeaponKind())));
    }

    public static LoadoutOption preview(ServerPlayer player, LoadoutOption option, int floor) {
        var preset = GearData.current().loadouts().get(option.loadoutId());
        var level = player.level();
        var random = net.minecraft.util.RandomSource.create(0);
        return new LoadoutOption(option.loadoutId(), option.title(), option.description(),
                Gear.loadout(level, option.head(), preset, EquipmentSlot.HEAD, false, random),
                Gear.loadout(level, option.chest(), preset, EquipmentSlot.CHEST, false, random),
                Gear.loadout(level, option.legs(), preset, EquipmentSlot.LEGS, false, random),
                Gear.loadout(level, option.feet(), preset, EquipmentSlot.FEET, false, random),
                Gear.loadout(level, weapon(preset.definition().primaryWeaponKind(), floor), preset, EquipmentSlot.MAINHAND, false, random),
                Gear.loadout(level, weapon(preset.definition().secondaryWeaponKind(), floor), preset, EquipmentSlot.MAINHAND, true, random),
                Gear.utility(level, preset), option.supplies(), option.ammunition(), List.of(), List.of(), List.of());
    }

    public static void grant(ServerPlayer player, LoadoutOption loadout) {
        com.revilodev.avarice.combat.DualWield.restore(player);
        var preset = GearData.current().loadouts().get(loadout.loadoutId());
        if (preset == null)
            throw new IllegalArgumentException("unknown loadout " + loadout.loadoutId());
        var level = player.level();
        var random = level.getRandom();
        var floor =
                DungeonRunManager.get(level.getServer())
                        .findActiveRun(player.getUUID())
                        .map(run -> Math.max(1, run.currentFloor()))
                        .orElse(1);
        LoadoutOption prepared =
                new LoadoutOption(
                        loadout.loadoutId(),
                        loadout.title(),
                        loadout.description(),
                        Gear.loadout(
                                level,
                                new ItemStack(preset.armor().get("helmet")),
                                preset,
                                EquipmentSlot.HEAD,
                                false,
                                random),
                        Gear.loadout(
                                level,
                                new ItemStack(preset.armor().get("chestplate")),
                                preset,
                                EquipmentSlot.CHEST,
                                false,
                                random),
                        Gear.loadout(
                                level,
                                new ItemStack(preset.armor().get("leggings")),
                                preset,
                                EquipmentSlot.LEGS,
                                false,
                                random),
                        Gear.loadout(
                                level,
                                new ItemStack(preset.armor().get("boots")),
                                preset,
                                EquipmentSlot.FEET,
                                false,
                                random),
                        Gear.loadout(
                                level,
                                weapon(preset.definition().primaryWeaponKind(), floor),
                                preset,
                                EquipmentSlot.MAINHAND,
                                false,
                                random),
                        Gear.loadout(
                                level,
                                weapon(preset.definition().secondaryWeaponKind(), floor),
                                preset,
                                EquipmentSlot.MAINHAND,
                                true,
                                random),
                        Gear.utility(level, preset),
                        preset.definition().supplies().stream()
                                .map(
                                        supply ->
                                                new ItemStack(
                                                        supply.item(), rollCount(supply, random)))
                                .toList(),
                        preset.definition().ammunition(),
                        loadout.armorDetails(),
                        loadout.primaryDetails(),
                        loadout.secondaryDetails());
        loadout = prepared;
        stashNonLoadoutItems(player);
        if (player.getOffhandItem().getItem() instanceof com.revilodev.avarice.item.Pouch) {
            var carriedPouch = player.getOffhandItem().copy();
            if (player.getInventory().add(carriedPouch)) player.setItemSlot(EquipmentSlot.OFFHAND, ItemStack.EMPTY);
        }
        clearDungeonEquipment(player);
        boolean secondaryShield = loadout.secondary().is(Items.SHIELD);
        boolean utilityShield = loadout.utility().is(Items.SHIELD);
        boolean utilityBomb = com.revilodev.avarice.workshop.Crafting.bomb(loadout.utility());
        ItemStack bomb = utilityBomb ? com.revilodev.avarice.workshop.Crafting.item(loadout.loadoutId().equals("assassin") ? "arsenal:poison_bomb" : "arsenal:bomb").copyWithCount(loadout.utility().getCount()) : ItemStack.EMPTY;
        ItemStack shield =
                secondaryShield
                        ? loadout.secondary()
                        : utilityShield ? loadout.utility() : ItemStack.EMPTY;
        player.setItemSlot(EquipmentSlot.HEAD, bound(loadout.head()));
        player.setItemSlot(EquipmentSlot.CHEST, bound(loadout.chest()));
        player.setItemSlot(EquipmentSlot.LEGS, bound(loadout.legs()));
        player.setItemSlot(EquipmentSlot.FEET, bound(loadout.feet()));
        player.getInventory()
                .setItem(AvariceInventoryMenu.PRIMARY_SLOT, weaponBound(loadout.primary()));
        player.getInventory()
                .setItem(
                        AvariceInventoryMenu.SECONDARY_SLOT,
                        secondaryShield ? ItemStack.EMPTY : weaponBound(loadout.secondary()));
        player.getInventory()
                .setItem(
                        AvariceInventoryMenu.UTILITY_SLOT,
                        utilityShield || utilityBomb ? ItemStack.EMPTY : bound(loadout.utility()));
        if (!(player.getOffhandItem().getItem() instanceof com.revilodev.avarice.item.Pouch))
            player.setItemSlot(EquipmentSlot.OFFHAND, bound(utilityBomb ? bomb : shield));
        player.getInventory().setSelectedSlot(AvariceInventoryMenu.PRIMARY_SLOT);
        placeSupplies(player, loadout.supplies());
        var tool = player.getInventory().getItem(AvariceInventoryMenu.PAXEL_SLOT);
        if (!(tool.getItem() instanceof com.revilodev.avarice.item.PaxelItem)) {
            player.getInventory().setItem(AvariceInventoryMenu.PAXEL_SLOT, bound(new ItemStack(AvariceItems.MANA_STEEL_PAXEL.get())));
            if (!tool.isEmpty()) addBound(player, tool);
        }
        for (var ammo : preset.definition().ammunition()) {
            if (ammo.ammoId().equals("managed_ammunition") || ammo.ammoId().equals("firework_rockets")) {
                com.revilodev.avarice.combat.Quiver.collect(player, new ItemStack(Items.ARROW, ammo.count(player.experienceLevel)));
            }
        }
        player.setHealth(player.getMaxHealth());
        if (List.of("assassin", "ranger", "nomad").contains(loadout.loadoutId())) {
            var store = com.revilodev.avarice.persistence.PlayerDataStore.get(player.level().getServer());
            if (store.magnetSlot(player.getUUID()).isEmpty()) {
                store.setMagnetSlot(player.getUUID(), bound(new ItemStack(AvariceItems.MANA_STEEL_MAGNET.get())));
                store.setMagnetEnabled(player.getUUID(), true);
            }
        }
        player.getInventory().setChanged();
        player.inventoryMenu.broadcastChanges();
        Bailout.loadout(player);
    }

    public static void advanceTier(ServerPlayer player, String loadoutId, int floor) {
        var preset = GearData.current().loadouts().get(loadoutId);
        if (preset == null) return;
        int primary = com.revilodev.avarice.inventory.AvariceInventoryMenu.PRIMARY_SLOT;
        int secondary = com.revilodev.avarice.inventory.AvariceInventoryMenu.SECONDARY_SLOT;
        ItemStack first =
                Gear.upgrade(
                        player.getInventory().getItem(primary),
                        preset.definition().primaryWeaponKind(),
                        floor);
        ItemStack second =
                Gear.upgrade(
                        player.getInventory().getItem(secondary),
                        preset.definition().secondaryWeaponKind(),
                        floor);
        player.getInventory().setItem(primary, first);
        player.getInventory().setItem(secondary, second);
        player.getInventory().setChanged();
        player.inventoryMenu.broadcastChanges();
    }

    public static void replenishUtility(ServerPlayer player, String loadoutId) {
        byId(loadoutId)
                .ifPresent(
                        definition -> {
                            ItemStack utility = Gear.utility(player.level(), GearData.current().loadouts().get(loadoutId));
                            if (utility.isEmpty()) return;
                            if (com.revilodev.avarice.workshop.Crafting.bomb(utility)) {
                                String id = player.getInventory().getItem(3).getOrDefault(net.minecraft.core.component.DataComponents.CUSTOM_DATA, net.minecraft.world.item.component.CustomData.EMPTY)
                                        .copyTag().getStringOr("avarice_bomb", loadoutId.equals("assassin") ? "arsenal:poison_bomb" : "arsenal:bomb");
                                var bomb = com.revilodev.avarice.workshop.Crafting.item(id);
                                if (!com.revilodev.avarice.workshop.Crafting.bomb(bomb)) bomb = com.revilodev.avarice.workshop.Crafting.item("arsenal:bomb");
                                player.setItemSlot(EquipmentSlot.OFFHAND, bound(bomb.copyWithCount(utility.getCount())));
                            } else if (utility.is(Items.SHIELD)) {
                                player.setItemSlot(EquipmentSlot.OFFHAND, bound(utility));
                            } else {
                                player.getInventory()
                                        .setItem(AvariceInventoryMenu.UTILITY_SLOT, bound(utility));
                            }
                            player.getInventory().setChanged();
                            player.inventoryMenu.broadcastChanges();
                        });
    }

    private static void stashNonLoadoutItems(ServerPlayer player) {
        var inventory = player.getInventory();
        for (int index = 0; index < 36; index++) {
            if (index == AvariceInventoryMenu.PRIMARY_SLOT
                    || index == AvariceInventoryMenu.SECONDARY_SLOT
                    || index == AvariceInventoryMenu.UTILITY_SLOT) continue;
            ItemStack stack = inventory.getItem(index);
            if (stack.isEmpty() || stack.getItem() instanceof com.revilodev.avarice.item.Pouch) continue;
            int moved = Stash.get(player).deposit(player, stack.copy());
            if (moved > 0) inventory.setItem(index, ItemStack.EMPTY);
        }
        inventory.setChanged();
    }

    private static Item optionalItem(String id, Item fallback) {
        return BuiltInRegistries.ITEM.getOptional(Identifier.parse(id)).orElse(fallback);
    }

    private static int rollCount(FoodSupplySpec supply, RandomSource random) {
        return supply.minCount()
                + random.nextInt(Math.max(1, supply.maxCount() - supply.minCount() + 1));
    }

    private static String description(LoadoutDefinition definition) {
        return "Spec: "
                + definition.specType().name().replace('_', ' ')
                + " | Armor: "
                + definition.armorSet().displayName();
    }

    private static List<String> details(List<StatRollRange> stats, List<EffectSpec> effects) {
        ArrayList<String> details = new ArrayList<>();
        stats.forEach(
                stat ->
                        details.add(
                                formatId(stat.statId())
                                        + ": "
                                        + (stat.statId().equals("attack_damage")
                                                ? Float.toString(stat.min()).replaceAll("\\.0$", "")
                                                : formatValue(stat.min()))
                                        + (stat.statId().equals("bonus_chance")
                                                ? " (unsupported)"
                                                : stat.statId().startsWith("aura:")
                                                        ? " (chest)"
                                                        : stat.statId().equals("movement_speed")
                                                                ? " (boots)"
                                                                : stat.statId()
                                                                                .equals(
                                                                                        "jump_height")
                                                                        ? " (leggings)"
                                                                        : "")));
        effects.forEach(
                effect ->
                        details.add(
                                formatId(effect.effectId())
                                        + " "
                                        + effect.minLevel()
                                        + (effect.effectId().startsWith("minecraft:")
                                                ? ""
                                                : " (optional integration)")));
        return List.copyOf(details);
    }

    private static List<String> weaponDetails(
            List<StatRollRange> stats, List<EffectSpec> effects, ItemStack stack) {
        return details(
                stats.stream()
                        .filter(
                                stat -> {
                                    var type =
                                            net.revilodev.runic.stat.RuneStatType.byId(
                                                    stat.statId());
                                    return type == null || Gear.allowed(stack, type);
                                })
                        .toList(),
                effects);
    }

    private static String formatId(String id) {
        StringBuilder result = new StringBuilder();
        for (String word : id.split("_")) {
            if (!result.isEmpty()) result.append(' ');
            result.append(Character.toUpperCase(word.charAt(0))).append(word.substring(1));
        }
        return result.toString();
    }

    private static String formatValue(float value) {
        if (Math.abs(value) < 1.0F)
            return String.format(java.util.Locale.ROOT, "%.2f%%", value * 100.0F);
        return String.format(java.util.Locale.ROOT, "%.2f", value).replaceAll("\\.00$", "");
    }

    private static String title(String id) {
        return Character.toUpperCase(id.charAt(0)) + id.substring(1);
    }

    public static ItemStack weapon(String kind, int floor) {
        if (kind.equals("shield")) return new ItemStack(Items.SHIELD);
        return weapon(kind, materialAtFloor(floor));
    }

    public static ItemStack weapon(String kind, String material) {
        if (kind.equals("shield")) return new ItemStack(Items.SHIELD);
        for (String tier : List.of(material, "mana_steel", "iron", "stone", "astrite")) {
            for (String namespace : List.of("arsenal", "avarice")) {
                String id = namespace + ":" + tier + "_" + kind;
                Item item = optionalItem(id, Items.AIR);
                if (item != Items.AIR) return new ItemStack(item);
                var tag = net.minecraft.tags.TagKey.create(net.minecraft.core.registries.Registries.ITEM, Identifier.parse(id));
                for (var entry : BuiltInRegistries.ITEM.getTagOrEmpty(tag)) return new ItemStack(entry.value());
            }
        }
        Item ranged = optionalItem("arsenal:" + kind, Items.AIR);
        return ranged == Items.AIR ? fallbackWeapon(kind) : new ItemStack(ranged);
    }

    public static boolean weaponExists(String kind, String material) {
        for (String namespace : List.of("arsenal", "avarice")) {
            String id = namespace + ":" + material + "_" + kind;
            if (optionalItem(id, Items.AIR) != Items.AIR) return true;
            var tag = net.minecraft.tags.TagKey.create(net.minecraft.core.registries.Registries.ITEM, Identifier.parse(id));
            if (BuiltInRegistries.ITEM.getTagOrEmpty(tag).iterator().hasNext()) return true;
        }
        return kind.contains("bow") && optionalItem("arsenal:" + kind, Items.AIR) != Items.AIR;
    }

    public static String materialAtFloor(int floor) {
        if (floor < 10) return "mana_steel";
        return List.of(
                        "astrite",
                        "lunarium",
                        "ignite",
                        "iridium",
                        "mythril",
                        "arcanium",
                        "prismatic_steel")
                .get(Math.min(6, floor / 10 - 1));
    }

    private static ItemStack weapon(String kind) {
        return weapon(kind, "mana_steel");
    }

    private static ItemStack fallbackWeapon(String kind) {
        return new ItemStack(
                switch (kind) {
                    case "short_bow", "long_bow" -> Items.BOW;
                    case "heavy_crossbow", "dual_crossbow", "scatter_crossbow" -> Items.CROSSBOW;
                    case "battleaxe" -> AvariceItems.MANA_STEEL_BATTLEAXE.get();
                    case "hammer" -> AvariceItems.MANA_STEEL_BATTLEAXE.get();
                    case "machete" -> AvariceItems.MANA_STEEL_SWORD.get();
                    default -> AvariceItems.MANA_STEEL_SWORD.get();
                });
    }

    public static void clearDungeonEquipment(ServerPlayer player) {
        com.revilodev.avarice.combat.DualWield.restore(player);
        for (int index = 0; index < player.getInventory().getNonEquipmentItems().size(); index++)
            if (isBound(player.getInventory().getNonEquipmentItems().get(index)) && !(player.getInventory().getNonEquipmentItems().get(index).getItem() instanceof com.revilodev.avarice.item.Pouch))
                player.getInventory().setItem(index, ItemStack.EMPTY);
        for (EquipmentSlot slot :
                List.of(
                        EquipmentSlot.HEAD,
                        EquipmentSlot.CHEST,
                        EquipmentSlot.LEGS,
                        EquipmentSlot.FEET,
                        EquipmentSlot.MAINHAND,
                        EquipmentSlot.OFFHAND))
            if (isBound(player.getItemBySlot(slot)) && !(player.getItemBySlot(slot).getItem() instanceof com.revilodev.avarice.item.Pouch)) player.setItemSlot(slot, ItemStack.EMPTY);
    }

    private static ItemStack bound(ItemStack stack) {
        ItemStack copy = stack.copy();
        if (copy.isEmpty()) return copy;
        if (copy.getItem() instanceof com.revilodev.avarice.item.HeartStone) {
            com.revilodev.avarice.item.HeartStone.normalize(copy);
            return copy;
        }
        CustomData.update(
                DataComponents.CUSTOM_DATA,
                copy,
                tag -> {
                    CompoundTag root = tag.getCompoundOrEmpty(ROOT_KEY);
                    root.putBoolean(BOUND_KEY, true);
                    tag.put(ROOT_KEY, root);
                });
        return copy;
    }

    private static void addBound(ServerPlayer player, ItemStack stack) {
        ItemStack copy = bound(stack);
        if (!player.getInventory().add(copy)) player.drop(copy, false, Prediction.SERVER_ONLY);
    }

    private static void placeSupplies(ServerPlayer player, List<ItemStack> supplies) {
        var inventory = player.getInventory();
        for (ItemStack supply : supplies) {
            ItemStack stack = bound(supply);
            if (com.revilodev.avarice.inventory.AvariceInventorySlots.isUtility(stack)) {
                var current = inventory.getItem(AvariceInventoryMenu.UTILITY_SLOT);
                if (current.isEmpty()) { inventory.setItem(AvariceInventoryMenu.UTILITY_SLOT, stack); continue; }
                if (ItemStack.isSameItemSameComponents(current, stack)) {
                    int moved = Math.min(stack.getCount(), current.getMaxStackSize() - current.getCount());
                    current.grow(moved); stack.shrink(moved);
                }
                for (int index = 9; index < 36 && !stack.isEmpty(); index++) {
                    if (inventory.getItem(index).isEmpty()) { inventory.setItem(index, stack); stack = ItemStack.EMPTY; }
                }
                if (!stack.isEmpty()) player.drop(stack, false, Prediction.SERVER_ONLY);
            } else if (inventory.getItem(0).isEmpty()) inventory.setItem(0, stack);
            else addBound(player, stack);
        }
    }

    private static ItemStack weaponBound(ItemStack stack) {
        ItemStack copy = bound(stack);
        if (!copy.isEmpty()) copy.set(DataComponents.UNBREAKABLE, Unit.INSTANCE);
        return copy;
    }

    private static boolean isBound(ItemStack stack) {
        return stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY)
                .copyTag()
                .getCompoundOrEmpty(ROOT_KEY)
                .getBooleanOr(BOUND_KEY, false);
    }

    public static boolean extractionAllowed(ItemStack stack, int slot) {
        if (stack.getItem() instanceof com.revilodev.avarice.item.MagnetItem) return false;
        if (com.revilodev.avarice.inventory.AvariceInventorySlots.isWeapon(stack)
                && !com.revilodev.avarice.inventory.AvariceInventorySlots.isWeaponSlot(slot)) return false;
        var container = stack.get(DataComponents.CONTAINER);
        if (container != null && container.nonEmptyItemCopyStream().anyMatch(item -> !extractionAllowed(item, -1))) return false;
        var bundle = stack.get(DataComponents.BUNDLE_CONTENTS);
        if (bundle != null && bundle.itemCopies().anyMatch(item -> !extractionAllowed(item, -1))) return false;
        return true;
    }

    public static ItemStack extracted(ItemStack stack, int slot) {
        if (stack.getItem() instanceof com.revilodev.avarice.item.MagnetItem) return ItemStack.EMPTY;
        if (com.revilodev.avarice.inventory.AvariceInventorySlots.isWeapon(stack)
                && !com.revilodev.avarice.inventory.AvariceInventorySlots.isWeaponSlot(slot)) return ItemStack.EMPTY;
        var copy = stack.copy();
        var container = copy.get(DataComponents.CONTAINER);
        if (container != null) copy.set(DataComponents.CONTAINER,
                container.copyWithContents(container.itemCopies().map(item -> extracted(item, -1))));
        var bundle = copy.get(DataComponents.BUNDLE_CONTENTS);
        if (bundle != null) {
            copy.set(DataComponents.BUNDLE_CONTENTS, bundle.copyWithContents(
                    bundle.itemCopies().map(item -> extracted(item, -1)).filter(item -> !item.isEmpty())));
        }
        return copy;
    }

    public static void discardUnsecuredWeapons(ServerPlayer player) {
        com.revilodev.avarice.combat.DualWield.restore(player);
        var inventory = player.getInventory();
        for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
            inventory.setItem(slot, extracted(inventory.getItem(slot), slot));
        }
        player.containerMenu.setCarried(extracted(player.containerMenu.getCarried(), -1));
        inventory.setChanged();
        player.containerMenu.broadcastChanges();
    }

    private static ItemStack armor(LoadoutDefinition definition, String slot) {
        return new ItemStack(
                GearData.loaded()
                        .orElseGet(GearData::bundled)
                        .loadouts()
                        .get(definition.id())
                        .armor()
                        .get(slot));
    }
}


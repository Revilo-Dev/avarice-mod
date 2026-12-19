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
                new ItemStack(definition.utilityItem()),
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

    public static void grant(ServerPlayer player, LoadoutOption loadout) {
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
                        new ItemStack(preset.definition().utilityItem()),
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
        clearDungeonEquipment(player);
        boolean secondaryShield = loadout.secondary().is(Items.SHIELD);
        boolean utilityShield = loadout.utility().is(Items.SHIELD);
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
                        utilityShield ? ItemStack.EMPTY : bound(loadout.utility()));
        player.setItemSlot(EquipmentSlot.OFFHAND, bound(shield));
        player.getInventory().setSelectedSlot(AvariceInventoryMenu.PRIMARY_SLOT);
        placeSupplies(player, loadout.supplies());
        for (var ammo : preset.definition().ammunition()) {
            if (ammo.ammoId().equals("managed_ammunition") || ammo.ammoId().equals("firework_rockets")) {
                com.revilodev.avarice.combat.Quiver.collect(player, new ItemStack(Items.ARROW, ammo.countPerWave()));
            }
        }
        player.setHealth(player.getMaxHealth());
        player.getInventory().setChanged();
        player.inventoryMenu.broadcastChanges();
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
                            ItemStack utility = new ItemStack(definition.utilityItem());
                            if (utility.is(Items.SHIELD)) {
                                player.setItemSlot(EquipmentSlot.OFFHAND, bound(utility));
                                player.getInventory()
                                        .setItem(
                                                AvariceInventoryMenu.UTILITY_SLOT, ItemStack.EMPTY);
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
            if (stack.isEmpty()) continue;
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
                                        + formatValue(stat.min())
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
        for (String namespace : List.of("arsenal", "avarice")) {
            Item item = optionalItem(namespace + ":" + material + "_" + kind, Items.AIR);
            if (item != Items.AIR) return new ItemStack(item);
        }
        if (!kind.contains("bow")) {
            Item item = optionalItem("avarice:" + material + "_sword", Items.AIR);
            if (item != Items.AIR) return new ItemStack(item);
        }
        return weapon(kind);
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
        if (kind.equals("shield")) return new ItemStack(Items.SHIELD);
        for (String namespace : List.of("avarice", "arsenal")) {
            Item item = optionalItem(namespace + ":mana_steel_" + kind, Items.AIR);
            if (item != Items.AIR) return new ItemStack(item);
        }
        String[] ids =
                switch (kind) {
                    case "dagger" ->
                            new String[] {"avarice:mana_steel_dagger", "arsenal:mana_steel_dagger"};
                    case "longsword" ->
                            new String[] {"avarice:mana_steel_longsword", "arsenal:mana_steel_longsword"};
                    case "glaive" ->
                            new String[] {"avarice:mana_steel_glaive", "arsenal:mana_steel_glaive"};
                    case "hammer" ->
                            new String[] {"avarice:mana_steel_hammer", "arsenal:mana_steel_hammer"};
                    case "machete" ->
                            new String[] {"avarice:mana_steel_machete", "arsenal:mana_steel_machete"};
                    case "short_bow" -> new String[] {"arsenal:short_bow"};
                    case "long_bow" -> new String[] {"arsenal:long_bow"};
                    case "heavy_crossbow" -> new String[] {"arsenal:heavy_crossbow"};
                    case "dual_crossbow" -> new String[] {"arsenal:dual_crossbow"};
                    case "scatter_crossbow" -> new String[] {"arsenal:scatter_crossbow"};
                    case "battleaxe" -> new String[] {"arsenal:mana_steel_battleaxe"};
                    default -> new String[0];
                };
        for (String id : ids) {
            Item item = optionalItem(id, Items.AIR);
            if (item != Items.AIR) return new ItemStack(item);
        }
        return fallbackWeapon(kind);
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

    private static void clearDungeonEquipment(ServerPlayer player) {
        for (int index = 0; index < player.getInventory().getNonEquipmentItems().size(); index++)
            if (isBound(player.getInventory().getNonEquipmentItems().get(index)))
                player.getInventory().setItem(index, ItemStack.EMPTY);
        for (EquipmentSlot slot :
                List.of(
                        EquipmentSlot.HEAD,
                        EquipmentSlot.CHEST,
                        EquipmentSlot.LEGS,
                        EquipmentSlot.FEET,
                        EquipmentSlot.MAINHAND,
                        EquipmentSlot.OFFHAND))
            if (isBound(player.getItemBySlot(slot))) player.setItemSlot(slot, ItemStack.EMPTY);
    }

    private static ItemStack bound(ItemStack stack) {
        ItemStack copy = stack.copy();
        if (copy.isEmpty()) return copy;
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
        if (supplies.isEmpty()) return;
        var inventory = player.getInventory();
        ItemStack first = bound(supplies.getFirst());
        if (inventory.getItem(0).isEmpty()) inventory.setItem(0, first);
        else addBound(player, first);
        for (int index = 1; index < supplies.size(); index++) addBound(player, supplies.get(index));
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


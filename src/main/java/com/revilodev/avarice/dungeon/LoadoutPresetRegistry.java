package com.revilodev.avarice.dungeon;

import com.revilodev.avarice.registry.AvariceItems;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Prediction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.Unit;
import com.revilodev.avarice.stash.Stash;
import com.revilodev.avarice.inventory.AvariceInventoryMenu;

import static com.revilodev.avarice.dungeon.LoadoutModels.AmmoSupplySpec;
import static com.revilodev.avarice.dungeon.LoadoutModels.ArmorSetDefinition;
import static com.revilodev.avarice.dungeon.LoadoutModels.EffectSpec;
import static com.revilodev.avarice.dungeon.LoadoutModels.FoodSupplySpec;
import static com.revilodev.avarice.dungeon.LoadoutModels.LoadoutDefinition;
import static com.revilodev.avarice.dungeon.LoadoutModels.LoadoutOption;
import static com.revilodev.avarice.dungeon.LoadoutModels.LoadoutSpecType;
import static com.revilodev.avarice.dungeon.LoadoutModels.LoadoutTheme;
import static com.revilodev.avarice.dungeon.LoadoutModels.StatRollRange;

public final class LoadoutPresetRegistry {
    private static final String ROOT_KEY = "avarice";
    private static final String BOUND_KEY = "dungeon_bound";
    private static final Item ARCANE_APPLE = optionalItem("avarice:arcane_apple", Items.GOLDEN_APPLE);
    private static final List<LoadoutDefinition> PRESETS = List.of(
            assassin(), knight(), berserker(), vanguard(), samurai(), reaper(),
            ranger(), marksman(), gladiator(), spellblade(), warlord(), nomad()
    );

    private LoadoutPresetRegistry() { }

    public static List<LoadoutDefinition> all() { return PRESETS; }

    public static Optional<LoadoutDefinition> byId(String id) {
        return PRESETS.stream().filter(preset -> preset.id().equals(id)).findFirst();
    }

    public static List<LoadoutOption> rollOptions(RandomSource random) {
        ArrayList<LoadoutDefinition> eligible = new ArrayList<>(PRESETS);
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
                armor(definition.theme(), "helmet"),
                armor(definition.theme(), "chestplate"),
                armor(definition.theme(), "leggings"),
                armor(definition.theme(), "boots"),
                weapon(definition.primaryWeaponKind()),
                weapon(definition.secondaryWeaponKind()),
                new ItemStack(definition.utilityItem()),
                definition.supplies().stream()
                        .map(supply -> new ItemStack(supply.item(), rollCount(supply, random)))
                        .filter(stack -> !stack.isEmpty())
                        .toList(),
                definition.ammunition(),
                details(definition.armorStats(), definition.armorEffects()),
                details(definition.primaryStats(), definition.primaryEffects()),
                details(definition.secondaryStats(), definition.secondaryEffects())
        );
    }

    public static void grant(ServerPlayer player, LoadoutOption loadout) {
        stashNonLoadoutItems(player);
        clearDungeonEquipment(player);
        player.setItemSlot(EquipmentSlot.HEAD, bound(loadout.head()));
        player.setItemSlot(EquipmentSlot.CHEST, bound(loadout.chest()));
        player.setItemSlot(EquipmentSlot.LEGS, bound(loadout.legs()));
        player.setItemSlot(EquipmentSlot.FEET, bound(loadout.feet()));
        player.getInventory().setItem(AvariceInventoryMenu.PRIMARY_SLOT, weaponBound(loadout.primary()));
        player.getInventory().setItem(AvariceInventoryMenu.SECONDARY_SLOT, loadout.secondary().is(Items.SHIELD) ? ItemStack.EMPTY : weaponBound(loadout.secondary()));
        player.getInventory().setItem(AvariceInventoryMenu.UTILITY_SLOT, bound(loadout.utility()));
        player.setItemSlot(EquipmentSlot.OFFHAND, loadout.secondary().is(Items.SHIELD) ? bound(loadout.secondary()) : ItemStack.EMPTY);
        player.getInventory().setSelectedSlot(AvariceInventoryMenu.PRIMARY_SLOT);
        placeSupplies(player, loadout.supplies());
        player.setHealth(player.getMaxHealth());
        player.getInventory().setChanged();
        player.inventoryMenu.broadcastChanges();
    }

    public static void replenishUtility(ServerPlayer player, String loadoutId) {
        byId(loadoutId).ifPresent(definition -> {
            ItemStack utility = new ItemStack(definition.utilityItem());
            player.getInventory().setItem(AvariceInventoryMenu.UTILITY_SLOT, bound(utility));
            player.getInventory().setChanged();
            player.inventoryMenu.broadcastChanges();
        });
    }

    private static void stashNonLoadoutItems(ServerPlayer player) {
        var inventory = player.getInventory();
        for (int index = 0; index < 36; index++) {
            if (index == AvariceInventoryMenu.PRIMARY_SLOT || index == AvariceInventoryMenu.SECONDARY_SLOT
                    || index == AvariceInventoryMenu.UTILITY_SLOT) continue;
            ItemStack stack = inventory.getItem(index);
            if (stack.isEmpty()) continue;
            int moved = Stash.get(player).deposit(player, stack.copy());
            if (moved > 0) inventory.setItem(index, ItemStack.EMPTY);
        }
        inventory.setChanged();
    }

    private static LoadoutDefinition assassin() {
        return definition("assassin", LoadoutTheme.ASSASSIN, LoadoutSpecType.MELEE, "dagger", "dagger", utility("arsenal:poison_bomb", Items.TNT), armor("assassin_set", "Assassin Set", 2, .04F, .04F), stats("movement_speed", .09F, "attack_speed", .05F, "ability_power", .15F, "rampage", 1), stats("attack_speed", .03F, "bleed_chance", .02F, "poison_chance", .02F, "leech_chance", .015F), stats("attack_speed", .03F, "bleed_chance", .02F, "poison_chance", .02F, "leech_chance", .015F), List.of(), effects("backstabbing", 1), effects("backstabbing", 1), food(Items.GOLDEN_APPLE, 2), List.of());
    }

    private static LoadoutDefinition knight() {
        return definition("knight", LoadoutTheme.KNIGHT, LoadoutSpecType.MELEE, "longsword", "dual_crossbow", Items.SHIELD, armor("knight_set", "Knight Set", 11, .22F, .22F), stats("armor_rune_resistance", .28F, "movement_speed", .06F, "health", 12, "ability_power", .15F, "strength", 2), stats("resistance", .05F, "health", 5, "attack_damage", 4, "attack_range", .9F, "toughness", 4), List.of(), List.of(), effects("blocking", 1), effects("infinity", 1, "quick_charge", 3), List.of(), List.of());
    }

    private static LoadoutDefinition berserker() {
        return definition("berserker", LoadoutTheme.BERSERKER, LoadoutSpecType.MELEE, "axe_paxel", "machete", utility("arsenal:golden_bomb", Items.TNT), armor("berserker_set", "Berserker Set", 9, .16F, .06F), stats("armor_rune_resistance", .20F, "movement_speed", .04F, "health", 8, "ability_power", .15F, "rampage", 1, "strength", 1), stats("attack_damage", 3, "attack_speed", .03F, "health", 4, "bleed_chance", .02F, "leech_chance", .015F), stats("attack_damage", 3, "attack_speed", .03F, "health", 4, "bleed_chance", .02F, "leech_chance", .015F), effects("thorns", 1), effects("destruction", 1), effects("destruction", 1), food(Items.GOLDEN_APPLE, 5), List.of());
    }

    private static LoadoutDefinition vanguard() {
        return definition("vanguard", LoadoutTheme.VANGUARD, LoadoutSpecType.MELEE, "hammer", "broadsword", Items.SHIELD, armor("vanguard_set", "Vanguard Set", 15, .44F, .46F), stats("armor_rune_resistance", .44F, "movement_speed", .0125F, "health", 32, "ability_power", .10F, "lightning", 1), stats("resistance", .085F, "toughness", 3.5F, "health", 5, "knockback_resistance", .08F, "stun_chance", .02F), stats("resistance", .085F, "toughness", 3.5F, "health", 5, "knockback_resistance", .08F, "stun_chance", .02F), effects("thorns", 1), effects("ground_slam", 1), effects("ground_slam", 1), food(Items.GOLDEN_APPLE, 5), List.of());
    }

    private static LoadoutDefinition samurai() {
        return definition("samurai", LoadoutTheme.SAMURAI, LoadoutSpecType.MELEE, "glaive", "dagger", Items.AIR, armor("samurai_set", "Samurai Set", 10, .18F, .16F), stats("movement_speed", .065F, "armor_rune_resistance", .20F, "health", 12, "ability_power", .175F, "poison", 1), stats("attack_range", .5F, "attack_speed", .035F, "sweeping_range", .3F, "attack_damage", 1.5F), stats("attack_range", .5F, "attack_speed", .035F, "sweeping_range", .3F, "attack_damage", 1.5F), effects("acrobat", 1, "longfooted", 1), List.of(), List.of(), food(ARCANE_APPLE, 2), List.of());
    }

    private static LoadoutDefinition reaper() {
        return definition("reaper", LoadoutTheme.REAPER, LoadoutSpecType.SPELL_CASTER, "glaive", "dagger", Items.AIR, armor("reaper_set", "Reaper Set", 10, .20F, .18F), stats("movement_speed", .04F, "armor_rune_resistance", .20F, "ability_power", .55F, "wind", 1), stats("wither_chance", .02F, "leech_chance", .015F, "fangs", 2, "undead_damage", 3.25F, "sweeping_range", .3F), stats("wither_chance", .02F, "leech_chance", .015F, "fangs", 2, "undead_damage", 3.25F, "sweeping_range", .3F), List.of(), effects("soul_siphoner", 1), List.of(), food(ARCANE_APPLE, 3), List.of());
    }

    private static LoadoutDefinition ranger() {
        return definition("ranger", LoadoutTheme.RANGER, LoadoutSpecType.RANGED, "short_bow", "machete", Items.SHIELD, armor("ranger_set", "Ranger Set", 7, .08F, .06F), stats("movement_speed", .065F, "armor_rune_resistance", .20F, "health", 6, "ability_power", .15F, "power", 1, "agility", 1), stats("draw_speed", .05F), stats("bonus_chance", .02F, "attack_damage", 2), List.of(), effects("flame", 1, "punch", 2, "infinity", 1, "quick_charge", 3), List.of(), food(ARCANE_APPLE, 1), ammo("managed_ammunition", 30, 2));
    }

    private static LoadoutDefinition marksman() {
        return definition("marksman", LoadoutTheme.MARKSMAN, LoadoutSpecType.RANGED, "heavy_crossbow", "longsword", Items.SHIELD, armor("marksman_set", "Marksman Set", 9, .12F, .12F), stats("movement_speed", .075F, "armor_rune_resistance", .20F, "health", 6, "ability_power", .35F, "power", 1, "resistance", 1), stats("draw_speed", .05F), stats("attack_damage", 2, "bonus_chance", .02F, "attack_range", .5F), List.of(), effects("power", 2, "punch", 1, "flame", 1, "infinity", 1, "quick_charge", 3), List.of(), food(ARCANE_APPLE, 2), ammo("firework_rockets", 30, 2));
    }

    private static LoadoutDefinition gladiator() {
        return definition("gladiator", LoadoutTheme.GLADIATOR, LoadoutSpecType.MELEE, "broadsword", "dagger", Items.SHIELD, armor("gladiator_set", "Gladiator Set", 11, .20F, .20F), stats("armor_rune_resistance", .24F, "movement_speed", .035F, "health", 12, "ability_power", .35F, "resistance", 1, "strength", 1), stats("attack_damage", 2, "sweeping_range", .35F, "resistance", .035F, "health", 3.5F, "stun_chance", .02F), stats("attack_damage", 2, "sweeping_range", .35F, "resistance", .035F, "health", 3.5F, "stun_chance", .02F), effects("thorns", 1), effects("blocking", 1), effects("blocking", 1), food(Items.GOLDEN_APPLE, 1), List.of());
    }

    private static LoadoutDefinition spellblade() {
        return definition("spellblade", LoadoutTheme.SPELLBLADE, LoadoutSpecType.SPELL_CASTER, "longsword", "glaive", Items.AIR, armor("spellblade_set", "Spellblade Set", 10, .18F, .12F), stats("movement_speed", .04F, "ability_power", .775F, "health", 6, "magic", 1, "ice", 1), stats("shock_chance", .02F, "fangs", 2, "bonus_chance", .02F, "attack_damage", 2, "attack_speed", .03F), stats("shock_chance", .02F, "fangs", 2, "bonus_chance", .02F, "attack_damage", 2, "attack_speed", .03F), List.of(), effects("renewal", 1, "catalysis", 1), effects("renewal", 1, "catalysis", 1), food(ARCANE_APPLE, 4), List.of());
    }

    private static LoadoutDefinition warlord() {
        return definition("warlord", LoadoutTheme.WARLORD, LoadoutSpecType.MELEE, "hammer", "scatter_crossbow", utility("arsenal:bomb", Items.TNT), armor("warlord_set", "Warlord Set", 14, .44F, .36F), stats("armor_rune_resistance", .44F, "health", 22, "movement_speed", .06F, "ability_power", .35F, "fire", 1, "strength", 1), stats("resistance", .085F, "toughness", 3.5F, "health", 5, "knockback_resistance", .08F, "stun_chance", .02F, "attack_damage", 2.5F), stats("stun_chance", .02F), effects("thorns", 1), effects("ground_slam", 1, "ensnaring", 1), effects("ground_slam", 1, "ensnaring", 1, "infinity", 1, "quick_charge", 3, "flame", 1), food(Items.GOLDEN_APPLE, 3), List.of());
    }

    private static LoadoutDefinition nomad() {
        return definition("nomad", LoadoutTheme.NOMAD, LoadoutSpecType.RANGED, "machete", "long_bow", Items.SHIELD, armor("nomad_set", "Nomad Set", 7, .06F, .06F), stats("movement_speed", .10F, "armor_rune_resistance", .10F, "health", 6, "ability_power", .35F, "fire", 1, "poison", 1), stats("attack_speed", .035F, "durability", 12), stats("draw_speed", .045F), effects("longfooted", 1), List.of(), List.of(), List.of(), ammo("managed_ammunition", 30, 2));
    }

    private static LoadoutDefinition definition(String id, LoadoutTheme theme, LoadoutSpecType specType, String primary, String secondary, Item utility, ArmorSetDefinition armor, List<StatRollRange> armorStats, List<StatRollRange> primaryStats, List<StatRollRange> secondaryStats, List<EffectSpec> armorEffects, List<EffectSpec> primaryEffects, List<EffectSpec> secondaryEffects, List<FoodSupplySpec> supplies, List<AmmoSupplySpec> ammunition) {
        return new LoadoutDefinition(id, title(id), theme, specType, primary, secondary, utility, armor, armorStats, primaryStats, secondaryStats, armorEffects, primaryEffects, secondaryEffects, supplies, ammunition);
    }

    private static ArmorSetDefinition armor(String id, String name, float baseArmor, float resistance, float knockbackResistance) {
        return new ArmorSetDefinition(id, name, baseArmor, resistance, knockbackResistance);
    }

    private static List<StatRollRange> stats(Object... entries) {
        ArrayList<StatRollRange> values = new ArrayList<>(entries.length / 2);
        for (int index = 0; index < entries.length; index += 2) {
            String id = (String) entries[index];
            float value = ((Number) entries[index + 1]).floatValue();
            values.add(new StatRollRange(id, value, value));
        }
        return List.copyOf(values);
    }

    private static List<EffectSpec> effects(Object... entries) {
        ArrayList<EffectSpec> values = new ArrayList<>(entries.length / 2);
        for (int index = 0; index < entries.length; index += 2) {
            String id = (String) entries[index];
            int level = ((Number) entries[index + 1]).intValue();
            values.add(new EffectSpec(id, level, level));
        }
        return List.copyOf(values);
    }

    private static List<FoodSupplySpec> food(Item item, int count) {
        return List.of(new FoodSupplySpec(item, count, count));
    }

    private static List<AmmoSupplySpec> ammo(String id, int count, int bonus) {
        return List.of(new AmmoSupplySpec(id, count, bonus));
    }

    private static Item utility(String id, Item fallback) {
        return optionalItem(id, fallback);
    }

    private static Item optionalItem(String id, Item fallback) {
        return BuiltInRegistries.ITEM.getOptional(Identifier.parse(id)).orElse(fallback);
    }

    private static int rollCount(FoodSupplySpec supply, RandomSource random) {
        return supply.minCount() + random.nextInt(Math.max(1, supply.maxCount() - supply.minCount() + 1));
    }

    private static String description(LoadoutDefinition definition) {
        return "Spec: " + definition.specType().name().replace('_', ' ') + " | Armor: " + definition.armorSet().displayName();
    }

    private static List<String> details(List<StatRollRange> stats, List<EffectSpec> effects) {
        ArrayList<String> details = new ArrayList<>();
        stats.forEach(stat -> details.add(formatId(stat.statId()) + ": " + formatValue(stat.min())));
        effects.forEach(effect -> details.add(formatId(effect.effectId()) + " " + effect.minLevel()));
        return List.copyOf(details);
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
        if (Math.abs(value) < 1.0F) return String.format(java.util.Locale.ROOT, "%.2f%%", value * 100.0F);
        return String.format(java.util.Locale.ROOT, "%.2f", value).replaceAll("\\.00$", "");
    }

    private static String title(String id) {
        return Character.toUpperCase(id.charAt(0)) + id.substring(1);
    }

    private static ItemStack weapon(String kind) {
        String[] ids = switch (kind) {
            case "dagger" -> new String[]{"avarice:mana_steel_dagger", "arsenal:iron_dagger"};
            case "longsword" -> new String[]{"avarice:mana_steel_longsword", "arsenal:iron_longsword"};
            case "glaive" -> new String[]{"avarice:mana_steel_glaive", "arsenal:iron_glaive"};
            case "hammer" -> new String[]{"avarice:mana_steel_hammer", "arsenal:iron_hammer"};
            case "machete" -> new String[]{"avarice:mana_steel_machete", "arsenal:iron_machete"};
            case "short_bow" -> new String[]{"arsenal:short_bow"};
            case "long_bow" -> new String[]{"arsenal:long_bow"};
            case "heavy_crossbow" -> new String[]{"arsenal:heavy_crossbow"};
            case "dual_crossbow" -> new String[]{"arsenal:dual_crossbow"};
            case "scatter_crossbow" -> new String[]{"arsenal:scatter_crossbow"};
            case "axe_paxel" -> new String[]{"avarice:mana_steel_paxel"};
            default -> new String[0];
        };
        for (String id : ids) {
            Item item = optionalItem(id, Items.AIR);
            if (item != Items.AIR) return new ItemStack(item);
        }
        return fallbackWeapon(kind);
    }

    private static ItemStack fallbackWeapon(String kind) {
        return new ItemStack(switch (kind) {
            case "short_bow", "long_bow" -> Items.BOW;
            case "heavy_crossbow", "dual_crossbow", "scatter_crossbow" -> Items.CROSSBOW;
            case "axe_paxel" -> AvariceItems.MANA_STEEL_PAXEL.get();
            case "hammer" -> Items.IRON_AXE;
            case "machete" -> Items.IRON_SWORD;
            default -> AvariceItems.MANA_STEEL_SWORD.get();
        });
    }

    private static void clearDungeonEquipment(ServerPlayer player) {
        for (int index = 0; index < player.getInventory().getNonEquipmentItems().size(); index++) if (isBound(player.getInventory().getNonEquipmentItems().get(index))) player.getInventory().setItem(index, ItemStack.EMPTY);
        for (EquipmentSlot slot : List.of(EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET, EquipmentSlot.MAINHAND, EquipmentSlot.OFFHAND)) if (isBound(player.getItemBySlot(slot))) player.setItemSlot(slot, ItemStack.EMPTY);
    }

    private static ItemStack bound(ItemStack stack) {
        ItemStack copy = stack.copy();
        if (copy.isEmpty()) return copy;
        CustomData.update(DataComponents.CUSTOM_DATA, copy, tag -> {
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
        return stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag().getCompoundOrEmpty(ROOT_KEY).getBooleanOr(BOUND_KEY, false);
    }

    private static ItemStack armor(LoadoutTheme theme, String slot) {
        String key = theme.name().toLowerCase(java.util.Locale.ROOT);
        if (theme == LoadoutTheme.BERSERKER) key = "beserker";
        if (theme == LoadoutTheme.WARLORD) key = "warlock";
        return new ItemStack(switch (key + "_" + slot) {
            case "assassin_helmet" -> AvariceItems.ASSASSIN_HELMET.get();
            case "assassin_chestplate" -> AvariceItems.ASSASSIN_CHESTPLATE.get();
            case "assassin_leggings" -> AvariceItems.ASSASSIN_LEGGINGS.get();
            case "assassin_boots" -> AvariceItems.ASSASSIN_BOOTS.get();
            case "beserker_helmet" -> AvariceItems.BESERKER_HELMET.get();
            case "beserker_chestplate" -> AvariceItems.BESERKER_CHESTPLATE.get();
            case "beserker_leggings" -> AvariceItems.BESERKER_LEGGINGS.get();
            case "beserker_boots" -> AvariceItems.BESERKER_BOOTS.get();
            case "warlock_helmet" -> AvariceItems.WARLOCK_HELMET.get();
            case "warlock_chestplate" -> AvariceItems.WARLOCK_CHESTPLATE.get();
            case "warlock_leggings" -> AvariceItems.WARLOCK_LEGGINGS.get();
            case "warlock_boots" -> AvariceItems.WARLOCK_BOOTS.get();
            default -> armorByTheme(theme, slot);
        });
    }

    private static Item armorByTheme(LoadoutTheme theme, String slot) {
        return switch (theme) {
            case KNIGHT -> armorPart(AvariceItems.KNIGHT_HELMET.get(), AvariceItems.KNIGHT_CHESTPLATE.get(), AvariceItems.KNIGHT_LEGGINGS.get(), AvariceItems.KNIGHT_BOOTS.get(), slot);
            case VANGUARD -> armorPart(AvariceItems.VANGUARD_HELMET.get(), AvariceItems.VANGUARD_CHESTPLATE.get(), AvariceItems.VANGUARD_LEGGINGS.get(), AvariceItems.VANGUARD_BOOTS.get(), slot);
            case SAMURAI -> armorPart(AvariceItems.SAMURAI_HELMET.get(), AvariceItems.SAMURAI_CHESTPLATE.get(), AvariceItems.SAMURAI_LEGGINGS.get(), AvariceItems.SAMURAI_BOOTS.get(), slot);
            case REAPER -> armorPart(AvariceItems.REAPER_HELMET.get(), AvariceItems.REAPER_CHESTPLATE.get(), AvariceItems.REAPER_LEGGINGS.get(), AvariceItems.REAPER_BOOTS.get(), slot);
            case RANGER -> armorPart(AvariceItems.RANGER_HELMET.get(), AvariceItems.RANGER_CHESTPLATE.get(), AvariceItems.RANGER_LEGGINGS.get(), AvariceItems.RANGER_BOOTS.get(), slot);
            case MARKSMAN -> armorPart(AvariceItems.MARKSMAN_HELMET.get(), AvariceItems.MARKSMAN_CHESTPLATE.get(), AvariceItems.MARKSMAN_LEGGINGS.get(), AvariceItems.MARKSMAN_BOOTS.get(), slot);
            case GLADIATOR -> armorPart(AvariceItems.GLADIATOR_HELMET.get(), AvariceItems.GLADIATOR_CHESTPLATE.get(), AvariceItems.GLADIATOR_LEGGINGS.get(), AvariceItems.GLADIATOR_BOOTS.get(), slot);
            case SPELLBLADE -> armorPart(AvariceItems.SPELLBLADE_HELMET.get(), AvariceItems.SPELLBLADE_CHESTPLATE.get(), AvariceItems.SPELLBLADE_LEGGINGS.get(), AvariceItems.SPELLBLADE_BOOTS.get(), slot);
            case NOMAD -> armorPart(AvariceItems.NOMAD_HELMET.get(), AvariceItems.NOMAD_CHESTPLATE.get(), AvariceItems.NOMAD_LEGGINGS.get(), AvariceItems.NOMAD_BOOTS.get(), slot);
            default -> Items.IRON_HELMET;
        };
    }

    private static Item armorPart(Item head, Item chest, Item legs, Item feet, String slot) {
        return switch (slot) {
            case "helmet" -> head;
            case "chestplate" -> chest;
            case "leggings" -> legs;
            default -> feet;
        };
    }
}

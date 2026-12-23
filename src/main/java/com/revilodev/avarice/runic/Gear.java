package com.revilodev.avarice.runic;

import com.revilodev.avarice.Avarice;

import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.*;
import net.minecraft.resources.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.util.Unit;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.*;
import net.minecraft.world.item.*;
import net.minecraft.world.item.component.*;
import net.minecraft.world.item.enchantment.*;
import net.revilodev.runic.api.RunicGear;
import net.revilodev.runic.item.custom.RuneItem;
import net.revilodev.runic.registry.ModDataComponents;
import net.revilodev.runic.runes.*;
import net.revilodev.runic.stat.*;

import java.util.*;

public final class Gear {
    private static final Set<String> WARNED = java.util.concurrent.ConcurrentHashMap.newKeySet();

    private Gear() {}

    public static ItemStack loadout(
            ServerLevel level,
            ItemStack base,
            GearData.Preset preset,
            EquipmentSlot slot,
            boolean secondary,
            RandomSource random) {
        ItemStack stack = base.copy();
        if (stack.isEmpty() || generated(stack)) return stack;
        stack.setCount(1);
        stack.set(DataComponents.UNBREAKABLE, Unit.INSTANCE);
        stack.set(DataComponents.LORE, ItemLore.EMPTY);
        boolean armor = slot.getType() == EquipmentSlot.Type.HUMANOID_ARMOR;
        if (armor) ensureCapacity(stack, random, GearData.current().armor());
        else {
            var range = GearData.current().weapons().range(stack);
            stack.set(ModDataComponents.RUNE_SLOTS_CAPACITY.get(), (range.min() + range.max()) / 2);
            stack.set(
                    DataComponents.CUSTOM_NAME,
                    net.minecraft.network.chat.Component.literal(
                            preset.definition().displayName()
                                    + " "
                                    + (secondary ? "Secondary" : "Primary")));
        }
        List<GearData.Stat> specs =
                armor
                        ? preset.armorStats()
                        : secondary ? preset.secondaryStats() : preset.primaryStats();
        EnumMap<RuneStatType, Float> stats = new EnumMap<>(RuneStatType.class);
        if (armor) {
            if (RunicItemTargets.armorSlot(stack) != slot)
                throw new IllegalArgumentException(
                        "loadouts/" + preset.definition().id() + " armor slot mismatch " + slot);
            var set = preset.definition().armorSet();
            stats.put(RuneStatType.RESISTANCE, set.baseResistance() * 100 * (float) armorShare(slot));
        }
        for (var spec : specs) {
            if (!spec.domain().equals("runic")) continue;
            RuneStatType type = RuneStatType.byId(spec.id());
            if (type == null) {
                warn("loadouts/" + preset.definition().id() + " unsupported stat " + spec.id());
                continue;
            }
            if (!allowed(stack, type)) continue;
            float share = armor && type != RuneStatType.MOVEMENT_SPEED && type != RuneStatType.JUMP_HEIGHT
                    ? (float) armorShare(slot) : 1;
            stats.merge(type, sourceValue(type, spec.value()) * share, Float::sum);
        }
        // fixed bonuses are inherent and deliberately bypass rune roll caps
        RunicGear.setInherentStats(stack, new RuneStats(stats));
        if (armor) armorBase(stack, preset, slot);
        if (slot == EquipmentSlot.CHEST) aura(stack, preset);
        effects(
                level,
                stack,
                armor
                        ? preset.armorEffects().stream().filter(effect ->
                                !(effect.id().equals("minecraft:feather_falling")
                                        || effect.id().equals("minecraft:depth_strider"))
                                        || slot == EquipmentSlot.FEET).toList()
                        : secondary ? preset.secondaryEffects() : preset.primaryEffects(),
                preset.definition().id());
        RunicGear.markInherentEffects(stack);
        mark(stack, preset.definition().id(), true);
        if (!armor)
            CustomData.update(
                    DataComponents.CUSTOM_DATA,
                    stack,
                    tag -> {
                        var root = tag.getCompoundOrEmpty("avarice");
                        root.putInt(
                                "loadout_base_capacity",
                                stack.get(ModDataComponents.RUNE_SLOTS_CAPACITY.get()));
                        tag.put("avarice", root);
                    });
        return stack;
    }

    public static float sourceValue(RuneStatType type, float value) {
        if (value == 0) return 0;
        // draw speed is a percentage in the current runic api
        boolean fraction =
                type.id().contains("chance")
                        || type.id().contains("resistance")
                        || type.id().contains("speed")
                        || type.id().contains("range")
                        || type == RuneStatType.JUMP_HEIGHT
                        || type == RuneStatType.POWER
                        || type == RuneStatType.DURABILITY
                        || type == RuneStatType.UNDEAD_DAMAGE
                        || type == RuneStatType.FANGS;
        return fraction ? Math.round(value * 10000F) / 100F : value;
    }

    public static boolean allowed(ItemStack stack, RuneStatType type) {
        EquipmentSlot armor = RunicItemTargets.armorSlot(stack);
        if (armor != null) {
            if (type == RuneStatType.MOVEMENT_SPEED) return armor == EquipmentSlot.FEET;
            if (type == RuneStatType.JUMP_HEIGHT) return armor == EquipmentSlot.LEGS;
            return switch (type) {
                case RESISTANCE,
                        FIRE_RESISTANCE,
                        BLAST_RESISTANCE,
                        PROJECTILE_RESISTANCE,
                        KNOCKBACK_RESISTANCE,
                        HEALTH,
                        AEGIS,
                        POWER,
                        ABILITY_POWER,
                        ATTACK_DAMAGE,
                        ATTACK_SPEED,
                        POISON_CHANCE,
                        FLAME_CHANCE,
                        FREEZING_CHANCE,
                        SHOCKING_CHANCE,
                        WITHERING_CHANCE,
                        TOUGHNESS ->
                        true;
                default -> false;
            };
        }
        if (RunicItemTargets.isRangedWeapon(stack))
            return type == RuneStatType.DRAW_SPEED || type == RuneStatType.POWER
                    || type == RuneStatType.DURABILITY;
        if (!RunicItemTargets.isWeapon(stack)) return false;
        return type != RuneStatType.DRAW_SPEED
                && type != RuneStatType.MOVEMENT_SPEED
                && type != RuneStatType.JUMP_HEIGHT;
    }

    private static void armorBase(ItemStack stack, GearData.Preset preset, EquipmentSlot slot) {
        var set = preset.definition().armorSet();
        var current =
                stack.getOrDefault(
                        DataComponents.ATTRIBUTE_MODIFIERS, ItemAttributeModifiers.EMPTY);
        var builder = ItemAttributeModifiers.builder();
        double nativeArmor = 0, nativeKnockback = 0, nativeToughness = 0;
        for (var e : current.modifiers()) {
            builder.add(e.attribute(), e.modifier(), e.slot());
            if (e.slot().test(slot)
                    && e.modifier().operation() == AttributeModifier.Operation.ADD_VALUE) {
                if (e.attribute().equals(Attributes.ARMOR)) nativeArmor += e.modifier().amount();
                if (e.attribute().equals(Attributes.KNOCKBACK_RESISTANCE))
                    nativeKnockback += e.modifier().amount();
                if (e.attribute().equals(Attributes.ARMOR_TOUGHNESS)
                        && !e.modifier().id().getNamespace().equals("runic"))
                    nativeToughness += e.modifier().amount();
            }
        }
        // offsets survive later runic rebuilds which restore prototype armor
        builder.add(Attributes.ARMOR_TOUGHNESS,
                new AttributeModifier(Identifier.parse("avarice:loadout_toughness_" + slot.getName()),
                        -nativeToughness, AttributeModifier.Operation.ADD_VALUE), EquipmentSlotGroup.bySlot(slot));
        builder.add(
                Attributes.ARMOR,
                new AttributeModifier(
                        Identifier.parse("avarice:loadout_armor_" + slot.getName()),
                        set.armor() * armorShare(slot) - nativeArmor,
                        AttributeModifier.Operation.ADD_VALUE),
                EquipmentSlotGroup.bySlot(slot));
        builder.add(
                Attributes.KNOCKBACK_RESISTANCE,
                new AttributeModifier(
                        Identifier.parse("avarice:loadout_knockback_" + slot.getName()),
                        set.knockbackResistance() * armorShare(slot) - nativeKnockback,
                        AttributeModifier.Operation.ADD_VALUE),
                EquipmentSlotGroup.bySlot(slot));
        stack.set(DataComponents.ATTRIBUTE_MODIFIERS, builder.build());
    }

    public static double armorShare(EquipmentSlot slot) {
        return switch (slot) {
            case HEAD -> .18;
            case CHEST -> .4;
            case LEGS -> .3;
            case FEET -> .12;
            default -> 0;
        };
    }

    private static void aura(ItemStack stack, GearData.Preset preset) {
        var modifiers =
                stack.getOrDefault(
                        DataComponents.ATTRIBUTE_MODIFIERS, ItemAttributeModifiers.EMPTY);
        for (var stat : preset.armorStats())
            if (stat.domain().equals("aura")) {
                var attribute =
                        BuiltInRegistries.ATTRIBUTE.get(Identifier.parse(stat.id())).orElse(null);
                if (attribute == null) {
                    if (!stat.optional())
                        throw new IllegalArgumentException("missing aura attribute " + stat.id());
                    warn("unsupported aura attribute " + stat.id());
                    continue;
                }
                modifiers =
                        modifiers.withModifierAdded(
                                attribute,
                                new AttributeModifier(
                                        Identifier.parse(
                                                "avarice:loadout_"
                                                        + preset.definition().id()
                                                        + "_chest_"
                                                        + Identifier.parse(stat.id()).getPath()),
                                        stat.value(),
                                        AttributeModifier.Operation.ADD_VALUE),
                                EquipmentSlotGroup.CHEST);
            }
        stack.set(DataComponents.ATTRIBUTE_MODIFIERS, modifiers);
    }

    public static ItemStack utility(ServerLevel level, GearData.Preset preset) {
        var stack = new ItemStack(preset.definition().utilityItem(), preset.utilityCount());
        if (stack.isEmpty()) return stack;
        var stats = new EnumMap<RuneStatType, Float>(RuneStatType.class);
        for (var stat : preset.utilityStats()) {
            var type = RuneStatType.byIdOrThrow(stat.id());
            stats.put(type, sourceValue(type, stat.value()));
        }
        if (!stats.isEmpty()) RunicGear.setInherentStats(stack, new RuneStats(stats));
        return stack;
    }

    private static Holder.Reference<Enchantment> enchantment(ServerLevel level, String id) {
        return level.registryAccess()
                .lookupOrThrow(Registries.ENCHANTMENT)
                .get(ResourceKey.create(Registries.ENCHANTMENT, Identifier.parse(id)))
                .orElse(null);
    }

    private static void effects(
            ServerLevel level, ItemStack stack, List<GearData.Effect> effects, String source) {
        var mutable =
                new ItemEnchantments.Mutable(
                        stack.getOrDefault(DataComponents.ENCHANTMENTS, ItemEnchantments.EMPTY));
        for (var effect : effects) {
            var holder = enchantment(level, effect.id());
            if (holder == null
                    || (!effect.kind().equals("ordinary") && !RuneItem.isEffectEnchantment(holder))
                    || !effectAllowed(stack, holder)) {
                String message =
                        "loadouts/"
                                + source
                                + " effect "
                                + effect.id()
                                + " unavailable or incompatible with "
                                + BuiltInRegistries.ITEM.getKey(stack.getItem());
                if (!effect.optional()) throw new IllegalArgumentException(message);
                warn(message);
                continue;
            }
            int value =
                    effect.kind().equals("runic")
                            ? RuneItem.clampEffectLevel(holder, effect.level())
                            : Math.min(holder.value().getMaxLevel(), effect.level());
            mutable.set(holder, Math.max(mutable.getLevel(holder), value));
        }
        stack.set(DataComponents.ENCHANTMENTS, mutable.toImmutable());
    }

    private static boolean effectAllowed(ItemStack stack, Holder<Enchantment> holder) {
        String id = holder.unwrapKey().orElseThrow().identifier().toString();
        if (id.equals("minecraft:power") && RunicItemTargets.isRangedWeapon(stack)) return true;
        return holder.value().isSupportedItem(stack);
    }

    public static int ensureCapacity(
            ItemStack stack, RandomSource random, GearData.Capacity policy) {
        Integer stored = stack.get(ModDataComponents.RUNE_SLOTS_CAPACITY.get());
        if (stored != null) return stored;
        int value = policy.range(stack).roll(random);
        stack.set(ModDataComponents.RUNE_SLOTS_CAPACITY.get(), value);
        RuneSlots.syncUsedToContents(stack);
        return value;
    }

    public static ItemStack loot(ServerLevel level, String rarity, RandomSource random) {
        return loot(level, rarity, random, 1);
    }
    public static ItemStack loot(ServerLevel level, String rarity, RandomSource random, int floor) {
        return loot(level, rarity, random, floor, null);
    }
    public static ItemStack loot(ServerLevel level, String rarity, RandomSource random, int floor, Boolean runeOnly) {
        return loot(level, rarity, random, floor, runeOnly, null);
    }
    public static ItemStack loot(ServerLevel level, String rarity, RandomSource random, int floor, Boolean runeOnly, Boolean weaponOnly) {
        return loot(level, rarity, random, floor, runeOnly, weaponOnly, 0);
    }
    public static final net.minecraft.tags.TagKey<net.minecraft.world.item.Item> METALS = net.minecraft.tags.TagKey.create(
            net.minecraft.core.registries.Registries.ITEM, Identifier.parse("avarice:metals"));

    public static ItemStack loot(ServerLevel level, String rarity, RandomSource random, int floor, Boolean runeOnly, Boolean weaponOnly, double metalsBonus) {
        var data = GearData.current();
        var eligible = data.progression().metalPool(data.boxes().get(rarity), data.boxes()).stream().filter(e -> weaponOnly == null || e.type().equals("weapon") == weaponOnly).filter(e -> Boolean.TRUE.equals(weaponOnly) || runeOnly == null || (e.type().equals("stat_rune") || e.type().equals("effect_rune")) == runeOnly).filter(e -> !e.type().equals("item") || data.progression().itemWeight(e.id(), floor) > 0).toList();
        if (eligible.isEmpty()) return rarity.equals("common") ? new ItemStack(com.revilodev.avarice.registry.AvariceItems.RUSTY_COIN.get()) : loot(level, "common", random, floor, runeOnly, weaponOnly, metalsBonus);
        if (metalsBonus > 0 && !Boolean.TRUE.equals(weaponOnly) && !Boolean.TRUE.equals(runeOnly) && random.nextDouble() < Math.clamp(metalsBonus, 0, 1)) {
            var metals = eligible.stream().filter(e -> e.type().equals("item") && BuiltInRegistries.ITEM.getValue(Identifier.parse(e.id())).builtInRegistryHolder().is(METALS)).toList();
            if (!metals.isEmpty()) eligible = metals;
        }
        double total = eligible.stream().mapToDouble(e -> e.weight() * (e.type().equals("item") ? data.progression().itemWeight(e.id(), floor) : 1)).sum();
        double roll = random.nextDouble() * total;
        var entry = eligible.getLast();
        for (var candidate : eligible) {
            roll -= candidate.weight() * (candidate.type().equals("item") ? data.progression().itemWeight(candidate.id(), floor) : 1);
            if (roll < 0) { entry = candidate; break; }
        }
        String weaponMaterial = data.progression().weaponMaterial(floor, random);
        ItemStack stack;
        switch (entry.type()) {
            case "stat_rune" ->
                    stack =
                            entry.id().equals("random")
                                    ? RuneItem.createRandomStatRune(random)
                                    : RuneItem.createStatRune(
                                            random, RuneStatType.byIdOrThrow(entry.id()));
            case "effect_rune" -> {
                var holder = enchantment(level, entry.id());
                stack = holder == null ? ItemStack.EMPTY : RuneItem.createEffectRune(holder);
                if (stack.isEmpty())
                    warn(
                            "lootboxes/"
                                    + rarity
                                    + " effect rune "
                                    + entry.id()
                                    + " unavailable or blacklisted");
            }
            case "weapon" -> {
                stack =
                        new ItemStack(
                                BuiltInRegistries.ITEM.getValue(Identifier.parse(entry.id())));
                if (!entry.weaponKinds().isEmpty()) {
                    var available = entry.weaponKinds().stream().filter(kind ->
                            com.revilodev.avarice.dungeon.LoadoutPresetRegistry.weaponExists(kind, weaponMaterial)).toList();
                    String kind = available.isEmpty() ? "sword" : available.get(random.nextInt(available.size()));
                    stack = com.revilodev.avarice.dungeon.LoadoutPresetRegistry.weapon(kind, weaponMaterial);
                }
                String path = Identifier.parse(entry.id()).getPath();
                for (String material : entry.weaponKinds().isEmpty() ? data.weapons().materials().keySet() : java.util.Set.<String>of()) {
                    if (!path.startsWith(material + "_")) continue;
                    String kind = path.substring(material.length() + 1);
                    stack = com.revilodev.avarice.dungeon.LoadoutPresetRegistry.weapon(kind, weaponMaterial);
                    break;
                }
                stack.set(DataComponents.RARITY, switch (rarity) {
                    case "legendary", "epic" -> net.minecraft.world.item.Rarity.EPIC;
                    case "rare" -> net.minecraft.world.item.Rarity.RARE;
                    case "uncommon" -> net.minecraft.world.item.Rarity.UNCOMMON;
                    default -> net.minecraft.world.item.Rarity.COMMON;
                });
                ensureCapacity(stack, random, data.weapons());
                int count = Math.max(1, entry.preapplied().roll(random));
                var candidates = new ArrayList<>(data.pools().get(entry.pool()));
                for (int i = 0;
                        i < count
                                && !candidates.isEmpty()
                                && (!RuneSlots.enabled() || RuneSlots.remaining(stack) > 0); ) {
                    var rune = GearData.pick(candidates, random);
                    candidates.remove(rune);
                    if (applyRune(level, stack, rune, random)) i++;
                }
                mark(stack, "loot", true);
                CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> {
                    var root = tag.getCompoundOrEmpty("avarice");
                    root.putString("loot_rarity", rarity);
                    tag.put("avarice", root);
                });
                verify(stack);
            }
            default ->
                    stack =
                            new ItemStack(
                                    BuiltInRegistries.ITEM.getValue(Identifier.parse(entry.id())),
                                    entry.count().roll(random));
        }
        if (!stack.isEmpty() && entry.type().equals("item") && (RunicItemTargets.armorSlot(stack) != null || stack.getItem() instanceof com.revilodev.avarice.item.MagnetItem || stack.getItem() instanceof com.revilodev.avarice.item.PaxelItem)) {
            ensureCapacity(stack, random, RunicItemTargets.armorSlot(stack) == null ? data.weapons() : data.armor());
            var candidates = new java.util.ArrayList<RuneStatType>();
            for (var type : RuneStatType.values()) if (net.revilodev.runic.compat.RunicCompat.isStatAvailable(type)
                    && !net.revilodev.runic.event.EnchantBlacklist.isStatBlacklisted(type)
                    && (stack.getItem() instanceof com.revilodev.avarice.item.MagnetItem ? type == RuneStatType.MAGNET_RANGE || type == RuneStatType.MAGNET_PULL_SPEED : stack.getItem() instanceof com.revilodev.avarice.item.PaxelItem ? type == RuneStatType.MINING_SPEED || type == RuneStatType.DURABILITY : allowed(stack, type))) candidates.add(type);
            int rolls = Math.min(rarity.equals("common") ? 1 : 2, RuneSlots.remaining(stack));
            for (int i = 0; i < rolls && !candidates.isEmpty(); i++) {
                var type = candidates.remove(random.nextInt(candidates.size()));
                RunicGear.addStats(stack, RuneStats.singleUnrolled(type), random, false);
            }
        }
        if (!stack.isEmpty() && stack.has(ModDataComponents.RUNE_SLOTS_CAPACITY.get())) RuneSlots.syncUsedToContents(stack);
        if (!entry.type().equals("item") && !stack.isEmpty()) {
            stack.setCount(1);
            stack.set(DataComponents.MAX_STACK_SIZE, 1);
        }
        return stack;
    }

    private static boolean applyRune(
            ServerLevel level, ItemStack stack, GearData.Entry rune, RandomSource random) {
        if (rune.type().equals("stat_rune")) {
            var type = RuneStatType.byIdOrThrow(rune.id());
            return net.revilodev.runic.compat.RunicCompat.isStatAvailable(type)
                    && !net.revilodev.runic.event.EnchantBlacklist.isStatBlacklisted(type)
                    && allowed(stack, type)
                    && RuneStacking.canAdd(stack, type)
                    && !RunicGear.addStats(stack, RuneStats.singleUnrolled(type), random, false)
                            .isEmpty();
        }
        var holder = enchantment(level, rune.id());
        if (holder == null
                || !RuneItem.isEffectEnchantment(holder)
                || !effectAllowed(stack, holder)) return false;
        int existing =
                stack.getOrDefault(DataComponents.ENCHANTMENTS, ItemEnchantments.EMPTY)
                        .getLevel(holder);
        return existing < 1 && RunicGear.addEffect(stack, holder, 1);
    }

    public static ItemStack upgrade(ItemStack old, String kind, int floor) {
        if (old.isEmpty() || !generated(old)) return old;
        String material =
                com.revilodev.avarice.dungeon.LoadoutPresetRegistry.materialAtFloor(floor);
        var root =
                old.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY)
                        .copyTag()
                        .getCompoundOrEmpty("avarice");
        if (material.equals(root.getStringOr("loadout_material", "mana_steel"))) return old;
        ItemStack upgraded =
                com.revilodev.avarice.dungeon.LoadoutPresetRegistry.weapon(kind, floor);
        upgraded.applyComponents(old.getComponentsPatch());
        // keep upgrades while rebuilding attributes from the new base item
        var preserved = ItemAttributeModifiers.builder();
        var prototype =
                new ItemStack(old.getItem())
                        .getOrDefault(
                                DataComponents.ATTRIBUTE_MODIFIERS, ItemAttributeModifiers.EMPTY);
        var prototypeIds =
                prototype.modifiers().stream()
                        .map(e -> e.modifier().id())
                        .collect(java.util.stream.Collectors.toSet());
        for (var entry :
                old.getOrDefault(DataComponents.ATTRIBUTE_MODIFIERS, ItemAttributeModifiers.EMPTY)
                        .modifiers()) {
            if (!prototypeIds.contains(entry.modifier().id())
                    && !entry.modifier().id().getNamespace().equals("runic"))
                preserved.add(entry.attribute(), entry.modifier(), entry.slot());
        }
        upgraded.set(DataComponents.ATTRIBUTE_MODIFIERS, preserved.build());
        RuneStats.set(upgraded, RuneStats.get(old));
        var range = GearData.current().weapons().materials().get(material);
        int baseCapacity = (range.min() + range.max()) / 2;
        int previousBase = root.getIntOr("loadout_base_capacity", 7);
        int expansion =
                Math.max(
                        0,
                        old.getOrDefault(ModDataComponents.RUNE_SLOTS_CAPACITY.get(), previousBase)
                                - previousBase);
        upgraded.set(ModDataComponents.RUNE_SLOTS_CAPACITY.get(), baseCapacity + expansion);
        CustomData.update(
                DataComponents.CUSTOM_DATA,
                upgraded,
                tag -> {
                    var data = tag.getCompoundOrEmpty("avarice");
                    data.putString("loadout_material", material);
                    data.putInt("loadout_base_capacity", baseCapacity);
                    tag.put("avarice", data);
                });
        RuneSlots.syncUsedToContents(upgraded);
        return upgraded;
    }

    private static void verify(ItemStack stack) {
        RuneSlots.syncUsedToContents(stack);
        if (RuneSlots.enabled()
                && (RuneSlots.countAppliedEnhancements(stack) > RuneSlots.capacity(stack)
                        || RuneSlots.used(stack) != RuneSlots.countAppliedEnhancements(stack)))
            throw new IllegalStateException("generated rune usage exceeds effective capacity");
    }

    private static boolean generated(ItemStack stack) {
        return stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY)
                .copyTag()
                .getCompoundOrEmpty("avarice")
                .getBooleanOr("runic_generated", false);
    }

    private static void mark(ItemStack stack, String identity, boolean bound) {
        CustomData.update(
                DataComponents.CUSTOM_DATA,
                stack,
                tag -> {
                    var root = tag.getCompoundOrEmpty("avarice");
                    root.putBoolean("runic_generated", true);
                    root.putBoolean("dungeon_bound", bound);
                    root.putString("loadout_id", identity);
                    tag.put("avarice", root);
                });
        RuneSlots.syncUsedToContents(stack);
    }

    private static void warn(String message) {
        if (WARNED.add(message)) Avarice.LOGGER.warn(message);
    }
}

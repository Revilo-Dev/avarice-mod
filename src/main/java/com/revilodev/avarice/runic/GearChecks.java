package com.revilodev.avarice.runic;

import com.mojang.serialization.JsonOps;
import com.revilodev.avarice.dungeon.LoadoutPresetRegistry;

import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.*;
import net.minecraft.resources.*;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.*;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.revilodev.runic.api.RunicGear;
import net.revilodev.runic.registry.ModDataComponents;
import net.revilodev.runic.runes.RuneSlots;
import net.revilodev.runic.stat.*;

import java.util.*;
import java.util.function.Consumer;

public final class GearChecks {
    private GearChecks() {}

    public static void register(IEventBus bus) {
        var functions =
                DeferredRegister.<Consumer<GameTestHelper>>create(
                        Registries.TEST_FUNCTION, "avarice");
        functions.register("runic_checks", () -> GearChecks::check);
        functions.register("dual_checks", () -> com.revilodev.avarice.combat.DualChecks::check);
        functions.register("enclosure_checks", () -> com.revilodev.avarice.dungeon.EnclosureChecks::check);
        functions.register("pickup_checks", () -> com.revilodev.avarice.loot.PickupChecks::check);
        functions.register("autocomplete_checks", () -> com.revilodev.avarice.devtools.AutocompleteChecks::check);
        functions.register("station_checks", () -> com.revilodev.avarice.workshop.StationChecks::check);
        functions.register("selection_checks", () -> com.revilodev.avarice.dungeon.SelectionChecks::check);
        functions.register("stash_checks", () -> com.revilodev.avarice.stash.StashChecks::check);
        functions.register("deletion_checks", () -> com.revilodev.avarice.room.DeletionChecks::check);
        functions.register("portal_checks", () -> helper -> {
            com.revilodev.avarice.dungeon.PortalChecks.check(helper);
            helper.succeed();
        });
        functions.register("decor_checks", () -> helper -> {
            com.revilodev.avarice.world.block.DecorChecks.check(helper);
            helper.succeed();
        });
        functions.register("boss_checks", () -> helper -> {
            com.revilodev.avarice.combat.BossChecks.check(helper);
            helper.succeed();
        });
        functions.register("deck_checks", () -> helper -> {
            com.revilodev.avarice.dungeon.DeckChecks.check(helper);
            com.revilodev.avarice.dungeon.PartyChecks.check(helper);
            helper.succeed();
        });
        functions.register(bus);
        bus.addListener(GearChecks::tests);
    }

    private static void tests(RegisterGameTestsEvent event) {
        var environment = event.registerEnvironment(Identifier.parse("avarice:runic_checks"));
        var data = new TestData<>(environment, Identifier.parse("minecraft:empty"), 200, 1, true);
        event.registerTest(Identifier.parse("avarice:enclosure_checks"), new FunctionGameTestInstance(ResourceKey.create(Registries.TEST_FUNCTION, Identifier.parse("avarice:enclosure_checks")), data));
        event.registerTest(Identifier.parse("avarice:dual_checks"), new FunctionGameTestInstance(ResourceKey.create(Registries.TEST_FUNCTION, Identifier.parse("avarice:dual_checks")), data));
        event.registerTest(Identifier.parse("avarice:pickup_checks"), new FunctionGameTestInstance(ResourceKey.create(Registries.TEST_FUNCTION, Identifier.parse("avarice:pickup_checks")), data));
        event.registerTest(
                Identifier.parse("avarice:runic_checks"),
                new FunctionGameTestInstance(
                        ResourceKey.create(
                                Registries.TEST_FUNCTION, Identifier.parse("avarice:runic_checks")),
                        data));
        event.registerTest(Identifier.parse("avarice:autocomplete_checks"), new FunctionGameTestInstance(ResourceKey.create(Registries.TEST_FUNCTION, Identifier.parse("avarice:autocomplete_checks")), data));
        event.registerTest(Identifier.parse("avarice:station_checks"), new FunctionGameTestInstance(ResourceKey.create(Registries.TEST_FUNCTION, Identifier.parse("avarice:station_checks")), data));
        event.registerTest(Identifier.parse("avarice:selection_checks"), new FunctionGameTestInstance(
                ResourceKey.create(Registries.TEST_FUNCTION, Identifier.parse("avarice:selection_checks")), data));
        event.registerTest(Identifier.parse("avarice:deck_checks"), new FunctionGameTestInstance(
                ResourceKey.create(Registries.TEST_FUNCTION, Identifier.parse("avarice:deck_checks")), data));
        event.registerTest(Identifier.parse("avarice:boss_checks"), new FunctionGameTestInstance(
                ResourceKey.create(Registries.TEST_FUNCTION, Identifier.parse("avarice:boss_checks")), data));
        event.registerTest(Identifier.parse("avarice:decor_checks"), new FunctionGameTestInstance(
                ResourceKey.create(Registries.TEST_FUNCTION, Identifier.parse("avarice:decor_checks")), data));
        event.registerTest(Identifier.parse("avarice:portal_checks"), new FunctionGameTestInstance(
                ResourceKey.create(Registries.TEST_FUNCTION, Identifier.parse("avarice:portal_checks")), data));
        event.registerTest(Identifier.parse("avarice:deletion_checks"), new FunctionGameTestInstance(
                ResourceKey.create(Registries.TEST_FUNCTION, Identifier.parse("avarice:deletion_checks")), data));
        event.registerTest(Identifier.parse("avarice:stash_checks"), new FunctionGameTestInstance(
                ResourceKey.create(Registries.TEST_FUNCTION, Identifier.parse("avarice:stash_checks")), data));
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new IllegalStateException(message);
    }

    private static void check(GameTestHelper helper) {
        var level = helper.getLevel();
        var random = RandomSource.create(8192);
        var ops = level.registryAccess().createSerializationContext(JsonOps.INSTANCE);
        for (var preset : GearData.current().loadouts().values()) {
            double health = 0, toughness = 0, knockback = 0;
            for (var slot :
                    List.of(
                            EquipmentSlot.HEAD,
                            EquipmentSlot.CHEST,
                            EquipmentSlot.LEGS,
                            EquipmentSlot.FEET)) {
                String part =
                        switch (slot) {
                            case HEAD -> "helmet";
                            case CHEST -> "chestplate";
                            case LEGS -> "leggings";
                            default -> "boots";
                        };
                ItemStack stack =
                        Gear.loadout(
                                level,
                                new ItemStack(preset.armor().get(part)),
                                preset,
                                slot,
                                false,
                                random);
                require(
                        RuneSlots.used(stack) == 0,
                        "inherent armor consumes slots " + preset.definition().id());
                require(
                        slot == EquipmentSlot.FEET
                                || !RuneStats.get(stack).has(RuneStatType.MOVEMENT_SPEED),
                        "movement on wrong armor");
                require(
                        slot == EquipmentSlot.LEGS
                                || !RuneStats.get(stack).has(RuneStatType.JUMP_HEIGHT),
                        "jump on wrong armor");
                require(
                        slot == EquipmentSlot.CHEST
                                || stack
                                        .get(DataComponents.ATTRIBUTE_MODIFIERS)
                                        .modifiers()
                                        .stream()
                                        .noneMatch(
                                                e ->
                                                        e.attribute()
                                                                .unwrapKey()
                                                                .orElseThrow()
                                                                .identifier()
                                                                .getNamespace()
                                                                .equals("aura")),
                        "aura on wrong armor");
                double armor =
                        stack.get(DataComponents.ATTRIBUTE_MODIFIERS).modifiers().stream()
                                .filter(e -> e.attribute().equals(Attributes.ARMOR))
                                .mapToDouble(e -> e.modifier().amount())
                                .sum();
                require(
                        Math.abs(
                                        armor
                                                - preset.definition().armorSet().armor()
                                                        * Gear.armorShare(slot))
                                < .00001,
                        "duplicate base armor");
                for (var entry : stack.get(DataComponents.ATTRIBUTE_MODIFIERS).modifiers()) {
                    if (entry.attribute().equals(Attributes.MAX_HEALTH)) health += entry.modifier().amount();
                    if (entry.attribute().equals(Attributes.ARMOR_TOUGHNESS)) toughness += entry.modifier().amount();
                    if (entry.attribute().equals(Attributes.KNOCKBACK_RESISTANCE)) knockback += entry.modifier().amount();
                }
                ItemStack decoded =
                        ItemStack.CODEC
                                .parse(ops, ItemStack.CODEC.encodeStart(ops, stack).getOrThrow())
                                .getOrThrow();
                require(
                        RuneStats.get(decoded).equals(RuneStats.get(stack))
                                && RuneSlots.countAppliedEnhancements(decoded) == 0,
                        "armor serialization changed bonuses");
                RunicGear.addStats(stack, RuneStats.single(RuneStatType.HEALTH, 1), random, false);
                double after =
                        stack.get(DataComponents.ATTRIBUTE_MODIFIERS).modifiers().stream()
                                .filter(e -> e.attribute().equals(Attributes.ARMOR))
                                .mapToDouble(e -> e.modifier().amount())
                                .sum();
                require(Math.abs(after - armor) < .00001, "later rune duplicated armor");
            }
            double expectedHealth = preset.armorStats().stream().filter(s -> s.id().equals("health")).mapToDouble(GearData.Stat::value).sum();
            double expectedToughness = preset.armorStats().stream().filter(s -> s.id().equals("toughness")).mapToDouble(GearData.Stat::value).sum();
            require(Math.abs(health - expectedHealth) < .00001, "full set health mismatch " + preset.definition().id() + " " + health);
            require(Math.abs(toughness - expectedToughness) < .00001, "full set toughness mismatch " + preset.definition().id() + " " + toughness);
            require(Math.abs(knockback - preset.definition().armorSet().knockbackResistance()) < .00001, "full set knockback mismatch " + preset.definition().id());
            var utility = Gear.utility(level, preset);
            require(utility.isEmpty() || utility.getCount() == preset.utilityCount(), "utility count mismatch");
            for (boolean secondary : List.of(false, true)) {
                String kind =
                        secondary
                                ? preset.definition().secondaryWeaponKind()
                                : preset.definition().primaryWeaponKind();
                ItemStack stack =
                        Gear.loadout(
                                level,
                                LoadoutPresetRegistry.weapon(kind, 1),
                                preset,
                                EquipmentSlot.MAINHAND,
                                secondary,
                                random);
                String actualKind = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath();
                require(actualKind.endsWith("_" + kind) || actualKind.equals(kind),
                        "loadout weapon kind mismatch " + preset.definition().id() + " expected " + kind + " got " + actualKind);
                require(
                        RuneSlots.countAppliedEnhancements(stack) == 0,
                        "inherent weapon consumes slots");
                require(LoadoutPresetRegistry.extractionAllowed(stack, 3), "primary weapon cannot extract");
                require(LoadoutPresetRegistry.extractionAllowed(stack, 4), "secondary weapon cannot extract");
                require(!LoadoutPresetRegistry.extractionAllowed(stack, 0), "replaced loadout weapon can extract");
                require(!LoadoutPresetRegistry.extractionAllowed(stack, 40), "offhand weapon can extract");
                var pouch = new ItemStack(com.revilodev.avarice.registry.AvariceItems.POUCH.get());
                pouch.set(DataComponents.CONTAINER, net.minecraft.world.item.component.ItemContainerContents.fromItems(
                        List.of(stack, new ItemStack(Items.DIAMOND))));
                require(!LoadoutPresetRegistry.extractionAllowed(pouch, 0), "pouch bypasses extraction rule");
                var kept = LoadoutPresetRegistry.extracted(pouch, 0).get(DataComponents.CONTAINER);
                require(kept.nonEmptyItemCopyStream().count() == 1
                        && kept.nonEmptyItemCopyStream().allMatch(item -> item.is(Items.DIAMOND)), "extraction changed non weapon loot");
                ItemStack retry =
                        Gear.loadout(
                                level, stack, preset, EquipmentSlot.MAINHAND, secondary, random);
                require(ItemStack.matches(stack, retry), "duplicate preparation");
            }
        }
        for (var material : GearData.current().weapons().materials().entrySet()) {
            var item =
                    net.minecraft.core.registries.BuiltInRegistries.ITEM.getValue(
                            Identifier.parse("avarice:" + material.getKey() + "_sword"));
            Set<Integer> capacities = new HashSet<>();
            for (int i = 0; i < 5000; i++)
                capacities.add(
                        Gear.ensureCapacity(
                                new ItemStack(item), random, GearData.current().weapons()));
            require(
                    capacities.contains(material.getValue().min())
                            && capacities.contains(material.getValue().max()),
                    "material capacity endpoints missing " + material.getKey());
            require(
                    capacities.size() == material.getValue().max() - material.getValue().min() + 1,
                    "wrong material capacity range " + material.getKey());
        }
        ItemStack stack = new ItemStack(Items.IRON_SWORD);
        stack.set(ModDataComponents.RUNE_SLOTS_CAPACITY.get(), 7);
        RunicGear.setInherentStats(stack, RuneStats.single(RuneStatType.RESISTANCE, 11));
        require(
                RuneSlots.used(stack) == 0 && RuneStacking.canAdd(stack, RuneStatType.RESISTANCE),
                "inherent stat blocks upgrade");
        RunicGear.addStats(stack, RuneStats.single(RuneStatType.RESISTANCE, 2), random, false);
        require(
                RuneStats.get(stack).get(RuneStatType.RESISTANCE) == 13
                        && RuneSlots.used(stack) == 1,
                "upgrade reduced inherent stat or miscounted slots");
        for (String rarity : GearData.current().boxes().keySet()) {
            int runes = 0, weapons = 0;
            for (int i = 0; i < 5000; i++) {
                ItemStack loot = Gear.loot(level, rarity, random);
                require(!loot.isEmpty(), "empty loot " + rarity);
                if (loot.getItem() instanceof net.revilodev.runic.item.custom.RuneItem) {
                    runes++;
                    require(loot.getCount() == 1, "stacked rune");
                }
                if (loot.has(ModDataComponents.RUNE_SLOTS_CAPACITY.get())) {
                    weapons++;
                    require(loot.getCount() == 1, "stacked weapon");
                    require(
                            RuneSlots.used(loot) == RuneSlots.countAppliedEnhancements(loot),
                            "forged slot usage");
                    ItemStack decoded =
                            ItemStack.CODEC
                                    .parse(ops, ItemStack.CODEC.encodeStart(ops, loot).getOrThrow())
                                    .getOrThrow();
                    require(
                            ItemStack.matches(loot, decoded),
                            "loot serialization changed components");
                    int capacity = RuneSlots.capacity(loot);
                    require(
                            capacity
                                    == Gear.ensureCapacity(
                                            decoded, random, GearData.current().weapons()),
                            "capacity rerolled");
                }
            }
            require(runes > 0 && weapons > 0, "missing runes or weapons from " + rarity);
        }
        var snapshot = GearData.current();
        for (var preset : snapshot.loadouts().values()) {
            for (String kind : List.of(preset.definition().primaryWeaponKind(), preset.definition().secondaryWeaponKind())) {
                var baseWeapon = LoadoutPresetRegistry.weapon(kind, 1);
                String path = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(baseWeapon.getItem()).getPath();
                var preferred = net.minecraft.core.registries.BuiltInRegistries.ITEM.getOptional(Identifier.parse("arsenal:mana_steel_" + kind));
                var own = net.minecraft.core.registries.BuiltInRegistries.ITEM.getOptional(Identifier.parse("avarice:mana_steel_" + kind));
                require(preferred.isEmpty() && own.isEmpty() || path.startsWith("mana_steel_"),
                        "loadout ignored available mana steel " + kind);
            }
        }
        for (int floor : List.of(1, 10, 20, 70)) {
            int found = 0;
            var weaponTypes = new java.util.HashSet<String>();
            String material = LoadoutPresetRegistry.materialAtFloor(floor);
            var materialTag = net.minecraft.tags.TagKey.create(Registries.ITEM, Identifier.parse("avarice:runic_materials/" + material));
            for (int i = 0; i < 3000; i++) {
                var item = Gear.loot(level, "rare", random, floor);
                if (!item.has(ModDataComponents.RUNE_SLOTS_CAPACITY.get())) continue;
                boolean allowedMaterial = snapshot.progression().materials().stream().anyMatch(m -> snapshot.progression().weight(m, floor) > 0
                        && item.is(net.minecraft.tags.TagKey.create(Registries.ITEM, Identifier.parse("avarice:runic_materials/" + (m.equals("ignium") ? "ignite" : m)))));
                require(item.getItem() instanceof net.minecraft.world.item.ProjectileWeaponItem || allowedMaterial, "loot weapon exceeded progression " + floor + " " + item);
                weaponTypes.add(net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(item.getItem()).toString());
                require(item.get(DataComponents.RARITY) == net.minecraft.world.item.Rarity.RARE, "weapon lost crate rarity");
                found++;
            }
            require(found > 0 && weaponTypes.size() > 1, "floor loot did not include different weapon types");
        }
        require(
                GearData.candidate(Map.of()) == snapshot && GearData.current() == snapshot,
                "bad reload replaced last valid snapshot");
        var player =
                (net.minecraft.server.level.ServerPlayer)
                        helper.makeMockServerPlayer(net.minecraft.world.level.GameType.SURVIVAL);
        for (var preset : snapshot.loadouts().values()) {
            player.getInventory().clearContent();
            var option = LoadoutPresetRegistry.buildOption(preset.definition(), random);
            LoadoutPresetRegistry.grant(player, option);
            if (preset.definition().utilityItem() == Items.SHIELD) {
                require(
                        player.getOffhandItem().is(Items.SHIELD),
                        "utility shield missing from offhand");
                require(
                        player.getInventory()
                                .getItem(
                                        com.revilodev.avarice.inventory.AvariceInventoryMenu
                                                .UTILITY_SLOT)
                                .isEmpty(),
                        "duplicate utility shield");
            }
            for (var supply : preset.definition().supplies())
                require(
                        player.getInventory().getItem(0).is(supply.item())
                                && player.getInventory().getItem(0).getCount() == supply.minCount(),
                        "supply placement changed");
            var before =
                    player.getInventory()
                            .getItem(
                                    com.revilodev.avarice.inventory.AvariceInventoryMenu
                                            .PRIMARY_SLOT);
            RuneSlots.addOneSlot(before);
            var statsBefore = RuneStats.get(before);
            int previousCapacity = RuneSlots.capacity(before);
            LoadoutPresetRegistry.advanceTier(player, preset.definition().id(), 10);
            var after =
                    player.getInventory()
                            .getItem(
                                    com.revilodev.avarice.inventory.AvariceInventoryMenu
                                            .PRIMARY_SLOT);
            require(
                    RuneStats.get(after).equals(statsBefore),
                    "tier upgrade changed stat allocation");
            require(
                    RuneSlots.capacity(after) == previousCapacity + 2,
                    "tier upgrade lost slot expansion");
            var once = after.copy();
            LoadoutPresetRegistry.advanceTier(player, preset.definition().id(), 10);
            require(
                    ItemStack.matches(
                            once,
                            player.getInventory()
                                    .getItem(
                                            com.revilodev.avarice.inventory.AvariceInventoryMenu
                                                    .PRIMARY_SLOT)),
                    "tier upgrade applied twice");
        }
        com.revilodev.avarice.combat.CombatChecks.check(helper, player);
        com.revilodev.avarice.devtools.DebugChecks.check(helper);
        com.revilodev.avarice.knowledge.KnowledgeChecks.check(player);
        com.revilodev.avarice.inventory.SlotChecks.creative((net.minecraft.server.level.ServerPlayer)
                helper.makeMockServerPlayer(net.minecraft.world.level.GameType.CREATIVE));
        com.revilodev.avarice.room.LootChecks.check(helper);
        com.revilodev.avarice.world.block.DecorChecks.check(helper);
        com.revilodev.avarice.Avarice.LOGGER.info(
                "runic checks passed all twelve loadouts and 2500 loot rolls");
        helper.succeed();
    }
}

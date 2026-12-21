package com.revilodev.avarice.dungeon;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

final class LoadoutPresetRegistryTest {
    @Test void randomSelectionCanReachEveryPreset() {
        var random = net.minecraft.util.RandomSource.create(841);
        var selected = new java.util.HashSet<String>();
        for (int draw = 0; draw < 512; draw++) selected.add(LoadoutPresetRegistry.random(random).id());
        assertEquals(LoadoutPresetRegistry.all().stream().map(LoadoutModels.LoadoutDefinition::id).collect(java.util.stream.Collectors.toSet()), selected);
    }
    @Test
    void containsTheTwelveFixedPresets() {
        assertEquals(12, LoadoutPresetRegistry.all().size());
        assertTrue(LoadoutPresetRegistry.byId("assassin").isPresent());
        assertTrue(LoadoutPresetRegistry.byId("nomad").isPresent());
        assertFalse(LoadoutPresetRegistry.byId("unknown").isPresent());
    }

    @Test
    void fixedStatsHaveNoRollRange() {
        for (LoadoutModels.LoadoutDefinition definition : LoadoutPresetRegistry.all()) {
            definition.armorStats().forEach(stat -> assertEquals(stat.min(), stat.max()));
            definition.primaryStats().forEach(stat -> assertEquals(stat.min(), stat.max()));
            definition.secondaryStats().forEach(stat -> assertEquals(stat.min(), stat.max()));
        }
    }

    @Test
    void berserkerUsesABattleaxe() {
        assertEquals("battleaxe", LoadoutPresetRegistry.byId("berserker").orElseThrow().primaryWeaponKind());
    }
    @Test void reaperUsesAGlaiveAsSecondary() {
        assertEquals("glaive", LoadoutPresetRegistry.byId("reaper").orElseThrow().secondaryWeaponKind());
    }
    @Test void goldenApplesAreAcceptedAsUtilityItems() {
        assertTrue(com.revilodev.avarice.inventory.AvariceInventorySlots.isConsumableUtility(net.minecraft.world.item.Items.GOLDEN_APPLE));
        assertTrue(com.revilodev.avarice.inventory.AvariceInventorySlots.isConsumableUtility(net.minecraft.world.item.Items.ENCHANTED_GOLDEN_APPLE));
        assertFalse(com.revilodev.avarice.inventory.AvariceInventorySlots.isConsumableUtility(net.minecraft.world.item.Items.BREAD));
    }
}

package com.revilodev.avarice.dungeon;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

final class LoadoutPresetRegistryTest {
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
}

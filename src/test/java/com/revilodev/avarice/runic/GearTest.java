package com.revilodev.avarice.runic;

import static org.junit.jupiter.api.Assertions.*;

import com.google.gson.*;
import com.revilodev.avarice.dungeon.LoadoutPresetRegistry;

import net.minecraft.util.RandomSource;
import net.minecraft.world.item.*;
import net.revilodev.runic.stat.*;

import org.junit.jupiter.api.Test;

import java.nio.file.*;
import java.util.*;

final class GearTest {
    private Map<String, JsonObject> files() throws Exception {
        Map<String, JsonObject> result = new HashMap<>();
        Path root =
                Path.of(
                        System.getProperty("avarice.projectDir"),
                        "src/main/resources/data/avarice");
        try (var paths = Files.walk(root.resolve("runic"))) {
            for (Path path : paths.filter(p -> p.toString().endsWith(".json")).toList()) {
                result.put(
                        root.relativize(path).toString().replace('\\', '/'),
                        JsonParser.parseString(Files.readString(path)).getAsJsonObject());
            }
        }
        return result;
    }

    @Test
    void decodesAllPresetsAndNewAllocations() throws Exception {
        var data = GearData.decode(files());
        assertEquals(12, data.loadouts().size());
        var assassin = data.loadouts().get("assassin");
        assertEquals(
                .12F,
                assassin.primaryStats().stream()
                        .filter(s -> s.id().equals("poison_chance"))
                        .findFirst()
                        .orElseThrow()
                        .value());
        assertTrue(data.loadouts().values().stream().flatMap(p -> p.armorStats().stream())
                .noneMatch(s -> s.domain().equals("aura")));
        assertEquals("sickle", data.loadouts().get("reaper").definition().primaryWeaponKind());
        assertEquals("cleaver", data.loadouts().get("gladiator").definition().secondaryWeaponKind());
        assertEquals(3, assassin.utilityCount());
        assertEquals(0.05F, data.loadouts().get("knight").utilityStats().getFirst().value());
        assertEquals(new GearData.Range(3, 11), data.weapons().materials().get("mana_steel"));
        assertEquals(new GearData.Range(11, 19), data.weapons().materials().get("prismatic_steel"));
    }

    @Test
    void fullSetBonusesAndAmmunitionHaveExactTotals() throws Exception {
        var data = GearData.decode(files());
        var slots = List.of(net.minecraft.world.entity.EquipmentSlot.HEAD,
                net.minecraft.world.entity.EquipmentSlot.CHEST,
                net.minecraft.world.entity.EquipmentSlot.LEGS,
                net.minecraft.world.entity.EquipmentSlot.FEET);
        assertEquals(1, slots.stream().mapToDouble(Gear::armorShare).sum(), .00001);
        int[] armor = {4, 12, 7, 16, 9, 8, 7, 9, 11, 8, 12, 7};
        int[] health = {20, 24, 26, 26, 22, 22, 22, 22, 24, 22, 24, 22};
        var ids = List.of("assassin", "knight", "berserker", "vanguard", "samurai", "reaper",
                "ranger", "marksman", "gladiator", "spellblade", "warlord", "nomad");
        for (int i = 0; i < ids.size(); i++) {
            var preset = data.loadouts().get(ids.get(i));
            assertEquals(armor[i], preset.definition().armorSet().armor());
            double bonus = preset.armorStats().stream().filter(s -> s.id().equals("health"))
                    .mapToDouble(GearData.Stat::value).sum();
            assertEquals(health[i], 20 + bonus);
            assertTrue(preset.primaryStats().stream().noneMatch(s -> s.id().equals("health")));
            assertTrue(preset.secondaryStats().stream().noneMatch(s -> s.id().equals("health")));
        }
        var ranger = data.loadouts().get("ranger").definition().ammunition().getFirst();
        assertEquals(30, ranger.count(4));
        assertEquals(32, ranger.count(5));
        assertEquals(34, ranger.count(10));
        var invalid = files();
        invalid.get("runic/loadouts/assassin.json").getAsJsonObject("utility").addProperty("count", 0);
        assertThrows(IllegalArgumentException.class, () -> GearData.decode(invalid));
    }

    @Test
    void rejectsUnknownStatsAndBrokenPools() throws Exception {
        var files = files();
        files.get("runic/loadouts/assassin.json")
                .getAsJsonArray("primary_stats")
                .get(0)
                .getAsJsonObject()
                .addProperty("id", "bad_stat");
        var error = assertThrows(IllegalArgumentException.class, () -> GearData.decode(files));
        assertTrue(error.getMessage().contains("runic/loadouts/assassin.json"));
        assertTrue(error.getMessage().contains("primary_stats.bad_stat"));
        var other = files();
        other.get("runic/rune_pools/weapon_runes.json")
                .getAsJsonArray("entries")
                .get(0)
                .getAsJsonObject()
                .addProperty("weight", -1);
        assertThrows(IllegalArgumentException.class, () -> GearData.decode(other));
    }

    @Test
    void rejectsBadCapacityVersionsAndMissingReferences() throws Exception {
        var files = files();
        files.get("runic/weapon_capacity.json").addProperty("version", 2);
        var error = assertThrows(IllegalArgumentException.class, () -> GearData.decode(files));
        assertTrue(error.getMessage().contains("runic/weapon_capacity.json"));
        var missing = files();
        missing.remove("runic/rune_pools/weapon_runes.json");
        assertThrows(IllegalArgumentException.class, () -> GearData.decode(missing));
    }

    @Test
    void rollsInclusiveEndpointsAndStoresCapacityOnce() {
        var random = RandomSource.create(77);
        var range = new GearData.Range(3, 11);
        Set<Integer> observed = new HashSet<>();
        for (int i = 0; i < 10000; i++) observed.add(range.roll(random));
        assertEquals(9, observed.size());
        assertTrue(observed.containsAll(List.of(3, 11)));
    }

    @Test
    void percentageConversionsAndTierBoundariesAreExact() {
        assertEquals(5, Gear.sourceValue(RuneStatType.DRAW_SPEED, .05F));
        assertEquals(2, Gear.sourceValue(RuneStatType.BLEEDING_CHANCE, .02F));
        assertEquals(1.5F, Gear.sourceValue(RuneStatType.LEECHING_CHANCE, .015F));
        assertEquals(0, Gear.sourceValue(RuneStatType.ATTACK_SPEED, 0));
        assertEquals(2, Gear.sourceValue(RuneStatType.ATTACK_DAMAGE, 2));
        assertEquals(18, Gear.sourceValue(RuneStatType.POWER, .18F));
        assertEquals(15, Gear.sourceValue(RuneStatType.UNDEAD_DAMAGE, .15F));
        assertEquals(6, Gear.sourceValue(RuneStatType.FANGS, .06F));
        assertEquals(15, Gear.sourceValue(RuneStatType.DURABILITY, .15F));
        assertEquals("mana_steel", LoadoutPresetRegistry.materialAtFloor(9));
        assertEquals("astrite", LoadoutPresetRegistry.materialAtFloor(10));
        assertEquals("lunarium", LoadoutPresetRegistry.materialAtFloor(20));
        assertEquals("prismatic_steel", LoadoutPresetRegistry.materialAtFloor(70));
        assertThrows(IllegalArgumentException.class, () -> new GearData.Range(5, 4));
    }
}

package com.revilodev.avarice.loot;

import static org.junit.jupiter.api.Assertions.*;
import com.google.gson.JsonParser;
import java.nio.file.*;
import org.junit.jupiter.api.Test;

final class LootProgressionTest {
    @Test void everyCrateRarityUsesTheSameFloorWeightedMetals() throws Exception {
        var root = Path.of(System.getProperty("avarice.projectDir"), "src/main/resources/data/avarice/runic");
        var data = LootProgression.parse(JsonParser.parseString(Files.readString(root.resolve("loot_progression.json"))).getAsJsonObject());
        var pools = new java.util.TreeMap<String, java.util.List<com.revilodev.avarice.runic.GearData.Entry>>();
        try (var files = Files.list(root.resolve("lootboxes"))) {
            for (var file : files.filter(path -> path.toString().endsWith(".json")).toList()) {
                var entries = new java.util.ArrayList<com.revilodev.avarice.runic.GearData.Entry>();
                var json = JsonParser.parseString(Files.readString(file)).getAsJsonObject();
                for (var element : json.getAsJsonArray("entries")) {
                    var entry = element.getAsJsonObject();
                    if (!entry.get("type").getAsString().equals("item")) continue;
                    entries.add(new com.revilodev.avarice.runic.GearData.Entry("item", entry.get("id").getAsString(), entry.get("weight").getAsInt(), null, null, "", false));
                }
                pools.put(json.get("rarity").getAsString(), entries);
            }
        }
        for (var base : pools.values()) {
            var merged = data.metalPool(base, pools);
            var mana = merged.stream().filter(entry -> entry.id().equals("avarice:mana_steel_ingot")).findFirst().orElseThrow();
            var elixrite = merged.stream().filter(entry -> entry.id().equals("avarice:elixrite_ingot")).findFirst().orElseThrow();
            assertEquals(10, mana.weight() * data.itemWeight(mana.id(), 1) / (elixrite.weight() * data.itemWeight(elixrite.id(), 1)), .0001);
            assertEquals(merged.size(), merged.stream().map(entry -> entry.type() + entry.id()).distinct().count());
        }
    }
    @Test void earlyFloorsCapMetalsAndDelayAstriteAbundance() throws Exception {
        var data = LootProgression.parse(JsonParser.parseString(Files.readString(Path.of(System.getProperty("avarice.projectDir"), "src/main/resources/data/avarice/runic/loot_progression.json"))).getAsJsonObject());
        for (int floor = 1; floor <= 10; floor++) {
            for (String material : java.util.List.of("lunarium", "ignium", "iridium", "mythril", "arcanium", "prismatic_steel")) assertEquals(0, data.weight(material, floor));
            assertEquals(0, data.itemWeight("avarice:iridium_ingot", floor));
        }
        assertTrue(data.weight("astrite", 7) < data.weight("astrite", 8));
        assertEquals(0, data.itemWeight("avarice:prismatic_core", 1));
        assertTrue(data.quantity(10) > data.quantity(1));
        assertTrue(data.quality(10) > data.quality(1));
        var random = net.minecraft.util.RandomSource.create(18);
        for (int i = 0; i < 1000; i++) assertTrue(java.util.List.of("mana_steel", "elixrite", "astrite").contains(data.weaponMaterial(1, random)));
    }
    @Test void oldMarkersDefaultToTwentyFiveAndRejectInvalidChance() {
        var gson = new com.google.gson.Gson();
        var marker = new com.revilodev.avarice.room.RoomMarker(com.revilodev.avarice.room.RoomMarkerType.LOOT_SPAWN, 0, 0, 0, "north", "", "", 1, 1);
        var json = gson.toJsonTree(marker).getAsJsonObject();
        json.remove("spawnPercent");
        assertEquals(25, gson.fromJson(json, com.revilodev.avarice.room.RoomMarker.class).spawnPercent());
        json.addProperty("spawnPercent", 101);
        assertThrows(RuntimeException.class, () -> gson.fromJson(json, com.revilodev.avarice.room.RoomMarker.class));
    }
}

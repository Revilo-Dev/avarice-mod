package com.revilodev.avarice.loot;

import static org.junit.jupiter.api.Assertions.*;
import com.google.gson.JsonParser;
import java.nio.file.*;
import org.junit.jupiter.api.Test;

final class LootProgressionTest {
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

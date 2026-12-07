package com.revilodev.avarice.world;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

class AvariceDimensionDefinitionTest {
    @Test
    void dimensionsUseTheirAssignedTypes() {
        assertEquals("avarice:abyss", resource("data/avarice/dimension/abyss.json").get("type").getAsString());
        assertEquals("avarice:void", resource("data/avarice/dimension/dungeon.json").get("type").getAsString());
    }

    @Test
    void voidTypeUsesTheAbyssSkybox() {
        JsonObject type = resource("data/avarice/dimension_type/void.json");
        assertFalse(type.get("has_ender_dragon_fight").getAsBoolean());
        var abyss = resource("data/avarice/dimension_type/abyss.json");
        assertEquals(abyss.getAsJsonObject("attributes").get("neoforge:custom_skybox"),
                type.getAsJsonObject("attributes").get("neoforge:custom_skybox"));
        assertEquals("avarice:abyss", type.getAsJsonObject("attributes").get("neoforge:custom_skybox").getAsString());
    }

    @Test
    void galleryPresetHasABuildingSurface() {
        var overworld = resource("data/avarice/worldgen/world_preset/structure_world.json")
                .getAsJsonObject("dimensions").getAsJsonObject("minecraft:overworld");
        assertEquals("avarice:structure_world", overworld.get("type").getAsString());
        var generator = overworld.getAsJsonObject("generator");
        assertEquals("minecraft:flat", generator.get("type").getAsString());
        var layers = generator.getAsJsonObject("settings").getAsJsonArray("layers");
        assertEquals("minecraft:grass_block", layers.get(layers.size() - 1).getAsJsonObject().get("block").getAsString());
    }

    @Test
    void galleryPresetIncludesTheRuntimeDungeon() {
        var dimensions = resource("data/avarice/worldgen/world_preset/structure_world.json").getAsJsonObject("dimensions");
        assertEquals(resource("data/avarice/dimension/dungeon.json"), dimensions.getAsJsonObject("avarice:dungeon"));
    }

    private static JsonObject resource(String path) {
        try (var input = AvariceDimensionDefinitionTest.class.getClassLoader().getResourceAsStream(path)) {
            if (input == null) throw new IllegalStateException("missing test resource " + path);
            return JsonParser.parseReader(new InputStreamReader(input, StandardCharsets.UTF_8)).getAsJsonObject();
        } catch (java.io.IOException exception) {
            throw new IllegalStateException("failed to read test resource " + path, exception);
        }
    }
}

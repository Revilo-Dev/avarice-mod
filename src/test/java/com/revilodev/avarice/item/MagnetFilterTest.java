package com.revilodev.avarice.item;

import com.google.gson.JsonParser;
import com.revilodev.avarice.loot.LootRarity;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.Set;
import net.minecraft.nbt.CompoundTag;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class MagnetFilterTest {
    @Test void missingAndInvalidSavedFiltersDefaultToCommon() {
        var data = new CompoundTag();
        assertEquals(new MagnetFilter(LootRarity.COMMON, false), MagnetFilter.parse(data));
        data.putString("minimum", "removed_rarity");
        data.putBoolean("ignore_junk", true);
        assertEquals(new MagnetFilter(LootRarity.COMMON, true), MagnetFilter.parse(data));
        data.putString("minimum", "LEGENDARY");
        assertEquals(new MagnetFilter(LootRarity.LEGENDARY, true), MagnetFilter.parse(data));
    }

    @Test void rarityThresholdAndJunkExclusionApplyTogether() {
        for (var minimum : LootRarity.values()) {
            for (var rarity : LootRarity.values()) {
                boolean above = rarity.ordinal() >= minimum.ordinal();
                assertEquals(above, new MagnetFilter(minimum, false).accepts(rarity, true));
                assertEquals(above, new MagnetFilter(minimum, true).accepts(rarity, false));
                assertFalse(new MagnetFilter(minimum, true).accepts(rarity, true));
            }
        }
    }

    @Test void cyclingWrapsAndKeepsTheJunkPreference() {
        var filter = new MagnetFilter(LootRarity.COMMON, true);
        for (var rarity : LootRarity.values()) {
            assertEquals(rarity, filter.minimum());
            assertTrue(filter.ignoreJunk());
            filter = filter.next();
        }
        assertEquals(LootRarity.COMMON, filter.minimum());
        assertEquals(new MagnetFilter(LootRarity.COMMON, false), filter.toggleJunk());
    }

    @Test void junkCategoryContainsTheRequestedItems() throws Exception {
        var root = Path.of(System.getProperty("avarice.projectDir"), "src/main/resources/data/avarice/tags/item");
        var values = JsonParser.parseString(Files.readString(root.resolve("junk.json"))).getAsJsonObject().getAsJsonArray("values");
        Set<String> ids = new HashSet<>();
        values.forEach(value -> ids.add(value.getAsString()));
        assertTrue(ids.containsAll(Set.of("minecraft:bone", "minecraft:rotten_flesh", "avarice:shattered_bones",
                "minecraft:stone_bricks", "avarice:stone_brick", "minecraft:dirt", "avarice:dirt_clump",
                "avarice:grimstone_chunk", "avarice:moss_clump", "avarice:rusty_coin")));
        var magnet = JsonParser.parseString(Files.readString(root.resolve("magnet_junk.json"))).getAsJsonObject();
        assertEquals("#avarice:junk", magnet.getAsJsonArray("values").get(0).getAsString());
    }
}

package com.revilodev.avarice.loot;

import net.minecraft.resources.Identifier;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class VanillaRarityTest {
    @Test void vanillaMaterialsHaveConsistentRarities() {
        for (String item : new String[]{"gold_nugget", "gold_block", "golden_sword", "golden_apple", "raw_gold_block", "nether_gold_ore", "deepslate_gold_ore", "blaze_rod", "breeze_rod"})
            assertEquals(LootRarity.UNCOMMON, LootRarity.vanilla(Identifier.withDefaultNamespace(item)), item);
        for (String item : new String[]{"diamond", "diamond_sword", "diamond_helmet", "diamond_block", "diamond_ore", "deepslate_diamond_ore", "echo_shard", "netherite_ingot", "netherite_scrap"})
            assertEquals(LootRarity.RARE, LootRarity.vanilla(Identifier.withDefaultNamespace(item)), item);
        for (String item : new String[]{"dirt", "bone", "iron_ingot", "emerald", "nether_star", "enchanted_book", "gold_ingot", "raw_gold", "string", "coal", "quartz", "amethyst_shard", "lapis_lazuli", "copper_ingot", "raw_copper", "raw_iron", "ink_sac", "clay_ball"})
            assertEquals(LootRarity.COMMON, LootRarity.vanilla(Identifier.withDefaultNamespace(item)), item);
        assertNull(LootRarity.vanilla(Identifier.parse("avarice:prismatic_diamond")));
    }
}

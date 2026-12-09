package com.revilodev.avarice.registry;

import com.revilodev.avarice.Avarice;
import com.revilodev.avarice.item.PaxelTier;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;

public final class PaxelTiers {
    public static final PaxelTier MANA_STEEL = tier(BlockTags.INCORRECT_FOR_IRON_TOOL, 250, 5.70F, 2.0F, 14, "mana_steel");
    public static final PaxelTier ELIXRITE = tier(BlockTags.INCORRECT_FOR_DIAMOND_TOOL, 1561, 7.60F, 3.0F, 10, "elixrite");
    public static final PaxelTier ASTRITE = tier(BlockTags.INCORRECT_FOR_DIAMOND_TOOL, 1561, 8.00F, 3.0F, 10, "astrite");
    public static final PaxelTier LUNARIUM = tier(BlockTags.INCORRECT_FOR_NETHERITE_TOOL, 2031, 9.00F, 4.0F, 15, "lunarium");
    public static final PaxelTier IGNITE = tier(BlockTags.INCORRECT_FOR_NETHERITE_TOOL, 2234, 9.45F, 4.5F, 17, "ignium");
    public static final PaxelTier IRIDIUM = tier(BlockTags.INCORRECT_FOR_NETHERITE_TOOL, 2437, 9.90F, 5.0F, 19, "iridium");
    public static final PaxelTier MYTHRIL = tier(BlockTags.INCORRECT_FOR_NETHERITE_TOOL, 2640, 10.35F, 5.5F, 21, "mythril");
    public static final PaxelTier ARCANIUM = tier(BlockTags.INCORRECT_FOR_NETHERITE_TOOL, 2945, 10.98F, 6.0F, 23, "arcanium");
    public static final PaxelTier PRISMATIC_STEEL = tier(BlockTags.INCORRECT_FOR_NETHERITE_TOOL, 3351, 11.70F, 7.0F, 27, "prismatic_steel");

    private static PaxelTier tier(TagKey<Block> incorrectBlocks, int durability, float speed, float attackDamageBonus, int enchantmentValue, String repairName) {
        return new PaxelTier(incorrectBlocks, durability, speed, attackDamageBonus, enchantmentValue, repairTag(repairName));
    }

    private static TagKey<Item> repairTag(String name) {
        return TagKey.create(Registries.ITEM, Identifier.fromNamespaceAndPath(Avarice.MODID, "repairs/" + name));
    }

    private PaxelTiers() {
    }
}

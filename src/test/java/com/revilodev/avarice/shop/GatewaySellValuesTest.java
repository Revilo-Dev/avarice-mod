package com.revilodev.avarice.shop;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Rarity;
import org.junit.jupiter.api.Test;

final class GatewaySellValuesTest {
    @Test
    void valuesArePerItemAndUnlistedItemsAreNotSellable() {
        assertEquals(2, GatewaySellValues.unitValue(Identifier.parse("minecraft:rotten_flesh")));
        assertEquals(0, GatewaySellValues.unitValue(Identifier.parse("minecraft:gold_ingot")));
    }

    @Test
    void buyPriceUsesMinecraftItemRarity() {
        assertEquals(5, GatewaySellValues.buyPrice(2, Rarity.COMMON));
        assertEquals(15, GatewaySellValues.buyPrice(6, Rarity.COMMON));
        assertEquals(36, GatewaySellValues.buyPrice(4, Rarity.EPIC));
    }
}

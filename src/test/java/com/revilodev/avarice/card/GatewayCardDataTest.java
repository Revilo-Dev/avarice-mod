package com.revilodev.avarice.card;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

final class GatewayCardDataTest {
    @Test
    void cardTypesExposeStableModelDataAndBounds() {
        assertEquals(1, CardType.STAT.modelData());
        assertEquals(13, CardType.LOADOUT.modelData());
        assertTrue(CardType.DAMAGE.minValue() < CardType.DAMAGE.maxValue());
    }

    @Test
    void loadoutCardsKeepFixedValue() {
        assertEquals(1.0D, CardType.LOADOUT.minValue());
        assertEquals(3.0D, BoosterRarity.LEGENDARY.maxMultiplier());
    }
}

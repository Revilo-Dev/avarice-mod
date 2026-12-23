package com.revilodev.avarice.workshop;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class PricesTest {
    @Test void pricesScaleWithMetalRarityAndAppliedUpgradeCount() {
        assertEquals(1000, Prices.amount(1000, 1, 1, 1));
        assertEquals(10000, Prices.amount(10000, 1, 1, 1));
        assertEquals(12000, Prices.amount(1000, 2, 3, 2));
        assertTrue(Prices.amount(1000, 3, 3, 2) > Prices.amount(1000, 2, 3, 2));
        assertTrue(Prices.amount(1000, 2, 4, 2) > Prices.amount(1000, 2, 3, 2));
        assertTrue(Prices.amount(1000, 2, 3, 3) > Prices.amount(1000, 2, 3, 2));
    }
    @Test void invalidOrOverflowingPricesAreRejected() {
        assertThrows(IllegalArgumentException.class, () -> Prices.amount(0, 1, 1, 1));
        assertThrows(IllegalArgumentException.class, () -> Prices.amount(1000, 1, 0, 1));
        assertThrows(ArithmeticException.class, () -> Prices.amount(Long.MAX_VALUE, 2, 2, 2));
    }
}

package com.revilodev.avarice.inventory;

import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.Test;

final class TrashValueTest {
    @Test void startsAtZeroAndUnlocksTenPointSteps() {
        for (int tier = 0; tier <= 5; tier++) assertEquals(10 * tier, TrashValue.percent(tier));
        assertEquals(0, TrashValue.percent(-1));
        assertEquals(50, TrashValue.percent(100));
    }
    @Test void roundsDownWithoutOverflow() {
        assertEquals(0, TrashValue.payout(100, 0));
        assertEquals(10, TrashValue.payout(100, 1));
        assertEquals(50, TrashValue.payout(100, 5));
        assertEquals(1, TrashValue.payout(2, 5));
        assertEquals(0, TrashValue.payout(-1, 7));
        assertEquals(new java.math.BigInteger(Long.toString(Long.MAX_VALUE)).multiply(java.math.BigInteger.valueOf(50)).divide(java.math.BigInteger.valueOf(100)).longValueExact(), TrashValue.payout(Long.MAX_VALUE, 7));
    }
}

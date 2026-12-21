package com.revilodev.avarice.inventory;

import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.Test;

final class TrashValueTest {
    @Test void progressesInFivePointStepsAndCapsAtFortyFivePercent() {
        for (int tier = 0; tier <= 7; tier++) assertEquals(10 + 5 * tier, TrashValue.percent(tier));
        assertEquals(10, TrashValue.percent(-1));
        assertEquals(45, TrashValue.percent(100));
    }
    @Test void roundsDownWithoutOverflow() {
        assertEquals(10, TrashValue.payout(100, 0));
        assertEquals(15, TrashValue.payout(100, 1));
        assertEquals(45, TrashValue.payout(100, 7));
        assertEquals(0, TrashValue.payout(2, 7));
        assertEquals(0, TrashValue.payout(-1, 7));
        assertEquals(new java.math.BigInteger(Long.toString(Long.MAX_VALUE)).multiply(java.math.BigInteger.valueOf(45)).divide(java.math.BigInteger.valueOf(100)).longValueExact(), TrashValue.payout(Long.MAX_VALUE, 7));
    }
}

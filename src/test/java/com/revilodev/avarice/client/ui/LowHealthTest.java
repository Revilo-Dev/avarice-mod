package com.revilodev.avarice.client.ui;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class LowHealthTest {
    @Test
    void thresholdUsesMaximumHealthAndExcludesDeath() {
        assertTrue(LowHealth.belowThreshold(1.9F, 20));
        assertFalse(LowHealth.belowThreshold(2, 20));
        assertTrue(LowHealth.belowThreshold(3, 40));
        assertFalse(LowHealth.belowThreshold(4, 40));
        assertFalse(LowHealth.belowThreshold(0, 20));
        assertFalse(LowHealth.belowThreshold(1, 0));
    }

    @Test
    void pulseReturnsToRestAndNeverExceedsFivePercentExpansion() {
        assertEquals(0, LowHealth.pulse(0));
        assertEquals(1, LowHealth.pulse(5));
        assertEquals(0, LowHealth.pulse(20));
        for (float ticks = 0; ticks < 100; ticks += .125F) {
            float scale = 1 + .05F * LowHealth.pulse(ticks);
            assertTrue(scale >= 1 && scale <= 1.05F);
            assertEquals(LowHealth.pulse(ticks), LowHealth.pulse(ticks + 20), .00001F);
        }
    }
}

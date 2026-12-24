package com.revilodev.avarice.workshop;

import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class AttendantsTest {
    @Test void wanderingStaysWithinTheHomeRadiusAndNearbyFloorHeight() {
        var home = new BlockPos(100, 64, -50);
        assertTrue(Attendants.inside(home, 100.5, 64, -49.5));
        assertTrue(Attendants.inside(home, 104.5, 64, -49.5));
        assertFalse(Attendants.inside(home, 104.6, 64, -49.5));
        assertFalse(Attendants.inside(home, 103.5, 64, -46.5));
        assertFalse(Attendants.inside(home, 100.5, 67, -49.5));
    }
    @Test void theModeControlCyclesThroughAllThreeStates() {
        assertEquals(StationBlock.Mode.STATIONARY, StationBlock.Mode.WANDER.next());
        assertEquals(StationBlock.Mode.OFF, StationBlock.Mode.STATIONARY.next());
        assertEquals(StationBlock.Mode.WANDER, StationBlock.Mode.OFF.next());
    }
}

package com.revilodev.avarice.client.ui;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class LevelBarTest {
    @Test void levelUpCompletesTheOldBarThenFillsTheNewLevel() {
        var bar = new LevelBar();
        assertEquals(.8F, bar.update(1, .8F, 0).fill());
        float highest = 0;
        boolean rolled = false;
        for (int frame = 0; frame < 120; frame++) {
            var value = bar.update(2, .2F, 1.0 / 60);
            highest = Math.max(highest, value.fill());
            if (highest == 1 && value.fill() < .1) rolled = true;
            assertTrue(value.fill() >= 0 && value.fill() <= 1);
        }
        assertEquals(1, highest);
        assertTrue(rolled);
        assertEquals(.2F, bar.update(2, .2F, .1).fill(), .002);
    }
    @Test void newPlayersAndLevelResetsDoNotAnimateFromAnOldLevel() {
        var bar = new LevelBar();
        assertEquals(.6F, bar.update(40, .6F, 0).fill());
        assertEquals(.1F, bar.update(1, .1F, 0).fill());
        assertEquals(0, bar.update(1, Float.NaN, .1).flash());
    }
    @Test void resourceBarsReachBothEndsAndClampTheirInputs() {
        assertEquals(79, LevelBar.pixels(1, 79));
        assertEquals(79, LevelBar.pixels(1.2F, 79));
        assertEquals(0, LevelBar.pixels(-.5F, 79));
        assertEquals(0, LevelBar.pixels(Float.NaN, 79));
        assertEquals(40, LevelBar.pixels(.5F, 79));
    }
}

package com.revilodev.avarice.client.ui;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class LevelBarTest {
    @Test void levelUpDrainsInPixelsAndTheBufferFollowsOneSecondLater() {
        var bar = new LevelBar();
        bar.update(1, .8F, 0);
        var first = bar.update(2, .2F, 1.0 / 60);
        assertEquals(83, LevelBar.pixels(first.fill(), 84));
        assertEquals(84, LevelBar.pixels(first.buffer(), 84));
        for (int i = 0; i < 30; i++) {
            var frame = bar.update(2, .2F, 1.0 / 60);
            assertEquals(84, LevelBar.pixels(frame.buffer(), 84));
        }
        boolean empty = false;
        for (int i = 0; i < 180; i++) {
            var frame = bar.update(2, .2F, 1.0 / 60);
            if (frame.fill() == 0) empty = true;
            assertTrue(frame.buffer() >= frame.fill());
        }
        assertTrue(empty);
        assertEquals(17, LevelBar.pixels(bar.update(2, .2F, 0).fill(), 84));
    }
    @Test void soulLossMovesOnePixelAndDoesNotRestartTheDelayEveryFrame() {
        var bar = new PixelBar();
        bar.update(1, 0);
        var first = bar.update(.5F, 1.0 / 60);
        assertEquals(83, first.fill());
        assertEquals(84, first.buffer());
        for (int i = 0; i < 180; i++) bar.update(.5F, 1.0 / 60);
        var settled = bar.update(.5F, 0);
        assertEquals(42, settled.fill());
        assertEquals(42, settled.buffer());
        assertEquals(84, bar.update(1, 0).fill());
    }
    @Test void newPlayersAndLevelResetsDoNotAnimateFromAnOldLevel() {
        var bar = new LevelBar();
        assertEquals(50, LevelBar.pixels(bar.update(40, .6F, 0).fill(), 84));
        assertEquals(8, LevelBar.pixels(bar.update(1, .1F, 0).fill(), 84));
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

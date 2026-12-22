package com.revilodev.avarice.client.ui;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class CardLayoutTest {
    @Test void handAndDeckStaySeparateAcrossGuiScales() {
        for (int[] size : new int[][]{{320, 240}, {640, 360}, {960, 540}, {1920, 1080}}) {
            var layout = CardLayout.of(size[0], size[1]);
            assertTrue(layout.handY() >= 0);
            assertTrue(layout.handY() + layout.cardHeight() < layout.panelY());
            assertTrue(layout.panelY() + 24 + layout.cardHeight() < size[1] - 26);
            int count = layout.visible();
            float left = layout.x(0, count, size[0]);
            float right = layout.x(count - 1, count, size[0]) + layout.cardWidth();
            assertTrue(left >= 0 && right <= size[0]);
            assertEquals(size[0], left + right, .01);
        }
    }
}

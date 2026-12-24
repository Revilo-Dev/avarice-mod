package com.revilodev.avarice.client.ui;

import java.util.UUID;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class CoinCountTest {
    @Test void countsUpAndResetsOnSpendingOrPlayerChange() {
        var count = new CoinCount();
        var player = UUID.randomUUID();
        assertEquals(0, count.value(player, 0, 0));
        assertEquals(0, count.value(player, 100, 1));
        long halfway = count.value(player, 100, 325_000_001L);
        assertTrue(halfway > 0 && halfway < 100);
        assertEquals(100, count.value(player, 100, 650_000_001L));
        assertEquals(20, count.value(player, 20, 650_000_002L));
        assertEquals(500, count.value(UUID.randomUUID(), 500, 650_000_003L));
    }
    @Test void newPickupsContinueFromTheDisplayedAmount() {
        var count = new CoinCount(); var player = UUID.randomUUID();
        count.value(player, 0, 0);
        count.value(player, 100, 1);
        long before = count.value(player, 100, 200_000_001L);
        assertEquals(before, count.value(player, 200, 200_000_001L));
        assertEquals(200, count.value(player, 200, 850_000_001L));
    }
}

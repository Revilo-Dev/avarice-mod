package com.revilodev.avarice.currency;

import com.mojang.serialization.JsonOps;
import com.revilodev.avarice.persistence.PlayerDataStore;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class RunCoinsTest {
    @Test void entryLocksSavingsAndSuccessfulExitExtractsOnlyTheRunBalanceOnce() {
        var store = new PlayerDataStore(); var player = UUID.randomUUID(); var run = UUID.randomUUID();
        store.setCoins(player, 12000);
        store.beginCoins(player, run);
        assertEquals(0, store.coins(player));
        assertEquals(12000, store.getOrCreate(player).coins());
        store.setCoins(player, 1700);
        store.beginCoins(player, run);
        assertEquals(1700, store.coins(player));
        store.finishCoins(player, true);
        store.finishCoins(player, true);
        assertEquals(13700, store.coins(player));
        assertTrue(store.coinRun(player).isEmpty());
    }
    @Test void DeathOrBailingForfeitsRunCoinsAndReentryStartsEmpty() {
        var store = new PlayerDataStore(); var player = UUID.randomUUID(); var run = UUID.randomUUID();
        store.setCoins(player, 9000); store.beginCoins(player, run); store.setCoins(player, 800);
        store.finishCoins(player, false);
        assertEquals(9000, store.coins(player));
        store.beginCoins(player, run);
        assertEquals(0, store.coins(player));
    }
    @Test void walletAndProtectedSavingsSurviveSavingTogether() {
        var store = new PlayerDataStore(); var player = UUID.randomUUID(); var run = UUID.randomUUID();
        store.setCoins(player, 20000); store.beginCoins(player, run); store.setCoins(player, 500);
        var copy = PlayerDataStore.CODEC.parse(JsonOps.INSTANCE, PlayerDataStore.CODEC.encodeStart(JsonOps.INSTANCE, store).getOrThrow()).getOrThrow();
        assertEquals(run, copy.coinRun(player).orElseThrow());
        assertEquals(500, copy.coins(player));
        assertEquals(20000, copy.getOrCreate(player).coins());
        copy.finishCoins(player, true);
        assertEquals(20500, copy.coins(player));
    }
}

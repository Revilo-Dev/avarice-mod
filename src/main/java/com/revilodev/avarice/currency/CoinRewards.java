package com.revilodev.avarice.currency;

import com.revilodev.avarice.dungeon.DungeonRunManager;
import com.revilodev.avarice.world.AvariceDimensions;
import net.minecraft.server.level.ServerPlayer;

public final class CoinRewards {
    public static final int BASE_PILE_VALUE = 25;
    public static final int MAX_VISUAL_COINS = 256;

    private CoinRewards() { }

    public static int pileValue(ServerPlayer player) {
        int floor = DungeonRunManager.get(player.level().getServer()).findActiveRun(player.getUUID())
                .map(run -> run.currentFloor()).orElse(1);
        return pileValue(floor, 1.0D);
    }

    public static int pileValue(int floor, double modifierMultiplier) {
        if (floor < 1 || !Double.isFinite(modifierMultiplier) || modifierMultiplier < 0.0D) {
            throw new IllegalArgumentException("Invalid coin reward scaling");
        }
        return Math.max(1, (int) Math.round(BASE_PILE_VALUE * Math.pow(1.10D, floor - 1) * modifierMultiplier));
    }

    public static int visualCount(int value) {
        return Math.min(MAX_VISUAL_COINS, Math.max(4, value / 2));
    }
}

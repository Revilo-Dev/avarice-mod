package com.revilodev.avarice.client.ui;

import java.util.UUID;

final class CoinCount {
    private UUID player;
    private long start, target, since;
    long value(UUID id, long amount, long now) {
        if (!id.equals(player) || amount < target) {
            player = id; start = target = amount; since = now;
        } else if (amount != target) {
            start = current(now); target = amount; since = now;
        }
        return current(now);
    }
    private long current(long now) {
        double progress = Math.clamp((now - since) / 650_000_000D, 0, 1);
        return progress >= 1 ? target : start + (long)((target - start) * (1 - Math.pow(1 - progress, 3)));
    }
}

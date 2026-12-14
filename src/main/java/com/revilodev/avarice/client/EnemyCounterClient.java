package com.revilodev.avarice.client;

import com.revilodev.avarice.network.EnemyCounterPayload;

public final class EnemyCounterClient {
    private static boolean visible;
    private static int remaining;

    private EnemyCounterClient() { }

    public static void apply(EnemyCounterPayload payload) {
        remaining = Math.max(0, payload.remaining());
        visible = payload.visible() && remaining > 0;
    }

    public static boolean visible() { return visible; }
    public static int remaining() { return remaining; }
}

package com.revilodev.avarice.client;

import com.revilodev.avarice.network.DungeonModifiersPayload;
import java.util.List;

public final class DungeonModifiersClient {
    private static boolean active;
    private static int capacity;
    private static List<Integer> cardCounts = List.of();

    private DungeonModifiersClient() { }

    public static void apply(DungeonModifiersPayload payload) {
        active = payload.active();
        capacity = payload.capacity();
        cardCounts = List.copyOf(payload.cardCounts());
    }

    public static boolean active() { return active; }
    public static int capacity() { return capacity; }
    public static List<Integer> cardCounts() { return cardCounts; }
}

package com.revilodev.avarice.client;

public final class KeysClient {
    private static int count;
    private static boolean active;
    private KeysClient() { }
    public static void apply(com.revilodev.avarice.network.KeysPayload payload) { active = payload.active(); count = payload.count(); }
    public static int count() { return count; }
    public static boolean active() { return active; }
}

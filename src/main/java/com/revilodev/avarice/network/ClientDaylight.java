package com.revilodev.avarice.network;

public final class ClientDaylight {
    private static DaylightPayload current = DaylightPayload.DARK;

    private ClientDaylight() { }

    public static DaylightPayload current() { return current; }
    public static void apply(DaylightPayload payload) { current = payload; }
}

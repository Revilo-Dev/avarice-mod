package com.revilodev.avarice.client;

import com.revilodev.avarice.network.PartyHudPayload;
import java.util.List;

public final class PartyHudClient {
    private static String partyName = "";
    private static List<String> members = List.of();

    private PartyHudClient() { }

    public static void apply(PartyHudPayload payload) {
        partyName = payload.partyName();
        members = List.copyOf(payload.members());
    }

    public static String partyName() { return partyName; }
    public static List<String> members() { return members; }
}

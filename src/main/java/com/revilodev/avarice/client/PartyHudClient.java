package com.revilodev.avarice.client;

import com.revilodev.avarice.network.PartyHudPayload;
import java.util.List;

public final class PartyHudClient {
    private static String partyName = "";
    private static List<PartyHudPayload.Member> members = List.of();

    private PartyHudClient() { }

    public static void clear() { partyName = ""; members = List.of(); }

    public static void apply(PartyHudPayload payload) {
        partyName = payload.partyName();
        members = List.copyOf(payload.members());
    }

    public static String partyName() { return partyName; }
    public static List<PartyHudPayload.Member> members() { return members; }
}

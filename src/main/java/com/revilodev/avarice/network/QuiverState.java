package com.revilodev.avarice.network;

import com.revilodev.avarice.combat.Quiver;
import com.revilodev.avarice.combat.RangedBalance;

import java.util.List;

public final class QuiverState {
    private static List<Quiver.Arrow> arrows = List.of();
    private static RangedBalance.Values balance = new RangedBalance.Values(3, 2);

    private QuiverState() {}

    public static List<Quiver.Arrow> arrows() {
        return arrows;
    }

    public static RangedBalance.Values balance() {
        return balance;
    }

    public static void apply(QuiverPayload payload) {
        arrows = payload.arrows();
        balance = payload.balance();
    }

    public static void clear() {
        arrows = List.of();
        balance = new RangedBalance.Values(3, 2);
    }
}

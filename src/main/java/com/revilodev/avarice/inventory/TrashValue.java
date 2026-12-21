package com.revilodev.avarice.inventory;

public final class TrashValue {
    private TrashValue() { }
    public static int percent(int upgrades) { return 10 + Math.clamp(upgrades, 0, 7) * 5; }
    public static long payout(long value, int upgrades) {
        if (value <= 0) return 0;
        int percent = percent(upgrades);
        return value / 100 * percent + value % 100 * percent / 100;
    }
}

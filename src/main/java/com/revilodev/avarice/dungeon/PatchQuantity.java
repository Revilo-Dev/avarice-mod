package com.revilodev.avarice.dungeon;

import net.minecraft.util.RandomSource;

public final class PatchQuantity {
    public static final int BASE_MIN = 3;
    public static final int BASE_MAX = 8;

    private PatchQuantity() { }

    public static int roll(RandomSource random, int floor, double modifierMultiplier) {
        if (floor < 1 || !Double.isFinite(modifierMultiplier) || modifierMultiplier < 0.0D) {
            throw new IllegalArgumentException("Invalid patch scaling");
        }
        int base = BASE_MIN + random.nextInt(BASE_MAX - BASE_MIN + 1);
        return Math.clamp((int) Math.round(base * Math.pow(1.08D, floor - 1) * modifierMultiplier), 1, 256);
    }
}

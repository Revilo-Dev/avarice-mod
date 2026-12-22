package com.revilodev.avarice.client.ui;

public final class LevelBar {
    public record Frame(float fill, float flash) { }
    private int level = -1;
    private int pending;
    private float fill;
    private float flash;
    private double hold;

    public Frame update(int currentLevel, float progress, double elapsed) {
        float target = Float.isFinite(progress) ? Math.clamp(progress, 0, 1) : 0;
        double delta = Double.isFinite(elapsed) ? Math.clamp(elapsed, 0, .1) : 0;
        if (level < 0 || currentLevel < level) {
            fill = target;
            pending = 0;
            hold = 0;
            flash = 0;
        } else if (currentLevel > level) {
            pending = Math.min(4, pending + currentLevel - level);
            flash = 1;
        }
        level = currentLevel;
        flash = Math.max(0, flash - (float)delta * 2);
        if (pending > 0) {
            fill = Math.min(1, fill + (float)delta * 3.5F);
            if (fill == 1) {
                hold += delta;
                if (hold >= .12) { pending--; fill = 0; hold = 0; flash = 1; }
            }
        } else {
            fill += (target - fill) * (float)(1 - Math.exp(-delta * 10));
            if (Math.abs(fill - target) < .002) fill = target;
        }
        return new Frame(fill, flash);
    }
    public static int pixels(float progress, int width) {
        return Math.clamp(Math.round((Float.isFinite(progress) ? Math.clamp(progress, 0, 1) : 0) * width), 0, width);
    }
}

package com.revilodev.avarice.client.ui;

public final class LevelBar {
    public record Frame(float fill, float flash, float buffer) { }
    private final PixelBar bar = new PixelBar();
    private int level = -1;
    private boolean draining;
    public Frame update(int currentLevel, float progress, double elapsed) {
        if (level < 0 || currentLevel < level) { bar.reset(progress); draining = false; }
        else if (currentLevel > level) { bar.reset(1); draining = true; }
        level = currentLevel;
        var frame = bar.update(draining ? 0 : progress, elapsed);
        if (draining && frame.buffer() == 0) draining = false;
        return new Frame(frame.fill() / 84F, 0, frame.buffer() / 84F);
    }
    public static int pixels(float progress, int width) {
        return Math.clamp(Math.round((Float.isFinite(progress) ? Math.clamp(progress, 0, 1) : 0) * width), 0, width);
    }
}

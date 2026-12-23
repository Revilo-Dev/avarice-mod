package com.revilodev.avarice.client.ui;

public final class PixelBar {
    public record Frame(int fill, int buffer) { }
    private int fill = -1, buffer, target;
    private double delay, steps, bufferSteps;
    public void reset(float progress) {
        fill = buffer = target = LevelBar.pixels(progress, 84);
        delay = steps = bufferSteps = 0;
    }
    public Frame update(float progress, double elapsed) {
        int next = LevelBar.pixels(progress, 84);
        double delta = Double.isFinite(elapsed) ? Math.clamp(elapsed, 0, .25) : 0;
        if (fill < 0) reset(progress);
        if (next < target) { delay = 1; bufferSteps = 0; }
        target = next;
        if (fill < target) fill = target;
        if (buffer < fill) buffer = fill;
        steps += delta * 60;
        int pixels = (int)steps;
        steps -= pixels;
        fill = Math.max(target, fill - pixels);
        double active = Math.max(0, delta - delay);
        delay = Math.max(0, delay - delta);
        bufferSteps += active * 60;
        int trailing = (int)bufferSteps;
        bufferSteps -= trailing;
        buffer = Math.max(fill, buffer - trailing);
        return new Frame(fill, buffer);
    }
}

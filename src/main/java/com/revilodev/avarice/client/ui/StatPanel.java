package com.revilodev.avarice.client.ui;

import com.revilodev.avarice.combat.BuildStats;
import com.revilodev.avarice.network.QuiverState;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

import java.util.*;

public final class StatPanel {
    public static final int X = 100, Y = -1, WIDTH = 66, HEIGHT = 67;
    private final Map<String, Float> hover = new HashMap<>();
    private double scroll, target;
    private long lastFrame = System.nanoTime(), nextRead;
    private BuildStats.Build build;
    private BuildStats.Row hovered;

    public void render(GuiGraphicsExtractor graphics, int left, int top, int mouseX, int mouseY) {
        var mc = Minecraft.getInstance();
        if (mc.player == null) return;
        long now = System.nanoTime();
        double dt = Math.min(.1, (now - lastFrame) / 1e9);
        lastFrame = now;
        if (build == null || now >= nextRead) {
            build = BuildStats.read(mc.player, QuiverState.balance());
            nextRead = now + 100_000_000L;
        }
        float blend = (float) (1 - Math.exp(-dt * 18));
        int x = left + X, y = top + Y;
        hovered = null;
        graphics.enableScissor(x, y, x + WIDTH, y + HEIGHT);
        for (int i = 0; i < 4; i++) {
            var row = build.summary().get(i);
            int cx = x + 8 + i * 16;
            boolean over = inside(mouseX, mouseY, cx - 8, y, 16, 23);
            float scale = animate("summary_" + i, over, blend);
            graphics.pose().pushMatrix();
            graphics.pose().translate(cx, y + 7);
            graphics.pose().scale(scale);
            icon(graphics, row.id(), -6, -6, 12);
            graphics.pose().popMatrix();
            text(graphics, BuildStats.number(row.value()), cx, y + 15, .5F, true);
            if (over) hovered = row;
        }
        text(graphics, "Build: " + build.type(), x + WIDTH / 2, y + 25, .5F, true);
        int viewportY = y + 33, viewportHeight = HEIGHT - 33;
        target = Math.clamp(target, 0, Math.max(0, build.rows().size() * 9 - viewportHeight));
        scroll += (target - scroll) * blend;
        graphics.enableScissor(x, viewportY, x + WIDTH, y + HEIGHT);
        for (int i = 0; i < build.rows().size(); i++) {
            var row = build.rows().get(i);
            int rowY = viewportY + i * 9 - (int) scroll;
            if (rowY + 9 < viewportY || rowY >= y + HEIGHT) continue;
            graphics.fill(x, rowY, x + WIDTH, rowY + 9, i % 2 == 0 ? 0x0DFFFFFF : 0x0D000000);
            boolean over =
                    inside(mouseX, mouseY, x, rowY, WIDTH, 9)
                            && mouseY >= viewportY
                            && mouseY < y + HEIGHT;
            float scale = animate(row.id(), over, blend);
            graphics.pose().pushMatrix();
            graphics.pose().translate(x + WIDTH / 2F, rowY + 4.5F);
            graphics.pose().scale(scale);
            graphics.pose().translate(-WIDTH / 2F, -4.5F);
            String value = row.formatted();
            float fontScale = .5F;
            int valueWidth = (int) (mc.font.width(value) * fontScale);
            String label =
                    mc.font.plainSubstrByWidth(
                            row.label(), Math.max(0, (int) ((WIDTH - valueWidth - 7) / fontScale)));
            text(graphics, label, 2, 2, fontScale, false);
            text(graphics, value, WIDTH - valueWidth - 2, 2, fontScale, false);
            graphics.pose().popMatrix();
            if (over) hovered = row;
        }
        graphics.disableScissor();
        graphics.disableScissor();
        if (target > 0 || build.rows().size() * 9 > viewportHeight) {
            int max = Math.max(1, build.rows().size() * 9 - viewportHeight);
            int thumbY = viewportY + (int) ((viewportHeight - 6) * scroll / max);
            graphics.fill(x + WIDTH - 1, thumbY, x + WIDTH, thumbY + 6, 0x80FFFFFF);
        }
    }

    public boolean scroll(double mx, double my, double amount, int left, int top) {
        if (!inside(mx, my, left + X, top + Y, WIDTH, HEIGHT)) return false;
        target -= amount * 18;
        return true;
    }

    public boolean contains(double mx, double my, int left, int top) {
        return inside(mx, my, left + X, top + Y, WIDTH, HEIGHT);
    }

    public void tooltip(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        if (hovered == null) return;
        List<Component> text = new ArrayList<>();
        text.add(Component.literal(hovered.label() + ": " + hovered.formatted()));
        text.add(
                Component.literal(
                        "Base: "
                                + BuildStats.number(hovered.base())
                                + (hovered.percent() ? "%" : "")));
        if (hovered.sources().isEmpty()) text.add(Component.literal("No gear bonuses"));
        else text.addAll(hovered.sources());
        text.add(
                Component.literal(
                        "Active weapon and equipped armor; stored secondary is inactive"));
        graphics.setTooltipForNextFrame(
                Minecraft.getInstance().font, text, Optional.empty(), mouseX, mouseY);
    }

    private float animate(String key, boolean over, float blend) {
        float value = hover.getOrDefault(key, 1F);
        value += ((over ? 1.05F : 1) - value) * blend;
        hover.put(key, value);
        return value;
    }

    private static boolean inside(double mx, double my, int x, int y, int w, int h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }

    private static void text(
            GuiGraphicsExtractor graphics, String text, int x, int y, float scale, boolean center) {
        var font = Minecraft.getInstance().font;
        graphics.pose().pushMatrix();
        graphics.pose().translate(x, y);
        graphics.pose().scale(scale);
        graphics.text(font, text, center ? -font.width(text) / 2 : 0, 0, 0xFFE4E4E4, false);
        graphics.pose().popMatrix();
    }

    private static void icon(GuiGraphicsExtractor graphics, String name, int x, int y, int size) {
        if (name.equals("armor")) name = "toughness";
        String path = "textures/gui/icons/" + name + ".png";
        var id = Identifier.parse("avarice:" + path);
        if (Minecraft.getInstance().getResourceManager().getResource(id).isEmpty())
            id = Identifier.parse("avarice:textures/gui/icons/power.png");
        graphics.pose().pushMatrix();
        graphics.pose().translate(x, y);
        graphics.pose().scale(size / 16F);
        graphics.blit(RenderPipelines.GUI_TEXTURED, id, 0, 0, 0, 0, 16, 16, 16, 16);
        graphics.pose().popMatrix();
    }
}

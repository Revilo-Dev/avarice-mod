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
    public static final int X = 100, Y = 10, WIDTH = 66, HEIGHT = 67;
    private final Map<String, Float> hover = new HashMap<>();
    private double scroll, target;
    private long lastFrame = System.nanoTime(), nextRead;
    private BuildStats.Build build;
    private BuildStats.Row hovered;
    private net.revilodev.aura.client.PlayerStatsRenderer.StatRow auraHovered;
    private java.util.List<net.revilodev.aura.client.PlayerStatsRenderer.StatRow> auraRows = java.util.List.of();

    public void render(GuiGraphicsExtractor graphics, int left, int top, int mouseX, int mouseY) {
        var mc = Minecraft.getInstance();
        if (mc.player == null) return;
        long now = System.nanoTime();
        double dt = Math.min(.1, (now - lastFrame) / 1e9);
        lastFrame = now;
        if (build == null || now >= nextRead) {
            build = BuildStats.read(mc.player, QuiverState.balance());
            var seen = new HashSet<String>();
            auraRows = net.revilodev.aura.client.PlayerStatsRenderer.statRows(mc.player).stream()
                    .filter(row -> !row.category())
                    .sorted(Comparator.comparingInt(row -> BuildStats.priority(row.key())))
                    .filter(row -> seen.add(row.label().replaceAll("[^a-zA-Z]", "").toLowerCase(Locale.ROOT)))
                    .toList();
            nextRead = now + 100_000_000L;
        }
        float blend = (float) (1 - Math.exp(-dt * 18));
        int x = left + X, y = top + Y;
        hovered = null;
        auraHovered = null;
        var summaryIds = build.summary().stream().map(BuildStats.Row::id).collect(java.util.stream.Collectors.toSet());
        var rows = auraRows;
        int contentHeight = 33 + rows.size() * 9;
        int maxScroll = Math.max(0, contentHeight - HEIGHT);
        target = Math.clamp(target, 0, maxScroll);
        scroll += (target - scroll) * blend;
        int contentY = y - (int) scroll;
        graphics.enableScissor(x, y, x + WIDTH, y + HEIGHT);
        for (int i = 0; i < 4; i++) {
            var row = build.summary().get(i);
            int cx = x + 8 + i * 16;
            boolean over = inside(mouseX, mouseY, cx - 8, contentY, 16, 23) && contains(mouseX, mouseY, left, top);
            float scale = animate("summary_" + i, over, blend);
            graphics.pose().pushMatrix();
            graphics.pose().translate(cx, contentY + 7);
            graphics.pose().scale(scale);
            icon(graphics, row.id(), -6, -6, 12);
            graphics.pose().popMatrix();
            text(graphics, BuildStats.number(row.value()), cx, contentY + 15, .5F, true);
            if (over) hovered = row;
        }
        text(graphics, "Build: " + build.type(), x + WIDTH / 2, contentY + 25, .5F, true);
        for (int i = 0; i < rows.size(); i++) {
            var row = rows.get(i);
            int rowY = contentY + 33 + i * 9;
            if (rowY + 9 < y || rowY >= y + HEIGHT) continue;
            graphics.fill(x, rowY, x + WIDTH, rowY + 9, i % 2 == 0 ? 0x0DFFFFFF : 0x0D000000);
            boolean over =
                    inside(mouseX, mouseY, x, rowY, WIDTH, 9)
                            && mouseY >= y
                            && mouseY < y + HEIGHT;
            float scale = animate(row.key(), over, blend);
            graphics.pose().pushMatrix();
            graphics.pose().translate(x + WIDTH / 2F, rowY + 4.5F);
            graphics.pose().scale(scale);
            graphics.pose().translate(-WIDTH / 2F, -4.5F);
            String value = row.value();
            float fontScale = .5F;
            int valueWidth = (int) (mc.font.width(value) * fontScale);
            String label =
                    mc.font.plainSubstrByWidth(
                            row.label(), Math.max(0, (int) ((WIDTH - valueWidth - 7) / fontScale)));
            text(graphics, label, 2, 2, fontScale, false);
            text(graphics, value, WIDTH - valueWidth - 2, 2, fontScale, false);
            graphics.pose().popMatrix();
            if (over) auraHovered = row;
        }
        graphics.disableScissor();
        if (maxScroll > 0) {
            int thumbY = y + (int) ((HEIGHT - 6) * scroll / maxScroll);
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
        if (auraHovered != null) {
            graphics.setTooltipForNextFrame(Minecraft.getInstance().font, java.util.List.of(Component.literal(auraHovered.label() + ": " + auraHovered.value()), Component.literal(java.util.Objects.toString(auraHovered.source(), "Aura"))), Optional.empty(), mouseX, mouseY);
            return;
        }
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

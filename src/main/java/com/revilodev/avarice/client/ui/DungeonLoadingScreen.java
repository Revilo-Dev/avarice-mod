package com.revilodev.avarice.client.ui;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;

public final class DungeonLoadingScreen extends Screen {
    private final int floor;
    private final long openedAt = System.nanoTime();

    public DungeonLoadingScreen(int floor) {
        super(Component.literal("Loading dungeon"));
        this.floor = floor;
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        long elapsedMs = (System.nanoTime() - openedAt) / 1_000_000L;
        float pulse = (Mth.sin(elapsedMs * 0.004F) + 1.0F) * 0.5F;
        int panelWidth = Math.min(360, width - 32);
        int panelHeight = 112;
        int panelX = (width - panelWidth) / 2;
        int panelY = (height - panelHeight) / 2;
        graphics.fill(0, 0, width, height, 0xFF08070D);
        graphics.fill(panelX + 4, panelY + 5, panelX + panelWidth + 4, panelY + panelHeight + 5, 0x70000000);
        graphics.fill(panelX, panelY, panelX + panelWidth, panelY + panelHeight, 0xFF17131F);
        graphics.fill(panelX, panelY, panelX + panelWidth, panelY + 2, 0xFF8C5BCA);
        graphics.fill(panelX + 18, panelY + 30, panelX + panelWidth - 18, panelY + 31, 0xFF332641);
        graphics.fill(panelX + 18, panelY + 30, panelX + 18 + Math.round((panelWidth - 36) * (0.22F + pulse * 0.68F)), panelY + 31, 0xFFE0A8FF);
        String eyebrow = "DUNGEON DESCENT";
        graphics.text(font, eyebrow, width / 2 - font.width(eyebrow) / 2, panelY + 12, 0xFFB88BDE, true);
        String title = String.format("FLOOR %02d", floor);
        graphics.text(font, title, width / 2 - font.width(title) / 2, panelY + 42, 0xFFF3D78A, true);
        String[] details = {"Assembling rooms", "Opening the way", "Calling the next floor"};
        String detail = details[(int) (elapsedMs / 700L) % details.length] + ".".repeat((int) (elapsedMs / 350L) % 4);
        graphics.text(font, detail, width / 2 - font.width(detail) / 2, panelY + 57, 0xFFB9B4C8, false);
        graphics.text(font, "Please wait", width / 2 - font.width("Please wait") / 2, panelY + 84, 0xFF796A8A, false);
    }

    @Override public boolean isPauseScreen() { return false; }
    @Override public boolean shouldCloseOnEsc() { return false; }
}

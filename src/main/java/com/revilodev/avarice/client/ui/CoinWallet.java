package com.revilodev.avarice.client.ui;

import net.minecraft.client.gui.GuiGraphicsExtractor;

final class CoinWallet {
    private CoinWallet() { }
    static void text(GuiGraphicsExtractor graphics, net.minecraft.client.gui.Font font, String text, int x, int y, int color) {
        for (int dx = -1; dx <= 1; dx++) for (int dy = -1; dy <= 1; dy++) {
            if (dx != 0 || dy != 0) graphics.text(font, text, x + dx, y + dy, 0xFF000000, false);
        }
        graphics.text(font, text, x, y, color, false);
    }
}

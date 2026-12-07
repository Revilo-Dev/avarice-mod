package com.revilodev.avarice.client.ui;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;

final class UiTextures {
    private static final Identifier PANEL = Identifier.fromNamespaceAndPath("avarice", "textures/gui/9x9.png");
    private static final int PANEL_SIZE = 24;
    private static final int BUTTON_WIDTH = 53;
    private static final int BUTTON_HEIGHT = 18;

    private UiTextures() { }

    static void panel(GuiGraphicsExtractor graphics, int x, int y, int width, int height) {
        sliced(graphics, PANEL, x, y, width, height, PANEL_SIZE, PANEL_SIZE, 4, 4);
    }

    static void button(GuiGraphicsExtractor graphics, Identifier texture, int x, int y, int width, int height) {
        sliced(graphics, texture, x, y, width, height, BUTTON_WIDTH, BUTTON_HEIGHT, 3, 0);
    }

    private static void sliced(GuiGraphicsExtractor graphics, Identifier texture, int x, int y, int width, int height,
                               int textureWidth, int textureHeight, int horizontalBorder, int verticalBorder) {
        if (width <= 0 || height <= 0) return;
        int left = Math.min(horizontalBorder, width / 2);
        int right = Math.min(horizontalBorder, width - left);
        int top = Math.min(verticalBorder, height / 2);
        int bottom = Math.min(verticalBorder, height - top);
        int[] columns = {0, left, width - right, width};
        int[] rows = {0, top, height - bottom, height};
        int[] u = {0, horizontalBorder, textureWidth - right};
        int[] v = {0, verticalBorder, textureHeight - bottom};
        int[] sourceWidth = {left, textureWidth - 2 * horizontalBorder, right};
        int[] sourceHeight = {top, textureHeight - 2 * verticalBorder, bottom};
        for (int row = 0; row < 3; row++) {
            for (int column = 0; column < 3; column++) {
                int w = columns[column + 1] - columns[column];
                int h = rows[row + 1] - rows[row];
                if (w == 0 || h == 0) continue;
                draw(graphics, texture, x + columns[column], y + rows[row], w, h, u[column], v[row],
                        sourceWidth[column], sourceHeight[row], textureWidth, textureHeight,
                        column == 1, row == 1 && verticalBorder > 0);
            }
        }
    }

    private static void draw(GuiGraphicsExtractor graphics, Identifier texture, int x, int y, int width, int height,
                             int u, int v, int srcWidth, int srcHeight, int textureWidth, int textureHeight,
                             boolean repeatX, boolean repeatY) {
        int strideX = repeatX ? srcWidth : width;
        int strideY = repeatY ? srcHeight : height;
        for (int dy = 0; dy < height; dy += strideY) {
            int h = Math.min(strideY, height - dy);
            for (int dx = 0; dx < width; dx += strideX) {
                int w = Math.min(strideX, width - dx);
                graphics.blit(RenderPipelines.GUI_TEXTURED, texture, x + dx, y + dy, u, v, w, h,
                        repeatX ? w : srcWidth, repeatY ? h : srcHeight, textureWidth, textureHeight);
            }
        }
    }
}

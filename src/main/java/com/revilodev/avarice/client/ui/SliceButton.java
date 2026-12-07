package com.revilodev.avarice.client.ui;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

final class SliceButton extends Button {
    private static final Identifier NORMAL = id("button-main");
    private static final Identifier DISABLED = id("button-main_disabled");
    private static final Identifier HOVER = id("button-main_hover");

    SliceButton(int x, int y, int width, int height, Component message, OnPress press) {
        super(x, y, width, height, message, press, Button.DEFAULT_NARRATION);
    }

    @Override
    protected void extractContents(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        Identifier texture = !active ? DISABLED : isHoveredOrFocused() ? HOVER : NORMAL;
        UiTextures.button(graphics, texture, getX(), getY(), getWidth(), getHeight());
        Component message = getMessage();
        int textX = getX() + (getWidth() - Minecraft.getInstance().font.width(message)) / 2;
        graphics.text(Minecraft.getInstance().font, message, textX, getY() + (getHeight() - 8) / 2, 0xffffffff, true);
    }

    private static Identifier id(String name) {
        return Identifier.fromNamespaceAndPath("avarice", "textures/gui/components/" + name + ".png");
    }
}

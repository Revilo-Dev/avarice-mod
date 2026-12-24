package com.revilodev.avarice.client.ui;

import com.revilodev.avarice.dungeon.SummonMenu;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

public final class SummonScreen extends AbstractContainerScreen<SummonMenu> {
    private int offset;
    public SummonScreen(SummonMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, 238, 184); inventoryLabelY = titleLabelY = 10000;
    }
    @Override protected void init() {
        super.init();
        for (int i = offset; i < Math.min(menu.allies.size(), offset + 5); i++) {
            int selected = i;
            var button = addRenderableWidget(Button.builder(Component.literal(menu.allies.get(i).name() + "  |  " + menu.cost + " Coins"), b -> {
                if (minecraft.gameMode != null) minecraft.gameMode.handleInventoryButtonClick(menu.containerId, selected);
            }).bounds(leftPos + 12, topPos + 45 + (i - offset) * 24, 210, 21).build());
            button.active = menu.wallet >= menu.cost;
        }
    }
    @Override public void extractBackground(GuiGraphicsExtractor g, int mx, int my, float partial) {
        extractBlurredBackground(g); super.extractBackground(g, mx, my, partial);
        UiTextures.panel(g, leftPos, topPos, imageWidth, imageHeight);
        g.text(font, title, leftPos + 12, topPos + 10, 0xFFE6CBFF, true);
        CoinWallet.text(g, font, "Coins: " + menu.wallet, leftPos + 12, topPos + 27, menu.wallet >= menu.cost ? 0xFFFFD36B : 0xFFFF7373);
        if (menu.allies.isEmpty()) g.text(font, "No fallen allies ready to summon", leftPos + 12, topPos + 60, 0xFFB8B8C8, false);
        if (menu.allies.size() > 5) {
            int height = Math.max(12, 120 * 5 / menu.allies.size());
            int y = topPos + 45 + (120 - height) * offset / (menu.allies.size() - 5);
            g.fill(leftPos + 226, topPos + 45, leftPos + 229, topPos + 165, 0xFF292B35);
            g.fill(leftPos + 226, y, leftPos + 229, y + height, 0xFFC5A6E4);
        }
    }
    @Override protected void extractLabels(GuiGraphicsExtractor g, int mx, int my) { }
    @Override public boolean mouseScrolled(double x, double y, double horizontal, double vertical) {
        offset = Math.clamp(offset + (vertical < 0 ? 1 : -1), 0, Math.max(0, menu.allies.size() - 5));
        rebuildWidgets(); return true;
    }
}

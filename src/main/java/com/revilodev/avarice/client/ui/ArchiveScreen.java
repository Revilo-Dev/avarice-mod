package com.revilodev.avarice.client.ui;

import com.revilodev.avarice.knowledge.ArchiveMenu;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.component.ItemLore;

public final class ArchiveScreen extends AbstractContainerScreen<ArchiveMenu> {
    public ArchiveScreen(ArchiveMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, 238, 200);
    }

    @Override
    protected void init() {
        super.init();
        addRenderableWidget(Button.builder(Component.literal("Previous"), button -> select(ArchiveMenu.PREVIOUS))
                .bounds(leftPos + 12, topPos + 174, 70, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Next"), button -> select(ArchiveMenu.NEXT))
                .bounds(leftPos + 156, topPos + 174, 70, 20).build());
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (event.button() == 0) {
            for (int row = 0; row < ArchiveMenu.ROWS; row++) {
                var slot = menu.getSlot(row);
                if (slot.hasItem() && isHovering(slot.x, slot.y, 214, 18, event.x(), event.y())) {
                    select(row);
                    return true;
                }
            }
        }
        return super.mouseClicked(event, doubleClick);
    }

    private void select(int id) {
        if (minecraft.gameMode != null) minecraft.gameMode.handleInventoryButtonClick(menu.containerId, id);
    }

    @Override
    protected void extractLabels(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        graphics.text(font, title, 12, 8, 0xffffe5a0, false);
        graphics.text(font, "Knowledge points: " + menu.points(), 12, 21, 0xffffffff, false);
        for (int row = 0; row < ArchiveMenu.ROWS; row++) {
            var slot = menu.getSlot(row);
            var item = slot.getItem();
            if (item.isEmpty()) continue;
            boolean hovered = isHovering(slot.x, slot.y, 214, 18, mouseX, mouseY);
            if (hovered) graphics.fill(slot.x - 2, slot.y - 1, 227, slot.y + 18, 0xff413641);
            graphics.text(font, font.substrByWidth(item.getHoverName(), 192).getString(), 34, slot.y, 0xffffffff, false);
            var lore = item.getOrDefault(DataComponents.LORE, ItemLore.EMPTY).lines();
            if (!lore.isEmpty()) graphics.text(font, font.substrByWidth(lore.getFirst(), 192).getString(), 34, slot.y + 9, 0xffc9af87, false);
        }
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        super.extractBackground(graphics, mouseX, mouseY, partialTick);
        graphics.fill(leftPos, topPos, leftPos + imageWidth, topPos + imageHeight, 0xff27212b);
    }
}

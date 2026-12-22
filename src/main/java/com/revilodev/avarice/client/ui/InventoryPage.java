package com.revilodev.avarice.client.ui;

import com.revilodev.avarice.inventory.AvariceInventoryMenu;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;

abstract class InventoryPage extends AbstractContainerScreen<AvariceInventoryMenu> {
    protected static final int VIEW_X = 8, VIEW_Y = 22, VIEW_WIDTH = 160, VIEW_HEIGHT = 112;
    private static final Identifier BACKGROUND = Identifier.parse("avarice:textures/gui/aura-screen.png");
    private final SideTab.Page page;
    protected InventoryPage(AvariceInventoryMenu menu, Inventory inventory, String title, SideTab.Page page) {
        super(menu, inventory, Component.literal(title), 200, 166);
        this.page = page;
    }
    @Override protected void init() { super.init(); addSideTabs(); }
    protected final void addSideTabs() {
        for (var destination : SideTab.Page.values()) addRenderableWidget(new SideTab(leftPos, topPos, destination, page, menu));
    }
    @Override public void extractBackground(GuiGraphicsExtractor g, int mx, int my, float partial) {
        super.extractBackground(g, mx, my, partial);
        g.blit(RenderPipelines.GUI_TEXTURED, BACKGROUND, leftPos, topPos, 0, 0, 177, 166, 256, 256);
        extractPage(g, mx, my, partial);
    }
    protected void extractPage(GuiGraphicsExtractor g, int mx, int my, float partial) { }
    @Override protected void extractLabels(GuiGraphicsExtractor g, int mx, int my) { }
    @Override protected void extractSlots(GuiGraphicsExtractor g, int mx, int my) {
        hoveredSlot = null;
        for (Slot slot : menu.slots) {
            if (slot.container != minecraft.player.getInventory() || slot.getContainerSlot() < 0 || slot.getContainerSlot() > 8 || !slot.isActive()) continue;
            if (slot.getContainerSlot() == AvariceInventoryMenu.PAXEL_SLOT) continue;
            extractSlot(g, slot, mx, my);
            if (isHovering(slot.x, slot.y, 16, 16, mx, my)) hoveredSlot = slot;
        }
    }
    @Override protected boolean isHovering(int x, int y, int w, int h, double mx, double my) {
        if (w == 16 && h == 16 && (y != AvariceInventoryMenu.HOTBAR_SLOT_Y || x < 8 || x > 152)) return false;
        return super.isHovering(x, y, w, h, mx, my);
    }
    protected final boolean inView(double x, double y) { return isHovering(VIEW_X, VIEW_Y, VIEW_WIDTH, VIEW_HEIGHT, x, y); }
    @Override public boolean mouseScrolled(double x, double y, double horizontal, double vertical) {
        if (inView(x, y)) for (var child : children())
            if (child.isMouseOver(x, y) && child.mouseScrolled(x, y, horizontal, vertical)) return true;
        return super.mouseScrolled(x, y, horizontal, vertical);
    }
}

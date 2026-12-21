package com.revilodev.avarice.client.ui;

import com.revilodev.avarice.Avarice;
import com.revilodev.avarice.inventory.AvariceInventoryMenu;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.world.entity.player.Inventory;

public final class QuestsScreen extends InventoryPage {
    private boolean available;
    public QuestsScreen(AvariceInventoryMenu menu, Inventory inventory) {
        super(menu, inventory, "Quests", SideTab.Page.QUESTS);
    }
    @Override protected void init() {
        super.init();
        available = false;
        try {
            var type = Class.forName("net.revilodev.boundless.client.QuestBookWidget");
            addRenderableWidget((AbstractWidget)type.getConstructor(int.class, int.class, int.class, int.class)
                    .newInstance(leftPos + VIEW_X, topPos + VIEW_Y, VIEW_WIDTH, VIEW_HEIGHT));
            available = true;
        } catch (ReflectiveOperationException | LinkageError error) {
            Avarice.LOGGER.error("Could not embed the Boundless quest book", error);
        }
    }
    @Override protected void extractPage(GuiGraphicsExtractor g, int mx, int my, float partial) {
        g.pose().pushMatrix();
        g.pose().translate(leftPos + 8, topPos + 9);
        g.pose().scale(.7F);
        g.text(font, "Quests", 0, 0, 0xFFF1DBAB, false);
        if (!available) g.text(font, "Update Boundless to open quests", 0, 28, 0xFFFFAAAA, false);
        g.pose().popMatrix();
    }
}

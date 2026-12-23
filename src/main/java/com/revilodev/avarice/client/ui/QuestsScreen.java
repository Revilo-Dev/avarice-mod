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
            var treeField = type.getDeclaredField("tree");
            treeField.setAccessible(true);
            var widget = children().stream().filter(type::isInstance).findFirst().orElseThrow();
            var tree = treeField.get(widget);
            var questField = tree.getClass().getDeclaredField("quests");
            questField.setAccessible(true);
            var quests = (java.util.List<?>)questField.get(tree);
            if (!quests.isEmpty()) {
                double minX = Double.POSITIVE_INFINITY, maxX = Double.NEGATIVE_INFINITY, minY = Double.POSITIVE_INFINITY, maxY = Double.NEGATIVE_INFINITY;
                for (var quest : quests) {
                    double qx = ((Number)quest.getClass().getField("treeX").get(quest)).doubleValue();
                    double qy = ((Number)quest.getClass().getField("treeY").get(quest)).doubleValue();
                    minX = Math.min(minX, qx); maxX = Math.max(maxX, qx); minY = Math.min(minY, qy); maxY = Math.max(maxY, qy);
                }
                var panX = tree.getClass().getDeclaredField("panX"); panX.setAccessible(true); panX.setFloat(tree, (float)-(minX + maxX) / 2);
                var panY = tree.getClass().getDeclaredField("panY"); panY.setAccessible(true); panY.setFloat(tree, (float)-(minY + maxY) / 2);
                var save = tree.getClass().getDeclaredMethod("saveView"); save.setAccessible(true); save.invoke(tree);
            }
            available = true;
        } catch (ReflectiveOperationException | LinkageError | RuntimeException error) {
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

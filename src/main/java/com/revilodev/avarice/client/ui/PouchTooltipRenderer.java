package com.revilodev.avarice.client.ui;

import com.revilodev.avarice.item.PouchTooltip;
import com.mojang.serialization.DataResult;
import java.util.List;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipComponent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.component.BundleContents;
import org.apache.commons.lang3.math.Fraction;

public final class PouchTooltipRenderer implements ClientTooltipComponent {
    private static final Identifier BORDER = Identifier.withDefaultNamespace("container/bundle/bundle_progressbar_border");
    private static final Identifier FILL = Identifier.withDefaultNamespace("container/bundle/bundle_progressbar_fill");
    private static final Identifier FULL = Identifier.withDefaultNamespace("container/bundle/bundle_progressbar_full");
    private static final Identifier SLOT = Identifier.withDefaultNamespace("container/bundle/slot_background");
    private final BundleContents contents;

    public PouchTooltipRenderer(PouchTooltip tooltip) {
        contents = tooltip.contents();
    }

    @Override public int getHeight(Font font) { return gridHeight() * 24 + 17; }
    @Override public int getWidth(Font font) { return 96; }
    @Override public boolean showTooltipWithItemInHand() { return true; }

    @Override
    public void extractImage(Font font, int x, int y, int width, int height, GuiGraphicsExtractor graphics) {
        List<ItemStackTemplate> shown = contents.items().subList(0, Math.min(contents.size(), 12));
        for (int index = 0; index < shown.size(); index++) {
            int column = index % 4;
            int row = index / 4;
            int slotX = x + column * 24;
            int slotY = y + row * 24;
            graphics.blitSprite(RenderPipelines.GUI_TEXTURED, SLOT, slotX, slotY, 24, 24);
            ItemStack stack = shown.get(shown.size() - index - 1).create();
            graphics.item(stack, slotX + 4, slotY + 4, index);
            graphics.itemDecorations(font, stack, slotX + 4, slotY + 4);
        }
        DataResult<Fraction> result = contents.weight();
        Fraction weight = result.isError() ? Fraction.ONE : result.getOrThrow().divideBy(Fraction.getFraction(4, 1));
        int fill = Mth.clamp(Mth.mulAndTruncate(weight, 94), 0, 94);
        Identifier texture = weight.compareTo(Fraction.ONE) >= 0 ? FULL : FILL;
        graphics.blitSprite(RenderPipelines.GUI_TEXTURED, texture, x + 1, y + gridHeight() * 24 + 4, fill, 13);
        graphics.blitSprite(RenderPipelines.GUI_TEXTURED, BORDER, x, y + gridHeight() * 24 + 4, 96, 13);
    }

    private int gridHeight() { return Math.max(1, Mth.positiveCeilDiv(Math.min(contents.size(), 12), 4)); }
}

package com.revilodev.avarice.client.ui;

import com.revilodev.avarice.dungeon.DungeonDeck;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;

public final class CardView {
    private CardView() { }
    public static void draw(GuiGraphicsExtractor g, Font font, DungeonDeck.Card card, float x, float y, float width, float scale) {
        int color = switch(card.rarity()) { case COMMON -> 0xFFBAB4AD; case UNCOMMON -> 0xFF78CB83; case RARE -> 0xFF75AFFF; case EPIC -> 0xFFD78BFA; case LEGENDARY -> 0xFFFFD06F; };
        g.pose().pushMatrix(); g.pose().translate(x, y); g.pose().scale(width / 76 * scale);
        g.blit(RenderPipelines.GUI_TEXTURED, texture(card, scale > 1), 0, 0, 0, 0, 76, 103, 76, 103);
        g.pose().pushMatrix(); g.pose().translate(6, 3); g.pose().scale(4);
        g.blit(RenderPipelines.GUI_TEXTURED, Identifier.parse("avarice:textures/gui/icons/" + card.positive().icon() + ".png"), 0, 0, 0, 0, 16, 16, 16, 16);
        g.pose().popMatrix();
        text(g, font, card.rarity().name(), 70, color, .65F);
        text(g, font, card.effectText(card.positive()), 82, 0xFFABEBB1, .46F);
        text(g, font, card.negative() == null ? "No drawback" : card.effectText(card.negative()), 93, card.negative() == null ? 0xFFF3D78A : 0xFFF19B9B, .46F);
        g.pose().popMatrix();
    }
    private static Identifier texture(DungeonDeck.Card card, boolean hover) {
        String rarity = card.rarity().name().toLowerCase(java.util.Locale.ROOT);
        String suffix = hover ? (card.rarity() == DungeonDeck.Rarity.RARE || card.rarity() == DungeonDeck.Rarity.UNCOMMON ? "-hovered" : "-hover") : "";
        return Identifier.parse("avarice:textures/gui/cards/card/" + rarity + "-card" + suffix + ".png");
    }
    private static void text(GuiGraphicsExtractor g, Font font, String text, int y, int color, float scale) {
        g.pose().pushMatrix(); g.pose().translate(38, y); g.pose().scale(scale);
        g.text(font, text, -font.width(text) / 2, 0, color, true); g.pose().popMatrix();
    }
}

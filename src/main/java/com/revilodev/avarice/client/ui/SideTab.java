package com.revilodev.avarice.client.ui;

import com.revilodev.avarice.Avarice;
import com.revilodev.avarice.inventory.AvariceInventoryMenu;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

final class SideTab extends Button {
    enum Page { INVENTORY, QUESTS, SKILLS, KNOWLEDGE }
    private final Page page;
    private final boolean selected;

    SideTab(int left, int top, Page page, Page selected, AvariceInventoryMenu menu) {
        super(left + 173, top + 11 + page.ordinal() * 28, 31, 25,
                Component.literal(switch (page) {
                    case INVENTORY -> "Inventory";
                    case QUESTS -> "Quests";
                    case SKILLS -> "Skills and abilities";
                    case KNOWLEDGE -> "Knowledge";
                }), button -> { if (page != selected) open(page, menu); }, DEFAULT_NARRATION);
        this.page = page;
        this.selected = page == selected;
        setTooltip(net.minecraft.client.gui.components.Tooltip.create(getMessage()));
    }

    @Override protected void extractContents(GuiGraphicsExtractor g, int mx, int my, float partial) {
        boolean hovered = isMouseOver(mx, my);
        var background = Identifier.parse("avarice:textures/gui/components/" + (selected ? "tab-selected" : hovered ? "tab-hover" : "tab") + ".png");
        g.blit(RenderPipelines.GUI_TEXTURED, background, getX() + (hovered ? 1 : 0), getY(), 0, 0, 29, 25, 29, 25);
        var icon = Identifier.parse(switch (page) {
            case INVENTORY -> "minecraft:textures/item/bundle.png";
            case QUESTS -> "avarice:textures/gui/components/icons/quests.png";
            case SKILLS -> "avarice:textures/gui/components/icons/skills.png";
            case KNOWLEDGE -> "avarice:textures/item/loot/knowledge_book.png";
        });
        g.blit(RenderPipelines.GUI_TEXTURED, icon, getX() + 8, getY() + 4, 0, 0, 16, 16, 16, 16);
    }

    private static void open(Page page, AvariceInventoryMenu menu) {
        var minecraft = Minecraft.getInstance();
        switch (page) {
            case INVENTORY -> minecraft.gui.setScreen(new InventoryOverrideScreen(menu, minecraft.player.getInventory(), Component.literal("Inventory")));
            case SKILLS -> minecraft.gui.setScreen(new SkillsScreen(menu, minecraft.player.getInventory()));
            case KNOWLEDGE -> net.neoforged.neoforge.client.network.ClientPacketDistributor.sendToServer(new com.revilodev.avarice.network.KnowledgeAction("open", ""));
            case QUESTS -> {
                if (!net.neoforged.fml.ModList.get().isLoaded("boundless")) {
                    minecraft.gui.hud.setOverlayMessage(Component.literal("Boundless is required to open quests"), false);
                    return;
                }
                minecraft.gui.setScreen(new QuestsScreen(menu, minecraft.player.getInventory()));
            }
        }
    }
}

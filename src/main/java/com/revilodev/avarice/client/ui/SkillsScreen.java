package com.revilodev.avarice.client.ui;

import com.revilodev.avarice.inventory.AvariceInventoryMenu;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.world.entity.player.Inventory;
import net.revilodev.aura.client.skills.SkillListWidget;
import net.revilodev.aura.client.abilities.AbilityListWidget;

public final class SkillsScreen extends InventoryPage {
    private SkillListWidget skills;
    private AbilityListWidget abilities;
    private boolean abilityView;
    private boolean auraDrag;
    private final java.util.List<net.minecraft.client.gui.components.Button> topTabs = new java.util.ArrayList<>();

    public SkillsScreen(AvariceInventoryMenu menu, Inventory inventory) {
        super(menu, inventory, "Skills and abilities", SideTab.Page.SKILLS);
    }
    @Override protected void init() {
        super.init();
        skills = addRenderableWidget(new SkillListWidget(leftPos + VIEW_X, topPos + VIEW_Y, VIEW_WIDTH, VIEW_HEIGHT, ignored -> { }));
        abilities = addRenderableWidget(new AbilityListWidget(leftPos + VIEW_X, topPos + VIEW_Y, VIEW_WIDTH, VIEW_HEIGHT, ignored -> { }));
        abilities.setViewportTweaks(-18, 30, 8);
        abilities.setHeaderTextOffsetX(-18);
        skills.reloadSkills(); abilities.reloadAbilities(); abilities.setShowLocked(true);
        topTabs.clear();
        topTabs.add(addRenderableWidget(new TopTab(false)));
        topTabs.add(addRenderableWidget(new TopTab(true)));
        updateView();
    }
    private void updateView() {
        abilities.endDrag();
        skills.visible = skills.active = !abilityView;
        abilities.visible = abilities.active = abilityView;
    }
    private final class TopTab extends net.minecraft.client.gui.components.Button {
        private final boolean ability;
        private TopTab(boolean ability) {
            super(leftPos + (ability ? 42 : 8), topPos + 7, ability ? 44 : 33, 13,
                    Component.literal(ability ? "Abilities" : "Skills"), button -> {
                        abilityView = ability;
                        updateView();
                    }, DEFAULT_NARRATION);
            this.ability = ability;
        }
        @Override protected void extractContents(GuiGraphicsExtractor g, int mx, int my, float partial) {
            boolean raised = isHoveredOrFocused() || abilityView == ability;
            int h = raised ? 13 : 11;
            String name = ability ? "abilities" : "skills";
            var texture = Identifier.parse("avarice:textures/gui/components/aura/" + name + "-top-tab" + (raised ? "-hovered" : "") + ".png");
            g.blit(RenderPipelines.GUI_TEXTURED, texture, getX(), getY() + 13 - h, 0, 0, getWidth(), h, getWidth(), h);
        }
    }
    @Override public boolean mouseClicked(MouseButtonEvent event, boolean twice) {
        auraDrag = false;
        for (var tab : topTabs) if (tab.mouseClicked(event, twice)) { auraDrag = true; return true; }
        if (inView(event.x(), event.y())) {
            auraDrag = true;
            if (abilityView) abilities.mouseClicked(event.x(), event.y(), event.button());
            else skills.mouseClicked(event.x(), event.y(), event.button());
            return true;
        }
        return super.mouseClicked(event, twice);
    }
    @Override public boolean mouseScrolled(double x, double y, double sx, double sy) {
        if (!inView(x, y)) return false;
        return abilityView ? abilities.mouseScrolled(x, y, sy) : skills.mouseScrolled(x, y, sy);
    }
    @Override public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
        if (!auraDrag) return super.mouseDragged(event, dx, dy);
        return abilityView ? abilities.mouseDragged(event.x(), event.y(), event.button(), dx, dy) : skills.mouseDragged(event.x(), event.y(), event.button(), dx, dy);
    }
    @Override public boolean mouseReleased(MouseButtonEvent event) {
        abilities.endDrag();
        if (auraDrag) { auraDrag = false; return true; }
        return super.mouseReleased(event);
    }
}

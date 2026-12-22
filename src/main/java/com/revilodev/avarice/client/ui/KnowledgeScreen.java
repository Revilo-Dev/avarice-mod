package com.revilodev.avarice.client.ui;

import com.revilodev.avarice.client.KnowledgeClient;
import com.revilodev.avarice.knowledge.*;
import com.revilodev.avarice.network.KnowledgeAction;
import java.util.*;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import com.revilodev.avarice.inventory.AvariceInventoryMenu;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;

public final class KnowledgeScreen extends InventoryPage {
    private static final int WIDTH = 177;
    private static final List<String> BRANCHES = List.of("storage", "world", "exploration", "greed");
    private final Map<String, float[]> nodes = new LinkedHashMap<>();
    private final Map<String, Button> nodeButtons = new LinkedHashMap<>();
    private int left, top;
    private boolean tree, blueprints;
    private List<String> branches() { return blueprints ? List.of("blueprints") : BRANCHES; }
    private String selected = "";
    private int gospelScroll;
    private float panX, panY, zoom = 1;
    private Button research;
    private int mouseX, mouseY;

    public KnowledgeScreen(AvariceInventoryMenu menu, net.minecraft.world.entity.player.Inventory inventory) {
        super(menu, inventory, "Knowledge", SideTab.Page.KNOWLEDGE);
    }
    @Override protected void init() { super.init(); left = leftPos; top = topPos; refresh(); }

    public void refresh() {
        clearWidgets();
        addSideTabs();
        addRenderableWidget(new SliceButton(left + 8, top + 7, 50, 13, Component.literal("Gospel"), b -> { blueprints = false; tree = false; selected = ""; panX = panY = 0; refresh(); }));
        addRenderableWidget(new SliceButton(left + 60, top + 7, 50, 13, Component.literal("Research"), b -> { blueprints = false; tree = true; selected = ""; panX = panY = 0; refresh(); }));
        addRenderableWidget(new SliceButton(left + 112, top + 7, 56, 13, Component.literal("Blueprints"), b -> { blueprints = true; tree = false; selected = ""; panX = panY = 0; refresh(); }));
        nodes.clear();
        nodeButtons.clear();
        if (tree) {
            for (int branch = 0; branch < branches().size(); branch++) {
                String name = branches().get(branch);
                var entries = KnowledgeClient.entries().stream().filter(e -> e.branch().equals(name)).toList();
                for (int row = 0; row < entries.size(); row++) nodes.put(entries.get(row).id(), new float[]{18 + branch * 43, 22 + row * 46});
            }
            var salvage = nodes.get("avarice:salvage");
            if (salvage != null) {
                for (int tier = 1; tier <= 7; tier++) {
                    var upgrade = nodes.get("avarice:salvage_" + tier);
                    if (upgrade != null) { upgrade[0] = salvage[0] - 18; upgrade[1] = salvage[1] + tier * 46; }
                }
                var altar = nodes.get("avarice:sacrifices");
                if (altar != null) { altar[0] = salvage[0] + 18; altar[1] = salvage[1] + 46; }
            }
            for (var entry : nodes.entrySet()) {
                var position = entry.getValue();
                String title = KnowledgeClient.entries().stream().filter(e -> e.id().equals(entry.getKey())).findFirst().orElseThrow().title();
                var button = addRenderableWidget(new Area((int)nodeX(position) - 13, (int)nodeY(position) - 13, 26, 26,
                        title, b -> selected = entry.getKey()));
                nodeButtons.put(entry.getKey(), button);
            }
            research = addRenderableWidget(new SliceButton(left + 8, top + 120, VIEW_WIDTH, 13, Component.literal("Research selected node"), b -> {
                if (!selected.isEmpty()) ClientPacketDistributor.sendToServer(new KnowledgeAction("research", selected));
            }));
            addRenderableWidget(new SliceButton(left + WIDTH - 38, top + 23, 14, 13, Component.literal("-"), b -> { zoom = Math.max(.75F, zoom - .1F); refresh(); }));
            addRenderableWidget(new SliceButton(left + WIDTH - 22, top + 23, 14, 13, Component.literal("+"), b -> { zoom = Math.min(1.4F, zoom + .1F); refresh(); }));
        } else {
            var entries = gospel();
            gospelScroll = Math.clamp(gospelScroll, 0, Math.max(0, entries.size() - 6));
            for (int i = gospelScroll; i < Math.min(entries.size(), gospelScroll + 6); i++) {
                var entry = entries.get(i);
                addRenderableWidget(new Area(left + 8, top + 38 + (i - gospelScroll) * 16, 65, 15, entry.title(), b -> selected = entry.id()));
            }
        }
    }

    private List<Knowledge.Entry> gospel() { return KnowledgeClient.entries().stream().filter(e -> !e.researchable() && (blueprints ? e.category() == Knowledge.Category.BLUEPRINTS : e.category() != Knowledge.Category.BLUEPRINTS)).toList(); }
    private boolean known(String id) { return KnowledgeClient.progress().unlocked().contains(id); }

    @Override protected void extractPage(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        this.mouseX = mouseX;
        this.mouseY = mouseY;
        for (var entry : nodeButtons.entrySet()) {
            var position = nodes.get(entry.getKey());
            var button = entry.getValue();
            button.setX((int)nodeX(position) - 13); button.setY((int)nodeY(position) - 13);
            button.visible = button.getY() >= top + 46 && button.getY() + 26 <= top + 118
                    && button.getX() >= left + 5 && button.getX() + 26 <= left + WIDTH - 5;
        }
        text(graphics, "Points: " + KnowledgeClient.progress().points(), left + 9, top + 25, 0xFF9BD9FF, .6F);
        if (tree) drawTree(graphics, mouseX, mouseY);
        else drawGospel(graphics);
        if (tree && research != null) {
            var node = KnowledgeClient.entries().stream().filter(e -> e.id().equals(selected)).findFirst().orElse(null);
            research.active = node != null && !known(node.id()) && KnowledgeClient.progress().points() >= node.cost()
                    && KnowledgeClient.progress().unlocked().containsAll(node.requires());
            research.setMessage(Component.literal(node == null ? "Select a research node" : known(node.id()) ? "Already researched" : "Research: " + node.cost() + " KP"));
        }
    }

    private void drawGospel(GuiGraphicsExtractor graphics) {
        var entries = gospel();
        graphics.fill(left + 75, top + 38, left + 76, top + 133, 0x505C6471);
        for (int i = gospelScroll; i < Math.min(entries.size(), gospelScroll + 6); i++) {
            var entry = entries.get(i);
            int y = top + 38 + (i - gospelScroll) * 16;
            if (entry.id().equals(selected)) graphics.fill(left + 7, y, left + 73, y + 15, 0x306DA8FF);
            text(graphics, font.plainSubstrByWidth(known(entry.id()) ? entry.title() : "??? Unknown fragment", 124), left + 10, y + 4, known(entry.id()) ? 0xFFECE2C7 : 0xFF80858E, .5F);
        }
        var entry = entries.stream().filter(e -> e.id().equals(selected)).findFirst().orElse(null);
        String title = entry == null ? (blueprints ? "Weapon blueprints" : "The collective gospel") : known(entry.id()) ? entry.title() : "Unknown knowledge";
        wrapped(graphics, title, left + 82, top + 39, 86, 0xFFF1DBAB, .65F);
        String body = entry == null ? "Collect books in the tower and claim them at the Archive Keeper. Missing fragments remain unknown until discovered. Repeated fragments become knowledge points." : !known(entry.id()) ? "A fragment is missing. Search the tower for its book." : entry.category().label() + "\n\n" + entry.text();
        graphics.enableScissor(left + 80, top + 60, left + WIDTH - 9, top + 133);
        wrapped(graphics, body, left + 82, top + 60, 84, 0xFFD8D8DC, .6F);
        graphics.disableScissor();
    }

    private void drawTree(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        for (int i = 0; i < branches().size(); i++) text(graphics, branches().get(i), left + 8 + i * 40, top + 38, 0xFFABB9CA, .5F);
        graphics.enableScissor(left + 8, top + 46, left + 168, top + 118);
        for (var entry : KnowledgeClient.entries()) {
            var p = nodes.get(entry.id());
            if (p == null) continue;
            float x = nodeX(p), y = nodeY(p);
            for (String parent : entry.requires()) {
                var q = nodes.get(parent);
                if (q != null) {
                    int start = (int)nodeY(q) + 13, end = (int)y - 13;
                    for (int lineY = start; lineY < end; lineY += 20) {
                        int height = Math.min(20, end - lineY);
                        graphics.blit(RenderPipelines.GUI_TEXTURED, knowledge(known(parent) ? "link" : "link-disabled"), (int)x - 5, lineY, 0, 0, 10, height, 10, 20);
                    }
                }
            }
            boolean unlocked = known(entry.id());
            boolean available = !unlocked && KnowledgeClient.progress().unlocked().containsAll(entry.requires());
            int border = unlocked ? 0xFF72D59B : available ? 0xFFDCC079 : 0xFF565C6A;
            boolean hovered = mouseX >= x - 13 && mouseX < x + 13 && mouseY >= y - 13 && mouseY < y + 13;
            boolean affordable = KnowledgeClient.progress().points() >= entry.cost();
            String frame = unlocked ? (hovered ? "unlocked-hovered" : "unlocked")
                    : available && affordable ? (hovered ? "unlockable-hovered" : "unlockable")
                    : available ? "disabled" : "unlocked-disabled";
            graphics.blit(RenderPipelines.GUI_TEXTURED, knowledge(available || unlocked ? "skill_widget" : "skill_widget-disabled"), (int)x - 13, (int)y - 13, 0, 0, 26, 26, 26, 26);
            graphics.blit(RenderPipelines.GUI_TEXTURED, knowledge((entry.id().equals(selected) && !hovered ? "special" : frame)), (int)x - 13, (int)y - 13, 0, 0, 26, 26, 26, 26);
            var icon = BuiltInRegistries.ITEM.getValue(Identifier.parse(entry.icon()));
            graphics.item(new ItemStack(icon), (int)x - 8, (int)y - 8);
            text(graphics, unlocked ? "Known" : entry.cost() + " KP", (int)x - 10, (int)y + 15, border, .5F);
            if (hovered && mouseY >= top + 42) {
                var lines = new ArrayList<Component>();
                lines.add(Component.literal(entry.title())); lines.add(Component.literal(entry.text()));
                lines.add(Component.literal(unlocked ? "Unlocked" : "Cost: " + entry.cost() + " knowledge points"));
                for (String parent : entry.requires()) KnowledgeClient.entries().stream().filter(e -> e.id().equals(parent)).findFirst().ifPresent(e -> lines.add(Component.literal("Requires: " + e.title())));
                lines.add(Component.literal("Select then press Research"));
                graphics.setTooltipForNextFrame(font, lines, Optional.empty(), mouseX, mouseY);
            }
        }
        graphics.disableScissor();
    }

    private static Identifier knowledge(String name) { return Identifier.parse("avarice:textures/gui/knowledge/" + name + ".png"); }

    private float nodeX(float[] position) { return left + WIDTH / 2F + (position[0] - WIDTH / 2F) * zoom + panX; }
    private float nodeY(float[] position) { return top + 50 + position[1] * zoom + panY; }
    @Override public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
        if (tree && event.button() == com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT && mouseX >= left + 8 && mouseX < left + 168 && mouseY >= top + 46 && mouseY < top + 118) { panY = Math.clamp(panY + (float)dy, -2000, 0); panX = Math.clamp(panX + (float)dx, -80, 80); return true; }
        return super.mouseDragged(event, dx, dy);
    }
    @Override public boolean mouseScrolled(double x, double y, double horizontal, double vertical) {
        if (!inView(x, y)) return false;
        if (tree) panY = Math.clamp(panY + (float)vertical * 15, -2000, 0);
        else { gospelScroll -= (int)Math.signum(vertical); refresh(); }
        return true;
    }
    @Override public boolean isPauseScreen() { return false; }
    private void text(GuiGraphicsExtractor graphics, String value, int x, int y, int color, float scale) {
        graphics.pose().pushMatrix(); graphics.pose().translate(x, y); graphics.pose().scale(scale);
        graphics.text(font, value, 0, 0, color, false); graphics.pose().popMatrix();
    }
    private void wrapped(GuiGraphicsExtractor graphics, String value, int x, int y, int width, int color, float scale) {
        for (var line : font.split(Component.literal(value), (int)(width / scale))) {
            graphics.pose().pushMatrix(); graphics.pose().translate(x, y); graphics.pose().scale(scale);
            graphics.text(font, line, 0, 0, color, false); graphics.pose().popMatrix(); y += (int)(10 * scale);
        }
    }
    private static final class Area extends Button {
        private Area(int x, int y, int width, int height, String title, OnPress action) { super(x, y, width, height, Component.literal(title), action, DEFAULT_NARRATION); }
        @Override protected void extractContents(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) { }
    }
}

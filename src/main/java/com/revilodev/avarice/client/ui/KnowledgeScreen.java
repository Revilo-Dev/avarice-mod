package com.revilodev.avarice.client.ui;

import com.revilodev.avarice.client.KnowledgeClient;
import com.revilodev.avarice.knowledge.*;
import com.revilodev.avarice.network.KnowledgeAction;
import java.util.*;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;

public final class KnowledgeScreen extends Screen {
    private static final int WIDTH = 177, HEIGHT = 166;
    private static final Identifier TAB = Identifier.parse("avarice:textures/gui/components/tab.png");
    private static final Identifier SELECTED = Identifier.parse("avarice:textures/gui/components/tab-selected.png");
    private static final List<String> BRANCHES = List.of("storage", "world", "exploration", "greed");
    private final Map<String, float[]> nodes = new LinkedHashMap<>();
    private final Map<String, Button> nodeButtons = new LinkedHashMap<>();
    private int left, top;
    private boolean tree;
    private String selected = "";
    private int gospelScroll;
    private float panX, panY, zoom = 1;
    private Button research;
    private int mouseX, mouseY;

    public KnowledgeScreen() { super(Component.literal("Knowledge")); }
    @Override protected void init() { left = (width - 200) / 2; top = (height - HEIGHT) / 2; refresh(); }

    public void refresh() {
        clearWidgets();
        addRenderableWidget(new Area(left + WIDTH - 2, top + 11, 29, 25, "Gospel of Knowledge", b -> { tree = false; selected = ""; refresh(); }));
        addRenderableWidget(new Area(left + WIDTH - 2, top + 39, 29, 25, "Knowledge Tree", b -> { tree = true; selected = ""; refresh(); }));
        nodes.clear();
        nodeButtons.clear();
        if (tree) {
            for (int branch = 0; branch < BRANCHES.size(); branch++) {
                String name = BRANCHES.get(branch);
                var entries = KnowledgeClient.entries().stream().filter(e -> e.branch().equals(name)).toList();
                for (int row = 0; row < entries.size(); row++) nodes.put(entries.get(row).id(), new float[]{18 + branch * 43, 22 + row * 46});
            }
            for (var entry : nodes.entrySet()) {
                var position = entry.getValue();
                String title = KnowledgeClient.entries().stream().filter(e -> e.id().equals(entry.getKey())).findFirst().orElseThrow().title();
                var button = addRenderableWidget(new Area((int)nodeX(position) - 13, (int)nodeY(position) - 13, 26, 26,
                        title, b -> selected = entry.getKey()));
                nodeButtons.put(entry.getKey(), button);
            }
            research = addRenderableWidget(new SliceButton(left + 10, top + 143, WIDTH - 20, 16, Component.literal("Research selected node"), b -> {
                if (!selected.isEmpty()) ClientPacketDistributor.sendToServer(new KnowledgeAction("research", selected));
            }));
            addRenderableWidget(new SliceButton(left + WIDTH - 38, top + 5, 14, 14, Component.literal("-"), b -> { zoom = Math.max(.75F, zoom - .1F); refresh(); }));
            addRenderableWidget(new SliceButton(left + WIDTH - 22, top + 5, 14, 14, Component.literal("+"), b -> { zoom = Math.min(1.4F, zoom + .1F); refresh(); }));
        } else {
            var entries = gospel();
            gospelScroll = Math.clamp(gospelScroll, 0, Math.max(0, entries.size() - 8));
            for (int i = gospelScroll; i < Math.min(entries.size(), gospelScroll + 8); i++) {
                var entry = entries.get(i);
                addRenderableWidget(new Area(left + 8, top + 28 + (i - gospelScroll) * 16, 65, 15, entry.title(), b -> selected = entry.id()));
            }
        }
    }

    private List<Knowledge.Entry> gospel() { return KnowledgeClient.entries().stream().filter(e -> !e.researchable()).toList(); }
    private boolean known(String id) { return KnowledgeClient.progress().unlocked().contains(id); }

    @Override public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        this.mouseX = mouseX;
        this.mouseY = mouseY;
        for (var entry : nodeButtons.entrySet()) {
            var position = nodes.get(entry.getKey());
            var button = entry.getValue();
            button.setX((int)nodeX(position) - 13); button.setY((int)nodeY(position) - 13);
            button.visible = button.getY() >= top + 42 && button.getY() + 26 <= top + 137
                    && button.getX() >= left + 5 && button.getX() + 26 <= left + WIDTH - 5;
        }
        super.extractRenderState(graphics, mouseX, mouseY, partialTick);
        UiTextures.panel(graphics, left, top, WIDTH, HEIGHT);
        text(graphics, tree ? "Knowledge Tree" : "Gospel of Knowledge", left + 9, top + 7, 0xFFF1DBAB, .7F);
        text(graphics, "Points: " + KnowledgeClient.progress().points(), left + 9, top + 18, 0xFF9BD9FF, .6F);
        tab(graphics, 11, !tree, "minecraft:written_book");
        tab(graphics, 39, tree, "minecraft:knowledge_book");
        if (tree) drawTree(graphics, mouseX, mouseY);
        else drawGospel(graphics);
        if (tree) text(graphics, "Drag or scroll to explore", left + 10, top + 136, 0xFFB1BCCB, .45F);
        if (tree && research != null) {
            var node = KnowledgeClient.entries().stream().filter(e -> e.id().equals(selected)).findFirst().orElse(null);
            research.active = node != null && !known(node.id()) && KnowledgeClient.progress().points() >= node.cost()
                    && KnowledgeClient.progress().unlocked().containsAll(node.requires());
            research.setMessage(Component.literal(node == null ? "Select a research node" : known(node.id()) ? "Already researched" : "Research: " + node.cost() + " KP"));
        }
        for (var widget : renderables) widget.extractRenderState(graphics, mouseX, mouseY, partialTick);
    }

    private void tab(GuiGraphicsExtractor graphics, int y, boolean active, String icon) {
        graphics.blit(RenderPipelines.GUI_TEXTURED, active ? SELECTED : TAB, left + WIDTH - (active ? 3 : 4), top + y, 0, 0, 29, 25, 29, 25);
        graphics.item(new ItemStack(BuiltInRegistries.ITEM.getValue(Identifier.parse(icon))), left + WIDTH + 4, top + y + 4);
    }

    private void drawGospel(GuiGraphicsExtractor graphics) {
        var entries = gospel();
        graphics.fill(left + 75, top + 28, left + 76, top + 158, 0x505C6471);
        for (int i = gospelScroll; i < Math.min(entries.size(), gospelScroll + 8); i++) {
            var entry = entries.get(i);
            int y = top + 28 + (i - gospelScroll) * 16;
            if (entry.id().equals(selected)) graphics.fill(left + 7, y, left + 73, y + 15, 0x306DA8FF);
            text(graphics, font.plainSubstrByWidth(known(entry.id()) ? entry.title() : "??? Unknown fragment", 124), left + 10, y + 4, known(entry.id()) ? 0xFFECE2C7 : 0xFF80858E, .5F);
        }
        var entry = entries.stream().filter(e -> e.id().equals(selected)).findFirst().orElse(null);
        String title = entry == null ? "The collective gospel" : known(entry.id()) ? entry.title() : "Unknown knowledge";
        wrapped(graphics, title, left + 82, top + 31, 86, 0xFFF1DBAB, .65F);
        String body = entry == null ? "Collect books in the dungeon and claim them at the Archive Keeper. Missing fragments remain unknown until discovered. Repeated fragments become knowledge points." : !known(entry.id()) ? "A fragment is missing. Search the dungeon for its book." : entry.category().label() + "\n\n" + entry.text();
        graphics.enableScissor(left + 80, top + 53, left + WIDTH - 6, top + 157);
        wrapped(graphics, body, left + 82, top + 54, 86, 0xFFD8D8DC, .6F);
        graphics.disableScissor();
    }

    private void drawTree(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        for (int i = 0; i < BRANCHES.size(); i++) text(graphics, BRANCHES.get(i), left + 6 + i * 43, top + 32, 0xFFABB9CA, .5F);
        graphics.enableScissor(left + 5, top + 42, left + WIDTH - 5, top + 137);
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
        if (tree && event.button() == 0 && mouseX >= left + 5 && mouseX < left + WIDTH - 5 && mouseY >= top + 42 && mouseY < top + 137) { panY = Math.clamp(panY + (float)dy, -240, 0); panX = Math.clamp(panX + (float)dx, -80, 80); return true; }
        return super.mouseDragged(event, dx, dy);
    }
    @Override public boolean mouseScrolled(double x, double y, double horizontal, double vertical) {
        if (x < left || x >= left + WIDTH || y < top || y >= top + HEIGHT) return false;
        if (tree) panY = Math.clamp(panY + (float)vertical * 15, -240, 0);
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

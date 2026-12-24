package com.revilodev.avarice.client.ui;

import com.revilodev.avarice.workshop.StationMenu;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import java.util.*;

public final class StationScreen extends AbstractContainerScreen<StationMenu> {
    private int listOffset, gearOffset, detailOffset;
    private boolean draggingScroll;
    private Button npcStatus;
    private final Spin current = new Spin(), result = new Spin();
    public StationScreen(StationMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, 360, 230); inventoryLabelY = titleLabelY = 10000;
    }
    private int currentX() { return menu.kind == 2 ? 68 : 197; }
    private int resultX() { return menu.kind == 2 ? 194 : 276; }
    private int previewSize() { return menu.kind == 2 ? (menu.choices.size() > 1 ? 92 : 116) : 76; }
    private int listX() { return menu.kind < 2 ? 68 : 52; }
    private int listWidth() { return menu.kind < 2 ? 119 : 98; }
    @Override protected void init() {
        super.init();
        npcStatus = addRenderableWidget(Button.builder(Component.literal("NPC: " + menu.npcStatus().label()), b -> send(6000))
                .bounds(leftPos + 232, topPos + 6, 120, 18).build());
        npcStatus.setTooltip(net.minecraft.client.gui.components.Tooltip.create(Component.literal("NPC status: Wander / Stationary / Off")));
        listOffset = Math.clamp(listOffset, 0, Math.max(0, menu.choices.size() - 7));
        gearOffset = Math.clamp(gearOffset, 0, Math.max(0, menu.targets.size() - (menu.kind < 2 ? 10 : 4)));
        int visible = menu.kind < 2 ? 10 : 4;
        for (int i = gearOffset; i < Math.min(menu.targets.size(), gearOffset + visible); i++) {
            int index = i, local = i - gearOffset;
            int x = menu.kind < 2 ? 7 + local % 2 * 28 : 9;
            int y = menu.kind < 2 ? 30 + local / 2 * 34 : 33 + local * 43;
            var button = addRenderableWidget(new GearButton(leftPos + x, topPos + y, menu.targets.get(i).item(), menu.target == i, b -> send(100 + index)));
            button.setTooltip(net.minecraft.client.gui.components.Tooltip.create(Component.literal(menu.targets.get(i).text())));
        }
        for (int i = listOffset; menu.kind != 2 && i < Math.min(menu.choices.size(), listOffset + 7); i++) {
            int index = i;
            var label = menu.choices.get(i).text();
            addRenderableWidget(Button.builder(Component.literal(font.plainSubstrByWidth(label, listWidth() - 8)), b -> send((menu.kind < 2 ? 4000 : 2000) + index))
                        .bounds(leftPos + listX(), topPos + 32 + (i - listOffset) * 23, listWidth(), 22).build())
                    .setTooltip(net.minecraft.client.gui.components.Tooltip.create(Component.literal(label)));
        }
        if (menu.kind == 2 && menu.choices.size() > 1) {
            for (int i = 0; i < menu.choices.size(); i++) {
                int choice = i;
                var stack = menu.choices.get(i).item();
                var button = addRenderableWidget(Button.builder(Component.literal(font.plainSubstrByWidth(stack.getHoverName().getString(), 80)), b -> send(2000 + choice))
                        .bounds(leftPos + 57 + i * 98, topPos + 128, 95, 20).build());
                button.active = menu.selected != i;
            }
        }
        var apply = addRenderableWidget(Button.builder(Component.literal(menu.kind < 2 ? "Apply" : menu.kind == 2 ? "Upgrade" : "Forge"), b -> send(1))
                .bounds(leftPos + (menu.kind == 2 ? 123 : 211), topPos + (menu.kind == 2 ? 151 : 128), 135, 22).build());
        apply.active = !menu.after.isEmpty();
    }
    public void refreshView() { detailOffset = 0; rebuildWidgets(); }
    private void send(int id) { if (minecraft.gameMode != null) minecraft.gameMode.handleInventoryButtonClick(menu.containerId, menu.command(id)); }
    private int scrollX() { return leftPos + listX() + listWidth() + 2; }
    private int thumbHeight() { return Math.max(14, 161 * 7 / Math.max(7, menu.choices.size())); }
    @Override public boolean mouseClicked(MouseButtonEvent event, boolean twice) {
        if (menu.kind != 2 && menu.choices.size() > 7 && event.button() == 0 && event.x() >= scrollX() && event.x() < scrollX() + 6 && event.y() >= topPos + 32 && event.y() < topPos + 193) {
            draggingScroll = true; scrollTo(event.y()); return true;
        }
        if (menu.kind < 2 && event.button() == 1 && event.x() >= leftPos + listX() && event.x() < leftPos + listX() + listWidth() && event.y() >= topPos + 32 && event.y() < topPos + 193) {
            int index = listOffset + ((int)event.y() - topPos - 32) / 23;
            if (index < menu.choices.size()) { send(2000 + index); return true; }
        }
        return super.mouseClicked(event, twice);
    }
    private void scrollTo(double y) {
        listOffset = Math.clamp((int)Math.round((y - topPos - 32 - thumbHeight() / 2D) / (161 - thumbHeight()) * Math.max(0, menu.choices.size() - 7)), 0, Math.max(0, menu.choices.size() - 7));
        rebuildWidgets();
    }
    @Override public boolean mouseDragged(MouseButtonEvent event, double x, double y) { if (draggingScroll) { scrollTo(event.y()); return true; } return super.mouseDragged(event, x, y); }
    @Override public boolean mouseReleased(MouseButtonEvent event) { if (draggingScroll) { draggingScroll = false; return true; } return super.mouseReleased(event); }
    @Override public void extractBackground(GuiGraphicsExtractor g, int mx, int my, float partial) {
        if (npcStatus != null) npcStatus.setMessage(Component.literal("NPC: " + menu.npcStatus().label()));
        extractBlurredBackground(g); super.extractBackground(g, mx, my, partial);
        UiTextures.panel(g, leftPos, topPos, imageWidth, imageHeight);
        g.text(font, title, leftPos + 8, topPos + 8, 0xFFF3D78A, true);
        if (menu.kind != 2) small(g, menu.kind < 2 ? "Effects: inventory + stash" : "Weapon shapes", listX(), 23, 0xFFAAAAAA, .65F);
        small(g, "Current", currentX() + (menu.kind == 2 ? 42 : 4), 24, 0xFFAAAAAA, .7F);
        small(g, "Result", resultX() + (menu.kind == 2 ? 44 : 12), 24, 0xFFF3D78A, .7F);
        current.draw(g, menu.before, leftPos + currentX(), topPos + 31, previewSize());
        result.draw(g, menu.after.isEmpty() ? menu.before : menu.after, leftPos + resultX(), topPos + 31, previewSize());
        if (menu.kind >= 2) {
            for (int i = 0; i < Math.min(4, menu.targets.size() - gearOffset); i++) {
                String label = menu.targets.get(i + gearOffset).text();
                if (menu.kind == 3) label = label.split(":", 2)[0];
                else if (menu.targets.get(i + gearOffset).item().getItem() instanceof com.revilodev.avarice.item.MagnetItem) label = "Magnet";
                else if (menu.targets.get(i + gearOffset).item().getItem() instanceof com.revilodev.avarice.item.PaxelItem) label = "Paxel";
                else label = label.split(":", 2)[0];
                small(g, font.plainSubstrByWidth(label, 60), 7, 62 + i * 43, 0xFFCDD4DE, .55F);
            }
        }
        if (menu.kind == 2) {
            int y = 181 - detailOffset * 10;
            g.enableScissor(leftPos + 55, topPos + 177, leftPos + 351, topPos + 224);
            for (String line : menu.message.split("\\n")) {
                var cost = java.util.regex.Pattern.compile("^(\\d+) .*\\(have (\\d+)\\)$").matcher(line);
                int color = cost.matches() ? (Long.parseLong(cost.group(2)) >= Long.parseLong(cost.group(1)) ? 0xFF72D98A : 0xFFFF7373) : 0xFFCDDCD1;
                for (var text : font.split(Component.literal(line), 360)) {
                    small(g, text, 190 - (int)(font.width(text) * .75F / 2), y, color, .75F);
                    y += 10;
                }
            }
            g.disableScissor();
        } else {
            int y = 159 - detailOffset * 9;
            g.enableScissor(leftPos + 200, topPos + 157, leftPos + 351, topPos + 222);
            for (var line : font.split(Component.literal(menu.message), 198)) { small(g, line, 201, y, 0xFFCDDCD1, .72F); y += 9; }
            g.disableScissor();
        }
        if (menu.kind < 2) small(g, "Click: apply  /  Right click: preview", listX(), 205, 0xFFAAAAAA, .55F);
        if (menu.kind != 2 && menu.choices.size() > 7) {
            int x = scrollX(), thumb = thumbHeight(), y0 = topPos + 32 + (161 - thumb) * listOffset / Math.max(1, menu.choices.size() - 7);
            g.fill(x, topPos + 32, x + 5, topPos + 193, 0xFF151820); g.fill(x, y0, x + 5, y0 + thumb, draggingScroll ? 0xFFEAD197 : 0xFF8293AA);
        }
    }
    private void small(GuiGraphicsExtractor g, String text, int x, int y, int color, float scale) { small(g, Component.literal(text).getVisualOrderText(), x, y, color, scale); }
    private void small(GuiGraphicsExtractor g, net.minecraft.util.FormattedCharSequence text, int x, int y, int color, float scale) { g.pose().pushMatrix(); g.pose().translate(leftPos + x, topPos + y); g.pose().scale(scale); g.text(font, text, 0, 0, color, false); g.pose().popMatrix(); }
    @Override protected void extractLabels(GuiGraphicsExtractor g, int mx, int my) { }
    @Override protected void extractTooltip(GuiGraphicsExtractor g, int mx, int my) {
        super.extractTooltip(g, mx, my);
        if (menu.kind != 2 && mx >= leftPos + listX() && mx < scrollX() && my >= topPos + 32 && my < topPos + 193) {
            int index = listOffset + (my - topPos - 32) / 23;
            if (index < menu.choices.size()) {
                var stack = menu.choices.get(index).item();
                var lines = new ArrayList<>(getTooltipFromContainerItem(stack));
                if (menu.kind < 2) for (var type : net.revilodev.runic.stat.RuneStats.get(stack).view().keySet()) {
                    int count = net.revilodev.runic.stat.RuneStacking.count(menu.before, type);
                    lines.add(Component.literal(String.format(Locale.ROOT, "Next rune contributes %.1f%% of its roll.", net.revilodev.runic.stat.RuneStacking.multiplier(count) * 100)).withStyle(net.minecraft.ChatFormatting.RED));
                }
                g.setTooltipForNextFrame(font, lines, Optional.empty(), stack, mx, my);
            }
        }
        if (mx >= leftPos + resultX() && mx < leftPos + resultX() + previewSize() && my >= topPos + 31 && my < topPos + 31 + previewSize() && !menu.after.isEmpty()) {
            var lines = menu.kind < 2 ? net.revilodev.runic.screen.custom.ArtisansWorkbenchPreviewTooltip.build(menu.before, menu.after) : List.<Component>of();
            if (lines.isEmpty()) lines = getTooltipFromContainerItem(menu.after);
            g.setTooltipForNextFrame(font, lines, Optional.empty(), menu.after, mx, my);
        } else if (mx >= leftPos + currentX() && mx < leftPos + currentX() + previewSize() && my >= topPos + 31 && my < topPos + 31 + previewSize() && !menu.before.isEmpty()) g.setTooltipForNextFrame(font, menu.before, mx, my);
    }
    @Override public boolean mouseScrolled(double x, double y, double horizontal, double vertical) {
        if (x < leftPos || x > leftPos + imageWidth || y < topPos || y > topPos + imageHeight) return false;
        int step = vertical > 0 ? -1 : 1;
        if (x >= leftPos + (menu.kind == 2 ? 55 : 197)) { detailOffset = Math.clamp(detailOffset + step, 0, 40); return true; }
        if (x >= leftPos + listX()) listOffset = Math.clamp(listOffset + step, 0, Math.max(0, menu.choices.size() - 7));
        else gearOffset = Math.clamp(gearOffset + step, 0, Math.max(0, menu.targets.size() - (menu.kind < 2 ? 10 : 4)));
        rebuildWidgets(); return true;
    }
    private static final class Spin {
        private net.minecraft.world.entity.item.ItemEntity entity;
        void draw(GuiGraphicsExtractor g, ItemStack stack, int x, int y, int size) {
            var mc = net.minecraft.client.Minecraft.getInstance();
            if (stack.isEmpty() || mc.level == null) return;
            if (entity == null || entity.level() != mc.level) {
                entity = new net.minecraft.world.entity.item.ItemEntity(mc.level, 0, 0, 0, stack.copyWithCount(1));
                // previews need an id for model extraction without joining the world
                entity.setId(-1);
            }
            entity.setItem(stack.copyWithCount(1));
            var state = mc.getEntityRenderDispatcher().extractEntity(entity, 0);
            float angle = (System.nanoTime() % 12_000_000_000L) / 12_000_000_000F * (float)Math.PI * 2;
            g.entity(state, size * .9F, new org.joml.Vector3f(0, .12F, 0), new org.joml.Quaternionf().rotationZ((float)Math.PI).rotateY(angle), null, x, y, x + size, y + size);
        }
    }
    private static final class GearButton extends Button {
        private final ItemStack item; private final boolean selected;
        GearButton(int x, int y, ItemStack item, boolean selected, OnPress press) { super(x, y, 26, 26, Component.empty(), press, DEFAULT_NARRATION); this.item = item; this.selected = selected; }
        @Override protected void extractContents(GuiGraphicsExtractor g, int mx, int my, float partial) { g.fill(getX(), getY(), getX() + 26, getY() + 26, selected ? 0xFF947A43 : isHoveredOrFocused() ? 0xFF66635D : 0xFF333941); g.item(item, getX() + 5, getY() + 5); }
    }
}

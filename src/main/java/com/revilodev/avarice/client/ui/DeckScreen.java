package com.revilodev.avarice.client.ui;

import com.revilodev.avarice.dungeon.DeckMenu;
import com.revilodev.avarice.dungeon.DungeonDeck;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Inventory;

public final class DeckScreen extends AbstractContainerScreen<DeckMenu> {
    private static long lastUpdate;
    private static long opening;
    private static boolean modifications;
    private static int handOffset, deckOffset, effectsOffset;
    private int dragging = -1;
    private boolean fromHand;
    private boolean moved;
    private double pickupX, pickupY;
    private long pickupStarted;
    private float grabX, grabY;
    private int pointerX, pointerY;
    private float cardWidth, cardHeight;
    private int visible;
    private float handY, deckY, panelY;
    private final java.util.Map<String, float[]> positions = new java.util.HashMap<>();
    private static final java.util.Map<String, float[]> previous = new java.util.HashMap<>();
    private long frame;

    public DeckScreen(DeckMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, 340, 230);
        inventoryLabelY = titleLabelY = 10000;
        long now = System.nanoTime();
        if (now - lastUpdate > 2_000_000_000L) {
            opening = now; handOffset = deckOffset = effectsOffset = 0; modifications = false; previous.clear();
        }
        frame = now;
    }

    @Override protected void init() {
        super.init();
        cardWidth = Math.min(58, Math.max(30, (height - 95) / 4f));
        cardHeight = cardWidth * 103 / 76;
        visible = Math.max(1, (int)((Math.min(600, width - 24) + 4) / (cardWidth + 4)));
        handY = Math.max(28, height / 2f - 39);
        panelY = Math.min(height - cardHeight - 60, handY + cardHeight + 14);
        handY = Math.min(handY, panelY - cardHeight - 14);
        deckY = panelY + 24;
        handOffset = Math.min(handOffset, Math.max(0, menu.hand().size() - visible));
        deckOffset = Math.min(deckOffset, Math.max(0, menu.deck().size() - visible));
        addRenderableWidget(Button.builder(Component.literal("Modifications"), b -> modifications = !modifications).bounds(width - 116, 8, 108, 20).build());
        var confirm = addRenderableWidget(Button.builder(Component.literal("Confirm deck"), b -> send(2048)).bounds(width / 2 - 55, height - 26, 110, 20).build());
        confirm.active = menu.editable();
    }

    private float x(int local, int count) {
        int shown = Math.min(visible, count);
        return (width - shown * cardWidth - Math.max(0, shown - 1) * 4) / 2f + local * (cardWidth + 4);
    }
    private int hit(boolean hand, double mx, double my) {
        var cards = hand ? menu.hand() : menu.deck();
        int offset = hand ? handOffset : deckOffset;
        float y = hand ? handY : deckY;
        if (my < y || my >= y + cardHeight) return -1;
        for (int local = Math.min(visible, cards.size() - offset) - 1; local >= 0; local--)
            if (mx >= x(local, hand ? cards.size() - offset : menu.capacity() - offset) && mx < x(local, hand ? cards.size() - offset : menu.capacity() - offset) + cardWidth) return offset + local;
        return -1;
    }
    public boolean holdingCard() { return dragging >= 0; }
    public boolean cardInput(double x, double y) {
        return holdingCard() || menu.editable() && (!modifications || x < width - overlayWidth())
                && (hit(true, x, y) >= 0 || hit(false, x, y) >= 0);
    }
    @Override public boolean mouseClicked(MouseButtonEvent event, boolean twice) {
        if (dragging >= 0 && event.button() == 0) return drop(event);
        if (modifications && event.x() > width - overlayWidth() && event.y() > 30) return true;
        if (menu.editable() && event.button() == 0 && elapsed() > .85f) {
            for (boolean hand : new boolean[]{true, false}) {
                int index = hit(hand, event.x(), event.y());
                if (index >= 0) {
                    dragging = index; fromHand = hand;
                    moved = false; pickupX = event.x(); pickupY = event.y();
                    pickupStarted = System.nanoTime();
                    setDragging(true);
                    grabX = (float)event.x() - x(index - (hand ? handOffset : deckOffset), (hand ? menu.hand().size() - handOffset : menu.capacity() - deckOffset));
                    grabY = (float)event.y() - (hand ? handY : deckY);
                    return true;
                }
            }
        }
        return super.mouseClicked(event, twice);
    }
    @Override public boolean mouseReleased(MouseButtonEvent event) {
        if (dragging < 0) return super.mouseReleased(event);
        if (!moved) return true;
        return drop(event);
    }
    private boolean drop(MouseButtonEvent event) {
        setDragging(false);
        if (modifications && event.x() > width - overlayWidth() && event.y() > 30) { dragging = -1; return true; }
        if (event.y() >= panelY && event.y() < height - 30 && (!modifications || event.x() < width - overlayWidth())) {
            int target = -1;
            for (int local = 0; local < visible && deckOffset + local < menu.capacity(); local++) {
                float slotX = x(local, menu.capacity() - deckOffset);
                if (event.x() >= slotX && event.x() < slotX + cardWidth) { target = Math.min(menu.deck().size(), deckOffset + local); break; }
            }
            if (target < 0) target = Math.min(menu.deck().size(), deckOffset + visible);
            else if (target < menu.deck().size() && event.x() > x(target - deckOffset, menu.capacity() - deckOffset) + cardWidth / 2) target++;
            if (!fromHand || menu.deck().size() < menu.capacity()) send(4096 + (fromHand ? 512 * 513 : 0) + dragging * 513 + target);
        } else if (!fromHand && event.y() < panelY && event.y() > 25) send(512 + dragging);
        dragging = -1;
        return true;
    }
    @Override public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
        if (dragging < 0) return super.mouseDragged(event, dx, dy);
        if (Math.hypot(event.x() - pickupX, event.y() - pickupY) > 4) moved = true;
        pointerX = (int)event.x();
        pointerY = (int)event.y();
        return true;
    }
    @Override public boolean mouseScrolled(double mx, double my, double sx, double sy) {
        if (sy == 0) return super.mouseScrolled(mx, my, sx, sy);
        if (menu.editable() && dragging < 0 && elapsed() > 1.1f && (!modifications || mx < width - overlayWidth())) {
            int handCard = hit(true, mx, my);
            int deckCard = hit(false, mx, my);
            if (sy < 0 && handCard >= 0) { if (menu.deck().size() < menu.capacity()) send(4096 + 512 * 513 + handCard * 513 + menu.deck().size()); return true; }
            if (sy > 0 && deckCard >= 0) { send(512 + deckCard); return true; }
        }
        int delta = sy > 0 ? -1 : 1;
        if (modifications && mx > width - overlayWidth()) effectsOffset = Math.clamp(effectsOffset + delta, 0, DungeonDeck.CardType.values().length - 1);
        else if (my < panelY) handOffset = Math.clamp(handOffset + delta, 0, Math.max(0, menu.hand().size() - visible));
        else deckOffset = Math.clamp(deckOffset + delta, 0, Math.max(0, menu.deck().size() - visible));
        return true;
    }
    private void send(int button) {
        lastUpdate = System.nanoTime();
        previous.clear(); previous.putAll(positions);
        if (dragging >= 0) previous.put(key(fromHand, dragging), new float[]{pointerX - grabX, pointerY - grabY});
        if (minecraft.gameMode != null) minecraft.gameMode.handleInventoryButtonClick(menu.containerId, button);
    }
    private float elapsed() { return (System.nanoTime() - opening) / 1_000_000_000f; }
    private String key(boolean hand, int index) {
        var cards = hand ? menu.hand() : menu.deck();
        var card = cards.get(index);
        int copy = 0;
        for (var c : menu.hand()) { if (c.equals(card)) copy++; }
        // retain motion across server snapshots without assigning client card identities
        int occurrence = 0;
        for (int i = 0; i < index; i++) if (cards.get(i).equals(card)) occurrence++;
        return card.toString() + ":" + (hand ? occurrence : copy + occurrence);
    }
    @Override public void extractBackground(GuiGraphicsExtractor g, int mx, int my, float partial) {
        super.extractBackground(g, mx, my, partial);
        lastUpdate = System.nanoTime();
        pointerX = mx; pointerY = my;
        float elapsed = elapsed();
        float slide = Math.clamp((elapsed - .75f) / .4f, 0, 1);
        slide = 1 - (float)Math.pow(1 - slide, 3);
        int top = Math.round(height + (panelY - height) * slide);
        UiTextures.panel(g, 4, top, width - 8, height - top + 4);

        g.text(font, "DECK  " + menu.deck().size() + " / " + menu.capacity() + "   scroll to browse", 12, top + 8, 0xFFF3D78A, true);
        float dt = Math.min(.1f, (System.nanoTime() - frame) / 1_000_000_000f); frame = System.nanoTime();
        drawArea(g, true, handY, elapsed, dt);
        drawSlots(g, deckY + top - panelY);
        drawArea(g, false, deckY + top - panelY, elapsed, dt);
        if (dragging >= 0) {
            g.fill(mx - (int)grabX + 3, my - (int)grabY + 5, mx - (int)grabX + (int)cardWidth + 3, my - (int)grabY + (int)cardHeight + 5, 0x60000000);
            float lift = 1 - (float)Math.exp(-(System.nanoTime() - pickupStarted) / 70_000_000.0);
            float floatY = (float)Math.sin((System.nanoTime() - pickupStarted) / 250_000_000.0) * 1.2f;
            drawCard(g, (fromHand ? menu.hand() : menu.deck()).get(dragging), mx - grabX, my - grabY - 6 * lift + floatY, 1 + .09f * lift);
        }
        if (modifications) drawEffects(g);
    }
    private void drawArea(GuiGraphicsExtractor g, boolean hand, float y, float elapsed, float dt) {
        var cards = hand ? menu.hand() : menu.deck(); int offset = hand ? handOffset : deckOffset;
        for (int local = 0; local < visible && local + offset < cards.size(); local++) {
            int index = local + offset;
            float tx = x(local, hand ? cards.size() - offset : menu.capacity() - offset), ty = y;
            String key = key(hand, index);
            var pos = positions.computeIfAbsent(key, k -> previous.containsKey(k) ? previous.get(k).clone() : new float[]{tx, hand && elapsed < .8f ? -cardHeight : ty});
            float progress = Math.clamp((elapsed - local * .06f) / .42f, 0, 1);
            if (hand && elapsed < .85f) pos[1] = -cardHeight + (y + cardHeight) * (1 - (float)Math.pow(1 - progress, 4));
            else { float speed = 1 - (float)Math.exp(-18 * dt); pos[0] += (tx - pos[0]) * speed; pos[1] += (ty - pos[1]) * speed; }
            if (dragging == index && fromHand == hand) continue;
            boolean hover = hit(hand, pointerX, pointerY) == index && dragging < 0;
            drawCard(g, cards.get(index), pos[0], pos[1] - (hover ? 5 : 0), hover ? 1.035f : 1);
        }
    }
    private void drawCard(GuiGraphicsExtractor g, DungeonDeck.Card card, float x, float y, float scale) {
        int color = switch(card.rarity()) { case COMMON -> 0xFFBAB4AD; case UNCOMMON -> 0xFF78CB83; case RARE -> 0xFF75AFFF; case EPIC -> 0xFFD78BFA; case LEGENDARY -> 0xFFFFD06F; };
        g.pose().pushMatrix(); g.pose().translate(x, y); g.pose().scale(cardWidth / 76 * scale);
        var frame = Identifier.parse("avarice:textures/gui/cards/stat-card.png");
        g.blit(RenderPipelines.GUI_TEXTURED, frame, 0, 0, 0, 0, 76, 103, 76, 103);
        g.pose().pushMatrix(); g.pose().translate(6, 3); g.pose().scale(4);
        g.blit(RenderPipelines.GUI_TEXTURED, Identifier.parse("avarice:textures/gui/icons/" + card.positive().icon() + ".png"), 0, 0, 0, 0, 16, 16, 16, 16);
        g.pose().popMatrix();
        centered(g, card.rarity().name(), 70, color, .7f);
        centered(g, card.effectText(card.positive()), 82, 0xFFABEBB1, .5f);
        centered(g, card.negative() == null ? "No drawback" : "- " + card.negative().title() + " +" + card.strength() * card.negative().percentPerCopy() + "%", 93, card.negative() == null ? 0xFFF3D78A : 0xFFF19B9B, .5f);
        g.pose().popMatrix();
    }
    private void centered(GuiGraphicsExtractor g, String text, int y, int color, float scale) {
        g.pose().pushMatrix(); g.pose().translate(38, y); g.pose().scale(scale);
        g.text(font, text, -font.width(text) / 2, 0, color, true); g.pose().popMatrix();
    }
    private void drawSlots(GuiGraphicsExtractor g, float y) {
        for (int local = 0; local < visible && deckOffset + local < menu.capacity(); local++) {
            float x = x(local, menu.capacity() - deckOffset);
            boolean target = dragging >= 0 && pointerX >= x && pointerX < x + cardWidth && pointerY >= panelY && pointerY < height - 30;
            int color = target && (!fromHand || menu.deck().size() < menu.capacity()) ? 0x8066AA88 : 0x50000000;
            g.fill((int)x, (int)y, (int)(x + cardWidth), (int)(y + cardHeight), color);
            g.fill((int)x + 1, (int)y + 1, (int)(x + cardWidth) - 1, (int)y + 2, target ? 0xFFB6D5AA : 0x555C5366);
        }
    }
    private int overlayWidth() { return Math.min(190, width / 2); }
    private void drawEffects(GuiGraphicsExtractor g) {
        int x = width - overlayWidth();
        UiTextures.panel(g, x, 31, overlayWidth(), height - 35);
        g.text(font, "DECK MODIFICATIONS", x + 8, 40, 0xFFF3D78A, true);
        var totals = new java.util.EnumMap<DungeonDeck.CardType, Integer>(DungeonDeck.CardType.class);
        for(var card : menu.deck()) {
            int value = card.positive().flat() ? 1 : card.strength() * card.positive().percentPerCopy();
            totals.merge(card.positive(), value, Integer::sum);
            if(card.negative() != null) totals.merge(card.negative(), card.strength() * card.negative().percentPerCopy(), Integer::sum);
        }
        int row = 0, skip = effectsOffset;
        for(var entry : totals.entrySet()) {
            if(skip-- > 0) continue;
            int y = 58 + row++ * 19; if(y > height - 28) break;
            boolean rank = entry.getKey().flat();
            String text = entry.getKey().negative() ? "- " + entry.getKey().title() + " +" + entry.getValue() + "%" : "+ " + entry.getValue() + (rank ? " " : "% ") + entry.getKey().title();
            g.pose().pushMatrix(); g.pose().translate(x + 8, y); g.pose().scale(.75f);
            g.text(font, text, 0, 0, entry.getKey().negative() ? 0xFFF19B9B : 0xFFABEBB1, false); g.pose().popMatrix();
        }
        if(totals.isEmpty()) g.text(font, "No cards equipped", x + 8, 60, 0xFFBFB8C7, false);
    }
    @Override protected void extractLabels(GuiGraphicsExtractor g, int x, int y) { }
}

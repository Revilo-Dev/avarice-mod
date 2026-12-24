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
    private float effectsSlide;
    private static boolean revealReady;
    private final boolean handoff;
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
        handoff = revealReady;
        revealReady = false;
        if (handoff) opening = now - 750_000_000L;
        else if (now - lastUpdate > 2_000_000_000L) {
            opening = now; handOffset = deckOffset = effectsOffset = 0; modifications = false; previous.clear();
        }
        frame = now;
    }

    @Override protected void init() {
        super.init();
        var layout = CardLayout.of(width, height);
        cardWidth = layout.cardWidth(); cardHeight = layout.cardHeight(); visible = layout.visible();
        handY = layout.handY(); panelY = layout.panelY(); deckY = panelY + 24;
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
        for (int local = Math.min(visible, cards.size() - offset) - 1; local >= 0; local--) {
            int index = offset + local;
            var position = positions.get(key(hand, index));
            float cardX = position == null ? x(local, hand ? cards.size() - offset : menu.capacity() - offset) : position[0];
            float cardY = position == null ? y : position[1];
            if (mx >= cardX && mx < cardX + cardWidth && my >= cardY - 5 && my < cardY + cardHeight) return index;
        }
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
                    pointerX = (int)event.x(); pointerY = (int)event.y();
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
        if (event.button() != 0) return false;
        moved |= Math.hypot(event.x() - pickupX, event.y() - pickupY) > 3;
        if (!moved) {
            setDragging(false);
            if (fromHand) {
                if (menu.deck().size() < menu.capacity()) send(4096 + 512 * 513 + dragging * 513 + menu.deck().size());
            } else send(512 + dragging);
            dragging = -1;
            return true;
        }
        return drop(event);
    }
    private boolean drop(MouseButtonEvent event) {
        setDragging(false);
        pointerX = (int)event.x(); pointerY = (int)event.y();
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
            if (sy > 0 && deckCard >= 0 && (com.mojang.blaze3d.platform.InputConstants.isKeyDown(com.mojang.blaze3d.platform.InputConstants.KEY_LSHIFT) || com.mojang.blaze3d.platform.InputConstants.isKeyDown(com.mojang.blaze3d.platform.InputConstants.KEY_RSHIFT))) { send(512 + deckCard); return true; }
        }
        int delta = sy > 0 ? -1 : 1;
        if (modifications && mx > width - overlayWidth()) effectsOffset = Math.clamp(effectsOffset + delta, 0, Math.max(0, DungeonDeck.CardType.values().length - 1));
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
    public static void finishDraw(java.util.List<DungeonDeck.Card> hand, int width, int height) {
        long now = System.nanoTime();
        lastUpdate = now; opening = now - 2_000_000_000L;
        revealReady = true;
        modifications = false;
        handOffset = deckOffset = effectsOffset = 0;
        previous.clear();
        var layout = CardLayout.of(width, height);
        var copies = new java.util.HashMap<DungeonDeck.Card, Integer>();
        for (int index = 0; index < hand.size(); index++) {
            var card = hand.get(index);
            int occurrence = copies.getOrDefault(card, 0);
            copies.put(card, occurrence + 1);
            previous.put(card + ":" + occurrence, new float[]{layout.x(index, hand.size(), width), layout.handY()});
        }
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
        extractBlurredBackground(g);
        super.extractBackground(g, mx, my, partial);
        lastUpdate = System.nanoTime();
        pointerX = mx; pointerY = my;
        if (dragging >= 0) moved |= Math.hypot(mx - pickupX, my - pickupY) > 3;
        float elapsed = elapsed();
        float slide = Math.clamp((elapsed - .75f) / .4f, 0, 1);
        slide = 1 - (float)Math.pow(1 - slide, 3);
        int top = Math.round(height + (panelY - height) * slide);
        UiTextures.panel(g, 4, top, width - 8, height - top + 4);

        g.text(font, "DECK  " + menu.deck().size() + " / " + menu.capacity() + "   click to add/remove   scroll to browse", 12, top + 8, 0xFFF3D78A, true);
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
        effectsSlide += ((modifications ? 1 : 0) - effectsSlide) * (1 - (float)Math.exp(-14 * dt));
        if (effectsSlide > .002F) drawEffects(g);
    }
    private void drawArea(GuiGraphicsExtractor g, boolean hand, float y, float elapsed, float dt) {
        var cards = hand ? menu.hand() : menu.deck(); int offset = hand ? handOffset : deckOffset;
        for (int local = 0; local < visible && local + offset < cards.size(); local++) {
            int index = local + offset;
            float tx = x(local, hand ? cards.size() - offset : menu.capacity() - offset), ty = y;
            String key = key(hand, index);
            var pos = positions.computeIfAbsent(key, k -> previous.containsKey(k) ? previous.get(k).clone() : new float[]{tx, hand && !handoff && elapsed < .8f ? -cardHeight : ty});
            float progress = Math.clamp((elapsed - local * .06f) / .42f, 0, 1);
            if (hand && !handoff && elapsed < .85f) pos[1] = -cardHeight + (y + cardHeight) * (1 - (float)Math.pow(1 - progress, 4));
            else { float speed = 1 - (float)Math.exp(-18 * dt); pos[0] += (tx - pos[0]) * speed; pos[1] += (ty - pos[1]) * speed; }
            if (dragging == index && fromHand == hand) continue;
            boolean hover = hit(hand, pointerX, pointerY) == index && dragging < 0;
            drawCard(g, cards.get(index), pos[0], pos[1] - (hover ? 5 : 0), hover ? 1.035f : 1);
        }
    }
    private void drawCard(GuiGraphicsExtractor g, DungeonDeck.Card card, float x, float y, float scale) {
        CardView.draw(g, font, card, x, y, cardWidth, scale);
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
        var changes = new java.util.LinkedHashMap<String, Integer>();
        var flat = new java.util.HashSet<String>();
        var ranks = new java.util.HashMap<String, Integer>();
        var adverse = new java.util.HashSet<String>();
        for (var type : DungeonDeck.CardType.values()) {
            if (type.legendaryOnly() || type == DungeonDeck.CardType.SKILLS || type == DungeonDeck.CardType.MASTERY) continue;
            changes.putIfAbsent(type.title(), 0);
            if (type.flat()) flat.add(type.title());
            if (type.negative() && !type.economyLoss()) adverse.add(type.title());
        }
        for (var effect : DungeonDeck.effects(menu.deck())) {
            var type = effect.type();
            String label = type == DungeonDeck.CardType.SKILLS ? net.revilodev.aura.skills.SkillId.valueOf(effect.target()).title()
                    : type == DungeonDeck.CardType.MASTERY ? net.revilodev.aura.abilities.AbilityId.valueOf(effect.target()).title() : type.title();
            if (minecraft.player != null && type == DungeonDeck.CardType.SKILLS) ranks.put(label, minecraft.player.getData(net.revilodev.aura.skills.SkillsAttachments.PLAYER_SKILLS).serializeNBT().getCompoundOrEmpty("l").getIntOr(effect.target(), 0));
            if (minecraft.player != null && type == DungeonDeck.CardType.MASTERY) ranks.put(label, minecraft.player.getData(net.revilodev.aura.abilities.AbilitiesAttachments.PLAYER_ABILITIES).serializeNBT().getCompoundOrEmpty("ranks").getIntOr(effect.target(), 0));
            changes.merge(label, effect.copies() * type.percentPerCopy() * (type.economyLoss() ? -1 : 1), Integer::sum);
            if (type.flat()) flat.add(label);
        }
        int row = 0, skip = effectsOffset;
        for (var entry : changes.entrySet()) {
            if (skip-- > 0) continue;
            int y = 58 + row++ * 19; if (y > height - 28) break;
            String label = entry.getKey();
            int change = entry.getValue();
            boolean absolute = flat.contains(label);
            int base = ranks.containsKey(label) ? ranks.get(label) : absolute || label.contains("Resistance") || label.contains("resistance") || label.contains("chance") || label.equals("Loot Rarity") || label.equals("Loot Chance") || label.equals("Elite Encounters") || label.equals("Enemy Leech") || label.equals("Regeneration") ? 0 : 100;
            String unit = absolute ? "" : "%";
            String value = Integer.toString(Math.max(0, base + change)) + unit;
            if (label.equals("Health") && minecraft.player != null) {
                var attribute = minecraft.player.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH);
                var bonus = attribute == null ? null : attribute.getModifier(Identifier.parse("avarice:deck_health"));
                double healthBase = minecraft.player.getMaxHealth() / (1 + (bonus == null ? 0 : bonus.amount()));
                value = String.format(java.util.Locale.ROOT, "%.1f", healthBase * Math.max(.1, 1 + change / 100.0));
            }
            String text = label + ": " + value + " (" + (change > 0 ? "+" : "") + change + unit + ")";
            int color = change == 0 ? 0xFFAAAAAA : (adverse.contains(label) ? change < 0 : change > 0) ? 0xFFABEBB1 : 0xFFF19B9B;
            g.pose().pushMatrix(); g.pose().translate(x + 8, y); g.pose().scale(.65F);
            g.text(font, text, 0, 0, color, false); g.pose().popMatrix();
        }
    }
    @Override protected void extractLabels(GuiGraphicsExtractor g, int x, int y) { }
}

package com.revilodev.avarice.client.ui;

import com.revilodev.avarice.client.ui.animation.AnimationEngine;
import com.revilodev.avarice.client.ui.animation.Easing;
import com.revilodev.avarice.dungeon.DungeonWaveMenu;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

public final class DungeonWaveScreen extends AbstractContainerScreen<DungeonWaveMenu> {
    private static final int CARD_WIDTH = 76;
    private static final int CARD_HEIGHT = 103;
    private static final int CARD_GAP = 3;
    private static final int DRAW_CARD_GAP = 4;
    private static final int DRAW_STAGGER_MS = 70;
    private static final int DRAW_DURATION_MS = 420;
    private static final Identifier DICE = texture("gui/cards/dice.png");
    private static final Identifier LOADOUT_CARD = texture("gui/cards/item-card.png");
    private static final Identifier LOADOUT_CARD_HOVER = texture("gui/cards/item-card_hovered.png");
    private static final Identifier BOOSTER_BACKGROUND = texture("gui/cards/boosterpack/booster_background.png");
    private static final Identifier BOOSTER_BACKGROUND_HOVER = texture("gui/cards/boosterpack/booster_background_hover.png");
    private static final Identifier BOOSTER_TEAR = texture("gui/cards/boosterpack/booster_tear-background.png");
    private static final Identifier STAT_CARD = texture("gui/cards/stat-card.png");
    private static final Identifier UPGRADE_CARD = texture("gui/cards/upgrade-card.png");
    private static final List<Identifier> BOOSTER_FOREGROUNDS = List.of(
            texture("gui/cards/boosterpack/booster_basic-foreground.png"),
            texture("gui/cards/boosterpack/booster_normal-foreground.png"),
            texture("gui/cards/boosterpack/booster_hard-foreground.png"),
            texture("gui/cards/boosterpack/booster_challenging-foreground.png"));
    private static final List<Identifier> MODIFIER_ICONS = List.of(
            texture("gui/cards/modifiers/more-health.png"),
            texture("gui/cards/modifiers/more-damage.png"),
            texture("gui/cards/modifiers/more-mobs.png"),
            texture("gui/cards/modifiers/more-speed.png"),
            texture("gui/cards/modifiers/more-leech.png"));

    private final AnimationEngine animations = new AnimationEngine();
    private float[] entranceProgress;
    private float focusProgress;
    private float enlargeProgress;
    private List<com.revilodev.avarice.dungeon.DungeonDeck.Card> revealedHand = List.of();
    private List<com.revilodev.avarice.dungeon.DungeonDeck.Card> pulledCards = List.of();
    private int[] pulledSlots = new int[0];
    private long shakeStarted;
    private int failedOption = -1;
    private float tearProgress;
    private float drawProgress;
    private int selectedCard = -1;
    private int pendingClick = -1;
    private int mouseX;
    private int mouseY;
    private boolean entranceStarted;
    private boolean selectionSent;
    private AnimationState animationState = AnimationState.APPEARING;

    public DungeonWaveScreen(DungeonWaveMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, 340, 230);
        inventoryLabelY = 10_000;
        titleLabelY = 10_000;
    }

    @Override
    protected void init() {
        super.init();
        entranceProgress = entranceProgress == null || entranceProgress.length != menu.options().size()
                ? new float[menu.options().size()] : entranceProgress;
        int totalWidth = menu.options().size() * CARD_WIDTH + Math.max(0, menu.options().size() - 1) * CARD_GAP;
        int startX = leftPos + (imageWidth - totalWidth) / 2;
        for (int index = 0; index < menu.options().size(); index++) {
            int optionIndex = index;
            int cardX = startX + optionIndex * (CARD_WIDTH + CARD_GAP);
            CardButton button = new CardButton(cardX, topPos + 42, CARD_WIDTH, CARD_HEIGHT, ignored -> selectOption(optionIndex));
            button.active = menu.ownerCanSelect();
            addRenderableWidget(button);
        }
        if (menu.stage() == DungeonWaveMenu.STAGE_LOADOUT && com.revilodev.avarice.client.DebugMenu.enabled())
            addRenderableWidget(Button.builder(Component.literal("Reload"), button -> {
                if (minecraft.gameMode != null) minecraft.gameMode.handleInventoryButtonClick(menu.containerId, -1);

            }).bounds(leftPos + imageWidth - 62, topPos + 151, 60, 20).build());
        if (!entranceStarted) startEntrance();

    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        this.mouseX = mouseX;
        this.mouseY = mouseY;
        animations.advanceFrame();
        super.extractRenderState(graphics, mouseX, mouseY, partialTick);
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        extractBlurredBackground(graphics);
        super.extractBackground(graphics, mouseX, mouseY, partialTick);
        boolean loadout = menu.stage() == DungeonWaveMenu.STAGE_LOADOUT;
        centered(graphics, loadout ? "Select a Loadout" : "Select booster pack", width / 2, topPos + 10, 0xFFFFE36B);
        centered(graphics, loadout ? "Your starting gear set for this run" : "Floor " + menu.floor(), width / 2, topPos + 24, 0xFFB8B8B8);
        for (int index = 0; index < menu.options().size(); index++) renderOption(graphics, index);
        if (!loadout) {
            String wallet = "Coins: " + wallet();
            int shake = Math.round(shake());
            CoinWallet.text(graphics, font, wallet, width - 10 - font.width(wallet) + shake, 10, shakeStarted != 0 && System.nanoTime() - shakeStarted < 550_000_000L ? 0xFFFF7777 : 0xFFFFD56B);
        }
    }

    @Override
    protected void extractLabels(GuiGraphicsExtractor graphics, int mouseX, int mouseY) { }

    @Override
    protected void extractTooltip(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        super.extractTooltip(graphics, mouseX, mouseY);
        if (menu.stage() != DungeonWaveMenu.STAGE_LOADOUT || animationState != AnimationState.IDLE) return;
        for (int index = 0; index < menu.options().size(); index++) {
            DungeonWaveMenu.WaveOptionView option = menu.options().get(index);
            int cardX = cardX(index);
            int cardY = topPos + 42;
            ItemStack stack = hoveredGear(option, index, cardX, cardY);
            if (stack.isEmpty()) continue;
            List<Component> lines = new ArrayList<>(getTooltipFromContainerItem(stack));

            graphics.setTooltipForNextFrame(font, lines, Optional.empty(), mouseX, mouseY);
            return;
        }
    }

    private void startEntrance() {
        entranceStarted = true;
        if (menu.options().isEmpty()) {
            animationState = AnimationState.IDLE;
            return;
        }
        for (int index = 0; index < menu.options().size(); index++) {
            int optionIndex = index;
            animations.start("loadout_card_" + index, 0, 1, 520, index * 85, Easing.EASE_OUT_QUART, false, false,
                    value -> entranceProgress[optionIndex] = (float) value,
                    index == menu.options().size() - 1 ? () -> animationState = AnimationState.IDLE : null);
        }
    }

    private void renderOption(GuiGraphicsExtractor graphics, int index) {
        DungeonWaveMenu.WaveOptionView option = menu.options().get(index);
        int baseX = cardX(index);
        int baseY = topPos + 42;
        float progress = entranceProgress == null ? 1.0F : entranceProgress[index];
        int x = baseX;
        int y = Mth.floor(Mth.lerp(progress, -CARD_HEIGHT - 20.0F, baseY));
        float scale = animationState == AnimationState.IDLE && hovered(index) ? 1.06F : 1.0F;
        if (menu.stage() == DungeonWaveMenu.STAGE_BOOSTER) renderBooster(graphics, option, index, x, y, scale);
        else renderLoadout(graphics, option, index, x, y, scale);
    }

    private void renderLoadout(GuiGraphicsExtractor graphics, DungeonWaveMenu.WaveOptionView option, int index, int x, int y, float scale) {
        pose(graphics, x, y, scale, () -> {
            drawTexture(graphics, hovered(index) ? LOADOUT_CARD_HOVER : LOADOUT_CARD, 0, 0, CARD_WIDTH, CARD_HEIGHT);

            if (option.primary().isEmpty() && option.secondary().isEmpty()) {
                pose(graphics, 22, 35, 2, () -> graphics.blit(RenderPipelines.GUI_TEXTURED, DICE, 0, 0, 0, 0, 16, 16, 16, 16));
                return;
            }
            centered(graphics, option.title(), CARD_WIDTH / 2, 7, 0xFFF3D78A);
            var gear = gear(option);
            for (int slot = 0; slot < gear.length; slot++) {
                int itemX = 3 + slot * 70 / gear.length + (70 / gear.length - 12) / 2;
                int itemIndex = slot;
                pose(graphics, itemX, 27, .75F, () -> {
                    graphics.item(gear[itemIndex], 0, 0);
                    graphics.itemDecorations(font, gear[itemIndex], 0, 0);
                });
            }
            if (hovered(index) && this.mouseY < y + 50) {
                String[] labels = {"Speed", "Damage", "Control", "Defence", "Atk Spd"};
                int[] points = option.ratings();
                for (int row = 0; row < labels.length; row++) {
                    graphics.pose().pushMatrix();
                    graphics.pose().translate(5, 52 + row * 7);
                    graphics.pose().scale(.52F);
                    graphics.text(font, labels[row], 0, 0, 0xFFF4F4F4, false);
                    graphics.pose().popMatrix();
                    graphics.pose().pushMatrix();
                    graphics.pose().translate(36, 52 + row * 7);
                    graphics.pose().scale(.68F);
                    graphics.text(font, "\u2605".repeat(Math.clamp(points[row], 0, 5)) + "\u2606".repeat(5 - Math.clamp(points[row], 0, 5)), 0, 0, 0xFFFFE36B, true);
                    graphics.pose().popMatrix();
                }
                return;
            }
            ItemStack[] armor = {option.head(), option.chest(), option.legs(), option.feet()};
            for (int armorIndex = 0; armorIndex < armor.length; armorIndex++) graphics.item(armor[armorIndex], 6 + armorIndex * 16, 64);
        });
    }

    private void renderBooster(GuiGraphicsExtractor graphics, DungeonWaveMenu.WaveOptionView option, int index, int x, int y, float scale) {
        Identifier foreground = BOOSTER_FOREGROUNDS.get(Mth.clamp(option.difficulty() - 1, 0, BOOSTER_FOREGROUNDS.size() - 1));
        if (animationState == AnimationState.BOOSTER_DRAWING || animationState == AnimationState.BOOSTER_REVEALED) {
            if (index == selectedCard) drawPulledCards(graphics, foreground);
            return;
        }
        boolean animating = animationState == AnimationState.BOOSTER_ENLARGING || animationState == AnimationState.BOOSTER_MOVING || animationState == AnimationState.BOOSTER_TEARING;
        if (animating) {
            if (index != selectedCard) {
                scale *= 1 - enlargeProgress;
                if (scale <= 0) return;
            } else {
                scale = 1 + .35F * enlargeProgress;
                float originX = cardX(index) - CARD_WIDTH * (scale - 1) / 2;
                float originY = topPos + 42 - CARD_HEIGHT * (scale - 1) / 2;
                x = Math.round(Mth.lerp(focusProgress, originX, width / 2F - CARD_WIDTH * scale / 2));
                y = Math.round(Mth.lerp(focusProgress, originY, height / 2F - CARD_HEIGHT * scale / 2));
            }
        } else if (index == failedOption) x += Math.round(shake());
        if (index == selectedCard && animationState == AnimationState.BOOSTER_TEARING) drawTear(graphics, foreground, x, y, scale, Math.min(9, (int)(tearProgress * 10)));
        else {
            drawScaledTexture(graphics, hovered(index) ? BOOSTER_BACKGROUND_HOVER : BOOSTER_BACKGROUND, x, y, scale, CARD_WIDTH, CARD_HEIGHT);
            drawScaledTexture(graphics, foreground, x, y, scale, CARD_WIDTH, CARD_HEIGHT);
        }
        if (animating) return;
        int labelY = y + CARD_HEIGHT + 4;
        centered(graphics, option.title(), x + CARD_WIDTH / 2, labelY, 0xFFF3D78A);
        centered(graphics, option.description().split("\\n", 2)[0], x + CARD_WIDTH / 2, labelY + 9, 0xFFD0D0D0);
        centered(graphics, option.cost() == 0 ? "FREE" : option.cost() + " coins", x + CARD_WIDTH / 2, labelY + 18,
                option.cost() > wallet() ? 0xFFFF7777 : option.cost() == 0 ? 0xFF78E08F : 0xFFE6B85C);
    }

    private float drawDuration() { return 360 + Math.max(0, pulledCards.size() - 1) * Math.min(120, 900F / Math.max(1, pulledCards.size())); }
    private float cardProgress(int index) {
        float stagger = Math.min(120, 900F / Math.max(1, pulledCards.size()));
        return Math.clamp((drawProgress * drawDuration() - index * stagger) / 360F, 0, 1);
    }
    private void drawPulledCards(GuiGraphicsExtractor graphics, Identifier foreground) {
        var layout = CardLayout.of(width, height);
        float packScale = 1.35F * (1 - Math.clamp((drawProgress - .72F) / .28F, 0, 1));
        boolean[] incoming = new boolean[revealedHand.size()];
        for (int slot : pulledSlots) if (slot >= 0) incoming[slot] = true;
        for (int slot = 0; slot < Math.min(layout.visible(), revealedHand.size()); slot++) if (!incoming[slot])
            CardView.draw(graphics, font, revealedHand.get(slot), layout.x(slot, revealedHand.size(), width), layout.handY(), layout.cardWidth(), 1);
        drawFlights(graphics, layout, false);
        if (packScale > .01F) drawTear(graphics, foreground, Math.round(width / 2F - CARD_WIDTH * packScale / 2), Math.round(height / 2F - CARD_HEIGHT * packScale / 2), packScale, 9);
        drawFlights(graphics, layout, true);
    }
    private void drawFlights(GuiGraphicsExtractor graphics, CardLayout layout, boolean landed) {
        for (int order = 0; order < pulledCards.size(); order++) {
            float progress = cardProgress(order);
            if (progress <= 0 || (progress >= 1) != landed) continue;
            int slot = pulledSlots[order];
            if (slot < 0) continue;
            float originX = width / 2F - layout.cardWidth() / 2;
            float packTop = height / 2F - CARD_HEIGHT * 1.35F / 2;
            float peak = Math.max(12, packTop - layout.cardHeight() - 10);
            float pull = easeOutQuart(Math.clamp(progress / .45F, 0, 1));
            float travel = easeOutQuart(Math.clamp((progress - .45F) / .55F, 0, 1));
            float x = Mth.lerp(travel, originX, layout.x(Math.min(slot, layout.visible() - 1), revealedHand.size(), width));
            float y = progress < .45F ? Mth.lerp(pull, packTop + 22, peak) : Mth.lerp(travel, peak, layout.handY());
            graphics.fill((int)x + 3, (int)y + 4, (int)(x + layout.cardWidth()) + 3, (int)(y + layout.cardHeight()) + 4, 0x50000000);
            CardView.draw(graphics, font, pulledCards.get(order), x, y, layout.cardWidth(), .85F + .15F * pull);
        }
    }

    private void drawTear(GuiGraphicsExtractor graphics, Identifier foreground, int x, int y, float scale, int frame) {
        pose(graphics, x, y, scale, () -> {
            graphics.blit(RenderPipelines.GUI_TEXTURED, BOOSTER_TEAR, 0, 0, 0, frame * CARD_HEIGHT, CARD_WIDTH, CARD_HEIGHT, CARD_WIDTH, CARD_HEIGHT * 10);
            graphics.blit(RenderPipelines.GUI_TEXTURED, foreground, 0, 0, 0, 0, CARD_WIDTH, CARD_HEIGHT, CARD_WIDTH, CARD_HEIGHT);
        });
    }

    private void drawScaledTexture(GuiGraphicsExtractor graphics, Identifier texture, int x, int y, float scale, int drawWidth, int drawHeight) {
        pose(graphics, x, y, scale, () -> drawTexture(graphics, texture, 0, 0, drawWidth, drawHeight));
    }

    private void drawTexture(GuiGraphicsExtractor graphics, Identifier texture, int x, int y, int drawWidth, int drawHeight) {
        graphics.blit(RenderPipelines.GUI_TEXTURED, texture, x, y, 0, 0, drawWidth, drawHeight, CARD_WIDTH, CARD_HEIGHT);
    }

    private void pose(GuiGraphicsExtractor graphics, int x, int y, float scale, Runnable draw) {
        graphics.pose().pushMatrix();
        graphics.pose().translate(x, y);
        graphics.pose().scale(scale, scale);
        draw.run();
        graphics.pose().popMatrix();
    }

    private void selectOption(int index) {
        if (animationState != AnimationState.IDLE || selectionSent || !menu.ownerCanSelect() || index < 0 || index >= menu.options().size()) return;
        if (menu.stage() == DungeonWaveMenu.STAGE_BOOSTER && menu.options().get(index).cost() > wallet()) { fail(index); return; }
        selectedCard = pendingClick = index;
        if (menu.stage() == DungeonWaveMenu.STAGE_LOADOUT) { sendPendingClick(); return; }
        selectionSent = true;
        animationState = AnimationState.WAITING;
        if (minecraft.gameMode != null) minecraft.gameMode.handleInventoryButtonClick(menu.containerId, index);
    }
    public void purchased(com.revilodev.avarice.network.BoosterDrawPayload payload) {
        if (minecraft.player != null) {
            int revision = com.revilodev.avarice.network.ClientDevelopmentState.current().map(com.revilodev.avarice.network.ClientDevelopmentState.Snapshot::revision).orElse(0);
            com.revilodev.avarice.network.ClientDevelopmentState.apply(minecraft.player.getUUID(), revision, payload.wallet());
        }
        if (!payload.success()) { fail(payload.option()); return; }
        if (payload.option() < 0 || payload.option() >= menu.options().size()) return;
        animations.clear();
        if (entranceProgress != null) java.util.Arrays.fill(entranceProgress, 1);
        selectedCard = payload.option(); selectionSent = true;
        revealedHand = payload.hand(); pulledCards = payload.cards();
        pulledSlots = new int[pulledCards.size()];
        java.util.Arrays.fill(pulledSlots, -1);
        boolean[] used = new boolean[revealedHand.size()];
        for (int index = 0; index < pulledCards.size(); index++) for (int slot = 0; slot < revealedHand.size(); slot++)
            if (!used[slot] && revealedHand.get(slot).equals(pulledCards.get(index))) { pulledSlots[index] = slot; used[slot] = true; break; }
        animationState = AnimationState.BOOSTER_ENLARGING;
        animations.start("booster_enlarge", 0, 1, 220, 0, Easing.EASE_OUT_QUART, false, false,
                value -> enlargeProgress = (float)value, () -> {
                    animationState = AnimationState.BOOSTER_MOVING;
                    animations.start("booster_move", 0, 1, 280, 0, Easing.EASE_IN_OUT_QUAD, false, false, value -> focusProgress = (float)value, this::startTear);
                });
    }
    private void startTear() {
        animationState = AnimationState.BOOSTER_TEARING;
        animations.start("booster_tear", 0, 1, 350, 0, Easing.LINEAR, false, false, value -> tearProgress = (float)value, this::startDraw);
    }
    private void startDraw() {
        animationState = AnimationState.BOOSTER_DRAWING;
        animations.start("booster_draw", 0, 1, (long)drawDuration(), 0, Easing.LINEAR, false, false, value -> drawProgress = (float)value, () -> {
            animationState = AnimationState.BOOSTER_REVEALED;
            animations.start("booster_hold", 0, 1, 160, 0, Easing.LINEAR, false, false, ignored -> { }, () -> {
                DeckScreen.finishDraw(revealedHand, width, height);
                animationState = AnimationState.COMPLETE;
                if (menu.ownerCanSelect() && minecraft.gameMode != null) minecraft.gameMode.handleInventoryButtonClick(menu.containerId, -3);
            });
        });
    }
    private long wallet() {
        return com.revilodev.avarice.network.ClientDevelopmentState.current()
                .filter(snapshot -> minecraft.player != null && snapshot.playerId().equals(minecraft.player.getUUID()))
                .map(com.revilodev.avarice.network.ClientDevelopmentState.Snapshot::coins).orElse(menu.wallet());
    }
    private float shake() {
        float elapsed = (System.nanoTime() - shakeStarted) / 550_000_000F;
        return shakeStarted == 0 || elapsed >= 1 ? 0 : (float)Math.sin(elapsed * Math.PI * 12) * 4 * (1 - elapsed);
    }
    private void fail(int index) {
        animationState = AnimationState.IDLE; selectionSent = false; pendingClick = -1;
        failedOption = index; shakeStarted = System.nanoTime();
        minecraft.getSoundManager().play(net.minecraft.client.resources.sounds.SimpleSoundInstance.forUI(net.minecraft.sounds.SoundEvents.VILLAGER_NO, 1, .7F));
    }
    private void sendPendingClick() {
        if (selectionSent || pendingClick < 0) return;
        selectionSent = true;
        if (minecraft.gameMode != null) minecraft.gameMode.handleInventoryButtonClick(menu.containerId, pendingClick);
        pendingClick = -1;
        animationState = AnimationState.COMPLETE;
        if (menu.stage() == DungeonWaveMenu.STAGE_LOADOUT) minecraft.gui.setScreen(null);
    }
    @Override public boolean shouldCloseOnEsc() {
        return animationState == AnimationState.IDLE || animationState == AnimationState.APPEARING;
    }

    private boolean hovered(int index) {
        if (index < 0 || index >= menu.options().size() || animationState != AnimationState.IDLE) return false;
        int x = cardX(index);
        int y = topPos + 42;
        return mouseX >= x && mouseX < x + CARD_WIDTH && mouseY >= y && mouseY < y + CARD_HEIGHT;
    }

    private ItemStack hoveredGear(DungeonWaveMenu.WaveOptionView option, int index, int x, int y) {
        var gear = gear(option);
        for (int i = 0; i < gear.length; i++) {
            int itemX = x + 3 + i * 70 / gear.length + (70 / gear.length - 12) / 2;
            if (mouseX >= itemX && mouseX < itemX + 12 && mouseY >= y + 27 && mouseY < y + 39) return gear[i];
        }
        ItemStack[] armor = {option.head(), option.chest(), option.legs(), option.feet()};
        for (int i = 0; i < armor.length; i++) if (mouseX >= x + 6 + i * 16 && mouseX < x + 22 + i * 16 && mouseY >= y + 64 && mouseY < y + 80) return armor[i];
        return ItemStack.EMPTY;
    }

    private static ItemStack[] gear(DungeonWaveMenu.WaveOptionView option) {
        boolean secondaryShield = option.secondary().is(Items.SHIELD);
        boolean utilityShield = option.utility().is(Items.SHIELD) || com.revilodev.avarice.workshop.Crafting.bomb(option.utility());
        return java.util.Arrays.stream(new ItemStack[]{option.primary(), secondaryShield ? ItemStack.EMPTY : option.secondary(), utilityShield ? ItemStack.EMPTY : option.utility(),
                secondaryShield ? option.secondary() : utilityShield ? option.utility() : ItemStack.EMPTY}).filter(stack -> !stack.isEmpty()).toArray(ItemStack[]::new);
    }

    private int cardX(int index) {
        int totalWidth = menu.options().size() * CARD_WIDTH + Math.max(0, menu.options().size() - 1) * CARD_GAP;
        return (imageWidth - totalWidth) / 2 + index * (CARD_WIDTH + CARD_GAP) + leftPos;
    }

    private void smallLabel(GuiGraphicsExtractor graphics, String text, int x, int y) {
        graphics.pose().pushMatrix();
        graphics.pose().translate(x, y);
        graphics.pose().scale(.5F);
        graphics.text(font, text, 0, 0, 0xFFB8B8B8, false);
        graphics.pose().popMatrix();
    }

    private void centered(GuiGraphicsExtractor graphics, String value, int x, int y, int color) {
        graphics.pose().pushMatrix(); graphics.pose().translate(x, y); graphics.pose().scale(.8F);
        graphics.text(font, value, -font.width(value) / 2, 0, color, true); graphics.pose().popMatrix();
    }
    private void centered(GuiGraphicsExtractor graphics, Component value, int x, int y, int color) {
        graphics.pose().pushMatrix(); graphics.pose().translate(x, y); graphics.pose().scale(.8F);
        graphics.text(font, value, -font.width(value) / 2, 0, color, true); graphics.pose().popMatrix();
    }

    private static Identifier cardFrame(int index) { return index < 5 ? STAT_CARD : UPGRADE_CARD; }
    private static String cardName(int index) { var types = com.revilodev.avarice.dungeon.DungeonDeck.CardType.values(); return index >= 0 && index < types.length ? types[index].title() : "CARD"; }
    private static float easeOutQuart(float value) { return 1.0F - (float) Math.pow(1.0F - value, 4.0F); }
    private static Identifier texture(String path) { return Identifier.fromNamespaceAndPath("avarice", "textures/" + path); }

    private static final class CardButton extends Button {
        private CardButton(int x, int y, int width, int height, OnPress press) { super(x, y, width, height, Component.empty(), press, DEFAULT_NARRATION); }
        @Override protected void extractContents(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) { }
    }

    private enum AnimationState { APPEARING, IDLE, WAITING, BOOSTER_ENLARGING, BOOSTER_MOVING, BOOSTER_TEARING, BOOSTER_DRAWING, BOOSTER_REVEALED, COMPLETE }
}

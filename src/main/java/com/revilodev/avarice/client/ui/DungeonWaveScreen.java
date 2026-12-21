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
            button.active = menu.stage() == DungeonWaveMenu.STAGE_LOADOUT || menu.ownerCanSelect();
            addRenderableWidget(button);
        }
        if (menu.stage() == DungeonWaveMenu.STAGE_LOADOUT && com.revilodev.avarice.client.DebugMenu.enabled())
            addRenderableWidget(Button.builder(Component.literal("Reload"), button -> {
                if (minecraft.gameMode != null) minecraft.gameMode.handleInventoryButtonClick(menu.containerId, -1);

            }).bounds(leftPos + imageWidth - 62, topPos + 151, 60, 20).build());
        if (!entranceStarted) startEntrance();
        if (menu.stage() == DungeonWaveMenu.STAGE_BOOSTER && menu.ownerCanSelect())
            addRenderableWidget(Button.builder(Component.literal("Manage deck"), button -> {
                if (minecraft.gameMode != null) minecraft.gameMode.handleInventoryButtonClick(menu.containerId, -2);
            }).bounds(leftPos + 110, topPos + 206, 120, 20).build());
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
        super.extractBackground(graphics, mouseX, mouseY, partialTick);
        boolean loadout = menu.stage() == DungeonWaveMenu.STAGE_LOADOUT;
        centered(graphics, loadout ? "Select a Loadout" : "Select booster pack", width / 2, topPos + 10, 0xFFFFE36B);
        centered(graphics, loadout ? "Your starting gear set for this run" : "Floor " + menu.floor(), width / 2, topPos + 24, 0xFFB8B8B8);
        for (int index = 0; index < menu.options().size(); index++) renderOption(graphics, index);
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
            graphics.item(option.primary(), 19, 25);
            graphics.item(option.secondary(), 41, 25);
            smallLabel(graphics, "Utility", 8, 44);
            smallLabel(graphics, "Offhand", 40, 44);
            ItemStack utility = option.utility().is(Items.SHIELD) ? ItemStack.EMPTY : option.utility();
            ItemStack offhand = option.utility().is(Items.SHIELD) ? option.utility() : ItemStack.EMPTY;
            graphics.item(utility, 14, 50);
            graphics.item(offhand, 46, 50);
            if (!utility.isEmpty()) graphics.itemDecorations(font, utility, 14, 50);
            if (hovered(index) && this.mouseY < y + 65) {
                String[] labels = {"Speed", "Damage", "Control", "Defence", "Atk Spd"};
                int[] points = option.ratings();
                for (int row = 0; row < labels.length; row++) {
                    graphics.pose().pushMatrix();
                    graphics.pose().translate(5, 66 + row * 7);
                    graphics.pose().scale(.6F);
                    graphics.text(font, labels[row], 0, 0, 0xFFF4F4F4, false);
                    graphics.pose().popMatrix();
                    graphics.pose().pushMatrix();
                    graphics.pose().translate(36, 66 + row * 7);
                    graphics.pose().scale(.8F);
                    graphics.text(font, "\u2605".repeat(Math.clamp(points[row], 0, 5)) + "\u2606".repeat(5 - Math.clamp(points[row], 0, 5)), 0, 0, 0xFFFFE36B, true);
                    graphics.pose().popMatrix();
                }
                return;
            }
            ItemStack[] armor = {option.head(), option.chest(), option.legs(), option.feet()};
            for (int armorIndex = 0; armorIndex < armor.length; armorIndex++) graphics.item(armor[armorIndex], 6 + armorIndex * 16, 70);
        });
    }

    private void renderBooster(GuiGraphicsExtractor graphics, DungeonWaveMenu.WaveOptionView option, int index, int x, int y, float scale) {
        Identifier foreground = BOOSTER_FOREGROUNDS.get(Mth.clamp(option.difficulty() - 1, 0, BOOSTER_FOREGROUNDS.size() - 1));
        if (animationState == AnimationState.BOOSTER_DRAWING || animationState == AnimationState.BOOSTER_REVEALED) {
            if (index == selectedCard) drawPulledCards(graphics, option);
            return;
        }
        if (animationState == AnimationState.BOOSTER_FOCUSING || animationState == AnimationState.BOOSTER_TEARING) {
            if (index == selectedCard) {
                x = Mth.floor(Mth.lerp(focusProgress, x, width / 2.0F - CARD_WIDTH / 2.0F));
                y = Mth.floor(Mth.lerp(focusProgress, y, topPos + 62));
            } else scale *= 1.0F - focusProgress;
        }
        if (index == selectedCard && animationState == AnimationState.BOOSTER_TEARING) {
            drawTear(graphics, foreground, x, y, scale, Mth.floor(tearProgress * 9.0F));
        } else {
            drawScaledTexture(graphics, hovered(index) ? BOOSTER_BACKGROUND_HOVER : BOOSTER_BACKGROUND, x, y, scale, CARD_WIDTH, CARD_HEIGHT);
            drawScaledTexture(graphics, foreground, x, y, scale, CARD_WIDTH, CARD_HEIGHT);
        }
        int labelY = y + CARD_HEIGHT + 4;
        centered(graphics, option.title(), x + CARD_WIDTH / 2, labelY, 0xFFF3D78A);
        centered(graphics, option.description().split("\\n", 2)[0], x + CARD_WIDTH / 2, labelY + 9, 0xFFD0D0D0);
        centered(graphics, option.cost() == 0 ? "FREE" : option.cost() + " coins", x + CARD_WIDTH / 2, labelY + 18, option.cost() == 0 ? 0xFF78E08F : 0xFFE6B85C);
    }

    private void drawPulledCards(GuiGraphicsExtractor graphics, DungeonWaveMenu.WaveOptionView option) {
        List<Integer> cards = new ArrayList<>();
        int[] counts = option.cardCounts();
        for (int type = 0; type < counts.length; type++) for (int copy = 0; copy < Math.max(0, counts[type]); copy++) cards.add(type);
        if (cards.isEmpty()) return;
        int drawWidth = Math.min(58, Math.max(34, (imageWidth - 24 - Math.max(0, cards.size() - 1) * DRAW_CARD_GAP) / cards.size()));
        int drawHeight = Math.round(drawWidth * CARD_HEIGHT / (float) CARD_WIDTH);
        int totalWidth = cards.size() * drawWidth + Math.max(0, cards.size() - 1) * DRAW_CARD_GAP;
        int startX = leftPos + (imageWidth - totalWidth) / 2;
        int startY = topPos - drawHeight - 12;
        int targetY = topPos + 76;
        float elapsed = drawProgress * (DRAW_DURATION_MS + Math.max(0, cards.size() - 1) * DRAW_STAGGER_MS + 180.0F);
        for (int order = 0; order < cards.size(); order++) {
            int cardType = cards.get(order);
            float progress = easeOutQuart(Mth.clamp((elapsed - order * DRAW_STAGGER_MS) / DRAW_DURATION_MS, 0.0F, 1.0F));
            int targetX = startX + order * (drawWidth + DRAW_CARD_GAP);
            int x = Mth.floor(Mth.lerp(progress, leftPos + imageWidth / 2.0F - drawWidth / 2.0F, targetX));
            int y = Mth.floor(Mth.lerp(progress, startY, targetY));
            float scale = drawWidth / (float) CARD_WIDTH;
            pose(graphics, x, y, scale, () -> {
                drawTexture(graphics, cardFrame(cardType), 0, 0, CARD_WIDTH, CARD_HEIGHT);
                if (cardType < MODIFIER_ICONS.size()) graphics.blit(RenderPipelines.GUI_TEXTURED, MODIFIER_ICONS.get(cardType), 30, 14, 0, 0, 16, 16, 16, 32);
                centered(graphics, cardName(cardType), CARD_WIDTH / 2, 61, 0xFFFFFFFF);
            });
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
        if (animationState != AnimationState.IDLE || selectionSent || index < 0 || index >= menu.options().size()) return;
        if (menu.stage() == DungeonWaveMenu.STAGE_BOOSTER && !menu.ownerCanSelect()) return;
        selectedCard = index;
        pendingClick = index;
        if (menu.stage() == DungeonWaveMenu.STAGE_LOADOUT) {
            sendPendingClick();
            return;
        }
        animationState = AnimationState.BOOSTER_FOCUSING;
        animations.start("booster_focus", 0, 1, 260, 0, Easing.EASE_IN_OUT_QUAD, false, false,
                value -> focusProgress = (float) value, this::startTear);
    }

    private void startTear() {
        animationState = AnimationState.BOOSTER_TEARING;
        animations.start("booster_tear", 0, 1, 300, 0, Easing.EASE_IN_OUT_QUAD, false, false,
                value -> tearProgress = (float) value, this::startDraw);
    }

    private void startDraw() {
        sendPendingClick();
        if (selectionSent) return;
        animationState = AnimationState.BOOSTER_DRAWING;
        drawProgress = 0.0F;
        animations.start("booster_draw", 0, 1, 900, 0, Easing.EASE_OUT_QUART, false, false,
                value -> drawProgress = (float) value, this::holdDrawnCards);
    }

    private void holdDrawnCards() {
        animationState = AnimationState.BOOSTER_REVEALED;
        animations.start("booster_close", 0, 1, 1, 900, Easing.LINEAR, false, false, ignored -> { }, this::sendPendingClick);
    }

    private void sendPendingClick() {
        if (selectionSent || pendingClick < 0) return;
        selectionSent = true;
        if (minecraft.gameMode != null) minecraft.gameMode.handleInventoryButtonClick(menu.containerId, pendingClick);
        pendingClick = -1;
        animationState = AnimationState.COMPLETE;
        if (menu.stage() == DungeonWaveMenu.STAGE_LOADOUT) minecraft.gui.setScreen(null);
    }

    private boolean hovered(int index) {
        if (index < 0 || index >= menu.options().size() || animationState != AnimationState.IDLE) return false;
        int x = cardX(index);
        int y = topPos + 42;
        return mouseX >= x && mouseX < x + CARD_WIDTH && mouseY >= y && mouseY < y + CARD_HEIGHT;
    }

    private ItemStack hoveredGear(DungeonWaveMenu.WaveOptionView option, int index, int x, int y) {
        ItemStack[] stacks = {option.primary(), option.secondary(), option.utility(), option.head(), option.chest(), option.legs(), option.feet()};
        int[][] positions = {{19, 25}, {41, 25}, {14, 50}, {6, 70}, {22, 70}, {38, 70}, {54, 70}};
        if (option.utility().is(Items.SHIELD)) positions[2] = new int[]{46, 50};
        for (int item = 0; item < stacks.length; item++) {
            int itemX = x + positions[item][0];
            int itemY = y + positions[item][1];
            if (!stacks[item].isEmpty() && mouseX >= itemX && mouseX < itemX + 16 && mouseY >= itemY && mouseY < itemY + 16) return stacks[item];
        }
        return ItemStack.EMPTY;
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
        graphics.text(font, value, x - font.width(value) / 2, y, color, true);
    }

    private void centered(GuiGraphicsExtractor graphics, Component value, int x, int y, int color) {
        graphics.text(font, value, x - font.width(value) / 2, y, color, true);
    }

    private static Identifier cardFrame(int index) { return index < 5 ? STAT_CARD : UPGRADE_CARD; }
    private static String cardName(int index) { var types = com.revilodev.avarice.dungeon.DungeonDeck.CardType.values(); return index >= 0 && index < types.length ? types[index].title() : "CARD"; }
    private static float easeOutQuart(float value) { return 1.0F - (float) Math.pow(1.0F - value, 4.0F); }
    private static Identifier texture(String path) { return Identifier.fromNamespaceAndPath("avarice", "textures/" + path); }

    private static final class CardButton extends Button {
        private CardButton(int x, int y, int width, int height, OnPress press) { super(x, y, width, height, Component.empty(), press, DEFAULT_NARRATION); }
        @Override protected void extractContents(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) { }
    }

    private enum AnimationState { APPEARING, IDLE, BOOSTER_FOCUSING, BOOSTER_TEARING, BOOSTER_DRAWING, BOOSTER_REVEALED, COMPLETE }
}

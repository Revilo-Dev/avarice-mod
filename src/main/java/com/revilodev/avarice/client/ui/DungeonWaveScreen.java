package com.revilodev.avarice.client.ui;

import com.revilodev.avarice.dungeon.DungeonWaveMenu;
import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;

public final class DungeonWaveScreen extends AbstractContainerScreen<DungeonWaveMenu> {
    private static final int CARD_WIDTH = 76;
    private static final int CARD_HEIGHT = 103;
    private static final int CARD_GAP = 3;
    private static final int APPEAR_DURATION = 10;
    private static final int APPEAR_DELAY = 4;
    private static final int BOOSTER_FOCUS_TICKS = 14;
    private static final int BOOSTER_TEAR_TICKS = 10;
    private static final int BOOSTER_REVEAL_TICKS = 20;
    private static final int BOOSTER_HOLD_TICKS = 40;
    private static final Identifier LOADOUT_CARD = texture("gui/cards/item-card.png");
    private static final Identifier LOADOUT_CARD_HOVER = texture("gui/cards/item-card_hovered.png");
    private static final Identifier BOOSTER_BACKGROUND = texture("gui/cards/boosterpack/booster_background.png");
    private static final Identifier BOOSTER_BACKGROUND_HOVER = texture("gui/cards/boosterpack/booster_background_hover.png");
    private static final Identifier BOOSTER_TEAR = texture("gui/cards/boosterpack/booster_tear-background.png");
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

    private int animationTick;
    private int selectedCard = -1;
    private int pendingClick = -1;
    private AnimationState animationState = AnimationState.APPEARING;

    public DungeonWaveScreen(DungeonWaveMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, 340, 230);
        inventoryLabelY = 10_000;
        titleLabelY = 10_000;
    }

    @Override
    protected void init() {
        super.init();
        int totalWidth = menu.options().size() * CARD_WIDTH + Math.max(0, menu.options().size() - 1) * CARD_GAP;
        int startX = leftPos + (imageWidth - totalWidth) / 2;
        for (int index = 0; index < menu.options().size(); index++) {
            int optionIndex = index;
            int cardX = startX + optionIndex * (CARD_WIDTH + CARD_GAP);
            CardButton button = new CardButton(cardX, topPos + 42, CARD_WIDTH, CARD_HEIGHT, ignored -> selectOption(optionIndex));
            button.active = menu.stage() == DungeonWaveMenu.STAGE_LOADOUT || menu.ownerCanSelect();
            addRenderableWidget(button);
        }
    }

    @Override
    protected void containerTick() {
        animationTick++;
        if (animationState == AnimationState.APPEARING && animationTick >= APPEAR_DURATION + APPEAR_DELAY * Math.max(0, menu.options().size() - 1)) {
            animationState = AnimationState.IDLE;
            animationTick = 0;
        } else if (animationState == AnimationState.DISCARDING_SELECT && animationTick >= 12) {
            sendPendingClick();
        } else if (animationState == AnimationState.BOOSTER_FOCUSING && animationTick >= BOOSTER_FOCUS_TICKS) {
            animationState = AnimationState.BOOSTER_TEARING;
            animationTick = 0;
        } else if (animationState == AnimationState.BOOSTER_TEARING && animationTick >= BOOSTER_TEAR_TICKS) {
            animationState = AnimationState.BOOSTER_REVEALING;
            animationTick = 0;
        } else if (animationState == AnimationState.BOOSTER_REVEALING && animationTick >= BOOSTER_REVEAL_TICKS) {
            animationState = AnimationState.BOOSTER_REVEALED;
            animationTick = 0;
        } else if (animationState == AnimationState.BOOSTER_REVEALED && animationTick >= BOOSTER_HOLD_TICKS) {
            sendPendingClick();
        }
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        graphics.fill(0, 0, width, height, 0xE8050508);
        graphics.fill(leftPos, topPos, leftPos + imageWidth, topPos + imageHeight, 0xF014101C);
        String heading = menu.stage() == DungeonWaveMenu.STAGE_BOOSTER ? "Select booster pack" : "Loadout Selection";
        centered(graphics, heading, width / 2, topPos + 10, 0xFFE36B);
        centered(graphics, "Floor " + menu.floor(), width / 2, topPos + 22, 0xFFB8B8B8);
        for (int index = 0; index < menu.options().size(); index++) renderOption(graphics, index);
    }

    @Override
    protected void extractLabels(GuiGraphicsExtractor graphics, int mouseX, int mouseY) { }

    private void renderOption(GuiGraphicsExtractor graphics, int index) {
        DungeonWaveMenu.WaveOptionView option = menu.options().get(index);
        int baseX = cardX(index);
        int baseY = topPos + 42;
        float progress = Mth.clamp((animationTick - index * APPEAR_DELAY) / (float) APPEAR_DURATION, 0.0F, 1.0F);
        progress = easeOutCubic(progress);
        int x = Mth.floor(Mth.lerp(progress, width / 2.0F - CARD_WIDTH / 2.0F, baseX));
        int y = Mth.floor(Mth.lerp(progress, height + CARD_HEIGHT + 24.0F, baseY));
        float scale = animationState == AnimationState.APPEARING ? 1.0F : hovered(index) ? 1.10F : 1.0F;
        if (animationState == AnimationState.DISCARDING_SELECT) {
            float discard = easeInOutCubic(Mth.clamp(animationTick / 12.0F, 0.0F, 1.0F));
            if (index == selectedCard) y -= Mth.floor(discard * 10.0F);
            else {
                x = Mth.floor(Mth.lerp(discard, x, width / 2.0F - CARD_WIDTH / 2.0F));
                y = Mth.floor(Mth.lerp(easeInCubic(Mth.clamp((discard - 0.28F) / 0.72F, 0.0F, 1.0F)), y, height + CARD_HEIGHT + 24.0F));
            }
        }
        if (menu.stage() == DungeonWaveMenu.STAGE_BOOSTER) renderBooster(graphics, option, index, x, y, scale);
        else renderLoadout(graphics, option, index, x, y, scale);
    }

    private void renderLoadout(GuiGraphicsExtractor graphics, DungeonWaveMenu.WaveOptionView option, int index, int x, int y, float scale) {
        drawScaledTexture(graphics, hovered(index) ? LOADOUT_CARD_HOVER : LOADOUT_CARD, x, y, scale, CARD_HEIGHT);
        centered(graphics, option.title(), x + CARD_WIDTH / 2, y + 7, 0xFFF3D78A);
        if (option.primary().isEmpty() && option.secondary().isEmpty()) {
            centered(graphics, "RANDOM", x + CARD_WIDTH / 2, y + 45, 0xFFE6E6E6);
            return;
        }
        graphics.item(option.primary(), x + 19, y + 28);
        graphics.item(option.secondary(), x + 41, y + 28);
        graphics.item(option.head(), x + 8, y + 64);
        graphics.item(option.chest(), x + 25, y + 64);
        graphics.item(option.legs(), x + 42, y + 64);
        graphics.item(option.feet(), x + 59, y + 64);
        centered(graphics, "Hover gear for stats", x + CARD_WIDTH / 2, y + 91, 0xFFD8D8D8);
    }

    private void renderBooster(GuiGraphicsExtractor graphics, DungeonWaveMenu.WaveOptionView option, int index, int x, int y, float scale) {
        Identifier foreground = BOOSTER_FOREGROUNDS.get(Mth.clamp(option.difficulty() - 1, 0, BOOSTER_FOREGROUNDS.size() - 1));
        if (animationState == AnimationState.BOOSTER_FOCUSING || animationState == AnimationState.BOOSTER_TEARING) {
            float progress = easeInOutCubic(Mth.clamp(animationTick / (float) BOOSTER_FOCUS_TICKS, 0.0F, 1.0F));
            if (index == selectedCard) {
                x = Mth.floor(Mth.lerp(progress, x, width / 2.0F - CARD_WIDTH / 2.0F));
                y = Mth.floor(Mth.lerp(progress, y, topPos + 62));
            } else scale *= 1.0F - progress;
        }
        if ((animationState == AnimationState.BOOSTER_REVEALING || animationState == AnimationState.BOOSTER_REVEALED) && index == selectedCard) {
            drawPulledCards(graphics, option);
            return;
        }
        if (index == selectedCard && animationState == AnimationState.BOOSTER_TEARING) {
            drawTear(graphics, foreground, x, y, scale, Mth.clamp(animationTick, 0, 9));
        } else {
            drawScaledTexture(graphics, hovered(index) ? BOOSTER_BACKGROUND_HOVER : BOOSTER_BACKGROUND, x, y, scale, CARD_HEIGHT);
            drawScaledTexture(graphics, foreground, x, y, scale, CARD_HEIGHT);
        }
        int labelY = y + CARD_HEIGHT + 4;
        centered(graphics, option.title(), x + CARD_WIDTH / 2, labelY, 0xFFF3D78A);
        centered(graphics, option.description().split("\\n", 2)[0], x + CARD_WIDTH / 2, labelY + 9, 0xFFD0D0D0);
        centered(graphics, option.cost() == 0 ? "FREE" : option.cost() + " coins", x + CARD_WIDTH / 2, labelY + 18, option.cost() == 0 ? 0xFF78E08F : 0xFFE6B85C);
    }

    private void drawPulledCards(GuiGraphicsExtractor graphics, DungeonWaveMenu.WaveOptionView option) {
        List<Integer> cards = new java.util.ArrayList<>();
        int[] counts = option.cardCounts();
        for (int type = 0; type < counts.length; type++) {
            for (int copy = 0; copy < Math.max(0, counts[type]); copy++) cards.add(type);
        }
        int cardWidth = 38;
        int cardHeight = 56;
        int gap = 2;
        int startX = (width - cards.size() * cardWidth - Math.max(0, cards.size() - 1) * gap) / 2;
        for (int order = 0; order < cards.size(); order++) {
            float progress = animationState == AnimationState.BOOSTER_REVEALED
                    ? 1.0F : easeOutCubic(Mth.clamp((animationTick - order * 2) / 14.0F, 0.0F, 1.0F));
            int originX = width / 2 - cardWidth / 2;
            int originY = topPos + 65;
            int targetX = startX + order * (cardWidth + gap);
            int targetY = topPos + 38;
            int x = Mth.floor(Mth.lerp(progress, originX, targetX));
            int y = Mth.floor(Mth.lerp(progress, originY, targetY));
            graphics.fill(x, y, x + cardWidth, y + cardHeight, 0xFF171521);
            graphics.fill(x + 1, y + 1, x + cardWidth - 1, y + cardHeight - 1, cardColor(cards.get(order)));
            if (cards.get(order) < MODIFIER_ICONS.size()) {
                graphics.blit(RenderPipelines.GUI_TEXTURED, MODIFIER_ICONS.get(cards.get(order)), x + 11, y + 9, 0, 0, 16, 16, 16, 16);
            }
            centered(graphics, cardName(cards.get(order)), x + cardWidth / 2, y + cardHeight / 2 - 4, 0xFFFFFFFF);
        }
    }

    private static String cardName(int index) {
        return switch (index) {
            case 0 -> "HEALTH";
            case 1 -> "DAMAGE";
            case 2 -> "MOBS";
            case 3 -> "SPEED";
            case 4 -> "LEECH";
            case 5 -> "COINS";
            case 6 -> "LOOT";
            case 7 -> "QUALITY";
            case 8 -> "XP";
            default -> "CARD";
        };
    }

    private static int cardColor(int index) { return index < 5 ? 0xFF713444 : 0xFF315B55; }

    private void drawTear(GuiGraphicsExtractor graphics, Identifier foreground, int x, int y, float scale, int frame) {
        pose(graphics, x, y, scale, () -> {
            graphics.blit(RenderPipelines.GUI_TEXTURED, BOOSTER_TEAR, 0, 0, 0, frame * CARD_HEIGHT, CARD_WIDTH, CARD_HEIGHT, CARD_WIDTH, CARD_HEIGHT * 10);
            graphics.blit(RenderPipelines.GUI_TEXTURED, foreground, 0, 0, 0, 0, CARD_WIDTH, CARD_HEIGHT, CARD_WIDTH, CARD_HEIGHT);
        });
    }

    private void drawScaledTexture(GuiGraphicsExtractor graphics, Identifier texture, int x, int y, float scale, int height) {
        pose(graphics, x, y, scale, () -> graphics.blit(RenderPipelines.GUI_TEXTURED, texture, 0, 0, 0, 0, CARD_WIDTH, height, CARD_WIDTH, height));
    }

    private void pose(GuiGraphicsExtractor graphics, int x, int y, float scale, Runnable draw) {
        graphics.pose().pushMatrix();
        graphics.pose().translate(x, y);
        graphics.pose().scale(scale, scale);
        draw.run();
        graphics.pose().popMatrix();
    }

    private void selectOption(int index) {
        if (animationState != AnimationState.IDLE
                || (menu.stage() == DungeonWaveMenu.STAGE_BOOSTER && !menu.ownerCanSelect())
                || index < 0 || index >= menu.options().size()) return;
        selectedCard = index;
        pendingClick = index;
        if (menu.stage() == DungeonWaveMenu.STAGE_LOADOUT) {
            sendPendingClick();
            return;
        }
        animationState = menu.stage() == DungeonWaveMenu.STAGE_BOOSTER ? AnimationState.BOOSTER_FOCUSING : AnimationState.DISCARDING_SELECT;
        animationTick = 0;
    }

    private void sendPendingClick() {
        if (pendingClick < 0) return;
        if (minecraft.gameMode != null) minecraft.gameMode.handleInventoryButtonClick(menu.containerId, pendingClick);
        pendingClick = -1;
        animationState = AnimationState.IDLE;
    }

    private boolean hovered(int index) {
        return index < children().size() && children().get(index) instanceof CardButton button && button.isHoveredOrFocused();
    }

    private int cardX(int index) {
        int totalWidth = menu.options().size() * CARD_WIDTH + Math.max(0, menu.options().size() - 1) * CARD_GAP;
        return (imageWidth - totalWidth) / 2 + index * (CARD_WIDTH + CARD_GAP) + leftPos;
    }

    private void centered(GuiGraphicsExtractor graphics, String value, int x, int y, int color) {
        graphics.text(font, value, x - font.width(value) / 2, y, color, true);
    }

    private static float easeOutCubic(float value) { return 1.0F - (float) Math.pow(1.0F - value, 3.0F); }
    private static float easeInCubic(float value) { return value * value * value; }
    private static float easeInOutCubic(float value) { return value < 0.5F ? 4.0F * value * value * value : 1.0F - (float) Math.pow(-2.0F * value + 2.0F, 3.0F) / 2.0F; }
    private static Identifier texture(String path) { return Identifier.fromNamespaceAndPath("avarice", "textures/" + path); }

    private static final class CardButton extends Button {
        private CardButton(int x, int y, int width, int height, OnPress press) { super(x, y, width, height, Component.empty(), press, DEFAULT_NARRATION); }
        @Override protected void extractContents(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) { }
    }

    private enum AnimationState { APPEARING, IDLE, BOOSTER_FOCUSING, BOOSTER_TEARING, BOOSTER_REVEALING, BOOSTER_REVEALED, DISCARDING_SELECT }
}

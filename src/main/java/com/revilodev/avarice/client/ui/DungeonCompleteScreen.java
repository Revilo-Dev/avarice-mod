package com.revilodev.avarice.client.ui;

import com.revilodev.avarice.Avarice;
import com.revilo.levelup.api.LevelUpClientApi;
import com.revilodev.avarice.network.DungeonCompletePayload;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import java.util.List;

public final class DungeonCompleteScreen extends Screen {
    private static final int GUI_WIDTH = 200;
    private static final int GUI_HEIGHT = 166;
    private static final float TEXT_SCALE = 0.72F;
    private static final int SLOT_COLUMNS = 4;
    private static final int SLOT_COUNT = 20;
    private static final int SLOT_SIZE = 18;
    private static final Identifier GUI = texture("gui/completion/dungeon-complete-gui.png");
    private static final Identifier SLOT = texture("gui/completion/slot.png");
    private static final Identifier LEVEL_BAR_BACKGROUND = Identifier.fromNamespaceAndPath("gui", "skill_bar/xp-bar-background.png");
    private static final Identifier LEVEL_BAR_PROGRESS = Identifier.fromNamespaceAndPath("gui", "skill_bar/xp-bar-progress.png");

    private final DungeonCompletePayload payload;
    private int revealed;
    private int activeTick;
    private int lootPage;

    public DungeonCompleteScreen(DungeonCompletePayload payload) {
        super(Component.literal(payload.survived() ? "Tower Complete" : "You Died"));
        this.payload = payload;
    }

    @Override
    public void tick() {
        if (revealed >= 10) return;
        if (++activeTick >= 6) {
            activeTick = 0;
            revealed++;
        }
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        graphics.fill(0, 0, width, height, 0xAA000000);
        int left = (width - GUI_WIDTH) / 2;
        int top = (height - GUI_HEIGHT) / 2;
        graphics.blit(RenderPipelines.GUI_TEXTURED, GUI, left, top, 0, 0, GUI_WIDTH, GUI_HEIGHT, GUI_WIDTH, GUI_HEIGHT);
        String title = payload.survived() ? "Survived" : "You Died";
        graphics.pose().pushMatrix();
        graphics.pose().translate(left + GUI_WIDTH / 2, top + 7);
        graphics.pose().scale(1.25F);
        graphics.text(font, title, -font.width(title) / 2, 0, payload.survived() ? 0xFFF3D78A : 0xFFFF7777, true);
        graphics.pose().popMatrix();
        centered(graphics, "Floor " + payload.floor(), left + 60, top + 25, 0xFFFFE36B, false);

        String[] labels = {"Time", "Floor", "Coins", "Mobs killed", "Rewards", "Damage dealt", "Damage taken", "Distance", "Jumps", "Levels gained"};
        String[] values = {formatTime(payload.timeSpentTicks()), Integer.toString(payload.floor()), Long.toString(payload.coinsEarned()),
                Integer.toString(payload.mobsKilled()), payload.survived() ? "Secured" : "None",
                String.format(java.util.Locale.ROOT, "%.1f", payload.stat(0) / 10.0),
                String.format(java.util.Locale.ROOT, "%.1f", payload.stat(1) / 10.0),
                String.format(java.util.Locale.ROOT, "%.1f m", payload.stat(2) / 100.0), Long.toString(payload.stat(3)), Long.toString(payload.stat(4))};
        for (int index = 0; index < labels.length; index++) {
            float progress = index < revealed ? 1.0F : index == revealed ? Mth.clamp(activeTick / 6.0F, 0.0F, 1.0F) : 0.0F;
            if (progress <= 0.0F) continue;
            int y = top + 36 + index * 8;
            text(graphics, labels[index] + ":", left + 8, y, 0xFFB7C5DD);
            text(graphics, animated(values[index], progress), left + 80, y, 0xFFF6D37A);
        }

        for (int index = 0; index < SLOT_COUNT; index++) {
            int slotX = left + 120 + (index % SLOT_COLUMNS) * SLOT_SIZE;
            int slotY = top + 41 + (index / SLOT_COLUMNS) * SLOT_SIZE;
            graphics.blit(RenderPipelines.GUI_TEXTURED, SLOT, slotX, slotY, 0, 0, SLOT_SIZE, SLOT_SIZE, SLOT_SIZE, SLOT_SIZE);
            int itemIndex = lootPage * SLOT_COUNT + index;
            if (itemIndex < payload.loot().size()) {
                ItemStack stack = payload.loot().get(itemIndex);
                graphics.item(stack, slotX + 1, slotY + 1, itemIndex);
                graphics.itemDecorations(font, stack, slotX + 1, slotY + 1);
            }
        }
        int pageCount = Math.max(1, (payload.loot().size() + SLOT_COUNT - 1) / SLOT_COUNT);
        centered(graphics, "Loot " + (lootPage + 1) + "/" + pageCount, left + 156, top + 30, 0xFFB7C5DD, false);
        text(graphics, "Value: " + payload.lootValue(), left + 8, top + 126, 0xFFF6D37A);
        if (pageCount > 1) {
            text(graphics, "<", left + 114, top + 30, 0xFFFFE36B);
            text(graphics, ">", left + 184, top + 30, 0xFFFFE36B);
        }

        var levelDisplay = LevelUpClientApi.getLocalLevelProgressDisplay();
        float levelProgress = levelDisplay == null ? 0.0F : Mth.clamp(levelDisplay.progress(), 0.0F, 1.0F);
        graphics.blit(RenderPipelines.GUI_TEXTURED, LEVEL_BAR_BACKGROUND, left + 8, top + 148,
                0, 0, 184, 11, 184, 11);
        int progressWidth = Mth.clamp(Math.round(levelProgress * 184.0F), 0, 184);
        if (progressWidth > 0) {
            graphics.blit(RenderPipelines.GUI_TEXTURED, LEVEL_BAR_PROGRESS, left + 8, top + 148,
                    0, 0, progressWidth, 11, 184, 11);
        }
        graphics.fill(left + 8, top + 148, left + 192, top + 159, 0x603366FF);
        centered(graphics, Integer.toString(levelDisplay == null ? 0 : levelDisplay.level()), left + GUI_WIDTH / 2, top + 150, 0xFFFFFFFF, true);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        int left = (width - GUI_WIDTH) / 2;
        int top = (height - GUI_HEIGHT) / 2;
        int pageCount = Math.max(1, (payload.loot().size() + SLOT_COUNT - 1) / SLOT_COUNT);
        if (event.button() == 0 && pageCount > 1 && event.y() >= top + 22 && event.y() <= top + 39) {
            if (event.x() >= left + 108 && event.x() < left + 126) {
                lootPage = Math.max(0, lootPage - 1);
                return true;
            }
            if (event.x() >= left + 178 && event.x() < left + 196) {
                lootPage = Math.min(pageCount - 1, lootPage + 1);
                return true;
            }
        }
        if (!payload.survived() && revealed < 10) {
            revealed = 10;
            activeTick = 0;
            return true;
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override public boolean isPauseScreen() { return false; }

    private void centered(GuiGraphicsExtractor graphics, String value, int center, int y, int color, boolean shadow) {
        graphics.pose().pushMatrix();
        graphics.pose().translate(center, y);
        graphics.pose().scale(TEXT_SCALE);
        graphics.text(font, value, -font.width(value) / 2, 0, color, shadow);
        graphics.pose().popMatrix();
    }

    private void text(GuiGraphicsExtractor graphics, String value, int x, int y, int color) {
        graphics.pose().pushMatrix();
        graphics.pose().translate(x, y);
        graphics.pose().scale(TEXT_SCALE);
        graphics.text(font, value, 0, 0, color, false);
        graphics.pose().popMatrix();
    }

    private static String animated(String value, float progress) {
        if (value.matches("\\d+")) return Integer.toString(Mth.floor(Integer.parseInt(value) * progress));
        return value;
    }

    private static String formatTime(long ticks) {
        long seconds = Math.max(0L, ticks) / 20L;
        return String.format(java.util.Locale.ROOT, "%d:%02d", seconds / 60L, seconds % 60L);
    }

    private static Identifier texture(String path) { return Identifier.fromNamespaceAndPath(Avarice.MODID, "textures/" + path); }
}

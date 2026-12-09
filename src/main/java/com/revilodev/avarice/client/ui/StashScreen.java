package com.revilodev.avarice.client.ui;

import com.revilodev.avarice.network.StashDeposit;
import com.revilodev.avarice.network.StashSearch;
import com.revilodev.avarice.stash.StashMenu;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;

public final class StashScreen extends AbstractContainerScreen<StashMenu> {
    private static final Identifier BACKGROUND = texture("stash");
    private static final Identifier INPUT = texture("stash-input");
    private static final Identifier INPUT_HOVER = texture("stash-input-hover");
    private static final int INPUT_X = 72;
    private static final int INPUT_Y = 127;
    private static final int INPUT_WIDTH = 31;
    private static final int INPUT_HEIGHT = 12;
    private long lastDeposit;
    private int lastAttempt;
    private long feedbackStart;
    private String feedback = "";
    private String query = "";

    public StashScreen(StashMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, 177, 222);
    }

    @Override
    protected void init() {
        super.init();
        EditBox search = new EditBox(font, leftPos + 40, topPos + 6, 109, 11, Component.literal("Search stash"));
        search.setBordered(false);
        search.setMaxLength(80);
        search.setValue(query);
        search.setResponder(value -> {
            query = value;
            ClientPacketDistributor.sendToServer(new StashSearch(menu.containerId, value));
        });
        addRenderableWidget(search);
    }

    @Override
    public boolean mouseScrolled(double x, double y, double scrollX, double scrollY) {
        if (scrollY != 0 && isHovering(StashMenu.X, StashMenu.Y, 162, 108, x, y)) {
            sendButton(scrollY > 0 ? StashMenu.PREVIOUS : StashMenu.NEXT);
            return true;
        }
        return super.mouseScrolled(x, y, scrollX, scrollY);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        boolean depositButton = event.x() >= leftPos + INPUT_X - 5
                && event.x() < leftPos + INPUT_X + INPUT_WIDTH + 5
                && event.y() >= topPos + INPUT_Y - 5
                && event.y() < topPos + INPUT_Y + INPUT_HEIGHT + 5;
        if (event.button() == 0 && depositButton) {
            ClientPacketDistributor.sendToServer(new StashDeposit(menu.containerId));
            return true;
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        super.extractRenderState(graphics, mouseX, mouseY, partialTick);
        long now = System.nanoTime();
        long deposited = menu.deposited();
        int attempt = menu.depositAttempt();
        if (attempt != lastAttempt) {
            long moved = deposited - lastDeposit;
            feedback = moved == 0 ? "No items to stash" : "+" + compactCount(moved);
            lastAttempt = attempt;
            feedbackStart = now;
            lastDeposit = deposited;
        }
        if (feedback.isEmpty()) return;
        double progress = (now - feedbackStart) / 1_150_000_000.0;
        if (progress >= 1) return;
        int alpha = Math.max(4, (int) (255 * (1 - progress * progress)));
        int rise = (int) (19 * (1 - Math.pow(1 - progress, 2)));
        graphics.text(font, feedback, leftPos + INPUT_X + (INPUT_WIDTH - font.width(feedback)) / 2,
                topPos + INPUT_Y - 9 - rise, (alpha << 24) | (feedback.startsWith("+") ? 0x55ff55 : 0xffffff), true);
    }

    private static String compactCount(long count) {
        if (count < 1000) return Long.toString(count);
        int tenths = Math.round(count / 100.0F);
        return tenths / 10 + (tenths % 10 == 0 ? "" : "." + tenths % 10) + "k";
    }

    private void sendButton(int id) {
        if (minecraft.gameMode != null) minecraft.gameMode.handleInventoryButtonClick(menu.containerId, id);
    }

    @Override
    protected List<Component> getTooltipFromContainerItem(ItemStack stack) {
        var tooltip = new ArrayList<>(super.getTooltipFromContainerItem(stack));
        var slot = getHoveredSlot();
        if (slot != null && slot.index < StashMenu.SIZE) {
            tooltip.add(Component.literal("Stored: " + menu.count(slot.index)));
        }
        return tooltip;
    }

    @Override
    protected void extractLabels(GuiGraphicsExtractor graphics, int mouseX, int mouseY) { }

    @Override
    protected void renderSlotContents(GuiGraphicsExtractor graphics, ItemStack stack, Slot slot, String itemCount) {
        if (slot.index >= StashMenu.SIZE) {
            super.renderSlotContents(graphics, stack, slot, itemCount);
            return;
        }
        graphics.item(stack, slot.x, slot.y, slot.x + slot.y * imageWidth);
        graphics.itemDecorations(font, stack, slot.x, slot.y, formatCount(menu.count(slot.index)));
    }

    private static String formatCount(long count) {
        if (count < 1_000) return Long.toString(count);
        if (count < 1_000_000) return formatUnit(count, 1_000, "k");
        if (count < 1_000_000_000) return formatUnit(count, 1_000_000, "m");
        return formatUnit(count, 1_000_000_000, "b");
    }

    private static String formatUnit(long count, long unit, String suffix) {
        long tenths = Math.round(count * 10.0 / unit);
        return tenths % 10 == 0
                ? tenths / 10 + suffix
                : tenths / 10 + "." + tenths % 10 + suffix;
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        super.extractBackground(graphics, mouseX, mouseY, partialTick);
        graphics.blit(RenderPipelines.GUI_TEXTURED, BACKGROUND, leftPos, topPos, 0, 0, imageWidth, imageHeight, imageWidth, imageHeight);
        boolean hovered = isHovering(INPUT_X, INPUT_Y, INPUT_WIDTH, INPUT_HEIGHT, mouseX, mouseY);
        Identifier input = hovered ? INPUT_HOVER : INPUT;
        graphics.blit(RenderPipelines.GUI_TEXTURED, input, leftPos + INPUT_X, topPos + INPUT_Y,
                0, 0, INPUT_WIDTH, INPUT_HEIGHT, INPUT_WIDTH, INPUT_HEIGHT);
    }

    private static Identifier texture(String name) {
        return Identifier.fromNamespaceAndPath("avarice", "textures/gui/" + name + ".png");
    }
}

package com.revilodev.avarice.client.ui;

import com.revilodev.avarice.Avarice;
import com.revilodev.avarice.inventory.AvariceInventoryMenu;
import com.revilodev.avarice.inventory.AvariceInventorySlots;
import com.revilodev.avarice.network.ClientDevelopmentState;
import com.revilodev.avarice.network.SellAllPayload;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import java.util.List;
import java.util.Optional;

public final class InventoryOverrideScreen extends AbstractContainerScreen<AvariceInventoryMenu> {
    private static final Identifier TEXTURE = Identifier.fromNamespaceAndPath(Avarice.MODID, "textures/gui/inventory.png");
    private static final Identifier HELMET = sprite("helmet");
    private static final Identifier CHESTPLATE = sprite("chestplate");
    private static final Identifier LEGGINGS = sprite("leggings");
    private static final Identifier BOOTS = sprite("boots");
    private static final Identifier OFFHAND = sprite("offhand");
    private static final Identifier MAGNET = sprite("magnet");
    private static final Identifier SWORD = sprite("sword");
    private static final Identifier ARTIFACT = sprite("artifact");
    private static final Identifier TAB = component("tab");
    private static final Identifier TAB_SELECTED = component("tab-selected");
    private static final Identifier QUESTS = componentIcon("quests");
    private static final Identifier SKILLS = componentIcon("skills");
    private static final Identifier KNOWLEDGE = Identifier.parse("avarice:textures/item/loot/knowledge_book.png");
    private static final int TAB_X = 175;
    private static final int QUESTS_TAB_Y = 11;
    private static final int SKILLS_TAB_Y = 39;
    private static final int KNOWLEDGE_TAB_Y = 67;
    private long invalidWeaponAt = Long.MIN_VALUE;
    private int invalidSlot = -1;
    private final StatPanel stats = new StatPanel();
    private float mouseX;
    private float mouseY;

    public InventoryOverrideScreen(AvariceInventoryMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, 200, 166);
    }

    @Override
    protected void init() {
        super.init();
        var armorToggle = addRenderableWidget(new SliceButton(leftPos + 77, topPos + 8, 21, 12,
                Component.literal(com.revilodev.avarice.client.ArmorVisibility.hidden() ? "Off" : "On"), button -> {
                    com.revilodev.avarice.client.ArmorVisibility.toggle();
                    button.setMessage(Component.literal(com.revilodev.avarice.client.ArmorVisibility.hidden() ? "Off" : "On"));
                }));
        armorToggle.setTooltip(net.minecraft.client.gui.components.Tooltip.create(Component.literal("Toggle your armor visibility")));
        addRenderableWidget(new TabButton(QUESTS_TAB_Y, "Quests", button -> openQuests()));
        addRenderableWidget(new TabButton(SKILLS_TAB_Y, "Skills", button -> {
            minecraft.player.closeContainer();
            net.revilodev.aura.api.AuraBookApi.open();
        }));
        addRenderableWidget(new TabButton(KNOWLEDGE_TAB_Y, "Knowledge", button ->
                net.neoforged.neoforge.client.network.ClientPacketDistributor.sendToServer(new com.revilodev.avarice.network.KnowledgeAction("open", ""))));
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        this.mouseX = mouseX;
        this.mouseY = mouseY;
        super.extractRenderState(graphics, mouseX, mouseY, partialTick);
        com.revilodev.avarice.client.SaleFeedbackClient.render(graphics, font, leftPos, topPos);
    }

    @Override
    protected void extractLabels(GuiGraphicsExtractor graphics, int mouseX, int mouseY) { }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        super.extractBackground(graphics, mouseX, mouseY, partialTick);
        graphics.blit(RenderPipelines.GUI_TEXTURED, TEXTURE, leftPos, topPos, 0, 0, 177, imageHeight, 256, 256);
        drawTab(graphics, QUESTS_TAB_Y, QUESTS, mouseX, mouseY);
        drawTab(graphics, SKILLS_TAB_Y, SKILLS, mouseX, mouseY);
        drawTab(graphics, KNOWLEDGE_TAB_Y, KNOWLEDGE, mouseX, mouseY);
        if (menu.getSlot(menu.trashIndex()).isActive()) drawTrash(graphics, "trash-slot", AvariceInventoryMenu.TRASH_X - 1, AvariceInventoryMenu.TRASH_Y - 6, 23, 29);
        if (menu.getSlot(menu.trashIndex()).isActive() && !menu.getSlot(menu.trashIndex()).hasItem()) {
            drawTrash(graphics, "trash-slot-icon", AvariceInventoryMenu.TRASH_X, AvariceInventoryMenu.TRASH_Y, 16, 16);
        }
        InventoryScreen.extractEntityInInventoryFollowsMouse(graphics, leftPos + 26, topPos + 8, leftPos + 75, topPos + 75, 30, 0.0625F, this.mouseX, this.mouseY, minecraft.player);
        drawEmptySlotSprite(graphics, HELMET, 0, 8, 8);
        drawEmptySlotSprite(graphics, CHESTPLATE, 1, 8, 26);
        drawEmptySlotSprite(graphics, LEGGINGS, 2, 8, 44);
        drawEmptySlotSprite(graphics, BOOTS, 3, 8, 62);
        drawSlotIcon(graphics, OFFHAND, 41);
        drawSlotIcon(graphics, MAGNET, 40);
        drawEmptySlotSprite(graphics, SWORD, 31 + AvariceInventoryMenu.SECONDARY_SLOT, AvariceInventoryMenu.hotbarSlotX(AvariceInventoryMenu.SECONDARY_SLOT), AvariceInventoryMenu.HOTBAR_SLOT_Y);
        drawEmptySlotSprite(graphics, SWORD, 31 + AvariceInventoryMenu.PRIMARY_SLOT, AvariceInventoryMenu.hotbarSlotX(AvariceInventoryMenu.PRIMARY_SLOT), AvariceInventoryMenu.HOTBAR_SLOT_Y);
        drawEmptySlotSprite(graphics, ARTIFACT, 31 + AvariceInventoryMenu.UTILITY_SLOT, AvariceInventoryMenu.hotbarSlotX(AvariceInventoryMenu.UTILITY_SLOT), AvariceInventoryMenu.HOTBAR_SLOT_Y);
        stats.render(graphics, leftPos, topPos, mouseX, mouseY);
        extractCoins(graphics);
        extractInvalidWeaponFeedback(graphics);
    }

    @Override
    protected void extractTooltip(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        if (isTabHovered(KNOWLEDGE_TAB_Y, mouseX, mouseY)) {
            graphics.setTooltipForNextFrame(font, List.of(Component.literal("Knowledge")), Optional.empty(), mouseX, mouseY);
            return;
        }
        if (stats.contains(mouseX, mouseY, leftPos, topPos)) { stats.tooltip(graphics, mouseX, mouseY); return; }
        super.extractTooltip(graphics, mouseX, mouseY);
        if (isTabHovered(QUESTS_TAB_Y, mouseX, mouseY)) {
            graphics.setTooltipForNextFrame(font, List.of(Component.literal("Quests")), Optional.empty(), mouseX, mouseY);
            return;
        }
        if (isTabHovered(SKILLS_TAB_Y, mouseX, mouseY)) {
            graphics.setTooltipForNextFrame(font, List.of(Component.literal("Skills")), Optional.empty(), mouseX, mouseY);
            return;
        }
        Slot slot = getSlotAt(mouseX, mouseY);
        if (slot == null || slot.hasItem() || !menu.getCarried().isEmpty()) return;
        if (slot.index == menu.trashIndex() && !com.revilodev.avarice.knowledge.Research.knows(minecraft.player, com.revilodev.avarice.knowledge.Knowledge.TRASH)) {
            graphics.setTooltipForNextFrame(font, List.of(Component.literal("Research Trash Slot in the knowledge tree")), Optional.empty(), mouseX, mouseY);
            return;
        }
        String message = switch (slot.index) {
            case 31 + AvariceInventoryMenu.SECONDARY_SLOT -> "gui.avarice.inventory.secondary_weapon";
            case 31 + AvariceInventoryMenu.PRIMARY_SLOT -> "gui.avarice.inventory.primary_weapon";
            case 31 + AvariceInventoryMenu.UTILITY_SLOT -> "gui.avarice.inventory.trinket";
            default -> slot.index == menu.trashIndex() ? "gui.avarice.inventory.sell" : null;
        };
        if (message != null) graphics.setTooltipForNextFrame(font, List.of(Component.translatable(message)),
                Optional.empty(), mouseX, mouseY);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        Slot slot = getSlotAt(event.x(), event.y());
        if (event.button() == 0 && event.hasControlDown() && slot != null && slot.index < menu.trashIndex()
                && slot.container == minecraft.player.getInventory() && slot.hasItem()) {
            net.neoforged.neoforge.client.network.ClientPacketDistributor.sendToServer(
                    new SellAllPayload(menu.containerId, slot.index));
            return true;
        }
        if (slot != null && isWeaponSlot(slot.index) && !menu.getCarried().isEmpty() && !AvariceInventorySlots.mayPlace(minecraft.player, weaponRole(slot.index), menu.getCarried())) {
            invalidSlot = slot.index;
            invalidWeaponAt = minecraft.level.getGameTime();
            return true;
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontal, double vertical) {
        return stats.scroll(mouseX, mouseY, vertical, leftPos, topPos) || super.mouseScrolled(mouseX, mouseY, horizontal, vertical);
    }

    private void extractInvalidWeaponFeedback(GuiGraphicsExtractor graphics) {
        if (invalidSlot < 0 || minecraft.level == null) return;
        long elapsed = minecraft.level.getGameTime() - invalidWeaponAt;
        if (elapsed < 0 || elapsed > 20) {
            invalidSlot = -1;
            return;
        }
        Slot slot = menu.getSlot(invalidSlot);
        int shake = (int) (Math.sin(elapsed * 3.5D) * (20 - elapsed) / 5.0D);
        int alpha = (int) ((20 - elapsed) * (140 + (int) (115 * (Math.sin(elapsed * 1.8D) + 1.0D) / 2.0D)) / 20);
        int x = leftPos + slot.x + shake;
        int y = topPos + slot.y;
        graphics.fill(x - 1, y - 1, x + 17, y + 17, alpha << 24 | 0x00FF3030);
        String message = "Weapons only";
        graphics.text(font, message, (int) mouseX - font.width(message) / 2 + shake, (int) mouseY - 18 - (int) elapsed, alpha << 24 | 0x00FF3030, false);
    }

    @Override
    protected java.util.List<Component> getTooltipFromContainerItem(net.minecraft.world.item.ItemStack stack) {
        var tooltip = new java.util.ArrayList<>(super.getTooltipFromContainerItem(stack));
        Slot slot = getSlotAt(mouseX, mouseY);
        if (slot != null && slot.index == 31 + AvariceInventoryMenu.SECONDARY_SLOT && AvariceInventorySlots.isWeapon(stack)) {
            tooltip.add(Component.literal("Secondary weapon: -2% attack speed, -1% attack damage"));
        }
        return tooltip;
    }

    private Slot getSlotAt(double mouseX, double mouseY) {
        for (Slot slot : menu.slots) if (isHovering(slot.x, slot.y, 16, 16, mouseX, mouseY)) return slot;
        return null;
    }

    private void extractCoins(GuiGraphicsExtractor graphics) {
        long coins = ClientDevelopmentState.current()
                .filter(state -> minecraft.player != null && state.playerId().equals(minecraft.player.getUUID()))
                .map(ClientDevelopmentState.Snapshot::coins)
                .orElse(0L);
        String value = "Coins: " + coins;
        graphics.pose().pushMatrix();
        graphics.pose().translate(leftPos + 51, topPos + 66);
        graphics.pose().scale(0.5F);
        int x = -font.width(value) / 2;
        for (int dx = -1; dx <= 1; dx++) for (int dy = -1; dy <= 1; dy++) {
            if (dx != 0 || dy != 0) graphics.text(font, value, x + dx, dy, 0xFF000000, false);
        }
        graphics.text(font, RarityTintedItemName.coins(value), x, 0, 0xFFFFFF00, false);
        graphics.pose().popMatrix();
    }

    private static boolean isWeaponSlot(int index) {
        return index == 31 + AvariceInventoryMenu.SECONDARY_SLOT || index == 31 + AvariceInventoryMenu.PRIMARY_SLOT;
    }

    private static AvariceInventorySlots.Role weaponRole(int index) {
        return index == 31 + AvariceInventoryMenu.SECONDARY_SLOT ? AvariceInventorySlots.Role.SECONDARY : AvariceInventorySlots.Role.PRIMARY;
    }

    private void drawTrash(GuiGraphicsExtractor graphics, String name, int x, int y, int width, int height) {
        var texture = Identifier.fromNamespaceAndPath("avarice", "textures/gui/components/trash/" + name + ".png");
        graphics.blit(RenderPipelines.GUI_TEXTURED, texture, leftPos + x, topPos + y, 0, 0, width, height, width, height);
    }

    private void drawSprite(GuiGraphicsExtractor graphics, Identifier sprite, int x, int y) {
        graphics.blit(RenderPipelines.GUI_TEXTURED, sprite, leftPos + x, topPos + y, 0, 0, 16, 16, 16, 16);
    }

    private void drawEmptySlotSprite(GuiGraphicsExtractor graphics, Identifier sprite, int slotIndex, int x, int y) {
        if (menu.getSlot(slotIndex).getItem().isEmpty()) drawSprite(graphics, sprite, x, y);
    }

    private void drawSlotIcon(GuiGraphicsExtractor graphics, Identifier sprite, int slotIndex) {
        Slot slot = menu.getSlot(slotIndex);
        if (slot.getItem().isEmpty()) drawSprite(graphics, sprite, 80, slot.y);
    }

    private void drawTab(GuiGraphicsExtractor graphics, int y, Identifier icon, int mouseX, int mouseY) {
        boolean selected = isTabHovered(y, mouseX, mouseY);
        Identifier background = selected ? TAB_SELECTED : TAB;
        graphics.blit(RenderPipelines.GUI_TEXTURED, background, leftPos + TAB_X - (selected ? 1 : 2), topPos + y, 0, 0, 29, 25, 29, 25);
        graphics.blit(RenderPipelines.GUI_TEXTURED, icon, leftPos + TAB_X + 6, topPos + y + 4, 0, 0, 16, 16, 16, 16);
    }

    private boolean isTabHovered(int y, double mouseX, double mouseY) {
        return isHovering(TAB_X - 2, y, 31, 25, mouseX, mouseY);
    }

    private void openQuests() {
        if (!net.neoforged.fml.ModList.get().isLoaded("boundless")) {
            minecraft.gui.hud.setOverlayMessage(Component.literal("Boundless is required to open quests"), false);
            return;
        }
        try {
            var type = Class.forName("net.revilodev.boundless.client.screen.StandaloneQuestBookScreen");
            var page = (net.minecraft.client.gui.screens.Screen) type.getConstructor().newInstance();
            minecraft.player.closeContainer();
            minecraft.gui.setScreen(page);
        } catch (ReflectiveOperationException | LinkageError exception) {
            Avarice.LOGGER.error("Could not open the Boundless quest book", exception);
            minecraft.gui.hud.setOverlayMessage(Component.literal("Could not open quests; see the game log"), false);
        }
    }

    private final class TabButton extends net.minecraft.client.gui.components.Button {
        private TabButton(int y, String label, OnPress action) {
            super(leftPos + TAB_X - 2, topPos + y, 31, 25, Component.literal(label), action, DEFAULT_NARRATION);
        }
        @Override protected void extractContents(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) { }
    }

    private static Identifier sprite(String name) {
        return Identifier.fromNamespaceAndPath(Avarice.MODID, "textures/gui/sprites/" + name + ".png");
    }

    private static Identifier component(String name) {
        return Identifier.fromNamespaceAndPath(Avarice.MODID, "textures/gui/components/" + name + ".png");
    }

    private static Identifier componentIcon(String name) {
        return Identifier.fromNamespaceAndPath(Avarice.MODID, "textures/gui/components/icons/" + name + ".png");
    }
}

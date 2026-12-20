package com.revilodev.avarice.client.ui;

import com.revilodev.avarice.Avarice;
import com.revilodev.avarice.client.devtools.ScreenInspectorOverlay;
import com.revilo.levelup.api.LevelUpClientApi;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import com.revilodev.avarice.client.PartyHudClient;
import com.revilodev.avarice.client.EnemyCounterClient;
import com.revilodev.avarice.client.DungeonModifiersClient;
import com.revilodev.avarice.world.AvariceDimensions;
import java.util.List;
import net.neoforged.neoforge.client.gui.GuiLayer;
import net.revilodev.aura.abilities.AbilitiesAttachments;
import net.revilodev.aura.abilities.PlayerAbilities;

public final class AvariceHud {
    private static final Identifier HUD = texture("hud");
    private static final Identifier OFFHAND = texture("hud-offhand");
    private static final Identifier SELECTED_SLOT = texture("hud-selected_slot");
    private static final Identifier HEALTH = texture("hud-bar_healtht");
    private static final Identifier LEVEL = texture("hud-bar_level");
    private static final Identifier SOULS = texture("hud-bar_souls");
    private static final int HOTBAR_START_X = 2;
    private static final int HOTBAR_SLOT_Y = 21;
    private static final int SLOT_CONTENT_INSET = 1;
    private static final List<Identifier> MODIFIER_ICONS = List.of(
            texture("cards/modifiers/more-health"),
            texture("cards/modifiers/more-damage"),
            texture("cards/modifiers/more-mobs"),
            texture("cards/modifiers/more-speed"),
            texture("cards/modifiers/more-leech"));
    private static final String[] MODIFIER_NAMES = {"Enemy health", "Enemy damage", "Enemy quantity", "Enemy speed", "Enemy leech", "Coins", "Loot quantity", "Loot quality", "Tower xp", "Elite encounters", "Loot chance"};
    private static final int[] MODIFIER_PERCENT = {5, 5, 10, 3, 0, 5, 5, 5, 3};

    private AvariceHud() { }

    public static void renderOrVanilla(GuiLayer vanillaLayer, GuiGraphicsExtractor graphics, net.minecraft.client.DeltaTracker deltaTracker) {
        if (isCreative()) {
            vanillaLayer.render(graphics, deltaTracker);
            return;
        }
        render(graphics, deltaTracker);
    }

    public static void renderVanillaInCreative(GuiLayer vanillaLayer, GuiGraphicsExtractor graphics, net.minecraft.client.DeltaTracker deltaTracker) {
        if (isCreative()) vanillaLayer.render(graphics, deltaTracker);
    }

    private static void render(GuiGraphicsExtractor graphics, net.minecraft.client.DeltaTracker deltaTracker) {
        Minecraft minecraft = Minecraft.getInstance();
        Player player = minecraft.player;
        if (player == null) return;

        int x = (graphics.guiWidth() - 182) / 2;
        int y = graphics.guiHeight() - 48;
        float partialTick = deltaTracker.getGameTimeDeltaPartialTick(false);
        LowHealth.vignette(graphics, player, partialTick);
        graphics.blit(RenderPipelines.GUI_TEXTURED, HUD, x, y, 0, 0, 82, 44, 182, 44);
        graphics.blit(RenderPipelines.GUI_TEXTURED, HUD, x + 101, y, 101, 0, 81, 44, 182, 44);
        graphics.blit(RenderPipelines.GUI_TEXTURED, HUD, x + 82, y, 82, 0, 19, 3, 182, 44);
        graphics.blit(RenderPipelines.GUI_TEXTURED, HUD, x + 82, y + 21, 82, 21, 19, 23, 182, 44);
        renderBars(graphics, minecraft.font, player, x, y, LowHealth.scale(player, partialTick));
        renderHotbar(graphics, minecraft.font, player, x, y + 4);
        renderModifiers(graphics, minecraft.font, player);
        renderParty(graphics, minecraft.font);
        renderEnemyCounter(graphics, minecraft.font);
        renderQuiver(graphics, minecraft.font, player, x, y);
        com.revilodev.avarice.client.SurveyClient.render(graphics);
        ScreenInspectorOverlay.renderCursorCoordinates(graphics);
    }

    private static void renderQuiver(GuiGraphicsExtractor graphics, Font font, Player player, int x, int y) {
        if (!com.revilodev.avarice.combat.Ranged.weapon(player.getMainHandItem())) return;
        var arrows = com.revilodev.avarice.network.QuiverState.arrows();
        var selected = com.revilodev.avarice.combat.Quiver.select(arrows, player.getMainHandItem());
        long count = arrows.stream().mapToLong(com.revilodev.avarice.combat.Quiver.Arrow::count).reduce(0, (a,b) -> Long.MAX_VALUE-a<b?Long.MAX_VALUE:a+b);
        String value = Long.toString(count);
        int width = 10 + Math.round(font.width(value) * .8F);
        int left = x + 43 - width / 2;
        graphics.pose().pushMatrix();
        graphics.pose().translate(left, y + 2);
        graphics.pose().scale(.5F);
        var icon = selected.isEmpty() ? new ItemStack(net.minecraft.world.item.Items.ARROW) : com.revilodev.avarice.combat.Quiver.clean(selected);
        graphics.item(player, icon, 0, 0, 0);
        graphics.pose().popMatrix();
        outlinedCenteredSmall(graphics, font, value, left + 10 + (width - 10) / 2, y + 2, 0xFFFFFFFF);
    }

    private static void renderEnemyCounter(GuiGraphicsExtractor graphics, Font font) {
        if (!EnemyCounterClient.visible()) return;
        String value = "Enemies remaining: " + EnemyCounterClient.remaining();
        int x = graphics.guiWidth() - font.width(value) - 8;
        graphics.fill(x - 5, 4, graphics.guiWidth() - 4, 19, 0xA0101010);
        graphics.text(font, value, x, 8, 0xFFFF7777, true);
    }

    private static void renderModifiers(GuiGraphicsExtractor graphics, Font font, Player player) {
        if (!DungeonModifiersClient.active() || !player.level().dimension().equals(AvariceDimensions.DUNGEON)
                || !Minecraft.getInstance().options.keyPlayerList.isDown()) return;
        List<Integer> counts = DungeonModifiersClient.cardCounts();
        int entries = 0;
        for (int count : counts) if (count > 0) entries++;
        int panelX = 4;
        int panelY = graphics.guiHeight() / 2 - 70;
        int panelWidth = 184;
        int panelHeight = 27 + Math.max(1, entries) * 18;
        UiTextures.panel(graphics, panelX, panelY, panelWidth, panelHeight);
        graphics.text(font, "MODIFIERS", panelX + 10, panelY + 8, 0xFFF3D78A, true);
        graphics.text(font, DungeonModifiersClient.cardCounts().stream().mapToInt(Integer::intValue).sum() + "/" + DungeonModifiersClient.capacity(), panelX + panelWidth - 35, panelY + 8, 0xFFB9B4C8, false);
        if (entries == 0) {
            graphics.text(font, "No active modifiers", panelX + 10, panelY + 34, 0xFF8F879A, false);
            return;
        }
        int row = 0;
        for (int index = 0; index < counts.size() && index < MODIFIER_NAMES.length; index++) {
            int count = counts.get(index);
            if (count <= 0) continue;
            int rowY = panelY + 28 + row++ * 18;
            if (index < MODIFIER_ICONS.size()) graphics.blit(RenderPipelines.GUI_TEXTURED, MODIFIER_ICONS.get(index), panelX + 8, rowY, 0, 0, 16, 16, 16, 32);
            graphics.text(font, MODIFIER_NAMES[index], panelX + 29, rowY + 1, 0xFFE5DFEC, false);
            String value = index == 4 ? "+" + count + " leech" : "+" + (count * MODIFIER_PERCENT[index]) + "%";
            graphics.text(font, value, panelX + panelWidth - font.width(value) - 8, rowY + 1, index < 5 ? 0xFFFF9D9D : 0xFF9DFFB0, false);
        }
    }

    private static void renderParty(GuiGraphicsExtractor graphics, Font font) {
        if (PartyHudClient.members().isEmpty() || !Minecraft.getInstance().options.keyPlayerList.isDown()) return;
        int x = 4;
        int y = 40;
        int width = 174;
        int lineHeight = 11;
        int height = 18 + lineHeight * PartyHudClient.members().size();
        graphics.fill(x, y, x + width, y + height, 0xD0101010);
        graphics.fill(x, y, x + width, y + 1, 0x806EC8E8);
        graphics.text(font, "Party: " + PartyHudClient.partyName(), x + 6, y + 5, 0xFF8FE9FF, false);
        for (int index = 0; index < PartyHudClient.members().size(); index++) {
            String[] parts = PartyHudClient.members().get(index).split("\\|", -1);
            if (parts.length < 3) continue;
            int color = "OFFLINE".equals(parts[1]) ? 0xFF777777 : "IN TOWER".equals(parts[1]) ? 0xFF8DFF9D : 0xFFFFE28A;
            graphics.text(font, parts[0] + "  " + parts[1] + "  ♥" + parts[2], x + 6, y + 18 + index * lineHeight, color, false);
        }
    }

    private static void renderBars(GuiGraphicsExtractor graphics, Font font, Player player, int x, int y, float heartScale) {
        PlayerAbilities abilities = player.getData(AbilitiesAttachments.PLAYER_ABILITIES);
        int souls = Mth.clamp(abilities.souls(), 0, abilities.maxSouls());
        int maxSouls = Math.max(1, abilities.maxSouls());
        int soulsWidth = Mth.clamp(Math.round(84.0F * souls / maxSouls), 0, 84);
        if (soulsWidth > 0) {
            graphics.blit(RenderPipelines.GUI_TEXTURED, SOULS, x + 3, y + 18, 0, 0, soulsWidth, 3, 84, 3);
        }
        var levelDisplay = LevelUpClientApi.getLocalLevelProgressDisplay();
        float levelProgress = levelDisplay == null ? 0.0F : levelDisplay.progress();
        int level = levelDisplay == null ? 0 : levelDisplay.level();
        int levelWidth = Mth.clamp(Math.round(levelProgress * 83), 0, 83);
        if (levelWidth > 0) graphics.blit(RenderPipelines.GUI_TEXTURED, LEVEL, x + 179 - levelWidth, y + 18, 83 - levelWidth, 0, levelWidth, 3, 83, 3);
        float healthRatio = player.getMaxHealth() <= 0 ? 0 : player.getHealth() / player.getMaxHealth();
        int healthHeight = Math.max(1, Math.round(18 * healthRatio));
        graphics.pose().pushMatrix();
        graphics.pose().translate(x + 91.5F, y + 12);
        graphics.pose().scale(heartScale);
        graphics.pose().translate(-x - 91.5F, -y - 12);
        graphics.blit(RenderPipelines.GUI_TEXTURED, HUD, x + 82, y + 3, 82, 3, 19, 18, 182, 44);
        if (healthRatio > 0) graphics.blit(RenderPipelines.GUI_TEXTURED, HEALTH, x + 82, y + 21 - healthHeight, 0, 18 - healthHeight, 19, healthHeight, 19, 18);
        outlinedCentered(graphics, font, Integer.toString(Mth.ceil(player.getHealth())), x + 92, y + 6, 0xFFFFB8B8);
        graphics.pose().popMatrix();
        outlinedCenteredSmall(graphics, font, Integer.toString(level), x + 139, y + 14, 0xFFB8DEFF);
        outlinedCenteredSmall(graphics, font, souls + "/" + maxSouls, x + 43, y + 14, 0xFFE9B8FF);
    }

    private static void renderHotbar(GuiGraphicsExtractor graphics, Font font, Player player, int x, int y) {
        int selected = player.getInventory().getSelectedSlot();
        int slotY = y + HOTBAR_SLOT_Y;
        graphics.blit(RenderPipelines.GUI_TEXTURED, SELECTED_SLOT, hotbarSlotX(x, selected), slotY - 1, 0, 0, 18, 18, 18, 18);
        for (int index = 0; index < 9; index++) {
            ItemStack stack = player.getInventory().getItem(index);
            int itemY = slotY + SLOT_CONTENT_INSET - 1;
            int slotX = hotbarSlotX(x, index) + SLOT_CONTENT_INSET;
            graphics.item(player, stack, slotX, itemY, 0);
            graphics.itemDecorations(font, stack, slotX, itemY);
        }
        ItemStack offhand = player.getOffhandItem();
        if (!offhand.isEmpty()) {
            int offhandX = x - 24;
            int offhandY = y + 19;
            graphics.blit(RenderPipelines.GUI_TEXTURED, OFFHAND, offhandX, offhandY, 0, 0, 22, 22, 22, 22);
            graphics.item(player, offhand, offhandX + 3, offhandY + 2, 0);
            graphics.itemDecorations(font, offhand, offhandX + 3, offhandY + 2);
        }
    }

    private static int hotbarSlotX(int hudX, int index) {
        return hudX + HOTBAR_START_X + index * 20;
    }

    private static void outlinedCentered(GuiGraphicsExtractor graphics, Font font, String value, int centerX, int y, int color) {
        int x = centerX - font.width(value) / 2;
        graphics.text(font, value, x - 1, y, 0xFF000000, false);
        graphics.text(font, value, x + 1, y, 0xFF000000, false);
        graphics.text(font, value, x, y - 1, 0xFF000000, false);
        graphics.text(font, value, x, y + 1, 0xFF000000, false);
        graphics.text(font, value, x, y, color, false);
    }

    private static void outlinedCenteredSmall(GuiGraphicsExtractor graphics, Font font, String value, int centerX, int y, int color) {
        graphics.pose().pushMatrix();
        graphics.pose().translate(centerX, y);
        graphics.pose().scale(0.8F);
        outlinedCentered(graphics, font, value, 0, 0, color);
        graphics.pose().popMatrix();
    }

    private static Identifier texture(String name) {
        return Identifier.fromNamespaceAndPath(Avarice.MODID, "textures/gui/" + name + ".png");
    }

    private static boolean isCreative() {
        Minecraft minecraft = Minecraft.getInstance();
        return minecraft.gameMode != null && minecraft.gameMode.getPlayerMode().isCreative();
    }
}

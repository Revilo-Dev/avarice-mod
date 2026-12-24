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

@net.neoforged.fml.common.EventBusSubscriber(modid = "avarice", value = net.neoforged.api.distmarker.Dist.CLIENT)
public final class AvariceHud {
    private static final Identifier HUD = texture("hud");
    private static final Identifier OFFHAND = texture("hud-offhand");
    private static final Identifier SELECTED_SLOT = texture("hud-selected_slot");
    private static final Identifier HEALTH = texture("hud-bar_healtht");
    private static final Identifier POISON = texture("hud-bar_health-poison");
    private static final Identifier WITHER = texture("hud-bar_health-wither");
    private static final Identifier LEVEL_BUFFER = texture("hud-bar_level-buffer");
    private static final Identifier SOUL_BUFFER = texture("hud-bar_souls-buffer");
    private static PixelBar soulBar = new PixelBar();
    private static final Identifier LEVEL = texture("hud-bar_level");
    private static final Identifier SOULS = texture("hud-bar_souls");
    private static final int HOTBAR_START_X = 2;
    private static final int HOTBAR_SLOT_Y = 21;
    private static final int SLOT_CONTENT_INSET = 1;
    private static LevelBar levelBar = new LevelBar();
    private static java.util.UUID barPlayer;
    private static long barFrame;
    private static final CoinCount coinCount = new CoinCount();
    private AvariceHud() { }

    public static void renderOrVanilla(GuiLayer vanillaLayer, GuiGraphicsExtractor graphics, net.minecraft.client.DeltaTracker deltaTracker) {
        if (isCreative() || isSpectator()) {
            vanillaLayer.render(graphics, deltaTracker);
            return;
        }
        render(graphics, deltaTracker);
    }

    public static void renderVanillaInCreative(GuiLayer vanillaLayer, GuiGraphicsExtractor graphics, net.minecraft.client.DeltaTracker deltaTracker) {
        if (isCreative() || isSpectator()) vanillaLayer.render(graphics, deltaTracker);
    }

    private static void render(GuiGraphicsExtractor graphics, net.minecraft.client.DeltaTracker deltaTracker) {
        Minecraft minecraft = Minecraft.getInstance();
        Player player = minecraft.player;
        if (player == null || player.isSpectator()) return;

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
        renderCounters(graphics, minecraft.font, player);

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

    private static void renderCounters(GuiGraphicsExtractor graphics, Font font, Player player) {
        long coins = com.revilodev.avarice.network.ClientDevelopmentState.current()
                .filter(state -> state.playerId().equals(player.getUUID()))
                .map(com.revilodev.avarice.network.ClientDevelopmentState.Snapshot::coins).orElse(0L);
        coins = coinCount.value(player.getUUID(), coins, System.nanoTime());
        int row = 8;
        if (coins > 0) {
            String text = "Coins: " + coins;
            CoinWallet.text(graphics, font, text, graphics.guiWidth() - font.width(text) - 8, row, 0xFFFFD56B); row += 18;
        }
        int keys = com.revilodev.avarice.client.KeysClient.count();
        if (keys > 0 && com.revilodev.avarice.client.KeysClient.active() && player.level().dimension().equals(AvariceDimensions.DUNGEON)) {
            int x = counter(graphics, font, "Keys: " + keys, row, 0xFFFFD56B);
            graphics.blit(RenderPipelines.GUI_TEXTURED, Identifier.parse("avarice:textures/item/key.png"), x - 19, row - 4, 0, 0, 16, 16, 16, 16);
            row += 18;
        }
        if (EnemyCounterClient.visible() && EnemyCounterClient.remaining() > 0)
            counter(graphics, font, "Enemies: " + EnemyCounterClient.remaining(), row, 0xFFFF7777);
    }
    private static int counter(GuiGraphicsExtractor graphics, Font font, String text, int y, int color) {
        int x = graphics.guiWidth() - font.width(text) - 8;
        graphics.text(font, text, x, y, color, true);
        return x;
    }

    private static void renderModifiers(GuiGraphicsExtractor graphics, Font font, Player player) {
        if (!DungeonModifiersClient.active() || !player.level().dimension().equals(AvariceDimensions.DUNGEON)
                || !Minecraft.getInstance().options.keyPlayerList.isDown()) return;
        var cards = DungeonModifiersClient.cards();
        int columns = Math.max(1, Math.min(12, (graphics.guiWidth() - 40) / 48));
        int rows = Math.max(1, Math.min(3, (graphics.guiHeight() - 65) / 68));
        int visible = columns * rows;
        deckScroll = Math.clamp(deckScroll, 0, Math.max(0, cards.size() - visible));
        int panelWidth = columns * 48 + 16;
        int panelHeight = rows * 68 + 31;
        int panelX = (graphics.guiWidth() - panelWidth) / 2;
        int panelY = Math.max(5, (graphics.guiHeight() - panelHeight) / 2);
        UiTextures.panel(graphics, panelX, panelY, panelWidth, panelHeight);
        graphics.text(font, "PARTY DECK " + cards.size() + "/" + DungeonModifiersClient.capacity() + "  Scroll to browse", panelX + 8, panelY + 8, 0xFFF3D78A, true);
        for (int i = 0; i < visible && deckScroll + i < cards.size(); i++)
            CardView.draw(graphics, font, cards.get(deckScroll + i), panelX + 8 + i % columns * 48, panelY + 25 + i / columns * 68, 44, 1);
    }
    private static int deckScroll;
    @net.neoforged.bus.api.SubscribeEvent public static void scroll(net.neoforged.neoforge.client.event.InputEvent.MouseScrollingEvent event) {
        var mc = Minecraft.getInstance();
        if (mc.player == null || ClientScreenAccess.current() != null || !mc.options.keyPlayerList.isDown() || !DungeonModifiersClient.active()) return;
        deckScroll = Math.clamp(deckScroll + (event.getScrollDeltaY() < 0 ? 12 : -12), 0, Math.max(0, DungeonModifiersClient.cards().size() - 1));
        event.setCanceled(true);
    }

    private static void renderParty(GuiGraphicsExtractor graphics, Font font) {
        var player = Minecraft.getInstance().player;
        if (player == null || !player.level().dimension().equals(AvariceDimensions.DUNGEON) || PartyHudClient.members().isEmpty()) return;
        int width = 94;
        int rowHeight = 18;
        int y = graphics.guiHeight() - 44 - rowHeight * PartyHudClient.members().size();
        for (var member : PartyHudClient.members()) {
            int x = 8;
            graphics.fill(x, y, x + width, y + 16, 0xB010141C);
            var connection = Minecraft.getInstance().getConnection();
            var info = connection == null ? null : connection.getPlayerInfo(member.name());
            if (info != null) net.minecraft.client.gui.components.PlayerFaceExtractor.extractRenderState(graphics, info.getSkin(), x + 2, y + 2, 12);
            String health = (int)Math.ceil(member.health()) + "/" + (int)Math.ceil(member.maxHealth());
            int healthWidth = font.width(health);
            graphics.pose().pushMatrix();
            graphics.pose().translate(x + 17, y + 2);
            graphics.pose().scale(.7F, .7F);
            graphics.text(font, font.plainSubstrByWidth(member.name(), (int)((width - 20) / .7F) - healthWidth - 5), 0, 0, 0xFFFFFFFF, true);
            graphics.text(font, health, (int)((width - 20) / .7F) - healthWidth, 0, 0xFFE1E7EC, true);
            graphics.pose().popMatrix();
            graphics.fill(x + 17, y + 10, x + width - 3, y + 13, 0xFF292D35);
            float progress = Mth.clamp(member.health() / Math.max(1, member.maxHealth()), 0, 1);
            int color = progress <= .25F ? 0xFFEC5555 : progress <= .5F ? 0xFFF0B64A : 0xFF69CC7A;
            graphics.fill(x + 17, y + 10, x + 17 + Math.round((width - 20) * progress), y + 13, color);
            y += rowHeight;
        }
    }

    private static void renderBars(GuiGraphicsExtractor graphics, Font font, Player player, int x, int y, float heartScale) {
        if (!player.getUUID().equals(barPlayer)) { barPlayer = player.getUUID(); levelBar = new LevelBar(); soulBar = new PixelBar(); barFrame = System.nanoTime(); }
        PlayerAbilities abilities = player.getData(AbilitiesAttachments.PLAYER_ABILITIES);
        int souls = Mth.clamp(abilities.souls(), 0, abilities.maxSouls());
        int maxSouls = Math.max(1, abilities.maxSouls());
        float soulProgress = souls / (float)maxSouls;
        var levelDisplay = LevelUpClientApi.getLocalLevelProgressDisplay();
        float levelProgress = levelDisplay == null ? 0.0F : levelDisplay.progress();
        int level = levelDisplay == null ? 0 : levelDisplay.level();
        long now = System.nanoTime();
        double elapsed = (now - barFrame) * 1.0e-9;
        var animated = levelBar.update(level, levelProgress, elapsed);
        var soul = soulBar.update(soulProgress, elapsed);
        barFrame = now;
        float healthRatio = player.getMaxHealth() <= 0 ? 0 : player.getHealth() / player.getMaxHealth();
        int healthHeight = Math.max(1, Math.round(18 * healthRatio));
        graphics.pose().pushMatrix();
        graphics.pose().translate(x + 91.5F, y + 12);
        graphics.pose().scale(heartScale);
        graphics.pose().translate(-x - 91.5F, -y - 12);
        graphics.blit(RenderPipelines.GUI_TEXTURED, HUD, x + 82, y + 3, 82, 3, 19, 18, 182, 44);
        Identifier heart = player.hasEffect(net.minecraft.world.effect.MobEffects.WITHER) ? WITHER : player.hasEffect(net.minecraft.world.effect.MobEffects.POISON) ? POISON : HEALTH;
        int textureHeight = 17;
        int sourceHeight = Math.max(1, Math.round(textureHeight * healthRatio));
        if (healthRatio > 0) graphics.blit(RenderPipelines.GUI_TEXTURED, heart, x + 82, y + 21 - healthHeight, 0, textureHeight - sourceHeight, 19, healthHeight, 19, sourceHeight, 19, textureHeight);
        outlinedCentered(graphics, font, Integer.toString(Mth.ceil(player.getHealth())), x + 92, y + 6, 0xFFFFB8B8);
        graphics.pose().popMatrix();
        bar(graphics, SOUL_BUFFER, x + 3, y + 18, soul.buffer(), false, 84);
        bar(graphics, SOULS, x + 3, y + 18, soul.fill(), false, 84);
        bar(graphics, LEVEL_BUFFER, x + 95, y + 18, LevelBar.pixels(animated.buffer(), 84), true, 84);
        bar(graphics, LEVEL, x + 95, y + 18, LevelBar.pixels(animated.fill(), 84), true, 83);
        outlinedCenteredSmall(graphics, font, Integer.toString(level), x + 139, y + 14, 0xFFB8DEFF);
        outlinedCenteredSmall(graphics, font, souls + "/" + maxSouls, x + 43, y + 14, 0xFFE9B8FF);
    }

    private static void bar(GuiGraphicsExtractor g, Identifier texture, int x, int y, int width, boolean reverse, int sourceWidth) {
        if (width <= 0) return;
        int left = reverse ? x + 84 - width : x;
        g.enableScissor(left, y, left + width, y + 3);
        g.blit(RenderPipelines.GUI_TEXTURED, texture, x, y, 0, 0, 84, 3, sourceWidth, 3, sourceWidth, 3);
        g.disableScissor();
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

    private static boolean isSpectator() {
        var player = Minecraft.getInstance().player;
        return player != null && player.isSpectator();
    }

    private static boolean isCreative() {
        Minecraft minecraft = Minecraft.getInstance();
        return minecraft.gameMode != null && minecraft.gameMode.getPlayerMode().isCreative();
    }
}

package com.revilodev.avarice.client.ui;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.player.Player;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;

@EventBusSubscriber(modid = "avarice", value = Dist.CLIENT)
public final class LowHealth {
    private static Player tracked;
    private static int started;
    private static int nextBeat;
    private static SimpleSoundInstance sound;

    private LowHealth() { }

    public static boolean active(Player player) {
        return player != null && player.isAlive() && !player.isCreative() && !player.isSpectator()
                && belowThreshold(player.getHealth(), player.getMaxHealth());
    }

    public static boolean belowThreshold(float health, float maximum) {
        return health > 0 && maximum > 0 && health / maximum < .1F;
    }

    public static float pulse(float ticks) {
        double wave = Math.sin(Math.floorMod((long) Math.floor(ticks), 20) * Math.PI / 10
                + (ticks - Math.floor(ticks)) * Math.PI / 10);
        return (float) Math.pow(Math.max(0, wave), 2);
    }

    public static float scale(Player player, float partialTick) {
        return active(player) ? 1 + .05F * pulse(player.tickCount - started + partialTick) : 1;
    }

    @SubscribeEvent
    public static void tick(ClientTickEvent.Post event) {
        var client = Minecraft.getInstance();
        if (!active(client.player) || client.isPaused()) {
            if (sound != null) client.getSoundManager().stop(sound);
            sound = null;
            tracked = null;
            return;
        }
        var player = client.player;
        if (tracked != player) { tracked = player; started = player.tickCount; nextBeat = started; }
        if (player.tickCount >= nextBeat) {
            if (sound != null) client.getSoundManager().stop(sound);
            sound = SimpleSoundInstance.forUI(SoundEvents.WARDEN_HEARTBEAT, 1, .5F);
            client.getSoundManager().play(sound);
            nextBeat = player.tickCount + 20;
        }
    }

    public static void vignette(GuiGraphicsExtractor graphics, Player player, float partialTick) {
        if (!active(player)) return;
        int width = graphics.guiWidth(), height = graphics.guiHeight();
        int edge = Math.max(1, Math.min(width, height) / 3);
        int color = ((int) (64 + 32 * pulse(player.tickCount - started + partialTick)) << 24) | 0xB00000;
        graphics.fillGradient(0, 0, width, edge, color, 0x00B00000);
        graphics.fillGradient(0, height - edge, width, height, 0x00B00000, color);
        graphics.pose().pushMatrix();
        graphics.pose().translate(0, height);
        graphics.pose().rotate((float) -Math.PI / 2);
        graphics.fillGradient(0, 0, height, edge, color, 0x00B00000);
        graphics.pose().popMatrix();
        graphics.pose().pushMatrix();
        graphics.pose().translate(width, 0);
        graphics.pose().rotate((float) Math.PI / 2);
        graphics.fillGradient(0, 0, height, edge, color, 0x00B00000);
        graphics.pose().popMatrix();
    }
}

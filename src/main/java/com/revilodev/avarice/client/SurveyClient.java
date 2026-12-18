package com.revilodev.avarice.client;

import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import com.revilodev.avarice.knowledge.Survey;
import com.revilodev.avarice.network.SurveyPayload;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;

public final class SurveyClient {
    private static Survey.Discovery discovery;
    private SurveyClient() { }
    public static void clear() { discovery = null; }
    public static void apply(SurveyPayload payload) {
        discovery = payload.json().equals("{}") ? null : Survey.Discovery.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString(payload.json())).getOrThrow();
    }
    public static void render(GuiGraphicsExtractor graphics) {
        var minecraft = Minecraft.getInstance();
        var player = minecraft.player;
        if (discovery == null || player == null || !player.level().dimension().equals(com.revilodev.avarice.world.AvariceDimensions.DUNGEON)) return;
        if (minecraft.options.keyPlayerList.isDown()) return;
        int left = 5, top = 5, size = 84;
        graphics.fill(left - 1, top - 1, left + size + 1, top + size + 11, 0xC0080C14);
        graphics.enableScissor(left, top, left + size, top + size);
        for (var room : discovery.rooms()) {
            int x = left + size / 2 + (int)((room.x() - player.getX()) * 1.25);
            int z = top + size / 2 + (int)((room.z() - player.getZ()) * 1.25);
            int endX = left + size / 2 + (int)((room.endX() + 1 - player.getX()) * 1.25);
            int endZ = top + size / 2 + (int)((room.endZ() + 1 - player.getZ()) * 1.25);
            graphics.fill(x, z, endX, endZ, 0xFF63758A);
            graphics.fill(x + 1, z + 1, endX - 1, endZ - 1, room.contains(player.blockPosition()) ? 0xFF3D626D : 0xFF2B3544);
        }
        int cx = left + size / 2, cy = top + size / 2;
        double radians = Math.toRadians(player.getYRot());
        int dx = (int)Math.round(-Math.sin(radians) * 4), dz = (int)Math.round(Math.cos(radians) * 4);
        graphics.fill(cx + dx - 1, cy + dz - 1, cx + dx + 2, cy + dz + 2, 0xFFFFFFA0);
        graphics.fill(cx - 1, cy - 1, cx + 2, cy + 2, 0xFFFFFFFF);
        graphics.disableScissor();
        String label = "Floor " + discovery.floor().substring(discovery.floor().lastIndexOf('/') + 1);
        graphics.pose().pushMatrix(); graphics.pose().translate(left + 3, top + size + 2); graphics.pose().scale(.65F);
        graphics.text(minecraft.font, label, 0, 0, 0xFFE4E8F0, false); graphics.pose().popMatrix();
    }
}

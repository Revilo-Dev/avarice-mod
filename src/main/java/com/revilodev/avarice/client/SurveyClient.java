package com.revilodev.avarice.client;

import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import com.revilodev.avarice.knowledge.Survey;
import com.revilodev.avarice.network.SurveyPayload;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;

public final class SurveyClient {
    private static Survey.Discovery discovery;
    private static List<Survey.Peer> previous = List.of();
    private static long received;
    private static boolean expanded;
    private static int alpha = 255;
    public static void toggle() {
        var player = Minecraft.getInstance().player;
        if (player != null && discovery != null && com.revilodev.avarice.knowledge.Research.knows(player, com.revilodev.avarice.knowledge.Knowledge.FULL_MAP)) expanded = !expanded;
    }
    private static int color(int value) { return (value & 0xFFFFFF) | alpha << 24; }
    private SurveyClient() { }
    public static void clear() { discovery = null; expanded = false; previous = List.of(); received = 0; }
    public static void apply(SurveyPayload payload) {
        if (payload.json().equals("{}")) { clear(); return; }
        var next = Survey.Discovery.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString(payload.json())).getOrThrow();
        if (discovery == null || !discovery.floor().equals(next.floor())) expanded = false;
        previous = discovery != null && discovery.floor().equals(next.floor()) ? discovery.peers() : next.peers();
        discovery = next;
        received = System.nanoTime();
    }
    private static void texture(GuiGraphicsExtractor graphics, String name, int x, int y, int width, int height, int color) {
        graphics.blit(RenderPipelines.GUI_TEXTURED, Identifier.parse("avarice:textures/gui/minimap/" + name + ".png"),
                x, y, 0, 0, width, height, width, height, color(color));
    }
    public static int playerColor(UUID id) {
        float hue = Math.floorMod(id.hashCode(), 360) / 360F;
        return 0xFF000000 | java.awt.Color.HSBtoRGB(hue, .65F, 1F) & 0xFFFFFF;
    }
    public static void render(GuiGraphicsExtractor graphics) {
        var minecraft = Minecraft.getInstance();
        var player = minecraft.player;
        if (discovery == null || player == null || !player.level().dimension().equals(com.revilodev.avarice.world.AvariceDimensions.DUNGEON)) return;
        if (minecraft.options.keyPlayerList.isDown()) return;
        boolean full = expanded && com.revilodev.avarice.knowledge.Research.knows(player, com.revilodev.avarice.knowledge.Knowledge.FULL_MAP);
        alpha = full ? 51 : 255;
        int left = 5, top = 5;
        if (!full) texture(graphics, "mini-map", left, top, 70, 70, 0xFFFFFFFF);
        graphics.enableScissor(full ? 12 : left + 5, full ? 12 : top + 5, full ? graphics.guiWidth() - 12 : left + 65, full ? graphics.guiHeight() - 12 : top + 65);
        float partial = minecraft.getDeltaTracker().getGameTimeDeltaPartialTick(false);
        var camera = player.getPosition(partial);
        double centerX = camera.x, centerZ = camera.z;
        float scale = 1;
        if (full && !discovery.rooms().isEmpty()) {
            double minX = Math.min(camera.x, discovery.rooms().stream().mapToInt(Survey.Room::x).min().orElse(0));
            double maxX = Math.max(camera.x, discovery.rooms().stream().mapToInt(Survey.Room::endX).max().orElse(0) + 1);
            double minZ = Math.min(camera.z, discovery.rooms().stream().mapToInt(Survey.Room::z).min().orElse(0));
            double maxZ = Math.max(camera.z, discovery.rooms().stream().mapToInt(Survey.Room::endZ).max().orElse(0) + 1);
            for (var peer : discovery.peers()) {
                minX = Math.min(minX, peer.x()); maxX = Math.max(maxX, peer.x());
                minZ = Math.min(minZ, peer.z()); maxZ = Math.max(maxZ, peer.z());
            }
            centerX = (minX + maxX) / 2; centerZ = (minZ + maxZ) / 2;
            scale = (float)Math.min(4, Math.min((graphics.guiWidth() * .65 - 40) / Math.max(1, maxX - minX), (graphics.guiHeight() * .65 - 40) / Math.max(1, maxZ - minZ)));
        }
        float screenX = full ? graphics.guiWidth() / 2F : left + 35;
        float screenZ = full ? graphics.guiHeight() / 2F : top + 35;
        // one shared transform keeps adjacent geometry on the same pixel grid
        int originX = (int)Math.floor(centerX), originZ = (int)Math.floor(centerZ);
        graphics.pose().pushMatrix();
        graphics.pose().translate(screenX, screenZ);
        graphics.pose().scale(scale, scale);
        graphics.pose().translate((float)(originX - centerX), (float)(originZ - centerZ));
        for (var room : discovery.rooms()) {
            int x = room.x() - originX, z = room.z() - originZ, endX = Math.max(x + 1, room.endX() - originX + 1), endZ = Math.max(z + 1, room.endZ() - originZ + 1);
            if (endX - x > 2 && endZ - z > 2) {
                graphics.fill(x, z, endX, z + 1, color(0xFF7890A0));
                graphics.fill(x, endZ - 1, endX, endZ, color(0xFF7890A0));
                graphics.fill(x, z + 1, x + 1, endZ - 1, color(0xFF7890A0));
                graphics.fill(endX - 1, z + 1, endX, endZ - 1, color(0xFF7890A0));
                graphics.fill(x + 1, z + 1, endX - 1, endZ - 1,
                        color(room.contains(player.blockPosition()) ? 0xFF3C6674 : 0xFF293D4B));
            } else graphics.fill(x, z, endX, endZ, color(0xFF7890A0));
        }
        for (var link : discovery.links()) {
            int x = Math.min(link.x(), link.endX()) - originX, z = Math.min(link.z(), link.endZ()) - originZ;
            int endX = Math.max(link.x(), link.endX()) - originX + 1, endZ = Math.max(link.z(), link.endZ()) - originZ + 1;
            int doorway = link.explored() ? 0xFFAA965E : 0xFF6A2028;
            if (link.x() == link.endX()) {
                x -= link.width() / 2; endX = x + link.width();
                graphics.fill(x - 1, z, endX + 1, endZ, color(0xFF7890A0));
            } else {
                z -= link.width() / 2; endZ = z + link.width();
                graphics.fill(x, z - 1, endX, endZ + 1, color(0xFF7890A0));
            }
            graphics.fill(x, z, endX, endZ, color(doorway));
        }
        for (var room : discovery.rooms()) {
            String icon = switch (room.kind()) {
                case "boss" -> "boss";
                case "treasure" -> "treasure";
                case "shop" -> "shop";
                case "entry", "spawn" -> "entry";
                case "exit", "stairway", "stairs" -> "stairway";
                default -> "";
            };
            if (icon.isEmpty()) continue;
            int width = icon.equals("shop") ? 8 : 5;
            int height = switch (icon) { case "treasure" -> 7; case "boss", "shop" -> 6; default -> 5; };
            texture(graphics, "overlay-" + icon, (room.x() + room.endX() + 1) / 2 - originX - width / 2,
                    (room.z() + room.endZ() + 1) / 2 - originZ - height / 2, width, height, 0xFFFFFFFF);
        }
        graphics.pose().popMatrix();
        graphics.disableScissor();
        if (!full) texture(graphics, "mini-map-overlay", left, top, 70, 70, 0xFFFFFFFF);
        graphics.enableScissor(full ? 12 : left + 5, full ? 12 : top + 5, full ? graphics.guiWidth() - 12 : left + 65, full ? graphics.guiHeight() - 12 : top + 65);
        double blend = Math.clamp((System.nanoTime() - received) / 500_000_000.0, 0, 1);
        for (var peer : discovery.peers()) {
            var entity = minecraft.level.getPlayerByUUID(peer.id());
            double x = peer.x(), z = peer.z(); float yaw = peer.yaw();
            if (entity != null) {
                var position = entity.getPosition(partial); x = position.x; z = position.z; yaw = entity.getViewYRot(partial);
            } else {
                var old = previous.stream().filter(value -> value.id().equals(peer.id())).findFirst().orElse(peer);
                x = old.x() + (peer.x() - old.x()) * blend; z = old.z() + (peer.z() - old.z()) * blend;
            }
            double markerX = screenX + (x - centerX) * scale;
            double markerZ = screenZ + (z - centerZ) * scale;
            if (!full) {
                double dx = markerX - screenX, dz = markerZ - screenZ;
                double limit = Math.max(Math.abs(dx), Math.abs(dz));
                if (limit > 26) { markerX = screenX + dx * 26 / limit; markerZ = screenZ + dz * 26 / limit; }
            }
            int savedAlpha = alpha;
            alpha = 255;
            cursor(graphics, markerX, markerZ, yaw, peer.color());
            if (full) {
                var info = minecraft.getConnection() == null ? null : minecraft.getConnection().getPlayerInfo(peer.id());
                if (info != null) graphics.text(minecraft.font, info.getProfile().name(), (int)markerX + 5, (int)markerZ - 4, peer.color(), true);
            }
            alpha = savedAlpha;
        }
        if (discovery.peers().stream().noneMatch(peer -> peer.id().equals(player.getUUID())))
            cursor(graphics, screenX + (camera.x - centerX) * scale, screenZ + (camera.z - centerZ) * scale, player.getViewYRot(partial), playerColor(player.getUUID()));
        graphics.disableScissor();
    }
    private static void cursor(GuiGraphicsExtractor graphics, double x, double y, float yaw, int color) {
        graphics.pose().pushMatrix();
        graphics.pose().translate((float)x, (float)y);
        graphics.pose().rotate((float)Math.toRadians(yaw + 180));
        graphics.pose().translate(-2.5F, -1.5F);
        texture(graphics, "overlay-player", 0, 0, 5, 3, color);
        graphics.pose().popMatrix();
    }
}

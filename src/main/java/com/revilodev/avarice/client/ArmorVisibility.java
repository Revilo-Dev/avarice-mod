package com.revilodev.avarice.client;

import java.nio.file.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;

public final class ArmorVisibility {
    private static final Path FILE = Path.of("config", "avarice-armor.json");
    private static boolean hidden = read();
    private ArmorVisibility() { }
    private static boolean read() {
        try { return com.google.gson.JsonParser.parseString(Files.readString(FILE)).getAsJsonObject().get("hidden").getAsBoolean(); }
        catch (Exception ignored) { return false; }
    }
    public static boolean hidden() { return hidden; }
    public static void toggle() {
        hidden = !hidden;
        try { Files.createDirectories(FILE.getParent()); Files.writeString(FILE, "{\"hidden\":" + hidden + "}\n"); }
        catch (java.io.IOException error) { com.revilodev.avarice.Avarice.LOGGER.warn("Could not save armor visibility", error); }
    }
    public static boolean hides(HumanoidRenderState state) {
        var player = Minecraft.getInstance().player;
        return hidden && player != null && state instanceof AvatarRenderState avatar && avatar.id == player.getId();
    }
}

package com.revilodev.avarice.client;

import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import com.revilodev.avarice.knowledge.*;
import com.revilodev.avarice.network.KnowledgePayload;
import com.revilodev.avarice.client.ui.KnowledgeScreen;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.toasts.SystemToast;
import net.minecraft.network.chat.Component;

public final class KnowledgeClient {
    private static final SystemToast.SystemToastId TOAST = new SystemToast.SystemToastId(9000);
    private static List<Knowledge.Entry> entries = List.of();
    private static KnowledgeData.Progress progress = new KnowledgeData.Progress(0, Set.of());
    private KnowledgeClient() { }
    public static List<Knowledge.Entry> entries() { return entries; }
    public static KnowledgeData.Progress progress() { return progress; }
    public static void clear() { entries = List.of(); progress = new KnowledgeData.Progress(0, Set.of()); Research.client(Set.of()); }
    public static void apply(KnowledgePayload payload) {
        var json = JsonParser.parseString(payload.json()).getAsJsonObject();
        entries = Knowledge.Entry.CODEC.listOf().parse(JsonOps.INSTANCE, json.get("entries")).getOrThrow();
        progress = KnowledgeData.Progress.CODEC.parse(JsonOps.INSTANCE, json.get("progress")).getOrThrow();
        Research.client(progress.unlocked(), entries);
        var minecraft = Minecraft.getInstance();
        if (!payload.summary().isEmpty()) SystemToast.add(minecraft.gui.toastManager(), TOAST,
                Component.literal("Knowledge Archive"), Component.literal(payload.summary()));
        if (payload.open() && !(minecraft.gui.screen() instanceof KnowledgeScreen)) {
            if (minecraft.player.containerMenu instanceof com.revilodev.avarice.inventory.AvariceInventoryMenu menu)
                minecraft.gui.setScreen(new KnowledgeScreen(menu, minecraft.player.getInventory()));
        } else if (minecraft.gui.screen() instanceof KnowledgeScreen screen) screen.refresh();
    }
}

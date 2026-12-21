package com.revilodev.avarice.knowledge;

import com.google.gson.JsonObject;
import com.mojang.serialization.JsonOps;
import com.revilodev.avarice.network.KnowledgePayload;
import com.revilodev.avarice.registry.AvariceDataComponents;
import com.revilodev.avarice.stash.Stash;
import java.util.*;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;

public final class Archive {
    private Archive() { }

    public static void sync(ServerPlayer player, boolean open, String summary) {
        if (open && !(player.containerMenu instanceof com.revilodev.avarice.inventory.AvariceInventoryMenu))
            player.openMenu(new net.minecraft.world.SimpleMenuProvider((id, inventory, ignored) ->
                    new com.revilodev.avarice.inventory.AvariceInventoryMenu(id, inventory), Component.literal("Knowledge")));
        var progress = KnowledgeData.get(player).progress(player);
        var json = new JsonObject();
        json.add("progress", KnowledgeData.Progress.CODEC.encodeStart(JsonOps.INSTANCE, progress).getOrThrow());
        json.add("entries", Knowledge.Entry.CODEC.listOf().encodeStart(JsonOps.INSTANCE,
                Knowledge.get(player.level().getServer()).entries().stream()
                        .map(entry -> entry.visible(progress.unlocked().contains(entry.id()))).toList()).getOrThrow());
        PacketDistributor.sendToPlayer(player, new KnowledgePayload(json.toString(), open, summary));
    }

    public static void research(ServerPlayer player, String id) {
        var entry = Knowledge.get(player.level().getServer()).find(id);
        boolean success = KnowledgeData.get(player).research(player, entry);
        sync(player, false, success ? "Research complete: " + entry.title() : "");
        if (!success) player.sendSystemMessage(Component.literal("Research needs its prerequisites and enough knowledge points"));
    }

    public static void claim(ServerPlayer player) {
        if (!player.level().dimension().equals(com.revilodev.avarice.world.AvariceDimensions.ABYSS)) {
            player.sendSystemMessage(Component.literal("Return to the Archive Keeper in The Abyss to claim books"));
            return;
        }
        var data = KnowledgeData.get(player);
        var before = data.progress(player);
        int claimed = 0;
        for (int slot = 0; slot < 36 && claimed < 256; slot++) claimed += claimStack(player, player.getInventory().getItem(slot), 256 - claimed);
        var stash = Stash.get(player);
        for (var entry : stash.entries(player)) {
            if (claimed >= 256) break;
            if (!(entry.item().getItem() instanceof KnowledgeBook)) continue;
            var stack = entry.item().copyWithCount((int) Math.min(Math.min(entry.count(), entry.item().getMaxStackSize()), 256 - claimed));
            int used = claimStack(player, stack, stack.getCount());
            if (used > 0) stash.take(entry, used, player);
            claimed += used;
        }
        player.getInventory().setChanged();
        var after = data.progress(player);
        var titles = new ArrayList<String>();
        for (var entry : Knowledge.get(player.level().getServer()).entries())
            if (after.unlocked().contains(entry.id()) && !before.unlocked().contains(entry.id())) titles.add(entry.title());
        int points = after.points() - before.points();
        String summary = claimed == 0 ? "No claimable books" : String.join(", ", titles);
        if (points > 0) summary += (summary.isBlank() ? "" : "; ") + "+" + points + " knowledge points";
        if (summary.length() > 1000) summary = summary.substring(0, 997) + "...";
        sync(player, true, summary);
        player.containerMenu.broadcastChanges();
    }

    private static int claimStack(ServerPlayer player, ItemStack stack, int limit) {
        if (!(stack.getItem() instanceof KnowledgeBook)) return 0;
        String id = stack.getOrDefault(AvariceDataComponents.KNOWLEDGE_ID.get(), Knowledge.POINT);
        var entry = Knowledge.get(player.level().getServer()).find(id);
        int used = 0;
        while (!stack.isEmpty() && used < limit && KnowledgeData.get(player).redeem(player, id, entry)) {
            stack.shrink(1);
            used++;
        }
        return used;
    }
}

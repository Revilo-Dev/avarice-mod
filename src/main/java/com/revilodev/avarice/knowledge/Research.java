package com.revilodev.avarice.knowledge;

import java.util.Set;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

public final class Research {
    private static volatile Set<String> client = Set.of();
    private static volatile java.util.Map<String, String> clientItems = java.util.Map.of();
    private Research() { }
    public static void client(Set<String> unlocked) { client = Set.copyOf(unlocked); clientItems = java.util.Map.of(); }
    public static void client(Set<String> unlocked, java.util.List<Knowledge.Entry> entries) {
        client = Set.copyOf(unlocked);
        var items = new java.util.HashMap<String, String>();
        for (var entry : entries) for (String item : entry.unlockItems()) items.put(item, entry.id());
        clientItems = java.util.Map.copyOf(items);
    }
    public static boolean knows(Player player, String id) {
        if (player.isCreative()) return true;
        return player instanceof net.minecraft.server.level.ServerPlayer server
                ? KnowledgeData.knows(server, id) : client.contains(id);
    }
    public static String required(Player player, ItemStack stack) {
        String id = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(stack.getItem()).toString();
        if (!(player instanceof net.minecraft.server.level.ServerPlayer server)) return clientItems.getOrDefault(id, "");
        return Knowledge.get(server.level().getServer()).entries().stream().filter(entry -> entry.unlockItems().contains(id))
                .map(Knowledge.Entry::id).findFirst().orElse("");
    }
    public static boolean allows(Player player, ItemStack stack) {
        String id = required(player, stack);
        return id.isEmpty() || knows(player, id);
    }
}

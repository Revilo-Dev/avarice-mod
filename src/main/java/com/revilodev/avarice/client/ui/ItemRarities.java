package com.revilodev.avarice.client.ui;

import com.google.gson.JsonParser;
import com.revilodev.avarice.Avarice;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.AddClientReloadListenersEvent;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;

@EventBusSubscriber(modid = Avarice.MODID, value = Dist.CLIENT)
public final class ItemRarities {
    private static final Identifier FILE = Identifier.fromNamespaceAndPath(Avarice.MODID, "rarities.json");
    private static Map<Identifier, Tier> items = Map.of();
    private static Map<String, Tier> rarityTiers = Map.of();

    private ItemRarities() { }

    @SubscribeEvent
    public static void register(AddClientReloadListenersEvent event) {
        event.addListener(Identifier.fromNamespaceAndPath(Avarice.MODID, "rarities"),
                (ResourceManagerReloadListener) ItemRarities::reload);
    }

    private static void reload(ResourceManager resources) {
        try (var reader = resources.getResourceOrThrow(FILE).openAsReader()) {
            var document = JsonParser.parseReader(reader).getAsJsonObject();
            Map<String, Tier> tiers = new HashMap<>();
            for (var entry : document.getAsJsonObject("tiers").entrySet()) {
                var definition = entry.getValue().getAsJsonObject();
                String color = definition.get("color").getAsString();
                if (!color.matches("#[0-9a-fA-F]{6}")) throw new IllegalArgumentException("invalid rarity color " + color);
                tiers.put(entry.getKey(), new Tier(entry.getKey(), definition.get("label").getAsString(), Integer.parseInt(color.substring(1), 16)));
            }
            Map<Identifier, Tier> candidate = new HashMap<>();
            for (var entry : document.getAsJsonObject("items").entrySet()) {
                Identifier id = Identifier.parse(entry.getKey());
                Tier tier = tiers.get(entry.getValue().getAsString());
                if (tier == null) throw new IllegalArgumentException("unknown rarity for " + id);
                candidate.put(id, tier);
            }
            items = Map.copyOf(candidate);
            rarityTiers = Map.copyOf(tiers);
        } catch (Exception error) {
            Avarice.LOGGER.error("Could not reload item rarities from {}", FILE, error);
        }
    }

    @SubscribeEvent
    public static void tooltip(ItemTooltipEvent event) {
        var player = net.minecraft.client.Minecraft.getInstance().player;
        var stack = event.getItemStack();
        boolean equipped = player != null && (stack == player.getInventory().getItem(com.revilodev.avarice.inventory.AvariceInventoryMenu.PRIMARY_SLOT)
                || stack == player.getInventory().getItem(com.revilodev.avarice.inventory.AvariceInventoryMenu.SECONDARY_SLOT));
        if (!equipped && com.revilodev.avarice.inventory.AvariceInventorySlots.isWeapon(stack))
            event.getToolTip().add(Component.literal("non equiped weapons cant be extracted from the tower")
                    .withStyle(net.minecraft.ChatFormatting.RED));
        Tier tier = items.get(BuiltInRegistries.ITEM.getKey(event.getItemStack().getItem()));
        var vanilla = com.revilodev.avarice.loot.LootRarity.vanilla(BuiltInRegistries.ITEM.getKey(event.getItemStack().getItem()));
        if (vanilla != null) tier = rarityTiers.get(vanilla.getSerializedName());
        var lines = event.getToolTip();
        if (tier == null || lines.isEmpty()) return;
        lines.set(0, RarityTintedItemName.tint(tier.id(), tier.color(), lines.getFirst()));
        lines.add(1, Component.literal(tier.label()).withColor(tier.color()));
    }

    private record Tier(String id, String label, int color) { }
}

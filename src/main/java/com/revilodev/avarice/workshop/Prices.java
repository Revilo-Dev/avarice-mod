package com.revilodev.avarice.workshop;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

public final class Prices {
    private Prices() { }
    public static long coins(ServerPlayer player, int kind, ItemStack gear, ItemStack applied) {
        return coins(base(player, kind), kind, gear, applied);
    }
    public static long base(ServerPlayer player, int kind) {
        try (var reader = player.level().getServer().getResourceManager().getResourceOrThrow(
                net.minecraft.resources.Identifier.parse("avarice:workstations/prices.json")).openAsReader()) {
            var json = com.google.gson.JsonParser.parseReader(reader).getAsJsonObject();
            long base = json.get(java.util.List.of("enchanter", "inscription", "upgrade", "forge").get(kind)).getAsLong();
            if (base < 1 || base > 1000000000) throw new IllegalArgumentException("invalid workstation coin price");
            return base;
        } catch (java.io.IOException error) { throw new IllegalArgumentException("Cannot read workstation prices", error); }
    }
    public static long coins(long base, int kind, ItemStack gear, ItemStack applied) {
        int metal = Math.max(1, Crafting.MATERIALS.indexOf(Crafting.material(gear)) + 1);
        int rarity = kind < 2 ? com.revilodev.avarice.item.MagnetFilter.rarity(applied).ordinal() + 1 : 1;
        int upgrades = kind < 2 ? net.revilodev.runic.runes.RuneSlots.countAppliedEnhancements(gear) + 1 : 1;
        return amount(base, metal, rarity, upgrades);
    }
    public static long amount(long base, int metal, int rarity, int upgrades) {
        if (base < 1 || metal < 1 || rarity < 1 || upgrades < 1) throw new IllegalArgumentException("invalid price factors");
        return Math.multiplyExact(Math.multiplyExact(base, metal), Math.multiplyExact((long)rarity, upgrades));
    }
}

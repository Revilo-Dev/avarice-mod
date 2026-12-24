package com.revilodev.avarice.item;

import com.revilodev.avarice.loot.LootRarity;
import java.util.Locale;
import net.minecraft.core.component.DataComponents;
import net.minecraft.tags.TagKey;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;

public record MagnetFilter(LootRarity minimum, boolean ignoreJunk) {
    public static final TagKey<Item> JUNK = TagKey.create(Registries.ITEM, Identifier.parse("avarice:magnet_junk"));
    public static MagnetFilter read(ItemStack stack) {
        var data = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag().getCompoundOrEmpty("avarice_magnet");
        return parse(data);
    }
    static MagnetFilter parse(net.minecraft.nbt.CompoundTag data) {
        LootRarity rarity;
        try { rarity = LootRarity.valueOf(data.getStringOr("minimum", "COMMON")); }
        catch (IllegalArgumentException error) { rarity = LootRarity.COMMON; }
        return new MagnetFilter(rarity, data.getBooleanOr("ignore_junk", false));
    }
    public void write(ItemStack stack) {
        CustomData.update(DataComponents.CUSTOM_DATA, stack, data -> {
            var filter = data.getCompoundOrEmpty("avarice_magnet");
            filter.putString("minimum", minimum.name()); filter.putBoolean("ignore_junk", ignoreJunk);
            data.put("avarice_magnet", filter);
        });
    }
    public MagnetFilter next() { return new MagnetFilter(LootRarity.values()[(minimum.ordinal() + 1) % LootRarity.values().length], ignoreJunk); }
    public MagnetFilter toggleJunk() { return new MagnetFilter(minimum, !ignoreJunk); }
    public boolean accepts(LootRarity rarity, boolean junk) { return rarity.ordinal() >= minimum.ordinal() && (!ignoreJunk || !junk); }
    public boolean accepts(ItemStack stack) { return !stack.isEmpty() && accepts(rarity(stack), stack.is(JUNK)); }
    public String summary() { return minimum.name().charAt(0) + minimum.name().substring(1).toLowerCase(Locale.ROOT) + "+ | Junk: " + (ignoreJunk ? "Ignore" : "Collect"); }

    public static LootRarity rarity(ItemStack stack) {
        var vanilla = LootRarity.vanilla(net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(stack.getItem()));
        if (vanilla != null) return vanilla;
        if (stack.getItem() instanceof BoosterPackItem pack) return LootRarity.valueOf(pack.rarity().name());
        if (stack.getItem() instanceof GatewayCardItem) return LootRarity.valueOf(com.revilodev.avarice.card.GatewayCardData.dungeonCard(stack).rarity().name());
        if (stack.getItem() instanceof net.revilodev.runic.item.custom.RuneItem) {
            if (net.revilodev.runic.item.custom.RuneItem.getItemSynergyId(stack) != null
                    || net.revilodev.runic.mythic.MythicRuneRegistry.getItemRuneId(stack) != null) return LootRarity.LEGENDARY;
            int rank = 0;
            for (var type : net.revilodev.runic.item.custom.RuneItem.getRuneStats(stack).view().keySet())
                rank = Math.max(rank, net.revilodev.runic.loot.rarity.EnhancementRarities.getStat(type.id()).ordinal());
            var effect = net.revilodev.runic.item.custom.RuneItem.getPrimaryEffectEnchantment(stack);
            if (effect != null) rank = Math.max(rank, net.revilodev.runic.loot.rarity.EnhancementRarities.get(effect).ordinal());
            return LootRarity.values()[Math.min(rank, LootRarity.LEGENDARY.ordinal())];
        }
        var data = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag().getCompoundOrEmpty("avarice");
        if (data.contains("loot_rarity")) {
            try { return LootRarity.valueOf(data.getStringOr("loot_rarity", "common").toUpperCase(Locale.ROOT)); }
            catch (IllegalArgumentException ignored) { }
        }
        return switch (stack.getRarity()) {
            case COMMON -> LootRarity.COMMON;
            case UNCOMMON -> LootRarity.UNCOMMON;
            case RARE -> LootRarity.RARE;
            case EPIC -> LootRarity.EPIC;
        };
    }
}

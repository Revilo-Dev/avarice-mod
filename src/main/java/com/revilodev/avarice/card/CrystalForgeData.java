package com.revilodev.avarice.card;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.core.component.DataComponents;

public final class CrystalForgeData {
    private static final String ROOT_KEY = "avarice";
    private static final String DECK_KEY = "card_deck";
    private static final String TIER_KEY = "crystal_tier";

    private CrystalForgeData() { }

    public static boolean addCard(ItemStack crystal, ItemStack cardStack) {
        if (crystal.isEmpty() || cardStack.isEmpty() || !(cardStack.getItem() instanceof com.revilodev.avarice.item.GatewayCardItem)) return false;
        if (readCards(crystal).size() >= maxCardsForCrystal(crystal)) return false;
        CardModifier modifier = GatewayCardData.read(cardStack);
        CustomData.update(DataComponents.CUSTOM_DATA, crystal, tag -> {
            CompoundTag root = tag.getCompoundOrEmpty(ROOT_KEY);
            ListTag cards = root.getListOrEmpty(DECK_KEY);
            CompoundTag entry = new CompoundTag();
            entry.putString("type", modifier.type().name());
            entry.putDouble("value", modifier.value());
            entry.putInt("level", modifier.playerLevel());
            cards.add(entry);
            root.put(DECK_KEY, cards);
            tag.put(ROOT_KEY, root);
        });
        return true;
    }

    public static List<CardModifier> readCards(ItemStack crystal) {
        CompoundTag root = root(crystal);
        ListTag cards = root.getListOrEmpty(DECK_KEY);
        List<CardModifier> result = new ArrayList<>(cards.size());
        for (int index = 0; index < cards.size(); index++) {
            CompoundTag entry = cards.getCompoundOrEmpty(index);
            CardType type;
            try { type = CardType.valueOf(entry.getStringOr("type", "STAT")); }
            catch (IllegalArgumentException ignored) { continue; }
            double value = Mth.clamp(entry.getDoubleOr("value", type.minValue()), type.minValue(), type.maxValue());
            result.add(new CardModifier(type, value, Math.max(1, entry.getIntOr("level", 1))));
        }
        return List.copyOf(result);
    }

    public static boolean hasLoadoutCard(ItemStack crystal) {
        return readCards(crystal).stream().anyMatch(card -> card.type() == CardType.LOADOUT);
    }

    public static int maxCardsForCrystal(ItemStack crystal) {
        return cardSlotsForTier(crystalTier(crystal));
    }

    public static int crystalTier(ItemStack crystal) {
        return root(crystal).getIntOr(TIER_KEY, 1);
    }

    public static void setCrystalTier(ItemStack crystal, int tier) {
        CustomData.update(DataComponents.CUSTOM_DATA, crystal, tag -> {
            CompoundTag root = tag.getCompoundOrEmpty(ROOT_KEY);
            root.putInt(TIER_KEY, Mth.clamp(tier, 1, 5));
            tag.put(ROOT_KEY, root);
        });
    }

    public static int cardSlotsForTier(int tier) {
        return switch (Mth.clamp(tier, 1, 5)) {
            case 1 -> 3;
            case 2 -> 6;
            case 3 -> 9;
            case 4 -> 12;
            default -> 16;
        };
    }

    private static CompoundTag root(ItemStack stack) {
        return stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag().getCompoundOrEmpty(ROOT_KEY);
    }
}

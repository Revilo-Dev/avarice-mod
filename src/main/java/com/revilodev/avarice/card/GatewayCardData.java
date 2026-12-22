package com.revilodev.avarice.card;

import com.revilodev.avarice.Avarice;
import java.util.Random;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.CustomModelData;
import net.minecraft.core.component.DataComponents;

public final class GatewayCardData {
    private static final String ROOT_KEY = Avarice.MODID;
    private static final String CARD_TYPE_KEY = "card_type";
    private static final String CARD_VALUE_KEY = "card_value";
    private static final String CARD_LEVEL_KEY = "card_level";
    private static final CardType[] BASE = {CardType.STAT, CardType.DAMAGE, CardType.EFFECT, CardType.ABILITY, CardType.RARITY, CardType.CHALLENGE};
    private static final CardType[] MULTIPLIERS = {CardType.STAT_MULTIPLIER, CardType.DAMAGE_MULTIPLIER, CardType.EFFECT_MULTIPLIER, CardType.ABILITY_MULTIPLIER, CardType.RARITY_MULTIPLIER, CardType.CHALLENGE_MULTIPLIER};

    private GatewayCardData() { }

    public static ItemStack create(Item cardItem, CardType type, int playerLevel, RandomSource random) {
        ItemStack stack = new ItemStack(cardItem);
        write(stack, type, rollValue(type, playerLevel, random), Math.max(1, playerLevel));
        target(stack, random);
        return stack;
    }

    public static ItemStack createFromBooster(Item cardItem, BoosterRarity rarity, int playerLevel, RandomSource random) {
        CardType type = rollTypeForBooster(rarity, random);
        ItemStack stack = new ItemStack(cardItem);
        write(stack, type, rollBoosterValue(type, rarity, random), Math.max(1, playerLevel));
        CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> {
            var root = tag.getCompoundOrEmpty(ROOT_KEY);
            root.putString("deck_rarity", rarity.name());
            tag.put(ROOT_KEY, root);
        });
        target(stack, random);
        return stack;
    }

    private static void target(ItemStack stack, RandomSource random) {
        String target = com.revilodev.avarice.dungeon.DungeonDeck.target(random, dungeonCard(stack).positive());
        CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> {
            var root = tag.getCompoundOrEmpty(ROOT_KEY);
            root.putString("deck_target", target);
            tag.put(ROOT_KEY, root);
        });
    }

    public static com.revilodev.avarice.dungeon.DungeonDeck.Card dungeonCard(ItemStack stack) {
        var rarity = com.revilodev.avarice.dungeon.DungeonDeck.Rarity.COMMON;
        try { rarity = com.revilodev.avarice.dungeon.DungeonDeck.Rarity.valueOf(root(stack).getStringOr("deck_rarity", "COMMON")); }
        catch (IllegalArgumentException ignored) { }
        var positive = switch (readType(stack)) {
            case DAMAGE, DAMAGE_MULTIPLIER -> com.revilodev.avarice.dungeon.DungeonDeck.CardType.PLAYER_DAMAGE;
            case EFFECT, EFFECT_MULTIPLIER -> com.revilodev.avarice.dungeon.DungeonDeck.CardType.RESISTANCE;
            case ABILITY, ABILITY_MULTIPLIER -> com.revilodev.avarice.dungeon.DungeonDeck.CardType.MASTERY;
            case RARITY, RARITY_MULTIPLIER -> com.revilodev.avarice.dungeon.DungeonDeck.CardType.LOOT_QUALITY;
            case CHALLENGE, CHALLENGE_MULTIPLIER -> com.revilodev.avarice.dungeon.DungeonDeck.CardType.LOOT_QUANTITY;
            default -> com.revilodev.avarice.dungeon.DungeonDeck.CardType.PLAYER_HEALTH;
        };
        return new com.revilodev.avarice.dungeon.DungeonDeck.Card(rarity, positive,
                rarity == com.revilodev.avarice.dungeon.DungeonDeck.Rarity.LEGENDARY ? null : com.revilodev.avarice.dungeon.DungeonDeck.CardType.ENEMY_DAMAGE,
                root(stack).getStringOr("deck_target", ""));
    }

    public static void write(ItemStack stack, CardType type, double value, int playerLevel) {
        CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> {
            CompoundTag root = tag.getCompoundOrEmpty(ROOT_KEY);
            root.putString(CARD_TYPE_KEY, type.name());
            root.putDouble(CARD_VALUE_KEY, value);
            root.putInt(CARD_LEVEL_KEY, Math.max(1, playerLevel));
            tag.put(ROOT_KEY, root);
        });
        stack.set(DataComponents.CUSTOM_MODEL_DATA, new CustomModelData(java.util.List.of((float) type.modelData()), java.util.List.of(), java.util.List.of(), java.util.List.of()));
    }

    public static CardModifier read(ItemStack stack) {
        CardType type = readType(stack);
        CompoundTag root = root(stack);
        double value = root.getDoubleOr(CARD_VALUE_KEY, type.minValue());
        int level = root.getIntOr(CARD_LEVEL_KEY, 1);
        return new CardModifier(type, Mth.clamp(value, type.minValue(), type.maxValue()), Math.max(1, level));
    }

    public static CardType readType(ItemStack stack) {
        CompoundTag root = root(stack);
        if (root.contains(CARD_TYPE_KEY)) {
            try { return CardType.valueOf(root.getStringOr(CARD_TYPE_KEY, "STAT")); }
            catch (IllegalArgumentException ignored) { }
        }
        return CardType.STAT;
    }

    private static CompoundTag root(ItemStack stack) {
        return stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag().getCompoundOrEmpty(ROOT_KEY);
    }

    private static double rollValue(CardType type, int playerLevel, RandomSource random) {
        double levelScale = Mth.clamp(Math.max(1, playerLevel) / 100.0D, 0.0D, 1.0D);
        double max = Mth.lerp(levelScale, type.minValue(), type.maxValue());
        return type.minValue() + random.nextDouble() * Math.max(0.001D, max - type.minValue());
    }

    private static CardType rollTypeForBooster(BoosterRarity rarity, RandomSource random) {
        if (rarity.allowsLoadout() && random.nextFloat() < rarity.loadoutChance()) return CardType.LOADOUT;
        if (rarity == BoosterRarity.LEGENDARY || rarity.allowsMultiplier() && random.nextFloat() < rarity.multiplierChance()) {
            return MULTIPLIERS[random.nextInt(MULTIPLIERS.length)];
        }
        return BASE[random.nextInt(BASE.length)];
    }

    private static double rollBoosterValue(CardType type, BoosterRarity rarity, RandomSource random) {
        if (type == CardType.LOADOUT) return 1.0D;
        if (type.multiplier()) {
            double roll = random.nextDouble();
            return 1.2D + roll * roll * roll * (rarity.maxMultiplier() - 1.2D);
        }
        return rarity.minPercent() + random.nextDouble() * Math.max(0.001D, rarity.maxPercent() - rarity.minPercent());
    }
}

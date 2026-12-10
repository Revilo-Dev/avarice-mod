package com.revilodev.avarice.card;

import net.minecraft.ChatFormatting;

public enum CardType {
    STAT("Stat Card", ChatFormatting.AQUA, 1, 0.02D, 0.18D),
    DAMAGE("Damage Card", ChatFormatting.RED, 2, 0.02D, 0.18D),
    EFFECT("Effect Card", ChatFormatting.GREEN, 3, 0.02D, 0.18D),
    ABILITY("Ability Card", ChatFormatting.LIGHT_PURPLE, 4, 0.05D, 0.20D),
    RARITY("Rarity Card", ChatFormatting.GOLD, 5, 0.02D, 0.18D),
    CHALLENGE("Challenge Card", ChatFormatting.DARK_RED, 6, 0.02D, 0.18D),
    STAT_MULTIPLIER("Stat Multiplier", ChatFormatting.GOLD, 7, 1.10D, 3.00D, true),
    DAMAGE_MULTIPLIER("Damage Multiplier", ChatFormatting.GOLD, 8, 1.10D, 3.00D, true),
    EFFECT_MULTIPLIER("Effect Multiplier", ChatFormatting.GOLD, 9, 1.10D, 3.00D, true),
    ABILITY_MULTIPLIER("Ability Multiplier", ChatFormatting.GOLD, 10, 1.10D, 3.00D, true),
    RARITY_MULTIPLIER("Rarity Multiplier", ChatFormatting.GOLD, 11, 1.10D, 3.00D, true),
    CHALLENGE_MULTIPLIER("Challenge Multiplier", ChatFormatting.GOLD, 12, 1.10D, 3.00D, true),
    LOADOUT("Loadout Card", ChatFormatting.LIGHT_PURPLE, 13, 1.00D, 1.00D);

    private final String displayName;
    private final ChatFormatting color;
    private final int modelData;
    private final double minValue;
    private final double maxValue;
    private final boolean multiplier;

    CardType(String displayName, ChatFormatting color, int modelData, double minValue, double maxValue) {
        this(displayName, color, modelData, minValue, maxValue, false);
    }

    CardType(String displayName, ChatFormatting color, int modelData, double minValue, double maxValue, boolean multiplier) {
        this.displayName = displayName;
        this.color = color;
        this.modelData = modelData;
        this.minValue = minValue;
        this.maxValue = maxValue;
        this.multiplier = multiplier;
    }

    public String displayName() { return displayName; }
    public ChatFormatting color() { return color; }
    public int modelData() { return modelData; }
    public double minValue() { return minValue; }
    public double maxValue() { return maxValue; }
    public boolean multiplier() { return multiplier; }
}

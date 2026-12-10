package com.revilodev.avarice.card;

import java.util.Locale;

public record CardModifier(CardType type, double value, int playerLevel) {
    public String summary() {
        if (type == CardType.LOADOUT) return "Automatically grants the crystal owner a random dungeon loadout";
        if (type.multiplier()) {
            return "x" + String.format(Locale.ROOT, "%.1f", value) + " " + type.displayName().toLowerCase(Locale.ROOT).replace(" multiplier", "");
        }
        String amount = String.format(Locale.ROOT, "%.0f%%", value * 100.0D);
        return switch (type) {
            case STAT -> "+" + amount + " player resistance and speed";
            case DAMAGE -> "+" + amount + " damage, strength, crit power";
            case EFFECT -> "+" + amount + " defensive effects";
            case ABILITY -> "+" + amount + " ability power";
            case RARITY -> "+" + amount + " item rarity and quantity";
            case CHALLENGE -> "+" + amount + " loot rewards, harder mobs";
            default -> type.displayName();
        };
    }
}

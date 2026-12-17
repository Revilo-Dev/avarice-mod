package com.revilodev.avarice.client.ui;

import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;

final class RarityTintedItemName {
    private static final long PERIOD_MS = 1800;

    private RarityTintedItemName() { }

    static Component coins(String value) {
        double phase = (System.currentTimeMillis() % PERIOD_MS) / (double) PERIOD_MS;
        return shimmer(Component.literal(value), phase, true);
    }

    static Component tint(String tier, int fallback, Component original) {
        double phase = (System.currentTimeMillis() % PERIOD_MS) / (double) PERIOD_MS;
        return switch (tier) {
            case "epic" -> original.copy().withColor(rgb((float) ((Math.sin(phase * Math.TAU) + 1) / 2),
                    0xB96CFF, 0xE0B2FF));
            case "legendary" -> shimmer(original, phase);
            default -> original.copy().withColor(fallback);
        };
    }

    private static Component shimmer(Component original, double phase) {
        return shimmer(original, phase, false);
    }

    private static Component shimmer(Component original, double phase, boolean yellow) {
        int[] characters = original.getString().codePoints().toArray();
        double sweep = phase * (characters.length + 8) - 4;
        var result = Component.empty();
        for (int index = 0; index < characters.length; index++) {
            double distance = Math.abs(index - sweep);
            int color;
            if (distance < 0.6) color = 0xFFFFFF;
            else if (distance < 1.6) color = rgb((float) (1.6 - distance), 0xFFE066, 0xFFFFFF);
            else if (distance < 2.8) color = rgb((float) ((2.8 - distance) / 1.2), 0xD8A000, 0xFFE066);
            else color = yellow ? 0xEBC900 : 0xB57A00;
            if (yellow && distance < 2.8) color = rgb((float) Math.min(1, distance / 2.8), 0xFFFFDC, 0xFFF03B);
            result.append(Component.literal(Character.toString(characters[index])).withStyle(original.getStyle()).withColor(color));
        }
        return result;
    }

    private static int rgb(float amount, int from, int to) {
        int red = Math.round(Mth.lerp(amount, from >> 16 & 255, to >> 16 & 255));
        int green = Math.round(Mth.lerp(amount, from >> 8 & 255, to >> 8 & 255));
        int blue = Math.round(Mth.lerp(amount, from & 255, to & 255));
        return red << 16 | green << 8 | blue;
    }
}
